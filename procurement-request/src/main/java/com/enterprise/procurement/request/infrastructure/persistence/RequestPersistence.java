package com.enterprise.procurement.request.infrastructure.persistence;

import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.model.PurchaseRequest;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.domain.model.SupplementRequest;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestItemDO;
import com.enterprise.procurement.request.infrastructure.persistence.mapper.PurchaseRequestItemMapper;
import com.enterprise.procurement.request.infrastructure.persistence.mapper.PurchaseRequestMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * 内部事务持久化操作。调用方须在身份方案完成后负责申请归属校验。
 * 此类不作为 HTTP 接口直接暴露。
 */
@Repository
public class RequestPersistence {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private final PurchaseRequestMapper requests;
    private final PurchaseRequestItemMapper items;
    private final RequestNumberGenerator numbers;

    public RequestPersistence(PurchaseRequestMapper requests, PurchaseRequestItemMapper items,
                              RequestNumberGenerator numbers) {
        this.requests = requests;
        this.items = items;
        this.numbers = numbers;
    }

    @Transactional(readOnly = true)
    public Long findApplicantId(Long id) {
        return requireHeader(id).getApplicantId();
    }

    @Transactional(readOnly = true)
    public PurchaseRequestDO findHeader(Long id) {
        return requireHeader(id);
    }

    @Transactional(readOnly = true)
    public List<PurchaseRequestItem> findItems(Long id) {
        requireHeader(id);
        return items.selectList(
                new QueryWrapper<PurchaseRequestItemDO>().eq("purchase_request_id", id))
            .stream().map(line -> new PurchaseRequestItem(line.getItemName(), line.getSpecification(),
                line.getQuantity(), line.getUnit())).toList();
    }

    @Transactional(readOnly = true)
    public long countByApplicantId(Long applicantId, PurchaseRequestStatus status) {
        return requests.countByApplicantId(applicantId, status == null ? null : status.name());
    }

    @Transactional(readOnly = true)
    public List<PurchaseRequestDO> findPageByApplicantId(Long applicantId, PurchaseRequestStatus status,
                                                         int offset, int limit) {
        return requests.findPageByApplicantId(applicantId, status == null ? null : status.name(), limit, offset);
    }

    @Transactional
    public Long create(PurchaseRequestDO header, PurchaseRequest draft) {
        if (draft.status() != PurchaseRequestStatus.DRAFT) {
            throw new IllegalStateException("新申请必须为草稿");
        }
        LocalDateTime now = now();
        header.setId(null);
        header.setRequestNo(numbers.next());
        header.setReason(draft.reason());
        header.setStatus(draft.status().name());
        header.setVersion(0);
        header.setSubmittedAt(null);
        header.setCreatedAt(now);
        header.setUpdatedAt(now);
        requests.insert(header);
        insertItems(header.getId(), draft.items(), now);
        return header.getId();
    }

    @Transactional
    public void replace(Long id, String reason, List<PurchaseRequestItem> newItems) {
        PurchaseRequestDO header = requireHeader(id);
        PurchaseRequest current = loadContent(header);
        PurchaseRequest replacement = current.replaceContent(reason, newItems);
        LocalDateTime now = now();
        if (requests.updateContent(id, header.getVersion(), header.getStatus(), replacement.reason(), now) != 1) {
            throw new RequestWriteConflictException();
        }
        // 主表条件更新成功后才替换明细，任何写入失败均回滚整笔事务。
        items.delete(new QueryWrapper<PurchaseRequestItemDO>().eq("purchase_request_id", id));
        insertItems(id, replacement.items(), now);
    }

    @Transactional
    public void submit(Long id, List<SupplementRequest> supplements) {
        PurchaseRequestDO header = requireHeader(id);
        loadContent(header).submit(supplements);
        if (requests.submit(id, header.getVersion(), header.getStatus(), now()) != 1) {
            throw new RequestWriteConflictException();
        }
    }

    @Transactional
    public void changeStatus(Long id, PurchaseRequestStatus expectedStatus,
                             PurchaseRequestStatus targetStatus, Integer version) {
        if (requests.updateStatus(id, version, expectedStatus.name(), targetStatus.name(), now()) != 1) {
            throw new RequestWriteConflictException();
        }
    }

    @Transactional
    public void markSupplementRequired(Long id, LocalDateTime now) {
        if (requests.markSupplementRequired(id, now) != 1) {
            throw new RequestWriteConflictException();
        }
    }

    private PurchaseRequestDO requireHeader(Long id) {
        PurchaseRequestDO header = requests.selectById(id);
        if (header == null) {
            throw new RequestNotFoundException();
        }
        return header;
    }

    private PurchaseRequest loadContent(PurchaseRequestDO header) {
        List<PurchaseRequestItem> lines = items.selectList(
            new QueryWrapper<PurchaseRequestItemDO>().eq("purchase_request_id", header.getId()))
            .stream().map(line -> new PurchaseRequestItem(line.getItemName(), line.getSpecification(),
                line.getQuantity(), line.getUnit())).toList();
        return new PurchaseRequest(header.getReason(), lines, PurchaseRequestStatus.valueOf(header.getStatus()));
    }

    private void insertItems(Long id, List<PurchaseRequestItem> lines, LocalDateTime now) {
        for (PurchaseRequestItem line : lines) {
            PurchaseRequestItemDO row = new PurchaseRequestItemDO();
            row.setPurchaseRequestId(id);
            row.setItemName(line.itemName());
            row.setSpecification(line.specification());
            row.setQuantity(line.quantity());
            row.setUnit(line.unit());
            row.setCreatedAt(now);
            items.insert(row);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(BUSINESS_ZONE);
    }
}