# 0013 敏感操作 MFA 闭环收敛方案（知识因子再验证 + 总开关完整化 + Redis Cluster 跨槽修复）

> 状态：**已实施（2026-11-13，本地提交未推送；原 pending/0013，实施时移回主目录重编号为 055）。里程碑：M0.5（`ef25289`）→ M0（server `30516fc` + web `8c10549`）→ M1（框架 `9b3db012` + host `3bccec9`）→ M2（web `44c5fd9`）→ M1.5（`e7fca5c`）；全量 server 2328 绿 + bff 216 绿 + 前端三门禁 258/258 绿；真集群四脚本验证通过。**本文档是 051 敏感操作 MFA 的闭环收敛计划，修订 051 的部分裁决（B2 死路、开关半残语义）。
> 事发背景：2026-11-11 开发环境管理员删除应用被「当前登录会话无法满足该操作的验证强度要求，请重新登录后再试」拦截；关闭敏感 MFA 后拦截依旧。dev 库（iam-deploy 2026-11-09 导出）另有 2026-11-07 六条同签名审计（APPLICATION_DELETE，两个目标应用各 3 条），说明 dev 自 11-07 起持续被拦；本地（`apollo_local_iam`）审计 `ACR_UNAVAILABLE` 历史为 0，语义缺口在所有环境存在。dev 事发分支归因已按
local 完成结构归因（B/C 双排除、分支 A 必然可达，§1.2），真机复现留档并入验收 1a。

## 0. 评审修订记录（2026-11-13）

| # | 修订 | 原稿 | 修订后 |
| --- | --- | --- | --- |
| R1 | 发布顺序结论反转 | 「后端与前端同批发布。若后端先行……」 | **任何里程碑禁止后端单独先行**（§8）：三环境现均 `enabled=false` 且旧前端对未知错误码 fail-closed 不执行，后端先行 = DISABLED 吞掉全部 29 场景敏感操作，比现状更差 |
| R2 | 知识步触发粒度收窄 | 挑战级布尔（创建时一次算定） | **按验证方法判定**（§3.1）：WEBAUTHN 可达且会话新鲜时免密码——单条 WEBAUTHN 证据即满足 mfa-strong，密码对 Tier-1 的 ACR 零贡献 |
| R3 | 影响面补登 | 「routes.tsv 不变」 | routes.tsv 逐端点登记，knowledge 端点必须 +1 行（§12） |
| R4 | Redis Cluster 依赖补登 | 未提及 | 新 `markKnowledgeVerified` 必须单键 CAS；既有挑战脚本 = Cluster 审计 P2 违规，且 `enabled=false` 不拦挑战链 ⇒ 生产凡过前置检查的挑战保存即 CROSSSLOT 500，P2 并非休眠（§12、§9） |
| R5 | 配置类复用 | 新建 `SensitiveOperationEnforcementProperties` | 复用既有 `SensitiveOperationProperties`（同前缀，已含 context-invalidation）加 `enabled` 字段（§4.1） |
| R6 | 安全细节补全 | D9 接线/计数预算/速率未写明 | knowledge 端点显式接 `isCoolingDown` + `recordGlobalFailure`；错密与码错共享 5 次预算；密码猜测速率量化入 §9（裁决点 D6）；EXECUTED 审计 bypass 标记（D7）；审计 reason 细分（§1.1） |
| R7 | dev 归因补证 | 「开发环境经统一登录 SSO 静默换码进入管理台正是这种会话」（推断） | 归因降级为待实测，开工前置判定步骤（§1.2、§8）；**2026-11-13 local 结构归因已完成（B/C 双排除），dev 补验后置不阻塞** |
| R8 | P2 修复设计落地 | 「重新启用前必修 P2」（仅依赖声明，无设计） | 修复设计定稿（§13，裁决点 D9）：挑战族 `{tenant:subject}` tag + SAVE 两段式 CAS + 索引集维护移 Java；M1.5 实施 |
| R9 | P1 纳入本计划 | BFF `REMOVE_IF_MATCH`（审计 P1）标「另案、优先级更高」 | **2026-11-13 用户裁决并入本计划**（§14，裁决点 D10）：单键 compare-DEL + Java 侧 SREM、键名不变；M0.5 里程碑，生产活跃缺陷、建议最先发布 |

## 1. 背景与实证

051 的挑战链在四个分支抛 `SENSITIVE_OPERATION_ACR_UNAVAILABLE`（`SensitiveOperationChallengeService`）：

| 分支 | 位置 | 条件 | 本方案处置 |
| --- | --- | --- | --- |
| A | `createChallenge` L191-197 | 知识因子缺失（amr 无 `pwd`）或会话过旧（>12h） | **改造为按验证方法判定的知识步（§3）**：WEBAUTHN 可达且会话新鲜时免密码，其余走密码再验证 |
| B | `createChallenge` L156-163 | 策略评估无可达方法（如 Tier-1 无 WEBAUTHN 注册） | 保留 fail-closed（部署缺陷，输码也必然失败） |
| C | `createChallenge` L218-228 | Tier-1 `beginWebAuthn` 仪式栈缺失 | 保留 fail-closed（同上） |
| D | `verifyChallenge` L389-400 | 持有因子验证成功但 `confirm` 失败 | 保留 fail-closed（最后防线） |

分支 A 的死路是结构性的：`SensitiveOperationFactorService.knowledgeEvidence`（L324-349）要求会话 amr 含 `pwd`，
而 amr 写入点（`AuthenticationEvidenceFactory`）实测为——密码登录 `["pwd"]`、社交登录 `["social"]`、Passkey 登录
`["webauthn","phr"]`。**凡非密码方式建立的会话，敏感操作必死，且「重新登录」救不了**（重登仍是非密码会话）。
开发环境经统一登录 SSO 静默换码进入管理台即可能是这种会话（见 §1.2：未实测）。挑战链只发持有因子挑战
（TOTP/SMS/Passkey），从不给「重新输入密码」的路径——知识因子没有补验入口，这就是闭环缺口。

总开关同样不闭环：`spark-iam.sensitive-operation.enabled=false` 只被执行端守卫
（`SensitiveOperationGuard` L91-95，`@Value` 构造期注入）消费——挑战链路完全无视该开关：
前端照样创建挑战、照样被 ACR/FACTOR 拦截，**根本走不到被豁免的执行端**。关闭了等于没关。

### 1.1 审计可观测性缺口（本方案顺手修，M1 范围）

分支 A/B/C 的审计 reason 全部是同一个字符串 `ACR_UNAVAILABLE`（D 为 `CONFIRMATION_FAILED`），审计侧无法区分；
前端文案也只有同一个 `mfa.acrUnavailable`。区分手段目前只有异常 message 二分：
`"required assurance is unreachable for the current session"`（A）vs `"…in this deployment"`（B/C）。
本方案落地后 A 分支消失，但 stale 与非密码两个子条件仍值得区分——**M1 将 reason 细分为
`SESSION_KNOWLEDGE` / `SESSION_STALE` / `DEPLOYMENT`**（历史审计行不变，新行用新码，消费者按前缀兼容）。

### 1.2 分支归因（2026-11-13 已按 local 实证；dev 不可达，补验后置）

dev 环境当前不可达（2026-11-13 用户确认），归因改以 local（`apollo_local_iam`，与服务端同代码基线）实证。
dev 归因到分支 A 原为推断（审计 reason 无区分度；dev 库 dump 不含凭据表，无法确认当事账号当时有无 Passkey；
dump 的 `sys_webauthn_challenge` 仅证明 10 月中旬登录侧 WebAuthn 栈跑过，dev 曾长期旧构建，registry 状态不可外推）。

local 实测（2026-11-13，直查 `apollo_local_iam`；服务 8701 本次未启动，WebAuthn 装配引用 11-11
`/actuator/conditions` 实测）：

| 核查项 | local 实测 | 推论 |
| --- | --- | --- |
| 当事账号凭据 | admin（`1248084109452902400`，与 dev 事发账号同 id）绑定 **3 个 ACTIVE Passkey + 1 个 ACTIVE TOTP** | Tier-1 `possession={WEBAUTHN}` 非空 ⇒ FACTOR_REQUIRED 不会先拦 |
| WebAuthn 仪式栈 | 11-11 `/actuator/conditions` 实测装配完整 | 分支 C（`beginWebAuthn` 抛 ACR_UNAVAILABLE）排除 |
| 审计基线 | `ACR_UNAVAILABLE` = **0** 条；既有 11-07/11-08 CHALLENGE_CREATED/VERIFIED/EXECUTED 成功链 + 11-04/11-07 FACTOR_REQUIRED | 挑战链路 local 全通；历史会话均为密码会话，分支 A 从未被触发 |
| 无密码账号（§3.5 前置②） | `sys_users` 空 password 哈希 = **0** 行，`sys_social_user` = 0 行 | 本库无「知识步永不可完成」账号，G1 边界核查通过 |

**结论：local 部署形态下，非密码会话执行 Tier-1 操作必然命中分支 A**（B/C 双排除）——本方案 G1 修复对口。
dev（11-07/11-11 事发）的最终归因在 dev 可达时按原三步补验（message 二分 / `sys_passkey_credential` /
`/actuator/conditions`）；补验前按 local 同构推定 A 继续实施，**不阻塞**。真机复现（非密码会话走一遍删应用、
读 message 留档）并入 §11 验收第 1 条在 local 执行，作为归因链最后一环。

## 2. 目标与非目标

**目标**

- G1（知识步）：非密码会话、会话过旧不再死拒——按验证方法判定需要时，挑战内先「密码再验证」再走持有因子验证；
  删应用等 Tier-1/Tier-2 操作在任何合法会话下都有可完成的路径。WEBAUTHN 可达且会话新鲜的挑战不引入密码步
  （密码对这类挑战的 ACR 无贡献，见 §3.1 量化依据）。
- G2（总开关）：`enabled=false` 语义升级为全链路关闭：挑战创建/验证直接返回 `SENSITIVE_OPERATION_DISABLED`，
  前端捕获后跳过弹窗直接执行；执行端豁免行为不变。**DISABLED 最前置短路同时让挑战链不再触达任何 Redis 脚本**
  ——生产集群 Proxy 下 P2 CROSSSLOT 随之不再可能触发，G2 独立发布即是生产止血（§12）。
- G3（新鲜度）：12h 硬上限（D2）语义保留，但会话过旧由密码再验证重置新鲜度锚点，不再是死路。

**非目标**

- 不做租户级/场景级策略开关（仍是平台级单开关）。
- 不做 WebAuthn 缺装配的自动降级（分支 B/C 维持 fail-closed；那属于部署缺陷，降级会静默降低 ACR）。
- 不动 FACTOR_REQUIRED 绑定流（无持有因子仍先引导绑定）。
- 不收紧「amr 缺失按密码会话放行」假设（B13 残余风险，见 §9 威胁模型与裁决点 D3）。
- 不改 `MAX_AUTHENTICATION_AGE=12h`（仍硬编码；如需配置化另行立项）。
- 不在本次处理「无密码哈希账号」的知识步替代路径（社交自动注册账号是否设密码属开工前置核查，§3.5；
  若实证存在，另立处置，不默认吞进 `KNOWLEDGE_INVALID` 死循环）。

## 3. 设计一：挑战内密码再验证（知识步，按验证方法判定）

### 3.1 需求判定规则（核心）

`createChallenge` 生成前端提示与 `verifyChallenge` 入口判定共用同一谓词：

```java
boolean sessionKnowledgeAvailable = factorService.knowledgeEvidence(identity, clientId).isPresent();
boolean sessionFresh = identity.authenticatedAt() != null && Instant.now(clock)
        .isBefore(identity.authenticatedAt().plus(requirement.maxAuthenticationAge()));
boolean knowledgeRequired = !(sessionFresh
        && (sessionKnowledgeAvailable || factorService.satisfiesAcrAlone(selectedMethod, requirement.requiredAcr())));
```

`satisfiesAcrAlone` 落位 `SensitiveOperationFactorService` 新增：方法 → 类目/strong 静态映射 + 框架
`AcrSatisfactionPolicy` 判定（`WEBAUTHN={POSSESSION,INHERENCE}+strong=true`、`TOTP/SMS_OTP={POSSESSION}+false`），
测试锁定与 `verifyWebAuthn`/`verifyTotp`/`verifySms` 实际产出的证据一致。

**量化依据（为什么 Tier-1 免密码）**：`AcrLevel.MFA_STRONG` = 2 个不同类目 + strong（`AcrLevel.java:43,131`），
`verifyWebAuthn` 产出的单条证据即 `{POSSESSION, INHERENCE}` + `strong=true`
（`SensitiveOperationFactorService.java:216-217`）——**单条 WEBAUTHN 证据即可满足 mfa-strong**；且框架
`trustedMethods` 只收 `allowedMethods` 内的方法，`PASSWORD` 不在其中（`SensitiveOperationConfirmationService.java:113`），
密码证据对达成 ACR 与 amr 均零贡献。因此对 Tier-1/WEBAUTHN 挑战要求密码是纯 UX 损耗，本版收窄。

推论矩阵：

| 会话 | 场景 / 所选方法 | 知识步 | 说明 |
| --- | --- | --- | --- |
| 非密码（SSO/社交/Passkey），新鲜 | Tier-1（仅 WEBAUTHN） | **不要求** | 事发场景最小修复路径 |
| 非密码，新鲜 | Tier-2 选 TOTP/SMS_OTP | 要求 | 单持有类目不满足 mfa，密码补知识类目 |
| 密码会话（amr 含 pwd），新鲜 | 任意 | 不要求 | 与现状一致（验收 2 的回归底线） |
| 任意，过旧（>12h） | 任意（含 WEBAUTHN） | 要求 | §5 锚点：`knowledgeVerifiedAt` 重置新鲜度 |

amr 缺失按密码会话放行（B13/D3）语义并入 `sessionKnowledgeAvailable`，不变。

### 3.2 数据模型与生命周期

`SensitiveOperationChallenge` 增一个可空字段：

| 字段 | 类型 | 语义 |
| --- | --- | --- |
| `knowledgeVerifiedAt` | Instant | 密码再验证通过时间；null=未验证 |

（原稿的挑战级 `knowledgeRequired` 字段**不再入库**：知识步要求改为验证期按所选方法计算（§3.1），
创建响应仅携带 hint 字段供前端预置交互阶段，见 §6。）

Redis 序列化（`RedisSensitiveOperationChallengeStore.serialize/deserialize`，手工 JsonNode）同步补该字段；
**旧挑战 JSON 缺字段按 `null` 反序列化**（在途挑战平滑兼容，不需要清缓存）。

### 3.3 创建判定改造

`createChallenge` 分支 A 块（L186-197）整体移除，不再抛 `ACR_UNAVAILABLE`；`sessionKnowledgeAvailable`/
`sessionFresh` 的计算保留，在 `defaultMethod` 选定后计算 hint：

```java
boolean knowledgeRequiredHint = !(sessionFresh
        && (sessionKnowledgeAvailable || factorService.satisfiesAcrAlone(defaultMethod, requirement.requiredAcr())));
```

hint 随挑战视图返回（仅按默认方法口径；用户切换方法后以 verify 入口判定为准，前端按 §7 的
`KNOWLEDGE_REQUIRED` 回退分支承接）。持有因子交集为空仍走 FACTOR_REQUIRED（绑定流先行，
绑定成功重建挑战时重新计算）。该错误码自此只剩 B/C/D 语义（审计 reason 细分见 §1.1）。

### 3.4 知识验证端点

新增 `POST /admin/sensitive-operation/challenges/{challengeId}/knowledge`（`SensitiveOperationController`）：

- 请求 DTO：`SensitiveOperationKnowledgeDTO { @NotBlank String password }`；响应 VO：`{ knowledgeVerified: true }`。
- 前置条件（按序）：总开关关闭 → `SENSITIVE_OPERATION_DISABLED`（§4）；挑战存在、未过期；
  `knowledgeRequired(默认方法)=true` 且 `knowledgeVerifiedAt==null`——已验过重复验、或本挑战不需要知识步，
  均返回 `SENSITIVE_OPERATION_INVALID_REQUEST`（一次性语义）；`challengeStore.isCoolingDown(subject)` 为真
  → `SENSITIVE_OPERATION_RATE_LIMITED`（与 `verifyChallenge` 同构的 D9 冷却短路，**显式接线**）。
- 密码错误：新错误码 `SENSITIVE_OPERATION_KNOWLEDGE_INVALID(400)`，`result.remainingAttempts` 与 CODE_INVALID 同构；
  第 5 次（`MAX_ATTEMPTS`）错误挑战整体作废（410 `CHALLENGE_EXPIRED`），并出 REJECTED 审计
  reason=`KNOWLEDGE_MAX_ATTEMPTS`（对齐 `CODE_INVALID_MAX_ATTEMPTS` 风格）；单次错密不出 REJECTED 事件
  （对齐现状：单次码错不出事件）。
- **计数预算共享**：错密与验证码错误共用同一 `recordFailedAttempt` 计数器（5 次总预算跨两阶段）；
  `markKnowledgeVerified` 只写 `knowledgeVerifiedAt`，不重置、不清零剩余次数。
- **D9 全局失败接线**：错密同样调用 `challengeStore.recordGlobalFailure(...)`（10 次失败/5 分钟 → 冷却 15 分钟），
  达阈值出 `RATE_LIMITED_COOLDOWN` 审计——与码错同桶，防「只刷密码步」摊薄暴力成本。
- 挑战创建限流（5 次/分钟）已在创建时消费，knowledge 步不重复限流。
- 通过后：`knowledgeVerifiedAt = now` 写回。存储形态为**单键 CAS Lua**（见下），并记入 D9 全局成功侧
  （无操作，沿用现状）。
- 日志：`@HttpRequestLog(request = false)`（对齐 verify 先例，密码不落日志）。

`markKnowledgeVerified` 存储设计（Redis Cluster 约束，见 §13）：仅操作挑战键一个 key——Java 侧读出旧 JSON
组装新 JSON，Lua 以 `GET` 值与 ARGV 旧值比对（防与 attempt 作废脚本竞态），匹配则以剩余 TTL（`PTTL`）
重写新值；**不得新建 `:knowledge` 独立子键**（会加重既有挑战脚本族的跨槽债），**须真连接测试**
（redis-cluster-verify 容器，规范 §3）。

### 3.5 密码校验内核与落位

新端口 `StepUpKnowledgeVerifier`（`application/port`），实现在 **principal 域适配器**
（`administration/principal/infrastructure/adapter/StepUpKnowledgeVerifierAdapter`，与
`AdministrationCredentialVerificationAuthenticator` 同域——那里已有 `UserRepository` + `PasswordUtils`）：

1. 按 subject（数字用户 id）+ 归属租户查 `sys_user`（`UserRepository` 复用/新增按 id 查询）；
2. 校验账号状态（启用、未锁定；禁用/锁定按 `KNOWLEDGE_INVALID` fail-closed，不计尝试次数——状态问题重试无意义）；
3. `PasswordUtils` BCrypt 匹配（与登录同源算法）。

落位由架构门禁约束：authorization 域应用服务不得直接依赖 principal 域仓储，必须走端口（与 11-04
`EnterpriseUserLookup` 消循环同一手法）。

**开工前置核查（G1 边界）**：实证社交自动注册账号的 `sys_user.password` 是否有可用哈希。若存在无密码账号，
知识步对这类账号不可完成（恰好是非密码会话的高发人群）——处置另立裁决（引导设密码/专用错误码），
不默认吞进 `KNOWLEDGE_INVALID` 死循环。**local 已核查（2026-11-13）：空 password 哈希 0 行、
`sys_social_user` 0 行——本库无此类账号**；其他环境启用敏感操作前按同一 SQL 复核。

**不复用 `CredentialAttemptProtectionPort`（登录侧账户锁定不联动）**：防「偷会话者故意错密锁号」的跨向量 DoS；
暴力成本已由挑战 5 次上限 + D9 全局冷却（10 次失败/5 分钟 → 冷却 15 分钟）封顶，速率量化与残余风险见 §9
（裁决点 D6 可翻转为加独立日级上限）。

### 3.6 验证与确认链改造

`verifyChallenge` 入口（加载挑战与冷却检查之后、因子验证之前）：

- 按 `selectedMethod` 计算 `knowledgeRequired`（§3.1 谓词）；为真且 `knowledgeVerifiedAt==null` 时直接返回
  新错误码 `SENSITIVE_OPERATION_KNOWLEDGE_REQUIRED(403)`——**不焚挑战、不计失败次数、不出 REJECTED 审计**
  （它不是验证失败，是流程前置）；message 可读（"knowledge verification is required before factor verification"），
  旧前端 fallback 也能展示（§8 发布顺序）。
- 方法切换可能改变判定（如默认 TOTP 提示密码步后用户切到 Passkey）：每入口重算，不缓存。

`confirm` 阶段证据组装：

- `knowledgeVerifiedAt != null`：注入 `FactorEvidence(PASSWORD, KNOWLEDGE, verifiedAt=knowledgeVerifiedAt)`
  （替代会话知识证据；`knowledgeVerifiedAt` 必然晚于会话认证时间，§5 锚点随之成立）。
- `knowledgeVerifiedAt == null`：维持现状（`knowledgeEvidence(identity, clientId).ifPresent(evidence::add)`，
  amr 含 `pwd` 或缺失放行）。
- `requirement.allowedMethods()` 不含 `PASSWORD`，框架 `trustedMethods` 会把知识证据从 amr 集合过滤——
  与现状一致（amr 只含持有方法），无契约变化。

默认方法选择规则不变（TOTP 优先）：非密码会话且同时绑定 TOTP/Passkey 的用户，默认方法的 hint 可能是
「需要密码」，切到 Passkey 即免——由 §7 的回退分支承接，不改默认方法策略。

### 3.7 交互时序

知识步在持有因子验证之前完成。SMS 默认方法时验证码在挑战创建时已发出（5 分钟窗口）；用户先输密码再输码，
窗口内足够；WebAuthn 断言选项同样在创建时签发，先密码后仪式不受影响。

## 4. 设计二：总开关完整化

### 4.1 配置模型

**复用既有** `SensitiveOperationProperties`
（`infrastructure/properties/SensitiveOperationProperties.java`，051 已建，`@ConfigurationProperties("spark-iam.sensitive-operation")`，
现含 `context-invalidation`），**增加字段**：

```java
/** 总开关：false = 全链路关闭（挑战链+执行端全部豁免）；默认 true（fail-closed）。 */
private boolean enabled = true;
```

不新建同前缀的第二个 `@ConfigurationProperties` 类；类 javadoc 同步更新——说明 `enabled=false` 是显式运维豁免
（与 051 ②-a enforce-only 固化的关系：关闭期执行不需要证据，EXECUTED 审计带 bypass 标记，D7）。

```yaml
spark-iam:
  sensitive-operation:
    enabled: true   # 默认 fail-closed；Nacos 发布热重绑（bootstrap refresh-enabled=true + dataId refresh:true，
                    # ConfigurationPropertiesRebinder 重绑同一 bean，引用方自动可见；验收含「不重启生效」用例）
```

`SensitiveOperationGuard` 从 `@Value` 构造参数改为注入该 properties（行为不变，获得热重绑能力）；
`SensitiveOperationChallengeService` 同样注入。

### 4.2 关闭语义（`enabled=false`）

| 链路点 | 行为 |
| --- | --- |
| `createChallenge` | **首个检查**，返回 `SENSITIVE_OPERATION_DISABLED(403)`；不出 REJECTED 审计、不计创建限流（裁决点 D1）。前置短路 ⇒ 不触达任何 Redis 脚本（生产集群 Proxy 下 P2 CROSSSLOT 不再可能触发） |
| `verifyChallenge` | 同样返回 `SENSITIVE_OPERATION_DISABLED`（存量在途挑战一并短路，杜绝「关开关瞬间旧挑战 mint 证据」） |
| knowledge 端点（M1） | 同上 |
| `requireExecutionPermission` | 维持现状：跳过证据消费直接放行（既有行为）；EXECUTED 审计带 bypass 标记（D7） |
| 前端 | `openChallenge` 捕获 DISABLED → 直接 `executeAction()`，弹窗全程不出现 |

竞态窗口（验证期间开关被打开）：前端执行动作收到 403 `SENSITIVE_OPERATION_REQUIRED` → 既有 conflict 分支承接
（「验证已失效」文案 + `onConflict` 刷新），零新增状态。

新错误码 `SENSITIVE_OPERATION_DISABLED(403)` 登记进 `SensitiveOperationErrorCode` 与宿主错误目录；
管理面错误码描述符按现行惯例不带单一 httpStatus 字段（错误目录登记与 `GlobalExceptionHandler` 映射同步）。

## 5. 设计三：框架新鲜度锚点（spark-iam 仓，最小变更）

`SensitiveOperationConfirmationService.confirm` 的新鲜度判定从「仅 `identity.authenticatedAt`」改为：
锚点 = **知识类目**证据的最大 `verifiedAt`（≤ now；来源为步进 `knowledgeVerifiedAt` 或既有会话知识证据），
无知识证据时回退会话认证时间：

```java
// 知识因子证据可刷新会话新鲜度锚点（step-up 密码再验证语义）；
// 无新鲜知识证据时回退会话认证时间，既有链路行为不变。
Instant anchor = knowledge evidence 的最大 verifiedAt（≤ now）；
if (anchor == null) anchor = identity.authenticatedAt();
if (anchor == null || anchor.plus(requirement.maxAuthenticationAge()).isBefore(now)) throw ...("authentication is too old");
```

- 向后兼容：既有链路的知识证据 `verifiedAt = authenticatedAt`，锚点等值，全部既有测试不动。
- WEBAUTHN 证据（POSSESSION+INHERENCE，无 KNOWLEDGE 类目）不影响锚点——过旧会话 + 纯 WEBAUTHN 仍拒绝；
  但 §3.6 的入口判定保证了该路径必先经过知识步，不会走到这里。
- ACR 满足策略（`AcrLevel.satisfiedBy`：MFA=知识+持有双类目、MFA_STRONG 另加 strong）**不动**。
- 框架侧补两条单测：①过旧会话 + 新知识证据通过；②无知识证据的过旧会话仍拒绝。
- 版本联动：`spark/spark-iam` 改动 → 本地 `mvn install` → host BOM 升级引用（构建顺序 framework → host）。

## 6. HTTP 契约汇总（变更清单）

| 项 | 变更 |
| --- | --- |
| `POST /admin/sensitive-operation/challenges` 响应 VO | 增 `knowledgeRequired: boolean`（hint，默认方法口径；旧前端忽略新字段兼容；用户切换方法后以 verify 判定为准） |
| `POST /admin/sensitive-operation/challenges/{id}/knowledge` | 新端点（400 KNOWLEDGE_INVALID / 403 KNOWLEDGE_REQUIRED·DISABLED / 410 CHALLENGE_EXPIRED） |
| 错误码 | 新增 `SENSITIVE_OPERATION_DISABLED(403)`（M0）、`SENSITIVE_OPERATION_KNOWLEDGE_INVALID(400)` 与 `SENSITIVE_OPERATION_KNOWLEDGE_REQUIRED(403)`（M1） |
| BFF | 零改动：console allowlist 是 `/admin/sensitive-operation` 前缀登记，knowledge 子路径自动覆盖 |
| 日志 | knowledge 端点 `@HttpRequestLog(request = false)`（对齐 verify 先例，密码不落日志） |

路由前缀不变（仍在 `/admin/sensitive-operation`），无需动 `SpringWebConfiguration`；**routes.tsv 需为
knowledge 端点追加登记**（该基线逐端点列映射，见 §12）。

## 7. 前端设计（spark-user-web）

| 文件 | 变更 |
| --- | --- |
| `src/types/api.ts` | `SensitiveOperationChallenge` 增 `knowledgeRequired?: boolean`（hint） |
| `src/api/sensitive-operation.ts` | 新 `verifyKnowledge(challengeId, password)`；错误码常量增 `DISABLED`/`KNOWLEDGE_INVALID`/`KNOWLEDGE_REQUIRED` |
| `src/composables/useMfaAction.ts` | ①`MfaFlowPhase` 增 `'knowledge'`；挑战返回 `knowledgeRequired=true` 时 phase 直接置 `'knowledge'`，否则 `'challenging'`；②新 `dispatchKnowledgeVerify`：成功 → phase `'challenging'`（方法/输码/仪式不变）；400 → 密码错误文案 + remainingAttempts；③**`dispatchVerify` 收到 403 `KNOWLEDGE_REQUIRED` → phase 切 `'knowledge'`**（方法切换后判定变化时出现，不焚挑战）；④`openChallenge` 捕获 DISABLED → 静默 `executeAction()`（弹窗不出现） |
| `src/components/MfaVerifyModal/index.vue` | `'knowledge'` 阶段模板：操作摘要 + 密码输入（`SpAInputPassword`，回车提交）+ 错误文案/剩余次数 +「为何需要密码」提示 |
| `src/locale/zh-CN.ts` / `en-US.ts` | 增 `mfa.knowledgeTip` / `mfa.passwordPlaceholder` / `mfa.passwordInvalid`（含剩余次数变体）；`mfa.acrUnavailable` 保留（分支 B/C/D 仍可达） |

门禁：`pnpm lint:check` + `vue-tsc` + `vitest`（useMfaAction 新分支用例：knowledgeRequired 流、
KNOWLEDGE_REQUIRED 回退、DISABLED 直执行、错密计次）。

## 8. 实施顺序与发布

**开工前置（不阻塞立项，阻塞对应验收口径）**：①分支归因——local 结构归因已完成（§1.2，B/C 双排除），
dev 补验后置；②无密码账号核查——local 已通过（0 行，§3.5），其他环境启用前复核；③Cluster P2 修复——
设计已定稿（§13，D9），M1.5 实施，**重新启用（enabled=true）的硬前置**。

1. **M0（先行，独立可发，不依赖框架仓）**：properties 加 `enabled` 字段 + Guard 注入切换 +
   `createChallenge`/`verifyChallenge` DISABLED 最前置短路 + 错误码 DISABLED + 前端 openChallenge catch；
   EXECUTED bypass 标记（D7）。验收：Nacos 热切换**不重启生效**、DISABLED 期间零 Redis 访问、
   关闭期执行审计可辨识。host 全量 `mvn test` 绿。
2. **M1 后端（知识步）**：framework 锚点变更（含两条单测）→ framework 本地 install → host：
   挑战模型/存储序列化/`satisfiesAcrAlone`/端口/校验器/端点/审计 reason 细分（§1.1）+ routes.tsv +1 行 + 单测；
   host 全量 `mvn test`（基线 2259+）绿。
3. **M1.5（Redis Cluster P2 修复，重新启用硬前置）**：按 §13 实施——挑战族 `{tenant:subject}` tag +
   SAVE 两段式 CAS + 索引集维护移 Java + `markKnowledgeVerified` 单键 CAS；真连接测试（redis-cluster-verify
   容器）+ standalone E2E 全绿。可与 M1 同批或独立发布（键名变更只影响 ≤5 分钟在途挑战）。
4. **M2 前端**：契约类型 + API + 状态机 + 弹窗 + i18n；三门禁绿。
5. **M3 文档**：051 方案补「§18 闭环收敛（0013）」小节（分支 A 语义替换声明 + 新错误码 + 新端点 + reason 细分）；
   宿主错误码目录（`ResourceBundleProtocolErrorCatalog`/管理面错误码文档）登记三个新码；本目录登录防滥用
   文档内部编号行同步修正（0013→0014，aef2642 对调残留）；本文档状态更新。
6. **M0.5（P1 BFF 会话存储修复，生产活跃缺陷）**：按 §14 实施——`REMOVE_IF_MATCH` 拆单键
   compare-DEL-返回旧值 + Java 侧 SREM 索引；真连接测试 + 触发链回归。**与全部里程碑零耦合、可独立
   随时发布，优先级最高、建议最先**（编号仅命名里程碑，不代表执行顺序）。

**发布顺序（强约束）**：**任何里程碑禁止后端单独先行。**

- M0：**前端先行或同批**。后端先行 = 旧前端 `openChallenge` 对 DISABLED（未知错误码）走 fail-closed 分支
  不执行（`useMfaAction.ts:230-233`）→ 三环境现均 `enabled=false` ⇒ 29 个敏感操作场景（Tier-1 20 / Tier-2 9）
  全部不可执行，比现状更差。前端先行天然安全：旧后端永不返回 DISABLED。
- M1+M2：**同批最佳**。前端先行天然兼容（旧后端挑战无 hint 字段 = 不需要知识步，前端按字段缺失走原流程）；
  M1 后端先行仅影响非密码会话（旧前端忽略 hint → 输码 → 收 `KNOWLEDGE_REQUIRED(403)` → fallback 展示可读
  message）——该类会话现状本就是死路，体验反而改善，可接受但非首选。

## 9. 威胁模型与残余风险

- **密码再验证面**：密码经 BFF HTTPS 传输（与登录同面）；`request=false` 防日志落密；不联动登录锁定防跨向量
  DoS（D2）。
- **在线密码猜测速率（量化，D2/D6 的代价）**：偷会话（BFF Cookie）攻击者每挑战 5 次猜测（知识+验证码共享
  预算）、创建限流 5 次/分钟、D9 全局 10 次失败/5 分钟 → 冷却 15 分钟 ⇒ 稳态约 **10 次猜测/15–20 分钟
  ≈ 700–900 次/天**，无账户锁定、无告警、合法用户无感。默认接受该速率（D6 可翻转为加独立日级步进失败上限，
  如 20 次/日 → 当日拒绝 + REJECTED 审计）。
- **B13 残余风险（保留，D3）**：amr 缺失（token 刷新后 claims 重载）仍按「密码会话」放行知识因子。SSO 会话若
  已完成一次刷新，amr 缺失会被当作密码知识。收紧方案（amr 缺失也要求密码步）会让所有管理员的常规敏感操作在
  每次刷新后都要输密码，UX 代价大；默认保留现状并在此记录。翻转成本：删掉 `isPasswordEstablished` 的放行分支
  + 前端已天然支持 knowledge 步。
- **开关语义风险**：`enabled=false` 是显式运维豁免（与 051 ②-a enforce-only 裁决不冲突：默认值仍 fail-closed）；
  关闭期间敏感操作无二次验证，审计仍有 EXECUTED/REJECTED 轨迹，且 EXECUTED 带 bypass 标记（D7）事后可辨识。
- **旧挑战兼容**：Redis 旧 JSON 缺 `knowledgeVerifiedAt` 按 null 反序列化；不需要清缓存、无迁移脚本。若 P2 修复
  引入 hash tag 改键名，在途挑战 5 分钟 TTL 自然过渡（须写入 P2 修复单）。
- **无密码账号**：local 已核查通过（0 行，§3.5）；其他环境启用敏感操作前复核，若实证存在则另立处置，
  不阻塞本方案主体、阻塞 G1 验收口径。
- **Redis Cluster**：新增 `markKnowledgeVerified` 单键 CAS + 真连接测试；既有挑战脚本族（SAVE/CONSUME/
  FAILED_ATTEMPT 多键跨槽 + ARGV 拼键）= Cluster 审计 P2 违规，修复设计见 §13（M1.5）。

## 10. 裁决点（默认已定，均可翻转）

| 编号 | 裁决 | 默认 | 翻转代价 |
| --- | --- | --- | --- |
| D1 | 关闭期间挑战请求的审计 | 不出 REJECTED 事件，仅 info 日志（防运维期审计灌水）；执行期 EXECUTED 带 bypass 标记（D7） | 改为一行 `auditPublisher.rejected(..., "DISABLED")` |
| D2 | 错密是否联动登录侧账户锁定 | 不联动（防跨向量 DoS） | 校验器追加 `CredentialAttemptProtectionPort` 调用 |
| D3 | amr 缺失放行假设 | 保留（刷新后不重复打扰密码） | 删放行分支，全部刷新会话走 knowledge 步 |
| D4 | DISABLED 是否短路 FACTOR_REQUIRED 绑定流 | 是（关闭=一切 step-up 交互不做） | 绑定流保持可用（无意义：绑了也验不了） |
| D5 | knowledge 端点 CSRF | `/admin/**` 写方法既有 CSRF 门禁已覆盖，不额外加 | — |
| D6 | 独立日级步进知识失败上限 | 不加（§9 明示接受 ≈700–900 次/天猜测速率） | 挑战外加日计数键 + 达限 REJECTED 审计 + 前端文案 |
| D7 | EXECUTED 审计 bypass 标记 | 加（ticket/事件 attributes 标记豁免执行，事后可辨识） | 删 ticket 字段与事件属性 |
| D8 | 知识步判定粒度 | 按验证方法（§3.1）；创建响应仅携带默认方法 hint | 回退挑战级布尔（让 Passkey 用户被迫双重验证、多方法用户手选弱方法会焚挑战） |
| D9 | P2 修复形态 | 挑战族 `{tenant:subject}` tag + SAVE 两段式 CAS + 索引集维护移 Java（§13） | ①全单键化（放弃原子作旧，违反 `SensitiveChallengeLifecycleStore` 端口契约，双建竞态面扩大）；②索引集按 `{tenant:subject}` 分桶（B7 契约改带租户：DTO/Controller/BFF 客户端/测试联动） |
| D10 | P1 修复形态 | 单键 compare-DEL-返回旧值 + Java 侧 SREM、键名不变（§14） | ①共同 `{subject}` tag——**已否决**：改键名会废掉全部存量 BFF 会话（全员登出），且跨键原子性在此场景无价值（SREM 缺失由 `findSessions` 的 stale-member 清理兜底）；②`BffServletAuthenticationFlow` 对 `removeSessionIfSame` 异常兜底 catch（防未来其他 Redis 异常穿透为 500）——默认不随本计划做，可翻转追加 |

## 11. 验收标准（真机回归清单）

1. **事发场景（非密码会话闭环，在 local 执行）**：
   a. 经 SSO 静默换码进入管理台 + 已绑 Passkey → 删除应用 → **无密码步**，直接 Passkey 仪式 → 执行成功
   （§3.1 量化依据的最小修复路径）；审计出 CHALLENGE_CREATED/VERIFIED/EXECUTED 三段。
   修复前可先在未修复基线上复现一次读 message（应含 "for the current session"）留档，补全 §1.2 归因链。
   b. 非密码会话仅绑 TOTP → 删除应用（Tier-2 场景如 `APPLICATION_CLIENT_WRITE`）→ 弹窗先要求输入密码 →
   密码通过 → 输码 → 执行成功。
2. **密码会话回归**：BFF 密码登录 → 敏感操作 → 无知识步（不要求输密码），行为与现状一致。
3. **会话过旧**：mock/等待 `authenticatedAt > 12h` → 任意方法（含 WEBAUTHN）挑战都要求知识步 → 密码步后完成
   （验证框架锚点）。
4. **错密计次**：知识步连错（与码错共享 5 次预算）→ 挑战作废（410）→ 审计 `KNOWLEDGE_MAX_ATTEMPTS`；
   错密计入 D9 全局失败（10 次/5 分钟 → 冷却 15 分钟，knowledge 端点同样被 `isCoolingDown` 短路）；
   `markKnowledgeVerified` 后剩余次数不变。
5. **总开关**：Nacos 关 `enabled=false`（**不重启**）→ 前端删应用无弹窗直接成功，EXECUTED 审计带 bypass 标记；
   开启（不重启）恢复弹窗；期间旧挑战 verify 返回 DISABLED；DISABLED 期间挑战链零 Redis 访问。
6. **既有链路回归**：FACTOR_REQUIRED 绑定流、Tier-1 无 WebAuthn 的 fail-closed、`skipHandler` 错误处理、
   routes.tsv/架构测试更新后全绿、方法切换后的 KNOWLEDGE_REQUIRED 回退分支不回归。

## 12. 影响面盘点（已核对）

- BFF：本方案敏感操作链路零改动（allowlist 前缀覆盖，`BffSensitiveOperationInvalidationClient`
  不涉新字段）；**P1 修复涉 `user-web-bff` 的 `RedisBffSessionStore`（§14，M0.5）**。
- 架构测试：**routes.tsv +1 行**（`SensitiveOperationController` 行追加 knowledge 映射，该基线逐端点列映射，
  原稿「不变」有误）；`runtime.tsv` 不涉；依赖边需为 principal 侧适配器实现 authorization 域端口补一条
  已校准边（框架 SPI 既有先例同形）；`ForStepUp` 源码规则不涉（知识步不新增仓储方法，仅 Redis 端口）；
  step-up 覆盖测试按场景注册表计数（不按端点），预计不涉，实施时确认。
- **Redis Cluster**：新增 `markKnowledgeVerified` 单键 CAS（含真连接测试）；既有挑战脚本族 = Cluster 审计
  P2 违规（SAVE 3 键跨槽且含 ARGV 拼键、CONSUME 4 键、FAILED_ATTEMPT 4 键，Proxy 静态拒绝）——
  `enabled=false` 不拦挑战链 ⇒ 生产凡过前置检查的挑战保存即 CROSSSLOT 500，P2 并非休眠；M0 生效后挑战链
  不触 Redis、休眠成立；**重新启用前必修 P2（硬前置），修复设计见 §13（M1.5）**。
- 审计：`ACR_UNAVAILABLE` reason 细分（§1.1）；EXECUTED bypass 标记（D7）；历史行不变、消费者按新码增量兼容。
- 数据库：零变更（无新表/列；知识状态在 Redis 挑战内）。
- `iam-deploy` 物料：`enabled` 三环境 false 维持（语义自此为全链路关闭）；物料注释中「恢复前提」追加
  「P2 修复完成」。
- `integrations/administration-api`：不涉（挑战契约是 HTTP 管理面，非 SDK 契约面）。
- `apollo-iam-server`（业务门面）：不涉（051 只在 spark-iam-server 管理面生效）。

## 13. Redis Cluster P2 修复设计（M1.5，重新启用硬前置）

背景：2026-11-11 Cluster 二次审计 P2——挑战存储 SAVE 3 键跨槽且含 `redis.call('DEL', ARGV[4] .. old)`
（键位 ARGV 拼接，代理静态校验整体拒绝）、CONSUME/FAILED_ATTEMPT 各 4 键；生产（阿里云集群 Proxy）凡过
前置检查的挑战保存即 CROSSSLOT 500，M0 生效后休眠（挑战链不触 Redis）。本节为修复设计，实施于 M1.5，
是重新启用 `enabled=true` 的硬前置。

### 13.1 修复形态（D9 默认）

**hash tag**：挑战族生命周期键统一 `{tenant:subject}` tag，同槽——

| 键 | 现格式 | 新格式 |
| --- | --- | --- |
| 挑战 | `challenge:<t>:<s>:<id>` | `challenge:{<t>:<s>}:<id>` |
| 尝试计数 | `<挑战键>:attempts` | 不变（继承同 tag） |
| 活跃索引 | `active:<t>:<s>:<type>:<digest>` | `active:{<t>:<s>}:<type>:<digest>` |
| 主体索引集 | `subject-challenges:<s>` | 不变（维护移 Java 侧，见下） |

风格对齐宿主既有 `{tenant:appId}` 等多键脚本 tag 先例。`create-rate`/`global-fail`/`global-cooldown`/
`totp-last` 已是单键脚本或 Java 操作，不动。

**脚本改写**：

- **SAVE（两段式 + 脚本内 CAS）**：Java 先 `GET` 活跃索引取旧 challengeId，旧挑战键与旧 attempts 键作为
  显式 KEYS 传入（消灭 ARGV 拼键）。`KEYS=[active, challenge, oldChallenge, oldAttempts]`，
  `ARGV=[newJson, ttlMillis, newChallengeId, expectedOldId]`；脚本内 `GET active == ARGV[4]` 才 DEL 旧两键
  （CAS），随后无条件 SET 新挑战 + 覆盖 active（PX TTL）。
  并发双建竞态（同主体同操作毫秒级双击）：CAS 不匹配时不删旧键、照常落新——孤儿键由 5 分钟 TTL 兜底，
  影响面=同一主体给自己多发一条证据且执行端一次性消费（可忽略，此处记录即为裁决依据）。
- **CONSUME / FAILED_ATTEMPT**：KEYS 全显式（挑战/attempts/active，同 tag 同槽），原脚本内的
  SREM 主体索引集语义移出。
- **`markKnowledgeVerified`（§3.4 新增）**：单键 CAS（`KEYS=[挑战键]`，比对 ARGV 旧 JSON，
  以 `PTTL` 剩余 TTL 重写）——单键脚本天然 Cluster 安全。

**主体索引集（`subject-challenges:<subject>`）维护移 Java 侧**：save 成功后 `SADD`+`PEXPIRE(TTL+60s)`、
consume/超限作废后 `SREM`。理由：

1. **保住 B7 契约**：`invalidateForSubject(subject)` 是 subject-only、跨租户语义
   （`/internal/sensitive-operation/context-invalidations` DTO 只有 subject）；索引集若改按
   `{tenant:subject}` 分桶进 Lua，B7 的 DTO/Controller/Service/端口/BFF 客户端/测试全链路联动改造。
2. 该索引本就是尽力而为的清理索引（现实现已容忍成员缺失/键过期），SADD 在 Lua 提交后的微秒窗口内，
   最坏情形=该瞬间发起的作废漏掉一条挑战——挑战键租户绑定 + 5 分钟 TTL 兜底，非关键路径。
3. 端口契约不动：`SensitiveChallengeLifecycleStore` javadoc 的「保存原子作废旧挑战」保留——原子性收敛到
   同槽生命周期键（挑战/attempts/active），恰好覆盖契约承诺的范围。

### 13.2 兼容与测试

- **键名变更**：部署后 ≤5 分钟在途挑战视为过期（find 返回空 → 前端按挑战失效重试），无迁移脚本；
  与 §9「旧挑战兼容」的表述一致。
- **测试**：改写/新增 Lua 必须真连接测试（redis-cluster-verify 容器 8.6.1 真集群，沿用审计验证脚本形态，
  覆盖 save 作旧/consume/failed-attempt/markKnowledgeVerified 四脚本与并发双建）；standalone
  `SensitiveOperationRedisLocalE2ETest` 全绿；mock 单测同步键名断言。
- **同审计 P1（非本节范围）**：BFF `REMOVE_IF_MATCH`（d1f93f1 已在 master、生产 BFF
  `storage-mode: redis` 路径活跃）与本节无依赖关系，已并入本计划另节设计——见 §14（M0.5，优先级更高）。

## 14. Redis Cluster P1 修复设计（M0.5，生产活跃缺陷）

背景：2026-11-11 Cluster 二次审计 P1——`user-web-bff` 的 `RedisBffSessionStore.REMOVE_IF_MATCH`
（commit d1f93f1 已推送 master）用两键脚本：`KEYS[1]=spark_authorization:bff:session:<sid>`、
`KEYS[2]=spark_authorization:bff:user-sessions:<subject>`，两键无 hash tag ⇒ 集群 Proxy 跨槽拒绝。
**生产 `storage-mode: redis` 生效，触发链活跃**：access token 需刷新且刷新失败（`BffTokenApplicationService`
两分支 `refresh_unavailable` L82 / `token_refresh_failed` L114）→ `discardUnrefreshableSession` →
`removeSessionIfSame` → CROSSSLOT → `IllegalStateException` 穿透 `BffServletAuthenticationFlow`（无 catch）
→ HTTP 500 循环 + 死会话删不掉 + 索引泄漏，直到 `session-ttl: 8h` 自然过期。与 P2 不同，**本缺陷现在就可能在
生产发作**，优先级最高。

### 14.1 修复形态（D10 默认）

**`REMOVE_IF_MATCH` 拆单键 + Java 侧 SREM**——键名不变、无迁移、存量会话不受影响：

- 新脚本（单键 compare-DEL-返回旧值）：`KEYS=[会话键]`，`ARGV=[期望 payload]`；
  `local v=GET KEYS[1]; if v ~= ARGV[1] then return 0; end; DEL KEYS[1]; return v;`
  ——匹配才删，并返回旧 payload 供 Java 维护索引。同文件 L62 已有同形单键 compare-DEL 脚本先例。
- Java 侧：脚本返回旧 payload 时反序列化，按 **payload 内 subject**（镜像同文件 `removeSession`
  L273-286 的既有惯用法，不取 `expected.subject()`）`SREM` 索引集；不匹配时不动索引——与现状语义一致。
- 返回值映射不变：脚本命中 → `removed=true`。

**否决记录（D10 翻转项 ①）**：共同 `{subject}` tag——改键名会废掉全部存量 BFF 会话键（全员登出），
且跨键原子性在此场景无价值（索引 SREM 缺失由 `findSessions` 既有 stale-member 清理兜底，与 §13 索引集同理）。

**可选加固（默认不随本计划做，D10 翻转项 ②）**：`BffServletAuthenticationFlow` 对 `removeSessionIfSame`
异常兜底 catch——防未来其他 Redis 异常同样穿透为 500 循环；修复后 CROSSSLOT 已消除，此项为纵深防御。

### 14.2 兼容与测试

- **键名不变** ⇒ 零迁移、零登出，可独立随时发布（滚动发布下新旧脚本对同键无冲突：旧脚本两键、新脚本单键，
  但同键写路径只有本类）。
- **测试**：新脚本必须真连接测试（redis-cluster-verify 容器 8.6.1 真集群，覆盖命中删除/不匹配保留/索引
  SREM 三路径）；`RedisBffSessionStoreTest`（现 mock，违反规范 §3）同步；触发链回归——
  刷新失败 → 会话被删 + 索引清理 + HTTP 非 500。
- **范围**：仅 `user-web-bff` 一个模块，与 M0/M1/M1.5/M2 零耦合。

---

## 15. 实施记录（2026-11-13）

| 里程碑 | 仓库 / 提交 | 内容与验证 |
| --- | --- | --- |
| M0.5 | spark-iam-server `ef25289` | `REMOVE_IF_MATCH` 拆单键 compare-DEL-返回旧值 + Java 侧按 payload 内 subject SREM（镜像 removeSession 惯用法）；mock 测试同步 + 新增 `RedisBffSessionStoreClusterE2ETest` 3/3（真集群：命中删除/不匹配保留/触发链回归）；bff 全量 216 绿（2 存量 env-skip） |
| M0 | server `30516fc` + web `8c10549` | properties 增 enabled + Guard/ChallengeService 注入化；DISABLED 最前置短路（审计免出、限流免计、零 Redis 触达）；EXECUTED bypass 标记（POLICY_DECISION=EXECUTION_BYPASSED）；前端 openChallenge 捕获 DISABLED 静默执行；server 全量 2309 绿；架构门禁（application 不得依赖 infrastructure）经端口 `SensitiveOperationSwitchPort` 落地，冻结配置契约 TSV 同步 |
| M1-框架 | spark-iam `9b3db012` | `SensitiveOperationConfirmationService` 锚点=知识类目证据最大 verifiedAt（租户/主体绑定+未来时间剔除）回退 authenticatedAt；5/5 单测（既有过旧拒绝用例按新语义调整其证据时间至窗口外）；全量绿后本地 install（0.1.0-SNAPSHOT 无版本联动） |
| M1-host | server `3bccec9` | 模型/序列化 knowledgeVerifiedAt（旧 JSON 缺字段 null 兼容）；satisfiesAcrAlone 静态映射与实际证据一致性锁定（MethodAcrTest 3 用例走真实 verifyWebAuthn/verifyTotp 产出）；端口 StepUpKnowledgeVerifier + principal 适配器（状态 fail-closed 不计次）；knowledge 端点（冷却短路/共享 5 次预算/D9 同桶/第 5 次 410+KNOWLEDGE_MAX_ATTEMPTS）；verify 入口 KNOWLEDGE_REQUIRED 门（details.reason=SESSION_KNOWLEDGE/SESSION_STALE，不出审计）；确认阶段知识证据替换；审计 reason 细分 B/C→DEPLOYMENT；routes.tsv +1；RedisLocalE2E 9/9；全量 2322 绿 |
| M2 | web `44c5fd9` | 类型/API/状态机 'knowledge' 阶段/弹窗模板/i18n；复用 verify 事件按 phase 分流（13 个使用点零改动）；spec 5/5；三门禁 258/258 绿 |
| M1.5 | server `e7fca5c` | 挑战族 {tenant:subject} hash tag + SAVE 两段式 CAS + CONSUME/FAILED_ATTEMPT 显式 KEYS + 主体索引集维护移 Java；集群 E2E 6/6（四脚本+并发双建 CAS 未命中+槽一致性 CRC16 规则）；standalone E2E 9/9；全量 2328 绿 |

**偏差与说明（相对计划书）**

1. **M0 开关端口化**：计划 §4.1 的「Guard 注入 properties」受架构门禁（application 禁依赖
   infrastructure 配置类，冻结基线）拦截，改经新端口 `SensitiveOperationSwitchPort`
   （infrastructure 装配方法引用适配器）实现——热重绑语义不变，调用期读取。
2. **依赖边不产生债**：principal 适配器实现 authorization 端口为 infrastructure→application
   合法方向，layer 规则不计债（计划 §12「补一条已校准边」实测不需要）；StageOne 运行时债
   基线 18→19（登记新适配器）。
3. **运行时豁免登记**：admin-permission/stepup 两份豁免 TSV 为 gitignore 的本地基线
   （`*.tsv` 全局忽略、历史上从未入库），verifyKnowledge 登记条目仅落本地，不随本提交入库。
4. **审计 reason 细分落位**：分支 A 整体移除后 SESSION_KNOWLEDGE/SESSION_STALE 无审计
   发射点（符合 §3.3 移除语义），落位于 KNOWLEDGE_REQUIRED 的 details.reason 供前端与
   排障区分；DEPLOYMENT 落位于 B/C 分支审计。
5. **既有用例修订**：E2E `happyPath/fiveWrongAttempts` 为 051 R4（Tier-1 仅 WEBAUTHN）
   以来的陈旧断言（env 门控未跑导致滞留），随本计划一并修正；框架既有「过旧拒绝」用例
   在新锚点语义下调整知识证据时间到窗口外（原用例意图保持）。
6. **发布单**：核对单 §1.5 已登记三个新码/新端点/分支 A 语义替换/发布顺序强约束；
   051 补 §18 闭环收敛；iam-deploy 三环境物料注释已更新（enabled=false=全链路关闭、
   恢复前提=P2 修复完成，物料不入库）。
7. **验收状态**：§11 六条中可自动化部分已由测试覆盖（含真连接 E2E）；真机部分
   （SSO 静默换码、Passkey 仪式、Nacos 热切换）待用户在 local 配合执行，见 §16 清单。

## 16. 真机验收清单（§11 六条，local 待用户执行）

1. 事发场景：SSO 静默换码 + Passkey 删应用（无密码步直达成功）+ 仅 TOTP 删应用（密码步→验证码）
   ——修复前基线复现读 message（应含 "for the current session"）留档。
2. 密码会话回归：无知识步。
3. 会话过旧（>12h）：任意方法挑战先密码步。
4. 错密计次：共享 5 次预算 → 410 → KNOWLEDGE_MAX_ATTEMPTS 审计；D9 冷却生效；
   markKnowledgeVerified 后剩余次数不变。
5. 总开关：Nacos 热切换 enabled=false → 无弹窗直接成功 + bypass 审计；恢复 → 弹窗回归；
   旧挑战 verify 返回 DISABLED；关闭期零 Redis 访问。
6. 既有链路回归：FACTOR_REQUIRED 绑定流、Tier-1 无 WebAuthn fail-closed、skipHandler
   错误处理、方法切换 KNOWLEDGE_REQUIRED 回退。
