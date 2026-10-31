# 051 敏感操作 MFA 二次验证闭环方案

- 日期：2026-10-31
- 状态：M1+M2+M3 已实施并验收通过；**enforce-only 已固化（②-a 用户裁决，`f4cc0e7`）——缺证据一律 403，无运行期免验证能力（D7）**；D5 审计删除端点已下线（③-e 裁决）、D10/P2 后置评估（③-e 裁决）；真机演练：SQL 工单全链路 + Tier-1 ACR_UNAVAILABLE 拒绝 + enforce-only 拒绝（live）；**2026-10-31 全量代码评审修复见 §16（2 个绕过端点、Passkey 端到端断链、前端伪报成功等 19 项）**
- M1 提交：spark-iam-server（见本仓提交）、spark-user-web（见该仓提交）
- 关联：`spark-iam/docs/implementation-plans/041-next-stage-milestones-20261019.md`（"敏感操作要求适当强度的重新验证"既定方向）；`050-introspection-scope-registration-plan-20261029.md`（管理面 CAS 先例）
- 图：[闭环时序图](../diagrams/051-sensitive-operation-stepup-plan-20261031.drawio) · [交互状态机](../diagrams/051-sensitive-operation-stepup-interaction-20261031.drawio)（均在 [docs/diagrams](../diagrams/)，含 .svg/.png 导出物）
- 跨仓库影响：`spark-iam-server`（契约与守卫，主仓）、`spark-user-web`（前端接入）；不改 `spark-iam` 框架

---

## 1. 背景与动机

对 `spark-user-web` 管理控制台（约 130 个管理端点）的高危操作盘点结论：

1. **P0 级高危操作共 8 类**（SQL 工单执行、签名密钥生命周期、OAuth 客户端密钥签发/轮换/吊销、用户删除与重置他人密码、租户删除/初始化、数据保护模式切换与全量加解密任务、平台默认认证流发布/退役、配置漂移一键修复），目前最多只有确认弹窗，**没有任何二次验证**。
2. 前端已有步进验证脚手架（`useMfaAction` + `MfaVerifyModal`），但 **`POST /mfa/challenges` 在 spark-iam-server、spark-iam 框架、apollo-iam-server 三处均不存在**——脚手架无后端。
3. `WorkOrderExecuteDTO.mfaToken` 是死字段：`WorkOrderServiceImpl.executeSQLById` 全程不校验，即使前端打通也只防手滑不防绕过。
4. 威胁模型：管理后台走 BFF 会话 Cookie + CSRF。CSRF Token 与 Cookie 同存同取，**CSRF 防不了会话被盗用**；"二次验证"的安全语义必须落在服务端一次性证据消费上——本方案的核心即"**不能直接执行**"成为服务端事实。

## 2. 目标与非目标

**目标**

- G1 高危操作执行前强制通过 MFA 二次验证，验证语义（挑战、因子、证据、消费）全部由服务端裁决，前端只负责引导流程。
- G2 一处声明：场景注册表唯一事实源，策略（ACR、允许因子、新鲜度）按场景分级，新增场景只加一行注册。
- G3 审计闭环：挑战、验证、执行、拒绝四类事件全部落 SecurityAuditOutbox。
- G4 全部失败路径 fail-closed：无因子、码错超限、证据缺失/重放/参数被改、限流，一律拒绝且留痕。

**非目标**

- 登录期 MFA（已存在，`/tenant/:tenant/auth/verification`）、个人因子自助注册（已存在，`/admin/personal/verification-credentials`）——本方案只复用不重建。
- P1 场景的租户级可配置策略（M3 再评估）；P2 个人自服务场景门控。
- Passkey（WebAuthn）步进验证仪式（M3，见裁决点 D1）。
- 改动 `spark-iam` 框架的 `SensitiveOperationConfirmationService` / 证据存储——框架件按现状复用。

## 3. 现有资产与差距

| 层 | 组件 | 状态 |
|---|---|---|
| 框架 | `SensitiveOperationConfirmationService.confirm`（策略评估、身份匹配、新鲜度、ACR、一次性证据保存） | ✅ 完备，不改 |
| 框架 | `OperationConfirmationEvidenceStore`（一次性消费 Port）+ 宿主实现 `RedisOperationConfirmationEvidenceStore`（Lua GET+DEL 原子消费） | ✅ 完备，不改 |
| 宿主 | `ApolloSensitiveOperationConfirmationAdapter`（`confirm(...)` / `consumeForExecution(tenantId, subject, operationType, operationReference, operationHash)`） | ✅ 完备，**零生产调用、无 HTTP 面** |
| 宿主 | `ApolloSensitiveOperationPolicy`（基线策略 `apollo-sensitive-operation-v1`） | ⚠️ 现参数不可直接用，见 §4.4 |
| 宿主 | `ApolloSensitiveOperationConfiguration`（Bean 装配，`spark-iam.enabled=true` 门控） | ✅ 复用 |
| 宿主 | 审计：`SecurityAuditOutboxPublisher`（事务内 fail-closed 落出箱） | ✅ 复用 |
| 宿主 | 因子验证内核：个人 TOTP 凭证校验、SMS 通道与验证码存储（登录侧 `ApolloTotpVerificationMethodHandler` / `ApolloSmsOtpVerificationMethodHandler` / `ApolloVerificationChallengeStore` 同源能力） | ✅ 复用，需摘出可独立调用的服务方法 |
| 前端 | `useMfaAction` + `MfaVerifyModal`（6 位码、TOTP/SMS/邮箱、60s 重发、倒计时） | ⚠️ 端点不存在；无错误处理（当前意外 fail-closed，需显式化） |
| 前端 | 个人中心因子绑定页（TOTP/SMS/Passkey/恢复码） | ✅ 复用，作为"无因子引导"跳转目标 |

## 4. 总体设计

![敏感操作 MFA 二次验证闭环](../diagrams/051-sensitive-operation-stepup-plan-20261031.png)

三段闭环（以客户端密钥轮换为例，详见时序图）：

```
① 创建挑战   POST /admin/sensitive-operation/challenges
             { operationType, operationReference, params }
             → 校验已绑因子（无 → 403 FACTOR_REQUIRED，前端引导绑定）
             → 服务端按注册表规范化参数并计算 operationHash
             → 存挑战（5 分钟操作窗口，尝试 ≤5）→ SMS 场景发码
② 验证因子   POST /admin/sensitive-operation/challenges/{challengeId}/verify
             { code } → 校验通过 → adapter.confirm(operation, identity, [FactorEvidence])
             → 一次性证据入 Redis（键=租户|主体|场景|reference|hash，TTL=操作窗口）
③ 消费执行   前端重放原动作（同 appId+同参数）→ 执行端点 Controller 调
             guard.consumeForExecution(tenant, subject, type, reference, hash(请求参数))
             → Redis GET+DEL 原子消费：命中才放行；缺失/已消费/参数被改 → 403
```

### 4.1 场景注册表（一处声明）

宿主新增 `SensitiveOperationCatalog`（唯一事实源），每场景一行：

```java
public enum SensitiveOperationType {
    SQL_WORK_ORDER_EXECUTE,       // SQL 工单执行
    CLIENT_SECRET_GENERATE,       // 客户端密钥签发
    CLIENT_SECRET_ROTATE,         // 客户端密钥轮换
    CLIENT_SECRET_REVOKE,         // 客户端密钥吊销
    SIGNING_KEY_PUBLISH, SIGNING_KEY_ACTIVATE, SIGNING_KEY_RETIRE, SIGNING_KEY_REVOKE,
    USER_DELETE, USER_PHYSICAL_DELETE, USER_PASSWORD_RESET,
    TENANT_DELETE, TENANT_BOOTSTRAP,
    ENTERPRISE_DELETE,            // 企业删除（物理删+数据保护清理，影响该企业认证状态）
    OSS_STORAGE_CONFIG_DELETE,    // OSS 存储配置删除（purpose 绑定的上传/访问能力失效，配置经 Nacos 发布）
    APPLICATION_DELETE,           // 应用删除（级联清除 client/密钥配置/scope 授权，接入方立即断线）
    DATA_PROTECTION_MODE_SWITCH, DATA_PROTECTION_TASK_CREATE,
    PLATFORM_FLOW_PUBLISH, PLATFORM_FLOW_RETIRE,
    CLIENT_CONFIG_DRIFT_APPLY
}
```

每行声明：`tier`（策略分级，见 §4.4）、`hashParams`（参与 operationHash 的请求参数名清单）、`summary`（审计/弹窗展示用脱敏摘要）。**挑战、验证、守卫三处都从注册表取定义，新增场景只加枚举行。**

### 4.2 operationHash 规范化（防 TOCTOU）

```
operationHash = sha256Hex( "v1" | operationType | operationReference
                           | 按 hashParams 名称排序后 "name=value" 依次拼接 )
```

- 由**服务端**在挑战创建与执行守卫两处分别计算，前端只传原始参数，不接触 hash。
- **值归一化先于拼接**：参与 hash 的参数值必须先经类型归一（日期统一 `yyyy-MM-dd HH:mm:ss`、字符串 trim、数字规范格式），挑战与执行两侧共用同一 canonicalizer——否则"语义相同、字节不同"的参数会造成"验证通过却执行被拒"。实施期最易踩的坑，M1 以 canonicalizer 单测锁定。
- 验证通过后修改任何参数（换 appId、改 expiresAt）→ 执行端重算 hash 与证据不匹配 → 拒绝。验证的是"这一次操作"，不是"当日额度"。

### 4.3 HTTP 契约

新增 `SensitiveOperationController`（`/admin/**` 下，自动纳入 `IamAdminBearerInterceptor` 认证与 BFF `/bff/admin/**` 透传）：

| 端点 | 请求 | 成功响应 | 失败 |
|---|---|---|---|
| `POST /admin/sensitive-operation/challenges` | `{operationType, operationReference, params}` | `202 {challengeId, methods, expiresAt, summary}` | 403 `SENSITIVE_OPERATION_FACTOR_REQUIRED`；429 `SENSITIVE_OPERATION_RATE_LIMITED` |
| `POST /admin/sensitive-operation/challenges/{challengeId}/verify` | `{code}` | `200 {verified, achievedAcr, evidenceExpiresAt}` | 400 `SENSITIVE_OPERATION_CODE_INVALID`（带 remainingAttempts）；410 `SENSITIVE_OPERATION_CHALLENGE_EXPIRED` |

执行端点**不改请求形状**：Controller 在调 service 前插一行守卫，失败返回 403 `SENSITIVE_OPERATION_REQUIRED`。证据只证明"是本人且在场"，**不豁免既有授权**——权限仍由每请求的 BFF/拦截器链路裁决，两层各自独立。证据不出服务端、前端不持有不回传任何 token（现有 `mfaToken` 字段模式废弃，见 §6 M1）。

错误码按轻量化错误模型登记宿主错误目录（最终 httpStatus 映射遵循宿主契约，描述符不带单一 httpStatus）。

### 4.4 策略分级（关键修正：现基线不可直接用）

现 `ApolloSensitiveOperationPolicy` = `MFA_STRONG` + 仅 WebAuthn 可满足 + **`maxAuthenticationAge=5min`（登录会话新鲜度）** + 未注册 WebAuthn 直接抛异常。直接复用会挡死全部 TOTP/SMS 管理员、且长会话管理员必然"认证过老"。改为按 tier 从注册表取策略：

| Tier | 场景 | requiredAcr | allowedMethods | maxAuthenticationAge |
|---|---|---|---|---|
| Tier-1 | SQL 执行、租户删除/初始化、**应用删除**（整实体湮灭+级联断线）、**OSS 存储配置删除**（平台基础设施）、签名密钥激活/吊销、数据保护切换/任务、平台流发布/退役、漂移修复 | `mfa-strong`（D1：Passkey 步进落地前临时 `mfa`） | 注册表 ∩ 已注册方法 | 12h |
| Tier-2 | 客户端密钥三操作、签名密钥发布/退役、用户删除（逻辑/物理）、**企业删除**（实体级，含数据保护清理）、重置他人密码 | `mfa` | TOTP / SMS_OTP / WEBAUTHN | 12h |

**可达性前置**：挑战创建时按已注册方法计算可达最高 ACR，低于 requiredAcr 直接拒绝（403 `SENSITIVE_OPERATION_ACR_UNAVAILABLE`）——禁止让用户输完码才必然失败。

新鲜度语义说明：`maxAuthenticationAge` 防的是"拿陈旧登录态直接确认"。步进场景中确认强度由挑战流程保证——`FactorEvidence` 只在本次挑战验证成功时产生（`verifiedAt` 为当下），天然新鲜；12h 与 BFF 管理会话时长对齐。方法不可达不再整体抛异常，而是从 allowedMethods 中剔除，全部不可达才 fail-closed。

### 4.5 挑战与因子验证

- 挑战存储：新增 Redis store（仿 `RedisOperationConfirmationEvidenceStore` 模式），键 `sensitive-op:challenge:{tenantId}:{subject}:{challengeId}`，值=操作描述符+方法+已试次数，TTL=操作窗口（5min）。
- TOTP：对用户 ACTIVE TOTP 凭证直接校验（复用个人凭证校验内核），免发码。
- SMS：走既有短信通道发 6 位码，code 存挑战内，验证后即焚；重发走 challenges 接口重入，60s 冷却服务端强制。
- 尝试限制：单挑战验证失败 ≤5 次，超限挑战作废（fail-closed，须重新发起）。
- 限流：挑战创建按主体 5 次/分钟（Redis 计数），防轰炸，超限 429 并审计。
- **创建原子性**：双实例下"作废旧挑战 + 建新挑战"以 Redis Lua 原子完成，杜绝并发创建出双活跃挑战。
- **SMS 发送失败**（通道故障/欠费）→ 挑战创建失败 + 审计，fail-closed，引导切换 TOTP。
- **上下文变更作废**：工作租户切换（`/bff/change-tenant`）、BFF 登出时作废该主体全部活跃挑战与未消费证据。

### 4.6 审计闭环

经 `SecurityAuditOutboxPublisher` 落四类事件：`SENSITIVE_OPERATION_CHALLENGE_CREATED / VERIFIED / EXECUTED / REJECTED`。REJECTED 携带 reason：`FACTOR_REQUIRED`、`CODE_INVALID_MAX_ATTEMPTS`、`EVIDENCE_MISSING`、`EVIDENCE_CONSUMED`、`HASH_MISMATCH`、`RATE_LIMITED`。前端审计中心「安全审计出箱」页已具备查看能力，无前端改动。

### 4.7 BFF 与传输

- 全程 `/bff/admin/**`，BFF 会话 Cookie + CSRF 不变；请求体原样透传（`executeSQL` 已验证该路径）。
- 租户上下文由 BFF 会话解析，挑战与证据键绑定租户+主体，跨租户不命中。
- Redis 不可用时挑战与守卫都 fail-closed（守卫直接拒绝执行）——与证据存储既有语义一致。

### 4.8 与登录期附加验证的边界（三上下文模型，不冲突）

产品现有三个 MFA 触发上下文，**共享同一套因子凭证（TOTP/SMS/Passkey/恢复码），但触发点、裁决层、证据产物完全不同**：

| 上下文 | 触发 | 裁决层 | 产物 |
|---|---|---|---|
| 登录期附加验证 | 应用级 verification-policy（`MfaTriggerModeEnum.ALWAYS` / `ON_HIGH_ACR`） | interaction 域（`AuthenticationAssuranceCapability`） | 会话 ACR/amr |
| 授权期高敏 step-up | 应用级 `MfaTriggerModeEnum.ON_SENSITIVE`（命中高敏 scope） | 同上 | 会话 ACR/amr |
| 管理端敏感操作步进（本方案） | `SensitiveOperationCatalog`（`/admin/**` 执行前） | administration 域（`SensitiveOperationConfirmationService`） | 一次性证据（Redis，5min） |

不冲突的三条源码级依据：

1. **ACR 断言只读 `FactorEvidence`**：框架 javadoc 明确"强度断言只读取本类型，不读取 claims 透传的 amr"——登录期做过的 MFA 不会自动满足步进要求，步进证据也不回流会话 ACR。互不减免是框架保证，不是约定。
2. **挑战存储隔离**：登录期挑战在 `ApolloVerificationChallengeStore`（interaction 域，proof kind 区分），步进挑战用 §4.5 独立 store；key 空间分离，验证码不能跨线重放。
3. **触发时机正交**：附加验证发生在 OAuth interaction（登录/授权），步进发生在 `/admin/**` 执行前；BFF 管理会话不经过 interaction 域，单请求只会命中其中一条线。

三个真实接触点（需设计处理，非冲突）：

- **SMS 通道与频控共享**：两条线都发短信，通道级频控必须按主体+手机号统一实现，参数对齐，防止叠加触发运营商限制。
- **无因子强制的重叠**：应用级 ALWAYS 策略下管理员登录时已被 `verification_enrollment_required` 强制绑定因子，步进的"无因子"分支退化为防御性死路；未强制时步进引导是唯一入口。二者目标一致、路径不同，不会 UX 叠加（绑定后不再提示）。
- **连续输码的体验叠加**：刚做完登录附加验证，紧接高危操作又要输码——这是有意为之（步进验证的是本次操作而非本次登录），文案须明确"敏感操作需要再次验证"，禁止"刚验证过就免"的优化（会使防线退化为登录期验证）。

### 4.9 重复触发与幂等语义

五类重复触发场景，逐类钉死语义：

| # | 场景 | 语义 |
|---|---|---|
| T1 | 同一入口重复创建挑战（取消后再点、双击确认） | **活跃挑战唯一**：同 (tenant, subject, type, reference) 创建新挑战时自动作废旧挑战；前端入口按钮 loading 防抖 |
| T2 | 同一挑战重复 verify | **verify 成功即焚**：挑战一次性，成功后同 challengeId 再验 → 410；码错重试 ≤5 已有 |
| T3 | 证据消费与业务执行的原子性缺口 | **执行端点内顺序 = 廉价校验（参数/存在性/状态/权限）→ consumeForExecution → 纯副作用**：所有可预期失败发生在消费之前（不烧证据）；消费后业务失败证据不退回，重新发起需重新验证（此类失败应罕见，且有 EXECUTED(failed) 审计）。禁止反向顺序（先执行后消费 = 执行成功而消费失败即绕过验证，fail-closed 红线） |
| T4 | 并发/双开/双击执行 | 证据按 (tenant, subject, type, ref, hash) 原子消费，先到先得；后者 403 EVIDENCE_CONSUMED。**前端必须区分**：该错误 ≠ 无权限，专用文案「操作已执行或验证已失效，请刷新重试」+ 自动刷新列表 |
| T5 | 连续操作的验证疲劳（连续轮换多个密钥、逐条删除用户） | **否决证据复用/宽限窗口**（见 D3）：宽限窗内的会话盗用可连续操作，且"同 type 跨 reference 复用"正是最危险的放宽。缓解走两条不削弱安全的路：① 已有批量端点的场景前端优先聚合调用（一次验证覆盖一批）；② 单次流程轻量化（TOTP 免发码、自动聚焦、记住方法选择），把单次成本压到输 6 位码约 10 秒。不为减负新造批量端点（扩大高危面） |

TTL 兜底：挑战与证据均 5min Redis TTL 自然过期，无需清扫任务；可选增强（M2）：解绑因子时作废该主体全部未消费证据。

## 5. 前端设计（spark-user-web）

1. **`src/api/sensitive-operation.ts`（新增，唯一镜像点）**：场景常量 + `createSensitiveOperationChallenge` / `verifySensitiveOperationChallenge`，端点与后端注册表一一对应。
2. **`useMfaAction` v2**：
   - 端点对齐为上述真实路径；`createMfaChallenge` 增加显式 try/catch——**挑战接口任何失败都不执行动作**（把当前"意外 fail-closed"变成显式设计）；
   - `runWithMfa({scene, params, action})`：先创建挑战（携带业务参数），`required` 时弹 `MfaVerifyModal`，验证通过后执行 `action(params)`；无可用因子（403）时弹窗内展示"去个人中心绑定因子"引导链接；
   - 不再向前端回传/保存任何 mfaToken。
3. **`MfaVerifyModal` 增量**：展示场景摘要（注册表 `summary` 经挑战响应下发）、验证码错误剩余次数、过期倒计时（已有）。
4. **视图接入模式**（手写按钮场景约 10 行；pageconfig 驱动的列表删除需动作管线 before-submit 扩展点，成本另计，见 §12 B9）：把原"确认后直接调 API"包成 `runWithMfa`；P0 场景同时保留既有确认弹窗（防手滑）与二次验证（防盗用），二者职责不同不互替。
5. **无因子三级引导**（403 FACTOR_REQUIRED 的处理，闭环不丢操作上下文）：
   - **拦截时内嵌绑定（主路径）**：不跳页（跳页丢失 pending 表单与原操作），`MfaVerifyModal` 内嵌"快速绑定 TOTP"——直接复用既有两步注册 API（`startTotpEnrollment` 出二维码 → `confirmTotpEnrollment` 验 6 位码），绑定成功后回到同一弹窗继续验证，下一个动作就是验证本条挑战；
   - **预防性提示（软）**：工作台顶部对未绑因子用户常驻提示（个人中心 `security-overview` 已聚合因子状态，无后端改动）；
   - **强制绑定（硬，可选策略 D6）**：对可触达 P0 端点的角色，将"至少一个 ACTIVE TOTP"做成登录后强制（复用登录期 `verification_enrollment_required` 机制），使步进无因子分支成为防御性死路而非日常路径。

### 5.6 交互状态机（MfaVerifyModal v2）

完整状态迁移见 [051-sensitive-operation-stepup-interaction-20261031.drawio](../diagrams/051-sensitive-operation-stepup-interaction-20261031.drawio)（同目录 .svg/.png）。关键交互决定：

1. **操作摘要上屏（信任锚）**：弹窗正文显示注册表 `summary`（如"轮换应用「xxx」的客户端密钥"），防止用户在误导性上下文中输码。
2. **验证成功全自动衔接**：verify 通过即静默执行原动作并关弹窗，无"验证完了还要再点执行"的悬挂态。
3. **取消零副作用**：任意状态关闭弹窗即放弃，服务端挑战自然过期，原操作不执行。
4. **EXPIRED 不自动重建**：重新发起必须用户点击（防静默循环 + 对限流友好）。
5. **错误文案分级**：码错 → 剩余次数提示；已消费 → 「操作已执行或已失效，请刷新」（不用"无权限"）；业务失败 → 透出业务错误并如实告知"重新发起需再次验证"。
6. **方法选择**：默认 TOTP（服务端 `defaultMethod`），可切换 SMS（60s 重发冷却服务端强制）；6 位码分段输入、支持粘贴、回车提交。

## 6. P0 接入清单

| 场景 (operationType) | 后端守卫位置 | 前端入口 |
|---|---|---|
| SQL_WORK_ORDER_EXECUTE | `WorkOrderController.executeSQLById`（M1 首个，同时删除 `WorkOrderExecuteDTO.mfaToken` 死字段） | `ExecuteSQLModal.vue`（脚手架已有，换真实端点） |
| CLIENT_SECRET_GENERATE / ROTATE / REVOKE | `ApplicationClientSecretController` 三端点 | `ApplicationClientSecret.vue` |
| SIGNING_KEY_PUBLISH / ACTIVATE / RETIRE / REVOKE | 签名密钥 Controller 生命周期端点 | `platform-management/config/signing-key/index.vue` |
| USER_DELETE / USER_PHYSICAL_DELETE / USER_PASSWORD_RESET | 用户管理对应端点 | `user-management/index.vue`、`UserResetPassword.vue` |
| TENANT_DELETE / TENANT_BOOTSTRAP | 租户 Controller | `tenant-management/index.vue` |
| APPLICATION_DELETE | `ApplicationController.deleteById`（:136；按 id 先查应用、以 appId 作 operationReference——天然满足 T3 廉价校验前置） | application-list（pageconfig 删除动作包 runWithMfa） |
| ENTERPRISE_DELETE | `EnterpriseController.deleteById`（principal 域 :148） | enterprise-list |
| OSS_STORAGE_CONFIG_DELETE | `OssStorageManagementController` 删除端点 | platform-management/config/oss-storage |
| DATA_PROTECTION_MODE_SWITCH / TASK_CREATE | 数据保护 Controller | `platform-management/config/data-protection` |
| PLATFORM_FLOW_PUBLISH / RETIRE | 平台认证流 Controller | `platform-management/flow/platform-flow/index.vue` |
| CLIENT_CONFIG_DRIFT_APPLY | 漂移修复 Controller | `platform-management/ops/config-drift` |

## 7. 失败与异常矩阵

| 场景 | 行为 | 错误码 | 审计 |
|---|---|---|---|
| 未绑定任何可用因子 | 拒绝，弹窗内嵌快速绑定 TOTP（见 §5.5），绑定后继续原挑战 | 403 FACTOR_REQUIRED | REJECTED / FACTOR_REQUIRED |
| 验证码错误 | 计数，≤5 可重试 | 400 CODE_INVALID + remainingAttempts | 略（挑战内计数） |
| 验证码错误超限 | 挑战作废，须重新发起 | 410 CHALLENGE_EXPIRED | REJECTED |
| 证据缺失（未走验证 / 直打 API） | 拒绝执行 | 403 SENSITIVE_OPERATION_REQUIRED | REJECTED / EVIDENCE_MISSING |
| 证据已消费（重放、并发双击） | 拒绝执行 | 403 SENSITIVE_OPERATION_REQUIRED | REJECTED / EVIDENCE_CONSUMED |
| 请求参数与挑战不一致 | 拒绝执行 | 403 SENSITIVE_OPERATION_REQUIRED | REJECTED / HASH_MISMATCH |
| 挑战创建超频 | 拒绝 | 429 RATE_LIMITED | REJECTED |
| Redis 不可用 | 挑战与守卫全部 fail-closed | 5xx | 依既有出箱语义 |
| 挑战过期（>5min 未验证） | 作废，重新发起 | 410 CHALLENGE_EXPIRED | 略 |

## 8. 分阶段实施与验收

**M1 服务端闭环最小可用（先修裸奔点）**
- `SensitiveOperationCatalog`（先含 SQL_WORK_ORDER_EXECUTE）+ Tier 策略改造 + 挑战/验证端点 + 挑战 Redis store + 守卫门面 + `executeSQLById` 接守卫 + 删除 `mfaToken` 死字段 + 审计四事件。
- 前端：`sensitive-operation.ts` + `useMfaAction` v2 + `ExecuteSQLModal` 对齐。
- 验收：本地真机演练——SQL 执行 Happy Path 全链路通；无因子、码错×5、重放、改参数、直打 API 五条拒绝路径全部 403/410 且出箱有事件；**重复触发用例**：双击确认只产生一个有效挑战（旧挑战被作废）、双开窗口第二次执行收到 EVIDENCE_CONSUMED 且文案非"无权限"、verify 成功后同 challengeId 再验 410；`ApolloSensitiveOperationClosureTest` 扩展为集成测试；确认 `identity.authenticatedAt()` 实际语义（token 刷新时间 vs 首次登录），验证 maxAuthenticationAge 真实效果。

**M2 P0 全量接入**
- 注册表补全 21 场景 + 各端点守卫 + 前端 11 处入口包壳 + E2E（每场景一条拒绝断言）。
- **灰度（audit-only 模式）**：守卫支持 `spark-iam.sensitive-operation.enforce`（缺省 false=只审计不拒绝，缺证据记告警事件）——先 audit-only 上线观察前端接入遗漏，告警清零后切 enforce；该开关仅服务灰度窗口，收敛后固化为 enforce-only（遵守 D7：不留运行期免验证能力）。
- 验收：管理端 P0 操作无验证不可执行（API 层断言）；审计中心可见全量事件；实施注意项一并验收——MFA 弹窗与确认弹窗 z-index 叠加、文案 i18n、`MfaVerifyModal` 按挑战响应 `methods` 渲染（email 死代码分支清理）。

**M3 治理增强（可选/伴随缺陷修复）**
- Passkey（WebAuthn）步进仪式，Tier-1 升级 `mfa-strong`；P1 场景与租户级策略化；客户端密钥 RETIRING 宽限期（`retireActiveByAppId` 保底 `now+24h`，同时修复"旧密钥永生"安全债）；`ApplicationClientSecret.vue` 轮换按钮降权与影响面提示。

## 9. 裁决点（默认已定，均可翻转）

- **D1 因子范围**：M1/M2 仅 TOTP + SMS；Tier-1 场景在 Passkey 步进落地前临时以 `mfa` 级放行（策略表内标注），M3 升 `mfa-strong`。理由：个人 Passkey 注册已存在但步进仪式需要独立 WebAuthn challenge 流，为不阻塞 P0 上线先以 TOTP/SMS 覆盖。
- **D2 参数**：操作窗口 5min、尝试 ≤5、创建限流 5 次/分/主体、maxAuthenticationAge 12h——均常量入注册表，后续可配置化。
- **D3 证据粒度**：一次验证一次执行（最严）；**否决"证据宽限窗口/短时多次执行"**——宽限窗内的会话盗用可连续操作，且跨 reference 复用正是最危险的放宽；验证疲劳用批量端点聚合与流程轻量化缓解，不做证据复用（详见 §4.9 T5）。
- **D4 mfaToken 死字段**：删除（含前端传参），不留兼容壳（SNAPSHOT + 唯一宿主）。
- **D5 P1 场景**（redirect_uri 更新、批量授权、审计日志删除等）：不进 M2，M3 随策略化评估；其中**审计日志删除建议直接下线**而非门控。
- **D6 最后一个因子守卫**：现 `VerificationCredentialManagementService.disable` 无"最后一个 ACTIVE 因子"限制（已核实 ：183 直接停用）。建议补：持 P0 权限的角色不可停用最后一个因子（服务端校验）；配合 P2 的"解绑因子需步进验证"，双防误操作与攻击者抹痕。M2 一并实施。
- **D8 确认与验证两层正交，typed confirm 升级为实体绑定值**：「输入 DELETE」是意图确认（防手滑），MFA 是身份验证（防盗用）——前者证明"看清了要删什么"，后者证明"是本人且在场"，**保留两层、不互替**（MFA 通过不等于意图，可能被误导；DELETE 输入不等于身份）。typed confirm 自身弱点是习惯化：固定词输几次即肌肉记忆，升级为**输入实体绑定值**（租户编码/appId 尾号）逼视线回到"删的是哪一个"（前端-only，M3 实施，覆盖全部 typed-confirm 弹窗）。同族候选未收录：企业 CA 删除（影响该企业认证校验）、数据源配置删除（阻断工单执行但非破坏性，未达"湮灭"门槛）——按注册表一行成本随时可扩。
- **D9 verify 全局失败频控与 TOTP 同码去重**：挑战内 ≤5 次之外，补同主体跨挑战全局失败计数（10 次/5min → 冷却 15min + 审计），防"反复建挑战摊薄暴力成本"；TOTP 校验记录凭证级最近使用码，30s 窗口内同码不重复接受（防肩窥重放）。M2 实施，参数可翻转。
- **D10 因子管理的循环依赖**：解绑因子/吊销恢复码纳入门控时——非最后一个因子的解绑用剩余因子验证；**最后一个因子的解绑被 D6 守卫直接拒绝**（无因子可验，不走验证），走管理员线下流程。恢复码不进步进 allowedMethods（登录兜底凭证，非操作凭证）。
- **D7 场景注册形态：编译期限定，不做运行期动态注册**。`SensitiveOperationType` 为 enum——场景与守卫代码/前端入口共生（新增场景 100% 伴随发版，动态注册零收益），且配置化会把"哪些操作免验证"变成可静默削弱的高危配置面（本仓 050 已有运行期安全配置失效的前车之鉴）。扩展性三出口：① 强度参数（窗口/尝试/限流/maxAge）走 Nacos 配置运行期可调；② 多模块贡献场景走框架 SPI——Bean 贡献 `SensitiveOperationDescriptor`，启动期装配+校验+fail-closed；③ Tier 运行期覆盖（M1/M2 不做）：若做仅允许调高、变更出箱审计、代码默认值兜底。原则：**"哪些操作敏感"是代码契约，"多严格"是策略参数，"加场景"是 SPI——不混成一张动态表。**

## 10. 风险

| 风险 | 缓解 |
|---|---|
| 挑战端点被刷（任意登录管理员可创建） | 限流 + 审计 + 挑战仅 5min 生命周期；创建不泄露任何因子信息 |
| 管理员普遍未绑因子导致上线后受阻 | 挑战失败引导绑定；可先统计 `verification-credentials` ACTIVE 覆盖率再排期 |
| Redis 故障放大（挑战+证据同依赖） | fail-closed 语义明确写入契约；Redis 已是会话/证据既有依赖，不新增单点 |
| 21 场景接入遗漏执行端点 | 注册表驱动 + ArchUnit 规则：标注 `@SensitiveOperationGuarded(type=...)` 的 Controller 方法必须存在守卫调用，CI 断言注册表与前端常量一致 |
| 前端入口遗漏（多入口/深层 pageconfig） | 服务端守卫是**安全闭环的充分条件**：入口遗漏只产生 403 或 audit-only 告警，不破坏安全；灰度期告警即暴露遗漏，前端接入仅体验闭环 |

## 11. 附：盘点中确认的既有缺陷（本方案外，建议单独立项）

1. `WorkOrderServiceImpl.executeSQLById` 不校验 `WorkOrderExecuteDTO.mfaToken`（M1 顺带修复）。
2. 客户端密钥轮换后 RETIRING 行无自动失效，`expires_at IS NULL` 时旧密钥永久可用（M3 宽限期修复）。
3. `ApplicationClientSecret.vue` 将"轮换密钥"置于页面唯一 primary 按钮位，弹窗无影响面提示（M3 UI 降权）。

---

## 12. 边界复审（2026-10-31 自审）

| # | 边界 | 处置 |
|---|---|---|
| B1 | 跨仓同步：后端守卫先上而前端未接 → 操作直接 403 | §8 audit-only 灰度，告警清零再 enforce |
| B2 | 可达 ACR 不足时用户输完码才必然失败 | §4.4 创建时前置校验 ACR_UNAVAILABLE |
| B3 | hash 值归一化（日期格式/trim）导致"验证过却执行拒" | §4.2 canonicalizer + 单测锁定 |
| B4 | 因子管理门控的循环依赖（解绑最后因子无因子可验） | D10 + D6 直接拒绝走线下 |
| B5 | verify 暴力破解（反复建挑战摊薄成本）、TOTP 肩窥重放 | D9 全局失败频控 + 同码短窗去重 |
| B6 | 双实例并发创建挑战竞态（作旧+建新非原子） | §4.5 Redis Lua 原子化 |
| B7 | 挑战窗口内切换租户/登出导致身份错位 | §4.5 上下文变更作废 |
| B8 | SMS 通道故障/欠费 | §4.5 创建失败 fail-closed |
| B9 | pageconfig 驱动的删除入口接入成本高于"每场景 10 行" | 修正估算：pageconfig 动作管线需 before-submit 扩展点，M2 单列工作量 |
| B10 | "廉价校验前置"在 service 深处的校验（如 `requireConfidentialApplication`） | 逐场景前移公共校验；无法前移的接受"消费后失败=重新验证"并记录 |
| B11 | 步进证据不豁免权限（证据≠授权） | §4.3 契约注明两层独立 |
| B12 | 部署顺序：现状挑战端点本就 404，M1 只修不破；前后端任意先行均安全 | 事实记录 |
| B13 | `authenticatedAt` 语义（token 滚动刷新 vs 首登）决定 maxAuthenticationAge 实际效果 | M1 验收确认项 |
| B14 | 前端入口遗漏不破坏安全：服务端守卫是安全闭环的充分条件，前端接入仅体验闭环 | 风险表补充 |
| B15 | 实施注意项：MFA 弹窗与确认弹窗 z-index 叠加、文案 i18n、前端 MfaVerifyModal 的 email 分支为死代码（allowedMethods 不含 EMAIL）按挑战响应 methods 渲染 | M2 验收含 |

**结论**：B1–B5 为必须改设计的真遗漏（已落入正文 §4.2/§4.4/§4.5/§8/D9/D10）；B6–B15 为已明确接受的边界与实施注意项。未发现推翻三段闭环架构本身的边界。

---

## 13. M1 实施记录（2026-10-31，已验收）

### 13.1 实现落位（与设计的偏差均已注明）

| 组件 | 位置 | 说明 |
| --- | --- | --- |
| 场景注册表 | `iam/authorization/application/sensitive/SensitiveOperationType` | M1 仅 `SQL_WORK_ORDER_EXECUTE`（tier/hashParams/summaryTemplate） |
| 参数归一 + 哈希 | 同包 `SensitiveOperationParamCanonicalizer` / `SensitiveOperationHashCalculator` | canonicalizer 单测锁定黄金向量（B3） |
| 挑战存储 | `infrastructure/repository/RedisSensitiveOperationChallengeStore` | 键 `spark_authorization:sensitive-op:challenge:{workTenant}:{subject}:{challengeId}`；Lua 原子"作旧+建新"（B6）、尝试计数超限作废、创建限流 INCR+PEXPIRE、主体级索引 |
| 证据追踪 | `RedisSensitiveOperationEvidenceIndex`（端口 `SensitiveOperationEvidenceTracker`） | 主体级未消费证据索引（B7 作废用）+ 引用维度状态标记 `MINTED:<hash>` / `CONSUMED:<hash>`，守卫据此区分 EVIDENCE_MISSING / EVIDENCE_CONSUMED / HASH_MISMATCH（§7 三类原因可区分，实现补充设计） |
| 策略改造 | `ApolloSensitiveOperationPolicy` | 注册表 tier 驱动，MFA 级 + TOTP/SMS_OTP/WEBAUTHN∩registry，maxAuthenticationAge=12h，方法不可达剔除而非抛异常 |
| 因子服务 | `SensitiveOperationFactorService` | 复用登录侧同源内核（TOTP findActive+decrypt+verify、SMS 通道/验证码存储与登录共享键空间=统一频控 §4.8）；知识因子解析见 13.2 |
| 挑战/验证端点 | `SensitiveOperationController`（`/admin/sensitive-operation/challenges[/{id}/verify]`） | 错误码 `SensitiveOperationErrorCode`（8 个，含实现补充的 INVALID_REQUEST/SMS_UNAVAILABLE）+ `GlobalExceptionHandler` 按码映射 400/403/410/429/503 |
| 守卫门面 | `SensitiveOperationGuard` 实现 `administration/shared/application/port/SensitiveOperationGuardPort` | 管理面控制器只依赖端口（无 iam import，不增 StageOne 债）；T3 顺序=廉价校验→consume→副作用 |
| 审计 | `SensitiveOperationAuditPublisher` | 四类事件 + reason_code；属性映射：POLICY_EVENT=场景名、TARGET_CLIENT_REFERENCE=操作引用、POLICY_ID=策略版本（框架 IamAuditAttribute schema 内，不扩字段） |
| 工单接入 | `WorkOrderController.executeSQLById` + `WorkOrderService.prepareExecution/executePrepared` | 廉价校验前移（B10）；`WorkOrderExecuteDTO.mfaToken` 已删除 |
| 上下文作废（B7） | `/internal/sensitive-operation/context-invalidations`（服务凭据）+ BFF `SensitiveOperationInvalidationClient` 钩子 | 挂 `TenantSwitchApplicationService.changeTenant` 与 `BffSessionApplicationService.clearSession`；尽力而为，失败由 TTL 兜底；两侧 service-token 经环境注入（bootstrap.yml 默认模板已配） |
| 前端 | `api/sensitive-operation.ts`（场景常量+两 API，skipHandler+throwStandardError）、`useMfaAction` v2（六态状态机）、`MfaVerifyModal` v2（摘要上屏/methods 渲染无 email 死代码/60s 重发/倒计时/分段输码/内嵌绑定）、`ExecuteSQLModal` 对齐 | i18n 双语言 `mfa.*` 38 键（B15） |

### 13.2 关键实施结论（B13/B10 与设计澄清）

- **B13 结论（已确认并落地）**：`identity.authenticatedAt()` = **首次认证时刻**，refresh 流程显式保留（`IdentityResolver` 重建身份但保留原值）——`maxAuthenticationAge=12h` 的真实语义是"距初次登录 12h"，token 刷新不重置。副作用：刷新后 claims 由 DB 重载，登录期 stamp 的 amr/acr 丢失。因此**知识因子证据不依赖 claims.amr 存在与否**：amr 存在且不含 `pwd` → fail-closed（ACR_UNAVAILABLE）；amr 缺失（刷新重载）→ 按"BFF 密码登录建立的会话"处理（管理台登录仅密码通道，部署假设写入 `SensitiveOperationFactorService` javadoc，接入非密码登录通道时必须重新评审）。
- **知识因子与持有因子的组合（§4.4 落地澄清）**：ACR `mfa` 要求 2 个不同类别；步进证据 = 会话知识因子（`PASSWORD`/KNOWLEDGE，verifiedAt=authenticatedAt，受 maxAuthenticationAge 约束）+ 挑战新产持有因子（TOTP/SMS_OTP/POSSESSION，verifiedAt=当下）。会话过旧在创建时前置拒绝（B2）。
- **租户绑定（§4.5 落地澄清）**：挑战键绑定**工作租户**（切租户后 find 落空=天然失效）；确认与证据绑定**主体归属租户**（框架 `assertIdentity` 要求）；守卫消费按归属租户复核，工作租户数据隔离由业务查询租户行裁剪兜底。
- **B10 结论**：SQL 工单场景廉价校验全部前移至 `prepareExecution`（存在性/状态/数据源配置），证据消费后仅剩纯副作用；首个场景无需接受"消费后失败"。实测一次"消费后业务失败"（演练数据 SQL 语法错）→ EXECUTED(FAILURE) 审计 + 重新发起需再次验证，语义符合 T3。
- **自适应策略默认值（实现修正）**：`ApolloSensitiveOperationConfiguration` 原默认委托 `request -> null`（fail-closed=DENY）会使确认闭环在无宿主风控部署时必然失败。修正为"无风控 bean 时放行步进确认（强度由挑战因子保证），宿主装配风控后其决策优先；异常/缺决策仍由 fail-closed 包装器收敛为拒绝"。
- **验证请求携带可选 `method`**（TOTP/SMS 码同为 6 位无法二义）：挑战响应的 defaultMethod / methods 驱动前端；方法切换经 challenges 接口重入（新挑战+SMS 发码），60s 冷却由短信键 TTL 服务端强制。

### 13.3 验收证据

- **单测/集成测试全绿**：canonicalizer 黄金向量（B3）、挑战服务拒绝路径、守卫三态区分、HTTP 错误契约（400/403/410/429 + errorCode 信封 + remainingAttempts）、`ApolloSensitiveOperationClosureTest` 扩展、authorization-server 全量 2100+ 用例通过；`SensitiveOperationRedisLocalE2ETest`（环境变量门控，真实 Redis db4）覆盖 Happy Path + 五条拒绝路径 + T1/T2/T4 重复触发 + B7 作废 + audit-only 放行与 AUDIT_ONLY 审计。
- **本地真机演练（local profile + enforce=true + 真实 Redis/MySQL/Nacos + Vite dev server）**：
  - Happy Path 全链路含内嵌绑定路径：登录 → 建单 → 执行确认 → 挑战 → 403 FACTOR_REQUIRED → 弹窗内嵌快速绑定 TOTP（不跳页）→ 自动回输码态 → 输码 → 验证成功静默执行 → 工单「执行成功」+ 列表自动刷新；重跑第二单走输码态（无需再绑定）。
  - 直打 API 无证据：`POST /bff/admin/work-order/executeSQLById` → `403 {"errorCode":"SENSITIVE_OPERATION_REQUIRED"}`，工单保持待执行（廉价校验过、守卫拒、零副作用）；无 CSRF 头请求被 BFF 以 `csrf_forbidden` 拒绝。
  - 审计出箱实测六类：CHALLENGE_CREATED / VERIFIED / EXECUTED(SUCCESS) / EXECUTED(FAILURE，业务失败) / REJECTED(FACTOR_REQUIRED×2) / REJECTED(EVIDENCE_MISSING)。
  - mfaToken 死字段确认消失（执行请求体仅 id/executorName）。
- **架构守卫全绿**：routes/configuration/layer/runtime 基线已同步登记（runtime.tsv +6 条 iam→administration 边均带移除条件；layer +2 条工单准备快照边；StageOne 基线 17 不变——守卫端口化到 `administration/shared/application/port` 后管理面控制器零 iam 引用）。

---

## 14. M2 实施记录（2026-10-31）

### 14.1 P0 全量接入落位

- **注册表**：21 场景全部登记（§4.1 枚举原样落地；privateJwk/password 等执行载荷不进 hash；DRIFT 的 categories 以排序逗号串参与哈希）。
- **执行端点守卫（20 个，全部经 `@SensitiveOperationGuarded` 声明 + ArchUnit 门禁强制守卫调用）**：
  - ApplicationClientSecretController generate/rotate/revoke
  - IamSignKeyController publish/activate/retire/revoke
  - UserController deleteById/deletePhysicalById/resetPassword
  - TenantInfoController deleteById/bootstrapTenant
  - ApplicationController.deleteById（先查应用以 appId 作引用，051 §6 既定）
  - EnterpriseController.deleteById
  - OssStorageManagementController.deleteOssStorageConfig
  - DataProtectionAdminController switchMode/createTask
  - PlatformFlowAdministrationController publishDraft/retireVersion
  - ClientConfigDriftController.apply
- **B10 廉价校验前移的逐场景记录**：
  - 已前移（存在性经既有 getById 在守卫前确认）：USER_DELETE / USER_PHYSICAL_DELETE / USER_PASSWORD_RESET / TENANT_DELETE / APPLICATION_DELETE（含 appId 引用回查）/ ENTERPRISE_DELETE / OSS_STORAGE_CONFIG_DELETE
  - 已前移（参数级）：CLIENT_SECRET_GENERATE/ROTATE（appId 由 @Validated 保证）、SIGNING_KEY_PUBLISH（keyId/reasonCode，新建型无实体校验）、DATA_PROTECTION_MODE_SWITCH（expectedVersion）/TASK_CREATE（operationType/reasonCode）、PLATFORM_FLOW_PUBLISH/RETIRE（id/flowKey/version）、CLIENT_CONFIG_DRIFT_APPLY（fingerprint）、TENANT_BOOTSTRAP（name）
  - **接受"消费后失败=重新验证"**（深校验留服务内，逐场景记录）：CLIENT_SECRET 三操作（requireConfidentialApplication）、SIGNING_KEY_ACTIVATE/RETIRE/REVOKE（状态机+版本）、TENANT_BOOTSTRAP（租户唯一性）、ENTERPRISE_DELETE（数据保护清理失败）、OSS_STORAGE_CONFIG_DELETE（版本冲突/被引用）、DATA_PROTECTION_MODE_SWITCH（仅 master 租户）、PLATFORM_FLOW_PUBLISH（DRAFT-only/lockVersion）、PLATFORM_FLOW_RETIRE（当前发布版本禁退役）、CLIENT_CONFIG_DRIFT_APPLY（指纹一致性）
- **前端接入（12 个文件、14 个入口，全部保留意图确认层 + MFA 身份层）**：ApplicationClientSecret（签发/轮换/吊销）、signing-key（发布/激活/吊销）、user-management（逻辑/物理删除）、UserResetPassword、DeleteConfirmModal（租户删除，保留 typed confirm DELETE）、TenantCreateModal（bootstrap）、application-list / enterprise-list（pageconfig 列表删除——两页动作执行点均在页面手写 deleteData，无组件库改动即达成 B9 扩展）、oss-storage（配置删除）、data-protection（任务创建/模式切换）、platform-flow（发布/退役）、config-drift（一键修复）；runWithMfa 返回 undefined（取消）统一短路成功分支。
- **CI 一致性**：spark-user-web 新增 `scripts/check-sensitive-operation-scenes.mjs` 并挂入 `lint:check`——断言前端 SENSITIVE_OPERATION_SCENES 与后端 SensitiveOperationType 枚举 21 项一一对应。
- **D9 安全增强**：主体级全局失败频控（10 次/5min → 冷却 15min + 审计 RATE_LIMITED_COOLDOWN）；TOTP 凭证级最近使用码护栏（30s 窗口同码不重复接受，Redis SETNX）。
- **D6 最后一个因子守卫**：`VerificationCredentialManagementService.disable` 拒绝使步进可达因子（TOTP/SMS_OTP/WEBAUTHN，Passkey 凭证计入）归零的解绑；恢复码不计（D10）；**简化说明**：守卫对所有用户生效而非仅"持 P0 权限角色"（运行时判定 P0 角色需要跨域权限查询，成本高于收益；对普通用户同样阻止解绑最后一个因子是更严格且安全的一致默认，管理员线下流程不变）。

---

## 15. M3 实施记录（2026-10-31）

- **Passkey（WebAuthn）步进仪式（D1 兑现）**：挑战/验证链路支持 WEBAUTHN——`SensitiveOperationFactorService` 复用框架 `WebAuthnVerificationMethodHandler`（合成 `VerificationRequest`，interactionId=`sensitive-op:{challengeId}`）：create 时方法含 WEBAUTHN 即签发断言选项（挑战响应新增 `webauthnOptions`，仪式配置缺失软降级剔除该方法）；verify 携 `method=WEBAUTHN` + `webauthnAssertion`（id/rawId/clientDataJSON/authenticatorData/signature/userHandle）走完整仪式校验，产出 POSSESSION+INHERENCE 强因子证据。**Tier-1 requiredAcr 升 mfa-strong（策略表同步更新）**；创建时强因子可达性前置校验（B2）：无 Passkey 绑定即 ACR_UNAVAILABLE，不让用户输完码才失败。
- **客户端密钥 RETIRING 宽限期（§11 缺陷 2）**：`retireActiveByAppId(appId, graceDeadline)`——RETIRING 行 `expires_at = CASE WHEN NULL THEN now+24h WHEN 原值更晚 THEN 原值 ELSE now+24h`（CASE WHEN 写法 MySQL/PostgreSQL/KingbaseES/H2 通用），消除 `expires_at IS NULL` 永生行；协议可用性查询（status IN ACTIVE/RETIRING AND expires_at>now）天然使旧密钥 24h 后失效。轮换测试断言宽限截止=now+24h。
- **typed confirm 实体化（D8）**：租户删除弹窗从固定词 DELETE 升级为输入实体绑定值（租户编码）；全仓仅此一处 typed-confirm 弹窗（已 grep 确认）。
- **轮换按钮降权（§11 缺陷 3）**：`ApplicationClientSecret.vue` 轮换按钮 primary→default（生成新密钥保持 primary）、弹窗增加影响面告警（旧密钥 24h 宽限 + 接入方切换窗口）与「吊销新密钥即回滚」提示、确认文案改「确认轮换」。
- **③-e 裁决落地**：D5 审计日志删除端点**直接下线**——移除 `LoginLogController` delete/deleteByIds、`FlowResolutionAuditController` delete 及对应 Service 方法与前端入口（api 函数、pageconfig 删除按钮、页面 handler）；审计日志只增不改不删，抹痕通道关闭。**`MyLoginLogController`（个人自服务登录日志）不在裁决范围，保留现状**。D10/P2（解绑因子步进门控）按裁决后置评估，D6 已守住最后因子。
- 验收：后端全量回归 + 真实 Redis E2E（mfa-strong 链路：知识因子+WEBAUTHN 强因子 → urn:spark-iam:acr:mfa-strong 断言）全绿；前端 vue-tsc/eslint/构建/场景一致性 21↔21 全绿；routes.tsv 基线同步（两行 delete 后缀移除）。
### 14.2 M2 验收证据

- `SensitiveOperationP0GuardCoverageTest`：真实守卫链（enforce=on、证据恒缺）驱动全部 20 端点 → 一律 SENSITIVE_OPERATION_REQUIRED；存在性校验先于守卫的用户删除场景单独断言（T3）。
- `SensitiveOperationGuardArchTest`：@SensitiveOperationGuarded 方法必须调用守卫端口 + 注解场景名必须是注册表已登记枚举。
- 前端：vue-tsc 0 错误、eslint 0 error、生产构建通过、`check:sensitive-operation-scenes` 21↔21 通过。
- 后端全量回归（含真实 Redis E2E）通过。

---

## 16. 代码评审修复记录（2026-10-31，051 全量评审后集中修复）

三路并行代码评审（20 端点守卫落位 / 前端接入 / 治理四块）+ 核心链路逐文件深读，全部 P0/P1 经二次实证后集中修复。按严重度归档：

### 16.1 P0（发布阻断）

1. **`DELETE /admin/user/deleteByIds` 绕过端点下线**（D5 先例：直接下线而非门控）：批量逻辑删用户与 USER_DELETE 同语义，无注解无守卫无存在性校验、前端无调用、Dubbo 未暴露——`UserController.deleteBatchByIds`、`UserService(Impl).deleteBatchByIds` 全链删除，routes.tsv 同步。T5「不为减负新造批量端点」对存量端点同样适用。
2. **`/admin/user/forgotPassword` 验证码死字段收口**：`ForgotPasswordDTO.verificationCode` 从未被校验（知道手机号即可改任意用户密码，绕短信验证也绕 USER_PASSWORD_RESET 守卫；属 051 前存量缺陷）。因 Dubbo/`/internal` 面向外部消费方需保契约，修复落在服务层——`UserServiceImpl.forgotPassword` 接入 `smsCodeService.checkVerificationCode(..., FORGOT_PASSWORD)`，HTTP/internal/Dubbo 三面同时 fail-closed。FORGOT_PASSWORD 模板已注册但全仓无发送路径，收口后该端点在补发送端点前不可用（方向正确）。
3. **前端取消伪报成功 ×2**：TenantCreateModal（取消 MFA 后仍报「租户初始化成功」+关向导）、oss-storage（取消后报「删除成功」）——补 `=== undefined` 短路，落实 §14.1「runWithMfa 返回 undefined 统一短路成功分支」验收项。
4. **M3 Passkey 步进端到端断链三断点同修**：① 后端 `SensitiveOperationVerifyDTO` 对 code 的无条件 `@NotBlank+@Pattern(6位)` 移除，校验下沉服务层按方法判定（WEBAUTHN 以 webauthnAssertion 替代 code）——此前 Passkey 验证请求在 HTTP 层即 400，M3 E2E 走服务层直调未暴露；② 13 个视图补 `@webauthn-verify` 监听（此前 Passkey 按钮零监听者）；③ 前端 `handleMethodChange` 补 WEBAUTHN 透传（此前永远回弹 TOTP）。

### 16.2 P1

5. **CLIENT_SECRET_GENERATE 守卫补 expiresAt**：枚举 hashParams 含 `expiresAt` 而守卫只传 appId——设置到期时间的签发验证成功后必 HASH_MISMATCH（rotate 同场景已正确，属遗漏）。
6. **D6 Passkey 状态语义修复**：`PasskeyCredentialRepository` 新增 `findActiveByUser`（仅 ACTIVE），守卫与 `SensitiveOperationFactorService.hasPasskey` 双双改用——DISABLED/REVOKED Passkey 不再被误计为可达因子（原缺陷可「先停 Passkey（无守卫）再停 TOTP（守卫误放行）」顺序归零）；`PasskeyManagementService.disable` 补最后因子守卫（与 revoke 同等：无 TOTP/SMS/恢复码/其它生效 Passkey 兜底即拒绝）。
7. **D6 并发后置复核**：`disable` 前置守卫为 check-then-act，并发停用最后两因子可双双通过；停用成功后复核剩余可达因子，归零即抛出（事务内回滚），仅步进因子承担该语义（恢复码停用不受影响）。
8. **EXECUTED 审计 19 端点闭环**：`reportExecution` 此前全仓唯一调用方是 WorkOrderController——守卫端口新增 `executeAndReport(ticket, action)` 默认方法（成功/异常补 EXECUTED(true/false)），19 个 M2 端点统一包裹，§4.6 四类事件对所有 P0 场景成立。
9. **B7 默认部署生效**：BFF 侧 `sensitive-operation-invalidation` 此前缺省关闭且无任何 yml 配置（挂钩点对 null 客户端静默 return）——bootstrap.yml 补默认装配（同 JVM loopback:8701，与 AS 侧同一 env 开关联动、同 token），两挂钩点空客户端改为显式 WARN 留痕。

### 16.3 P2（加固与清理）

10. **门禁收口**：`WorkOrderController.executeSQLById` 补 `@SensitiveOperationGuarded`（M1 首场景此前游离于 ArchUnit/覆盖率门禁外）；`SensitiveOperationGuardArchTest` 增反向规则（注册表每场景必须有 ≥1 标注端点）；覆盖率测试「存在性先于守卫」断言改按消息区分（原 `RuntimeException` 与守卫异常不具区分度）。
11. **入参上限**：挑战 DTO `operationReference/@Size(256)`、`params/@Size(32)`、verify DTO `webauthnAssertion/@Size(64KB)`；`renderSummary` 落实 120 字符截断（原 javadoc 声称截断未实现）；WebAuthn 断言解析共享静态 ObjectMapper（原逐请求 new）。
12. **D9 第 5 次失败计入全局计数**：超限短路前先 `recordGlobalFailure`（原顺序漏计一轮，冷却晚到）。
13. **创建限流前移 + 主体键**：限流先于可达性校验（无因子主体的无限拒绝请求不再向审计出箱灌 REJECTED）；配额键去掉工作租户维度（切租户不再重置配额，与 D9 冷却的主体口径一致）。
14. **消费脚本清理活跃索引**：`consume` Lua 补 `DEL` 活跃索引键（原 KEYS[2] 传入未用，消费后残留指针）。
15. **enforce-only 死代码清扫**：`SensitiveOperationExecutionTicket.auditOnlyMissingEvidence` 字段、`AuditPublisher` 的 auditOnly 参数与 AUDIT_ONLY 决策路径、Guard/GuardTest 过期 javadoc 全部移除（POLICY_DECISION 属性保留承载 VERIFIED 的 achievedAcr）。
16. **③-e 清理欠账**：`LoginLogService(Impl)` 的 deleteById/deleteBatchByIds 死方法按计划移除；`login-log.json` 死删除按钮移除。save/update 端点保留（不在裁决范围），「只增不改不删」表述以本记录修正。
17. **存量 RETIRING+NULL 永生行**：可用性查询保留 `expires_at IS NULL`（无到期 ACTIVE 密钥所必需），回填 SQL 落发布核对单附录 B（MySQL/KingbaseES 双方言）。
18. **前端 i18n/文案**：补 `mfa.businessFailed`（原引用缺失键）、`mfa.methodWebauthn`、`mfa.webauthnVerify`（原硬编码中文）、`mfa.webauthnFailed`、`mfa.webauthnMethodTip`；`acrUnavailable` 文案改写（「请重新登录」对无 Passkey 用户无效且误导）；`handleWebAuthnVerify` 补 catch（用户取消仪式静默，其余错误入 errorText）。
19. **CI 脚本 fail-closed**：`check-sensitive-operation-scenes.mjs` 后端仓缺失分支从 `exit(0)` 改 `exit(1)`。

### 16.4 评审确认非缺陷（记录备查）

- 框架证据键=前缀+digest(operationReference)（无 subject/type 维度）：跨主体消费互烧未消费证据存在，但方向纯 fail-closed（不放大权限），属框架既有语义（051 非目标：不改框架件）。
- 证据状态标记 TTL(10min) > 证据 TTL(5min)：过期证据报 EVIDENCE_CONSUMED 而非 MISSING——前端文案「已执行或已失效」已覆盖两义。
- SMS 验证码即焚经共享键存储 Lua compare-and-del 实现（§13.1「存挑战内」的设计偏差已在 M1 记录，实现优于设计：与登录侧统一频控）。
- 租户级 `TenantFlowAdministrationController.publishDraft`、`deleteDraft`、数据保护 pause/resume/cancel 未入注册表——不在 P0 语义范围，留注册表扩展评审。
