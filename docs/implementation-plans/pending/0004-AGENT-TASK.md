# 执行代理任务书：pending 0004 登录防滥用、CAPTCHA 与高风险 Step-up 全量实施（2026-11-15 定稿）

> **任务目标**：一次性完成 [0004 方案](0004-login-abuse-captcha-risk-stepup-plan-20261110.md) 的全部计划（Phase 0–6），**整体式连续执行**（2026-11-14 用户裁决）。本文件自包含，新会话无需其他上下文。
>
> **实施时机（2026-11-15 用户裁决）**：**待当前 release-20261115 发布到生产之后、用户空闲时再启动**；启动前 master 保持可发布，不占发版窗（§18.5 独立分支策略已保证）。
>
> **一行话启动**：`读 docs/implementation-plans/pending/0004-AGENT-TASK.md 并按其规则开始实施 0004 全部计划`

## 0. 身份与基线

- **编号沿革**：本方案原编号 0014（2026-11-13 aef2642 对调 0013/0014 所致），2026-11-15 pending 重排为 **0004**。旧文档、提交记录与记忆中的「0014 登录防滥用」均指本方案。
- **方案权威性**：`0004-login-abuse-captcha-risk-stepup-plan-20261110.md` 是唯一方案权威。**§13.1 的 D1–D29 裁决（2026-11-12）与 §18 固化项（2026-11-14，与裁决同级生效）是冻结基线，一律不得重开裁决、不得重新论证已裁决项。**
- **代码锚点基线**：master `255ba73`（§18.6）；截至 2026-11-17 master 已前进 057 feature 提交（至 `638cd0f`，ApplicationCache 家族迁 platform——0004 六锚点不在该家族，预计无漂移）；**行号漂移时一律按符号名定位，不按行号**，P0 校准以当前 HEAD 为准。
- **仓库分工**（§18.5）：spark-iam-server（authorization-server + user-web-bff，主体）；spark-user-web（认证页 + 管理端，同名分支）；apollo-iam-server（仅门面 CAPTCHA 端点登记 + D26 日志清理，需要时才开分支）。

## 1. 开工前按序读

1. 仓库根 `AGENTS.md`（本地环境要点：`APOLLO_SECURITY_KEY_DIR=$PWD/security`、本地 Nacos/`apollo_local_iam`/端口、构建命令约束）
2. 本任务书
3. 0004 方案全文（重点：§5 总体架构、§6/§7/§8 三个 Phase 域、§9 观测与管理端、§10 契约、§11 分阶段计划、§12 回滚、§13.1 裁决、§15 验收标准、§18 固化项）
4. Java 编码按仓库 AGENTS.md 加载 `java-development-guide` 规范技能
5. 前端仓 `spark/spark-user-web/AGENTS.md`（EditModal/EditForm 防坑、http-client `skipHandler`+`throwStandardError` 约定）

## 2. 分支与合入（§18.5 固化）

1. spark-iam-server：从**当前 master** 建并切换 `feat-login-abuse-captcha-stepup`（沿 `feat-security-remediation` 命名惯例）；
2. spark-user-web：同名 feature 分支承载认证页与管理端改动；
3. apollo-iam-server：仅当 Phase 3 门面登记 / D26 日志清理需要时开出 `feat-login-captcha-facade`；
4. **master 始终保持可发布；实施期间不合并、不 push**——整体式节奏 = 整批完成后一次终审，交用户评审后合入（覆盖 §18.5 第 4 点的默认切片节奏）；
5. SQL 与部署物料不入库（`iam-deploy/` 纪律不变）：环境物料按环境落盘 `iam-deploy/`；仓库内只放 `scripts/sql/v2/` 迁移脚本与 docs。

## 3. 红线（违反任一条 = 立即停手报告）

1. **禁 push**（任何远端）。
2. **禁执行破坏性 SQL**：§18.1 第 3 项 `sys_client_auth_attempt` 旧数据清空（破坏性、不可逆）——只产出脚本 + runbook + 离线备份说明，执行留给发版窗口的用户操作，**绝不混入常规发版单**。
3. **D29 hash tag 红线**：多维 Redis 计数同租户/应用必须 hash tag 同 slot、单 Lua 多键合并 RTT（先例键注释：`ApplicationCredentialAttemptProtector.java:198`），禁止逐键往返；`ALREADY_LOCKED` 竞态在合并脚本内原子化。
4. **审计/事件一律异步**（§18.4）：沿用 `@Async LoginEvent` 先例（`LoginListener.java:34`）或 `SecurityAuditOutboxPoller` 认领式管道；**必须同步的安全判定不得异步化**——`isLocked`、`recordFailure`、PRE_PASSWORD 规则判定、CAPTCHA 校验（GETDEL 原子一次性）、POST_PASSWORD_SUCCESS STEP_UP 判定、D8 重登许可检查。
5. **新策略缓存禁止 TTL=-1**（前车之鉴：scope 缓存 `application_scope_app_id` TTL=-1 陷阱）；策略保存 → 运行期生效必须实现广播失效 + 短 TTL 兜底（§7.8 第 5 条 / §18.3 第 1 条 D28），发版单配对缓存键 DEL 清单。
6. 实施中发现方案未覆盖的新决策点（D1–D29 与 §18 之外）→ **停下问用户**，不得自行择路；相邻问题只登记不改（除非属于当前 Phase 任务）。

## 4. 停点（仅三处）

1. **未裁决新决策点**（见红线 6）；
2. **用户外部操作**（做完其余部分后统一列出，不阻塞开发）：发版与灰度启用；§18.2 灰度五核对（① XFF 全链路受信代理核对——未核对就启用 IP 规则 = 全员误伤，规则先 `OBSERVE`；② G 端手机号覆盖率；③ CAPTCHA secret alias 物料；④ 门面端点环境生效；⑤ dev/local SMS 假码语义确认）；§18.1 无条件生效项随发版生效；破坏性 SQL 执行；
3. **最终终审**（P0–P6 全部完成后，输出 §8 汇报）。

## 5. Phase 任务清单（§11 权威，此处为执行摘要）

每个 Phase 的完成定义 = 任务项落地 + §7 测试门禁达标 + 完成记录自检（追加到方案 §16 完成记录表）。

### P0 设计冻结
- 产出实施设计文档（分支内 `docs/` 或 `docs/implementation-plans/` 新增），逐条对齐 **§5.1 接入设计模式骨架**、§11 Phase 0 表与 §18.1–§18.6；
- D22–D29 已裁决不得重开（如 D22=`account_disabled` 保留独立码、D23=单用户名锁**保留既有实现**、规则行模型暂不含 USER 维度）；
- `SUCCESS_LOGIN` 已定案删除（D33，2026-11-17）：`unlock_reason_code` 合法值 = `ADMIN_UNLOCK` / `TTL_EXPIRED`，落设计时同步方案 §9.5.4.1 历史审计列枚举；
- 将 §18.6 锚点校准到当前 HEAD（符号级核对，记录漂移）。

### P1 锁定语义增强（§6）
- `CredentialAttemptProtectionPort.recordFailure` `void` → 枚举 outcome（`ALREADY_LOCKED` v1 必需——并发越阈值真实存在）；
- `AdministrationCredentialVerificationAuthenticator` 4 处失败分支（密码不匹配/租户不匹配×2/账号停用）统一映射：外部统一 `account_locked`，内部审计保留真实原因；
- 账号锁定审计（Phase 0 已裁决模型）+ 异步写入（审计失败只告警不阻断锁定转换）；
- 单测：并发越阈值、TTL 到期、Redis fail-closed。
- ⚠️ 本 Phase 含 §18.1 第 1 项（第 N 次失败立即 `account_locked`，随发版无条件生效，发版说明须写明文案变化）。

### P2 防滥用计数（§7）
- 登录风险规则行模型：规则编码/维度/计数类型/窗口/阈值/触发阶段/动作；
- 策略级配置表 `sys_login_protection_policy`（D30，方案 §7.1.3）：`exposure`（应用粒度）与可信 CIDR 随规则引擎在 P2 消费（默认策略与豁免判定），纳入 D28 广播失效；CAPTCHA 配置列 P3 消费、管理端页面 P4；无配置行 = 宽松默认（INTRANET 语义）；
- 部署暴露形态 `PUBLIC/INTRANET/ISOLATED` 默认策略；可信内网 CIDR 豁免（跳过 IP/子网/全局挑战，**事件仍记录**）；
- `PublicAccountClientAddressResolver` 推广到登录路径（含 G 端门面 XFF 链路测试）；核对 `sys_application_security_policy.ip_allowlist/ip_blocklist` 消费链路，冻结「静态名单先行、动态规则其后」决策顺序（§3.1）；
- Redis 单 IP/子网/全局多维计数（合并 RTT 硬要求）+ 观察模式（只记录不阻断）。

### P3 登录 CAPTCHA（§7 CAPTCHA 域）
- Provider 抽象：**双 Provider 均在 P3 实施**（D31，2026-11-17）——Apollo/G 端 IMAGE（data-gateway 图形验证码模式）、Spark Portal ALTCHA（复用 047 后端 `AltchaChallengeProtocol` 资产与前端 WebCrypto 求解器，登录场景仅换绑定四元组为 tenant/interaction/client/action）；`captcha_mode=OFF` 默认；
- challenge 绑定 interaction/tenant/client/action/IP；校验 GETDEL 原子一次性（同步判定）；
- 登录页前端接入（spark-user-web 同名分支）；Apollo/G 端前端能力满足前不下发不可用方法；
- apollo-iam-server 门面：登录 CAPTCHA 新端点**显式登记**（`InteractionController`/新控制器，无 `/oauth/**` 通配代理）；resume DTO 新增字段走既有路由透传、无需登记。

### P4 管理端策略与审计（§9）
- 页面：登录安全策略 / 风险规则 / 暴露形态与可信 CIDR / CAPTCHA 配置 / 高风险账号策略（`INHERIT/WHEN_RISK/ALWAYS`）/ 当前锁定（查看+受控解锁）/ 锁定审计；
- 管理 API：BFF 管理接口 + 权限 + 租户边界 + 操作审计；**新管理基路径同步 `BffConsolePathPolicy` 与契约测试（未登记即 404）**；
- 策略失效通道：管理端保存 → Redis pub/sub 广播失效 + 短 TTL 兜底，延迟上限内生效，多实例逐实例验证（D28 闭环）；
- Profile 方法过滤：Apollo/G 端不得选择 TOTP（能力过滤在 Profile 层）；
- 写端点按 051/A-07 登记 sensitive-operation 场景（基数 27 起）+ 写门禁 + 豁免登记（先例 `SensitiveOperationReverseCoverageArchTest`）。

### P5 高风险 Step-up（§8）
- 用户级安全策略独立表（**不改用户主表**，G6）；
- **修复 `ApolloApplicationVerificationAssurancePolicy.java:182-184` maskedTargets 缺陷**（非 TOTP/WEBAUTHN/SMS 方法无条件进可用集）——§18.1 第 2 项，随本 Phase 无条件生效，定点回归 `ON_SENSITIVE`/`ALWAYS` 应用；
- SMS Step-up 适配：优先评估 data-gateway `MFA_SMS`；challenge 绑定/限次/脱敏；**未接真实短信（`000000` 假码）= 依赖不可用，禁止兜底放行**；
- 无第二因子 fail-closed → 终态 `login_pending_review`；Spark Portal 可交互内绑定时优先 `verification_enrollment_required`；
- D8 账号锁定审核（简化版 §9.5.8）：任务投影与去重、通过=一次性限时重登许可、拒绝=保持阻断、权限与审计、重试不重复建任务。

### P6 目标环境验证（§11 Phase 6 表）
- 本地可执行子集全部跑通：单账号 N 次失败立即锁、锁定期间统一文案、TTL 到期解锁、单 IP 喷洒命中、全局规则命中、内网观察模式、可信 CIDR 豁免留痕、规则依赖异常降级/告警、CAPTCHA、Spark TOTP Step-up 成功、Apollo/G 无 TOTP、无因子阻断待审核（D8 全链路）、策略热加载广播（双实例）、管理端七页面；
- 环境依赖项（G 端真实链路 XFF、真实 SMS、目标环境 Nacos/SQL）列入「用户外部操作」清单；
- 对照 §15 验收标准逐项打勾；§18.1 前两项写入发版单草稿。

## 6. SQL 与物料

- `scripts/sql/v2/{mysql,postgresql}/0013+`：双方言 ×9 张新表（含 D30 `sys_login_protection_policy`，方案 §7.1.3 / §13.1.1）+ `sys_client_auth_attempt` ALTER（§18.6）；全部字段中文注释（MySQL COMMENT + PostgreSQL COMMENT ON），含状态合法值、时间边界/时区、计数单位、租户范围、敏感信息限制；
- Nacos 新键清单（全部默认关闭值）；发版单草稿：§18.1 无条件生效项 + Nacos 键 + 缓存键 DEL 清单 + 发版顺序（① spark-iam-server → ② spark-user-web → ③ apollo-iam-server 门面，§18.5）；
- 每环境灰度顺序：SQL/seed → Nacos 键 → 规则 `OBSERVE` → 逐项启用。

## 7. 测试与验证门禁（每 Phase 完成定义的一部分）

- server：`JAVA_HOME` = zulu-8，**仓库根**执行 `mvn test`（单模块 `-pl <module> -am`；禁 JDK 21）；全量不低于当前基线，新增测试含负向用例；
- 本地启动 / E2E 必须注入 `APOLLO_SECURITY_KEY_DIR=$PWD/security`（缺失启动失败）；Redis E2E 先例环境：redis_web（密码 123456）+ `SPARK_SENSITIVE_OPERATION_REDIS_E2E`；
- web：`pnpm lint:check` + type-check + build 全绿；
- 提交信息风格 `feat(login-defense): 摘要`，分支内滚动提交（不 push）。

## 8. 完成汇报（最终终审时输出）

1. Phase 完成状态表（P0–P6 逐项 ✅/⚠️/⏸ + 证据）；
2. 改动文件清单（按仓/模块分组）；
3. 测试数字（新增用例数；各模块全量 Tests run/Failures/Errors；web 三门禁结果）；
4. 与方案偏差及原因（含新决策点停点记录）；
5. 「用户外部操作」清单（发版、灰度五核对、破坏性 SQL、SMS 物料）；
6. 发版单草稿（§18.1 无条件生效项 + Nacos 新键 + 缓存键 DEL 清单 + 三仓发版顺序）；
7. 遗留事项登记。
