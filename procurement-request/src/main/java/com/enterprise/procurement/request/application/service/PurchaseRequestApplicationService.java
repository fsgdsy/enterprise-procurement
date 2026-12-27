package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.application.identity.Role;
import com.enterprise.procurement.request.application.identity.UserAccount;
import com.enterprise.procurement.request.application.identity.UserDirectory;
import com.enterprise.procurement.request.domain.enums.ApprovalResult;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.model.ApprovalChain;
import com.enterprise.procurement.request.domain.model.ApprovalChainNode;
import com.enterprise.procurement.request.domain.model.ApprovalProcessInstance;
import com.enterprise.procurement.request.domain.model.PurchaseRequest;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.domain.model.SupplementRequest;
import com.enterprise.procurement.request.infrastructure.persistence.ApprovalPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.SupplementPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalRecordDetailDO;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 采购申请创建、修改、提交及审批进度查询用例编排。 */
@Service
public class PurchaseRequestApplicationService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final RequestPersistence persistence;
    private final ApprovalPersistence approvalPersistence;
    private final SupplementPersistence supplementPersistence;
    private final ApprovalChain approvalChain;
    private final UserDirectory userDirectory;

    public PurchaseRequestApplicationService(RequestPersistence persistence,
                                             ApprovalPersistence approvalPersistence,
                                             SupplementPersistence supplementPersistence,
                                             ApprovalChain approvalChain,
                                             UserDirectory userDirectory) {
        this.persistence = persistence;
        this.approvalPersistence = approvalPersistence;
        this.supplementPersistence = supplementPersistence;
        this.approvalChain = approvalChain;
        this.userDirectory = userDirectory;
    }

    public PurchaseRequestCreated create(String reason, List<PurchaseRequestItem> items, CurrentUser currentUser) {
        PurchaseRequest draft = PurchaseRequest.draft(reason, items);
        PurchaseRequestDO header = new PurchaseRequestDO();
        header.setApplicantId(currentUser.userId());
        header.setApplicantName(currentUser.username());
        header.setDepartmentId(currentUser.departmentId());
        header.setDepartmentName(currentUser.departmentName());
        Long id = persistence.create(header, draft);
        return new PurchaseRequestCreated(id, header.getRequestNo(), draft.status());
    }

    public void replace(Long id, String reason, List<PurchaseRequestItem> items, CurrentUser currentUser) {
        requireOwner(id, currentUser);
        persistence.replace(id, reason, items);
    }

    @Transactional
    public PurchaseRequestStatus submit(Long id, CurrentUser currentUser) {
        requireOwner(id, currentUser);
        validateApprovers();
        List<SupplementRequest> supplements = supplementPersistence.findByRequestId(id);
        persistence.submit(id, supplements);
        approvalPersistence.startRound(id, approvalChain, LocalDateTime.now(BUSINESS_ZONE));
        return PurchaseRequestStatus.PENDING_APPROVAL;
    }

    @Transactional(readOnly = true)
    public PagedResult<PurchaseRequestSummary> list(CurrentUser currentUser, String status, int page, int size) {
        PageQuery query = new PageQuery(page, size);
        PurchaseRequestStatus filter = parseStatus(status);
        long total = persistence.countByApplicantId(currentUser.userId(), filter);
        List<PurchaseRequestSummary> items = total == 0
            ? List.of()
            : persistence.findPageByApplicantId(currentUser.userId(), filter, query.offset(), query.size())
                .stream()
                .map(row -> new PurchaseRequestSummary(row.getId(), row.getRequestNo(), row.getReason(),
                    PurchaseRequestStatus.valueOf(row.getStatus()), row.getSubmittedAt(), row.getCreatedAt()))
                .toList();
        return new PagedResult<>(items, total, query.page(), query.size());
    }

    @Transactional(readOnly = true)
    public PurchaseRequestDetail detail(Long id, CurrentUser currentUser) {
        Long applicantId = persistence.findApplicantId(id);
        if (!applicantId.equals(currentUser.userId())
            && !(currentUser.hasRole(Role.APPROVER)
                && approvalPersistence.isApproverOfRequest(id, currentUser.userId()))) {
            throw new ForbiddenException("无权查看该采购申请");
        }
        PurchaseRequestDO header = persistence.findHeader(id);
        List<PurchaseRequestItem> items = persistence.findItems(id);
        List<ApprovalRecordDetail> records = approvalPersistence.findRecordDetails(id).stream()
            .map(PurchaseRequestApplicationService::toRecordDetail).toList();
        List<SupplementRequest> supplements = supplementPersistence.findByRequestId(id);
        ApprovalProcessInstance latestApproval = approvalPersistence.findLatestProcess(id).orElse(null);
        return new PurchaseRequestDetail(header.getId(), header.getRequestNo(), header.getApplicantId(),
            header.getApplicantName(), header.getDepartmentId(), header.getDepartmentName(), header.getReason(),
            PurchaseRequestStatus.valueOf(header.getStatus()), header.getSubmittedAt(), items,
            records, supplements, latestApproval);
    }

    private static PurchaseRequestStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return PurchaseRequestStatus.valueOf(status);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("申请状态不合法：" + status);
        }
    }

    private void validateApprovers() {
        for (ApprovalChainNode node : approvalChain.nodes()) {
            UserAccount account = userDirectory.findById(node.approverId())
                .orElseThrow(() -> new IllegalArgumentException("审批人未配置或不存在：" + node.approverId()));
            if (!account.roles().contains(Role.APPROVER)) {
                throw new IllegalArgumentException("配置的审批人不具备审批角色：" + node.approverId());
            }
        }
    }

    private void requireOwner(Long id, CurrentUser currentUser) {
        Long applicantId = persistence.findApplicantId(id);
        if (!applicantId.equals(currentUser.userId())) {
            throw new RequestNotOwnedException();
        }
    }

    private static ApprovalRecordDetail toRecordDetail(ApprovalRecordDetailDO row) {
        return new ApprovalRecordDetail(row.getId(), row.getApprovalTaskId(), row.getNodeOrder(),
            row.getNodeCode(), row.getNodeName(), row.getApproverId(), row.getApproverName(),
            ApprovalResult.valueOf(row.getResult()), row.getComment(), row.getApprovedAt());
    }
}
