package com.enterprise.procurement.supplier;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:supplier;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.flyway.enabled=false",
    "spring.cloud.nacos.discovery.enabled=false",
    "spring.cloud.discovery.enabled=false"
})
class SupplierApplicationTests {
    @Test
    void contextLoads() {
    }
}
