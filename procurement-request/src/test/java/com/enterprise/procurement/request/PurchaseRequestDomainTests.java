package com.enterprise.procurement.request;

import com.enterprise.procurement.request.domain.model.PurchaseRequest;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.domain.model.SupplementRequest;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PurchaseRequestDomainTests {
    @Test
    void validatesFieldsAndTransitions() {
        assertThrows(IllegalArgumentException.class, () -> new PurchaseRequestItem("", null, BigDecimal.ONE, "台"));
        assertThrows(IllegalArgumentException.class, () -> new PurchaseRequestItem("物品", null, BigDecimal.ZERO, "台"));
        assertThrows(IllegalArgumentException.class, () -> new PurchaseRequestItem("物品", null, new BigDecimal("0.0001"), "台"));
        assertThrows(IllegalArgumentException.class, () -> PurchaseRequest.draft("原因", List.of()));
        var lines = List.of(new PurchaseRequestItem("物品", null, BigDecimal.ONE, "台"));
        for (var status : List.of(PurchaseRequestStatus.DRAFT, PurchaseRequestStatus.REJECTED, PurchaseRequestStatus.SUPPLEMENT_REQUIRED)) {
            var request = new PurchaseRequest("原因", lines, status);
            assertEquals(status, request.replaceContent("修改", lines).status());
            assertEquals(PurchaseRequestStatus.PENDING_APPROVAL, request.submit().status());
        }
        var pending = new PurchaseRequest("原因", lines, PurchaseRequestStatus.PENDING_APPROVAL);
        assertThrows(IllegalStateException.class, pending::submit);
        assertThrows(IllegalStateException.class, () -> pending.replaceContent("修改", lines));
    }

    @Test
    void statusCapabilitiesForSupplement() {
        for (var status : PurchaseRequestStatus.values()) {
            boolean accepts = status == PurchaseRequestStatus.APPROVED
                || status == PurchaseRequestStatus.SUPPLEMENT_REQUIRED;
            assertEquals(accepts, status.acceptsSupplement());
            assertEquals(status == PurchaseRequestStatus.SUPPLEMENT_REQUIRED, status.canConfirmSupplement());
        }
    }

    @Test
    void resubmitRequiresAllSupplementRequestsCompleted() {
        var lines = List.of(new PurchaseRequestItem("物品", null, BigDecimal.ONE, "台"));
        var request = new PurchaseRequest("原因", lines, PurchaseRequestStatus.SUPPLEMENT_REQUIRED);
        SupplementRequest pending = SupplementRequest.pending(1L, 9001L, "evt-1", "缺少规格", "[]");
        SupplementRequest completed = pending.complete(LocalDateTime.of(2026, 12, 22, 10, 0));

        assertThrows(IllegalStateException.class, () -> request.submit(List.of(completed, pending)));
        assertThrows(IllegalArgumentException.class, () -> request.submit(null));
        assertEquals(PurchaseRequestStatus.SUPPLEMENT_REQUIRED, request.status());
        assertEquals(PurchaseRequestStatus.PENDING_APPROVAL, request.submit(List.of(completed)).status());

        var draft = new PurchaseRequest("原因", lines, PurchaseRequestStatus.DRAFT);
        assertThrows(IllegalStateException.class, () -> draft.submit(List.of(pending)));
    }
}