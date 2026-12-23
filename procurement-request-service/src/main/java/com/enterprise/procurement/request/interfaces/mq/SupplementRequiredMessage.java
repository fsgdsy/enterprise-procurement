package com.enterprise.procurement.request.interfaces.mq;

import java.util.List;

/** PurchaseRequestSupplementRequired 消息报文。 */
public record SupplementRequiredMessage(
    String eventId,
    String eventType,
    String occurredAt,
    SupplementRequiredData data) {

    public record SupplementRequiredData(
        Long purchaseRequestId,
        Long procurementTaskId,
        String reason,
        List<MissingItemMessage> missingItems) {
    }

    public record MissingItemMessage(String field, String description) {
    }
}
