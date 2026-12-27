package com.enterprise.procurement.request.domain.model;

/** 固定审批链中的一个节点定义，包含审批人快照。 */
public record ApprovalChainNode(
    String nodeCode,
    String nodeName,
    Long approverId,
    String approverName) {

    public ApprovalChainNode {
        if (nodeCode == null || nodeCode.isBlank() || nodeCode.length() > 32) {
            throw new IllegalArgumentException("节点编码不能为空且不能超过32个字符");
        }
        if (nodeName == null || nodeName.isBlank() || nodeName.length() > 64) {
            throw new IllegalArgumentException("节点名称不能为空且不能超过64个字符");
        }
        if (approverId == null || approverId <= 0) {
            throw new IllegalArgumentException("审批人 ID 不合法");
        }
        if (approverName == null || approverName.isBlank() || approverName.length() > 64) {
            throw new IllegalArgumentException("审批人姓名不能为空且不能超过64个字符");
        }
    }
}
