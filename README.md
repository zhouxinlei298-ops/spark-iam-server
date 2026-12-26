# spark-iam-server

> Spark统一认证管理平台 后端服务（Spring Boot + Dubbo 的多模块 Maven 项目，遵循 DDD）

`spark-iam-server` 是Spark统一认证管理平台的**后端**，对外提供 OAuth2/OIDC 认证、社交登录、MFA（基于 JAP），以及用户 / 角色 / 企业 / 系统管理等能力；同时通过 Dubbo 暴露 RPC 服务供内部微服务调用。配套前端管理后台为 [`spark-user-web`](../spark-user-web)（Vue 3 + TypeScript）。

> Maven groupId 为 `com.github.sparkzxl`，可执行 Jar 的服务名为 `spark-iam-server`。

## 技术栈

- **运行时**：Java 8 · Spring Boot 2.7.18
- **Web 容器**：Undertow（生产 `localization` profile 切换为 TongWeb）
- **微服务**：Dubbo 3.x（RPC）· Nacos（服务发现 + 配置中心）· Sentinel（限流熔断）
- **认证与授权**：SparkIAM（OAuth2 / OIDC 协议、Token、SSO、MFA）· JustAuth（社交身份源适配）
- **数据层**：MyBatis Plus · MapStruct（Bean 映射，与 Lombok 集成）· sparkzxl-cache-starter（缓存抽象）
- **缓存 / 会话**：Redis
- **数据库**：MySQL（脚本只维护一种方言）；KingbaseES / PostgreSQL 部署由 MySQL 结构一次性重建，不维护独立脚本
- **构建**：Maven（私服地址统一收口于 Maven settings.xml，不在 pom 中声明）

## 模块结构

| 模块 | 说明 |
|------|------|
| `authorization-server` | **主应用**：OAuth2/OIDC 授权服务器与 OIDC Provider，承载认证交互、SSO、MFA、身份联邦运行时及管理面 |
| `user-web-bff` | 面向 `spark-user-web` 的 BFF 运行时，管理应用 Session 与 OIDC Client Flow |
| `integrations` | User Center SDK：`administration-api` 管理面稳定协议无关契约，Administration HTTP/Dubbo Client 和 Spring Boot Starter |
| `shared-kernel` | 跨模块稳定值对象与常量 |
| `security-crypto` | 运行期用途化 AES/HMAC 加密基础设施与密钥清理工具 |
| `data-protection-adapter` | 数据保护（字段加解密、脱敏、批量任务）适配模块 |
| `code-generator` | MyBatis Plus + FreeMarker 代码生成器（实体 / Mapper / Service） |

## 环境要求

- **JDK** 1.8
- **Maven**（依赖经私服解析，地址在 Maven settings.xml 中配置）
- **依赖中间件**：Nacos、Redis、MySQL（KingbaseES / PostgreSQL 由 MySQL 结构重建）

## 快速开始

```bash
# 构建整个多模块项目
mvn clean install

# 跳过测试构建
mvn clean install -DskipTests

# 运行主应用 authorization-server（默认 HTTP 端口 8701）
cd authorization-server && mvn spring-boot:run

# 构建授权服务器及其反应堆依赖
mvn -pl authorization-server -am clean package

# 生产打包：localization profile（使用 TongWeb 替代 Undertow）
cd authorization-server && mvn clean package -Plocalization

```

- 入口类：`com.github.sparkzxl.oauth.bootstrap.IamServerApplication`（位于 `authorization-server`）
- 默认 HTTP 端口：**8701**（见 `authorization-server/src/main/resources/bootstrap.yml`）

## 架构（authorization-server，DDD 分层）

`authorization-server` 分为 `authorization`（协议、认证交互、SSO、MFA、身份联邦）和
`administration`（身份、组织、权限、应用、身份源管理）两个子域；各子域内按
`interfaces`、`application`、`domain`、`infrastructure` 分层。

- **接口层 `interfaces/`** —— REST 控制器、Dubbo/HTTP 适配与外部 API 客户端
- **应用层 `application/`** —— 用例编排、事件处理和领域对象之间的协作
- **领域层 `domain/`** —— 业务规则、值对象、仓储接口和稳定 Port
- **基础设施层 `infrastructure/`** —— MyBatis Plus 仓储实现、Spring 配置、定时任务、拦截器及外部系统适配

关键设计：

- **多租户**：实体含 `TenantId`，通过 `RequestLocalContextHolder.getTenantId()` 取上下文，经 Header `BaseContextConstants.TENANT_ID` 传递。
- **仓储模式**：接口在 `domain/`，MyBatis Plus 实现在 `infrastructure/`，缓存经 `sparkzxl-cache-starter` 抽象。
- **Dubbo 服务暴露**：适配位于授权服务器的接口层；外部调用方通过 `integrations/administration-client-dubbo` 和 `integrations/administration-api` 的稳定契约访问，不能重新引入已删除的 `user-dubbo-client`。
- **事件驱动**：基于 Spring 事件机制处理登录、缓存等横切关注点。

## 配置

- **环境 Profile**：`dev` / `test` / `local` / `localization`（生产，TongWeb）
- **配置加载顺序**：`bootstrap.yml` → `bootstrap-{profile}.yml` → Nacos 共享配置（`redis.yaml`、`resilience4j.yaml`、`common-alarm.yaml`、`api-docking-sdk.yaml`、`sentinel-degrade-rule.yaml`）
- **Seata 兼容键**：`seata.enabled` 仅兼容旧部署物料，默认 `false`，不再支持启用 Seata。
- **Dubbo**：协议 `dubbo`（端口从 20880 自增），注册中心与元数据中心均为 Nacos，服务扫描 `com.github.sparkzxl.oauth.interfaces.dubbo`，按 `spring.profiles.active` 做 Tag 环境隔离。

- **宿主专属配置命名空间**：授权服务器、社交登录与 IAM 可观测性分别使用 `apollo.authorization-server.*`、`spark.iam.social-login.*`、`apollo.iam-observability.*`。旧 `oauth-server.*`、`social-login.*`、`iam-observability.*` 键不再兼容读取，必须在发布前通过 Nacos 一次性迁移并删除旧键。

## 数据库脚本

`scripts/sql/v1/` 是本服务唯一的数据库脚本目录，只维护 MySQL 方言，并与 `execution-manifest.json` 一一对应；
`REQUIRED` 脚本按 step 顺序执行，`MANUAL` 脚本必须人工确认后单独执行并留存执行记录。

## 构建 / 部署

- 打包类型：`jar`（见 `properties.yaml`：`buildType: maven` / `srvType: jar`）。
- `localization` profile 产出适配国产化（TongWeb）的可部署 jar。
- 仓库内无 Dockerfile / CI 配置；容器化与流水线由外部平台负责。

## 文档

- 给 AI 助手的开发指南：[AGENTS.md](AGENTS.md)
- [文档知识库](docs/knowledge-base/README.md)：架构、实施方案与数据库脚本的统一入口
- [OAuth Server DDD 契约](docs/knowledge-base/04-oauth-server-ddd-contract.md)：OAuth/OIDC、BFF、会话、管理 API、模块边界和 ADR 决策的权威参考
- 数据库脚本：`scripts/sql/`
- 开源协议：`LICENSE`

## 关联项目

- 前端管理后台：[`spark-user-web`](../spark-user-web) —— Vue 3 + TypeScript，开发时把 `/api` 代理到本服务（端口 8701）。
