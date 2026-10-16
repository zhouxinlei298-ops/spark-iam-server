# Step 7：`/authorize` 消费 `request_uri` 交付（2026-10-16）

## 1. 已完成

SP2-3 与 SP2-5 的框架侧落地：授权端点解析并原子消费 `request_uri`，把存储快照作为唯一授权参数来源
交给原有 interaction / Consent / MFA 链路，并继承 R-07 冻结的恢复 lineage。

- 新增 `PushedAuthorizationAuthorizeResolver`（web-core）：严格校验"只允许 `client_id` + `request_uri`"、
  拒绝重复参数、在可信 `OauthContext`（client + 租户）边界内原子消费引用，并把失败统一收敛为
  `invalid_request`（存储故障为受控 500），不携带可信回调、不回退普通授权。
- 新增 `PushedAuthorizationWebRequest`（web-core）：PAR 请求视图。授权参数全部来自快照，
  `request_uri` / `recovery_token` 不再向下游暴露；`parameterMap`/`parameterValues` 同步收敛，
  因此既有的重复参数校验、`resource` 空值校验、PKCE 与 scope 判定都在快照上重跑一遍（防御性重校验）。
- 授权端点控制器（Boot2 `javax` / Boot3 `jakarta`）：进入交互前完成上述消费；交互页面解析改用
  本请求已验证的授权请求（PAR 请求取快照），避免宿主页面解析器因浏览器不再携带 `scope` 而拿到空上下文。
- 交互编排（web-core）：携带 lineage 的 PAR 引用使新交互继承 `recovery_attempt`，授权端点不再消费任何
  恢复凭据；未走 PAR 的请求保持原有一次性 `recovery_token` 语义不变。
- 自动配置（两条发行线）：`PushedAuthorizationAuthorizeResolver` Bean 常驻（存储可为空），
  授权端点控制器注入该解析器。

接入、错误矩阵与回滚见 [PAR 端点指南](../../../spark-iam/docs/10-par-endpoint.md)。

## 2. 未完成

- **宿主未接线**：`spark-iam-server` 仍未注册 `PushedAuthorizationRequestStore`，因此本仓虽然具备消费能力，
  但 PAR 端点不可达、`/authorize` 收到 `request_uri` 时会按"PAR 未装配"返回 `invalid_request`。
- 客户端级强制 PAR（SP2-7）与 AS 级强制未启用：服务端 `RegisteredClient` 仍缺有类型字段，
  `/authorize` 未做"该客户端必须走 PAR"的判定；直接参数链路对未登记客户端保持可用。
- BFF 侧改造（Step 8）、旧 `recovery_token` 直接入口的退役范围、真实环境联调与发布均未开始。

## 3. 风险

- 参数严格性：只允许 `client_id` + `request_uri` 意味着任何宿主或前端附加的查询参数（如自定义 `lang`、
  `tenant`）都会让 PAR 请求被拒。这是按 R-07 契约（"仅包含 client_id 和 request_uri"）实现的 fail-closed
  行为，BFF 接入时必须保证跳转 URL 不带额外参数。
- 授权端点的存储故障响应为 500 + 通用描述 + 收敛错误码（`iam_error_code=server_error`），与 PAR 端点的
  201/400 错误契约不同属两个端点契约；消费方需按 HTTP 状态而非 `error` 字段区分服务端故障。
- PAR 请求无法再携带 `recovery_token`（会被拒绝），所以旧的一键恢复入口对 PAR 客户端不可用；
  BFF 必须在 Step 8 用 `bindRecoveryAndIssue` 走"新 PAR + 新 state/nonce/PKCE"的恢复链。
- 仍未接线宿主，存在"框架支持、宿主未开"的落差；上线前必须按环境核对存储 Bean 与跳转参数。

## 4. 下一步

停止于 Step 7。用户回复"继续"后进入 Step 8：BFF PAR（`client_secret_post`、强制 Redis 共享存储、
浏览器只带 `client_id` + `request_uri`、多实例/回调/过期/重放与 `recovery_token` 恢复链）。

## 5. 实际检查结果

spark-iam：分支 `feat-passkey`，HEAD `51e0efb74264cfa7d3cef9819170d9402d530a55`（与本轮开始一致）。
spark-iam-server：分支 `master`，HEAD `81d9be4051b50b87095a095cbe0512cc00e59215`，本轮只改文档，
未运行宿主 Java reactor、未安装或发布框架制品。

两线端到端测试直接驱动真实 `POST /oauth/par` 与 `GET /oauth/authorize`（含真实 `InMemoryPushedAuthorizationRequestStore`、
真实 `AuthorizationEndpointRoute` 与交互存储），不是只调用解析器的单元测试。

## 6. 变更文件清单

spark-iam：

- `iam-web-core/.../server/par/PushedAuthorizationAuthorizeResolver.java`（新增）
- `iam-web-core/.../server/par/PushedAuthorizationWebRequest.java`（新增）
- `iam-web-core/.../IamWebRequestAttributes.java`（新增 `PUSHED_AUTHORIZATION_REQUEST` 属性契约）
- `iam-web-core/.../interaction/AuthorizationInteractionOrchestrator.java`（继承 PAR lineage）
- `iam-spring-boot2-parent/iam-spring-web/.../mvc/OAuth2AuthorizationEndpointController.java`
- `iam-spring-boot3-parent/iam-spring-web-jakarta/.../mvc/OAuth2AuthorizationEndpointController.java`
- `iam-spring-boot2-parent/iam-spring-boot-autoconfigure/.../web/IamAuthorizationServerWebAutoConfiguration.java`
- `iam-spring-boot3-parent/iam-spring-boot3-autoconfigure/.../web/IamAuthorizationServerWebAutoConfiguration.java`
- 测试：两线 `PushedAuthorizationAuthorizeHttpIntegrationTest`（各 8 项）、两线
  `IamAuthorizationServerWebAutoConfigurationTest`（解析器 Bean 断言）
- 文档：`docs/10-par-endpoint.md`（新增 `/authorize` 消费与错误矩阵章节）

spark-iam-server（仅文档）：

- `docs/implementation-plans/spark-iam-step7-authorize-consumption-20261016.md`（本文件）
- `docs/implementation-plans/spark-iam-overall-implementation-plan-20261015.md`
- `docs/implementation-plans/iam-admission-par-host-plan-20261013.md`
- `docs/implementation-plans/par-recovery-r07-contract-step4-20261016.md`

## 7. 验证命令与结果

工作目录 `spark-iam`，两条发行线串行执行：

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test \
  -pl iam-core,iam-authorization-server,iam-client-configuration,iam-oauth2-client,iam-oidc-client,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am

JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn -o test \
  -pl iam-core,iam-authorization-server,iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am \
  -Dspark.test.redis-server=/private/tmp/redis-7.2.7/src/redis-server
```

Boot2：BUILD SUCCESS，1949 项，失败/错误/跳过 0，33.803 s；日志 `/private/tmp/spark-step7-boot2.log`。
Boot3：BUILD SUCCESS，2034 项，失败/错误/跳过 0，33.073 s；日志 `/private/tmp/spark-step7-boot3.log`。

端到端矩阵（两线各 8 项，`PushedAuthorizationAuthorizeHttpIntegrationTest`）：

| # | 场景 | 断言 |
| --- | --- | --- |
| 1 | PAR 签发 → `/authorize` 消费 | 200 `consent_required`；交互上下文保存快照的 state/redirect/scope/PKCE，无 `recovery_attempt` |
| 2 | Consent 通过 | 302 到登记回调，带 `code` 与快照 `state`；Consent 落库 |
| 3 | 重放同一 `request_uri` | 400 `invalid_request`，交互创建次数仍为 1 |
| 4 | 混带 `state` / `recovery_token` / `interaction_id` | 各 400 `invalid_request`，0 交互，引用未被消费 |
| 5 | 重复 `request_uri` | 400 `invalid_request` |
| 6 | 过期引用（可变时钟 +61s） | 400 `invalid_request`，0 交互 |
| 7 | 未知引用 / 跨 client / 跨租户 | 各 400 `invalid_request`；失败后合法租户仍可消费同一引用 |
| 8 | PAR 未装配（无存储 Bean） | 400 `invalid_request`，不回退普通授权 |
| 9 | 存储不可用 | 500，通用描述 + `iam_error_code=server_error`，不含内部码与内部描述，0 交互 |
| 10 | 恢复 lineage 引用（`bindRecoveryAndIssue`） | 新交互属性含 `recovery_attempt=true` |
| 11 | 未带 `request_uri` 的直接参数授权 | 既有 Consent → code 链路不变 |

回归证据：同 reactor 内既有 `OAuth2AuthorizationConsentHttpIntegrationTest`、`OidcHttpFlowIntegrationTest`、
`AuthorizationInteractionOrchestratorTest`、`OAuth2ProtocolMvcGoldenTest`（含 Discovery 契约）全部通过，
证明 interaction / Consent / MFA / Recovery 语义未回归。

上述结果代表本地编译与测试通过，不代表打包、发布或目标环境验收；未 commit、未安装制品、未改 Nacos。

## 8. 未决事项及影响

1. 客户端级强制 PAR（SP2-7）与框架服务端 `RegisteredClient` 的有类型字段仍缺失：强制判定无法实现，
   这是 Step 8 灰度与 AS 级强制的共同前置。
2. 旧 `recovery_token` 直接入口的退役范围仍未冻结（R-07 记录中的待明确项）：PAR 请求已拒绝该参数，
   但非 PAR 客户端的直接恢复链路保持可用，退役需要与 BFF 改造同步评估。
3. 宿主接线（PAR 存储 Bean）仍未落地，Step 8 必须先完成该装配才能跑通 BFF 端到端链路。
4. 参数严格性对宿主的约束需要写进接入文档：跳转 URL 只能有 `client_id` 与 `request_uri`。
