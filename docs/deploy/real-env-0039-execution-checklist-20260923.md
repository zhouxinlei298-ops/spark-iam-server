# 真实开发/测试环境执行清单：0019 → 0039

- 日期：2026-09-23
- 来源：本地演练（[dev-test-rehearsal-evidence-20260923.md](../implementation-plans/dev-test-rehearsal-evidence-20260923.md)）交付物
- 适用范围：`apollo-user-center` MySQL 5.7 目标库（真实开发 `apollo_dev_admin`、真实测试 `apollo_test_admin`）
- **执行方式**：由人工在维护窗口执行，**不在本轮任务范围内**；本轮只在 `127.0.0.1:3340` 演练实例上验证
- 起点：**0019 已完成**（三库同构；本轮已证明源转储本身即 0019 状态基线）
- 配套：[Passkey 与附加验证发布文档（注意事项 + 实施步骤）](passkey-2fa-mfa-release-plan-20260923.md)、[演练证据](../implementation-plans/dev-test-rehearsal-evidence-20260923.md)

> 禁止从 `0001` 重放：`0001`/`0003`/`0009`/`0012` 在 0019 基线上会因既有结构报重复列/重复键/表已存在。

---

## 1. 执行前门禁

| # | 检查项 | 通过标准 |
| --- | --- | --- |
| 1.1 | 全量可恢复备份 | 备份完成、校验值记录、可恢复演练通过 |
| 1.2 | 目标库进度确认 | `sys_protected_field_migration_failure` 存在；无 `sys_passkey_credential` / `sys_application_verification_policy` / `tenant_passkey_config` |
| 1.3 | `sys_user_mfa` 现状 | 行数记录（0020 会 `DROP TABLE`，**不可回滚**） |
| 1.4 | `sys_application_mfa` 备份表 | 建表留存（0020 的数据映射来源） |
| 1.5 | 维护窗口与停服 | 应用停止写入；Flow 定义冻结 |
| 1.6 | Flow 摘要对齐 | **默认**执行 `0039`（纯 SQL，见本文件 0039 段）；仅当存在租户自定义 Flow 或 0039 守卫中止时，才改用离线工具 `report` → `apply`（见 0036 段与 §4） |
| 1.7 | 容器化 Redis 缓存维护作业就绪 | 目标环境、凭据注入、SCAN 清理及剩余键为 0 的复核已明确 |

---

## 2. 执行顺序与脚本清单

按序号顺序执行，**不得跳步**；每个脚本执行前先阅读脚本内的预检段，执行后核对脚本末尾的 postcheck 是否返回空结果集。

### 0020-authentication-passkey-cutover-mysql.sql（**不可回滚**）

- SHA-256（前 16 位）：`006e6e83b19521c8`

precheck：

```sql
SELECT COUNT(*) FROM sys_application_mfa;                     -- 记录行数
SELECT COUNT(*) FROM sys_user_mfa;                            -- 记录行数（0020 会删表）
SELECT table_name FROM information_schema.tables
 WHERE table_schema = DATABASE()
   AND table_name IN ('sys_passkey_credential','sys_application_verification_policy');  -- 必须为 0 行
```

postcheck（脚本内置，两条都必须为 0）：

```sql
SELECT 'pending_webauthn_challenge' AS check_name, COUNT(*) FROM sys_webauthn_challenge
 WHERE status = 'PENDING' AND expires_at <= CURRENT_TIMESTAMP
UNION ALL
SELECT 'invalid_verification_policy', COUNT(*) FROM sys_application_verification_policy
 WHERE allowed_verification_methods NOT IN ('TOTP','SMS_OTP','TOTP,SMS_OTP')
    OR default_verification_method NOT IN ('TOTP','SMS_OTP')
    OR remember_device <> 0;
```

额外核对：`sys_application_verification_policy` 行数应等于 `sys_application_mfa` 中 `is_delete = 0` 的行数；`sys_user_mfa` 已不存在。

失败处理（本脚本无回滚）：恢复备份表 → 修正脚本 → 重导基线至 0019 → 重试。

### 0021-flow-2fa-task-alignment-mysql.sql

- SHA-256（前 16 位）：`3a0c3b43d3bdaa95`

precheck（脚本内置，返回非空即停止）：执行行 `1002` 必须处于 `mfa/mfa/mfa-condition` 或已对齐态；`1005` 必须处于 `direct-grant-mfa` 或已对齐态。

postcheck：脚本内置 4 条断言必须全部返回空；审计查询应显示
`1002 = verification/verification/verification-required-condition`、`1005 = verification/REQUIRED/NULL`；`sys_platform_flow_definition` 101/102 的 `version = 1` 行为新摘要值。

### 0022-application-client-minimum-acr-mysql.sql

- SHA-256（前 16 位）：`b5a9aa7c8f43620b`

precheck：`sys_application_client_policy` 存在且 `minimum_acr_value` 列不存在。

postcheck：

```sql
SELECT COUNT(*) FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'sys_application_client_policy'
   AND column_name = 'minimum_acr_value';        -- 必须 = 1
```

### 0023-webauthn-verification-purpose-mysql.sql

- SHA-256（前 16 位）：`5d0038aabc731019`

postcheck：`sys_webauthn_challenge.purpose` 的 `column_comment` 含 `VERIFICATION`；现存数据 `purpose` 分布不得出现注释之外的值。

### 0024-flow-group-definition-mysql.sql

- SHA-256（前 16 位）：`43589fcf353d1d7f`

postcheck：`sys_platform_flow_group` 与 `tenant_flow_group` 均存在（首次执行组行数应为 0）。

### 0025-flow-default-group-seed-mysql.sql

- SHA-256（前 16 位）：`54ef53efaf30e782`

precheck：组表已由 0024 建立；1002 处于任务级条件态或已迁移态。

postcheck：`sys_platform_flow_group` 中 `(101, secondary-verification)` 行满足
`group_type='SUBFLOW' AND requirement='CONDITIONAL' AND condition_evaluator_id='verification-required-condition' AND member_flow_node_keys='verification'`；101 的 `content_hash` 收敛为脚本给定值。

### 0026-application-client-acr-loa-map-mysql.sql

- SHA-256（前 16 位）：`116ecc08dceb965a`

postcheck：`sys_application_client_policy.acr_loa_map` 列存在。

### 0027-flow-browser-authentication-seed-mysql.sql

- SHA-256（前 16 位）：`79542c63dc60cfcc`

precheck：101 的 `content_hash` 必须等于 0025 的值；`flow_definition_id = 101` 不得已存在 `task_id = 'authentication'` 的执行行。

postcheck：执行行 `1000`（`authentication`/`REQUIRED`）存在；`source_flow_node_key='authentication'` 的边 ≥3；101 摘要收敛。

**执行后必须清理 Flow 解析缓存**（版本缓存键不含摘要、TTL 30 分钟，不清理会读到旧定义）：

在目标 Redis 容器或受控维护作业中使用 SCAN 清理 `spark-iam:flow:*`（version/pointer/neg），复核剩余键为 0 后恢复流量。连接与认证配置通过容器 Secret/环境变量注入，不依赖物理机脚本。此清理不包含认证会话键。

### 0028-verification-policy-legacy-target-acr-cleanup-mysql.sql

- SHA-256（前 16 位）：`22a5b3fc919466c1`

postcheck：`target_acr = 'urn:spark-iam:acr:pwd-otp'` 的行数为 0（收敛为 `urn:spark-iam:acr:mfa`）。

### 0029-verification-policy-enrollment-guidance-mysql.sql

- SHA-256（前 16 位）：`06ee49b521757e12`

postcheck：`enrollment_guidance_message`、`enrollment_guidance_url` 两列均存在。

### 0030-webauthn-challenge-table-comment-mysql.sql

- SHA-256（前 16 位）：`4fad8e647fed9613`

postcheck：`sys_webauthn_challenge` 的表注释为 `WebAuthn挑战记录`。

### 0031-tenant-login-policy-passkey-mysql.sql

- SHA-256（前 16 位）：`ac9f185603cafd33`

precheck（脚本内置 2 条，返回非空即先人工确认）：`allowed_login_methods` 为空/含空段/含未识别方式；或 `passkey` 重复出现。

postcheck：`status = 1` 的策略行全部含 `passkey`，且无空段、无重复 `passkey`。

> 注意：脚本注释中"前置条件"仍写 `spark-iam.passkey.clients`，该键已退役（见 0034）；实际上线前置改为 `tenant_passkey_config` 已启用 + 该租户已有可用凭据。

### 0032-passkey-multi-credential-mysql.sql

- SHA-256（前 16 位）：`94f9e6e48aa703d0`

precheck：`uk_passkey_tenant_user_handle` 仍存在（已删除则预检报错停止）。

postcheck：唯一键已删除；`idx_passkey_tenant_rp_handle` 保留。

### 0033-public-registration-user-type-mysql.sql

- SHA-256（前 16 位）：`2c2a7f289dc40f18`

precheck（脚本内置）：同一租户同时存在 `self_registered_user` 与 `public_registration_user` 角色时先人工收敛。

postcheck：`registration_user_type` 列存在且取值在白名单内（非 master 租户只能 `system`）；`sys_users.user_type = 'self_registered'` 与 `sys_roles.code = 'self_registered_user'` 均为 0 行。

### 0034-tenant-passkey-config-mysql.sql

- SHA-256（前 16 位）：`6183dc85775ad424`

postcheck：`tenant_passkey_config` 表与 `uk_tenant_passkey_config_tenant` 唯一键存在；列齐全。

**随后必须人工导入租户 RP 行**（脚本只给模板，不自动写入），每个需要开放 Passkey 的租户一行；未配置的租户 fail-closed。

**RP 基线口径：直接读取 `apollo.deployment.browser-origin`** —— `rp_id` = browser origin 的 host，`origins` = browser origin 的精确 origin（不带 path/query/fragment）；解析时由 `DeploymentTrustedDomains`（权威源即 `apollo.deployment.browser-origin`）校验，越域即 fail-closed。各环境基线值：

| 环境 | `apollo.deployment.browser-origin` | `rp_id` | `origins` |
| --- | --- | --- | --- |
| 开发 | `http://apollo-user-web.apollo-dev.svc.cluster.local` | `apollo-user-web.apollo-dev.svc.cluster.local` | `http://apollo-user-web.apollo-dev.svc.cluster.local` |
| 测试 | `http://apollo-user-web.apollo-test.svc.cluster.local` | `apollo-user-web.apollo-test.svc.cluster.local` | `http://apollo-user-web.apollo-test.svc.cluster.local` |
| 本地 | `http://localhost:3000` | `localhost` | `http://localhost:3000` |

```sql
INSERT INTO tenant_passkey_config (id, tenant_id, enabled, rp_id, origins, version, created_at, updated_at)
-- 开发生成示例（测试把 apollo-dev 换成 apollo-test）
VALUES (<雪花ID>, 'master', 1,
        'apollo-user-web.apollo-dev.svc.cluster.local',
        'http://apollo-user-web.apollo-dev.svc.cluster.local', 0, NOW(), NOW())
ON DUPLICATE KEY UPDATE enabled = VALUES(enabled), rp_id = VALUES(rp_id),
  origins = VALUES(origins), version = version + 1, updated_at = NOW();
```

导入后自检（应为空）：`rp_id`/`origins` 与 `apollo.deployment.browser-origin` 主域不一致的行。

```sql
SELECT tenant_id, rp_id, origins FROM tenant_passkey_config
WHERE enabled = 1
  AND (rp_id NOT LIKE CONCAT('%', '<browser-origin 主域>')
       OR origins NOT LIKE CONCAT('http://', '<browser-origin 主域>', '%'));
```

### 0035-drop-application-client-site-domain-mysql.sql

- SHA-256（前 16 位）：`f2dc6f100d2f5a1f`

门禁：新版本（后端 + 前端）已全量发布且回滚窗口已过——执行后回滚到旧版本会因 `Unknown column 'site_domain'` 直接失败。

postcheck：`sys_application_client.site_domain` 不存在。

### 0036-flow-edge-drop-action-mysql.sql（**先重算摘要，再执行**）

- SHA-256（前 16 位）：`a86e17f46a9ff51b`
- 本轮修正：视图引用预检改为 `information_schema.VIEWS` 文本匹配（MySQL 5.7 无 `VIEW_TABLE_USAGE`）

门禁（逐条确认）：

1. 阶段 1 已发布：摘要算法不再包含 `action`。
2. **一次性摘要重算已对全部已发布/已退役定义执行完成**，且运行日志中 `Flow definition content hash mismatch` 为 0；重算必须按"停服 → 重算 → 启动新版本"顺序（`flowConfigurationValidator` 在启动阶段解析默认 Flow，摘要不一致会导致启动失败）。
3. Flow 解析缓存已清理且为 0。
4. 预检 4（`action_value_review`）为空，或已逐条定位外部写入方并归档。
5. 已有可恢复备份。

重算命令（离线工具，与运行期门禁同源）：

```bash
export APOLLO_UCENTER_PROTECTION_SIGNING_KEY_FILE=<SM2 请求签名私钥路径>
# 预演（只读，不写库）
java -jar authorization-server/target/apollo-user-center.jar \
  --spring.profiles.active=<local|dev|test> --server.port=0 \
  --spring.cloud.nacos.discovery.enabled=false --dubbo.registry.register=false \
  --apollo.flow.content-hash.tool=report
# 窗口内落库
java -jar authorization-server/target/apollo-user-center.jar \
  --spring.profiles.active=<local|dev|test> --server.port=0 \
  --spring.cloud.nacos.discovery.enabled=false --dubbo.registry.register=false \
  --apollo.flow.content-hash.tool=apply
```

> 该工具**必须指向目标环境的 Nacos 数据源**：本机演练已证明 `--spring.datasource.url` 命令行覆盖会被 Nacos 配置覆盖，用参数"指到别的库"是无效的（对照实验见证据文档 §5.1）。

> **漏做本步的后果（开发环境 2026-09-23 实际发生）**：启动失败并报
> `IllegalStateException: Invalid default Flow resolution for type 'browser': flow_definition_hash_mismatch`
> （`stored=f1f3bf9c…` ≠ `calculated=8ca025fc…`）。补救即按上面 report → apply → 复验的顺序执行，随后启动正常；完整故障处置、处置前后摘要对照见[发布文档](passkey-2fa-mfa-release-plan-20260923.md)「阶段 C 常见故障与处置」。

> **默认路径是 `0039`（纯 SQL），上面这套工具命令是兜底**：见本文件 0039 段。只有在
> 0039 守卫中止（存在租户自定义 Flow、或图结构/元数据漂移）时才使用工具，否则不需要运行 java 进程。

postcheck：两表 `action` 列均不存在；`sys_platform_flow_definition` 的摘要与重算后值一致；清理 Flow 解析缓存。

回滚：0036 专用回滚脚本已移除；恢复列并按 `route_directive` 回填只能依赖执行前可恢复备份，回退到阶段 1 之前的版本还须同时恢复摘要快照。

### 0037-flow-edge-waiting-directive-precheck-mysql.sql（只读门禁）

- SHA-256（前 16 位）：`2bdd268023042fdb`

在部署含 `WAITING` 退役的版本**之前**执行；预检 2/3 与末尾汇总必须为空（`mismatch = 0`）。非空时按 `docs/migration/12-flow-waiting-outcome-retirement-runbook.md` 整改，**不要**裸 SQL 改写 `route_directive`（计入摘要，裸改会触发 `definitionHashMismatch`）。

### 0038-drop-application-endpoint-mysql.sql

- SHA-256（前 16 位）：`464ac59439ef45b4`

postcheck：`sys_application_endpoint` 不存在。

### 0039-flow-content-hash-alignment-mysql.sql（**默认的摘要对齐路径**）

- SHA-256（前 16 位）：`96cf6268c63a0755`（提交后仍以仓库当前文件为准，发布单请用 `shasum -a 256` 现场核对）
- 执行位置：`0036` 之后、**启动新版本之前**（放在 `0038` 之后执行也行）

作用：把 5 个平台默认 Flow（`browser-default` / `direct-grant-default` / `social-login-default` /
`oauth2-client-login-default` / `oidc-client-login-default`，各 version 1）的 `content_hash`
收敛到 `0036` 之后的当前算法值，等价于一次 `FlowContentHashRecalculationService` 重算。

```bash
docker exec -i <mysql> mysql -uroot -p*** --default-character-set=utf8mb4 <db> \
  < scripts/sql/spark-iam-migration/mysql/0039-flow-content-hash-alignment-mysql.sql
```

precheck（脚本内置，异常非空即硬中止、不写入）：

| 检查 | 判定 |
| --- | --- |
| `TENANT_CUSTOM_PRESENT` | `tenant_flow_definition` 存在 PUBLISHED/RETIRED 行 → 改用离线工具 |
| `UNEXPECTED_PLATFORM_DEFINITION` | 常量表之外的已发布/已退役平台定义 → 人工确认 |
| `MISSING_PLATFORM_DEFINITION` | 常量表中的定义缺失或状态不支持 → 人工确认 |
| `METADATA_DRIFTED` | `flow_type`/`display_name`/`description` 与常量表不符 → 人工确认 |
| `GRAPH_FINGERPRINT_DRIFTED` | 执行行/结果边/组的结构指纹不符 → 人工确认 |
| `UNEXPECTED_STORED_HASH` | stored 既非历史算法值也非当前值 → 人工确认 |

postcheck：输出 5 行，`result` 全部为 `ALIGNED`，且无 `POSTCHECK_FAILED` 行。

执行后：清理 `*spark-iam:flow:*` 缓存（`0036` 门禁要求）；然后启动新版本，日志不应再出现
`Invalid default Flow resolution` / `Flow definition content hash mismatch`。

回退：脚本尾部注释内含把 5 个定义写回历史算法值的 `UPDATE`（仅用于还原到"重算前"状态，
还原后应用会因摘要不匹配无法启动）。重复执行幂等（UPDATE 命中 0 行）。

> 状态与验证：演练库 `apollo_dev_admin` / `apollo_test_admin`（`0019→0038` 一次性回归结果）上由漂移态
> 对齐为 5 个 `ALIGNED`，重复执行命中 0 行；负例（删除 1 条边、插入 1 条租户自定义定义）均在预检阶段
> 中止且未写入。**Kingbase 暂无对应脚本**（其 0020–0038 线路未执行），届时需补 `0039-…-kingbase.sql`。

---

## 3. 执行后总校验（一次性跑完）

```sql
SELECT 'tables' k, CAST(COUNT(*) AS CHAR) v FROM information_schema.tables WHERE table_schema = DATABASE()
UNION ALL SELECT 'passkey_tables', CAST(COUNT(*) AS CHAR) FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name IN
    ('sys_passkey_credential','sys_webauthn_challenge','sys_user_verification_credential',
     'sys_recovery_code','sys_verification_challenge','sys_application_verification_policy')
UNION ALL SELECT 'sys_user_mfa_dropped', IF(COUNT(*)=0,'OK','RESIDUE') FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_user_mfa'
UNION ALL SELECT 'hash101', content_hash FROM sys_platform_flow_definition WHERE id = 101
UNION ALL SELECT 'action_cols', IF(COUNT(*)=0,'dropped OK','RESIDUE') FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name IN ('sys_platform_flow_edge','tenant_flow_edge')
    AND column_name = 'action'
UNION ALL SELECT 'site_domain', IF(COUNT(*)=0,'dropped OK','RESIDUE') FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name='sys_application_client' AND column_name='site_domain'
UNION ALL SELECT 'endpoint_table', IF(COUNT(*)=0,'dropped OK','RESIDUE') FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name='sys_application_endpoint'
UNION ALL SELECT 'tenant_passkey_config', IF(COUNT(*)=1,'OK','MISSING') FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name='tenant_passkey_config';
```

期望：最终 **106 张表**；上述 `RESIDUE`/`MISSING` 均不出现。本轮演练结论（`127.0.0.1:3340`）：dev/test 两库均满足。

摘要对齐复核（`0039` 之后、启动新版本之前）：

```sql
SELECT flow_key, version, status, content_hash,
       CASE flow_key
         WHEN 'browser-default'             THEN '8ca025fcccaf2c9ffd98ca6fbccda78417f22f061d69bdf33253bb6a5c61c4fd'
         WHEN 'direct-grant-default'        THEN '28df33ffd0c4dd2fc917a125151d0f71e14a177048417bc1b29f8b14474f9b38'
         WHEN 'social-login-default'        THEN '7d3a0ebbd0764310e7df7549e469b3b5ca4a8f2d79dd8f56556698e307331125'
         WHEN 'oauth2-client-login-default' THEN 'e80edb6fe27ee74dc977791c2a43fae5b267a6e8c8d71aeec1cf3080a37db8f4'
         WHEN 'oidc-client-login-default'   THEN '33c5d0fec684a01a4a5954fdc54e7b78e3b5f1ea3ea80c2af4f8a0efc52ee538'
       END AS expected_hash,
       IF(content_hash = CASE flow_key
         WHEN 'browser-default'             THEN '8ca025fcccaf2c9ffd98ca6fbccda78417f22f061d69bdf33253bb6a5c61c4fd'
         WHEN 'direct-grant-default'        THEN '28df33ffd0c4dd2fc917a125151d0f71e14a177048417bc1b29f8b14474f9b38'
         WHEN 'social-login-default'        THEN '7d3a0ebbd0764310e7df7549e469b3b5ca4a8f2d79dd8f56556698e307331125'
         WHEN 'oauth2-client-login-default' THEN 'e80edb6fe27ee74dc977791c2a43fae5b267a6e8c8d71aeec1cf3080a37db8f4'
         WHEN 'oidc-client-login-default'   THEN '33c5d0fec684a01a4a5954fdc54e7b78e3b5f1ea3ea80c2af4f8a0efc52ee538'
       END, 'ALIGNED', 'NOT_ALIGNED') AS result
FROM sys_platform_flow_definition WHERE version = 1 ORDER BY id;
```

期望：5 行全部 `ALIGNED`。可在 `0039` 执行后再跑一次做双重确认（幂等）。

---

## 4. 注意事项汇总

| 项 | 说明 |
| --- | --- |
| `0020` | 不可回滚；失败按"恢复备份表 → 修正 → 重导基线到 0019 → 重试"处理 |
| `0027` | 执行后必须清理 Flow 解析缓存（`*spark-iam:flow:*`） |
| `0034` | 表建好后需人工导入租户 RP 行，否则 Passkey fail-closed；RP 基线直接取 `apollo.deployment.browser-origin` 主域（见 §2 表） |
| `0035` | 仅在回滚窗口结束后执行 |
| `0036` | 先确认摘要已收敛（默认由 `0039` 完成）再删列；删列后清理缓存 |
| `0039` | 摘要对齐的**默认**路径（纯 SQL，仅平台默认定义）；执行位置在 `0036` 之后、启动新版本之前；存在租户自定义 Flow 或守卫中止时改用离线工具；执行后清缓存；幂等可重跑 |
| `0037` | 只读门禁，须在部署 WAITING 退役版本前清零 |
| 环境差异 | dev/test 的 `verification.encryption-key` 缺失与 `totp-enrollment.encryption-key` 退役键位**已修正并发布到各自 Nacos**（2026-09-23，发布后导出与 `temp/apollo-user-iam-{dev,test}.yaml` 逐字节一致）；**`tenant_passkey_config` RP 行仍未导入**（Passkey 当前 fail-closed） |
| 基线差异 | dev 源库 `sys_users.username` 仍为 `varchar(50)`，test 为 `varchar(128)`；与 0020–0038 无关，但需单独确认 dev 历史执行完整性 |

## 5. 回滚方案

| 范围 | 方案 |
| --- | --- |
| 0020 | 无自动回滚；恢复发布前备份（`sys_application_mfa` 备份表 + 全量转储） |
| 0021 / 0025 / 0027 | 按各脚本头部"反向回滚"段落改回目标值并恢复摘要；0021/0025/0027 摘要回滚需与 Flow 定义发布态一致 |
| 0022 / 0026 / 0029 / 0033 | `DROP COLUMN`（0033 需先确认应用版本仍支持历史值） |
| 0024 / 0034 | 删表需人工确认无在用行 |
| 0028 / 0030 / 0031 | 按脚本注释恢复原值与注释；0031 需手工移除 `passkey` |
| 0032 | 先确认每个 `(tenant_id, user_handle)` 只剩一行，再加回唯一键 |
| 0035 | 无自动回滚；使用发布前备份 |
| 0036 | 专用回滚脚本已移除；使用执行前可恢复备份 + 摘要快照 |
| 0038 | 无回滚资产（表为派生副本），需要时由发布包重建 |
| 0039 | 脚本尾部内置回退 `UPDATE`（写回历史算法值）；还原后应用会因摘要不匹配无法启动，仅在需要还原到"对齐前"状态时使用 |
