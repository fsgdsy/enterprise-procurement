package com.enterprise.procurement.request.infrastructure.persistence;

import com.enterprise.procurement.request.domain.enums.SupplementRequestStatus;
import com.enterprise.procurement.request.domain.model.SupplementRequest;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.SupplementRequestDO;
import com.enterprise.procurement.request.infrastructure.persistence.mapper.SupplementRequestMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class SupplementPersistence {
    private final SupplementRequestMapper supplements;

    public SupplementPersistence(SupplementRequestMapper supplements) {
        this.supplements = supplements;
    }

    @Transactional(readOnly = true)
    public List<SupplementRequest> findByRequestId(Long purchaseRequestId) {
        return supplements.findByPurchaseRequestId(purchaseRequestId).stream()
            .map(SupplementPersistence::toDomain).toList();
    }

    @Transactional(readOnly = true)
    public Optional<SupplementRequest> findById(Long id) {
        SupplementRequestDO row = supplements.selectById(id);
        return row == null ? Optional.empty() : Optional.of(toDomain(row));
    }

    @Transactional(readOnly = true)
    public Optional<SupplementRequest> findBySourceEventId(String sourceEventId) {
        SupplementRequestDO row = supplements.findBySourceEventId(sourceEventId);
        return row == null ? Optional.empty() : Optional.of(toDomain(row));
    }

    @Transactional
    public void insert(SupplementRequest supplement, LocalDateTime now) {
        SupplementRequestDO row = new SupplementRequestDO();
        row.setPurchaseRequestId(supplement.purchaseRequestId());
        row.setProcurementTaskId(supplement.procurementTaskId());
        row.setSourceEventId(supplement.sourceEventId());
        row.setReason(supplement.reason());
        row.setMissingItems(supplement.missingItems());
        row.setStatus(supplement.status().name());
        row.setCompletedAt(supplement.completedAt());
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        supplements.insert(row);
    }

    @Transactional
    public void complete(Long id, LocalDateTime now) {
        if (supplements.completePending(id, now) != 1) {
            throw new RequestWriteConflictException();
        }
    }

    private static SupplementRequest toDomain(SupplementRequestDO row) {
        return new SupplementRequest(row.getId(), row.getPurchaseRequestId(), row.getProcurementTaskId(),
            row.getSourceEventId(), row.getReason(), row.getMissingItems(),
            SupplementRequestStatus.valueOf(row.getStatus()), row.getCompletedAt());
    }
}
