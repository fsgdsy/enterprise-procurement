package com.enterprise.procurement.request;

import com.enterprise.procurement.request.domain.model.ApprovalChain;
import com.enterprise.procurement.request.infrastructure.config.FixedApprovalChainConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FixedApprovalChainConfigurationTests {
    @Test
    void fixedChainHasThreeOrderedNodesWithApprovers() {
        ApprovalChain chain = new FixedApprovalChainConfiguration().approvalChain();

        assertEquals(3, chain.nodes().size());
        assertEquals("DEPT_MANAGER", chain.nodes().get(0).nodeCode());
        assertEquals("部门主管", chain.nodes().get(0).nodeName());
        assertEquals(2002L, chain.nodes().get(0).approverId());
        assertEquals("李主管", chain.nodes().get(0).approverName());
        assertEquals("DEPT_HEAD", chain.nodes().get(1).nodeCode());
        assertEquals(2003L, chain.nodes().get(1).approverId());
        assertEquals("COMPANY_HEAD", chain.nodes().get(2).nodeCode());
        assertEquals(2004L, chain.nodes().get(2).approverId());
    }
}
