# 企业内部采购管理系统

基于 Java 17 和 Spring Cloud Alibaba 的采购管理系统骨架。业务覆盖申请审批、供应商管理、采购订单、收货验收及财务付款登记。当前尚未实现业务接口和业务表。

## 业务与服务

| 模块 | 职责 | 端口 |
| --- | --- | --- |
| procurement-request-service | 采购申请、审批、补充要求 | 8081 |
| procurement-supplier-service | 供应商档案、准入及合作状态 | 8082 |
| procurement-purchase-service | 报价选商、订单、收货验收 | 8083 |
| procurement-finance-service | 发票核对、应付确认、付款登记 | 8084 |

需求审批通过后异步通知采购，采购可异步提出补充要求。采购同步查询供应商资格，履约完成后异步通知财务，财务同步查询采购事实。实际付款在系统外完成。

## 技术栈

Java 17、Maven 3.9、Spring Boot 4.0.0、Spring Cloud 2025.1.0、Spring Cloud Alibaba 2025.1.0.0、MyBatis-Plus 3.5.19、OpenFeign、Spring AMQP、RabbitMQ、MySQL 8.4、Flyway、Nacos 服务发现、JUnit 5 和 Spring Boot Test。Redis 仅保留基础设施用途。具体业务规则与消息契约待确认。

## 工程结构

根 pom.xml 管理模块及依赖版本。四个服务分别构建和运行，各自拥有独立数据库。需求服务采用 interfaces、application、domain、infrastructure 轻量分层。

## 环境准备

安装 Java 17、Maven 3.9 和 Docker Compose。准备 MySQL、RabbitMQ 和 Nacos 服务发现环境。默认数据库为 procurement_request、procurement_supplier、procurement_purchase、procurement_finance。各服务的 application.yml 提供本地连接默认值，可通过环境变量覆盖。

真实本地连接信息放在各服务的 `application-local.yml` 中：将同目录的 `application-local.yml.example` 复制为 `application-local.yml` 并填写。启动时激活 `local` profile（设置环境变量 `SPRING_PROFILES_ACTIVE=local` 或追加 `--spring.profiles.active=local`）。`application-local.yml` 已被 `.gitignore` 忽略，不要提交。

## 基础设施启动

在包含你维护的 Compose 文件的目录执行

```powershell
docker compose up -d
docker compose ps
```

确保四个数据库已创建，且本地服务可连接。Nacos 地址通过 NACOS_ADDR 设置。Compose 文件由环境维护者提供。

## 构建与测试

```powershell
mvn clean package
```

如果 Maven 默认缓存目录没有写入权限，可使用项目内缓存

```powershell
mvn "-Dmaven.repo.local=.m2/repository" clean package
```

启动上下文测试使用 H2，关闭服务发现和 Flyway，避免构建依赖本地基础设施。实际 MySQL、RabbitMQ 和 Nacos 联调需另行验证。

## 独立启动

先构建，再任选以下命令运行服务

```powershell
java -jar procurement-request-service/target/procurement-request-service-0.1.0-SNAPSHOT.jar
java -jar procurement-supplier-service/target/procurement-supplier-service-0.1.0-SNAPSHOT.jar
java -jar procurement-purchase-service/target/procurement-purchase-service-0.1.0-SNAPSHOT.jar
java -jar procurement-finance-service/target/procurement-finance-service-0.1.0-SNAPSHOT.jar
```

健康检查地址为各服务端口的 /actuator/health。数据库连接可通过 DB_URL、DB_USERNAME、DB_PASSWORD 覆盖，消息连接可通过 RABBITMQ_HOST、RABBITMQ_PORT、RABBITMQ_USERNAME、RABBITMQ_PASSWORD 覆盖。

## 设计资料

见 [docs](docs/) 中的功能需求、微服务初步设计和服务协作设计。审批规则、拆单控制、验收差异和财务匹配规则仍待细化。
