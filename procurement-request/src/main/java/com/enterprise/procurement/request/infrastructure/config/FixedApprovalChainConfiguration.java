package com.enterprise.procurement.request.infrastructure.config;

import com.enterprise.procurement.request.domain.model.ApprovalChain;
import com.enterprise.procurement.request.domain.model.ApprovalChainNode;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 第一版固定审批链配置：部门主管 → 部门负责人 → 公司负责人。
 * 审批人及姓名为开发阶段固定配置，正式环境接入用户资料后替换。
 */
@Configuration
public class FixedApprovalChainConfiguration {

    @Bean
    public ApprovalChain approvalChain() {
        return new ApprovalChain(List.of(
            new ApprovalChainNode("DEPT_MANAGER", "部门主管", 2002L, "李主管"),
            new ApprovalChainNode("DEPT_HEAD", "部门负责人", 2003L, "王部长"),
            new ApprovalChainNode("COMPANY_HEAD", "公司负责人", 2004L, "赵总")
        ));
    }
}
