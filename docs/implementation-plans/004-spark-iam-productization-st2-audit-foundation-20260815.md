# SparkIAM 产品化 ST2 安全审计基础设施实施记录

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 状态

基础设施代码与定向测试完成；本地 OAuth/OIDC HTTP 合同与兼容矩阵测试已补齐。受管签名密钥状态事件与 BFF 租户切换允许/拒绝审计 ingress 已接入；ST2、发布包 B 和 M1 均未完成。

## 已完成范围

- SparkIAM `caedb8c` 在 `iam-core` 定义版本化 `IamAuditEvent`、字段 allowlist、敏感值脱敏和不会吞异常的 `IamAuditEventPublisher`。
- Apollo 将安全审计归入 IAM 领域的 `org.apollo.oauth.iam.audit` 组件，不复用 `FlowEventOutbox`。发布器在当前事务直接写入 `sys_iam_audit_outbox`；未使用 after-commit 回调，也不吞持久化失败。
- 启用安全审计时必须配置 `spark-iam.security-audit.reference-hmac-secret`（Base64、至少 32 bytes）。授权服务器以该部署私有密钥把 SSO 主体转换为稳定不可逆 `actorRef`；审计关闭或引用器不可用时不会回退写入原始主体。
- `event_id` 是 Outbox 和最终审计记录的唯一键。消费端先按该键检查记录，重复投递不会新增审计记录。
- 轮询器使用 `PENDING -> PROCESSING -> SENT`、`RETRY`、`DEAD_LETTER` 状态，带条件认领、指数退避和超时 `PROCESSING` 重新认领。
- 轮询器在 `spark-iam.security-audit.enabled=true` 时暴露低基数 Micrometer 指标：`pending` / `retry` / `processing` / `dead_letter` 为状态 gauge，`delivered` / `delivery_failed` / `dead_lettered` / `metrics_refresh_failed` 为 counter。指标不携带 eventId、event type、client 或错误消息标签；指标刷新失败保留旧快照并计数，不阻断投递。
- 平台管理侧新增只读快照 API：`GET /admin/platform/security-audit-outbox/metrics`，仅在 `spark-iam.security-audit.enabled=true` 时装配。响应只包含 `pendingCount`、`processingCount`、`retryCount`、`sentCount`、`deadLetterCount` 和 `generatedAt`；查询不读取事件载荷，不返回 event ID、actor、correlation 或错误信息。
- Apollo Web 平台管理菜单新增 `安全审计 Outbox` 页面，仅展示上述五个数据库状态计数、生成时间、DEAD_LETTER critical 提示和手动刷新；不展示审计内容，不提供重试、删除或修改入口。Prometheus 指标与告警路由仍是跨节点观测和告警的权威来源。
- 新增 MySQL 与 KingbaseES DDL：`scripts/sql/spark-iam-migration/mysql/0006-iam-binhub-baseline-mysql.sql` 与 `scripts/sql/spark-iam-migration/kingbase/0006-iam-binhub-baseline-kingbase.sql`。（旧脚本集已废弃）
- `spark-iam.security-audit.enabled` 默认关闭。仅在设为 `true` 且已执行 DDL 的部署中装配发布器、投递服务和轮询器。
- `ApolloProtocolPolicyService` 已接入强制策略拒绝事件：影子模式不写可靠裁决审计；强制拒绝写入失败继续向上抛出，保持 fail-closed。
- `ApolloSsoTenantIsolationFilter` 已接入跨域 SSO 撤销事件：仅在实际撤销身份时发布，记录可信客户端域、客户端和主体 opaque 引用；不记录 SSO Cookie 或会话 ID。
- `ApolloRefreshTokenReplayAuditEventPublisher` 通过条件 Bean 后处理器装饰既有 SparkIAM `AuthorizationServerEventPublisher`，不替换 Micrometer 和统一可观测性桥接；仅将 `REFRESH_TOKEN_REPLAY` 映射为 `REFRESH_TOKEN_REPLAY_DETECTED`。事件只携带已验证客户端、关联 ID、授权类型和稳定原因码，不携带 Refresh Token、授权码或会话标识。
- 审计 Outbox 写入异常会从 Apollo 装饰器向 SparkIAM 事件边界传播；SparkIAM 保持既有 best-effort 事件语义并继续返回原始 `invalid_grant` 重放拒绝，绝不因审计异常放行重放。该限制意味着生产启用前必须监控 Outbox 写入失败，不能把事件 SPI 当作重放裁决事务的一部分。
- `FlowPublicationSecurityAuditPublisher` 已接入平台和租户的 `publishDraft` 事务。它不复用 after-commit 的 `FlowEventOutboxPublisher`；关闭安全审计时使用 NO_OP，启用时将 `FLOW_PUBLISHED` 与 Flow 稳定键、不可变版本直接写入当前事务的 Security Outbox。Outbox 写入失败会回滚 Flow 发布状态切换。
- `IamSignKeyService` 已接入 `SIGNING_KEY_STATE_CHANGED`：发布、激活、自动退役旧 ACTIVE Key 和撤销均与状态变更同事务发布审计；Outbox 失败回滚状态变更。字段仅包含 Key ID、算法、前后状态、原因码与 opaque actor/correlation，不包含 JWK、私钥参数、文件路径或摘要。
- 跨域 SSO 拒绝现在先由 `SsoSessionService` 撤销服务端会话，再清理请求身份和浏览器 Cookie；缺少会话引用、撤销失败或可靠审计写入失败都会中止授权链，不会继续以已认证身份执行。Cookie 写入补偿日志不再记录服务端会话标识。
- Outbox 生产端和消费端都将数据库唯一键竞争限定为同一 `event_id` 已由并发请求持久化时的幂等成功；二次确认不到记录的重复键及其他持久化错误仍向上抛出。投递失败后的 `RETRY` / `DEAD_LETTER` 状态写入返回 `false` 时也会显式失败，避免静默遗留 `PROCESSING` 记录。

## 验证

以 Zulu 8、离线 Maven 和 headless 模式执行：

```text
mvn -o -B -pl authorization-server -am \
  -Dtest='ApolloSsoTenantIsolationFilterTest,ApolloSsoTenantIsolationConfigurationTest,ApolloProtocolPolicyServiceTest,SecurityAuditOutboxPublisherTest,SecurityAuditOutboxDeliveryServiceTest,SecurityAuditOutboxPollerTest,SecurityAuditOutboxDdlTest,ApolloRefreshTokenReplayAuditEventPublisherTest,FlowPublicationSecurityAuditPublisherTest,PlatformFlowAdministrationServiceTest,FlowGraphQueryServiceTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：47 tests，0 failures，0 errors，0 skipped。覆盖事务内写入、失败传播、重复 `eventId`、消费端幂等、失败重试、死信分支、超时认领恢复、两种数据库 DDL 的唯一键/敏感字段约束、强制策略拒绝、跨域 SSO 撤销、Refresh Token 重放映射和事件发布失败边界，以及 Flow 发布的字段 allowlist、关闭回退、事务失败传播和服务构造路径；影子模式不发布裁决审计。

2026-08-15 追加 Outbox 指标后的 ST2 定向回归：

```text
mvn -o -B -pl authorization-server -am \
  -Dtest='ApolloSsoTenantIsolationFilterTest,ApolloSsoTenantIsolationConfigurationTest,ApolloProtocolPolicyServiceTest,SecurityAuditOutboxPublisherTest,SecurityAuditOutboxDeliveryServiceTest,SecurityAuditOutboxPollerTest,SecurityAuditOutboxDdlTest,ApolloRefreshTokenReplayAuditEventPublisherTest,FlowPublicationSecurityAuditPublisherTest,PlatformFlowAdministrationServiceTest,FlowGraphQueryServiceTest,IamSignKeyServiceImplTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：57 tests，0 failures，0 errors，0 skipped。在原 ST2 覆盖上追加成功投递计数、失败计数、重试上限进入死信计数、四个状态 gauge、无 MeterRegistry 时不执行指标查询，以及指标刷新失败不阻断投递的边界；同时回归受管 Key 生命周期。

2026-08-15 追加平台只读快照 API 后的定向验证：

```text
mvn -o -B -pl authorization-server -am \
  -Dtest='SecurityAuditOutboxMetricsServiceTest,SecurityAuditOutboxControllerTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：2 tests，0 failures，0 errors，0 skipped。覆盖五个状态计数、响应时间字符串合同以及不暴露 event ID / payload 的 HTTP 边界。

2026-08-16 追加可靠审计竞态与跨域 SSO 撤销后的本地回归：

```text
mvn -o -B -pl authorization-server -am \
  -Dtest='SecurityAuditOutboxPublisherTest,SecurityAuditOutboxDeliveryServiceTest,SecurityAuditOutboxPollerTest,SecurityAuditOutboxDdlTest,ApolloSsoTenantIsolationFilterTest,ApolloSsoTenantIsolationConfigurationTest,SsoSessionEffectTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：37 tests，0 failures，0 errors，0 skipped。覆盖生产端和消费端并发唯一键竞争的二次确认、未确认重复键的失败传播、投递失败状态更新失败、服务端 SSO 会话撤销、会话撤销失败与审计写入失败均不继续授权链，以及 SSO 组件装配。

Apollo Web 以 `pnpm type-check` 和 `pnpm vitest run src/utils/bff-admin-api.spec.ts` 验证平台页面类型与 `/admin/platform/security-audit-outbox/metrics` 的 BFF 重写；两项均通过。

## Outbox 指标与告警入口

应用只暴露低基数指标；告警路由、通知渠道和保留策略由部署监控配置维护。Prometheus 展示名如下。

| 指标 | 类型 | 含义与告警入口 |
| --- | --- | --- |
| `apollo_iam_security_audit_outbox_pending` | gauge | 等待首次投递的事件数；持续大于 0 表示消费滞后 |
| `apollo_iam_security_audit_outbox_retry` | gauge | 等待重试的事件数；持续增长表示审计存储异常 |
| `apollo_iam_security_audit_outbox_processing` | gauge | 已认领事件数；长期不下降需检查节点崩溃和认领超时 |
| `apollo_iam_security_audit_outbox_dead_letter` | gauge | 待人工恢复的死信数；必须大于 0 告警 |
| `apollo_iam_security_audit_outbox_delivered_total` | counter | 成功投递事件数 |
| `apollo_iam_security_audit_outbox_delivery_failed_total` | counter | 失败尝试数；增长需关联日志中的 eventId 排查 |
| `apollo_iam_security_audit_outbox_dead_lettered_total` | counter | 进入死信事件数；任何增长都应 page 安全审计值班 |
| `apollo_iam_security_audit_outbox_metrics_refresh_failed_total` | counter | 指标刷新失败次数；增长说明监控数据可能过期 |

建议入口规则：`dead_letter > 0` 或 `increase(dead_lettered_total[5m]) > 0` 为 critical；`pending + retry > 0` 持续 10 分钟、`increase(delivery_failed_total[5m]) > 0` 或 `increase(metrics_refresh_failed_total[5m]) > 0` 为 warning。多节点部署按服务聚合后再告警，避免单个节点瞬时抖动造成告警洪水。

另以同一 Java 8 离线环境执行：

```text
mvn -o -B -pl iam-authorization-server -am \
  -Dtest='AuthorizationGrantRouteTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：19 tests，0 failures，0 errors，0 skipped。其中 `refreshTokenReplayRemainsDeniedWhenEventPublisherFails` 固定了审计发布异常不改变 `invalid_grant` 拒绝和 Refresh Token 家族撤销的行为。

## 本地 HTTP 合同与兼容矩阵（2026-08-16）

本轮证据是 Java 8 离线环境下的 Servlet controller/handler 合同测试，不启动真实 HTTP 服务，也不连接 MySQL、KingbaseES、Redis、外部 IdP 或真实客户端。测试只断言状态、标准错误码、响应头和允许公开的字段；不输出或断言 Token、授权码、Refresh Token、client secret、私钥、JWK 私有参数、Cookie 或会话标识原文。

| 矩阵维度 | 本地测试证据 | 已固定的合同 |
| --- | --- | --- |
| 公共客户端 PKCE S256 | `OAuth2AuthorizationConsentHttpIntegrationTest`、`OAuth2TokenHttpContractIntegrationTest` | `/oauth/authorize` 缺失 challenge 与 `code_challenge_method=plain` 均以受信 redirect URI 返回 `invalid_request`，不签发 code；S256 正常进入授权码重定向，且 `/oauth/token` 可在不携带 client secret 时完成授权码兑换。 |
| `/oauth/token` 授权码、PKCE、Refresh Replay | `OAuth2TokenHttpContractIntegrationTest`、`AuthorizationGrantRouteTest`、`PkceVerificationTest` | 授权码兑换和 Refresh 正常轮换；错误或缺失 verifier 为 `invalid_grant`；重放固定为 `invalid_grant`，即使事件/审计发布器失败也不放行并撤销同族后续授权。成功和错误响应均有 `Cache-Control: no-store`/`Pragma: no-cache`。 |
| `/oauth/token` 扩展 Grant | `OAuth2TokenHttpContractIntegrationTest`、`AuthorizationGrantRouteTest`、`ApolloProtocolPolicyServiceTest` | 只有部署注册的 handler 且客户端被显式允许时可用；HTTP 层对允许客户端返回标准 token 合同，对 allowlist 外客户端稳定返回 `unauthorized_client` 且不返回 token 字段；公共客户端或 allowlist 外 Grant 被拒绝。 |
| `/oauth/token` `private_key_jwt` | `OAuth2TokenHttpContractIntegrationTest`、`PrivateKeyJwtClientAuthenticationProviderTest`、`TokenEndpointRequestConverterTest` | 有效 assertion 经 `/oauth/token` 的 `client_credentials` 返回 200、禁止缓存和最小 access token 合同，且不签发 Refresh Token；HTTP 层的格式无效、错误签名、算法不匹配、过期与不可信 kid 均固定为 401 `invalid_client`、Bearer challenge 与禁止缓存，不返回 token 字段。认证方法不匹配和错误 audience 等 RFC 7523 边界由 provider 测试固定，assertion 不进入普通 Grant 参数。 |
| `/oauth/userinfo` | `OidcHttpFlowIntegrationTest`、`UserInfoEndpointFacadeTest`、`IamMvcFailureAdviceTest` | 有效 Bearer Token 仅通过服务端 `Authorization` 聚合恢复身份和已授权 scope，并返回最小 OIDC claims；缺失、未知或过期 Token 统一为 Bearer `invalid_token`/401，不回显 Bearer 值。当前端点没有独立的 client、audience 或 tenant 请求参数/校验入口，不能将其写成已验证约束。 |
| `/oauth/introspect` | `OAuth2IntrospectionRevocationHttpIntegrationTest`、`TokenIntrospectionHandlerTest` | 客户端认证失败为 401 + `WWW-Authenticate: Basic`；有效 Token 为 active；未知、过期或非所属客户端 Token 为 `active=false`，HTTP 响应不含 Token 原文且禁止缓存。 |
| `/oauth/revoke` | `OAuth2IntrospectionRevocationHttpIntegrationTest`、`TokenRevocationHandlerTest` | 所属客户端撤销生效；不属于当前客户端的 Token 不被撤销；未知或重复撤销保持 RFC 7009 的 200 空响应，且含 `Cache-Control: no-store`/`Pragma: no-cache`。 |
| ProtocolPolicy 三种模式 | `ApolloProtocolPolicyServiceTest`、`ApolloAuthorizeOauthContextResolverTest`、`ApolloAuthorizeHttpContractIntegrationTest` | 策略关闭与 allowlist 外客户端保留 legacy 结果；影子模式记录差异但不改变 `/oauth/authorize` 的成功重定向；强制拒绝经受信 redirect URI 稳定返回 `invalid_client`，且不产生授权码。 |
| 安全域读取关闭和旧上下文 | `ApolloOauthContextBinderTest`、`ApolloAuthorizeOauthContextResolverTest`、`ApolloAuthorizeHttpContractIntegrationTest` | 未启用类型化读取时，旧 `OauthContext.attributes.tenantId` 仍可绑定并驱动 Apollo 请求上下文；allowlist 启用后双写 typed domain 与 legacy attribute；typed security domain 与 legacy tenant 冲突在 authorize filter 绑定阶段 fail-closed，controller 不会执行。 |
| fail-closed 审计边界 | `ApolloProtocolPolicyServiceTest`、`ApolloRefreshTokenReplayAuditEventPublisherTest`、`AuthorizationGrantRouteTest` | 强制策略拒绝的 Outbox 写入失败向上抛出，不能转为 allow；Refresh Replay 的审计异常不改变核心 `invalid_grant` 拒绝。 |

本轮实际执行：

```text
SparkIAM:
env JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  PATH=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin \
  MAVEN_OPTS=-Djava.awt.headless=true \
  mvn -o -B -pl iam-authorization-server,iam-spring-web -am \
  -Dtest='OAuth2AuthorizationConsentHttpIntegrationTest,OAuth2TokenHttpContractIntegrationTest,OAuth2IntrospectionRevocationHttpIntegrationTest,OidcHttpFlowIntegrationTest,IamMvcFailureAdviceTest,TokenEndpointRequestConverterTest,PrivateKeyJwtClientAuthenticationProviderTest,AuthorizationGrantRouteTest,PkceVerificationTest,TokenIntrospectionHandlerTest,TokenRevocationHandlerTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test

Apollo User Center:
env JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  PATH=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin \
  MAVEN_OPTS=-Djava.awt.headless=true \
  mvn -o -B -pl authorization-server -am \
  -Dtest='ApolloProtocolPolicyServiceTest,ApolloOauthContextBinderTest,ApolloAuthorizeOauthContextResolverTest,ApolloAuthorizeHttpContractIntegrationTest,ApolloRefreshTokenReplayAuditEventPublisherTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：SparkIAM 103 tests，0 failures，0 errors，0 skipped（`iam-authorization-server` 65、`iam-spring-web` 38）；Apollo User Center 30 tests，0 failures，0 errors，0 skipped。新增 `/oauth/token` 错误 PKCE verifier 的 `invalid_grant`、禁止缓存和无 Token 字段合同，以及 `/oauth/introspect` 过期 Access Token 的 `active=false`、禁止缓存和无 Token 字段合同。Maven 仅报告仓库现有的重复 Hutool 依赖模型 warning 和过时 API/unchecked 编译 warning，未影响测试结果。

## Refresh Replay SPI 与 BFF 审计 ingress（2026-08-16）

### 已完成的本地代码与测试证据

- SparkIAM 增加可选 `RefreshTokenReplayTransactionalAudit` SPI。支持该 SPI 的存储适配器必须在同一个本地事务中完成 token family 撤销和可靠审计 Outbox 写入；结果模型仅包含 family 的不可逆 reference、实际撤销授权数和 `FAMILY_REVOKED_AND_AUDITED` 处置结果，绝不包含原始 family ID、Refresh Token 或授权记录内容。
- `TokenFamilyService.revokeTokenFamily` 现在返回实际成功撤销的授权聚合数。未配置同事务适配器时，核心保持原有撤销与 `invalid_grant` 拒绝；同事务适配器异常时也会回退到家族保护撤销，绝不放行重放，但该回退不具备 L3/RPO=0 审计语义。
- BFF 新增独立的 `BffTenantSwitchSecurityAuditIngress` 端口和 HTTP 适配器，不依赖 `authorization-server` 的 Entity、Repository 或 MyBatis 类型。默认关闭；开启后只允许 HTTPS 或本机回环 HTTP，并要求部署配置 ingress 地址、服务凭据和 BFF 私有 HMAC 派生密钥。
- BFF 私有 HMAC 派生密钥必须在事件工厂构造时满足 UTF-8 字节长度至少 32；短密钥直接失败，不会生成 opaque 引用、幂等键或发送审计事件。该要求不改变审计关闭时的旧行为。
- BFF 服务凭据在客户端与 ingress 服务端均要求 UTF-8 字节长度至少 32；短凭据在构造阶段失败，不会进入常量时间比较或受理审计事件。
- BFF 审计 ingress HTTP 客户端默认设置 2 秒连接超时与 5 秒读取超时；配置为空、非正数、溢出或超过 `Integer.MAX_VALUE` 毫秒时在装配阶段失败。客户端只把 `202 Accepted` 视为受理成功，其他 2xx 响应同样失败。
- `BFF_TENANT_SWITCH_ACCEPTED` 与 `BFF_TENANT_SWITCH_DENIED` 是 Apollo 产品边界的事件类型合同，由 `BffTenantSwitchSecurityAuditEventType` 登记；SparkIAM `IamAuditEventType` 只保留通用 IAM 事件和稳定宿主扩展类型能力，不定义 BFF 产品行为。
- BFF 在保存 `selectedTenantId` 前同步提交最小事件。请求只携带固定事件类型、受信客户端、opaque actor/source tenant/target tenant reference、可选 correlation 和 HMAC 幂等键；不发送 Cookie、会话标识、CSRF、Access Token、Refresh Token 或服务凭据到正文。ingress 非 `202 Accepted`（包括其他 2xx）或网络、超时错误固定返回 `503 + Cache-Control: no-store`，旧租户选择不改变。
- BFF 对非管理端 registration、actor 不在 master 租户、actor `userType` 不是 master 三类拒绝分别提交稳定原因码。审计关闭时保持旧 `403`；开启后只有 ingress 受理拒绝事件才返回 `403`，ingress 失败返回 `503 + Cache-Control: no-store`，且 BFF 租户选择始终不变。
- 拒绝事件使用 `BFF_TENANT_SWITCH_DENIED + DENIED + reason_code` 合同。actor 与租户仍为 opaque reference；幂等键 HMAC 材料包含事件类型、结果、原因码、会话、来源/目标租户，避免与允许事件或不同拒绝原因碰撞。
- 跨域 SSO 拒绝事件的 `actorRef` 已改为授权服务器独立 HMAC opaque reference；本地测试固定其稳定性与不包含主体原值，且保持审计写入失败不继续授权链。
- Apollo 增加 `POST /internal/security-audit/events`，仅在 `spark-iam.security-audit.enabled=true` 与 `spark-iam.security-audit.bff-tenant-switch-ingress-enabled=true` 时装配。端点使用独立 BFF 服务凭据的常量时间比较、严格字段 allowlist 与 opaque 引用格式校验，将 HMAC 幂等键作为 `IamAuditEvent.eventId` 写入现有 Security Audit Outbox；重复键沿用 Outbox 的幂等语义。拒绝事件额外校验事件/结果/原因/客户端一致性，非管理端 registration 拒绝不允许伪造 `master` 客户端。
- 此事件命名为 `BFF_TENANT_SWITCH_ACCEPTED`，含义是 ingress 已可靠受理允许的切换，而不是对 BFF Redis/InMemory 会话最终落库的断言。BFF 会话存储与授权服务器数据库 Outbox 不共享事务，因此 ingress 已受理后若会话写入失败，不能将其声称为 BFF session 状态的 RPO=0 审计。
- `BFF_TENANT_SWITCH_DENIED` 的本地代码合同是在返回 BFF `403` 前先由授权服务器 ingress 写入 Security Audit Outbox；该拒绝本身不改变 BFF 会话状态。目标数据库事务、多节点 HTTP 重试和网络分区下的端到端证据仍待环境演练，不能用本地 Mock/Servlet 测试替代。

本轮以 Zulu 8、离线 Maven、headless 环境执行：

```text
SparkIAM:
mvn -o -B -pl iam-authorization-server -am \
  -Dtest='AuthorizationGrantRouteTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test

Apollo User Center:
mvn -o -B -pl authorization-server,user-web-bff -am \
  -Dtest='BffTenantSwitchSecurityAuditIngressControllerTest,BffControllerTest,BffServiceTest,BffRuntimeConfigurationTest,RestTemplateBffTenantSwitchSecurityAuditIngressTest,SecurityAuditOutboxPublisherTest,ApolloRefreshTokenReplayAuditEventPublisherTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：SparkIAM `AuthorizationGrantRouteTest` 21 tests，0 failures，0 errors；Apollo User Center `user-web-bff` 30 tests，0 failures，0 errors，`authorization-server` 12 tests，0 failures，0 errors。覆盖 SPI 调用、SPI 异常时的 `invalid_grant` 与家族保护撤销、BFF ingress 默认关闭/配置校验、最小 opaque 事件、服务认证、重复稳定幂等键、未登记或明文字段拒绝，以及 ingress 失败时不修改 BFF 租户选择。

2026-08-16 追加 BFF 租户切换拒绝审计后的本地定向回归：

```text
SparkIAM:
env JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  PATH=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin \
  MAVEN_OPTS=-Djava.awt.headless=true \
  mvn -o -B -pl iam-core -am \
  -Dtest='IamAuditEventTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test

Apollo User Center:
env JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  PATH=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin \
  MAVEN_OPTS=-Djava.awt.headless=true \
  mvn -o -B -pl authorization-server,user-web-bff -am \
  -Dtest='BffControllerTest,BffServiceTest,RestTemplateBffTenantSwitchSecurityAuditIngressTest,BffRuntimeConfigurationTest,BffTenantSwitchSecurityAuditIngressControllerTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：SparkIAM `IamAuditEventTest` 6 tests，0 failures，0 errors，0 skipped；Apollo User Center `user-web-bff` 34 tests，0 failures，0 errors，0 skipped，`authorization-server` 5 tests，0 failures，0 errors，0 skipped。覆盖三类拒绝原因、审计关闭旧 `403`、拒绝 ingress 失败 `503` 且租户状态不变、拒绝/允许幂等键隔离、未登记原因拒绝、拒绝事件写 Outbox，以及事件/结果/原因/客户端组合不一致时 HTTP 400 且不写审计。

2026-08-16 追加 BFF HMAC 密钥与服务凭据强度门禁后的本地定向回归：

```text
env JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  PATH=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin \
  MAVEN_OPTS=-Djava.awt.headless=true \
  mvn -o -B -pl authorization-server,user-web-bff -am \
  -Dtest='BffTenantSwitchSecurityAuditIngressControllerTest,RestTemplateBffTenantSwitchSecurityAuditIngressTest,BffRuntimeConfigurationTest,BffServiceTest,BffControllerTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：42 tests，0 failures，0 errors，0 skipped（`user-web-bff` 36、`authorization-server` 6）。新增短 HMAC 密钥和短服务凭据在构造阶段拒绝的边界，并回归 ingress 最小事件、服务认证、HTTPS/回环装配、审计开关、BFF service/controller 切换行为。

2026-08-16 追加 BFF 审计 ingress 超时与响应合同后的本地定向回归：

```text
env JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  PATH=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin \
  MAVEN_OPTS=-Djava.awt.headless=true \
  mvn -o -B -pl authorization-server,user-web-bff -am \
  -Dtest='BffTenantSwitchSecurityAuditIngressControllerTest,RestTemplateBffTenantSwitchSecurityAuditIngressTest,BffRuntimeConfigurationTest,BffServiceTest,BffControllerTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：44 tests，0 failures，0 errors，0 skipped（`user-web-bff` 38、`authorization-server` 6）。新增默认 2 秒连接 / 5 秒读取超时、空值与溢出配置拒绝、非 `202 Accepted` 成功响应拒绝，并回归审计 ingress、服务认证、开关回退和 BFF service/controller 行为。该结果只证明本地请求工厂与 Servlet 合同，不替代目标网络超时、重试、网络分区或多节点 E3 演练。

## 未完成与下一步

2026-08-16 追加 [当前事实与验收摘要](../verification/current-document-baseline-20261019.md) 与一次性数据库验证脚本；验证脚本已从仓库移除。核对表按 E0 静态契约、E1 本地测试、E2 一次性真实数据库验证、E3 目标环境演练区分证据等级；当时验证脚本只允许在 `st2_verify*` 专用 schema 中运行，覆盖 DDL 前置的双执行要求、唯一键、事务回滚/提交、Outbox 状态迁移、禁用敏感列和 synthetic 数据清理。PostgreSQL 通过仅代表 Kingbase 脚本语法预检，不能冒充 KingbaseES 实测。

除受管 Key 状态切换外，后续高价值协议事件仍需逐个接入 `IamAuditEventPublisher`，不能把普通可观测事件冒充可靠审计。新增接入必须保持开关关闭不改变旧行为，并覆盖 Outbox 写入失败的 fail-closed 或既有拒绝语义。

ST0 冻结的字段矩阵已补齐 Policy 的 policy event、显式 `DENIED` decision 和稳定本地策略链来源标签；该标签不伪造尚未提供的动态完整来源链。Flow 发布已记录 type、服务端计算的 definition hash、previous version、tenant/operator opaque reference，租户实际恢复平台默认时另写可靠事件。Signing Key 已记录可信 issuer，管理 actor 已在控制器边界转换为 opaque reference。仍缺可信 approval reference；没有已存在的受信审批工件时不得接受浏览器传入的自由字段，更不能填充伪造的审计事实。

Refresh Token replay 已有事务审计 SPI，但当前 Apollo 授权记录仍由 SparkIAM InMemory/Redis 存储实现，Security Audit Outbox 由 MyBatis 数据库事务写入，两者没有共同事务边界。按 2026-08-16 产品决策，Apollo 暂不接入 JDBC 授权存储，也不实现授权表、Repository 或事务 Adapter；因此当前 `AuthorizationServerEventPublisher` 映射仍是 best-effort 辅助审计，Refresh replay 只能声称稳定 `invalid_grant` 拒绝和家族保护，**不能**声称 L3/RPO=0。后续若重启该轨道，必须引入与 Security Audit Outbox 同一数据库事务的授权存储适配器，并以真实 MySQL/KingbaseES 事务回滚测试验证“无已撤销无审计”和“无审计未撤销”组合。

BFF 现在拥有稳定可靠的允许/拒绝决策 audit ingress，且不依赖授权服务器持久化实现；但允许切换事件不是 BFF Session Store 与 Outbox 的分布式事务。若需要对“租户选择已持久化”本身达到 RPO=0，仍需 BFF 自有 Outbox 与其会话存储共享事务，或引入经验证的协调事务方案。当前允许事件仅可靠表达 ingress 已受理；拒绝事件可靠表达安全决策已在响应前受理，但不改变本地状态。

此外，仍需在目标 MySQL/KingbaseES 环境实际执行 Security Audit 与 Signing Key DDL，验证多节点竞争、唯一键冲突、事务回滚、指标抓取和告警链路；当前单元、Servlet 合同和指标测试不替代这些环境证据。CI 阻断、目标环境数据库验证、多节点演练、真实客户端或真实 IdP 验收、生产告警路由和发布门禁仍待实施。本地测试通过不代表发布包 B 或 M1 已完成。
