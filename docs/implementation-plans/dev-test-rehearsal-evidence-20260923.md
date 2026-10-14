# 开发测试演练证据（R0–R8 执行记录）

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

- 日期：2026-09-23
- 执行依据：[dev-test-rehearsal-plan-20260923.md](dev-test-rehearsal-plan-20260923.md)
- 演练库实例：`127.0.0.1:3340`（容器 `mysql57`，MySQL 5.7.44），仅演练用，可自由回滚
- 源库转储：`/Users/zhouxinlei/Desktop/deploy/apollo_dev_admin.sql`、`apollo_test_admin.sql`（源库 `172.16.200.248:3306`，MySQL 5.7.26）
- 结论摘要：**R0–R4、R7 的仓库侧已执行并留证；R5 仅在本地环境取得运行期证据，部署/灰度/多节点/Kingbase 未验证；R6 真机无证据，全部标记「未验证」**

状态取值：已验证 / 未验证 / 阻塞 / 不适用。

---

## R0 演练库与本地配置基线确认

### 0.1 演练库进度

```bash
docker exec mysql57 mysql -uroot -p*** -N -e "
SELECT table_schema, table_name FROM information_schema.tables
WHERE table_schema IN ('apollo_dev_admin','apollo_test_admin')
  AND (table_name LIKE '%migration%' OR table_name LIKE '%passkey%'
       OR table_name LIKE '%webauthn%' OR table_name LIKE '%tenant_passkey%')"
```

输出摘要：

| 库 | 表数量 | 0019 产物 `sys_protected_field_migration_failure` | 0020+ 产物（passkey/webauthn/tenant_passkey_config） |
| --- | --- | --- | --- |
| `apollo_dev_admin` | 99 | 存在 | **均不存在** |
| `apollo_test_admin` | 99 | 存在 | **均不存在** |

补充证据：转储的 `CREATE TABLE` 清单与迁移前库表清单逐行一致（`diff` 无差异），说明转储本身就是 **0019 状态基线**，无需在 test 库"补齐 0001–0019"。

结论：**dev 与 test 处于同一进度（0019）**。计划中"`apollo_test_admin` 进度待确认"已确认为与 dev 相同。

### 0.2 `authorization-server/src/main/resources/temp/` 三份镜像

| 文件 | 字节 | SHA-256 |
| --- | --- | --- |
| `apollo-user-iam-local.yaml` | 4669 | `aea3b136…c9ae` |
| `apollo-user-iam-dev.yaml` | 4650 | `2b2f9a3e…6bea` |
| `apollo-user-iam-test.yaml` | 4505 | `0fca50d0…2695` |

三份文件均存在且内容完整；dev/test 之间仅环境固有差异（`web-issuer`、BFF cookie 名、SSO cookie 名、`provider-id`、`allowed-http-redirect-uri-hosts`）。与**实际 Nacos** 的一致性核对见 R4，结果为三份快照均与实际配置逐字节一致。

---

## R1 构建与静态验证

| # | 命令 | 结果 |
| --- | --- | --- |
| 1.1 | `cd spark-iam && export JAVA_HOME=$(/usr/libexec/java_home -v 1.8) && mvn -o install -DskipTests` | **BUILD SUCCESS**（全部模块 SUCCESS，0.67s 建图 + 5.7s 完成） |
| 1.2 | `cd apollo-user-center && mvn -o test -pl authorization-server` | **BUILD SUCCESS**；`Tests run: 1264, Failures: 0, Errors: 0, Skipped: 1` |
| 1.3 | `cd apollo-user-web && git checkout feat-passkey && pnpm install && pnpm run type-check` | 分支 `feat-passkey`（`b77b9f0`）；install exit 0；`vue-tsc --noEmit --skipLibCheck` exit 0 |
| 1.4 | `pnpm exec vitest run` | `Test Files 29 passed (29)`、`Tests 134 passed (134)` |

备注：计划允许的"已知 golden vector 失败"本轮**未出现**，1.2 无失败用例。

---

## R2 SQL 迁移 0020–0038 演练

### 2.1 执行方式

每步先读取脚本文本，再执行 `docker exec -i mysql57 mysql … < 脚本`，逐个记录 precheck 与脚本内置 postcheck 输出（`PRECHECK_FAILED` / `POSTCHECK_FAILED` 标记行）。执行前对 `apollo_dev_admin`、`apollo_test_admin` 各做一次全量可恢复转储（`/tmp/rehearsal/dev-before-R2.sql`、`test-before-R2.sql`）。

`0020` 按要求先备份不可回滚对象：`bak_20260923_sys_application_mfa`（dev 3 行、test 29 行），并单独确认 `sys_user_mfa` 行数为 0（DROP 无数据损失）。

### 2.2 逐步结果（apollo_dev_admin）

| 序号 | 脚本 | precheck | 执行 | postcheck |
| --- | --- | --- | --- | --- |
| 1 | 0020-authentication-passkey-cutover | `sys_application_mfa` 3 行、`sys_user_mfa` 0 行、策略表不存在 | EXIT=0 | `pending_webauthn_challenge=0`、`invalid_verification_policy=0`；6 张新表建立、`sys_user_mfa` 已删除、策略迁移 3 行 |
| 2 | 0021-flow-2fa-task-alignment | 1002=`mfa/mfa/mfa-condition`、1005=`direct-grant-mfa`、hash=历史值、旧节点边 8 条 | EXIT=0 | 无异常行；审计查询显示 1002→`verification`、1005→`verification/REQUIRED` |
| 3 | 0022-application-client-minimum-acr | 表存在、目标列不存在 | EXIT=0 | 列 `minimum_acr_value` 存在，非空行 0 |
| 4 | 0023-webauthn-verification-purpose | 表/列存在 | EXIT=0 | 列注释含 `VERIFICATION` |
| 5 | 0024-flow-group-definition | 两张执行表存在 | EXIT=0 | `sys_platform_flow_group`、`tenant_flow_group` 建立 |
| 6 | 0025-flow-default-group-seed | 组表存在、1002 处于任务级条件态 | EXIT=0 | 组 `secondary-verification` 建立、1002 条件清理、hash 收敛 |
| 7 | 0026-application-client-acr-loa-map | 表存在 | EXIT=0 | 列 `acr_loa_map` 存在 |
| 8 | 0027-flow-browser-authentication-seed | 101 hash=0025 值、无 authentication 行 | EXIT=0 | 执行行 1000 + 3 条边建立 |
| 9 | 0028-verification-policy-legacy-target-acr-cleanup | 策略表存在 | EXIT=0 | 历史别名清零，3 行收敛为 `urn:spark-iam:acr:mfa` |
| 10 | 0029-verification-policy-enrollment-guidance | 策略表存在 | EXIT=0 | 引导文案/跳转两列建立 |
| 11 | 0030-webauthn-challenge-table-comment | 表存在 | EXIT=0 | 表注释=`WebAuthn挑战记录` |
| 12 | 0031-tenant-login-policy-passkey | 登录方式均为 `password`，无异常段 | EXIT=0 | 2 行变为 `password,passkey` |
| 13 | 0032-passkey-multi-credential | 唯一键存在 | EXIT=0 | `uk_passkey_tenant_user_handle` 删除、`idx_passkey_tenant_rp_handle` 保留 |
| 14 | 0033-public-registration-user-type | 策略表存在、无新旧角色冲突 | EXIT=0 | 列建立、`self_registered` 用户/角色清零 |
| 15 | 0034-tenant-passkey-config | `tenant_info` 存在 | EXIT=0 | 表 + 唯一键建立；缺行清单（信息项）返回 `330300`、`master` |
| 16 | 0035-drop-application-client-site-domain | 列存在（取值分布 3 行） | EXIT=0 | 列删除 |
| 17 | **0036-flow-edge-drop-action** | 见 §2.3 缺陷 | **第 1 次 EXIT=1，修复后 EXIT=0** | 两表 `action` 列删除 |
| 18 | 0037-flow-edge-waiting-directive-precheck | 只读 | EXIT=0 | 无 `WAIT_FOR_RESUME`/`WAITING` 残留（mismatch=0） |
| 19 | 0038-drop-application-endpoint | — | EXIT=0 | `sys_application_endpoint` 删除 |

汇总校验（19 步全部执行后一次跑完）：

```
0020 表 6 张 / sys_user_mfa dropped OK / policy rows 3
0021+0027 hash101 = f1f3bf9ccf67180667ecb1c466a9d336eee501557a74a7a59883c31e16064aec
0022 minimum_acr_value OK / 0023 purpose 注释含 VERIFICATION / 0024 组表 2 张 / 0025 组种子 1 行
0026 acr_loa_map OK / 0027 exec1000 edges=3 / 0028 别名 OK / 0029 两列 OK
0030 表注释 WebAuthn挑战记录 / 0031 password,passkey（2 租户） / 0032 唯一键 dropped OK
0033 registration_user_type OK / 0034 tenant_passkey_config OK / 0035 site_domain dropped OK
0036 action cols dropped OK / 0037 waiting residue 0 / 0038 endpoint dropped OK
```

### 2.3 SQL 修正记录（原始错误 → 分析 → 修改 → 重试）

**原始错误**

```
$ docker exec -i mysql57 mysql … apollo_dev_admin < 0036-flow-edge-drop-action-mysql.sql
ERROR 1109 (42S02) at line 43: Unknown table 'view_table_usage' in information_schema
```

**分析**

`information_schema.VIEW_TABLE_USAGE` 自 MySQL 8.0 才提供；本机演练实例为 5.7.44（`SHOW TABLES FROM information_schema LIKE '%VIEW%'` 仅返回 `VIEWS`），而源库为 5.7.26。因此该视图检查在 MySQL 5.7 全线不可用，任何 5.7 环境执行 0036 都会在预检阶段中止（Kingbase 版使用 `view_table_usage` 属 PG 原生视图，不受影响）。

**修改**

`scripts/sql/spark-iam-migration/mysql/0036-flow-edge-drop-action-mysql.sql` 预检 2 的视图引用检查改为 MySQL 5.7 兼容写法，并在注释中记录原因与"偏保守匹配"取舍：（旧脚本集已废弃）

```sql
SELECT 'PRECHECK_FAILED' AS anomaly,
       CONCAT('view references ', views.TABLE_SCHEMA, '.', views.TABLE_NAME) AS target_object
FROM information_schema.VIEWS views
WHERE views.TABLE_SCHEMA = DATABASE()
  AND (views.VIEW_DEFINITION LIKE '%sys_platform_flow_edge%'
       OR views.VIEW_DEFINITION LIKE '%tenant_flow_edge%');
```

**重试结果**

dev 库重跑 EXIT=0：预检输出 `action_column_present`（两表）与 `action_value_distribution`（`CONTINUE=32`、`TERMINATE=31`），无 `PRECHECK_FAILED`/`POSTCHECK_FAILED`，两表 `action` 列删除成功。test 库与 R3 一次性回归中该脚本同样通过。

### 2.4 apollo_test_admin

dev 全部通过后，在 test 库从同一进度（0019）继续执行 0020–0038：19 个脚本 **EXIT=0**，异常标记扫描为 0，postcheck 全绿（`verification_policy_rows=29`、`policy_acr_mfa=29`、`roles_renamed=15`、`login_methods_passkey=15`、`hash101` 与 dev 一致等）。

---

## R3 SQL 修正后全量回归

### 3.1 基线重导

```bash
docker exec mysql57 mysql -uroot -p*** -e "DROP DATABASE apollo_dev_admin; CREATE DATABASE apollo_dev_admin DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"
docker exec -i mysql57 mysql -uroot -p*** --default-character-set=utf8mb4 apollo_dev_admin < /Users/zhouxinlei/Desktop/deploy/apollo_dev_admin.sql
# 结果：99 张表；users=12、roles=13、login_policy=2、flow_edge=60、flow_execution=20、flow_definition=5、app_mfa=3、has_0020=0
```

### 3.2 计划执行顺序的偏差说明（重要）

计划 R3 第 2 步写"一次性顺序执行全部已修正的 `0001`–`0038`"。实测**不可行**，原因是转储本身就是 0019 状态基线（§0.1），在它之上重放历史脚本会撞既有结构：

```
0001 → ERROR 1060 Duplicate column name 'scene'
```

随后的重放安全性探针（把 0001–0019 在 0019 基线上以 `--force` 继续执行，记录每个脚本的失败）显示：

| 脚本 | 在 0019 基线上可重放 | 失败信息 |
| --- | --- | --- |
| 0001 | 否 | `Duplicate column name 'scene'`、`Duplicate key name 'uk_sys_application_mfa_app_scene'` |
| 0003 | 否 | `Table 'sys_third_login_user' already exists` 等 3 处 |
| 0009 | 否 | `Table 'sys_protected_field_reveal_audit' already exists` |
| 0012 | 否 | `Duplicate key name 'uk_sys_users_tenant_username'` 等 2 处 |
| 其余 15 个（0002/0004–0008/0010/0011/0013–0019） | 是 | — |

因此本轮把 R3 的回归口径落实为**"干净 0019 基线 + 修正后的 0020–0038 一次性顺序执行"**（0001–0019 的产物已包含在基线中，R0 已用表清单逐行比对证明）。真实环境执行时同样应以 0019 为起点，**不得**从 0001 重放。

### 3.3 全量回归结果

dev：0020 → 0038 顺序执行，19 个脚本全部 **EXIT=0**，异常标记扫描 0 行；最终 **106 张表**，postcheck 一次跑完全部通过（6 张 Passkey/验证表、`sys_user_mfa`/`sys_application_endpoint` 已删、`site_domain`/`action` 列已删、组种子与执行行 1000/3 条边在位、`waiting residue=0`）。

test：删库重导后同样一次性通过，同为 **106 张表**、postcheck 全绿（差异仅在数据行数，如策略 29 行、passkey 租户 15 个）。

### 3.4 schema 对照结论

本轮曾导出 dev/test schema 快照进行结构对照，快照已在后续清理，不再作为仓库产物保留。两份快照 `diff` 差异共 44 行，全部为 dump 头尾时间戳、环境库名与 `AUTO_INCREMENT` 计数，**唯一的真实结构差异**是 `sys_users.username`：dev 基线为 `varchar(50)`，test 基线为 `varchar(128)`。

**基线漂移项**：`0007-binhub-username-normalization` 第 150 行会执行 `ALTER TABLE sys_users MODIFY COLUMN username VARCHAR(128)`，test 源库已生效、dev 源库未生效。此项与 0020–0038 无关（本轮脚本不触碰该列），但说明 dev 源库的 0001–0019 历史执行并不完整，真实 dev 环境执行前需单独确认。

---

## R4 Nacos / 本地配置核对

### 4.1 三类输入与"实际值"来源

本轮把**实际 Nacos 配置**导出后与 temp 快照逐字节比对（只读导出，未写 Nacos）：

| 环境 | Nacos 地址 / 命名空间 | dataId | 导出时与 temp 快照 | 当前 temp 快照状态 |
| --- | --- | --- | --- | --- |
| local | `127.0.0.1:8848` / `998b79c4…`（本地环境） | `apollo-user-iam.yaml` | **逐字节一致**（`aea3b136…`） | 未改动（本身即目标形态） |
| dev | `172.16.200.201:8848` / `998b79c4…` | `apollo-user-iam.yaml` | **逐字节一致**（改前 `2b2f9a3e…`） | **已发布**：发布后重新导出与快照逐字节一致（`55dace41…`） |
| test | `172.16.200.201:8848` / `0bf9ceab…` | `apollo-user-iam.yaml` | **逐字节一致**（改前 `0fca50d0…`） | **已发布**：发布后重新导出与快照逐字节一致（`b76c3b95…`） |

导出备份保留在 `/tmp/rehearsal/nacos-{local,dev,test}-apollo-user-iam.yaml`（即**变更前**的实际 Nacos 内容，回退用）；变更后导出为 `/tmp/rehearsal/nacos-after-{dev,test}.yaml`。

发布后核对（2026-09-23，环境负责人执行变更）：

| 环境 | 变更前 → 变更后 差异 | 解析后关键值 |
| --- | --- | --- |
| dev | 仅在 `flow.session` 后新增 8 行（`passkey.max-credentials` + `verification.encryption-key`）+ 把 `totp-enrollment.encryption-key` 换成 `ttl`/`max-attempts` | `passkey={'max-credentials': 10}`、`verification.encryption-key` 44 字符、`totp={'enabled': True,'ttl':'5m','max-attempts':5}`、`passkey.clients` 不存在 |
| test | 同上（注释中主域为 `apollo-test`） | 同上 |

另核对各环境 `apollo-user-center.yaml`（应用 dataId）：均不含 `spark-iam`/`passkey`/`verification` 相关键，本次收敛范围集中在 `apollo-user-iam.yaml`。

### 4.2 逐项核对

| # | 配置键 | 预期 | local | dev | test | 判断 |
| --- | --- | --- | --- | --- | --- | --- |
| 4.1 | `spark-iam.enabled` | `true` | `true` | `true` | `true` | 通过 |
| 4.2 | `spark-iam.authorization-server.production-mode` | 本地可 `false` | `false` | `false` | `false` | 通过（dev/test 同为 `false`，见风险项） |
| 4.3 | `spark-iam.authorization-server.issuer` | 实际地址 | `${server-issuer}`→`http://localhost:3000/api` | `${server-issuer}`→`…apollo-dev.svc.cluster.local/api` | `${server-issuer}`→`…apollo-test…/api` | 通过（与运行时 discovery 实测一致） |
| 4.4 | `key-mode` | `provided` | `provided` | `provided` | `provided` | 通过 |
| 4.5 | `storage-mode` | `redis` | `redis` | `redis` | `redis` | 通过 |
| 4.6 | `allow-legacy-secret` | `false` | `false` | `false` | `false` | 通过 |
| 4.7 | `pkce-policy` | `s256-only` | `s256-only` | `s256-only` | `s256-only` | 通过（运行时 `code_challenge_methods_supported=['S256']`） |
| 4.8 | `mfa-resend-cooldown` | ≥5s | 未配置 | 未配置 | 未配置 | 通过：键名为 `spark-iam.authorization-server.mfa-resend-cooldown`，代码默认 `60s`，未配置即取默认 |
| 4.9 | `spark-iam.flow.session.storage-mode` | `redis` | `redis` | `redis` | `redis` | 通过 |
| 4.10 | verification / TOTP 键 | 按代码契约、键位与 local 对齐 | `spark-iam.verification.encryption-key` 已配；`totp-enrollment.ttl=5m`、`max-attempts=5` | 原缺 `verification.encryption-key`、且 `totp-enrollment.encryption-key` 为退役键位；**已按 local 形态修正并发布** | 同 dev | **通过（dev/test 已发布，键位与取值与 local 对齐）** |
| 4.11 | `web-issuer` | 前端交互页地址 | `http://localhost:3000` | `http://apollo-user-web.apollo-dev.svc.cluster.local` | `http://apollo-user-web.apollo-test.svc.cluster.local` | 通过 |

键位依据（代码侧核实）：

- `spark-iam.authorization-server` → `AuthorizationServerConfigurationSettings.mfaResendCooldown`（默认 `Duration.ofSeconds(60)`）。
- `spark-iam.verification.encryption-key` → `VerificationSecretEncryptionService` 的 `@Value("${spark-iam.verification.encryption-key:}")`；缺失时 TOTP/短信绑定与校验 fail-closed。
- `spark-iam.authorization-server.totp-enrollment` → `TotpEnrollmentProperties` 只绑定 `enabled`/`ttl`/`max-attempts`；类注释明确"待确认绑定材料的加密不再单独配置密钥，共用 `spark-iam.verification.encryption-key`"。因此 dev/test 的 `totp-enrollment.encryption-key` 是**已退役键位**（宽松绑定会忽略），同时两个环境**整体缺少** `spark-iam.verification.encryption-key`。

### 4.3 Passkey 收敛口径

| 项 | 结果 |
| --- | --- |
| `spark-iam.passkey.clients` 是否仍存在 | **三环境均不存在**（local 已退役；dev/test 无 `passkey` 段）→ 无 Nacos 迁移残留需删除 |
| `spark-iam.passkey.max-credentials` | local `10`；dev/test 未配置 → 取代码默认 `10`（可接受，建议显式补齐） |
| RP 基线口径 | **RP 基线直接读取 `web-issuer`**：`rp_id` = `web-issuer` 的 host，`origins` = `web-issuer` 的精确 origin；由 `DeploymentTrustedDomains`（权威源即 `web-issuer`）在解析时校验，同时支撑 `allowedPlainHttpRedirectHosts`、`ApolloDeploymentTrustedDomainValidator` |
| RP 配置来源 | 已落到 `tenant_passkey_config`（0034）；本地库 15 行，`master` = `enabled=1, rp_id=localhost, origins=http://localhost:3000` —— 与 local 的 `web-issuer=http://localhost:3000` 完全对应 |
| dev/test RP 行 | R 基线值：dev `rp_id=apollo-user-web.apollo-dev.svc.cluster.local`、`origins=http://apollo-user-web.apollo-dev.svc.cluster.local`；test 对应 `apollo-test`。演练库（0034 后）**仍为 0 行** → 真实环境按此基线导入租户行，否则 Passkey fail-closed |

### 4.4 dev/test 本地配置修正（已完成，按 local 目标形态）

按确认口径"RP 基线读取 `web-issuer`、密钥与 local 一致"，`temp/apollo-user-iam-dev.yaml` 与 `temp/apollo-user-iam-test.yaml` **已按 local 形态修正**，两份文件均通过 YAML 解析校验：

```diff
   flow:
     session:
       storage-mode: redis
       ttl: 5m
+  # Passkey RP 配置自 2026-09-18 起以数据库 tenant_passkey_config 为唯一来源；原 spark-iam.passkey.clients 段已退役。
+  # 本环境 RP 基线 = web-issuer 主域：rp_id = apollo-user-web.apollo-<dev|test>.svc.cluster.local，
+  # origins = http://apollo-user-web.apollo-<dev|test>.svc.cluster.local（由 DeploymentTrustedDomains 校验）。
+  passkey:
+    max-credentials: 10
+  verification:
+    # 密钥口径与 local 一致（同一把 Base64 AES 密钥）。
+    encryption-key: oxAcqZU45NANoafZ85D+BnWKCKe+upUE9qTPanPnzgU=

     mfa-enabled: true
     totp-enrollment:
       enabled: true
-      encryption-key: UdCBo29MxxX0Lry5lhknwFzJb6SOEBylnynJ6cVPvLM=   # 已退役键位
+      ttl: 5m
+      max-attempts: 5
```

修正后 dev/test 与 local 的剩余差异**仅为环境固有项**：`web-issuer`、BFF `cookie-name`、SSO `cookie.name`、`oauth2.clients.master.provider-id`、`allowed-http-redirect-uri-hosts`（以及 dev/test 各自的 RP 基线注释）。

**发布状态**：dev/test 已由环境负责人按上述增量发布（dev 命名空间 `998b79c4…`、test 命名空间 `0bf9ceab…`）。发布后重新导出核对：两份线上内容与本仓库快照**逐字节一致**（dev `55dace41…`、test `b76c3b95…`），差异集合仅为上述 2 处（另有行尾换行的无害差异）。本次发布仍由人工在 Nacos 侧执行，本任务未直接写入 Nacos。

---

## R5 Passkey 发布演练（阶段 0–11）

本机可验证的部分（阶段 0/1/2/4 与阶段 5.3、阶段 6 的本地可测子集）逐项取证；需要部署流水线、影子环境、Kingbase 实例或多节点的阶段标记为**未验证/阻塞**。

| 阶段 | 状态 | 证据 / 阻塞原因 |
| --- | --- | --- |
| 0 准备 | **部分验证** | 三仓分支与提交已记录（`apollo-user-center` `feat-passkey` `0f5c7bf7b`、`spark-iam` `feat-passkey` `f8558b1`、`apollo-user-web` `feat-passkey` `b77b9f0`）；0020 MySQL 脚本 SHA-256 归档（见 §7）；配置核对见 R4。**未做**：SparkIAM 构件版本号归档、前端私有 registry 凭据单独确认 |
| 1 预检 | **已验证（本地范围）** | 1.1–1.3 见 R1；1.5/1.6 由 `authorization-server` 1264 个用例覆盖（含路由契约与架构守卫）；`/oauth/interactions/resume` 为唯一交互提交入口由测试基线保证。**未做**：1.4 `dependency:tree` 归档、1.7 影子环境 |
| 2 备份 | **已验证（演练库范围）** | dev/test 全量转储（`/tmp/rehearsal/*-before-R2.sql`）；`sys_application_mfa` 快照表；**未做**：Kingbase 备份、发布包/Flow 定义快照、备份→恢复→启动演练 |
| 3 冻结与排空 | **不适用** | 演练库无线上流量，无旧版本实例可冻结/排空 |
| 4 执行 DDL | **已验证（MySQL）** | 0020 已在 dev/test 执行并留证（§2.2）；**Kingbase 版未执行**（无实例）；4.6 撤销旧可信设备未做 |
| 5 同批发布 | **仅本地启动项验证** | 本地以 `local` profile 启动 `apollo-user-center.jar`：`deployment trusted domain verified: primaryHost=localhost`、`Tomcat started on port(s): 8701`、`Started UserCenterApplication in 23.38 seconds`、Dubbo 消费者成功绑定 `DataProtectionDubboService`（`Available Invokers: 172.16.21.44:20881`）。启动日志无 ERROR。**未做**：真实部署、实例数与发布时间记录、前端同批发布 |
| 6 核心认证回归 | **部分验证（本地运行期契约）** | `GET /.well-known/openid-configuration` 200：`issuer=http://localhost:3000/api`、`code_challenge_methods_supported=['S256']`、`acr_values_supported=[pwd,mfa,mfa-strong]`；`GET /.well-known/jwks.json` 200；`GET /actuator/health` 200 且 `db/redis/nacosConfig/nacosDiscovery/sentinel` 全 `UP`；`GET /oauth/authorize`（合法 PKCE）→ 302 到 `http://localhost:3000/tenant/master/auth/login?interaction_id=…&csrf_token=…`；`code_challenge_method=plain` → 302 回 `redirect_uri?error=invalid_request`；`redirect_uri` 不匹配 → 400 `invalid_request`。**未做**：6.1–6.15 中的密码/多因素实际登录、短信/恢复码/社交/Consent/Token 交换、负例矩阵、日志审计抽样 |
| 7 真机验收 | **未验证** | 无设备与浏览器环境 |
| 8 多节点并发 | **未验证** | 单实例环境 |
| 9 USB / FIDO2 | **不适用（已定边界 DEFERRED）** | 与 T-26 一致 |
| 10 灰度与指标 | **未验证** | 无灰度环境与监控接入 |
| 11 Go / No-Go | **未验证** | 前置阶段未全部完成，本轮**不给 Go 结论** |

### 5.1 运行期启动项的一个附加发现（Flow 摘要重算前置）

`0036` 的执行门禁要求"阶段 1 已发布（摘要算法不再包含 `action`）且一次性重算入口已对全部定义执行完成"，仓库文档 `docs/migration/11-flow-edge-action-retirement-runbook.md` 给出了 `browser-default` v1 的摘要演进：`f1f3bf9c…`（历史种子值）→ `8ca025fc…`（当前算法值），`scripts/sql/flow-seed-digest-evolution.md` 也写明"库中值由 `FlowContentHashRecalculationService` 一次性重算入口收敛（0036 前置）"。

本轮尝试用离线工具（`--apollo.flow.content-hash.tool=report`）在演练库上直接核对摘要一致性，但**对照实验证明该方式在本装配下无效**：把 `spring.datasource.url`/`spring.datasource.hikari.jdbc-url` 指向不存在的库（`no_such_db_control`）后，工具仍返回 `platform: scanned=5, mismatched=0`，说明数据源覆盖被 Nacos 配置覆盖，工具始终读取本地库 `apollo_admin`（该库为 `8ca025fc…`、`mismatched=0`）。

因此：**演练库（dev/test）的 Flow 摘要一致性未验证**，属本轮明确遗留项，已列入 R7 真实环境执行清单的 `0036` 前置步骤（先 `report` 预演，再在维护窗口内 `apply`，最后启动新版本）。

---

## R6 真机验收

| # | 内容 | 状态 | 说明 |
| --- | --- | --- | --- |
| D-1 | 未绑定引导、切换器、Conditional UI | **未验证** | 无浏览器 + 测试账号的交互录制；仅有上述 API 级 302 证据 |
| D-2 | `ON_HIGH_ACR` 触发 | **未验证** | 需启用策略 + 真机；且 master 已定边界不配置 `minimum_acr_value` |
| D-3 | `mfa-strong` Passkey 第二因素 | **未验证** | 需 HTTPS origin + 真机；本地为 `http://localhost` |
| T-22 | macOS/iPhone/Windows/Android 逐平台 | **未验证** | 无设备信息与截图 |

无公网 HTTPS 的约束已按要求如实记录：本轮全部证据来自 `http://localhost`（本地回环），**不得**作为真机/生产验收依据。

---

## R7 SQL 修正定稿与真实环境交接

1. 修正脚本已写回 `scripts/sql/spark-iam-migration/mysql/0036-flow-edge-drop-action-mysql.sql`（§2.3）。（旧脚本集已废弃）
2. Kingbase 侧核查：`kingbase/0036-flow-edge-drop-action-kingbase.sql` 使用同一 `view_table_usage` 视图，但该视图在 PostgreSQL/Kingbase 原生存在，**无需同步修改**；其余 0020–0038 的 Kingbase 版未在本轮接触。
3. 真实环境执行清单原为 `docs/deploy/real-env-0039-execution-checklist-20260923.md`，该旧脚本执行清单已废弃；本服务脚本执行顺序以 `scripts/sql/v1/execution-manifest.json` 为准。
4. 真实环境 SQL 由人工执行，不在本任务范围。

**2026-09-23 补充（0039）**：开发环境执行 0020–0038 后出现
`Invalid default Flow resolution ... flow_definition_hash_mismatch`（`stored=f1f3bf9c…` ≠
`calculated=8ca025fc…`），即 0036 的摘要重算前置被跳过；先用离线工具收敛，随后把该动作固化为正式迁移步
`0039-flow-content-hash-alignment-mysql.sql`（默认路径，纯 SQL + 图结构指纹守卫），并在
`apollo_dev_admin`/`apollo_test_admin` 演练库完成对齐、幂等与两类负例（删边、插入租户自定义定义）
的验证。详见 §R5.1 与[发布文档](../deploy/passkey-2fa-mfa-release-plan-20260923.md)「阶段 C 常见故障与处置」。

**2026-09-23 补充（BFF 回调 `oidc_missing_nonce`）**：开发环境重建发布后登录仍在 `/bff/callback` 失败，
报 `OIDC authorization session does not contain a nonce for the consumed state`。定位为
`RedisBffSessionStore` 的授权会话载荷漏存 OIDC nonce（消费时用 7 参构造器重建，`session.nonce()` 恒为 null）；
该 store 因 `BffSessionStore extends OAuth2AuthorizationSessionStore` 而成为应用实际使用的会话存储，
故 `spark-iam.bff.storage-mode: redis` 的环境**每次登录都失败**，而内存实现与桩掉回调的单测掩盖了它。
修复：载荷补 `nonce` 字段并在 `from`/`consume` 往返，补回归测试（故意去掉持久化时按预期失败）。
`mvn -o test -pl user-web-bff` 132 项全绿；重建发布后登录成功。详见[发布文档](../deploy/passkey-2fa-mfa-release-plan-20260923.md) §2.8。

---

## R8 文档回填

| 文档 | 回填内容 |
| --- | --- |
| `execution-plan-20260923.md` | §2 E-2/E-3 状态、§4 D-1/D-2/D-3/D-5（T-22）状态 |
| `docs/deploy/passkey-2fa-mfa-rehearsal-checklist.md` | 阶段 0–11 checkbox 与证据/未验证说明 |
| spark-iam `docs/plans/2026-09-14-overall-implementation-task-list.md` | T-20/T-22 条目状态 |

---

## 附：关键产物与校验值

| 产物 | 路径 | 备注 |
| --- | --- | --- |
| dev 迁移前备份 | `/tmp/rehearsal/dev-before-R2.sql` | 0019 状态全量转储 |
| test 迁移前备份 | `/tmp/rehearsal/test-before-R2.sql` | 0019 状态全量转储 |
| Nacos 三环境导出 | `/tmp/rehearsal/nacos-{local,dev,test}-apollo-user-iam.yaml` | 与 temp 快照逐字节一致 |

`/tmp` 下的转储为演练临时产物，不随仓库提交；如需长期归档请由发布负责人转存。
