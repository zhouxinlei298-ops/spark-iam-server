# 054 标准 OIDC RP-Initiated Logout 收敛方案（2026-11-10）

> 状态：**已实施**（框架 + 宿主 + 前端本地提交，未推送、未做生产验收）。
> 取代：[`trusted-sso-logout-intent-plan-20261106.md`](trusted-sso-logout-intent-plan-20261106.md)（可信退出意图 / HMAC 票据方案，已删除）。
> 关联：[026](026-oidc-rp-initiated-logout-plan-20261009.md)（退出事务与 `/signed-out` 落点）、
> [027](027-oidc-rp-initiated-logout-contract-20261009.md)（BFF 退出 HTTP 契约）、
> [058 安全整改](058-security-remediation-plan-20261105.md)（原 pending/0011）。

## 1. 目标与裁决

把退出收敛为标准 OIDC RP-Initiated Logout，删除自定义可信退出意图与 HMAC 票据：

| 参数 | 来源 | 说明 |
| --- | --- | --- |
| `client_id` | RP 登记 | 与 `id_token_hint` 的 `aud`/`azp` 交叉校验 |
| `id_token_hint` | RP 服务端会话保存的 ID Token | 免确认策略下必填；证明请求方就是当前 SSO 会话 |
| `post_logout_redirect_uri` | RP 登记 | 必须与登记值精确匹配 |
| `state` | RP 高熵随机值 | Provider 原样回传，不解释、不改写 |

产品裁决：

1. 三方应用接入标准 OIDC logout；
2. `CONFIRMATION_NOT_REQUIRED` 的 client 可免确认退出；
3. 免确认必须安全绑定当前 SSO 会话（`id_token_hint` 的 `sub` + `sid`）；
4. 第一方管理端也走标准 logout，不再使用专用可信 ticket；
5. `post_logout_redirect_uri` 继续精确匹配已登记值。

> **2026-11-11 修订**：本地真机演练（A–D 全 PASS）后产品改判——第一方管理端 master
> **恢复退出确认页**（`CONFIRMATION_REQUIRED`），管理端退出为低频高危动作，一步显式确认
> 防误触；三方 client 默认免确认的裁决不变（免确认同样必须由 hint + sid 绑定证明）。
> 迁移脚本 0012 SECTION 5 已同步（dev 未执行、生产未执行，无需追加脚本）。

## 2. 确认策略

`LogoutConfirmationPolicy`（SparkIAM `iam-core`）收敛为两值：

```text
CONFIRMATION_REQUIRED      进入共享 Redis 确认页（浏览器绑定 + 一次性消费 + PROCESSING 租约/恢复）
CONFIRMATION_NOT_REQUIRED  免确认，但必须提供并校验 id_token_hint
```

规则：

1. 缺失、非法、未知值一律按 `CONFIRMATION_REQUIRED`（`fromProperty` 失败关闭）；
2. 旧值 `TRUSTED_INTENT_ALLOWED` 只作为**过渡解析别名**读成 `CONFIRMATION_NOT_REQUIRED`，
   枚举常量已删除，代码/文档不再用它表达免确认；
3. 数据迁移见 §5，生产未执行；
4. 宿主策略解析（`LogoutConfirmationPolicyConfiguration`）以 `sys_application_client_policy`
   为唯一权威：DB 有合法值即采用；无策略行按产品默认 `CONFIRMATION_NOT_REQUIRED`；
   DB 读取异常回落 `CONFIRMATION_REQUIRED`（失败关闭）。

## 3. Provider 行为

`GET/POST /oauth/logout`：

1. 解析 `client_id` / `id_token_hint` / `post_logout_redirect_uri` / `state`；
2. 解析客户端与策略（客户端不可读时按 `CONFIRMATION_REQUIRED`，后续 redirect 策略仍渲染 `invalid_client`）；
3. 有 `id_token_hint` → 校验签名、`iss`、`aud` 包含 `client_id`、`azp`（存在时必须相等）、
   多值 `aud` 无 `azp` 拒绝；`client_id` 缺省时用 hint 推导（`azp` 优先，否则单一 `aud`）；
4. `post_logout_redirect_uri` 精确匹配登记值，`state` 原样回传；
5. 策略分派：
   - `CONFIRMATION_NOT_REQUIRED`：hint 缺失 → `invalid_request`（不回退确认页）；hint 无效 →
     `invalid_request`；hint 有效 → 解析当前浏览器 SSO 会话并比对 `sub` 与 `sid`，一致后按
     `sessionId + generation` 撤销该固定会话；无当前会话按幂等成功回跳；
   - `CONFIRMATION_REQUIRED`：hint 缺失 → 确认页；hint 提供但无效 → `invalid_request`；
     确认页提交后按快照中的原会话/代际撤销。
6. 会话解析或撤销不可用 → 受控 5xx，不静默跳过、不伪造成功；
7. 跳转响应统一 `Cache-Control: no-store` + `Referrer-Policy: no-referrer`；
8. Discovery 继续暴露 `end_session_endpoint`（issuer + `/oauth/logout`）；
9. ID Token 写入 `sid`：已有 SSO 会话时沿用其标识；首次登录（授权时尚无会话）由 Provider 生成
   会话标识写入身份快照与授权码证据，宿主以同一标识建立 SSO 会话（`SsoSessionService.createWithId`），
   从而首次登录签发的 ID Token 也能通过退出绑定校验。`sid` 绝不来自请求参数，刷新令牌沿用原值。

Boot2（javax）与 Boot3（jakarta）两条发行线逐行同构，各有 18 个免确认/确认协议用例。

## 4. BFF 行为（`user-web-bff`）

1. 登录回调把 `id_token` 只写入服务端会话（Redis 属性 `apollo.idToken`），不下发浏览器、不写日志；
2. `POST /bff/logout-oidc` 用 `OidcEndSessionRequest.build(registration, state, idToken)` 构造标准退出地址；
3. 先本地撤销会话，成功后才创建退出事务（state + 浏览器绑定 + `displayTenant` + TTL）并返回 `{logoutUri}`；
   本地撤销失败 → 503，不创建事务、不跳 Provider、不宣称已退出；
4. 会话没有 ID Token（滚动升级前的存量会话）→ 只本地退出并回中性/展示租户退出页，记 WARN；
5. `GET /bff/logout-callback` 匿名、state + 浏览器绑定原子消费；Redis 异常回中性页并记脱敏日志；
6. 不读取、不转发 Provider SSO Cookie，不存在内部 intent 调用与票据参数。

## 5. 数据库迁移

新增脚本（编号 12，已登记 `scripts/sql/v2/execution-manifest.json`，人工门禁）：

- `scripts/sql/v2/mysql/0012-standard-oidc-logout-policy.sql`
- `scripts/sql/v2/postgresql/0012-standard-oidc-logout-policy.sql`

内容：

1. 幂等补列（历史库缺列时按最终定义创建）；
2. `TRUSTED_INTENT_ALLOWED` → `CONFIRMATION_NOT_REQUIRED`；
3. 列默认值改为 `CONFIRMATION_NOT_REQUIRED`，注释改为两值语义；
4. `app_id = 'master'` 置为 `CONFIRMATION_REQUIRED`（2026-11-11 修订：管理端恢复确认页；初版为免确认，演练后改判）；
5. 前/后置校验（零残留旧值、默认值正确）与回滚语句。

`varchar(32)` 足以保存 `CONFIRMATION_NOT_REQUIRED`（26 字符），未改长度。

本地库 `apollo_local_iam` 已执行（执行前备份 `sys_application_client_policy_bak_20261110`），
当前三行均为 `CONFIRMATION_NOT_REQUIRED`；dev 待随发布执行；**生产未执行**。
`init/` 下环境脚本被 `.gitignore` 忽略（本地文件，不入库）：SQL 升级脚本已同步为同语义新值，
`dev/local/prod` 的 `spark-user-iam.yaml` 已删除 `spark-iam.logout-intent` 配置块与
`spark-iam.bff.logout-intent-service-token` 行；Nacos 中已发布的残留键不再被读取，可在下次发布清理。

## 5.1 会话标识与重新认证（2026-11-10 修订）

- **SSO 复用**（授权请求已带有效 SSO 会话、未发生新认证）：`sid` 沿用该会话标识，登录建会话时复用同一会话。
- **刚完成认证**（交互恢复）：即使浏览器已有 SSO 会话，也强制生成**新** `sid` 并建立新会话
  （旧会话保留到自然过期），避免把新认证证据丢在旧会话上，同时保证 `remember-me` 生命周期生效。
- 两种情况都保证 ID Token 的 `sid` 与最终建立/复用的 SSO 会话一致。

## 5.2 跨应用退出边界裁决（2026-11-10）

**决定：不实现 Front-Channel / Back-Channel Logout，不登记 `backchannel_logout_uri` /
`backchannel_logout_session_required`，Discovery 不声明。** 依据：产品边界只承诺"RP 本地会话 +
当前浏览器 SSO 会话"；该机制的真实成本在 `sid→client` 索引、Logout Token、异步投递重试与
**每个三方 RP 改造**，字段本身不产生能力，提前登记会让 RP 误以为会被通知。

待评估的更便宜替代：刷新令牌时校验记录的 `sid` 对应 SSO 会话仍存活，撤销后刷新返回
`invalid_grant`，把"退出不扩散"的窗口压到一个访问令牌 TTL，且三方零改造。风险是所有 RP
必须把刷新失败当"重新登录"处理，需先确认各接入方行为，再决定是否加开关启用。

## 6. 删除清单

框架（spark-iam）：

- `TrustedLogoutIntent`、`TrustedLogoutIntentStore`、`InMemoryTrustedLogoutIntentStore`、`TrustedLogoutIntentValidator`
- `TrustedLogoutIntentConsumer`、`TrustedLogoutTicketSecretProvider`、`LogoutTicketCodec`
- `RedisTrustedLogoutIntentStore` 及其 store/schema 契约测试
- `OAuth2ParameterNames.LOGOUT_INTENT`、`OidcLogoutRequest.logoutIntent`、`LogoutRequestAdapter.logoutIntent`
- `TrustedLogoutIntentPolicyProvider` 更名 `LogoutConfirmationPolicyProvider`（能力保留）

宿主（spark-iam-server）：

- `TrustedLogoutIntentConfiguration`、`TrustedLogoutIntentProperties`、`TrustedLogoutIntentIssuer`、
  `TrustedLogoutIntentController`、`TrustedLogoutIntentIssueRequest`、`BffTrustedLogoutIntentClient`
- `/internal/logout-intents` 端点与 `spark-iam.logout-intent.*` 配置（Nacos 中残留键不再读取）

保留：共享 Redis 确认 store、确认凭据浏览器绑定、原始请求快照、SSO 会话/代际绑定、
`PROCESSING` 租约与恢复调度、BFF 回调事务、`/tenant/:tenant/signed-out` 展示上下文。

## 7. 三方接入要点

1. 登记 `post_logout_redirect_uri`（管理端「退出回调」），Provider 只做精确匹配；
2. 退出地址：`{end_session_endpoint}?client_id=...&id_token_hint=...&post_logout_redirect_uri=...&state=...`；
3. `id_token_hint` 取登录时获得的 ID Token（服务端保存，可过期，但不能伪造）；
4. `state` 由 RP 生成并在回调校验，Provider 原样回传；
5. 免确认（`CONFIRMATION_NOT_REQUIRED`）必须发送 `id_token_hint`，否则 Provider 返回 `invalid_request`；
6. Front-Channel / Back-Channel Logout **未实现**：当前只保证 RP 主动发起 + 当前浏览器 SSO 会话撤销，
   其他应用/设备会话不受影响；如后续需要全局登出，需单独立项（Back-Channel 需 RP 登记 `backchannel_logout_uri` 与 Token 传递契约）。

## 8. 测试证据（本地，2026-11-10）

- 框架：`iam-core` / `iam-web-core` / `iam-authorization-server` / `iam-redis` 全绿；
  Boot2 `iam-spring-web` 291、Boot3 `iam-spring-web-jakarta` 291 全绿；
  新增 `OidcLogoutConfirmationFreeTest`（两条发行线各 18 用例）。
- 宿主：`authorization-server` 2302 项（0 failure，5 个既有环境/配置项 error）、`user-web-bff` 213 项
  （0 failure/error，2 skipped）；新增
  `LogoutConfirmationPolicyConfigurationTest`、`BffLogoutApplicationServiceTest` 补 3 用例。
- 前端：`signed-out` / 路由守卫 / 配置契约 4 个 spec 全绿。

## 9. 未验证与风险

1. **本地真机演练已于 2026-11-11 完成（场景 A–D 全部 PASS，见演练指南 §6）**；生产验收仍未做。
   演练发现并修复两个真缺陷：`SessionPayload` 漏序列化 `idToken`（c5dcf9b）、非 Flow 恢复路径
   丢弃路由加工身份导致会话 id ≠ `sid`（bae54ec + 6a22279）。
   既有问题登记：`resumeAuthenticatedWithoutFlow` 的 consent 持久化并发竞态
   （`Could not save authorization consent after concurrent updates`，consent=true 时可复现，
   与本任务无关，待归属修复）。
2. 存量 BFF 会话（滚动升级前创建）没有 ID Token → 只本地退出；重登后恢复标准退出（会话 TTL 8h）。
3. `CONFIRMATION_NOT_REQUIRED` 依赖 ID Token 的 `sid`；本版本之前签发的 ID Token 无 `sid`，
   以其为 hint 会得到 `invalid_request`（安全失败，不降级）；重新登录后即恢复。
   已实现授权阶段 sid 生成，首次登录不再缺失。
4. 多实例：确认 store 与退出事务均依赖共享 Redis（`storage-mode=redis`），不得用粘滞会话替代。
5. 生产 `master` 免确认需运维确认 BFF 已发布本版本，否则旧 BFF 不带 hint 会得到 `invalid_request`。
6. 既有失败（与本任务无关，干净树同样存在）：`BffSensitiveOperationInvalidationConfigTest`
   （`bf4bbc9` 删除 `bootstrap.yml` 的 `spark-iam` 块后缺少配置键）、`ApplicationGlobalIdConstraintTest`
   （数据库环境依赖）、`AdministrationMutationResultTest`、`MybatisPlusGeneratorTest`（生成器计数漂移）。
