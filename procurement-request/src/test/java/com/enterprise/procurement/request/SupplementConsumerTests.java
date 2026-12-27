package com.enterprise.procurement.request;

import com.enterprise.procurement.request.application.service.SupplementApplicationService;
import com.enterprise.procurement.request.application.service.SupplementEventConflictException;
import com.enterprise.procurement.request.application.service.SupplementEventRejectedException;
import com.enterprise.procurement.request.application.service.SupplementReceiveOutcome;
import com.enterprise.procurement.request.application.service.SupplementRequiredCommand;
import com.enterprise.procurement.request.application.service.SupplementRequiredCommand.MissingItem;
import com.enterprise.procurement.request.interfaces.mq.PurchaseRequestSupplementConsumer;
import com.rabbitmq.client.Channel;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SupplementConsumerTests {
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void validMessageIsParsedAndAcknowledged() throws Exception {
        SupplementApplicationService service = mock(SupplementApplicationService.class);
        PurchaseRequestSupplementConsumer consumer = new PurchaseRequestSupplementConsumer(json, service);
        Channel channel = mock(Channel.class);
        when(service.receiveSupplementRequired(any())).thenReturn(SupplementReceiveOutcome.PROCESSED);

        consumer.onMessage(message(7L, validPayload("evt-001", 1001L, 5001L)), channel);

        ArgumentCaptor<SupplementRequiredCommand> captor =
            ArgumentCaptor.forClass(SupplementRequiredCommand.class);
        verify(service).receiveSupplementRequired(captor.capture());
        SupplementRequiredCommand command = captor.getValue();
        assertEquals("evt-001", command.eventId());
        assertEquals(1001L, command.purchaseRequestId());
        assertEquals(5001L, command.procurementTaskId());
        assertEquals("采购申请信息不完整", command.reason());
        assertEquals(List.of(new MissingItem("specification", "请补充商品规格")), command.missingItems());
        verify(channel).basicAck(7L, false);
        verify(channel, never()).basicNack(anyLong(), anyBoolean(), anyBoolean());
    }

    @Test
    void duplicateOutcomeIsAlsoAcknowledged() throws Exception {
        SupplementApplicationService service = mock(SupplementApplicationService.class);
        PurchaseRequestSupplementConsumer consumer = new PurchaseRequestSupplementConsumer(json, service);
        Channel channel = mock(Channel.class);
        when(service.receiveSupplementRequired(any())).thenReturn(SupplementReceiveOutcome.DUPLICATE);

        consumer.onMessage(message(8L, validPayload("evt-001", 1001L, 5001L)), channel);

        verify(channel).basicAck(8L, false);
        verify(channel, never()).basicNack(anyLong(), anyBoolean(), anyBoolean());
    }

    @Test
    void invalidMessagesAreNackedWithoutRequeue() throws Exception {
        String base = "{\"eventId\":\"evt-001\",\"eventType\":\"PurchaseRequestSupplementRequired\","
            + "\"occurredAt\":\"2026-12-23T14:00:00\",\"data\":{\"purchaseRequestId\":1001,"
            + "\"procurementTaskId\":5001,\"reason\":\"采购申请信息不完整\","
            + "\"missingItems\":[{\"field\":\"specification\",\"description\":\"请补充商品规格\"}]}}";
        List<String> invalidPayloads = List.of(
            "not-json",
            base.replace("PurchaseRequestSupplementRequired", "OtherEvent"),
            base.replace("2026-12-23T14:00:00", "not-a-time"),
            base.replace("\"occurredAt\":\"2026-12-23T14:00:00\",", ""),
            base.replace("\"data\":", "\"payload\":"),
            base.replace("[{\"field\":\"specification\",\"description\":\"请补充商品规格\"}]", "[]"),
            base.replace("\"evt-001\"", "\" \""),
            base.replace("\"specification\"", "\" \""));
        for (String payload : invalidPayloads) {
            SupplementApplicationService service = mock(SupplementApplicationService.class);
            PurchaseRequestSupplementConsumer consumer = new PurchaseRequestSupplementConsumer(json, service);
            Channel channel = mock(Channel.class);

            consumer.onMessage(message(9L, payload), channel);

            verify(service, never()).receiveSupplementRequired(any());
            verify(channel).basicNack(9L, false, false);
            verify(channel, never()).basicAck(anyLong(), anyBoolean());
        }
    }

    @Test
    void applicationExceptionsAreNackedWithoutRequeue() throws Exception {
        List<RuntimeException> failures = List.of(
            new SupplementEventRejectedException("申请不存在"),
            new SupplementEventConflictException("事件冲突"),
            new RuntimeException("数据库异常"));
        for (RuntimeException failure : failures) {
            SupplementApplicationService service = mock(SupplementApplicationService.class);
            PurchaseRequestSupplementConsumer consumer = new PurchaseRequestSupplementConsumer(json, service);
            Channel channel = mock(Channel.class);
            when(service.receiveSupplementRequired(any())).thenThrow(failure);

            consumer.onMessage(message(10L, validPayload("evt-001", 1001L, 5001L)), channel);

            verify(channel).basicNack(10L, false, false);
            verify(channel, never()).basicAck(anyLong(), anyBoolean());
        }
    }

    private String validPayload(String eventId, long requestId, long taskId) {
        return json.writeValueAsString(Map.of(
            "eventId", eventId,
            "eventType", PurchaseRequestSupplementConsumer.EVENT_TYPE,
            "occurredAt", "2026-12-23T14:00:00",
            "data", Map.of(
                "purchaseRequestId", requestId,
                "procurementTaskId", taskId,
                "reason", "采购申请信息不完整",
                "missingItems", List.of(Map.of(
                    "field", "specification",
                    "description", "请补充商品规格")))));
    }

    private Message message(long deliveryTag, String payload) {
        MessageProperties properties = new MessageProperties();
        properties.setDeliveryTag(deliveryTag);
        return new Message(payload.getBytes(StandardCharsets.UTF_8), properties);
    }
}
