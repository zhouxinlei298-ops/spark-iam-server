# 受信内部内省：框架端口与宿主范围策略实施记录（2026-10-15）

> 定位：本文件是 [受信内部内省实施计划](par-trusted-introspection-plan-20261014.md) 的 **T1 / T2 / T3 实施记录**。
> 计划本身（语义、范围模型、验收矩阵）未改动；本文只记录已落地的代码、配置、验证证据与仍未闭环的项。
> 状态：**代码已实现，默认关闭（零行为变化）**；未做目标环境验收。开发环境契约已出现
> `spark.iam.introspection-client-id=AP20261014103`，但该 client 仍与 BFF 共用，内省专用客户端尚未登记。

## 1. 已实施范围

| 阶段 | 内容 | 状态 |
| --- | --- | --- |
| T1 | 框架策略端口 `TokenIntrospectionScopePolicy` + 默认实现（同 client）+ 自动配置注入 | 已实现，两线通过 |
| T2 | 宿主范围策略（受信白名单 + 同租户 / 显式 client 集合）+ 开关 | 已实现 |
| T3 | 跨客户端内省限流 + 审计 | 已实现 |
| T4 | 内省专用客户端登记 | **未完成**：当前 dev 契约暂用 `AP20261014103`，与 BFF 共用同一 client；专用 client 与 `trusted-callers` 尚未登记 |
| T5 | `apollo-iam-server` 配置切换 | **部分完成**：Apollo dev 契约已提供 `spark.iam.introspection-client-id` / secret 配置；实际 Nacos 生效与 dev 联调待确认 |
| R-04 | 内省扩展字段（`tenant_id` / `aud`）注册与组装 | 已实现（第二段，见 §7） |

## 2. 代码落点

框架 `spark-iam`（Boot2 / Boot3 共用核心 `iam-authorization-server`）：

| 文件 | 作用 |
| --- | --- |
| `.../server/revocation/TokenIntrospectionScopePolicy.java` | 端口：只回答「调用方能不能自省这张票」 |
| `.../server/revocation/SameClientIntrospectionScopePolicy.java` | 默认实现 = 同 client；空调用方保留既有内部路径语义 |
| `.../server/revocation/TokenIntrospectionHandler.java` | 增加接收策略的构造重载；`belongsToClient` 改为委托策略 |
| `.../server/support/AuthorizationServerInfrastructureFactory.java` | 工厂新增带策略的重载，旧签名保留 |
| `iam-spring-boot2-parent/iam-spring-boot-autoconfigure/.../IamAuthorizationServerAutoConfiguration.java`、`iam-spring-boot3-parent/...` | 注入 `ObjectProvider<TokenIntrospectionScopePolicy>`，**保留 `@ConditionalOnMissingBean`** |
| `iam-core/.../audit/IamAuditAttribute.java` | 新增通用审计字段 `TARGET_CLIENT_REFERENCE`（区分「已验证调用方」与「被自省的目标客户端」） |

宿主 `spark-iam-server`（`org.apollo.oauth.iam.protocol.infrastructure.introspection`）：

| 文件 | 作用 |
| --- | --- |
| `ApolloTenantIntrospectionScopePolicy` | 判定顺序：白名单外回落默认 → 同 client 放行 → 跨客户端限流 → 显式 allow-list → 同租户；异常一律 fail-closed |
| `ApolloIntrospectionScopeProperties` | 配置键（见 §3） |
| `ApolloIntrospectionScopeConfiguration` | `enabled=true` 才注册策略 Bean；缺 Redis 时启动即失败，避免悄悄退化为「全部拒绝」 |
| `RedisApolloIntrospectionRateLimiter` | Redis 固定窗口，键只含已验证 client id；Redis 异常 → 拒绝 |
| `ApolloIntrospectionAuditRecorder` | best-effort 写 `sys_iam_audit_record`：调用方 client、目标 client、目标租户、判定结果、correlation id；**不接收 token 原文** |

## 3. 配置与回滚

```yaml
iam:
  introspection:
    scope:
      enabled: false                      # 缺省 false = 现状（同 client）
      trusted-callers: [ ]                # 受信调用方（已验证 client id）
      client-allow-list: [ ]              # 非空时只认该集合（比同租户更紧）
      cross-client-rate-limit: 60         # 单窗口跨客户端内省上限
      cross-client-rate-window: 1m
```

- 关闭开关 = 移除策略 Bean = 回到框架默认「同 client」，可作为单点回滚；
- 移除白名单条目 = 单点收紧到现状；回滚方向始终更严，不存在回滚后变宽松的路径。

## 4. 验证证据（本地，2026-10-15）

| 层 | 命令 | 结果 |
| --- | --- | --- |
| 框架 Boot2 全量 | `spark-iam`: `mvn -o test -pl iam-core,iam-authorization-server,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am`（JDK 8） | BUILD SUCCESS；`iam-spring-web` 245、autoconfigure 166、`iam-authorization-server` 22 |
| 框架 Boot3 全量 | 同上换 `iam-spring-boot3-parent/…`（JDK 21） | BUILD SUCCESS；`iam-spring-web-jakarta` 244、Boot3 autoconfigure 132 |
| 共享 golden | 两线 `OAuth2ProtocolMvcGoldenTest` | 各 48 向量全绿，**golden 未改动** |
| 内省 HTTP 契约 | 两线 `OAuth2IntrospectionRevocationHttpIntegrationTest` | 各 8 通过，含「范围外仅 `{"active": false}`」与「注入策略后可跨 client」 |
| 宿主策略单测 | `spark-iam-server`: `mvn -o test -pl authorization-server -Dtest='ApolloIntrospectionScopeConfigurationTest,ApolloTenantIntrospectionScopePolicyTest'` | 13 通过（同租户放行 / 跨租户拒绝 / 白名单外走默认 / allow-list 收紧 / 未知 client 拒绝 / 限流拒绝 / 审计失败不改判定 / 异常 fail-closed / 开关未启用不注册 Bean） |
| 宿主装配回归 | `mvn -o test -pl authorization-server -Dtest=SparkIamAuthorizationServerAssemblyTest` | 10 通过 |

未执行：目标环境（dev/test）联调、真实 IAM 自省调用、Nacos 配置发布、内省专用客户端登记。

## 5. 仍未闭环（沿用计划 §8 / §10 编号）

1. ~~**R-04 / §8.4 已核实为真实缺口**~~ → 已在第二段实现（见 §7）；仍需与 IAM 侧联调验证真实响应。
2. **T4**：内省专用客户端（`server` 类型 + 客户端密钥 + `client_secret_post`）需在 dev 环境登记并加入白名单，
   才能让范围策略真正生效；登记清单见计划 §6.1。
3. **T5**：`apollo-iam-server` 侧改为「自省凭据与 BFF 凭据独立登记」并同步 Nacos 契约文档，本轮未动该仓库。
4. **R-07**：`request_uri` 与 `recovery_token` 在 `/authorize` 上的共存语义仍未定，属 PAR 宿主（②）范围。
5. **R-08**：AS 级 `require_pushed_authorization_requests` 的打开时机仍在两个 BFF 改造之后。

## 6. 关联

- [受信内部内省实施计划](par-trusted-introspection-plan-20261014.md)（T1–T3、验收矩阵）
- [IAM 准入与 PAR 宿主实施计划](iam-admission-par-host-plan-20261013.md)（② 宿主能力，未开始）
- [`spark-iam` Token Introspection 运行机制契约](../../../spark-iam/docs/23-token-introspection-runtime-contract.md)（§3.3 已由【目标】更新为【现状】）
- [`spark-iam` 内省行为扩展、使用注意事项与名词解释](../../../spark-iam/docs/24-introspection-extension-cautions-and-glossary.md)
  （扩展点总表、避坑清单、术语口径；宿主改内省行为前先读这份）

## 7. 第二段：内省扩展字段（R-04）

### 7.1 事实核对（本轮结论）

- RFC 7662 里 `aud` 是可选字段，但框架内省活跃契约只声明 `active`/`scope`/`client_id`/`username`/
  `token_type`/`exp`/`iat`/`sub`/`iss`，`tenant_id` / `aud` **只能走扩展位**（与计划 §8.4 一致）。
- 调用方实际需要什么：`apollo-iam-server` 的 `AdmissionServiceImpl#checkTokenBinding` 要求
  `client_id` / `tenant_id` / `scope` / `aud` 四项全部非空且命中绑定，缺任一即 fail-closed；
  其 `SparkIamIntrospectionClient` 把 `tenant_id` 按**字符串**读、`aud` 按字符串或数组读。
- 值来源（服务端已有事实，不需新 DDL）：`tenant_id` = 注册客户端 `attributes.tenant_id`；
  `aud` = 授权聚合里持久化的 RFC 8707 授权资源
  （`AuthorizationStorageProjection.AUTHORIZED_RESOURCE`，由 `TokenIssuanceSupport` 在携带
  `resource` 的授权请求上写入）。

### 7.2 框架改动

| 文件 | 改动 |
| --- | --- |
| `.../server/revocation/TokenIntrospectionFieldContributor.java` | 新增扩展字段贡献端口（`contribute(callerClientId, authorization)`），默认 `NO_OP` |
| `.../server/revocation/TokenIntrospectionHandler.java` | 可选贡献点（setter，语义同 `issuer`）；只有 active 响应才调用；贡献异常 → 日志 + `active=false`（fail-closed，不 500、不泄漏诊断） |
| `.../server/support/AuthorizationServerInfrastructureFactory.java` | 工厂新增带贡献点的重载，旧签名保留 |
| Boot2 / Boot3 自动配置 | 增加 `ObjectProvider<TokenIntrospectionFieldContributor>` 注入，未注册时行为不变 |
| `TokenIssuanceSupport` / `RefreshTokenGrantHandler` | 把 `"authorized_resource"` 字面量收敛到 `AuthorizationStorageProjection.AUTHORIZED_RESOURCE`（同一契约词只有一个所有者） |

### 7.3 宿主改动

| 文件 | 改动 |
| --- | --- |
| `.../protocol/infrastructure/introspection/ApolloIntrospectionFieldContributor.java` | 只对 `trusted-callers` 内的调用方输出 `tenant_id`（客户端租户）与 `aud`（授权资源）；缺事实时省略字段，不猜默认值 |
| `.../protocol/infrastructure/introspection/ApolloIntrospectionScopeConfiguration.java` | 同一开关下注册贡献 Bean |
| `bootstrap/config/ApolloProtocolFailureRenderingConfiguration.java` | 在内省活跃端点登记 `tenant_id` / `aud` 两个扩展名（登记本身不产生字段） |

### 7.4 验证（本地，2026-10-15）

| 层 | 结果 |
| --- | --- |
| 框架 Boot2 全量（`iam-core` + `iam-authorization-server` + `iam-spring-web` + autoconfigure，JDK 8） | BUILD SUCCESS |
| 框架 Boot3 全量（对应 jakarta/3 线，JDK 21） | BUILD SUCCESS |
| 共享 golden（两线） | 各 48 向量全绿，**golden 未改动** |
| 内省 HTTP 契约（两线） | 各 9 通过，新增「已登记扩展字段出现在活跃响应里」 |
| 框架贡献点单测 | 5 通过（默认零字段、字段与调用方身份传递、null 结果、贡献异常 → inactive、非活跃不调用） |
| 宿主贡献点单测 + 开关单测 | 6 + 2 通过（受信/非受信、无受众、无租户、客户端已删除、不含令牌值） |
| 宿主装配回归 | `SparkIamAuthorizationServerAssemblyTest` 10 通过 |

宿主 `authorization-server` 全量仍为 1499 用例、5 个失败，失败集合与本轮改动前完全一致
（`SsoSessionEffectTest`、`AuthenticationMapperTenantContractTest`、
`AuthorizationInteractionControllerContextBindingTest`），与内省路径无关，未在干净检出上做基线对比。

### 7.5 仍未闭环

1. **`aud` 依赖第三方携带 `resource`**：只有授权请求带 RFC 8707 `resource` 时才持久化授权资源；
   第三方若不带，内省响应就没有 `aud`，IAM 侧按空值 fail-closed 拒绝。这是接入契约（需要第三方
   在 PAR / authorize 请求里带 `resource`），不是授权服务器可以替它猜测的项。
2. 真实环境联调（IAM 自省 → 内省响应字段 → userinfo）未做；T4 内省专用客户端仍未登记，
   因此 `trusted-callers` 目前不会有匹配项，贡献逻辑在本机不会真实生效。
