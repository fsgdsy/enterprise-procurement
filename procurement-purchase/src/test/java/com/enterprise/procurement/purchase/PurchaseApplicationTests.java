package com.enterprise.procurement.purchase;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** 采购模块测试启动上下文验证。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:purchase;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.flyway.enabled=false",
    "outbox.sender.enabled=false",
    "messaging.supplement-required.listener-auto-startup=false",
    "messaging.purchase.request-approved.listener-auto-startup=false"
})
class PurchaseApplicationTests {

    /** 验证采购模块与依赖模块的 Spring 上下文可以正常启动。 */
    @Test
    void contextLoads() {
    }
}
