package com.enterprise.procurement.request.infrastructure.persistence.dataobject;

import java.time.LocalDateTime;

/** 详情查询用：审批记录关联任务节点信息。 */
public class ApprovalRecordDetailDO {
    private Long id;
    private Long approvalTaskId;
    private Integer nodeOrder;
    private String nodeCode;
    private String nodeName;
    private Long approverId;
    private String approverName;
    private String result;
    private String comment;
    private LocalDateTime approvedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getApprovalTaskId() { return approvalTaskId; }
    public void setApprovalTaskId(Long approvalTaskId) { this.approvalTaskId = approvalTaskId; }
    public Integer getNodeOrder() { return nodeOrder; }
    public void setNodeOrder(Integer nodeOrder) { this.nodeOrder = nodeOrder; }
    public String getNodeCode() { return nodeCode; }
    public void setNodeCode(String nodeCode) { this.nodeCode = nodeCode; }
    public String getNodeName() { return nodeName; }
    public void setNodeName(String nodeName) { this.nodeName = nodeName; }
    public Long getApproverId() { return approverId; }
    public void setApproverId(Long approverId) { this.approverId = approverId; }
    public String getApproverName() { return approverName; }
    public void setApproverName(String approverName) { this.approverName = approverName; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
}
