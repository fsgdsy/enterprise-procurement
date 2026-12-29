package com.enterprise.procurement.purchase;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 采购模块测试专用启动配置，扫描采购、需求、身份与公共模块。 */
@SpringBootApplication(scanBasePackages = {
    "com.enterprise.procurement.purchase",
    "com.enterprise.procurement.request",
    "com.enterprise.procurement.identity",
    "com.enterprise.procurement.common"
})
@MapperScan({
    "com.enterprise.procurement.purchase.infrastructure.persistence.mapper",
    "com.enterprise.procurement.request.infrastructure.persistence.mapper",
    "com.enterprise.procurement.identity.infrastructure.persistence.mapper"
})
public class PurchaseTestApplication {
}
