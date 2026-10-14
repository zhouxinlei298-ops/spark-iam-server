# SparkIAM 产品化 ST0 基线与决策门禁

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 状态 | ST0 evidence package complete；本地可处理阻塞项已清零。ST1 仅剩外部证据/签署门禁，ADR-01/02/04 保持 Proposed，未冒充 Accepted |
| 日期 | 2026-08-14 |
| 范围 | ST0 证据包与测试基线；另包含用户明确授权后的阻塞收敛：BFF 租户切换、Token TTL fail-closed、Web/BFF correlation 合同和 Java 8 headless 测试执行模式。CI 不作为 ST0 必需交付或放行门禁。不实现 ST1 SecurityDomainRef/ProtocolPolicy/Key 生命周期/通用安全 Outbox，不修改数据库脚本 |
| 关联总计划 | [SparkIAM 产品化扩展与治理实施计划](spark-iam-productization-roadmap.md) |
| 代码基线 | apollo-user-center f72cd2f920f4af8c5a5a51abf2958c0c30dd0742；spark-iam 087fe316f74c33a0da7f9f69a9af4bd458ceaf03；apollo-user-web 894f067ebc7d976d77cbc951f5b641c35f347f32。上述为实现证据基线；Apollo 工作区仍保留与本报告无关的用户/并行修改，本文不纳入其内容 |

## 执行摘要

SparkIAM 以 OauthContext(clientId, source, attributes) 作为跨协议上下文。Apollo 使用字符串属性 tenantId，将其桥接到 RequestLocalContextHolder 和 MDC。授权请求、已认证客户端和 interaction 恢复均有专用 resolver，binder 会恢复 ThreadLocal，因此 ST1 可以渐进迁移。

但注册客户端快照中租户键为 tenant_id，resolver 再转换为 tenantId；Flow Session 仍序列化通用 attributes。安全域尚未类型化，存在属性键混淆、重复解析、敏感属性持久化和异步线程上下文丢失风险。公共客户端 PKCE S256、private_key_jwt、应用 TTL、Scope consent、MFA/ACR、租户 SSO 和 Flow 版本固定已有代码/测试证据。

SparkIAM 与 Apollo 的当前版本号已经同步为 0.1.0-SNAPSHOT；版本号对齐不是 ST1 阻塞。后续必须把同一 SparkIAM Git SHA 发布为可追溯、不可变的候选版本，Apollo 再只引用该版本。Apollo Java 8 headless 测试命令、Web 类型/规格测试和 Web/BFF/Administration correlation 合同已在当前工作树通过；Web BFF 租户切换已按“仅 master 租户且 userType=master 的用户可切换”策略修复，Token TTL 也在无有效策略时 fail closed。WP1-WP4 的代码落点、测试层级和回滚约束已在本文形成就绪记录。ST1 仍不能开始实现，剩余门禁只有三项外部证据：ADR-01/02/04 与跨职能签署、可追溯候选 artifact、真实性能基线。

## 当前代码和版本基线

| 项目 | 证据 | 基线结论 |
| --- | --- | --- |
| SparkIAM | [pom.xml](../../../spark-iam/pom.xml) | 0.1.0-SNAPSHOT；Java 8、Spring Boot 2.7.18、javax.servlet。 |
| Apollo 控制面 | [pom.xml](../../pom.xml)、[authorization-server/pom.xml](../../authorization-server/pom.xml) | apollo-user-center 1.0.RELEASE；Java 8、Spring Boot Maven 2.7.9；authorization-server 直接依赖多个 SparkIAM 0.1.0-SNAPSHOT。 |
| Apollo Web | [package.json](../../../apollo-user-web/package.json)、[pnpm-lock.yaml](../../../apollo-user-web/pnpm-lock.yaml) | `vue-admin-arco` 1.0.0；Node/pnpm 基线来自项目指引；无 SparkIAM 前端包依赖，经 BFF 与管理 API 集成。 |
| 产品边界 | [authorization-server](../../authorization-server) | 租户、客户端、Flow、SSO、审计和迁移在 Apollo；SparkIAM 未依赖 Apollo 表、Nacos、MyBatis 或 Dubbo。 |
| 数据迁移 | [SQL 执行顺序](../../scripts/sql/README.md) | MySQL 与 Kingbase 的规范顺序为 01-11。01-02 是 SparkIAM 接入，04-07 是应用能力，09-11 是 Flow/可观测性；未发现 Flyway/Liquibase 自动版本机制。 |
| 功能开关 | [ApolloOauthContextBinder](../../authorization-server/src/main/java/org/apollo/oauth/iam/context/ApolloOauthContextBinder.java)、[ApolloSsoSessionPolicyResolver](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloSsoSessionPolicyResolver.java) | Apollo adapter 的总开关为 spark-iam.enabled=true；租户 SSO 覆盖部署/Nacos 基线且受 hard limit 限制；审计 executor 队列由 oauth-server.event-audit.queue-capacity 校验。没有 ST1 SecurityDomain 或 Policy 开关。 |
| Web/BFF correlation | [http-trace.ts](../../../apollo-user-web/src/utils/http-trace.ts)、[BffCorrelationFilter](../../user-web-bff/src/main/java/org/apollo/oauth/bff/infrastructure/context/BffCorrelationFilter.java)、[RestTemplateBffAdminApiClient](../../user-web-bff/src/main/java/org/apollo/oauth/bff/infrastructure/api/RestTemplateBffAdminApiClient.java) | Web 发送 `X-Correlation-ID`；BFF 对全部 `/bff/*` 生成/校正/回显该单一 header，写入 `CorrelationContext` 并在请求结束清理；Admin API 只转发单个 `[A-Za-z0-9._-]{1,128}` 值，继续过滤浏览器 Authorization、Cookie、CSRF 和 legacy `X-Trace-ID`。 |
| Java 8 测试执行模式 | [pom.xml](../../pom.xml) | Surefire 3.2.5 使用隔离 fork JVM，并通过 argLine 强制 headless；Apollo 测试命令显式使用 Zulu 8。CI 接入不是 ST0 必需交付或放行门禁，后续由部署/CI owner 自行决定。 |

检查时 Apollo/Web 工作树已经包含用户或并行修改，SparkIAM 工作树干净但不恢复其当前 HEAD 已删除的文档。ST0 不回滚、覆盖或把无关修改纳入交付。

## 上下文传播矩阵

### 字段来源

| 字段 | 当前可信来源 | 载体 | 风险 |
| --- | --- | --- | --- |
| clientId | authorize 的 client_id 经 Apollo 快照确认；token 的已认证 RegisteredClient；Flow 的 flowBindingKey | OauthContext.clientId、请求、FlowSession | 四条入口不能接受浏览器重新指定已可信 client。 |
| tenantId | 客户端快照 tenantId；已认证 identity principal；服务端 interaction attributes | Apollo tenantId；注册 client 的 tenant_id；RequestLocal/MDC | 两个键和 Map<String,Object> 字符串化。 |
| subject | AuthenticatedIdentity.principal().subject()，来自登录、MFA、SSO 或 Grant 成功结果 | request attribute、SSO/Flow session、token claim | 异步线程不能只依赖 ThreadLocal。 |
| sessionId | SSO 随机 ID；FlowSession 随机 ID；interaction ID 为独立一次性关联标识 | Cookie/SSO store、Redis Flow key、interaction store | 三种会话不可互换，审计不得记录原文。 |
| correlationId | Web `X-Correlation-ID` 合法值；BFF 缺失或非法时生成 UUID；协议侧沿用 AuthorizationServerCorrelationFilter | [http-trace.ts](../../../apollo-user-web/src/utils/http-trace.ts)、[BffCorrelationFilter](../../user-web-bff/src/main/java/org/apollo/oauth/bff/infrastructure/context/BffCorrelationFilter.java)、[RestTemplateBffAdminApiClient](../../user-web-bff/src/main/java/org/apollo/oauth/bff/infrastructure/api/RestTemplateBffAdminApiClient.java)、request/response header 与 CorrelationContext | legacy `X-Trace-ID`、非法和多值 correlation 不转发；BFF listener 与协议仍分别使用核心 CorrelationContext 与 AuthorizationServerCorrelation 包装，需保持清理负例。 |
| BFF selectedTenantId | 受 CSRF 保护的 `/bff/change-tenant` 请求，且仅当 BFF registration、登录身份原始 tenantId 均为 master 且 `userType=master` | BffSession、下游 tenant 签名 header、RequestLocal、服务端计算的 `can_switch_tenant` | UI 能力位不能作为授权边界；服务端 403 时不保存新 selected tenant。仍需在 ST2 记录 L3 拒绝审计。 |

### 四条链路

| 链路 | 写入、读取、转换 | 持久化和清理 | 防线与风险 |
| --- | --- | --- | --- |
| authorize | [ApolloAuthorizeOauthContextResolver](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloAuthorizeOauthContextResolver.java) 从 client_id 查询并缓存 OAuthClientContextSnapshot，写入 OauthContext(clientId, tenantId)。[ApolloOauthContextBinder](../../authorization-server/src/main/java/org/apollo/oauth/iam/context/ApolloOauthContextBinder.java) 写 OauthContextHolder、RequestLocal 和 MDC。[AuthorizationEndpointFacade](../../../spark-iam/iam-spring-web/src/main/java/com/github/sparkzxl/iam/spring/web/server/interaction/AuthorizationEndpointFacade.java) 建立/恢复 interaction。 | interaction 保存原始 authorize request 和 attributes；scope close 还原 holder/MDC；correlation filter 的 finally 清理 correlation。 | [ApolloSsoTenantIsolationFilter](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloSsoTenantIsolationFilter.java) 比较 client/session tenant，不匹配清 Cookie。tenant 仍是字符串，快照仍会被不同消费者重复读取。 |
| token | HTTP converter 解析 grant/client credential；[AuthenticatedClientOauthContextResolver](../../authorization-server/src/main/java/org/apollo/oauth/iam/context/AuthenticatedClientOauthContextResolver.java) 将 RegisteredClient.attributes 的 tenant_id 转为 tenantId。[ApolloRegisteredClientRepository](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/repository/ApolloRegisteredClientRepository.java) 映射 grants、scope、TTL、JWK。subject 来自授权码、refresh 或扩展 Grant identity。 | 授权码、refresh 与 token 状态由 SparkIAM storage 管理；未发现 correlationId 写入 token state 的证据；binder scope 结束还原上下文。 | tenant 源自已认证 client，不取 header。键转换散落；TTL resolver 异常向上传播，缺失 resolver/provider 或无有效 last-good cache 时 fail closed；尚无类型化 domain 合同。 |
| SSO | [SsoSessionAuthenticationFilter](../../../spark-iam/iam-spring-web/src/main/java/com/github/sparkzxl/iam/spring/web/sso/SsoSessionAuthenticationFilter.java) 从 Cookie 读取 sessionId，恢复 identity 到 request attribute；subject/tenant 来自 principal。[DefaultSsoSessionService](../../../spark-iam/iam-sso/src/main/java/com/github/sparkzxl/iam/sso/DefaultSsoSessionService.java) 创建、轮换、解析、撤销。 | SsoSessionStore 保存 identity；过期、禁用、tenant mismatch remove session，失效时清 Cookie。 | 服务层支持 expectedTenantId，但 web filter 调用不带 expected tenant 的 resolve；Apollo 仅在 authorize 后续 filter 隔离，非 authorize 路径需要 ST1 明确。 |
| Flow Resume | [FlowSession](../../../spark-iam/iam-flow/src/main/java/com/github/sparkzxl/iam/flow/FlowSession.java) 冻结 identity、flowBindingKey、attributes、版本 pin、interactionId；Apollo 显式配置 `spark-iam.flow.session.storage-mode=redis` 后使用 SparkIAM 共享 [RedisFlowSessionStore](../../../spark-iam/iam-redis/src/main/java/com/github/sparkzxl/iam/redis/flow/RedisFlowSessionStore.java)，以短 TTL 保存并由 Lua GET+DEL 原子 consume。[ApolloRequestContextBinder](../../authorization-server/src/main/java/org/apollo/oauth/iam/authentication/infrastructure/flow/ApolloRequestContextBinder.java) 优先 OauthContext，否则退回 RequestLocal。[V2FlowSelectionResolver](../../authorization-server/src/main/java/org/apollo/oauth/iam/authentication/infrastructure/flow/V2FlowSelectionResolver.java) 按 client、tenant、平台、内置基线解析并保留失败语义。 | sessionId 一次性 consume；flowSource/version/definitionHash 固定恢复版本；Redis 异常直接失败，不降级进程内存；scope close 还原 local context。 | 原子消费防 replay；CUSTOM 错误、禁用、歧义、数据源故障和版本摘要不一致均 fail closed。通用 attributes 仍 JSON 持久化，fallback ThreadLocal 是隐式来源，需继续覆盖 Resume tenant/client/session 冲突组合测试。 |

### 控制面补充：Web BFF 管理会话

| 链路 | 写入、读取、转换 | 持久化和清理 | 防线与风险 |
| --- | --- | --- | --- |
| Web BFF 管理会话 | [Web main](../../../apollo-user-web/src/main.ts) 删除浏览器自带 `tenantId`，请求 `/bff/change-tenant`；BFF 将 `selectedTenantId` 保存在 server-side BffSession，并用 server-held access token 与 tenant 签名转发 `/bff/admin/**`。管理端 [interceptor](../../authorization-server/src/main/java/org/apollo/oauth/administration/identity/infrastructure/security/SparkIamAdminBearerInterceptor.java) 验签后绑定 RequestLocal effectiveTenantId。 | BFF Cookie 为 HttpOnly、SameSite=Lax，默认 Secure；BFF session/logout 管理 server-side token 与 selected tenant。浏览器 `X-Correlation-ID` 经全路由 filter 校正后由 Admin API 受控转发；legacy `X-Trace-ID` 仍被过滤。 | 静态 Web-BFF-Administration API 核对无 P0/P1 mismatch，CSRF、签名和 clientId=master 均有检查。[BffService](../../user-web-bff/src/main/java/org/apollo/oauth/bff/application/service/BffService.java) 现在同时要求 Apollo 映射后的 `identity.principal().securityDomain()==master` 和 `claims.userType==master`；任一条件不满足均返回 403 且不保存新 selected tenant。满足条件的平台管理用户可切换目标租户。 |

### 清理和泄漏门禁

[OauthContextHolder](../../../spark-iam/iam-core/src/main/java/com/github/sparkzxl/iam/core/context/OauthContextHolder.java) 使用 restore(previous)/remove()；Apollo binder 还原 local map/MDC；[AuthorizationServerCorrelationFilter](../../../spark-iam/iam-spring-web/src/main/java/com/github/sparkzxl/iam/spring/web/server/context/AuthorizationServerCorrelationFilter.java) 在 finally 清理 correlation。ST1 必测：嵌套 bind、异常、线程池复用、异步 listener、interaction/Flow Resume 缺失或冲突 domain、同 host Cookie 的跨 tenant 访问；BFF tenant switch 的无成员关系/非平台代理、签名无效/过期、CSRF 错误、伪造 browser header、交错租户请求、refresh/logout 后复用，以及 BFF 到协议/管理端的 correlation 连续性。`interaction_id`/`csrf_token` 位于 URL，另须验证浏览器历史、代理日志和 Referer 不泄露 capability。

## 安全规则分类矩阵

| 规则 | 分类 | 代码或测试证据 | ST1 裁决原则 |
| --- | --- | --- | --- |
| 公共 client 仅 authorization code、无 secret、PKCE S256、code response type | 协议不变量 + 客户端策略 | [ApolloRegisteredClientRepository](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/repository/ApolloRegisteredClientRepository.java)、[PkceVerificationTest](../../../spark-iam/iam-authorization-server/src/test/java/com/github/sparkzxl/iam/server/token/PkceVerificationTest.java) | 永不退回 plain PKCE 或 browser secret；不合格不注册。 |
| server client 启用 PKCE 时只能 S256 | 协议不变量 | 同一 repository 的 serverClient；[ApplicationClientServiceImpl](../../authorization-server/src/main/java/org/apollo/oauth/administration/application/application/service/ApplicationClientServiceImpl.java) | 策略只能收紧，不能改变 method。 |
| private_key_jwt 必须有 jwks 或 jwks_uri | 协议不变量 + 客户端策略 | [ApplicationClientPolicyValidator](../../authorization-server/src/main/java/org/apollo/oauth/administration/application/application/service/ApplicationClientPolicyValidator.java) | 缺 key material fail closed；算法与 URI 是 client 输入。 |
| 扩展 Grant 只由显式 handler Bean 注册并进入 client grant 集 | 部署基线 + 客户端策略 | [SparkIamExtensionGrantConfiguration](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/config/SparkIamExtensionGrantConfiguration.java)、[ExtensionAuthorizationGrantHandlerTest](../../../spark-iam/iam-authorization-server/src/test/java/com/github/sparkzxl/iam/server/grant/ExtensionAuthorizationGrantHandlerTest.java) | 部署决定 handler；tenant/client 只能选已注册集合，拒绝优先。 |
| Scope 上限；offline_access 强制 consent；required consent 覆盖 auto-approve | 协议不变量 + 客户端策略 | [ApolloScopeConsentPolicy](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloScopeConsentPolicy.java)、[ApolloScopeConsentPolicyTest](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloScopeConsentPolicyTest.java) | 禁止 scope escalation。 |
| Token TTL 为部署默认值叠加 per-app override；策略不可用时不回退 client-config TTL | 部署基线 + 客户端策略 | [ApolloApplicationTokenPolicyResolver](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloApplicationTokenPolicyResolver.java)、[ApolloRegisteredClientRepository](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/repository/ApolloRegisteredClientRepository.java)、[Repository 合同](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/repository/ApolloRegisteredClientRepositoryTest.java)、[Resolver 合同](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloApplicationTokenPolicyResolverTest.java)、P4 SQL（旧脚本集已废弃） | fresh cache 30 秒、last-good 陈旧窗口 2 分钟；数据库失败且无有效 cache、resolver 缺失或 provider 缺失均 fail closed。剩余约束是多节点本地 cache 的一致性窗口与 Java 8 headless 测试执行模式可重复。 |
| MFA/ACR 由应用、场景、风险、Scope min ACR、可信设备决定 | 客户端策略 + 租户策略 | [ApolloApplicationMfaAssurancePolicy](../../authorization-server/src/main/java/org/apollo/oauth/iam/authentication/infrastructure/security/ApolloApplicationMfaAssurancePolicy.java)、[对应测试](../../authorization-server/src/test/java/org/apollo/oauth/iam/authentication/infrastructure/security/ApolloApplicationMfaAssurancePolicyTest.java) | 不满足时 REQUIRE_STEP_UP，不得伪造 subject/client/domain。 |
| SSO enable、idle/max lifetime 继承部署基线且受 hard limits | 部署基线 + 租户策略 | [ApolloSsoSessionPolicyResolver](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloSsoSessionPolicyResolver.java)、[TenantSsoPolicyResolutionTest](../../../spark-iam/iam-sso/src/test/java/com/github/sparkzxl/iam/sso/TenantSsoPolicyResolutionTest.java) | 无可信策略且无 last-good cache 时 fail closed。 |
| SSO session tenant 必须匹配 authorize client tenant | 协议不变量 + 租户策略 | [ApolloSsoTenantIsolationFilter](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloSsoTenantIsolationFilter.java)、[对应测试](../../authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/security/ApolloSsoTenantIsolationFilterTest.java) | client/session/request domain 不一致拒绝并清理；ST1 扩展到 Resume。 |
| BFF 管理 tenant switch 仅允许 master 租户且 userType=master 的身份切换目标租户 | 租户策略 + 控制面部署基线 | [BffService](../../user-web-bff/src/main/java/org/apollo/oauth/bff/application/service/BffService.java)、[BffControllerTest](../../user-web-bff/src/test/java/org/apollo/oauth/bff/interfaces/controller/BffControllerTest.java)、[SparkIamAdminBearerInterceptor](../../authorization-server/src/main/java/org/apollo/oauth/administration/identity/infrastructure/security/SparkIamAdminBearerInterceptor.java) | 非 master 租户、master 租户但 userType 非 master 均必须 403，BffSession 与下游 effectiveTenantId 保持原值；不能以 UI `roles=['admin']` 作为授权边界。当前修复已覆盖该运行时授权规则。 |
| Flow CUSTOM 异常不回退，Resume 固定历史版本 | 协议不变量 + 租户策略 | [V2FlowSelectionResolver](../../authorization-server/src/main/java/org/apollo/oauth/iam/authentication/infrastructure/flow/V2FlowSelectionResolver.java)、[FlowSession](../../../spark-iam/iam-flow/src/main/java/com/github/sparkzxl/iam/flow/FlowSession.java) | 未知、禁用、无效 CUSTOM 均 fail closed。 |

## 跨仓库版本兼容矩阵

| SparkIAM | Apollo/数据库 | 兼容结论 | 发布和回滚要求 |
| --- | --- | --- | --- |
| SparkIAM `087fe316f74c33a0da7f9f69a9af4bd458ceaf03`，0.1.0-SNAPSHOT | Apollo `f72cd2f920f4af8c5a5a51abf2958c0c30dd0742`，authorization-server/user-web-bff 直接声明 0.1.0-SNAPSHOT | 版本字符串已同步，但 SNAPSHOT 仍仅是本地开发基线，不是可追溯生产依赖。 | ST1 必须使用该 SHA 生成的可追溯 candidate/release artifact；不得以个人 .m2 SNAPSHOT 为唯一来源。 |
| 下一兼容发行版，版本待 release owner 确定 | 旧 Apollo，仍读 OauthContext.attributes | 新 SecurityDomainRef/Policy SPI 必须可选，旧 context/attribute 至少兼容一个 Apollo 发布周期。 | 先发布带 POM/校验和的不可变 artifact；旧 Apollo 启动合同通过。 |
| 下一兼容发行版 | 新 Apollo，ST1 flag 关闭，SQL 不变 | 关闭新 domain/policy 后行为等同本报告。 | SparkIAM -> Apollo adapter -> SQL（若有）-> flag -> client allowlist；可关闭 flag 回退。 |
| 下一兼容发行版 | 新 Apollo，01-11 迁移已经完成 | 仅 schema 预检、双库等价与契约测试通过后，才可按 client/tenant 灰度。 | 迁移前备份；cleanup 08 仍须稳定一发布周期和双读指标为零。 |
| 下一兼容发行版 | apollo-user-web `894f067ebc7d976d77cbc951f5b641c35f347f32`，包含 `can_switch_tenant` UI 消费和 correlation 测试；package `vue-admin-arco` 1.0.0、pnpm lock；无 SparkIAM 前端包依赖 | Web 经 `@sparkzxl/ui-components` 以 Bearer/BFF 和 OAuth interaction HTTP 契约接入；已有平台/租户 Flow、SSO、Identity Provider、Scope 管理路由。静态 Web-BFF-Administration 路径/方法/请求 DTO 核对 P0/P1 为零；BFF tenant switch 运行时授权已闭环，UI 仅消费服务端能力位。 | 以该 Web 提交为基线，`pnpm type-check`、Vitest 8 files/31 tests 与生产 build 已通过。后续 API 变更补类型/Mock 与 Flow/IdP/应用能力 E2E、功能开关呈现和回滚验证。 |

长期禁止不可追溯本地 SNAPSHOT：后续若接入 CI，CI 应解析固定、可下载、带 checksum 的仓库版本；release metadata 至少有 SparkIAM Git SHA、Java 8 测试结果、适用 Apollo 版本范围。mvn install 到个人 .m2 只能本地开发，不能作为环境交付物。

版本同步决议：authorization-server 和 user-web-bff 都声明 0.1.0-SNAPSHOT，SparkIAM 根版本也相同；版本字符串已同步，但既有本地 IAM artifacts 是 localCopy，更新时间早于当前 SparkIAM HEAD，JAR manifest 不含 Git SHA，不能证明它们由该 HEAD 构建。审计确认 Apollo 从 `/Users/zhouxinlei/Documents/maven/repository` 解析 18 个 IAM JAR；它们的 `maven-metadata-local.xml` 均为 `localCopy=true`、更新时间为 `20260811030044`，JAR 文件时间为 2026-08-11 11:00:47 至 11:01:03。18 个 JAR 与 SparkIAM 工作树保留的 8 月 11 日 `target` 输出 SHA-256 相同，但 manifest 只有 `Build-Jdk-Spec: 1.8`、`Created-By: Maven JAR Plugin 3.4.1`，`pom.properties` 只有 GAV；当前可追溯 SparkIAM HEAD 是 `087fe316f74c33a0da7f9f69a9af4bd458ceaf03`。因此这些本地构件不能替代由当前 SHA 构建的证据。SparkIAM 已在 [scripts/build-candidate.sh](../../../spark-iam/scripts/build-candidate.sh) 提供 Java 8、干净工作树、完整 reactor、manifest、组件清单和 SHA-256 的本地 candidate 证据包生成脚本；该脚本不会上传仓库，且当前没有已完成的当前 SHA candidate 构建或不可变仓库发布记录。因此 ST1 前必须满足以下门禁：

1. 固定可从 remote ref/tag 到达的 SparkIAM SHA，工作树干净。
2. 在干净 Java 8 环境以该 SHA 构建完整 reactor 并运行定向测试。
3. 为 Apollo 会解析的每个 IAM GAV 生成 SHA-256 清单，记录 Git SHA、构建 UTC、JDK、Maven、测试摘要。
4. 将 artifact、POM、清单上传到受控且不可变的 candidate/release 仓库；使用非 SNAPSHOT 版本或服务端唯一 timestamped SNAPSHOT，并使用仓库 checksum。
5. 在全新 Maven 本地库中，以 Java 8 运行 Apollo 依赖树和定向测试，核对解析 GAV 与 SHA-256。
6. 候选存档关联 Apollo commit、SparkIAM SHA、迁移/功能开关版本和审批人。

提升为正式 release 的版本号、仓库坐标和发布审批由 SparkIAM release owner 冻结；在此之前，不修改现有 POM，也不允许用未记录来源的本地 SNAPSHOT 替代候选 artifact。

## 测试与性能基线

| 范围 | 测试类盘点 | 覆盖证据 |
| --- | ---: | --- |
| SparkIAM 相关模块 | 124 个 Test.java，其中 74 个名称命中 Authorization/Token/PKCE/SSO/Session/Flow/MFA/Scope/Grant/JWK/Context | OauthContextTest、PkceVerificationTest、AuthorizationCodeFlowIntegrationTest、DefaultSsoSessionServiceTest、SsoSessionAuthenticationFilterTest、AuthorizationInteractionServiceTest、GrantFlowIsolationTest。 |
| Apollo authorization-server | 130 个 Test.java，其中 58 个相关名称 | ApolloOauthContextBinderTest、ApolloAuthorizeOauthContextResolverTest、ApolloAuthenticatedClientTenantContextExecutorTest、ApolloSsoTenantIsolationFilterTest、ApolloRequestContextBinderTest、V2FlowSelectionResolverTest、ApolloApplicationMfaAssurancePolicyTest、ApolloRegisteredClientRepositoryTest。 |
| Apollo user-web-bff | 11 个 Test.java | BffControllerTest 覆盖 master 租户 + `userType=master`、非 master 租户、非 master BFF registration、伪造 capability claim 与拒绝后 selected tenant 不变；BffCorrelationFilterTest 覆盖安全 header、替换不安全值、无 header 生成、observability ThreadLocal 和清理；RestTemplateBffAdminApiClientTest 覆盖安全转发、legacy header 过滤和非法/多值 correlation 拒绝。 |
| Apollo user web | 8 个 `*.spec.ts`，覆盖 OAuth protocol error、HTTP correlation 或 Flow 图编辑/模拟器 | [OAuth 协议错误测试](../../../apollo-user-web/src/utils/oauth-protocol-error.spec.ts)、[HTTP correlation 测试](../../../apollo-user-web/src/utils/http-trace.spec.ts)、[平台 Flow 草稿图测试](../../../apollo-user-web/src/views/flow-management/platform-flow/components/draft-graph.spec.ts)；`pnpm type-check` 通过。 |

此盘点不是覆盖率。尚未发现四条链路同一跨 tenant HTTP 契约矩阵；SecurityDomainRef、ProtocolPolicy、通用安全 Outbox 测试也不存在，符合 ST0 不实现的范围。

可重复 Java 8 命令：

    env JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home PATH=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin mvn -o -pl iam-core,iam-authorization-server,iam-sso,iam-spring-web,iam-authorization-server-flow -am test
    env JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home PATH=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin MAVEN_OPTS=-Djava.awt.headless=true mvn -o -pl authorization-server -am test
    pnpm type-check
    pnpm exec vitest run

| 命令 | 环境 | 结果 | 说明 |
| --- | --- | --- | --- |
| SparkIAM 定向反应堆 | Zulu 1.8.0_462，Maven 3.9.11 | PASS，166 tests，0 failure/error/skip，9.679 s | 覆盖 Core、Flow、OIDC Protocol、SSO、Authorization Server、Flow adapter、Spring Web 的反应堆成员。 |
| Apollo Java 8 reactor | Zulu 1.8.0_462，Maven 3.9.11 | PASS，BUILD SUCCESS，24.977 s | 使用 MAVEN_OPTS headless、Surefire fork + headless argLine；user-web-bff 与 authorization-server 均成功，authorization-server 模块汇总 511 tests、0 failure/error、4 skipped。 |
| Apollo TTL 定向合同 | Zulu 1.8.0_462，Maven 3.9.11 | PASS，24 tests，0 failure/error/skip，6.070 s | `ApolloRegisteredClientRepositoryTest` + `ApolloApplicationTokenPolicyResolverTest` 覆盖策略优先、resolver/provider 缺失、数据库异常、last-good cache 与 no-cache fail closed。 |
| Apollo user web type-check/Vitest/build | Node 24.13.0，pnpm 9.1.4 | PASS，type-check 无输出；Vitest 8 files、31 tests 全通过，387 ms；生产 build 通过 | 规格覆盖 OAuth protocol error、稳定浏览器 trace ID 使用 `X-Correlation-ID` 与 Flow 图编辑/模拟器；未替代真实 BFF/authorization-server E2E。 |
| Apollo user-web-bff module | Zulu 1.8.0_462，Maven 3.9.11 | PASS，58 tests，0 failure/error/skip | 覆盖 BFF service/controller/filter/session/API/configuration/architecture，包含非 master 租户、非 master userType、伪造 capability claim、correlation ThreadLocal 清理与非法 header 负例。 |

测试基线修订时的 Java 8 定向验证命令：

    env JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home PATH=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin mvn -o -pl authorization-server -am -Dtest='SparkIamAuthorizationServerAssemblyTest,AuthorizationInteractionServiceImplTest,ApolloSsoTenantIsolationConfigurationTest,SparkIamExtensionGrantConfigurationTest,SparkIamProtocolSecurityConfigurationTest,PhaseZeroArchitectureBaselineTest' -Dsurefire.failIfNoSpecifiedTests=false test

该命令现为 26 tests、0 failures、0 errors。以下是修订前失败的实际归因与已完成的测试合同修正；所有修正仅在 `src/test`，未放宽生产 PKCE、SSO、路由或装配条件。

| 测试类 | 结果 | 证据与归因 | 解除条件 |
| --- | --- | --- | --- |
| PhaseZeroArchitectureBaselineTest | 已通过，3 tests | 冻结集漏掉已编译的 observability route、Flow edge、实体/DDL。 | 只纳入有编译实体和对应 DDL 的对象；不臆加 raw SQL lock 表。 |
| SparkIamAuthorizationServerAssemblyTest、ApolloSsoTenantIsolationConfigurationTest、SparkIamExtensionGrantConfigurationTest、SparkIamProtocolSecurityConfigurationTest | 已通过，13 tests | 测试只开启总开关，或仍断言已迁移的 FilterRegistrationBean。 | 显式启用所需 feature，断言 MVC registrar/controller，SSO 走 production factory；保留 global=true/web=false 的生产装配硬化风险。 |
| AuthorizationInteractionServiceImplTest | 已通过，10 tests | S256 fixture 为非法 `challenge`，被协议校验拒绝。 | 替换为 RFC 7636 有效 S256 challenge；未放宽校验。 |
| AuthorizationTotpEnrollmentServiceImplTest | 已通过，7 tests | Zulu 8 未显式 headless 的默认 fork 下图像二维码测试曾触发 `Abort trap: 6`，无 Surefire XML。 | 当前 Surefire fork JVM 使用 `-Djava.awt.headless=true` 后通过；CI/JDK owner 保持该执行方式或记录等效稳定 JDK 验证。 |
| PlatformFlowAdministrationControllerTest、TenantFlowAdministrationControllerTest | 已通过，14 tests | 已移除的 legacy executions path 无 MVC mapping，应是 404；仍有 GET 匹配的 drafts path 是 405。 | 按真实 MVC 路由合同断言 404/405。 |
| AuthorizationInteractionContextFilterTest、OrganizationServiceImplTest、StageOneArchitectureGuardTest | 已通过，6 tests | 同线程 ThreadLocal 前态、空的 SpringBootTest，以及 reactor 根目录下的相对路径假设造成误报。 | 前置清理、Mockito 单测、从 test CodeSource 推导模块根；均不改变生产行为。 |

性能均为待测量：没有可引用的生产 p50/p95、错误率、DB/Redis 调用数或固定压测工件。[MicrometerAuthorizationServerEventPublisher](../../../spark-iam/iam-spring-boot-starters/iam-spring-boot-autoconfigure/src/main/java/com/github/sparkzxl/iam/spring/boot/autoconfigure/server/MicrometerAuthorizationServerEventPublisher.java) 仅产出按 outcome/grant 的事件计数和 refresh replay 计数；[FlowMetricsRecorder](../../authorization-server/src/main/java/org/apollo/oauth/administration/platform/application/service/FlowMetricsRecorder.java) 是 Flow 解析/发布的内存计数。它们均非端到端 Timer。[IamObservabilityConfiguration](../../authorization-server/src/main/java/org/apollo/oauth/bootstrap/config/IamObservabilityConfiguration.java) 的异步落库失败只增加 persistence_failed counter，不能作为可靠审计或延迟基线。复核时本机只发现 MySQL、Redis、Nacos 监听，未发现 authorization-server 或 Prometheus scrape 目标；虽然 `authorization-server/pom.xml` 声明 Prometheus registry，资源中没有 actuator/Prometheus exposition 配置证据。路线图中曾列出 `flow_resolution_latency_ms`，但当前代码检索未发现实现，故它也是待实现目标而非已有指标。

不得把路线图中策略链 p95 5 ms、端点回退不超过 10% 写为已验证承诺。ST1 前由 SRE 在固定 Java 8、部署拓扑、DB/Redis 数据量、预热和样本窗口下，分别记录 authorize、token authorization-code、refresh、Flow Resume 的 p50/p95/p99、RPS、错误分类、CPU/GC、MySQL/Redis 调用次数及延迟、审计持久化失败/队列拒绝率；以 X-Correlation-ID 和 flowExecutionId 关联抽样。新增 Timer、Redis/DB instrumentation 或压测工件属于 ST1 后实现，不纳入 ST0。

## 高价值安全事件清单

所有事件使用 schema allowlist，schemaVersion=1。L3 合规安全事件的状态变更与 Outbox 同事务写入，提交后 RPO=0、at-least-once 投递、幂等消费、死信告警。仅拒绝决策无业务状态变更时，须在响应前完成独立事务持久化；无法持久化按 fail-closed 策略处理。当前实现尚未达到 L3。

| 事件 | 可靠性 | 必需字段 | 敏感字段和脱敏 |
| --- | --- | --- | --- |
| protocol.policy_denied | L3 | policyId、policyEvent、errorCode、decision、effectivePolicySources | 不写原始 request、authorization header、password、code verifier；scope 仅 allowlist code。 |
| session.cross_domain_rejected | L3 | sessionDomain、clientDomain、actorTenantId、targetTenantId、action、endpoint | sessionId HMAC；不写 Cookie；subject 只存 HMAC/pseudonym。 |
| token.refresh_replay_detected | L3 | grantType、tokenFamilyId、replayOutcome、revokedCount | 不写 refresh/access token、authorization code、verifier；family 用不可逆 ID。 |
| key.transition | L3 | kid、fromState、toState、issuer、algorithm、reason、operatorId、approvalId | 不写 private key、KMS handle、私有证书材料。 |
| flow.version_published 和 flow.version_rolled_back | L3 | flowKey、flowType、version、definitionHash、previousVersion、tenantId（若适用）、operatorId、result | 不写 task secret、password、第三方 token、完整 Flow attributes。 |

公共字段为 eventId、occurredAt、eventType、result、reliability、correlationId、securityDomainRef、clientId、pseudonymous subject、HMAC sessionId、actor、source service、schemaVersion。IP 仅保留经隐私评审的截断/HMAC；User-Agent 只留设备类别/HMAC。日志、管理 API、Outbox payload、指标只接受 allowlist，禁止 token、secret、Cookie、password、private JWK、MFA OTP、明文外部 subject。

[FlowEventOutboxPublisher](../../authorization-server/src/main/java/org/apollo/oauth/administration/platform/application/service/FlowEventOutboxPublisher.java) 在 afterCommit 后写入 Flow Outbox；[FlowEventOutboxPoller](../../authorization-server/src/main/java/org/apollo/oauth/administration/platform/infrastructure/catalog/FlowEventOutboxPoller.java) 只做缓存失效。因此它不与业务状态同一事务，不能作为 L3 安全审计事务 Outbox。[AuthServerEventAuditConfiguration](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/config/AuthServerEventAuditConfiguration.java) 仅定义内存有界异步 executor；当前未证明其被 Async listener 指定使用，也不能证明提交后不丢失。

## ADR 评审结果

三项 ADR 都是 Proposed，待签署。本节决策是推荐边界，不是 Accepted；架构和安全 owner 签署前不得解除 ST1 实现门禁。

### ADR-01：通用 SecurityDomainRef，不引入 Realm 实体

| 项目 | 评审结果 |
| --- | --- |
| 背景 | OauthContext 只提供 generic attributes；Apollo 使用 tenantId，注册 client 使用 tenant_id；四条链路需要不可混淆的域，SparkIAM 又不能依赖 Apollo Tenant 表。 |
| 决策 | SparkIAM 新增不可变 opaque SecurityDomainRef 和只读 request context view；Apollo 映射 tenant 到安全域。禁止引入 Realm 生命周期、组织、租户配置实体或数据库。 |
| 正面后果 | 消除键歧义；可验证 session/client/request domain 一致；保持内核通用。 |
| 负面后果 | 需要一发布周期双读/双写和冲突指标；所有 callback/resume 边界都要补 resolver。 |
| 替代方案 | 裸 attributes：拒绝，无法表达可信来源；Keycloak Realm：拒绝，产品模型耦合且违反 clean-room/运行时边界。 |
| 实施约束 | Java 8 值对象；保留 attributes；client domain 高于受控 header；session/Flow Resume 冲突 fail closed；ST0 不创建类或表。 |
| 状态/owner | Proposed；SparkIAM maintainer、Apollo adapter owner 起草，架构/安全 owner 签署。 |

### ADR-02：保留 Spring Bean 加显式 SPI

| 项目 | 评审结果 |
| --- | --- |
| 背景 | 当前以 Spring auto-configuration、ObjectProvider 和显式接口组合，例如 ApplicationTokenPolicyResolver、ScopeConsentPolicy、SsoSessionPolicyResolver。 |
| 决策 | Spring Bean 负责装配/覆盖；跨宿主可替换点是小而显式的 SparkIAM SPI，提供 no-op/默认实现与启动诊断。 |
| 正面后果 | 符合 Spring Boot 2.7；可测试、可覆盖；不引入 Keycloak ProviderFactory/Session 容器。 |
| 负面后果 | 条件、顺序、缺失依赖需诊断；当前 Apollo 装配失败证明风险真实。 |
| 替代方案 | Keycloak 全局 Provider 容器：拒绝，复杂且耦合；仅 ServiceLoader：拒绝，不能表达现有条件装配。 |
| 实施约束 | 不改既有 SPI 方法；新增接口/默认适配；重复 policy ID、未知配置、不确定顺序启动失败；数据库不存 class name。 |
| 状态/owner | Proposed；SparkIAM maintainer、Apollo boot/config owner 签署，QA 补装配矩阵。 |

### ADR-04：高价值安全审计使用事务 Outbox

| 项目 | 评审结果 |
| --- | --- |
| 背景 | 策略拒绝、Session 隔离、refresh replay、key、Flow 变更需可追溯。Flow Outbox 仅缓存一致性，异步 executor 不能证明 L3 RPO=0。 |
| 决策 | Apollo 在同一业务事务写安全 Outbox，异步 publisher 投递；SparkIAM 只提供事件 schema、脱敏、publisher SPI。消费者幂等、可重放，积压/死信告警。 |
| 正面后果 | 状态变更与审计原子关联，避免进程异步丢失；支持合规留存/回放。 |
| 负面后果 | 协议路径增加轻量 DB 写入；需容量、分区、保留、死信、脱敏设计。 |
| 替代方案 | 当前 async executor：拒绝为 L3；同步直发消息总线：拒绝，耦合外部可用性；复用 Flow cache Outbox：拒绝，语义/可靠性不足。 |
| 实施约束 | allowlist schema；同事务 insert；唯一 eventId/幂等键；PENDING/SENT/FAILED/重放/死信；私钥、token、secret、Cookie 不出进程。 |
| 状态/owner | Proposed；安全 owner、DBA/运维、Apollo audit owner 签署；SparkIAM maintainer 负责 schema/SPI 兼容。 |

## WP1-WP4 就绪记录

本记录关闭“没有代码落点、测试层级和回滚路径”的本地文档缺口；它不替代架构、安全、DBA/运维和 QA 的正式签署。所有 ST1 代码仍必须等待 ADR 与可追溯 artifact 门禁。

| 工作包 | 就绪判定 | 代码落点 | 测试层级 | 开关/回滚约束 |
| --- | --- | --- | --- | --- |
| WP1 类型化安全域 | Ready | SparkIAM `iam-core` 的 [OauthContext](../../../spark-iam/iam-core/src/main/java/com/github/sparkzxl/iam/core/context/OauthContext.java) 保持兼容入口；ST1 只在 `iam-authorization-server`/`iam-spring-web`/`iam-sso` 增加 read-only SecurityDomainRef。Apollo 落在 [ApolloOauthContextBinder](../../authorization-server/src/main/java/org/apollo/oauth/iam/context/ApolloOauthContextBinder.java)、authorize/authenticated-client/interaction resolver 和四条链路 adapter。 | OauthContextTest/Holder/Manager、ApolloOauthContextBinderTest、ApolloAuthorizeOauthContextResolverTest、ApolloAuthenticatedClientTenantContextExecutorTest、AuthorizationInteractionContextFilterTest；ST1 增加跨域、类型冲突、异步清理负例。 | 旧 attributes 双写且 `spark-iam.enabled` 保持总开关；新读取路径按客户端 allowlist 灰度，回滚关闭新读取并保留旧 attributes 一个发布周期。 |
| WP2 协议策略流水线 | Ready | SparkIAM 落在 `iam-authorization-server` 新通用 policy 包；Apollo 首批迁移 [ApolloRegisteredClientRepository](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/repository/ApolloRegisteredClientRepository.java) 的 PKCE/private_key_jwt/TTL/Grant 准入和既有 Scope/MFA/SSO 策略。 | ApolloRegisteredClientRepositoryTest、ApolloScopeConsentPolicyTest、PolicyEnforcingClientAuthenticationProviderTest、ApolloApplicationTokenPolicyResolverTest、ApolloApplicationMfaAssurancePolicyTest、ApolloSsoSessionPolicyResolverTest；ST1 增加策略顺序、拒绝优先、影子差异和跨版本契约。 | Repository 保留数据映射，策略裁决按 event/client allowlist 启用；影子模式只记录不裁决，回滚恢复旧权威链并保留诊断指标。 |
| WP3 Key 生命周期 | Design ready（KT1 并行，不进入 ST1 首批实现） | SparkIAM 扩展 [AuthorizationServerJwkSource](../../../spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/jwk/AuthorizationServerJwkSource.java)，不破坏单方法实现；Apollo 现有 [ManagedAuthorizationServerJwkSource](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/security/ManagedAuthorizationServerJwkSource.java) 和 [FileManagedAuthorizationServerJwkProvider](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/security/FileManagedAuthorizationServerJwkProvider.java) 是管理面锚点。 | ManagedAuthorizationServerJwkSourceTest、FileManagedAuthorizationServerJwkProviderTest；KT1 补状态机、双节点刷新、重叠窗口和泄露撤销演练。 | 新生命周期只通过能力接口启用；未启用时继续现有 JWK source。错误激活用安全窗口内历史 Key 前滚恢复，确认泄露 Key 禁止恢复。 |
| WP4 高价值安全审计 | Design ready（按计划 ST2 实现，不在 ST0 冒充完成） | Apollo 新增独立安全 Outbox 表和 publisher/consumer；不复用 [FlowEventOutboxPublisher](../../authorization-server/src/main/java/org/apollo/oauth/administration/platform/application/service/FlowEventOutboxPublisher.java) 的 after-commit 缓存事件，也不把 [AuthServerEventAuditConfiguration](../../authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/config/AuthServerEventAuditConfiguration.java) 的内存异步队列升级为 L3。 | 首批事件字段/脱敏单测、同事务 Repository 集成、幂等消费、重放、死信、DB 故障和双库等价测试。 | Outbox schema 独立版本化，先部署表和消费者再启用写入；回滚保留已投递/待投递记录，禁止删除审计，消费失败进入死信告警。 |

就绪结论：WP1/WP2 可作为 ST1 最小闭环的执行范围；WP3 保持在 KT1；WP4 保持在 ST2。该拆分与总路线一致，避免用 Key/Outbox 提前实现扩大 ST1 变更面。

## 风险、未决项、负责人角色和退出条件

### ST0 收敛判定

ST0 的证据整理、代码/测试基线、上下文矩阵、安全规则分类、兼容矩阵、性能待测声明、高价值事件 schema 和 ADR 评审已完成。以下为正式决策门禁，不用后续实现工作替代人工决策或环境证据：

| 门禁 | 结果 | 证据或关闭要求 |
| --- | --- | --- |
| 代码与运行时边界 | PASS | SparkIAM 保持 Java 8、Boot 2.7.18、javax.servlet；Apollo 产品控制面和 Web BFF 边界已在本文记录。 |
| Java 8/Web 测试基线 | PASS | SparkIAM 166/0/0/0；Apollo reactor 511/0/0/4；user-web-bff 58/0/0/0；Web type-check、Vitest 31/31 与生产 build 通过。Apollo 的可重复命令使用 Java 8 和 headless，Surefire 配置保持隔离 fork + headless argLine。 |
| 跨仓库静态兼容 | PASS with release blocker | Web-BFF-Administration API 静态契约 P0/P1 为零；但当前 IAM localCopy artifact 不能证明来自 SparkIAM HEAD。 |
| 安全基线 | PASS with scoped deferral | BFF 租户切换、Token TTL fail-closed 与 correlation 合同已按当前代码和回归证据关闭；L3 拒绝审计按总计划进入 ST2，不在 ST0 冒充已实现。 |
| 性能基线 | NOT MEASURED | 无端到端 Timer、固定压测工件或真实 p50/p95 数据；只能保留待测量，不得虚构。 |
| ADR 决策 | OPEN | ADR-01/02/04 均 Proposed；需要架构、产品、安全、运维/SRE、DBA 记录正式接受或替代决策。 |
| ST1 放行 | BLOCKED by external evidence only | WP 就绪记录、Java 8 测试基线、correlation 合同和本地安全修复已关闭；仍必须取得 ADR/跨职能签署、可追溯 SparkIAM candidate artifact 和真实性能测量。 |

| 风险或未决项 | 影响 | 负责人角色 | ST0 退出条件 |
| --- | --- | --- | --- |
| ADR 与跨职能评审未签署 | 只有代码/计划证据，尚无架构、产品、安全、运维、DBA 的共同决议 | 架构 owner、产品 owner、安全 owner、运维/SRE owner、DBA | ADR-01/02/04 Accepted 或记录替代决策；共同评审记录范围、非功能取舍和上线责任。 |
| Apollo Java 8 执行模式（已关闭本地阻塞，CI 不作为 ST0 门禁） | 未显式 headless 的默认 Surefire fork 执行 `AuthorizationTotpEnrollmentServiceImplTest` 时曾出现 `Abort trap: 6`；`forkCount=0` 又在 authorization-server 出现间歇性匿名内部类 `NoClassDefFoundError`。现在可重复命令强制 Java 8 + headless，Surefire 隔离 fork + headless argLine，完整 reactor 511/0/0/4 通过。另有 global=true/web=false 的生产装配硬化风险。 | Apollo boot/config owner、测试 owner | 保持本文命令和 Surefire 执行模式可重复通过；若未来接入 CI，由 CI/JDK owner 自行验证。生产 feature 条件硬化另列 ST1 设计/测试门禁。 |
| 可追溯发布物 | 版本号同步，但 localCopy artifact 早于 SparkIAM HEAD 且无 SHA manifest | SparkIAM release owner、构建/运维 owner | 完成六项候选 artifact 门禁，Apollo 在全新 Maven 本地库中同步验证；任何后续 CI 均不得依赖个人 .m2。 |
| WP1-WP4 交付就绪度（文档阻塞已关闭，正式评审待执行） | 本文已记录 WP1-WP4 的代码落点、测试层级、功能开关/迁移顺序和回滚路径，并明确 WP3 归 KT1、WP4 归 ST2；但这不是替代签署 | 架构 owner、SparkIAM maintainer、Apollo adapter/audit owner、QA、DBA/SRE、UI owner | 在 ADR/跨职能评审中确认或修订本文就绪记录；若改管理 API，同步记录 Web 合同与 E2E 回滚；未就绪工作包不得随 ST1 放行。 |
| Token TTL 缓存一致性（已关闭 fail-open，剩余运行约束） | resolver/provider 缺失、数据库异常且无有效 last-good cache 时端到端 fail closed；fresh cache 30 秒、last-good 陈旧窗口 2 分钟 | Apollo protocol owner、安全 owner、SRE、QA | 保持 24 个 TTL 合同测试与全反应堆通过；发布运行手册记录多节点 cache 最大 30 秒收敛和故障期最长 2 分钟 last-good 窗口，禁止把 client-config TTL 作为故障 fallback。 |
| BFF 管理租户切换（已修复，待审计闭环） | 原实现接受任意非空 selectedTenantId 且全仓库无授权消费者。当前 BffService 已要求身份租户为 master 且 userType=master，任一条件不满足均返回 403 并保留原 selected tenant；满足条件的平台管理用户可切换目标租户 | BFF owner、Apollo administration/security owner、平台权限 owner、QA | 运行时授权规则已关闭。后续 ST2 将切换拒绝纳入 L3 安全审计；当前现有 observability 不是事务 Outbox。 |
| BFF correlation 合同（已关闭） | Web 统一 `X-Correlation-ID`；BFF 全路由生成/校正/回显并清理 ThreadLocal；Admin API 仅转发单个安全格式值，仍过滤敏感和 legacy header | Web BFF owner、observability owner、SRE | 保持 58 个 user-web-bff 测试、Apollo reactor 与 Web type-check/Vitest 31/31 通过；后续新增 BFF 路由必须纳入 correlation filter 和敏感 header 负例。 |
| 上下文键/持久化 | tenant_id/tenantId 双键，Flow attributes JSON | SparkIAM maintainer、Apollo adapter owner、安全 owner | 冻结解析优先级、双读期限、敏感 allowlist、线程策略。 |
| 跨域只有 authorize 防线 | SSO filter 本身不传 expected tenant | Apollo protocol owner、QA | 明确 token、logout、social callback、Resume 域匹配并补负例。 |
| 性能未测量 | 无 p50/p95、错误率、DB/Redis 指标 | SRE、DBA、性能 owner | 固定环境测量报告。 |
| L3 审计未实现 | 现有 Outbox/executor 不满足安全审计 | Apollo audit owner、DBA、SRE | schema、事务写、幂等、重放、死信、演练通过。 |

结论：ST0 本地可处理阻塞项已全部关闭。BFF 租户切换授权已按“master 租户且 userType=master”修复；Token TTL 端到端 fail closed；Web/BFF/Administration correlation 已统一并具备正负测试；Apollo Java 8 headless 测试命令和 Surefire 执行模式已固化且全反应堆通过；WP1-WP4 的落点、测试和回滚约束已形成就绪记录。CI 不作为 ST0 门禁。ST1 仍不能开始实现，剩余三项不可伪造的外部门禁为：ADR-01/02/04 与跨职能正式签署、当前 SparkIAM SHA 构建并发布可追溯候选 artifact、真实性能基线测量。解除后，ST1 仅可实现 SecurityDomainRef、最小 ProtocolPolicy、Apollo 四链路 adapter、开关/allowlist、契约与负向测试。不得提前实现 Key 生命周期、通用安全 Outbox 或生产数据迁移。
