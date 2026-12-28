package com.enterprise.procurement.request;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 需求模块测试专用启动配置，仅扫描需求模块、身份模块与公共模块。 */
@SpringBootApplication(scanBasePackages = {
    "com.enterprise.procurement.request",
    "com.enterprise.procurement.identity",
    "com.enterprise.procurement.common"
})
@MapperScan({
    "com.enterprise.procurement.request.infrastructure.persistence.mapper",
    "com.enterprise.procurement.identity.infrastructure.persistence.mapper"
})
public class RequestTestApplication {
}
