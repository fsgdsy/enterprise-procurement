package com.enterprise.procurement.request;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 需求模块测试专用启动配置，仅扫描需求模块与公共模块。 */
@SpringBootApplication(scanBasePackages = {
    "com.enterprise.procurement.request",
    "com.enterprise.procurement.common"
})
public class RequestTestApplication {
}
