# SparkIAM ST2 安全审计证据核对表（2026-08-16）

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 状态

Active。本文用于区分本地代码/测试证据、一次性真实数据库语义验证和尚未完成的目标环境发布证据。本文不把本地测试通过解释为 ST2、发布包 B 或 M1 完成。

## 证据等级

| 等级 | 含义 | 能证明 | 不能证明 |
| --- | --- | --- | --- |
| E0 | 静态契约 / DDL 文本检查 | 字段、allowlist、唯一键和敏感字段约束存在于源码或脚本 | 数据库引擎实际接受并执行 |
| E1 | Java 单元、Mock Repository、Servlet 合同测试 | 服务状态机、失败传播、HTTP 状态 / 错误码 / 响应头、脱敏边界 | 真实 SQL 方言、锁、事务提交和索引行为 |
| E2 | 专用一次性 schema 中的真实数据库 SQL 验证 | DDL 可执行、唯一键冲突、事务回滚、状态更新和禁用列不存在 | 应用进程、连接池、ORM SQL 和多节点行为 |
| E3 | 目标环境完整演练 | 目标版本、网络、凭据、运维监控和多节点语义 | 不适用；这是发布证据必需层 |

当前证据：E0/E1 已完成；MySQL 5.7.44 与 8.0.30 E2 已在本机隔离一次性容器执行；KingbaseES E2 尚未有服务器实例，PostgreSQL 15 仅完成脚本语法预检，不能冒充 KingbaseES 实测。

## 高价值安全事件矩阵

| 事件 | 本地行为证据 | 审计可靠性声明 | 目标环境缺口 |
| --- | --- | --- | --- |
| 策略强制拒绝 | `ApolloProtocolPolicyServiceTest` 固定影子模式不裁决、强制拒绝 Outbox 失败向上抛出且不放行 | 有业务状态变更时同事务；纯拒绝路径响应前持久化，失败 fail-closed | 目标库、应用连接池与真实策略数据组合验证 |
| 跨域 SSO 拒绝 | `ApolloSsoTenantIsolationFilterTest`、`SsoSessionEffectTest` 固定服务端会话撤销、清理身份和审计失败不继续授权 | 服务端会话撤销与安全审计同路径；不记录 Cookie 或会话原文 | Redis / 数据库和跨节点组合演练 |
| Refresh Token Replay | `AuthorizationGrantRouteTest` 固定事件发布失败仍为 `invalid_grant` 并执行家族保护撤销 | 仅稳定拒绝与家族保护；不是 L3/RPO=0 审计 | 按 2026-08-16 决策暂不接入 Apollo JDBC 授权存储；重启时需同事务授权存储 |
| Flow 发布 / 回滚 | `FlowPublicationSecurityAuditPublisherTest`、平台与租户 Flow 审计测试固定当前事务写 Outbox | 发布状态与审计同事务；Outbox 失败回滚业务状态 | 目标库、多节点发布竞争与 DBA 回滚演练 |
| Signing Key 状态切换 | `IamSignKeyServiceImplTest`、`IamSignKeyDdlTest` 固定状态机、审计字段和无私有参数 | 状态变更与审计同事务；唯一 ACTIVE 约束由 DDL 保护 | 真实 Key 文件、RBAC、双节点刷新和轮换演练 |
| BFF 租户切换允许 | BFF ingress 测试固定最小 opaque 事件、HTTPS/回环限制、HMAC 密钥与服务凭据至少 32 字节、默认 2 秒连接 / 5 秒读取超时、严格 `202 Accepted`、ingress 失败不改会话 | 仅证明授权服务器 Outbox 受理 ingress；不证明 BFF Session Store RPO=0 | 目标网络、重试、网络分区和多节点演练 |
| BFF 租户切换拒绝 | BFF controller/service/ingress 测试固定三类稳定原因码、旧 `403`、ingress 失败 `503` 且租户状态不变 | 响应前可靠受理安全决策；不改变 BFF 本地状态 | 目标数据库事务、多节点 HTTP 重试和网络分区证据 |

## 可靠性边界核对

| 核对项 | 当前结论 |
| --- | --- |
| `spark-iam.security-audit.enabled=false` | 必须保持旧行为；本地策略、SSO、Flow、Key、BFF 允许/拒绝路径均有关闭回退测试 |
| Outbox 幂等 | `event_id` 唯一；生产端和消费端重复键路径有本地测试 |
| 重试 / 死信 / 超时认领 | Poller 状态机有本地测试；E2 仅验证数据库可执行状态更新，不证明调度和多节点竞争 |
| 普通可观测事件 | `sys_iam_event` / Micrometer 不冒充 Security Audit Outbox |
| 敏感数据 | 测试与脚本只使用 synthetic 标记和非敏感 JSON；禁止 Token、授权码、Refresh Token、client secret、私钥参数、Cookie、会话原文 |
| Refresh Replay | 保持 `invalid_grant` 与家族保护；不得写入 L3/RPO=0 结论 |
| BFF 允许切换 | ingress 受理不等于 BFF 会话持久化；不得写入 BFF Session RPO=0 结论 |
| BFF ingress 超时 / 响应合同 | 本地测试证明默认请求工厂超时和严格 `202 Accepted`；不证明目标网络中的实际超时、重试或分区行为 |

## 数据库验证矩阵

| 数据库 / 版本 | DDL 双执行 | 唯一键 | 事务回滚 | 状态迁移 | 结论 |
| --- | --- | --- | --- | --- | --- |
| MySQL 5.7.44（隔离一次性容器） | PASS | PASS | PASS | PASS | 本地 E2 完成，2026-08-16 |
| MySQL 8.0.30（隔离一次性容器） | PASS | PASS | PASS | PASS | 本地 E2 完成，2026-08-16 |
| KingbaseES | 未执行 | 未执行 | 未执行 | 未执行 | 目标 E2 缺口 |
| PostgreSQL 15（隔离一次性容器） | PASS | PASS | PASS | PASS | Kingbase 脚本语法预检；不冒充 KingbaseES E2/E3 |

执行记录必须归档数据库精确版本、脚本 SHA-256、执行命令摘要、全部通过输出、执行时间和操作人。失败时保留原始错误并停止发布证据归档；不得调整断言或删除失败记录。

2026-08-16 本地执行记录：

- MySQL 5.7.44 与 8.0.30 均在无外部端口、无容器网络的专用一次性容器中执行；12/13 DDL 重复执行两次后，验证脚本 12 项全部 PASS。
- 覆盖禁用敏感列、必需列、Outbox `event_id` 幂等、审计记录 `event_id` 幂等、Signing Key issuer+kid 唯一、issuer+algorithm 唯一 ACTIVE、强制回滚同时清除业务状态与审计、提交后同时可见、PENDING -> PROCESSING -> RETRY -> DEAD_LETTER 条件更新、synthetic 数据清理。
- PostgreSQL 15 在同等隔离条件下执行 Kingbase/PostgreSQL 兼容 DDL 与验证脚本，12 项全部 PASS；该结果仅证明脚本语法与 PostgreSQL 事务语义，不证明 KingbaseES 目标验证。

### 本地脚本摘要

| 文件 | SHA-256 |
| --- | --- |
| `scripts/sql/spark-iam-migration/mysql/0006-iam-binhub-baseline-mysql.sql` | `580a51dc3a5e6300e44c697a0345b30fe18cea1b92a3fe432eaa46ccad21dc0c` |（旧脚本集已废弃）
| `scripts/sql/spark-iam-migration/kingbase/0006-iam-binhub-baseline-kingbase.sql` | `53bddb91804c9dc00ba58deadc183e3b319b2334f760b0e6f87b49d739683ea9` |（旧脚本集已废弃）

ST2 一次性数据库验证脚本曾用于本地 E2 取证，后续已从仓库移除，不保留路径与校验值。

精确版本：MySQL `5.7.44`、MySQL `8.0.30`、PostgreSQL `15.18 (Debian 15.18-1.pgdg13+1)`。执行时间为 2026-08-16 Asia/Shanghai。

## 本地复核测试（2026-08-16）

均使用 Zulu 8、离线 Maven、headless 模式执行。

| 范围 | 结果 |
| --- | --- |
| SparkIAM OAuth/OIDC HTTP 合同、PKCE、Refresh Replay、private_key_jwt、introspection/revocation、审计 schema | 111 tests，0 failures，0 errors，0 skipped：`iam-core` 6、`iam-authorization-server` 67、`iam-spring-web` 38 |
| Apollo Security Audit Outbox、策略拒绝、跨域 SSO、Refresh Replay、Flow、Signing Key、指标、BFF ingress | 102 tests，0 failures，0 errors，0 skipped：`user-web-bff` 34、`authorization-server` 68 |
| Apollo BFF 审计 ingress 密钥与凭据强度追加复核 | 42 tests，0 failures，0 errors，0 skipped：`user-web-bff` 36、`authorization-server` 6 |
| Apollo BFF 审计 ingress 超时与响应合同追加复核 | 44 tests，0 failures，0 errors，0 skipped：`user-web-bff` 38、`authorization-server` 6 |

SparkIAM 命令：

```text
env JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  PATH=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin \
  MAVEN_OPTS=-Djava.awt.headless=true \
  mvn -o -B -pl iam-authorization-server,iam-spring-web,iam-core -am \
  -Dtest='OAuth2AuthorizationConsentHttpIntegrationTest,OAuth2TokenHttpContractIntegrationTest,OAuth2IntrospectionRevocationHttpIntegrationTest,OidcHttpFlowIntegrationTest,IamMvcFailureAdviceTest,TokenEndpointRequestConverterTest,PrivateKeyJwtClientAuthenticationProviderTest,AuthorizationGrantRouteTest,PkceVerificationTest,TokenIntrospectionHandlerTest,TokenRevocationHandlerTest,IamAuditEventTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Apollo 命令：

```text
env JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  PATH=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin \
  MAVEN_OPTS=-Djava.awt.headless=true \
  mvn -o -B -pl authorization-server,user-web-bff -am \
  -Dtest='ApolloSsoTenantIsolationFilterTest,ApolloSsoTenantIsolationConfigurationTest,ApolloProtocolPolicyServiceTest,SecurityAuditOutboxPublisherTest,SecurityAuditOutboxDeliveryServiceTest,SecurityAuditOutboxPollerTest,SecurityAuditOutboxDdlTest,IamSignKeyDdlTest,ApolloRefreshTokenReplayAuditEventPublisherTest,FlowPublicationSecurityAuditPublisherTest,PlatformFlowAdministrationServiceTest,TenantFlowAdministrationSecurityAuditTest,IamSignKeyServiceImplTest,SecurityAuditOutboxMetricsServiceTest,SecurityAuditOutboxControllerTest,BffTenantSwitchSecurityAuditIngressControllerTest,BffControllerTest,BffServiceTest,RestTemplateBffTenantSwitchSecurityAuditIngressTest,BffRuntimeConfigurationTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

## 发布证据缺口

1. 目标 MySQL 与 KingbaseES E2/E3 执行记录。
2. 多节点 Outbox 条件认领、超时恢复、重复投递和死信演练。
3. 真实应用进程连接目标库的 ORM / 事务集成验证。
4. BFF ingress 在目标网络中的超时、重试和分区演练。
5. CI 安全合同与兼容矩阵阻断。
6. 真实客户端和真实 IdP 验收。
7. Prometheus/Grafana 抓取与生产告警路由。
8. 外部审批、可追溯发布物和发布门禁记录。
