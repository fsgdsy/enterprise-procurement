package com.enterprise.procurement.request.interfaces.mq;

import com.enterprise.procurement.request.application.service.SupplementApplicationService;
import com.enterprise.procurement.request.application.service.SupplementReceiveOutcome;
import com.enterprise.procurement.request.application.service.SupplementRequiredCommand;
import com.enterprise.procurement.request.application.service.SupplementRequiredCommand.MissingItem;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** 采购服务补充要求事件消费入口，只负责报文校验和手动确认，业务处理委托应用服务。 */
@Component
public class PurchaseRequestSupplementConsumer {
    public static final String EVENT_TYPE = "PurchaseRequestSupplementRequired";
    private static final Logger log = LoggerFactory.getLogger(PurchaseRequestSupplementConsumer.class);

    private final JsonMapper json;
    private final SupplementApplicationService supplementApplicationService;

    public PurchaseRequestSupplementConsumer(JsonMapper json,
                                             SupplementApplicationService supplementApplicationService) {
        this.json = json;
        this.supplementApplicationService = supplementApplicationService;
    }

    @RabbitListener(
        queues = "${messaging.supplement-required.queue:procurement.request.supplement-required}",
        containerFactory = "manualAckRabbitListenerContainerFactory",
        autoStartup = "${messaging.supplement-required.listener-auto-startup:true}")
    public void onMessage(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        SupplementRequiredCommand command;
        try {
            command = parse(message);
            SupplementReceiveOutcome outcome = supplementApplicationService.receiveSupplementRequired(command);
            if (outcome == SupplementReceiveOutcome.DUPLICATE) {
                log.info("补充要求事件重复投递，按幂等处理 eventId={}", command.eventId());
            }
        } catch (Exception exception) {
            log.error("补充要求事件处理失败，拒绝消息且不重新入队", exception);
            channel.basicNack(deliveryTag, false, false);
            return;
        }
        channel.basicAck(deliveryTag, false);
    }

    private SupplementRequiredCommand parse(Message message) {
        SupplementRequiredMessage parsed = json.readValue(message.getBody(), SupplementRequiredMessage.class);
        if (parsed == null) {
            throw new IllegalArgumentException("消息内容不能为空");
        }
        if (!EVENT_TYPE.equals(parsed.eventType())) {
            throw new IllegalArgumentException("事件类型不匹配：" + parsed.eventType());
        }
        if (parsed.occurredAt() == null || parsed.occurredAt().isBlank()) {
            throw new IllegalArgumentException("事件发生时间不能为空");
        }
        try {
            LocalDateTime.parse(parsed.occurredAt());
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("事件发生时间格式不合法", exception);
        }
        SupplementRequiredMessage.SupplementRequiredData data = parsed.data();
        if (data == null) {
            throw new IllegalArgumentException("消息数据不能为空");
        }
        List<MissingItem> missingItems = data.missingItems() == null
            ? null
            : data.missingItems().stream()
                .map(item -> item == null ? null : new MissingItem(item.field(), item.description()))
                .toList();
        return new SupplementRequiredCommand(parsed.eventId(), data.purchaseRequestId(),
            data.procurementTaskId(), data.reason(), missingItems);
    }
}
