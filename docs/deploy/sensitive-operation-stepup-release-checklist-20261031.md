# 敏感操作 MFA 二次验证发布核对单（051）

- 日期：2026-10-31
- 状态：待执行（随 spark-iam-server + spark-user-web 同批发版）
- 关联：[051 方案](../implementation-plans/051-sensitive-operation-stepup-plan-20261031.md)（含 §13/§14/§15 实施记录）
- 档位：**enforce-only**（已固化，缺证据一律 403；无运行期免验证能力）

## 0. 发布形态硬约束

- [ ] **前后端同批发布（最重要门禁）**：enforce-only 无灰度缓冲——后端先上、前端未接 = 存量管理操作全部 403。两仓必须同一维护窗口发布，顺序：先前端（新前端对旧后端兼容：挑战端点 404 → 前端 fail-closed 不执行）再后端，或同时切换。
- [ ] 数据库无 schema 变更（本特性零新表/零 DDL；挑战与证据全在 Redis）。
- [ ] integrations SDK 无变更；若随带其它发版（如 AdministrationException 族），按 [SDK 运行时契约](administration-sdk-runtime-contract.md) 同步重建 apollo-iam-server 等消费方。

## 1. 配置核对（Nacos `apollo-user-iam.yaml` / bootstrap 默认已就绪）

| 配置 | 位置 | 要求 |
| --- | --- | --- |
| `spark-iam.sensitive-operation.context-invalidation.enabled` | bootstrap.yml（env 可覆盖） | `true`（默认模板已开） |
| `spark-iam.sensitive-operation.context-invalidation.service-token` | 同上 | 与 BFF 侧 `spark-iam.bff.sensitive-operation-invalidation.service-token` **同值**，≥32 字节强随机；本地默认值仅限演练，**生产必须 env 覆盖** |
| `spark-iam.bff.sensitive-operation-invalidation.enabled` / `invalidation-uri` / `service-token` | BFF 配置 | **bootstrap.yml 默认已装配（051 评审修复，缺省即启用并指向本实例 loopback:8701）**；生产核对 enabled=true、URI 指向本实例（HTTPS 或 loopback）、service-token 与 AS 侧 `SENSITIVE_OPERATION_CONTEXT_INVALIDATION_TOKEN` 同值 env 覆盖 |
| `spark-iam.passkey` RP 配置 / 租户 `tenant_passkey_config` | Nacos / 管理端 | Tier-1 场景要求 mfa-strong（Passkey）；**生产租户必须先配 rp_id/origins 并 enabled**，否则 Tier-1 场景挑战创建直接 ACR_UNAVAILABLE |
| Redis | 既有 `redis.yaml` | 复用既有依赖；挑战/证据/限流键均带 TTL，双实例 Lua 原子安全；无新单点 |

## 2. 上线前数据与用户准备

- [ ] **管理员因子覆盖率**（§10 风险）：本地演练环境实测 6 个管理用户仅 1 个绑定 TOTP（17%）、Passkey 0。生产发布前统计目标环境覆盖率并推动绑定——未绑因子管理员在 enforce-only 下所有 P0 操作将 403（引导走 `/admin/personal/verification-credentials` 与 Passkey 注册）。统计 SQL 见附录 A。
- [ ] 前端页面回归：客户端密钥、签名密钥、用户管理、租户管理、应用列表、企业列表、OSS 配置、数据保护、平台 Flow、配置漂移、工单列表——每页删除/轮换/发布按钮触发 MFA 弹窗。
- [ ] `sys_platform_flow_resolution_audit` / 登录日志删除入口已下线确认（前端无删除按钮、后端 404）。

## 3. 执行步骤（维护窗口）

1. [ ] 备份：无 DB 变更，跳过 schema 备份；确认 Redis 持久化策略照旧。
2. [ ] 发布 spark-user-web（前端）。
3. [ ] 发布 spark-iam-server（含 BFF 模块；本地演练已验证 BFF 会话跨重启存活）。
4. [ ] Nacos 配置核对（§1 表格逐项）。
5. [ ] 双实例滚动重启；确认 `/actuator/health`。

## 4. 发布后验收（全部 live）

- [ ] **Tier-2 全链路（TOTP）**：应用客户端密钥轮换 → MFA 弹窗 → 输码 → 成功；查 `sys_application_client_secret`：旧行 `RETIRING` 且 `expires_at ≈ now+24h`（宽限期生效），新行 `ACTIVE`。
- [ ] **Tier-1 全链路（Passkey/WEBAUTHN）**：SQL 工单执行 / OSS 配置删除 → WEBAUTHN 弹窗 →「使用 Passkey 验证」按钮触发浏览器仪式 → 成功（051 评审修复后前端链路已通；无 Passkey 账号触发 ACR_UNAVAILABLE，B2 前置拒绝）。
- [ ] **enforce-only**：curl 直打任一 P0 端点（如 `/admin/work-order/executeSQLById`）→ 403 `SENSITIVE_OPERATION_REQUIRED`。
- [ ] **审计出箱**：`sys_iam_audit_outbox` 出现 `SENSITIVE_OPERATION_CHALLENGE_CREATED / VERIFIED / EXECUTED / REJECTED`（REJECTED 带 reason_code；051 评审修复后 20 个非工单端点也回调 EXECUTED）。
- [ ] **B7 上下文作废**：切工作租户 → 原挑战立即失效（重新执行需重新验证）；确认启动日志无「BFF sensitive operation invalidation client is not assembled」告警（051 评审修复后 BFF 侧默认装配，出现该告警=作废未生效仅剩 TTL 兜底）。
- [ ] **D6 最后因子**：绑定单因子的账号解绑 → 拒绝「不能停用最后一个生效验证因子」；停用唯一 Passkey（无 TOTP/SMS/恢复码兜底）→ 同样拒绝。
- [ ] **存量密钥回填生效**：附录 B 回填 SQL 执行后，`SELECT COUNT(*) FROM sys_application_client_secret WHERE status='RETIRING' AND expires_at IS NULL` 为 0。

## 5. 回滚

- 前端回滚独立安全（旧前端不发挑战，新后端仍拒绝直打 → 403，**不会放行**）。
- 后端回滚至上一版本即恢复无 MFA 行为（回滚前评估：enforce-only 已拒绝的操作不存在「半执行」状态——守卫在副作用之前）。
- 应急止血（不回滚版本）：临时降级不可用（enforce-only 无开关）；如需紧急放行，回滚后端镜像为上一版。

## 附录 A：管理员因子覆盖率统计 SQL

```sql
-- 目标租户管理用户因子覆盖
SELECT
  (SELECT COUNT(*) FROM sys_users WHERE tenant_id = :tenant AND user_type = :adminType) AS users_total,
  (SELECT COUNT(DISTINCT c.user_id) FROM sys_user_verification_credential c
     JOIN sys_users u ON u.id = c.user_id
     WHERE u.tenant_id = :tenant AND c.status = 'ACTIVE'
       AND c.verification_method IN ('TOTP','SMS_OTP')) AS totp_or_sms,
  (SELECT COUNT(DISTINCT p.user_id) FROM sys_passkey_credential p
     JOIN sys_users u ON u.id = p.user_id
     WHERE u.tenant_id = :tenant) AS passkey;
```

## 附录 B：存量 RETIRING 永生行一次性回填（051 评审补充，随发版执行一次）

M3 宽限期只对「此后轮换」的密钥生效；M3 之前产生的 `RETIRING + expires_at IS NULL` 永生行
需一次性回填（16 字符对齐 MySQL / KingbaseES 两种方言，按部署库择一执行）：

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
