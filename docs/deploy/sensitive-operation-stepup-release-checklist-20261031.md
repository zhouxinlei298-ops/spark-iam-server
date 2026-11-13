# 敏感操作 MFA 二次验证发布核对单（051）

- 日期：2026-10-31（初版）· **2026-11-01 复核更新（对应 server `896c375` / web `ed7f228`、`d39dc82`、`8f78a48`）**
- 状态：**已发布开发环境（2026-11-04，spark-iam-server + spark-user-web 同批）**；§4 发布后验收尚待逐条回填（可先按 §7.3 用 localhost 端口转发验证 Tier-1）
- 关联：[051 方案](../implementation-plans/051-sensitive-operation-stepup-plan-20261031.md)（§13/§14/§15 实施、§16 评审修复、§17 真机演练与修复记录）
- 档位：**enforce-only**（缺证据一律 403，无运行期免验证开关）

---

## 0. 硬约束

> **发布基线假设**：目标环境**尚未上线过 051**（M1–M3 仅在本仓提交，未发布）。若目标环境已上过早期 051 版本，请把 §0 与 §1 的「旧版本」按已发布那一版重新评估（尤其 Passkey 断言缺陷是否已在生产）。

- [ ] **前后端必须同批发布**：enforce-only 无灰度缓冲。
  - 仅升后端（旧前端）：守卫直接 403，且旧前端没有 MFA 弹窗，只会显示通用错误 → 管理面 P0 操作全阻断且提示误导。
  - 仅升前端（旧后端）：挑战端点不存在（404）→ 前端 fail-closed 不执行 → 同样阻断。
  - **推荐顺序：先前端，再后端**（期间失败有明确弹窗文案「验证挑战创建失败」，不误导）；两段之间尽量短。
- [ ] 数据库**零 DDL**（挑战/证据/限流全在 Redis；本批提交不含任何 `.sql`）。
- [ ] `integrations` SDK 契约**无变更**；若同批携带其它框架变更，按 [SDK 运行时契约](administration-sdk-runtime-contract.md) 同步重建消费方。

---

## 1. 本次增量（2026-11-01，相对 10-31 初版）

**后端（`896c375`）**

1. **Tier-1 只允许 Passkey**：Tier-1 挑战的 `methods` 恒为 `["WEBAUTHN"]`，默认方法也是 WEBAUTHN；TOTP/SMS 不再下发（此前会给 TOTP，用户输对码仍失败）。
2. **无因子/强度不可达的错误语义变了**（调用方与运维话术要跟着改）：
   - `403 SENSITIVE_OPERATION_FACTOR_REQUIRED` 现在携带 `result.bindableMethods`（如 `["WEBAUTHN"]`）→ 前端据此内嵌绑定。
   - `403 SENSITIVE_OPERATION_ACR_UNAVAILABLE` 只用于：会话非密码建立、超过 12h、部署未注册该层方法、**验证后仍需更强因子**。
   - 「验证后确认失败」不再误报 `410 CHALLENGE_EXPIRED`。
3. **租户隔离按链路拆分**：步进专用的 12 个 `*ForStepUp` 查询 + 独立 WebAuthn 存储；登录/交互/自服务走原共享方法（隐式租户条件不变）。依赖既有唯一索引 `uk_passkey_credential_id`。
4. `recordSuccess/recordFailure` 增加显式 `tenant_id` 谓词（登录侧也生效，只会更严格）。
5. 日志脱敏：`/admin/sensitive-operation/challenges/{id}/verify` 与 `/admin/user/save` 请求体不再进 INFO 日志。
6. 密码黑名单校验改为「读启用名单 + 应用内比对」，**候选明文不再作为 SQL 参数**（DEBUG SQL 日志面收敛）。
7. 用户类场景摘要显示「姓名（账号）」；新增读用户身份的查询（每次挑战一次）。
8. 无 WebAuthn 仪式栈时 `beginWebAuthn` 直接 `ACR_UNAVAILABLE`（不再引导绑定已有的 Passkey）。

**前端（`ed7f228`）**

9. **Passkey 断言修复**：此前未解包 `options.publicKey`，challenge 为空 → 所有 Tier-1 场景在界面上必然失败。**这是「必须同批」的核心原因**。
10. 无因子时按 `bindableMethods` 内嵌绑定：Tier-1 弹窗内注册 Passkey（TOTP 场景仍可扫码绑定）。
11. 验证弹窗 `z-index` 提升到 2100（此前被「确认删除」框遮挡，无法操作）；用户删除改为两层确认；解绑失败不再叠加提示。
12. 顺修：登录页 `no-use-before-define`（dev 下登录页白屏）、RBAC0 角色/岗位字段数组契约（带角色新建用户 500）。

**同批还需知晓的两处行为变化（非 051 主体，但同 commit）**

13. `/admin/user/forgotPassword` 现在**强制校验短信验证码**（此前该字段是死字段：知道手机号即可改任意用户密码）。因全仓没有该模板的发送入口，**该端点在补发送端点前不可用**——若有外部/Dubbo 消费方调用，本批会从「成功」变为「失败」。
14. `/admin/user/deleteByIds`、登录日志与 Flow 审计的删除端点已下线（404）。

---

## 1.5 本次增量（2026-11-13，0013 闭环收敛随 055 方案实施）

错误码与契约面变化（旧前端 fail-closed 不识别新码——**发布顺序强约束：任何里程碑禁止后端单独先行**）：

1. **新错误码**：
   - `403 SENSITIVE_OPERATION_DISABLED`：`spark-iam.sensitive-operation.enabled=false` 全链路关闭（挑战链+执行端豁免，语义自此为全链路，不再只是执行端豁免）。前端捕获后跳过弹窗直接执行原动作；EXECUTED 审计带 `EXECUTION_BYPASSED` 标记。
   - `400 SENSITIVE_OPERATION_KNOWLEDGE_INVALID`：知识步密码错误（result.remainingAttempts 与 CODE_INVALID 同构；与码错共享 5 次预算）。
   - `403 SENSITIVE_OPERATION_KNOWLEDGE_REQUIRED`：verify 入口按所选方法判定需要知识步（不焚挑战不计次；details.reason=SESSION_KNOWLEDGE/SESSION_STALE）。
2. **新端点**：`POST /admin/sensitive-operation/challenges/{id}/knowledge`（密码再验证；`request=false` 不落日志；BFF allowlist 前缀自动覆盖）；挑战创建响应增 `knowledgeRequired` hint（默认方法口径，旧前端忽略兼容）。
3. **分支 A 死路移除**：非密码会话（SSO/社交/Passkey，amr 无 pwd）与会话过旧（>12h）不再创建期拒绝——旧 `ACR_UNAVAILABLE`（"for the current session"）自此只剩 DEPLOYMENT 语义（B/C 分支，审计 reason 细分为 `DEPLOYMENT`）。
4. **Redis Cluster 修复**：P1 BFF 会话脚本拆单键（键名不变）；P2 挑战族 `{tenant:subject}` hash tag + SAVE 两段式 CAS——**重新启用 enabled=true 前置已具备**（真集群四脚本验证通过）。**重新启用前物料恢复前提见各环境 `spark-user-iam.yaml` 注释**。
5. 开关热重绑：Nacos 改 `enabled` 不重启生效（ConfigurationPropertiesRebinder + 端口方法引用）。

---

## 2. 发布前置检查

### 2.1 配置（Nacos `spark-user-iam.yaml` / bootstrap，逐项核对）

| 配置 | 位置 | 要求 |
| --- | --- | --- |
| `spark-iam.sensitive-operation.context-invalidation.enabled` | AS bootstrap | `true`（默认模板已开） |
| `...context-invalidation.service-token` | AS bootstrap | 与 BFF `spark-iam.bff.sensitive-operation-invalidation.service-token` **同值**，≥32 字节强随机；**生产必须 env 覆盖**（`SENSITIVE_OPERATION_CONTEXT_INVALIDATION_TOKEN`） |
| `spark-iam.bff.sensitive-operation-invalidation.enabled` / `invalidation-uri` / `service-token` | BFF | 默认已装配；URI 端口**跟随 `${server.port}`**（2026-11-02 修正：原写死 8701，在 8080 端口的 dev 部署上作废请求连不通、B7 静默失效只剩 TTL）。一般无需配 URI；token 同值 |
| `tenant_passkey_config`（每租户一行：`rp_id` / `origins` / `enabled`） | 管理端或库 | **Tier-1 能否用的唯一前置**；`rp_id` 为控制台域名的可注册后缀（如 `zjnjzx.com`），`origins` **必须包含控制台实际源**（如 `https://oauth.zjnjzx.com`）；缺行或 origins 不含控制台源 → Tier-1 不可用 |
| 控制台 HTTPS | 部署 | WebAuthn 需安全上下文；`navigator.credentials` 仅在 HTTPS 或 `localhost` 下可用。**生产必须 HTTPS**，否则 Passkey 注册/验证按钮不可用 |
| Redis | 既有 `redis.yaml` | 复用；键前缀 `spark_authorization:sensitive-op:*`，全部带 TTL |

- [ ] `spark-iam.enabled=true`（步进全套 Bean 的门控）。
- [ ] 启动后可访问 `/actuator/beans` 自查：存在 `sensitiveOperationWebAuthnHandlerProvider`；`verificationMethodRegistry` 依赖中**只有 4 个**处理器（步进处理器不应出现，出现=重复登记）。

### 2.2 数据库

- [ ] `sys_passkey_credential` 上存在唯一索引 `uk_passkey_credential_id (credential_id)`（MySQL 基线与金仓脚本均含；目标库确认一次）。
- [ ] 附录 B 的一次性回填 SQL 准备就绪（清理 `RETIRING + expires_at IS NULL` 永生行）。
- [ ] 无其它 schema 变更。

### 2.3 人员与覆盖

- [ ] **因子覆盖统计**（附录 A）：Tier-2 需 TOTP 或 SMS；**Tier-1 必须有 ACTIVE Passkey**。Passkey 覆盖为零的租户，其管理员将无法执行 Tier-1 操作（可在弹窗内自行注册，但需 2.1 的 RP 配置 + HTTPS 先就绪）。
- [ ] 告知管理员：本批后 P0 操作每次都需要二次验证；Tier-1 只有 Passkey 一种方式。
- [ ] 通知窗口：发布期间敏感操作不可用（见 §0 顺序说明）。

---

## 3. 执行步骤（维护窗口）

1. [ ] **备份**：无 DDL，跳过 schema 备份；确认 Redis 持久化策略照旧。
2. [ ] **配置先行**：按 2.1 完成 env/Nacos 覆盖（尤其 `SENSITIVE_OPERATION_CONTEXT_INVALIDATION_TOKEN` 两侧同值、`tenant_passkey_config`）。
3. [ ] **发布 spark-user-web**（新前端对旧后端 fail-closed，不会误执行）。
4. [ ] **发布 spark-iam-server**（含 BFF 模块；BFF 会话跨重启存活，本地已验证）。
5. [ ] 双实例滚动重启，间隔 ≥ 一个健康检查周期；确认 `/actuator/health` 全绿、启动日志 0 ERROR。
6. [ ] 执行附录 B 回填 SQL（一次性）。
7. [ ] 抽查 `/actuator/beans`（2.1 最后一条）。

---

## 4. 发布后验收（全部 live，逐条勾）

**主链路**

- [ ] **Tier-2（TOTP）**：客户端密钥轮换 / 重置他人密码 → 弹窗摘要显示「姓名（账号）」等可读目标 → 输 6 位码 → 静默执行成功；`sys_application_client_secret` 旧行 `RETIRING` 且 `expires_at ≈ now+24h`、新行 `ACTIVE`。
- [ ] **Tier-1（Passkey）**：删除应用 / OSS 配置删除 / SQL 执行 → 弹窗**只有 Passkey 选项、无认证器选项** →「使用 Passkey 验证」→ 浏览器仪式 → 成功。
- [ ] **无 Passkey 管理员做 Tier-1**：弹窗直接提示「需要 Passkey…注册」，点「注册 Passkey」可原地注册 → 自动回到本次验证 → 成功（这条同时验证 RT 配置与 HTTPS）。
- [ ] **验证后强度不足**：人为用只满足 `mfa` 的方式（如需）应得到「当前登录会话无法满足…请重新登录」，而**不是**「挑战已过期」。

**拒绝与安全**

- [ ] **enforce-only**：curl 直打 P0 端点（如 `/admin/work-order/executeSQLById`）→ `403 SENSITIVE_OPERATION_REQUIRED`。
- [ ] **重放**：同一操作成功后再重发同一请求 → 403（审计 `EVIDENCE_CONSUMED`）。
- [ ] **D6 最后因子**：解绑唯一 TOTP → 拒绝；停用唯一 Passkey → 同样拒绝；且只弹一条提示。
- [ ] **已下线端点**：`/admin/user/deleteByIds`、审计日志删除端点 → 404。
- [ ] **日志脱敏**：`grep '验证敏感操作挑战】.*请求入参'` 应为 `请求入参【null】`；用户新增接口同理；`sys_password_block` 相关 SQL 参数中**不含**候选密码。

**审计与上下文**

- [ ] 审计出箱出现 `SENSITIVE_OPERATION_CHALLENGE_CREATED / VERIFIED（携 achievedAcr）/ EXECUTED / REJECTED（带 reason_code）`；20 个受控端点均回调 EXECUTED。
- [ ] **B7**：切工作租户后原挑战立即失效（需重新验证）；日志无「BFF … invalidation client is not assembled」告警。
- [ ] 跨租户场景：切到非归属租户后执行 P0 → 挑战创建成功（验证归属租户因子读取正常），执行成功。
- [ ] 附录 B 生效：`SELECT COUNT(*) FROM sys_application_client_secret WHERE status='RETIRING' AND expires_at IS NULL` = 0。

**回归抽样**

- [ ] 客户端密钥、签名密钥、用户管理、租户管理、应用列表、企业列表、OSS 配置、数据保护、平台 Flow、配置漂移、工单列表——各页对应按钮能弹 MFA 且成功后动作生效。
- [ ] 登录（密码）与 **Passkey 登录**仍正常（本次拆分了步进与登录的存储，登录侧必须回归）。

---

## 5. 回滚

- **前端回滚独立安全**：旧前端不发挑战，新后端仍 403 拒绝 → 不会放行（只是 P0 操作被阻断）。
- **后端回滚**：回到上一版本即恢复「无二次验证」行为；守卫在副作用之前，不存在半执行状态。回滚后遗留的 Redis 挑战/证据/索引键随 TTL 自然消失，无需清理。
- **不要**为「紧急放行」新增 audit-only / 免验证开关（D7：不留运行期免验证能力）；紧急情况一律走回滚。

---

## 6. 已知限制（发布前与运维对齐，避免误判为故障）

1. **缺 `tenant_passkey_config` 时**：Tier-1 挑战会因仪式材料缺失而降级，最终返回 `FACTOR_REQUIRED` 且 `bindableMethods=["WEBAUTHN"]`，界面提示「去注册 Passkey」——但用户即使已有 Passkey 也会失败。**这是配置问题，不是产品缺陷**；按 2.1 配好 RP 即恢复。建议把该配置纳入上线前硬门禁。
2. **TOTP-only 管理员**无法完成 Tier-1（设计如此，D1 兑现）；需要为其注册 Passkey 或走线下流程。
3. **手动主题**：控制台不再跟随系统亮暗，默认浅色、刷新回到浅色（另有独立提交 `d39dc82`/`8f78a48`）。
4. **挑战摘要多一次用户查询**（显示姓名/账号），高峰无风险但知悉即可。

---

## 7. dev 环境发布包与实测缺口（2026-11-02）

发布包在工作区顶层 `apollo-user-project/deploy-config/`（仓库外，含 dev 库口令与 service-token，禁止入库）：
`nacos/` 7 份 dev 全量 dataId（内容与线上一致，仅加头注释）+ `upload-nacos.sh`（默认 dry-run）；`sql/` 00 预检 → 01/02 增量 → 03 后验 → 04 回填 + `apply.sh`（遇 `*FAILED*` 行即停）。

### 7.1 必做 SQL（用 dev 全量 dump 在临时库实跑验证过）

| 脚本 | 问题 | 判定 |
| --- | --- | --- |
| `sql/01-application-introspection-scope.sql`（= `scripts/sql/v1/mysql/0012`） | dev 缺 `introspection_caller_trusted/introspection_exposable`，而 `ApplicationProtocolProfileMapper.findForProtocol` 显式 SELECT 两列 → 协议热路径 `Unknown column` | **阻断**，必须先执行 |
| `sql/02-datasource-config-reshape.sql`（= `scripts/sql/v2/*/0008`） | dev 的 `sys_datasource_config` 仍是 `url + driver_class_name`（NOT NULL），代码按 `db_type/host/port/database_name` 映射 → 查询报错、新增失败（数据源管理/工单执行 500） | **阻断**，必须先执行（dev 表 0 行，直接加 4 列删 2 列） |
| `sql/04-backfill-retiring.sql`（附录 B） | dev 0 行 `RETIRING + expires_at IS NULL` | 空操作 |

`0008` 已按仓库 v2 双方言规范补入（`scripts/sql/v2/mysql|postgresql/0008-datasource-config-reshape.sql` + manifest step 8 + README），MySQL 用 dev 旧结构、PostgreSQL 用 PG 17.6 各实跑通过；原缺口为「仓库内无这条迁移」。

### 7.2 Nacos 结论：本次无任何变更

dev Nacos `172.16.200.201:8848` / ns `998b79c4-…` 下，`interaction-completion`、`sensitive-operation`、`enterprise-certification-gate` 等键**全部未覆盖**，取两侧 bootstrap 默认且已配对；`security-audit.enabled=true`、`passkey.max-credentials=10` 在 `spark-user-iam.yaml` 显式声明。曾导出 7 份 dataId 快照核对，正文与线上逐字节一致，已从发布包移除（发布只会写注释并触发一次刷新）。

**唯一硬约束：两侧 service-token 必须同值**——spark 侧 `spark-iam.interaction-completion.service-token` 读 env `INTERACTION_COMPLETION_SERVICE_TOKEN`，apollo 侧 `apollo.iam-server.enterprise-certification-gate.service-token` 读 env `ENTERPRISE_CERTIFICATION_GATE_SERVICE_TOKEN`；两个变量名不同、默认字面量相同（43 字节）。**只在任一侧覆盖 → 回执查询 401 → 门 fail-closed → 所有完成登录被拒**。发布前须核对两侧均为「未设置」或「值相同」（核对命令见 `deploy-config/README.md` §三）。

### 7.3 dev 环境限制（不算故障）

1. **Tier-1（Passkey）只能走 localhost**：`browser-origin=http://spark-user-web.apollo-dev.svc.cluster.local`（HTTP + 集群域名，浏览器不提供 WebAuthn），且 `tenant_passkey_config` 只有 master 的 `rp_id=localhost` / `origins=http://localhost:3000`，platform-iam 为关闭。验证方式：`kubectl port-forward svc/spark-user-web 3000:80` 后用本机浏览器访问。
2. **dev 库 MFA 凭据为 0**（TOTP/Passkey 均 0）：enforce-only 生效后首个 P0 操作会被引导绑定 TOTP，属预期流程。
3. **apollo 侧 `spark.iam.base-url` 为服务名**：必须部署含「门客户端服务名解析」修复的版本（apollo-iam-server `f6da218`），否则回执查询拼出相对 URI → 门失败关闭 → 所有完成登录被拒。**不要**改用绝对地址绕过（`browserBaseUri()` 会回落 base-url）。

### 7.4 dev 发布顺序

SQL（7.1） → spark-user-web → spark-iam-server（回执端点） → apollo-iam-server（门，最后）。1→2 之间 P0 操作短暂 403 属预期。

### 7.5 dev 发布记录

- 2026-11-04：用户确认 051 已按「spark-iam-server + spark-user-web 同批」发布至开发环境（`apollo-dev`）。
- 本次记录仅说明发布动作完成，**不等同于 §4 验收通过**；下列回填仍需在 dev 逐条执行并留证：
  - §4 主链路：Tier-2（TOTP）、Tier-1（Passkey，按 §7.3 走 localhost 端口转发）、无 Passkey 原地注册、强度不足语义；
  - §4 拒绝与安全：enforce-only 403、重放、D6 最后因子、已下线端点 404、日志脱敏；
  - §4 审计与上下文：四类审计事件、B7 租户切换失效、跨租户、附录 B 回填计数；
  - §4 回归抽样：20 个受控端点抽检 + 密码登录/Passkey 登录回归。
- 若发布过程中执行了 7.1 的 SQL（0012、0008）与附录 B 回填，应把实际执行时间、脚本 SHA 与后验结果补到本节；未执行时需确认 dev 库已由其它批次覆盖，避免协议热路径 `Unknown column`。

## 附录 A：管理端因子覆盖率统计 SQL

```sql
-- 目标租户管理用户因子覆盖（Tier-2 看 totp_or_sms，Tier-1 看 passkey_active）
SELECT
  (SELECT COUNT(*) FROM sys_users WHERE tenant_id = :tenant AND user_type = :adminType) AS users_total,
  (SELECT COUNT(DISTINCT c.user_id) FROM sys_user_verification_credential c
     JOIN sys_users u ON u.id = c.user_id
     WHERE u.tenant_id = :tenant AND c.status = 'ACTIVE'
       AND c.verification_method IN ('TOTP','SMS_OTP')) AS totp_or_sms,
  (SELECT COUNT(DISTINCT p.user_id) FROM sys_passkey_credential p
     JOIN sys_users u ON u.id = p.user_id
     WHERE u.tenant_id = :tenant AND p.status = 'ACTIVE') AS passkey_active;
```

## 附录 B：存量 RETIRING 永生行一次性回填（随发版执行一次）

M3 宽限期只对「此后轮换」的密钥生效；M3 之前产生的 `RETIRING + expires_at IS NULL` 永生行需一次性回填（按部署库择一）：

```sql
-- MySQL
UPDATE sys_application_client_secret
   SET expires_at = DATE_ADD(NOW(), INTERVAL 24 HOUR)
 WHERE status = 'RETIRING' AND expires_at IS NULL;

-- KingbaseES（V8R6，MySQL 兼容模式下两者皆可）
UPDATE sys_application_client_secret
   SET expires_at = CURRENT_TIMESTAMP + INTERVAL '24 hours'
 WHERE status = 'RETIRING' AND expires_at IS NULL;
```

## 附录 C：上线前自查命令

```bash
# 1) 装配自查：步进处理器存在，且注册表仍只有 4 个
curl -s localhost:8701/actuator/beans | python3 -c "
import sys,json; b=json.load(sys.stdin)['contexts']
for c in b.values():
    beans=c['beans']
    print('provider:', [k for k in beans if 'sensitiveOperationWebAuthnHandlerProvider' in k])
    print('registry deps:', beans.get('verificationMethodRegistry',{}).get('dependencies'))"

# 2) enforce-only：注意鉴权顺序——未带管理会话返回 401；带会话但缺证据才是 403
curl -s -o /dev/null -w '%{http_code}\n' -X POST localhost:8701/admin/work-order/executeSQLById \
  -H 'Content-Type: application/json' -d '{"id":"1"}'
#    期望 401（无凭证）。校验 403 请在浏览器会话内直打同一路径（或用 BFF 会话 Cookie + X-CSRF-Token）。
```
