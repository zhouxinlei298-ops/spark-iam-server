
# Spark IAM 可信单点退出方案计划（已废弃）

> **状态：已废弃 / 被取代（2026-11-10）**
>
> 本方案提出的自定义可信退出意图与 HMAC 票据（`logout_intent`、`/internal/logout-intents`、
> `TrustedLogoutIntent*`、`LogoutTicketCodec`）已从代码与配置中删除，退出收敛为标准
> OIDC RP-Initiated Logout + `id_token_hint`（`sub`/`sid` 绑定当前 SSO 会话）。
> 权威设计见 [`054-standard-oidc-logout-plan-20261110.md`](054-standard-oidc-logout-plan-20261110.md)。
>
> 本文件仅作历史记录：其中共享 Redis 确认存储、确认凭据浏览器绑定、原会话/代际绑定、
> `PROCESSING` 租约与恢复调度、BFF 退出事务与 `/tenant/:tenant/signed-out` 展示上下文
> 被 054 保留；`logout_intent` 参数、票据签发/校验、服务凭据与客户端白名单已作废。
> 下文所有关于「免确认由 intent 完成」「默认 `TRUSTED_INTENT_ALLOWED`」的描述均属历史，
> 不代表当前行为。

日期：2026-11-06

修订：2026-11-08 纳入可靠性复核，修正确认快照、Cookie、原子消费、SSO 会话绑定、主题来源与分阶段迁移；增加风险验收矩阵及故障恢复契约。

状态：设计与首批实现推进中。Shared intent 模型/store、固定会话撤销契约、BFF logout transaction 契约/宿主迁移、`logout_intent` 失败关闭入口、共享 Provider 确认存储和恢复调度器已有代码与定向验证；三主三副本 Redis Cluster 下的退出确认故障切换（主节点关闭、副本提升、拓扑刷新、claim 接管、旧 owner 拒绝、PROCESSING 保留、终态不复活）已定向通过。浏览器跨实例、多实例调度、发布/回滚和生产集群验收未完成。此前单次浏览器触发成功不构成集群故障根因或 SSO 撤销验收证据。

仓库：`spark/spark-iam-server`

关联消费方计划：`work-apollo/apollo-platform/docs/implementation-plans/platform-unified-login-implementation-plan-20261106.md`

## 1. 背景与问题

`spark-iam-server/user-web-bff` 当前有两类退出：

| 端点 | 行为 |
| --- | --- |
| `POST /bff/logout` | 本地 BFF Session 清理，撤销平台侧 token；不清理 Spark IAM SSO |
| `POST /bff/logout-oidc` | 本地退出后返回 OIDC end-session URI；浏览器跳转认证中心 |

OIDC 退出会进入 Spark IAM 核心框架的 `LOGOUT_CONFIRMATION_REQUIRED` 交互，浏览器必须先经过 `logout-confirm` 页面。核心端点只接受一次性、HTTP session 绑定、`POST` 提交的 `logout_confirmation` 凭据。这是防止攻击者诱导浏览器访问伪造 logout URL、静默踢出用户全局 SSO 的 CSRF 防线。

当前 OIDC 客户端构造器 `OidcEndSessionRequest` 明确构造“无 `id_token_hint`”的退出请求；`user-web-bff` 的长期 `BffSession` 也没有保存原始 ID Token。因此现有系统不能直接通过 `id_token_hint` 跳过确认页。

## 2. 目标

为第一方可信客户端提供可选的免确认单点退出能力，同时保持默认退出确认页不变。

目标：

1. 用户在已登录的第一方系统显式退出时，本系统先完成本地退出；
2. BFF 调用 Spark IAM 受信任内部接口创建一次性 `logout intent`；
3. 浏览器顶层跳转 OIDC end-session 端点时携带该 intent；
4. Spark IAM 校验当前 SSO 的 issuer、规范化 subject、会话标识及代际、client、tenant、intent、TTL 和一次性状态；
5. 满足可信策略时跳过确认页，直接清理 SSO；
6. 清理后继续支持 `post_logout_redirect_uri` 和 `state` 回调。

默认行为：

```text
未配置可信退出策略的 client：
  仍然必须经过 logout-confirm 页面。
```

## 3. 明确不做什么

- 不把全局“跳过退出确认”做成简单开关；
- 不允许前端直接生成或提交可信 intent；
- 不允许使用长期有效的全局免登出确认凭据；
- 不用 `id_token_hint` 单独替代确认页；
- 不把 ID Token 返回给前端；
- 不改变第三方 client 的默认确认要求；
- 本计划不含 Apollo Platform 实施，Apollo Platform 本期仍只做本地退出。

## 4. 方案对比

### 方案 A：补齐 `id_token_hint` 链路

当前框架只具备 `id_token_hint` 接收侧能力：

- `OidcLogoutEndpointController` 可解析、校验 hint；
- `TokenVerifier.verifyLogoutHint` 可校验签名、issuer 和 claims；
- 校验通过后仍强制进入确认流程。

若补齐客户端侧，需要：

1. BFF 登录后保存原始 ID Token 或专用 logout hint；
2. 退出时构造带 `id_token_hint` 的 end-session URL；
3. Provider 校验 hint 与当前 SSO subject、client、tenant 匹配；
4. 定义 hint 轮换、过期、失效和审计策略。

问题：

1. 原始 ID Token 放入 URL 会扩大浏览器历史、代理和日志泄露面；
2. `verifyLogoutHint` 允许放宽过期校验，旧 token 可能长期可重放；
3. hint 只能识别身份和 client，不能可靠证明当前用户意图；
4. 不适合单独作为免确认凭据。

结论：`id_token_hint` 可以保留为辅助校验，不推荐作为免确认的核心凭据。

### 4.1 能力定位与模式约束

Trusted Logout Intent 是 `spark-iam` 框架侧的可选协议扩展能力，宿主通过端口和 client policy 接入；
不得在 `spark-iam-server` 内复制一套绕开框架退出生命周期的宿主专用免确认逻辑。

框架与宿主必须遵守以下模式约束：

1. 默认模式始终是 `LOGOUT_CONFIRMATION_REQUIRED`；
2. `spark-iam-server` 当前对外行为是退出确认页，接入本机制前不得发生兼容性变化；
3. 交付默认策略下，`id_token_hint` 只作为身份、client 和 SSO session 绑定校验的辅助输入；校验通过仍进入确认页；
4. `TrustedLogoutIntentPort` 缺失、不可用或校验失败时，不允许免确认；具体失败和重新建立确认事务规则按 §5.3；
5. `TRUSTED_INTENT_ALLOWED` 只能由显式 client policy 开启，不能由全局配置、URL 参数或 BFF 请求体单方面开启。

验证阶段可对指定测试 client 短暂启用 `id_token_hint` 模式，用于核验发送、签名、issuer、
`aud`/`azp`、subject 和 `sid` 与当前 SSO session 的绑定。默认配置仍为确认模式；验证配置必须限定
client、环境和时限，不能通过请求参数开启。如验证包含 hint 免确认分支，必须同时完成当前会话绑定和
该分支的安全准入验证，不能仅以签名有效作为放行条件。验证后恢复 `CONFIRMATION_REQUIRED`，重新验证确认页。

| 模式 | 框架能力 | 本宿主交付要求 |
| --- | --- | --- |
| 默认确认 | 无 intent 或只有有效 hint 时进入确认页 | `spark-iam-server` 最终默认保持此模式 |
| 可信 intent | 受信任服务身份、client policy 和全部绑定同时成立时允许免确认 | 可选能力；本计划不授权生产逐步放开 |
| 临时 hint 验证 | 指定测试 client 的有界验证配置 | 记录配置快照，验证后恢复确认并回归；不得遗留全局跳过开关 |

接收并验证 `id_token_hint` 与允许它触发免确认是两项独立能力；不能因补齐客户端发送能力而改变宿主默认策略。

### 方案 B：Trusted Logout Intent（推荐）

新增一次性受信任退出意图，由已通过 BFF Session 和 CSRF 校验的本地退出动作在服务端创建。浏览器只携带短 TTL 的 intent 引用，不携带 ID Token。

安全属性：

1. 高熵随机 `intentId`；
2. 服务端创建，前端不可生成；
3. 一次性消费；
4. TTL 建议 1~5 分钟；
5. 绑定 issuer、规范化 subject、client、tenant、原始 SSO 会话及代际，以及 state 与回调 URI；
6. 仅对显式允许的第一方 client 生效；
7. 默认 client 仍必须确认。

## 5. 推荐流程

### 5.1 创建 intent

1. BFF 校验本地 Session 和 CSRF，并确认用户请求的是 OIDC 全局退出；普通 `/bff/logout` 仍只做本地退出。
2. 在删除本地 Session 前，读取一次可信注册信息和身份，保存不可变退出上下文：client、issuer、认证租户、
   规范化 subject、可信 SSO 会话证据、展示上下文、受管回调 URI；创建独立 BFF 回调事务。
3. 完成本地会话撤销；本地会话存储失败必须明确失败，不能只清 Cookie 后宣称撤销成功，也不发起免确认退出。
4. 使用独立的服务身份调用 `POST /internal/logout-intents`。服务身份不能依赖刚刚撤销的用户 Access Token。
5. Provider 校验服务身份与 client/tenant 授权范围、登录会话证据和 policy，签发短 TTL intent；失败不恢复本地会话。

接口输入示例（字段契约，不代表可相信任意请求体声明）：

```text
clientId
issuer
subject
tenantId
ssoSessionEvidence
postLogoutRedirectUri
state
```

`ssoSessionEvidence` 必须能由 Provider 验证并关联至原 SSO 会话及代际，例如已验证的 OIDC 登录证据中
受保护的会话关联。BFF 不读取 Provider SSO Cookie，也不直接访问 Provider Store。缺失可信会话证据时，
本次使用普通确认流程；不能仅凭调用方自报 subject 或未验证的 sid 创建免确认 intent。

内部入口必须使用可验证的服务身份（例如既有服务凭据或 mTLS）并执行按调用方配置的 client/tenant 授权，
不能以“处于可信网络”替代认证。限制请求大小、创建频率、TTL 和存量；凭据及 intent 不记入日志。
该接口通过 HTTP/稳定契约跨边界协作，同 JVM 部署也不能使 BFF 直接调用 Provider 内部 Service/Store。

### 5.2 构造退出地址

BFF 返回：

```text
${end_session_endpoint}
    ?client_id=<client_id>
    &logout_intent=<intentId>
    &post_logout_redirect_uri=<registered-uri>
    &state=<state>
```

`post_logout_redirect_uri` 仍按已有登记值精确校验。前端必须顶层导航，不能 iframe。

### 5.3 Provider 消费 intent

1. 严格解析参数，拒绝重复或冲突的安全参数；无 intent 时进入普通确认流程。
2. 有 intent 时先检查格式，读取待消费记录和当前 SSO；读取不会删除记录。
3. 校验 TTL、issuer、规范化 subject、SSO 会话标识及代际、client、tenant、state 精确一致，
   回调 URI 同时满足原事务绑定与当前 client 登记值精确匹配。
4. 重新检查当前 client 的 `logoutConfirmationPolicy == TRUSTED_INTENT_ALLOWED`；不使用请求体声明作为策略。
5. 通过 store 的条件原子操作领取事务，条件至少包含记录版本、预期绑定和有效期；只允许一个执行者取得原始快照。
   初次读取与领取之间发生变化必须失败，不得用裸 `GETDEL` 替代。
6. 仅对该快照内固定的原 SSO 会话执行幂等撤销，记录阶段和结果；部分失败按 §16 的恢复规则处理。
7. 仅在该退出流程已满足完成条件后，使用受管 URI 构造器回传原始 `state`，不能手工拼接查询字符串。

口径裁决（2026-11-08）：本节为唯一行为口径；§8.1 中“缺少端口或策略关闭时继续进入确认”的表述被本节替代，
同一请求不得降级为普通确认。框架当前对显式 `logout_intent` 返回 `invalid_request`（400），与本口径一致。

失败行为固定为：

- 存储/服务依赖不可用：返回受控协议错误，不跳过校验、不宣称 SSO 已退出；
- 格式错误、参数篡改、错误绑定或重放：拒绝，不能烧掉另一笔合法事务；
- intent 过期、策略关闭、缺少端口或缺少可信原会话证据：终止该免确认事务并返回受控协议错误。若产品确实需要继续退出，必须由客户端重新发起一个不带旧 intent 的 end-session 请求，建立绑定当前会话的新确认事务；同一请求不得降级为普通确认，也不能复用旧凭据或自动重试撤销新会话；
- 原 SSO 已退出：只有具备匹配该原会话的完成记录，或能可靠判定该原会话已不存在时，按幂等规则处理；
  存储不可用不等同于“已退出”。

免确认 intent、Provider 确认凭据和 BFF callback state 各有独立的 store、生命周期和信任边界，不得相互代用。

### 5.3.1 免确认链路评估（2026-11-08）

当前实现选择 §5.3 的 fail-closed：显式 `logout_intent` 返回 400，不降级、不复用旧授权。要实现真正的免确认，BFF 不能单独签发 intent，原因：

- §5.3 要求 intent 绑定原 SSO 会话标识及代际；
- BFF 只持有自己的会话与 OAuth token，不掌握 AS 的 SSO 会话 id/generation；
- 若由 BFF 自签，AS 无法验证“该 intent 对应哪一次 SSO 会话”，免确认会退化为“任意 BFF 会话可免确认”，削弱安全边界。

建议的最小可信流程（需单独立项）：

1. BFF `logout-oidc` 携带服务 token 调 AS 内部端点 `POST /internal/logout-intents`；
2. AS 从当前 SSO cookie/会话解析 client、subject、sessionId、generation，生成一次性 intent 引用并存入共享 Redis（短 TTL），返回引用；
3. BFF 将 `logout_intent=<引用>` 放入 end-session URI；
4. AS `/oauth/logout` 读取引用，校验 client/subject/sessionId/generation/TTL，条件领取（一次性），通过后仅撤销该快照会话并回调；
5. 任一步失败按 §5.3 返回受控错误；签发、消费、拒绝均写审计。

工作量与风险：跨 BFF/AS 两仓，新增内部端点与服务 token、共享存储 key 契约、一次性领取脚本、审计与负向回归；属于安全边界变更，需产品/安全评审后单独立项，不在本次收口内实现。

## 6. 数据模型

### 6.1 Client 登记策略

由已登记 client 的权威协议策略持有该字段，运行时通过 RegisteredClient/Snapshot 消费；不维护第二份可独立覆盖的 profile 策略：

```text
logoutConfirmationPolicy
```

枚举：

```text
CONFIRMATION_REQUIRED       默认值
TRUSTED_INTENT_ALLOWED      允许第一方可信 intent 免确认
```

不提供通用 `skipLogoutConfirmation` 字段，避免被误配置成全局关闭 CSRF 防线。

落地清单必须覆盖 MySQL/PostgreSQL 增量迁移及字段注释、管理面 DTO/VO/校验、读写映射、运行时 snapshot、
默认值和缓存失效。已有行、缺省字段及未知枚举均按 `CONFIRMATION_REQUIRED` 处理。策略关闭必须失效所有实例
缓存；无法确认最新策略时不得使用旧的允许值放行。灰度及回滚需验证策略生效延迟与旧实例行为。

### 6.2 Intent 存储

Redis key 不包含原始凭据：

```text
sso:logout:intent:v1:{sha256(intentId)}
```

内容：

```text
schemaVersion / recordVersion
issuer / canonicalSubject / clientId / tenantId
ssoSessionRef / ssoSessionGeneration
state
postLogoutRedirectUriHash
createdAt / expiresAt
status / executionOwner / leaseUntil / completedStages
```

`ssoSessionRef` 为服务端固定的非凭据引用，不是 SSO Cookie；subject 需按 issuer/client 身份映射规范化，
不能假定 RP 的 pairwise subject 等于 Provider 内部 subject。该映射尚未确定时不得开启对应 client 的免确认。

约束：

1. intent TTL 1~5 分钟；创建必须使用单条 `SET ... NX EX/PX` 或等价原子命令，不将 `SETNX` 和过期设置拆成两次操作；
2. 领取使用带条件的原子状态转换；记录版本、绑定、有效期必须与读取快照一致；
3. 不存储 Access Token、Refresh Token、ID Token 或 SSO Cookie，不输出原始 sid 或凭据；
4. URI hash 必须与请求中的完整 URI 精确匹配，且 URI 仍需通过当前注册信息校验；这里可保留 hash，
   因为初始 intent 请求带有原始 URI，进入执行阶段前需形成可恢复的受管请求快照；
5. 按 §16 保存短期执行/完成记录；Redis 原子性不代表主从切换后的强持久性或跨 store 恰好一次执行。

## 7. 协议参数

新增 Provider 本地扩展参数：

```text
logout_intent
```

该参数不属于 OIDC 标准参数。必须在协议文档中明确：

1. 只对配置为 `TRUSTED_INTENT_ALLOWED` 的第一方 client 生效；
2. 必须配合已登记 `post_logout_redirect_uri`；
3. 失败时不得降低为免确认；
4. 认证中心响应必须 `Cache-Control: no-store`；
5. 不允许第三方 client 使用。

## 8. 代码落位

### 8.1 spark-iam 框架侧

```text
iam-core/
  增加退出确认策略枚举与参数常量

iam-web-core/
  OidcLogoutConfirmationSupport 保持不变
  新增 TrustedLogoutIntentPort、通用 intent 模型与生命周期/store 端口

iam-redis/
  通用 intent store（实现前验证其与模型所在模块的依赖方向）

iam-spring-boot2-parent/iam-redis-spring-web/ 及 Boot3 兼容装配
  提供适用的框架集成，不在宿主复制通用 store

iam-spring-boot2-parent/iam-spring-web/
  OidcLogoutEndpointController 增加 intent 校验分支
  无 intent 进入普通确认；显式 intent 无法验证时按 §5.3 返回受控协议错误，不降级为确认

iam-spring-boot3-parent/iam-spring-web-jakarta/
  同步 Boot 3/Jakarta 实现
```

框架交付默认路径必须保证以下可观测行为；临时 hint 验证仅适用 §4.1 的限定配置，不改变默认路径：

1. 无 `logout_intent` 时进入 `LOGOUT_CONFIRMATION_REQUIRED`；
2. 默认缺少完整执行链路、`TrustedLogoutIntentPort` 或 client policy 不是 `TRUSTED_INTENT_ALLOWED` 时，
   显式 `logout_intent` 必须失败关闭并返回协议错误；同一请求不得复用旧授权或降级为普通确认。
   若用户仍要退出，必须重新发起无 intent 的请求建立新的当前会话确认事务；
3. 只有框架端口显式返回有效 intent，且 client policy 显式允许，且 subject/client/tenant/session 绑定全部通过时，
   才允许跳过确认页；宿主不得提供独立的“跳过确认”总开关。

核心框架只依赖端口，不直接依赖 Redis 或宿主数据库。

### 8.2 spark-iam-server 授权服务器

```text
authorization-server/
  iam/authorization/application/service/TrustedLogoutIntentApplicationService
  iam/authorization/application/model/ 创建 intent 的 DTO/VO（遵循本仓契约命名）
  iam/authorization/infrastructure/adapter/ 框架端口与宿主可信身份、client policy 的桥接
  iam/authorization/interfaces/internal/TrustedLogoutIntentInternalController
  iam/authorization/infrastructure/config/TrustedLogoutIntentConfiguration

  administration/oauth/ 按已有分层维护 client policy，并以稳定 Snapshot/Query 提供给运行时
```

内部控制器必须：

1. 校验服务间认证；
2. 校验调用方对 client/tenant 的授权及可信登录证据，不信任自报 subject；
3. 校验 client policy；
4. 只返回 intentId 和过期时间；
5. 不返回 ID Token 或 SSO Cookie。

### 8.3 spark-iam-server user-web-bff

```text
user-web-bff/
  application/service/BffLogoutApplicationService 扩展
  infrastructure/client/TrustedLogoutIntentClient
```

BFF 逻辑：

1. 先校验本地 Session 和 CSRF；
2. 先保存可信退出上下文和独立回调事务，再撤销本地 Session；本地撤销失败显式报错；
3. 使用独立服务身份调用内部 intent 接口；
4. intent 创建失败时保持本地撤销结果；本期回中立退出页，不宣称 SSO 已退出。若扩展确认回退必须按 §16.2 重新发起；
5. intent 创建成功时返回带 `logout_intent` 的 end-session URI。

## 9. `id_token_hint` 的定位

`id_token_hint` 可以作为后续增强，但不应是免确认的核心凭据。

可选增强：

1. BFF 加密保存原始 ID Token 或专用 logout hint；
2. 创建 intent 时将 hint 的 `sub`、`aud`、`sid`、`jti` 与 intent 绑定；
3. Provider 校验当前 SSO session 与 hint claims 一致；
4. 原始 token 不进入 URL，只在服务端校验；
5. ID Token 过期或 subject/tenant/client 不匹配时回退确认页。

如果未来要把标准 `id_token_hint` 放进 end-session URL，必须单独评估：

1. 浏览器 history；
2. 反向代理和网关日志；
3. Referer；
4. 缓存；
5. 旧 token 重放；
6. subject / sid / tenant 绑定。

## 10. 测试计划

### 单元与集成测试

| 场景 | 预期 |
| --- | --- |
| 默认 client 无 intent | 进入确认页 |
| 默认 client 带 intent | 终止免确认；需继续时按 §5.3 建立新确认事务 |
| `TRUSTED_INTENT_ALLOWED` client 无 intent | 进入确认页 |
| 合法 intent + issuer/subject/client/tenant/原 SSO 会话及代际全部匹配 | 免确认 SSO logout |
| intent 过期 | 受控失败；需继续时创建新确认事务 |
| intent 重放 | 拒绝 |
| intent subject 与当前 SSO subject 不一致 | 拒绝 |
| intent client 与 `client_id` 不一致 | 拒绝 |
| tenant 不一致 | 拒绝 |
| `post_logout_redirect_uri` 未登记或不精确匹配 | 拒绝 |
| 内部接口未认证 | 拒绝 |
| intent 创建成功但浏览器未完成 logout | intent TTL 后自动失效 |
| BFF 本地 Session 已删除后 intent 创建失败 | 仍保持本地退出完成 |

### 浏览器验收

1. 仅显式开启的测试 client 在合法 intent 下跳过确认；默认宿主与其他 client 仍显示确认页；
2. Spark IAM SSO Cookie 清理；
3. 其他接入应用不能静默复用旧 SSO；
4. 默认 client 仍显示确认页；
5. post logout callback 携带正确 `state`；
6. 刷新、后退、重复请求不重复触发退出成功状态；
7. intent 不出现在前端存储和业务日志。

## 11. 发布与回滚

按独立阶段实施，每阶段保留自己的验收与回滚证据；集群确认修复不等待 intent 或 BFF 重构：

1. **确认链路修复**：先交付框架共享确认 store、合法 Cookie、完整请求快照、原会话绑定和故障语义；
   Boot2/Boot3 行为一致，先由宿主在验证环境装配并完成跨实例验证，再进入目标环境发布。保持确认页模式。
2. **退出页上下文**：先发布公共 signed-out 路由、顶部 bar 和主题失败兜底，再发布 BFF 的 client→展示租户解析
   与事务扩展；避免后端先发出前端尚不支持的 URL。
3. **BFF 框架提取**：提供 core/Redis/Servlet 适配能力，宿主切换调用。与旧格式的兼容窗口结束后才删除自建 store。
4. **可选 intent 能力**：发布框架扩展、内部入口、client policy 全链路及 BFF 发送能力；所有 client 初始仍要求确认。
   缺失可信 SSO 关联的 client 不进入免确认验证。
5. **有界模式验证**：仅指定测试 client 临时开启 intent 或 `id_token_hint` 模式，完成后恢复确认配置和回归。
   `spark-iam-server` 最终默认保持 `CONFIRMATION_REQUIRED`；生产扩大免确认范围需独立发布决策。

滚动升级与数据兼容：

- 先部署能识别新旧 schema 的 reader，再启用新 writer；使用明确 schemaVersion、Cookie 命名版本和 key 命名空间。
  不支持双读时，使用协调切换并使旧事务受控失效，不假设实例亲和可替代共享存储；
- 旧 HttpSession 确认事务只允许在原有校验全部满足时完成；无法恢复时提示重新发起，不能按缺字段补默认通过；
- 扩展旧 BFF Redis 记录时先兼容原有 binding 格式。旧格式没有品牌信息时回中性页，不从 query 猜测租户；
- 兼容 reader 保留到全部旧实例退出且旧事务最大 TTL 及回调余量结束；运行时未知版本受控失败；
- 新建记录的过期时间和解析规则不因重试、读取或发布而无界延长。

回滚方式：

1. 停止创建新 intent，关闭测试 client 的免确认策略，并验证所有实例策略缓存已失效；
2. Provider 对携带 intent 的请求返回受控错误或要求建立新的确认事务，不能绕过原会话绑定；
3. 保留共享确认链路和兼容 reader，不回滚到未共享的生产 HttpSession 确认存储；
4. 前端新路由保留到旧跳转窗口结束；BFF 不能识别展示元数据时回中性页；
5. intent 记录自然过期或定向失效，处理中/完成记录保留到恢复及重放窗口结束，不直接全量删除；
6. 验证宿主最终默认确认，记录配置、版本和结果。

## 12. 完成标准

1. 默认 client 退出确认行为不发生兼容性变化；
2. 第一方可信 client 可通过一次性 intent 完成免确认 SSO logout；
3. intent 不能被前端伪造、重放或跨 issuer/subject/client/tenant/SSO 会话及代际使用；
4. `post_logout_redirect_uri` 与 `state` 契约保持不变；
5. OAuth/OIDC 错误响应保持协议语义，不使用业务 `R` 包装；
6. 本地 BFF 退出和全局 SSO 退出的边界清晰；
7. §16–§18 的故障、迁移和验收门槛完成；测试 client 的临时模式已关闭，宿主默认确认页回归通过。

## 13. 多实例退出确认修复

### 13.1 现状问题

当前 `spark-iam` 的 logout confirmation 状态保存在 Provider 容器的 `HttpSession` 中：

```text
iam.logout.confirmation
iam.logout.expires
iam.logout.request
```

如果 Servlet Session 没有共享且没有可靠的同实例路由，创建确认凭据的 GET 落实例 A、确认 POST 落实例 B 时，
B 可能读不到凭据并 303 到无凭据确认页，从而出现“退出确认凭据缺失或已失效”。这与生产现象吻合，
但目前只是高可信候选原因，尚未核验 Spring Session、负载均衡亲和、Cookie 到达情况及失败请求的 Pod 归属。

`SessionCreationPolicy.STATELESS` 不阻止 Controller 显式调用 `request.getSession(true)`，不能据此单独认定根因。
当前生产 Redis 存储契约校验覆盖授权、SSO 和 Flow 会话，尚需增加 logout confirmation 存储检查。
此前一次浏览器退出成功没有覆盖跨实例路径，也没有独立证明旧 SSO 已不可复用。

实施前需收集脱敏证据：GET/POST 关联追踪号与实例、确认记录存在/过期/领取结果、Cookie 是否到达、
有效 Spring Session 与代理配置；不得记录确认凭据、原始 Cookie 或 token。

### 13.2 目标模型

新增框架 Provider 侧 `LogoutConfirmationStore`，以共享记录替代确认专用 HttpSession 属性：

```text
key = sso:logout:confirmation:v1:{sha256(logout_confirmation)}

schemaVersion / recordVersion
clientId / clientTenant
issuer / canonicalSubject / ssoSessionRef / ssoSessionGeneration
validatedRequestSnapshot { clientId, state, postLogoutRedirectUri }
browserBindingHash
createdAt / expiresAt
status / executionOwner / leaseUntil / completedStages
```

约束：

1. 确认有效期默认保持五分钟，记录签发时的原 SSO 会话及代际；不存在有效 SSO 时走明确的无会话语义，
   不能签发未来可作用于新登录的确认授权；
2. 创建使用单条 `SET ... NX EX/PX`，同时设置 TTL；领取原子校验版本、绑定、状态和有效期并返回请求快照，
   不得以裸 `GETDEL` 或读取后无条件删除替代；领取后的恢复记录期限按 §16 管理；
3. 必须保存可恢复的已验证原始 state/回调 URI 或等价服务端快照引用，不能只保存 hash。
   当前确认表单只提交凭据与可选 client，不能指望 POST 补齐原值。state 只作为不透明值原样返回，不承载 BFF 会话；
4. 初始请求和确认时都必须执行适用的 client/回调登记检查；拒绝 POST 对已保存的请求快照做参数覆盖；
5. 不保存 Access Token、Refresh Token、ID Token 或 SSO Cookie。限制 state/URI 长度和记录大小，
   数据不进入日志；有静态加密要求时使用受管 purpose 加密，不自行设计密钥体系；
6. Redis key 不含原始确认凭据；读取失败、绑定不匹配或领取结果不确定时不能据此新发起撤销；
7. 浏览器已换账号、原 SSO 已轮换或新建时，旧确认不能撤销新会话；拒绝或要求重新发起；
8. 无损恢复、撤销幂等和部分失败处理遵循 §16，不承诺跨 store 恰好一次执行。

### 13.3 浏览器绑定

选择按事务隔离的 Cookie，避免不同确认页覆盖同名随机值：

```text
__Host-sparkiam-logout-confirm-v1-{transactionHandle}
```

`transactionHandle` 使用有界高熵非授权引用，可从确认记录/凭据稳定定位，不携带身份数据，只有 handle 不能完成退出。

Cookie 要求：

1. `HttpOnly`、`Secure`、`SameSite=Lax`、`Path=/`，不设置 `Domain`；这是 `__Host-` 的完整约束。
   原计划中的 `Path=/api/oauth/logout` 不符合该前缀规则，已废弃；
2. 绑定值至少 32 字节随机数，Redis 仅保存其 hash；凭据与 Cookie 必须同时匹配；
3. Cookie 名、Path、Secure 及清理属性由框架适配器统一生成；不得把外部代理 `/api` 写死到框架协议路径；
4. 成功或确定终止时只清理当前事务的 Cookie；错误绑定、未知凭据和其他事务重放不能删除有效事务的 Cookie；
5. 限制单浏览器并发确认事务数、Cookie 数量、名称和总 Header 大小，采用有界签发/限流策略；
   在响应丢失时依靠 Max-Age 和 Redis TTL 清理。重复提交不签发无限新事务；
6. 本地 HTTP 开发显式使用无 `__Host-` 前缀的单独策略，生产不能自动降级 Secure；
7. 页面和跳转响应 `Cache-Control: no-store`、`Referrer-Policy: no-referrer`；禁止在分析埋点、异常或代理日志中记录凭据。

部署契约必须验证确认页与 Provider 的 scheme/site。`Lax` 不保证跨站表单 POST 携带 Cookie：
同站部署沿用该策略；跨站交互前端须使用经过校验的 Provider 源确认中转，确保在 Provider 上下文提交。
未实现并验证对应适配时拒绝该拓扑配置，不能盲目改成 `SameSite=None`。

前端提交后禁用重复点击只是体验措施；并发、后退和重复 POST 的正确性必须由服务端保证。

### 13.4 代码落位

```text
iam-web-core/
  新增 LogoutConfirmationStore 端口与确认快照模型
  OidcLogoutConfirmationSupport 保留凭据生成与常量时间校验

iam-spring-boot2-parent/iam-spring-web/
  OidcLogoutEndpointController 改为消费 LogoutConfirmationStore
  不再直接读写确认专用 HttpSession 属性

iam-spring-boot3-parent/iam-spring-web-jakarta/
  同步 Boot 3/Jakarta 实现

iam-redis/
  RedisLogoutConfirmationStore；实现前校验依赖方向，必要集成放在既有 Redis Web 适配模块

authorization-server/
  iam/authorization/infrastructure/config/ 只负责 store 装配与生产契约校验
```

框架只依赖端口，不直接依赖 Redis 或宿主数据库。

默认行为：

1. 未配置 `LogoutConfirmationStore` 时，框架不得静默回退到进程内集群不安全 session；
2. 本地开发如需进程内实现，必须显式允许，并标注只允许单实例；
3. `spark-iam.authorization-server.production-mode=true` 时，必须拒绝未配置共享 confirmation store 的启动；
4. 生产契约校验增加 logout confirmation 存储检查。

### 13.5 多实例验证

必须验证跨实例场景：

| 场景 | 预期 |
| --- | --- |
| 实例 A 创建确认凭据，实例 B 提交 | 成功退出 |
| 凭据匹配但浏览器绑定 Cookie 缺失 | 拒绝 |
| 凭据重放 | 拒绝 |
| 凭据过期 | 受控错误或回退重新发起 |
| 领取前 Redis 读取失败 | 不发起撤销，返回协议错误 |
| Redis 领取返回失败或结果不确定 | 不据此新发起撤销；若其他执行者已领取则按 §16 处理，不能宣称未发生副作用 |
| POST 后浏览器刷新/回退旧确认 URL | 不再次执行撤销；按已有状态提示处理结果或重新发起 |
| Pod 重启后旧凭据 | 未领取仍可在 TTL 内跨实例使用；已领取按 §16 恢复原会话撤销，不误撤销新会话 |
| 两标签页分别确认 | 绑定互不覆盖，错误请求不清理另一事务 Cookie |
| 同一确认并发 POST | 至多一个执行者领取；其他请求按处理状态受控返回 |
| 确认前重新登录或换账号 | 旧凭据不撤销新 SSO |
| 删除/领取响应超时或进程崩溃 | 不盲目重复副作用；按固定原会话恢复并保留真实结果 |

## 14. signed-out 上下文与租户主题

### 14.1 当前触发点

`signed-out` 目前有三个入口：

| 入口 | 位置 | 上下文 |
| --- | --- | --- |
| BFF 发起 OIDC 退出失败，回退本地退出 | `BffLogoutApplicationService#initiate` 返回 `signedOutUri()` | 无租户上下文 |
| Provider logout 回调后由 BFF 中转 | `BffLogoutApplicationService#callback` 返回 `signedOutUri()` | 只有 state/binding，无租户上下文 |
| 前端调用 BFF 退出失败后的兜底导航 | `spark-user-web/src/hooks/user.ts` | 无租户上下文 |

当前 `BffLogoutTransactionStore.save(state, browserBinding, ttl)` 只保存退出事务 state 和浏览器绑定值，
没有保存发起退出的 tenant/client，因此 Provider 回调后 BFF 无法推导应由哪个租户渲染主题。

`spark-user-web` 的 `/signed-out` 已经使用 `OauthStage`，顶部 `site-header` 默认存在。
问题是该路由没有 tenant 参数，`OauthStage` 也没有收到 `appearance-tenant`，所以只加载平台默认主题。

### 14.2 租户与 client 来源

从 BFF Session 的 registrationId 获取可信 registration/clientId，再由宿主查询权威客户端与租户配置形成展示快照：

```text
registrationId -> managed registration -> clientId
clientId -> registered client/application ownership -> clientTenantId
host branding resolver -> displayTenant
```

必须区分：

| 字段 | 语义 | 约束 |
| --- | --- | --- |
| authenticationTenantId | 验证过的认证身份所属租户 | 用于身份边界，不能自动当作客户端品牌 |
| clientTenantId | 已登记 client/application 归属租户 | 客户端主题解析的可信输入 |
| selectedTenantId | 管理端工作租户 | 不自动作为退出页主题来源，也不改变认证身份 |
| displayTenant | 宿主品牌解析后的展示租户 slug | 供前端主题使用，与内部 tenant ID 的映射显式完成 |

本期按 client 的权威租户映射解析 `displayTenant`；显式品牌覆盖必须来自受管配置并检查允许范围。
认证租户与客户端租户不同不应自动报错或互相覆盖，按已定义身份策略独立校验。
映射缺失、歧义、租户停用或主题不公开时使用中性页，不从回调 query、前端 store 或工作租户猜测。

该快照在本地 Session 删除前生成；回调只有成功消费 state/binding 后才使用保存的上下文。
普通浏览器直接访问主题 URL 只影响公开展示，不能证明可信退出发起者、身份或退出完成状态。

### 14.3 退出事务扩展

扩展 `BffLogoutTransactionStore`：

```text
schemaVersion / recordVersion
state / browserBindingHash
registrationId / clientId
validatedDisplayContext { displayTenant, managedEntryRef }
createdAt / expiresAt
```

`validatedDisplayContext` 是宿主生成的有界展示元数据，框架不得强制所有 BFF 都具备认证租户；
认证租户/clientTenant 等审计信息按宿主需要独立保留，不作为框架必须理解的业务字段。

约束：

1. 使用 Redis 或等价共享存储，原子写入并设置 TTL；
2. 成功消费必须在一次条件原子操作中校验 state/binding、删除并返回完整快照，返回 `Optional<ConsumedTransaction>`
   或等价结果；不能先返回 boolean、再读取已删除元数据；
3. 不匹配的 binding 不删除合法记录；沿用 BFF 当前按 state 隔离的 Cookie 机制并设置并发上限；
4. 不保存 Token 或 SSO Cookie；只存有界已校验字段，展示 tenant 使用公开 slug，不输出内部会话标识；
5. BFF 回调窗口必须覆盖 Provider 确认窗口、发起耗时和回程余量；不能两边机械固定为同样五分钟。
   Provider 默认确认五分钟，BFF 暂定十五分钟，以覆盖额外有界恢复及网络余量，最终按超时上界验证；写入 expiresAt 后读取不续期；
6. callback Redis 超时/不可用捕获为未验证结果，清理范围只限当前可识别事务，回中性页并记录脱敏故障，不能返回未处理的 500；
7. 有效 state/binding 只证明回调关联，不是 Provider 已撤销 SSO 的密码学证明，不据此虚构 SSO 成功声明。

### 14.4 signed-out URL 与前端路由

推荐新增租户作用域路由：

```text
/tenant/:tenant/signed-out
```

BFF 回调成功消费事务且取得已校验 displayTenant 后跳转：

```text
${browserOrigin}/tenant/{displayTenant}/signed-out
```

前端：

1. 将 `/tenant/:tenant/signed-out` 登记为公共路由；
2. 页面继续使用 `OauthStage`，保留默认顶部 bar；
3. `OauthStage` 通过现有 `route.params.tenant` 自动加载租户 appearance；
4. master 租户继续使用本地 master appearance；
5. 非 master 租户调用现有 public login policy appearance 接口；
6. 未识别或未携带 tenant 时回落 `/signed-out` 平台默认主题。

client 用于服务端解析租户品牌及审计，当前前端主题仍为租户级，不直接支持 client 级主题。
当前“重新登录”固定调用管理端授权入口，本期只承诺 `spark-user-web` 管理 BFF；若需返回其他 RP，
由宿主解析受管 `managedEntryRef`，不得接受任意 returnTo/client query 构造跳转。
路由直接访问或被篡改时不授予任何权限，也不把 URL 展示信息当成退出成功回执。

### 14.5 失败与兜底

| 场景 | signed-out 落点 |
| --- | --- |
| BFF 正常回调且事务消费成功、展示映射有效 | `/tenant/{displayTenant}/signed-out` |
| BFF 已确认本地撤销成功、OIDC 发起失败，且持有可信展示快照 | `/tenant/{displayTenant}/signed-out`；仅表达本地已退出，SSO 未确认 |
| 回调 state 缺失、过期、重放或绑定失败 | `/signed-out` |
| displayTenant 缺失、映射不唯一或格式非法 | `/signed-out` |
| 前端调用 BFF 退出失败且无服务端上下文 | `/signed-out` |
| tenant appearance 接口失败 | 同一 displayTenant 的有效缓存或平台默认主题，不能串用其他租户缓存 |
| 本地会话撤销失败或前端请求结果未知 | 受控错误/中性提示“退出未确认”，不宣称本地或 SSO 已退出 |

### 14.6 验证

页面文案必须区分本地已退出、认证中心结果未确认和退出请求失败。直接打开公共页不证明已退出，
不得一律显示“本地会话已结束”。

浏览器验收必须包含：

1. signed-out 默认渲染 `OauthStage` 顶部 bar；
2. master 租户退出后 signed-out 使用 master 品牌；
3. 非 master 客户端退出后使用服务端 client 映射的展示租户主题；认证租户与客户端租户不同的用例单独覆盖；
4. theme 切换在 signed-out 顶部 bar 中可用；
5. 篡改 signed-out URL tenant 不得影响认证授权判断，只影响展示主题；
6. 回调重放后落到中性 `/signed-out`；
7. `appearance` 接口失败时页面可展示受控状态，不串租户缓存，不将未知结果展示为退出成功；
8. signed-out URL 不包含 Token、session ID 或 SSO Cookie。

## 15. BFF 退出事务的框架化边界

### 15.1 当前状态

当前退出链路在逻辑上分成三段：

| 阶段 | 当前实现 | 归属 |
| --- | --- | --- |
| BFF 发起退出并创建回调事务 | `user-web-bff` 的 `BffLogoutApplicationService` | 当前是宿主实现，但通用部分可下沉框架 |
| Provider logout confirmation | `spark-iam` 框架 `OidcLogoutEndpointController` | 框架/Provider 协议能力 |
| BFF callback 消费退出事务并跳转 signed-out | `user-web-bff` 的 `BffLogoutApplicationService` | 当前是宿主实现，但通用部分可下沉框架 |

`spark-iam/iam-bff-parent/iam-bff-core` 已有 `BffLoginCoordinator`、`BffLoginRequestStore`
和授权地址渲染端口，但尚无对应的 BFF logout coordinator / logout transaction store。
因此当前 `user-web-bff` 自行实现了：

1. 高熵退出 `state`；
2. 高熵 browser binding；
3. 事务 TTL；
4. `BffLogoutTransactionStore`；
5. 回调原子消费；
6. signed-out 兜底跳转。

### 15.2 框架化判断

Provider 侧退出确认本来就必须由框架实现，不能由业务侧绕过框架自行生成确认凭据。
BFF 侧退出回调事务也不是 Apollo 业务概念，而是 OIDC RP-initiated Logout 的通用客户端状态管理能力，
具备下沉到 `spark-iam` 框架的条件。
职责与依赖遵循本仓[架构基线](../knowledge-base/oauth-server-ddd/architecture-baseline.md)和
[认证与 BFF 边界](../knowledge-base/oauth-server-ddd/02-authentication-and-bff-boundaries.md)。

推荐在框架层新增：

```text
iam-bff-core/
  BffLogoutCoordinator
  BffLogoutTransaction
  BffLogoutTransactionStore
  BffLogoutCallbackResult
  BffEndSessionUrlRenderer 端口

iam-oauth2-client/ 或相容的框架适配模块
  复用 OidcEndSessionRequest 实现受管 URL 渲染

iam-bff-redis/
  RedisBffLogoutTransactionStore

iam-bff-spring-boot2-parent/
  Servlet 适配器：Cookie 写入、Cache-Control、Referrer-Policy

iam-bff-spring-boot3-parent/
  Jakarta Servlet 适配器
```

核心模型示例：

```text
BffLogoutTransaction
  schemaVersion / recordVersion
  state / browserBindingHash
  registrationId / clientId
  validatedDisplayContext (optional, bounded host metadata)
  createdAt / expiresAt

BffLogoutCallbackResult
  outcome (consumed / expired / mismatch / unavailable / invalid)
  consumedTransaction (present only on successful atomic consumption)
```

callback outcome 不代表 SSO 撤销结果；存储接口返回消费时的完整事务快照。

框架职责：

1. 生成并校验高熵 `state`；
2. 生成高熵 browser binding；
3. 定义事务 TTL；
4. 通过 store 端口保存事务；
5. 回调时按 `state + browserBinding` 原子消费；
6. 通过 `BffEndSessionUrlRenderer` 端口请求构造受管 end-session URI，core 不直接调用依赖 Spring 的 URL builder；
7. 输出安全的 cookie 描述和无缓存要求。

宿主职责：

1. 校验本地 BFF Session 和 CSRF；
2. 决定是否发起全局 SSO logout；
3. 选择注册 client；
4. 撤销本地会话和平台 token；
5. 执行 tenant/client 业务上下文映射；
6. 决定 signed-out 品牌与返回地址；
7. 保持本地退出失败语义；
8. 记录宿主可观测事件。

框架核心不得依赖 Servlet、Spring MVC、Spring Data Redis 或宿主 DeploymentContract。
业务元数据只允许以有界、已校验、框架不解释的可选上下文进入模型；Apollo 特有 tenant 映射和策略留在宿主。

### 15.3 迁移策略

本期可先保持 `user-web-bff` 现有入口不变，但设计上按以下顺序收敛：

1. 框架新增 `BffLogoutCoordinator` 与通用事务模型；
2. `iam-bff-redis` 提供集群安全的 Redis store；
3. `user-web-bff` 经 §11 新旧 reader/writer 兼容窗口切换到框架 coordinator，窗口结束后删除自建 store 和随机值生成逻辑；
4. Apollo 特有的 token revocation、tenant 上下文和 signed-out 品牌逻辑继续留在 `user-web-bff`；
5. Apollo Platform 或其他 OIDC BFF 复用框架事务能力，不复用 Apollo 业务退出服务。

验收要求：

1. Boot2 与 Boot3 行为一致；
2. Redis Cluster 下事务 key 与消费脚本保持原子性；
3. 回调重放、state 缺失、binding 不匹配、TTL 过期均失败；
4. 框架单测覆盖事务生成、消费、重放和过期；
5. `user-web-bff` 回归本地退出、OIDC 退出、回调失败和 signed-out 兜底场景。


## 16. 故障、恢复与时间契约

### 16.1 Provider 状态与副作用

确认和 intent 共用同一退出执行契约，不能各实现一套不同的故障降级：

| 状态 | 含义 | 允许的后续动作 |
| --- | --- | --- |
| PENDING | 已签发、未领取且尚有效 | 绑定及策略验证通过后原子领取 |
| PROCESSING | 已领取，快照已固定原 SSO 会话，包含执行者/租约/阶段 | 仅该执行者或具备恢复条件的接管者继续原会话撤销 |
| COMPLETED | 必需撤销阶段已确认完成 | 保留短期非授权完成记录；重放不再次撤销会话 |
| EXPIRED / REJECTED | 到期或明确终止 | 不执行新副作用；如需退出重新发起 |

1. 接受的退出授权与“退出已完成”必须区分。领取凭据后不能直接删除全部恢复信息，回调也不能先于必需撤销阶段。
2. `SsoLogoutService` 接口需能针对固定的原会话引用/代际执行并返回阶段结果，不能每次重读 Cookie 后撤销当前任意会话。
   撤销必须防止并发刷新/更新把旧会话恢复为活跃；明确 SSO、关联会话、token 清理中哪些为必需阶段，哪些仅告警。
   恢复任务不能下发清理浏览器新 SSO Cookie 的响应；同步响应也需验证绑定，并覆盖新登录与旧响应交错的用例。
   对存在响应竞态的场景，优先依赖原会话服务端失效，不能把删除当前 Cookie 当成恢复原会话撤销的必要条件。
3. 领取后进程中断、撤销成功但记录写回超时、关联会话部分失败时，依据持久阶段与幂等结果恢复；
   不重新变成 PENDING，不重新授权过期凭据，不把用户新登录会话作为重试目标。
4. 租约接管需校验版本/执行者并防止旧执行者迟到写入。若原会话撤销不具备可验证幂等性和接管保护，
   本次受控失败并要求重新发起，不采用无约束后台重试；恢复能力未验证前不得上线免确认。
5. 已在有效期内领取的操作仅可在额外有界恢复窗口完成原会话撤销。暂定恢复上限五分钟，完成记录至少保留至
   授权到期及恢复窗口结束；所有时间边界写入记录，读取和重试不无限续期。
6. Redis 脚本原子性不覆盖异步复制丢失、主从切换及 SSO store 的事务。必须验证 failover 下的重放和记录回退；
   通过原会话幂等撤销限制重复执行，不能声称提供跨 store exactly-once。

### 16.2 BFF 失败语义与时间预算

| 阶段/失败 | 本地会话 | 行为 |
| --- | --- | --- |
| 回调事务写入失败 | 继续尝试本地撤销 | 本地成功后回中性页；不发起无可关联回调的免确认退出 |
| 本地会话删除/撤销失败 | 未确认失效 | 明确报错，不用 Cookie 清理替代服务端撤销成功 |
| 本地已撤销，intent 创建失败/超时 | 不恢复 | 可信上下文仍可用时重新发起普通确认，或回中性页；SSO 状态未知 |
| Provider 已撤销，BFF callback 事务过期/存储不可用 | 不恢复 | 回中性页，不推断 Provider 失败，也不虚构成功 |
| 前端请求超时、刷新或直接打开 signed-out | 未知 | 页面只提示未确认结果，不根据 URL 推断会话状态 |

- HTTP 客户端必须设置连接、读取和总耗时上限；创建 intent 重试必须使用同一受管幂等请求标识且不越过原截止时间，
  不无限重试产生多笔授权。未实现幂等创建时不自动重试。
- BFF 回调暂定十五分钟，须覆盖 Provider 确认五分钟、最长恢复五分钟、发起耗时和返回余量；若部署超时配置破坏该不等式，
  配置校验拒绝或重新调整预算。intent 作为另一个短窗口独立计算，不能挪用 BFF TTL 充当授权期。
- 使用可注入的 Clock，统一绝对 expiresAt 与 Redis TTL 的判定；明确允许的时钟偏差和临界点，不以 TTL 残留判定仍有效。
- 页面不自动重新登录，以免退出失败被无提示的新会话掩盖。管理 BFF 与通用 RP 的受管重入入口分别验证。

### 16.3 可观测性与资源边界

记录可关联的脱敏 trace、实例、模式、client、失败阶段、store 结果和耗时；监测确认绑定失败、过期、
PROCESSING 超时、callback 中性回退、Redis 异常及策略关闭后仍尝试免确认的计数。
不得记录 Token、原始 Cookie、intent/confirmation、完整回调查询和原始 SSO 会话标识。
限制入参长度、记录体积、创建频率和浏览器并发事务；验证 Cookie/Header 膨胀、短 TTL 事务堆积及跨租户缓存隔离。

## 17. 本计划决策记录

以下为计划内设计决定，状态均为“待实现验证”，不代表已部署的事实。

| 决策 | 选择与原因 | 代价/替代方案 |
| --- | --- | --- |
| LOGOUT-D01 | 共享确认存储、完整请求快照和精确原会话绑定；跨 Pod 可验证且避免误撤销新会话 | 增加 Redis 与快照保护成本；不以 sticky session 作为集群正确性的前提 |
| LOGOUT-D02 | 条件原子领取加有界执行/完成记录，固定原会话幂等撤销 | 增加阶段恢复复杂度；裸 GETDEL 简单但无法满足绑定保护与部分失败恢复 |
| LOGOUT-D03 | 通用 Provider/BFF 状态协议及 Redis 适配归框架，client/租户品牌与宿主业务撤销留宿主 | 需要端口适配和兼容迁移；不复制宿主专用免确认生命周期 |
| LOGOUT-D04 | client 权威配置解析 displayTenant，与认证/工作租户分离；公开 URL 仅表示展示 | 需要显式映射；不能直接复用认证租户或前端选中租户 |
| LOGOUT-D05 | 先修集群确认，再主题、BFF 提取和可选免确认验证；宿主最终默认确认 | 分期交付；不能用测试 client 成功替代生产集群验收 |

## 18. 风险与验收矩阵

本节是实施与发布门槛，不把文档检查或本地单测等同于目标环境验收。

| 编号 | 风险/缺陷 | 修订契约 | 必需证据 |
| --- | --- | --- | --- |
| R01 | 原 `__Host-` + 非根 Path 被浏览器拒绝 | §13.3 合法 Cookie、明确开发策略 | HTTPS 实际 Set-Cookie 被接受并在确认 POST 到达；HTTP 开发用例独立 |
| R02 | hash 无法恢复 state/回调 URI | §13.2 保存原始受管请求快照 | 保持现有表单字段时可准确回传 state/URI；篡改和重复参数拒绝 |
| R03 | 错误绑定烧掉凭据、并发重复退出 | §5.3、§13.2 条件原子领取 | 错误 binding 后合法请求仍有效；并发仅一个领取；元数据随消费返回 |
| R04 | 多标签页覆盖或清理另一 Cookie | §13.3 按事务隔离与并发上限 | 两标签页交错确认/过期/重放互不破坏；Cookie/Header 大小有界 |
| R05 | 旧确认/intent 撤销新登录 | §6.2、§13.2 原会话及代际绑定 | 同 subject 重登录、账号切换、会话轮换、pairwise subject 场景不误撤销 |
| R06 | 凭据消费后撤销部分失败或进程中断 | §16.1 阶段记录与幂等恢复 | 各阶段故障注入、Pod 重启、执行者迟到、旧响应与新登录交错、Redis failover 后结果真实且不碰新会话 |
| R07 | 内网调用方冒充任意 client/tenant/subject | §5.1 服务认证与范围授权 | 未认证、凭据错误、跨 client/tenant、伪造会话证据均拒绝；无可信 sid 走确认 |
| R08 | 策略缓存使回滚失效 | §6.1 全链路及一致失效 | 双数据库迁移契约、缺省/未知枚举关闭；跨实例关闭策略即时按契约生效 |
| R09 | 确认有效而 BFF callback 已过期 | §14.3、§16.2 时间预算 | 接近五分钟边界确认、慢网络、回程延迟、Clock 偏差用例 |
| R10 | Redis 异常返回 500 或错误成功页 | §14.5、§16.2 分阶段失败语义 | 本地撤销失败、callback Redis 异常、请求超时、直接访问页均不虚构成功 |
| R11 | 跨站 POST 不带 Lax Cookie | §13.3 域名拓扑契约 | 同站真实浏览器测试；跨站中转测试通过或配置拒绝，不自动降级 |
| R12 | 租户主题串用、返回任意 RP | §14.2–§14.4 服务端映射和受管入口 | 认证/client/工作租户不同、映射歧义、主题失败、缓存隔离、URL 篡改用例 |
| R13 | BFF core 引入 Spring/宿主 tenant 依赖 | §15 端口与可选展示元数据 | core 依赖检查、Boot2/Boot3 行为契约；无租户的通用 BFF 用例 |
| R14 | 滚动升级丢失旧记录或回滚降级 | §11 先 reader 后 writer、兼容窗口 | 新旧 Pod 混跑、旧 Cookie/记录、未知 schema、前后端顺序及回滚演练 |
| R15 | URL/日志泄露短期凭据或事务堆积 | §13.3、§16.3 | no-store/no-referrer、代理日志脱敏、并发/速率/记录大小限制验证 |
| R16 | 将候选根因或单次成功当成生产结论 | §13.1 证据边界 | Spring Session/代理/Cookie 配置与失败请求 Pod 追踪；旧 SSO 不可复用的独立验证 |
| R17 | 测试模式遗留为生产默认免确认 | §4.1、§11 模式收口 | 测试 client 配置恢复快照；默认 client 的确认页、hint 仍确认回归通过 |

## 19. 实施记录与未完成门槛

2026-11-08 记录：

1. `spark-iam` 已新增 `TrustedLogoutIntent`、内存/Redis store、validator、固定原会话撤销端口、`LogoutConfirmationPolicy` 和 `logout_intent` 常量。内存 claim/接管/fencing 和错误 binding 不消耗有定向测试。
2. Boot2/JDK8 与 Boot3/JDK21 退出端点均解析显式 `logout_intent`。当前完整原会话绑定、固定撤销执行器和共享确认装配未交付，因此显式 intent 一律 `invalid_request`；两个发行线的失败关闭测试通过。无 intent 路径保持确认。
3. 框架 `BffLogoutTransaction`/store 与宿主 Redis 兼容迁移已通过宿主 200 项测试（2 项 Redis 条件跳过）。框架 Redis store 已存在，但 BFF 运行入口尚未完整切换到框架 coordinator。
4. Boot2/JDK8 与 Boot3/JDK21 退出端点已支持显式提供共享确认 store 的运行路径：GET 固定原 SSO sessionId/generation 和事务绑定 Cookie，POST 只允许同一绑定条件领取，并按固定会话目标撤销。错误绑定不消耗记录；浏览器已切换新会话时不清新 Cookie、不撤新会话。两个发行线的定向测试通过。
5. Redis 共享确认 store 跟随 `spark-iam.authorization-server.storage-mode=redis` 装配；旧 `spark-iam.authorization-server.logout-confirmation.enabled`、`.required` 和 `.recovery.enabled` 已退役，检测到时启动失败，不再提供独立开关。`production-mode=true` 会在缺少共享 store 或显式内存 store 时拒绝启动；共享 store 和固定撤销同时存在时自动装配恢复调度器。配置收敛后 Boot2/JDK8 装配 198 项、Boot2 Redis 装配 51 项、Boot3/JDK21 装配 155 项均通过；存储模式枚举已由 `IN_MEMORY` 更名为 `MEMORY`，框架配置解析继续兼容旧值 `in-memory`。

6. 2026-11-08 晚补充 Cluster 故障切换验收：在 Docker Redis 7.4.12 三主三副本（20001–20006，bus 30001–30006，`cluster-node-timeout=2000`，announce 地址 127.0.0.1）上，`LogoutCoordinationRealRedisTest` 4 项通过；连续两轮及重建全新拓扑复跑均通过。先 `WAIT 1` 确认副本已收到写入，再关闭目标主节点进程；等待副本提升和拓扑刷新后，原 PROCESSING 记录可被新 owner 领取，旧 owner/version 提交被拒绝，COMPLETED 不复活；旧代际确认不撤销新登录代际；执行器 `UNAVAILABLE` 时保留 PROCESSING 并返回 `retryAfter`；后端不可达时抛出存储异常而不是返回空结果。恢复扫描在 Cluster 下改为逐主节点扫描并跳过失败/断连节点，修复只扫单节点导致跨分片记录被当作不存在的问题。
7. 2026-11-08 补充多实例恢复验收：两个 `LogoutConfirmationRecoveryScheduler` 并发扫描同一批 8 条过期 PROCESSING 记录时，每条只被一个实例领取并撤销一次（完成 8、重复撤销 0，终态不可再领取）；执行器返回 `UNAVAILABLE` 后，调度器按 `retryAfter` 等到租约到期才重试并完成。真实三主三副本 Cluster 上 `LogoutCoordinationRealRedisTest` 9 项通过（新增调度器启动/停止/重启、确认/Flow lease/可信 intent 的内存/Redis 契约一致性），连续多轮（含重建拓扑）均通过。仍缺：调度器长时运行、故障注入下的跨实例竞争、浏览器跨实例、策略缓存失效、复制丢失/应答丢失、生产集群和回滚演练。
8. 宿主 `ApolloIamStorageContractValidator` 的生产存储门禁已改为消费框架 `StorageMode.fromProperty`：空白/未知模式按配置错误拒绝，不再静默回落内存，定向 6 项通过。宿主 `authorization-server` 全量 2283 项中 1 项失败（`ApolloSensitiveOperationClosureTest.redisEvidenceStoreConsumesAtomicallyAndRevalidatesBindings`），属于未提交的 D03 证据消费改动，与本次门禁改动无调用关系；本轮未修改该实现或测试。`user-web-bff` 205 项、2 跳过通过（含存储词汇守卫与旧值迁移反例）。

未完成且不得上线免确认的门槛：完成 `LogoutConfirmationRecoveryScheduler` 在真实 Cluster 下的长时运行和故障注入竞争验收；补齐复制丢失/应答丢失、浏览器跨实例/旧登录竞争、策略缓存失效验证、生产集群部署和回滚演练。端点、固定目标撤销、生产启动门禁、框架恢复协调、调度器、Cluster 正常路径、单主故障切换和双实例并发/`retryAfter` 已接入，但长时运行、故障注入、浏览器与生产验收未完成前，仍不得宣称集群退出确认已修复或生产可用。

共享确认链路和 BFF 事务提取可继续单独推进；在上述门槛完成前，支持矩阵只能声明“代码/单测完成、运行路径关闭”，不能声明免确认或集群退出已可用。
实施前未决门槛：明确可信 SSO 关联证据的签发/传递方式、subject 映射、必需撤销阶段及恢复可行性、
client→displayTenant 权威映射、部署拓扑和时钟偏差上限。门槛缺失不阻止先修共享确认链路，
但相关能力必须保持关闭或限定为已证明安全的范围，不能用隐式假设补齐。

实施记录需分别列出文档校验、本地单元/集成测试、真实 Redis/数据库验证、浏览器验证、集群目标环境验收、
发布与回滚证据。本计划修订记录当前代码、真实 Redis 单节点与 Cluster 故障切换证据，以及仍未完成的浏览器/多实例/生产/回滚门槛；不表示上述未完成门槛已通过。
