# IAM 准入与 PAR 宿主实施计划（2026-10-13）

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 状态：待评审。  
> 关联主计划：[`apollo-iam-server` 实施计划](../../../../work-apollo/apollo-iam-server/docs/implementation-plans/apollo-iam-server-implementation-plan-20261013.md)

## 1. 目标

在 `spark-iam-server` 内完成 PAR 宿主能力，使 `apollo-iam-server` 可以只做准入与显式转发，而不持有 OAuth 授权请求状态。

## 2. 范围

### 范围内

- RFC 9126 `POST /oauth/par`；
- `request_uri` 生成、存储、TTL、一次性消费、重放控制；
- `/oauth/authorize` 支持 `request_uri`；
- Discovery 元数据：
  - `pushed_authorization_request_endpoint`
  - `require_pushed_authorization_requests`
- 客户端认证要求与错误语义；
- interaction 与 PAR 的衔接；
- 审计与可观测性；
- 向量与契约测试。

### 范围外

- Apollo 准入签名；
- AWS SigV4 验签与任何准入签名头处理；
- `X-Apollo-Authorization` carrier；
- 业务用户管理、注册、企业认证；
- Discovery / JWKS 对第三方开放决策；
- ES256 / 非对称签名。

边界：

- 签名验证在 `apollo-iam-server` 终止；
- `spark-iam-server` 不依赖 `spark-signature`；
- 转发进入 `spark-iam-server` 的请求不得包含 `X-Apollo-Authorization`、`X-Amz-*` 或 AWS4 scheme 等准入材料；
- `spark-iam-server` 只处理 OAuth/OIDC 协议语义，如 `Authorization: Bearer` / `Basic`、form body、interaction 请求。

## 3. 关键决策

| 编号 | 决策 |
| --- | --- |
| D-01 | PAR 属于授权服务器能力，由 `spark-iam-server` 提供 |
| D-02 | `apollo-iam-server` 只显式转发，不持有 `request_uri` |
| D-03 | 外部客户端 PAR-only，不保留旧 authorize 兼容路径 |
| D-04 | `request_uri` 由 `spark-iam-server` 签发与消费 |
| D-05 | 强制范围用 RFC 9126 的两级开关表达：AS 级 discovery `require_pushed_authorization_requests` + 客户端级同名 client metadata；`/authorize` 在开始交互前判定，未走 PAR 用 `invalid_request` 拒绝 |
| D-06 | 客户端级开关落在 `sys_application_client_policy` **新增列**（不扩 `sys_application_client`，也不用 Nacos 白名单做终态）；**缺少策略行 = 缺省 `false`**，与 RFC "omitted → false" 一致 |
| D-07 | **第一方 BFF 也必须支持 PAR**：`spark-iam-server` 的 `user-web-bff` 与 `apollo-iam-server` 的 `/bff/**` 都要改造；"经典 `/oauth/authorize` 保留给第一方 BFF"只能作为**显式登记的过渡豁免**，不是终态 |
| D-08 | `request_uri` 是运行时状态（一次性、TTL、绑定 client），**不进注册表**；注册表只承载"这个 client 是否必须走 PAR" |

> D-02 的范围说明：**"只显式转发、不持有 `request_uri`" 针对三方转发路径**（IAM 不缓存、不解析、不转发
> `request_uri`）。第一方 BFF 作为 PAR 客户端，必然在一次请求内短暂持有 `request_uri` 并立即 302——两者不冲突。
> 第一方 BFF 的 PAR 调用复用与 token 兑换相同的下游调用端口（直连下游 PAR 端点），**不**经自己的
> `/oauth/par` HTTP 入口，因此不需要登记 appId 与准入签名凭据。

## 4. 端点与契约

### 4.1 `POST /oauth/par`

请求：

- OAuth 授权参数；
- OAuth 客户端认证；
- `Content-Type: application/x-www-form-urlencoded`。

响应：

```json
{
  "request_uri": "urn:ietf:params:oauth:request_uri:...",
  "expires_in": 60
}
```

错误：

- RFC 6749 原生错误；
- 不套平台 `R`。

### 4.2 `GET /oauth/authorize`

- 支持 `request_uri`；
- 消费后按一次性语义处理；
- 继续支持现有 interaction、Consent、MFA、Recovery。

### 4.3 Discovery

新增：

```json
{
  "pushed_authorization_request_endpoint": "https://issuer/oauth/par",
  "require_pushed_authorization_requests": true
}
```

两个字段语义不同（RFC 9126 §5 / §6）：

- `pushed_authorization_request_endpoint`：PAR 端点 URL——只要存在，客户端即可判断可以使用 PAR 流程；
- `require_pushed_authorization_requests`（AS 级）：AS 是否**只接受通过 PAR 提交的授权请求数据**，缺省 `false`；
- 同名字段还有**客户端级**版本（client metadata）：只对某个 client 生效。**落地顺序：先按客户端分级（三方 `true`、第一方 BFF 待改造期间 `false`），两个 BFF 改造完成后再评估打开 AS 级。**

Discovery / JWKS 按 SparkIAM issuer capability 与部署契约静态决定，`apollo-iam-server` 不自行提供，也不按调用方动态隐藏同一 issuer 的协议面。默认第三方 userinfo 仍走 Apollo 投影与受信 introspection；标准 JWT/OIDC 直连是显式部署 profile。详见 [协议面能力与 Token 受众绑定设计计划](034-protocol-plane-token-binding-plan-20261015.md)。

## 5. 数据与存储

| 数据 | 建议 |
| --- | --- |
| `request_uri` | Redis，短 TTL，一次性消费 |
| 请求对象 | Redis / DB，按安全与审计要求 |
| 并发控制 | `SET NX` 或等价唯一约束 |
| 审计 | 签发、消费、过期、重放 |
| 客户端 PAR 要求（注册数据，非运行时） | `sys_application_client_policy` 新增列，见 §5.1 |

约束：

- 存储故障 fail-closed；
- 重放必须可见、可告警；
- TTL、一次性、绑定字段必须可测试。

### 5.1 客户端 PAR 要求：登记模型与管理面（方案 A）

`require_pushed_authorization_requests` 在 RFC 9126 §6 里是 **client metadata**（RFC 7591 模型），因此归
`sys_application_client_policy`（该表现有 `token_endpoint_auth_method`、`subject_type`、
`id_token_signed_response_alg`、`require_auth_time`、`jwks_uri` 等同属 client metadata），
**不扩 `sys_application_client`**（该表承载协议行为与端点参数：`redirect_uri`、`grant_types`、
`enable_pkce`、token 有效期等）。

```sql
ALTER TABLE sys_application_client_policy
  ADD COLUMN require_pushed_authorization_requests tinyint(1) NOT NULL DEFAULT 0
  COMMENT '是否只允许通过 PAR 发起授权请求';
```

类型对齐同表的 `require_auth_time tinyint(1)`。改动链路（全部是既有链路，不新造管理面）：

```text
ApplicationClientPolicy(实体) → DTO/VO/Convert → ApplicationClientPolicyMapper
  → ApplicationClientPolicyService / ApplicationClientPolicyController
  → RegisteredClientSnapshot(+RegisteredClientSnapshotAssembler)
  → 框架 RegisteredClient（新增有类型字段，见 spark-iam 计划）
  → /oauth/authorize 前置判定
```

硬约束：

- **缺少策略行必须回落 `false`**（存量 client 不能因为没配过策略就登不上、更不能 NPE）：sparse 表语义与
  RFC "omitted → false" 一致；
- 判定点读**有类型字段**，不要在 `/authorize` 里读 `attributes()` 的字符串键；
- 过渡期若用 Nacos 白名单临时放行，属过渡态，终态必须回到本列，并在文档中标注。

## 6. 客户端认证

PAR 端点必须要求客户端认证：

- `client_secret_post`；
- `private_key_jwt`；
- mTLS；
- 允许的公开客户端策略按 OAuth 2.1 与项目基线确定。

`client_secret_basic` 是否允许由与 IAM carrier 的部署组合决定；如果同请求要携带 `X-Apollo-Authorization`，`Authorization` 可以继续承载 Basic。

## 7. 工作分解

| 阶段 | 任务 | 交付物 | 验收 |
| --- | --- | --- | --- |
| S0 | PAR ADR 与契约冻结 | [R-07 逻辑契约已冻结](037-par-recovery-r07-contract-step4-20261016.md)；TTL/拓扑已在 Step 5 用户确认；端点错误映射已在 Step 6 冻结 | SP2-0 文档完成；存储/端点见 S1/S2 |
| S1 | `request_uri` 存储 | Step 5 框架 Store、TTL、一次性本地完成；宿主接线待后续 | 两线及临时真实 Redis 并发/重放测试通过，见 [现行专题：par-recovery-r07-contract-step4-20261016](037-par-recovery-r07-contract-step4-20261016.md) |
| S2 | `/oauth/par` | Step 6 框架侧完成 Controller、客户端认证、共享校验与响应/错误契约；宿主存储接线待 Step 7，见 [现行专题：par-recovery-r07-contract-step4-20261016](037-par-recovery-r07-contract-step4-20261016.md) | 两线各 15 项正向/负向矩阵通过；宿主未开端点 |
| S3 | `/oauth/authorize` 消费 | Step 7 框架侧完成：只允许 `client_id` + `request_uri`、原子消费、失败统一 invalid_request、存储故障受控 500；见 [现行专题：par-recovery-r07-contract-step4-20261016](037-par-recovery-r07-contract-step4-20261016.md) | 两线各 8 项端到端矩阵通过；宿主未接线 |
| S4 | Discovery | Step 6 完成 `pushed_authorization_request_endpoint` / `require_pushed_authorization_requests` 条件发布（仅端点注册时出现） | 两线共用 golden 向量与未激活集合负向断言通过 |
| S5 | interaction 衔接 | Step 7 完成：交互上下文与页面解析使用已消费快照，PAR lineage 继承 `recovery_attempt`，直接参数链路不变 | 既有 Consent/Flow/编排/golden 测试回归通过 |
| S6 | 灰度与审计 | 开关、指标、日志 | 预发验收通过 |
| S7 | 客户端 PAR 要求登记（方案 A） | `sys_application_client_policy` 新列、管理面 CRUD、快照与组装字段 | 缺行回落 `false`；按 client 分级生效 |
| S8 | 第一方 BFF 改造 | `user-web-bff` 走 PAR（`apollo-iam-server` 的 BFF 同批改造，见其计划） | BFF 登录链路 E2E 通过；两个 BFF 均不再依赖裸 authorize |

**S8 前置条件（避免遗漏）**

**2026-10-16 已批准口径（不再重新讨论）**

1. **公开客户端不使用 PAR**：PAR 必须完成客户端认证，`client_type=none` 的客户端不支持该流程；放开属独立议题。
2. **客户端级强制 PAR 分两步**：登记面（`sys_application_client_policy.require_pushed_authorization_requests`、
   框架服务端 `RegisteredClient` 有类型字段、`/authorize` 判定）可以先落地，缺行回落 `false`；强制按 client
   逐个开启，开启时机在两个 BFF 改造完成之后。AS 级 `require_pushed_authorization_requests=true` 在此之前
   仍由启动期拒绝。
3. **旧 `recovery_token` 直接入口先观测后退役**：两个 BFF 迁移完成后统计非 PAR 客户端使用量，再由用户决定
   退役版本；PAR 路径已拒绝 `recovery_token`，共存不违反 R-07。
4. **宿主 PAR 存储接线是 Step 8 的第一个动作**：复用 Step 5 的 Redis 适配器注册存储 Bean，Redis 不可用时
   fail-closed，不回落内存实现。

**S8 前置条件的现状修正（2026-10-16 核实）**：原记录称"`user-web-bff` 目前没有客户端凭据"，但本仓 BFF 的
`RestTemplateBffTokenRevocation` 已在用 `OAuth2ClientRegistration.clientSecret()` 做客户端认证
（`OAuth2ClientRegistration` 同时已具备 `parEndpoint` / `requirePar` 字段）。因此 S8 要确认的不是"从零加凭据"，
而是"登录侧注册与撤销侧注册同源，且已配置 PAR 端点与客户端凭据"；当前登录侧仍走
`OAuth2AuthorizationUrlBuilder` 直接拼授权 URL，改造点在这里。

- 客户端侧采用 **B1：复用框架客户端**（见 `spark-iam` 客户端能力计划 D-07）——BFF 不再自己拼授权 URL，
  改用框架的 `OAuth2ParClient` + `OAuth2ClientRegistration`；
- **`user-web-bff` 目前没有客户端凭据**：`BffClientRegistration` 只有 `authorizationEndpoint` / `clientId` /
  `redirectUri` / `scopes`，全 `iam-bff-parent` 搜不到 `clientSecret`。而 **PAR 必然要求客户端认证**
  （RFC 9126 §2.1），所以必须先把凭据接入 BFF，否则 S8 无法启动；
- 收敛授权 URL 构造：框架内现存两处实现（`OAuth2AuthorizationUrlBuilder` 与
  `BffLoginCoordinator.authorizationUrl`），S8 必须确保改造后只剩一处。

## 8. 验收

- PAR-only 客户端可完成 Authorization Code + PKCE S256；
- `request_uri` 过期、重放、跨 client、跨 tenant 均拒绝；
- 未启用 PAR 的客户端策略明确；
- 未启用 PAR 的客户端策略**显式登记**（过渡期豁免必须可见，不能是"没人管所以没开"）；
- 缺少 `sys_application_client_policy` 行的 client 回落 `false`，登录不受影响；
- 两个第一方 BFF 走 PAR 后，关闭裸 `authorize` 不造成登录回归；
- 两个第一方 BFF 均改为复用框架客户端，框架/宿主内**不存在第二套授权 URL 拼接实现**；
- interaction、Consent、MFA、Recovery 不回归；
- Discovery 与错误契约保持原生；
- 审计可区分签发、消费、过期、拒绝原因。
- 下游断言：`spark-iam-server` 收到的请求不包含任何准入签名头。

## 9. 关联

- [PAR 方案（三）受信内部内省实施计划](033-par-trusted-introspection-plan-20261014.md)
- [`spark-iam` PAR 与客户端协议能力计划](../../../spark-iam/docs/implementation-plans/011-par-and-client-protocol-capability-plan-20261013.md)
- [`spark-signature` OAuth carrier 计划](../../../spark-signature/docs/implementation-plans/oauth-admission-signature-carrier-plan-20261013.md)

