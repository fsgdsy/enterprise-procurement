package com.enterprise.procurement.purchase.interfaces.mq;

import com.enterprise.procurement.purchase.application.service.PurchaseRequestApprovedCommand;
import com.enterprise.procurement.purchase.application.service.PurchaseTaskCreationService;
import com.enterprise.procurement.purchase.application.service.PurchaseTaskReceiveOutcome;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** 审批通过消息消费入口，负责报文校验、手动确认并调用应用服务创建采购任务。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PurchaseRequestApprovedConsumer {
    private static final String EVENT_TYPE = "PurchaseRequestApproved";

    private final JsonMapper json;
    private final PurchaseTaskCreationService purchaseTaskCreationService;

    /** 消费审批通过消息，处理成功或业务忽略时确认，报文或处理异常时拒绝并进入死信。 */
    @RabbitListener(
        queues = "${messaging.purchase.request-approved.queue:procurement.purchase.request-approved}",
        containerFactory = "purchaseManualAckRabbitListenerContainerFactory",
        autoStartup = "${messaging.purchase.request-approved.listener-auto-startup:true}")
    public void onMessage(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        PurchaseRequestApprovedCommand command;
        try {
            command = parse(message);
            PurchaseTaskReceiveOutcome outcome = purchaseTaskCreationService.receiveApproved(command);
            log.info("审批通过消息处理完成 eventId={}, outcome={}", command.eventId(), outcome);
        } catch (Exception exception) {
            log.error("审批通过消息处理失败，拒绝消息且不重新入队", exception);
            channel.basicNack(deliveryTag, false, false);
            return;
        }
        channel.basicAck(deliveryTag, false);
    }

    /** 解析并校验审批通过消息报文，转换成应用层入参。 */
    private PurchaseRequestApprovedCommand parse(Message message) {
        PurchaseRequestApprovedMessage parsed = json.readValue(
            message.getBody(), PurchaseRequestApprovedMessage.class);
        if (parsed == null) {
            throw new IllegalArgumentException("消息内容不能为空");
        }
        if (!EVENT_TYPE.equals(parsed.eventType())) {
            throw new IllegalArgumentException("事件类型不匹配：" + parsed.eventType());
        }
        if (parsed.eventId() == null || parsed.eventId().isBlank()) {
            throw new IllegalArgumentException("事件 ID 不能为空");
        }
        if (parsed.occurredAt() == null || parsed.occurredAt().isBlank()) {
            throw new IllegalArgumentException("事件发生时间不能为空");
        }
        try {
            LocalDateTime.parse(parsed.occurredAt());
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("事件发生时间格式不合法", exception);
        }
        PurchaseRequestApprovedMessage.ApprovedData data = parsed.data();
        if (data == null) {
            throw new IllegalArgumentException("消息数据不能为空");
        }
        if (data.purchaseRequestId() == null || data.purchaseRequestId() <= 0) {
            throw new IllegalArgumentException("采购申请 ID 不合法");
        }
        if (data.approvalRound() == null || data.approvalRound() < 1) {
            throw new IllegalArgumentException("审批轮次必须从1开始");
        }
        return new PurchaseRequestApprovedCommand(parsed.eventId(), data.purchaseRequestId(),
            data.approvalRound());
    }
}
