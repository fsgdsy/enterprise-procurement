package com.enterprise.procurement.request.domain.model;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** 第一版固定审批链：所有申请按相同节点顺序审批，每个节点一个审批人。 */
public record ApprovalChain(List<ApprovalChainNode> nodes) {

    public ApprovalChain {
        if (nodes == null || nodes.isEmpty() || nodes.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("审批链不能为空");
        }
        nodes = List.copyOf(nodes);
        Set<String> codes = new HashSet<>();
        for (ApprovalChainNode node : nodes) {
            if (!codes.add(node.nodeCode())) {
                throw new IllegalArgumentException("审批节点编码不能重复：" + node.nodeCode());
            }
        }
    }
}
