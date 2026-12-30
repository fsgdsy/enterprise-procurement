package com.enterprise.procurement.request;

import com.enterprise.procurement.request.domain.enums.SupplementRequestStatus;
import com.enterprise.procurement.request.domain.model.SupplementRequest;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SupplementRequestDomainTests {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 10, 0);

    @Test
    void pendingSupplementValidatesRequiredFields() {
        assertThrows(IllegalArgumentException.class,
            () -> SupplementRequest.pending(null, 9001L, "缺少规格", "[]"));
        assertThrows(IllegalArgumentException.class,
            () -> SupplementRequest.pending(1L, 0L, "缺少规格", "[]"));
        assertThrows(IllegalArgumentException.class,
            () -> SupplementRequest.pending(1L, 9001L, " ", "[]"));
        assertThrows(IllegalArgumentException.class,
            () -> SupplementRequest.pending(1L, 9001L, "", "[]"));
        assertThrows(IllegalArgumentException.class,
            () -> SupplementRequest.pending(1L, 9001L, "缺少规格", null));
        assertThrows(IllegalArgumentException.class,
            () -> SupplementRequest.pending(1L, 9001L, "a".repeat(501), "[]"));

        SupplementRequest pending = SupplementRequest.pending(1L, 9001L, "缺少规格", "[]");
        assertNull(pending.id());
        assertEquals(SupplementRequestStatus.PENDING, pending.status());
        assertNull(pending.completedAt());
    }

    @Test
    void completeWritesCompletedAtOnlyOnce() {
        SupplementRequest pending = SupplementRequest.pending(1L, 9001L, "缺少规格", "[]");

        SupplementRequest completed = pending.complete(NOW);
        assertEquals(SupplementRequestStatus.COMPLETED, completed.status());
        assertEquals(NOW, completed.completedAt());
        assertEquals(SupplementRequestStatus.PENDING, pending.status());

        assertThrows(IllegalStateException.class, () -> completed.complete(NOW.plusHours(1)));
        assertThrows(IllegalArgumentException.class, () -> pending.complete(null));

        assertThrows(IllegalArgumentException.class, () -> new SupplementRequest(
            1L, 1L, 9001L, "缺少规格", "[]", SupplementRequestStatus.COMPLETED, null));
        assertThrows(IllegalArgumentException.class, () -> new SupplementRequest(
            1L, 1L, 9001L, "缺少规格", "[]", SupplementRequestStatus.PENDING, NOW));
    }
}
