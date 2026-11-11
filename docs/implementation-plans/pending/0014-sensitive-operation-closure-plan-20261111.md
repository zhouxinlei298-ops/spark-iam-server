# 0014 敏感操作 MFA 闭环收敛方案（知识因子再验证 + 总开关完整化）

> 状态：**设计稿待评审，未实施**（pending/0014；开工时移回主目录按当时最大编号重编）。本文档是 051 敏感操作 MFA 的闭环收敛计划，修订 051 的部分裁决（B2 死路、开关半残语义）。
> 事发背景：2026-11-11 开发环境管理员删除应用被「当前登录会话无法满足该操作的验证强度要求，请重新登录后再试」拦截；
> 关闭敏感 MFA 后拦截依旧。本地（`apollo_local_iam`）审计表 `ACR_UNAVAILABLE` 历史为 0，但语义缺口在所有环境存在。

## 1. 背景与实证

051 的挑战链在四个分支抛 `SENSITIVE_OPERATION_ACR_UNAVAILABLE`（`SensitiveOperationChallengeService`）：

| 分支 | 位置 | 条件 | 本方案处置 |
| --- | --- | --- | --- |
| A | `createChallenge` L191-197 | 知识因子缺失（amr 无 `pwd`）或会话过旧（>12h） | **改造为挑战内密码再验证步（§3）** |
| B | `createChallenge` L156-163 | 策略评估无可达方法（如 Tier-1 无 WEBAUTHN 注册） | 保留 fail-closed（部署缺陷，输码也必然失败） |
| C | `createChallenge` L218-228 | Tier-1 `beginWebAuthn` 仪式栈缺失 | 保留 fail-closed（同上） |
| D | `verifyChallenge` L389-400 | 持有因子验证成功但 `confirm` 失败 | 保留 fail-closed（最后防线） |

分支 A 的死路是结构性的：`SensitiveOperationFactorService.knowledgeEvidence`（L324-349）要求会话 amr 含 `pwd`，
而 amr 写入点（`AuthenticationEvidenceFactory`）实测为——密码登录 `["pwd"]`、社交登录 `["social"]`、Passkey 登录
`["webauthn","phr"]`。**凡非密码方式建立的会话，敏感操作必死，且「重新登录」救不了**（重登仍是非密码会话）。
开发环境经统一登录 SSO 静默换码进入管理台正是这种会话。挑战链只发持有因子挑战（TOTP/SMS/Passkey），
从不给「重新输入密码」的路径——知识因子没有补验入口，这就是闭环缺口。

总开关同样不闭环：`spark-iam.sensitive-operation.enabled=false` 只被执行端守卫
（`SensitiveOperationGuard` L91-95，`@Value` 构造期注入）消费——挑战链路完全无视该开关：
前端照样创建挑战、照样被 ACR/FACTOR 拦截，**根本走不到被豁免的执行端**。关闭了等于没关。

## 2. 目标与非目标

**目标**

- G1（知识步）：非密码会话、会话过旧不再死拒——挑战内先「密码再验证」，再走持有因子验证；删应用等 Tier-1/Tier-2 操作在任何合法会话下都有可完成的路径。
- G2（总开关）：`enabled=false` 语义升级为全链路关闭：挑战创建/验证直接返回 `SENSITIVE_OPERATION_DISABLED`，前端捕获后跳过弹窗直接执行；执行端豁免行为不变。
- G3（新鲜度）：12h 硬上限（D2）语义保留，但会话过旧由密码再验证重置新鲜度锚点，不再是死路。

**非目标**

- 不做租户级/场景级策略开关（仍是平台级单开关）。
- 不做 WebAuthn 缺装配的自动降级（分支 B/C 维持 fail-closed；那属于部署缺陷，降级会静默降低 ACR）。
- 不动 FACTOR_REQUIRED 绑定流（无持有因子仍先引导绑定）。
- 不收紧「amr 缺失按密码会话放行」假设（B13 残余风险，见 §9 威胁模型与裁决点 D3）。
- 不改 `MAX_AUTHENTICATION_AGE=12h`（仍硬编码；如需配置化另行立项）。

## 3. 设计一：挑战内密码再验证（知识步）

### 3.1 数据模型与生命周期

`SensitiveOperationChallenge` 增两个可空字段：

| 字段 | 类型 | 语义 |
| --- | --- | --- |
| `knowledgeRequired` | boolean | 本挑战是否要求先完成密码再验证 |
| `knowledgeVerifiedAt` | Instant | 密码再验证通过时间；null=未验证 |

Redis 序列化（`RedisSensitiveOperationChallengeStore.serialize/deserialize`，手工 JsonNode）同步补两字段；
**旧挑战 JSON 缺字段按 `false/null` 反序列化**（在途挑战平滑兼容，不需要清缓存）。

### 3.2 创建判定改造

`createChallenge` 分支 A 改为：

```java
boolean knowledgeAvailable = factorService.knowledgeEvidence(identity, clientId).isPresent();
boolean sessionFresh = identity.authenticatedAt() != null && Instant.now(clock)
        .isBefore(identity.authenticatedAt().plus(requirement.maxAuthenticationAge()));
boolean knowledgeRequired = !(knowledgeAvailable && sessionFresh);
```

不再抛 `ACR_UNAVAILABLE`。持有因子交集为空仍走 FACTOR_REQUIRED（绑定流先行，绑定成功重建挑战时重新计算）。

### 3.3 知识验证端点

新增 `POST /admin/sensitive-operation/challenges/{challengeId}/knowledge`（`SensitiveOperationController`）：

- 请求 DTO：`SensitiveOperationKnowledgeDTO { @NotBlank String password }`；响应 VO：`{ knowledgeVerified: true }`。
- 前置条件：挑战存在、未过期、`knowledgeRequired=true` 且 `knowledgeVerifiedAt==null`；不满足返回
  `SENSITIVE_OPERATION_INVALID_REQUEST`（已验过重复验也按此拒绝——一次性语义）。
- 总开关关闭时返回 `SENSITIVE_OPERATION_DISABLED`（与挑战创建一致，§4）。
- 密码错误：新错误码 `SENSITIVE_OPERATION_KNOWLEDGE_INVALID(400)`，`result.remainingAttempts` 与 CODE_INVALID 同构；
  第 5 次（`MAX_ATTEMPTS`）错误挑战整体作废（410 `CHALLENGE_EXPIRED`），并出 REJECTED 审计
  reason=`KNOWLEDGE_MAX_ATTEMPTS`（对齐 `CODE_INVALID_MAX_ATTEMPTS` 风格）；单次错密不出 REJECTED 事件（对齐现状：单次码错不出事件）。
- 挑战创建限流（5 次/分钟）已在创建时消费，knowledge 步不重复限流；频控由挑战尝试计数 + D9 全局冷却兜底。
- 通过后：`knowledgeVerifiedAt = now` 原子写回（`SensitiveChallengeLifecycleStore` 新窄端口方法
  `markKnowledgeVerified(tenantId, subject, challengeId, Instant, ttlMillis)`，Lua 保持 TTL 与存在性校验），并记入 D9 全局成功侧（无操作，沿用现状）。

### 3.4 密码校验内核与落位

新端口 `StepUpKnowledgeVerifier`（`application/port`），实现在 **principal 域适配器**
（`administration/principal/infrastructure/adapter/StepUpKnowledgeVerifierAdapter`，与
`AdministrationCredentialVerificationAuthenticator` 同域——那里已有 `UserRepository` + `PasswordUtils`）：

1. 按 subject（数字用户 id）+ 归属租户查 `sys_user`（`UserRepository` 复用/新增按 id 查询）；
2. 校验账号状态（启用、未锁定；禁用/锁定按 `KNOWLEDGE_INVALID` fail-closed，不计尝试次数——状态问题重试无意义）；
3. `PasswordUtils` BCrypt 匹配（与登录同源算法）。

落位由架构门禁约束：authorization 域应用服务不得直接依赖 principal 域仓储，必须走端口（与 11-04
`EnterpriseUserLookup` 消循环同一手法）。

**不复用 `CredentialAttemptProtectionPort`（登录侧账户锁定不联动）**：防「偷会话者故意错密锁号」的跨向量 DoS；
暴力成本已由挑战 5 次上限 + D9 全局冷却（10 次失败/5 分钟 → 冷却 15 分钟）封顶。裁决点 D2 可翻转。

### 3.5 验证与确认链改造

`verifyChallenge` 确认阶段：

- `knowledgeRequired=true` 的挑战：知识证据改用 `FactorEvidence(PASSWORD, KNOWLEDGE, verifiedAt=knowledgeVerifiedAt)`；
  `knowledgeVerifiedAt==null` 时直接返回新错误码 `SENSITIVE_OPERATION_KNOWLEDGE_REQUIRED(403)`（message：
  "knowledge verification is required before factor verification"）——旧前端 fallback 也能读到可读 message（§8 发布顺序）。
- `knowledgeRequired=false` 的挑战：维持现状（会话知识证据，amr 含 `pwd` 或缺失放行）。
- `requirement.allowedMethods()` 不含 `PASSWORD`，框架 `trustedMethods` 会把知识证据从 amr 集合过滤——与现状一致（amr 只含持有方法），无契约变化。

### 3.6 交互时序

知识步在持有因子验证之前完成。SMS 默认方法时验证码在挑战创建时已发出（5 分钟窗口）；用户先输密码再输码，
窗口内足够；WebAuthn 断言选项同样在创建时签发，先密码后仪式不受影响。

## 4. 设计二：总开关完整化

### 4.1 配置模型

新 `SensitiveOperationEnforcementProperties`
（`@ConfigurationProperties("spark-iam.sensitive-operation")`，落位 `infrastructure/config`，绑定测试覆盖真实配置源）：

```yaml
spark-iam:
  sensitive-operation:
    enabled: true   # 默认 fail-closed；Nacos 发布热重绑（ConfigurationPropertiesRebinder，先例 BffProperties）
```

`SensitiveOperationGuard` 从 `@Value` 构造参数改为注入该 properties（行为不变，获得热重绑能力）；
`SensitiveOperationChallengeService` 同样注入。

### 4.2 关闭语义（`enabled=false`）

| 链路点 | 行为 |
| --- | --- |
| `createChallenge` | 最前置检查，返回 `SENSITIVE_OPERATION_DISABLED(403)`；不出 REJECTED 审计、不计创建限流（裁决点 D1） |
| `verifyChallenge` / knowledge 端点 | 同样返回 `SENSITIVE_OPERATION_DISABLED`（存量在途挑战一并短路，杜绝「关开关瞬间旧挑战 mint 证据」） |
| `requireExecutionPermission` | 维持现状：跳过证据消费直接放行（既有行为） |
| 前端 | `openChallenge` 捕获 DISABLED → 直接 `executeAction()`，弹窗全程不出现 |

竞态窗口（验证期间开关被打开）：前端执行动作收到 403 `SENSITIVE_OPERATION_REQUIRED` → 既有 conflict 分支承接
（「验证已失效」文案 + `onConflict` 刷新），零新增状态。

新错误码 `SENSITIVE_OPERATION_DISABLED(403)` 登记进 `SensitiveOperationErrorCode` 与宿主错误目录；
管理面错误码描述符按现行惯例不带单一 httpStatus 字段（错误目录登记与 `GlobalExceptionHandler` 映射同步）。

## 5. 设计三：框架新鲜度锚点（spark-iam 仓，最小变更）

`SensitiveOperationConfirmationService.confirm` 的新鲜度判定从「仅 `identity.authenticatedAt`」改为：

```java
// 知识因子证据可刷新会话新鲜度锚点（step-up 密码再验证语义）；
// 无新鲜知识证据时回退会话认证时间，既有链路行为不变。
Instant anchor = knowledge evidence 的最大 verifiedAt（≤ now）；
if (anchor == null) anchor = identity.authenticatedAt();
if (anchor == null || anchor.plus(requirement.maxAuthenticationAge()).isBefore(now)) throw ...("authentication is too old");
```

- 向后兼容：既有链路的知识证据 `verifiedAt = authenticatedAt`，锚点等值，全部既有测试不动。
- ACR 满足策略（`AcrLevel.satisfiedBy`：MFA=知识+持有双类目、MFA_STRONG 另加 strong）**不动**。
- 框架侧补两条单测：①过旧会话 + 新知识证据通过；②无知识证据的过旧会话仍拒绝。
- 版本联动：`spark/spark-iam` 改动 → 本地 `mvn install` → host BOM 升级引用（构建顺序 framework → host）。

## 6. HTTP 契约汇总（变更清单）

| 项 | 变更 |
| --- | --- |
| `POST /admin/sensitive-operation/challenges` 响应 VO | 增 `knowledgeRequired: boolean`（兼容：旧前端忽略新字段） |
| `POST /admin/sensitive-operation/challenges/{id}/knowledge` | 新端点（400 KNOWLEDGE_INVALID / 403 KNOWLEDGE_REQUIRED·DISABLED / 410 CHALLENGE_EXPIRED） |
| 错误码 | 新增 `SENSITIVE_OPERATION_DISABLED(403)`、`SENSITIVE_OPERATION_KNOWLEDGE_INVALID(400)`、`SENSITIVE_OPERATION_KNOWLEDGE_REQUIRED(403)` |
| BFF | 零改动：console allowlist 是 `/admin/sensitive-operation` 前缀登记，knowledge 子路径自动覆盖 |
| 日志 | knowledge 端点 `@HttpRequestLog(request = false)`（对齐 verify 先例，密码不落日志） |

路由前缀不变（仍在 `/admin/sensitive-operation`），无需动 `SpringWebConfiguration`；Controller 基础路径测试锁定不受影响。

## 7. 前端设计（spark-user-web）

| 文件 | 变更 |
| --- | --- |
| `src/types/api.ts` | `SensitiveOperationChallenge` 增 `knowledgeRequired?: boolean` |
| `src/api/sensitive-operation.ts` | 新 `verifyKnowledge(challengeId, password)`；错误码常量增 `DISABLED`/`KNOWLEDGE_INVALID`/`KNOWLEDGE_REQUIRED` |
| `src/composables/useMfaAction.ts` | ①`MfaFlowPhase` 增 `'knowledge'`；挑战返回 `knowledgeRequired=true` 时 phase 直接置 `'knowledge'`；②新 `dispatchKnowledgeVerify`：成功 → phase `'challenging'`（方法/输码/仪式不变）；400 → 密码错误文案 + remainingAttempts；③`openChallenge` 捕获 DISABLED → 静默 `executeAction()`（弹窗不出现） |
| `src/components/MfaVerifyModal/index.vue` | `'knowledge'` 阶段模板：操作摘要 + 密码输入（`SpAInputPassword`，回车提交）+ 错误文案/剩余次数 +「为何需要密码」提示 |
| `src/locale/zh-CN.ts` / `en-US.ts` | 增 `mfa.knowledgeTip` / `mfa.passwordPlaceholder` / `mfa.passwordInvalid`（含剩余次数变体）；`mfa.acrUnavailable` 保留（分支 B/C/D 仍可达） |

门禁：`pnpm lint:check` + `vue-tsc` + `vitest`（useMfaAction 新分支用例：knowledgeRequired 流、DISABLED 直执行、错密计次）。

## 8. 实施顺序与发布

1. **M1 后端**：framework 锚点变更（含测试）→ framework 本地 install → host：配置类 + Guard 注入切换 + DISABLED 短路 + 知识步（挑战模型/存储序列化/端口/校验器/端点/审计）+ 单测；host 全量 `mvn test`（基线 2259+）绿。
2. **M2 前端**：契约类型 + API + 状态机 + 弹窗 + i18n；三门禁绿。
3. **M3 文档**：051 方案补「§18 闭环收敛（0014）」小节（分支 A 语义替换声明 + 新错误码 + 新端点）；宿主错误码目录（`ResourceBundleProtocolErrorCatalog`/管理面错误码文档）登记三个新码；本文档状态更新。
4. **发布顺序**：后端与前端同批发布。若后端先行：旧前端收到 `knowledgeRequired=true` 挑战会直接输码 → 收 `KNOWLEDGE_REQUIRED(403)` → fallback 展示可读 message（体验降级但可判读）；反向（前端先行）不成立——旧后端无 knowledge 端点，前端必须按 `knowledgeRequired` 字段缺失兼容（老后端挑战无该字段 = 不需要知识步，天然兼容）。

## 9. 威胁模型与残余风险

- **密码再验证面**：密码经 BFF HTTPS 传输（与登录同面）；`request=false` 防日志落密；挑战 5 次封顶 + D9 全局冷却防爆破；不联动登录锁定防跨向量 DoS（D2）。
- **B13 残余风险（保留，D3）**：amr 缺失（token 刷新后 claims 重载）仍按「密码会话」放行知识因子。SSO 会话若已完成一次刷新，amr 缺失会被当作密码知识。收紧方案（amr 缺失也要求密码步）会让所有管理员的常规敏感操作在每次刷新后都要输密码，UX 代价大；默认保留现状并在此记录。翻转成本：删掉 `isPasswordEstablished` 的放行分支 + 前端已天然支持 knowledge 步。
- **开关语义风险**：`enabled=false` 是显式运维豁免（与 051 ②-a enforce-only 裁决不冲突：默认值仍 fail-closed）；关闭期间敏感操作无二次验证，审计仍有 EXECUTED/REJECTED 轨迹（执行端 ticket 照发审计）。
- **旧挑战兼容**：Redis 旧 JSON 缺新字段按 false/null 反序列化；不需要清缓存、无迁移脚本。

## 10. 裁决点（默认已定，均可翻转）

| 编号 | 裁决 | 默认 | 翻转代价 |
| --- | --- | --- | --- |
| D1 | 关闭期间挑战请求的审计 | 不出 REJECTED 事件，仅 info 日志（防运维期审计灌水） | 改为一行 `auditPublisher.rejected(..., "DISABLED")` |
| D2 | 错密是否联动登录侧账户锁定 | 不联动（防跨向量 DoS） | 校验器追加 `CredentialAttemptProtectionPort` 调用 |
| D3 | amr 缺失放行假设 | 保留（刷新后不重复打扰密码） | 删放行分支，全部刷新会话走 knowledge 步 |
| D4 | DISABLED 是否短路 FACTOR_REQUIRED 绑定流 | 是（关闭=一切 step-up 交互不做） | 绑定流保持可用（无意义：绑了也验不了） |
| D5 | knowledge 端点 CSRF | `/admin/**` 写方法既有 CSRF 门禁已覆盖，不额外加 | — |

## 11. 验收标准（真机回归清单）

1. **非密码会话闭环（本次事发场景）**：经 SSO 静默换码进入管理台 → 删除应用 → 弹窗先要求输入密码 → 密码通过 → Passkey 仪式 → 执行成功；审计出 CHALLENGE_CREATED/VERIFIED/EXECUTED 三段。
2. **密码会话回归**：BFF 密码登录 → 敏感操作 → 无知识步（不要求输密码），行为与现状一致。
3. **会话过旧**：mock/等待 `authenticatedAt > 12h` → 挑战带知识步 → 密码步后完成（验证框架锚点）。
4. **错密计次**：连错 5 次 → 挑战作废（410）→ 审计 `KNOWLEDGE_MAX_ATTEMPTS`；全局 10 次失败触发 D9 冷却。
5. **总开关**：Nacos 关 `enabled=false` → 前端删应用无弹窗直接成功；开启恢复弹窗；期间旧挑战 verify 返回 DISABLED。
6. **既有链路回归**：FACTOR_REQUIRED 绑定流、Tier-1 无 WebAuthn 的 fail-closed、`skipHandler` 错误处理不回归。

## 12. 影响面盘点（已核对）

- BFF：allowlist 前缀覆盖，零改动；`BffSensitiveOperationInvalidationClient`（租户切换作废）不涉新字段。
- 架构测试：`routes.tsv` 不变；`runtime.tsv` 不涉；依赖边需为 principal 侧适配器实现 authorization 域端口补一条已校准边（框架 SPI 既有先例同形）；`ForStepUp` 源码规则不涉（知识步不新增仓储方法，仅 Redis 端口）。
- 数据库：零变更（无新表/列；知识状态在 Redis 挑战内）。
- `integrations/administration-api`：不涉（挑战契约是 HTTP 管理面，非 SDK 契约面）。
- `apollo-iam-server`（业务门面）：不涉（051 只在 spark-iam-server 管理面生效）。
