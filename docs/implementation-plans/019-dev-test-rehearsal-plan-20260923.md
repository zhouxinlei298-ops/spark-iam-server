# 开发测试环境部署与真机演练实施计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

- 日期：2026-09-23
- 状态：**已执行（R0–R4、R7 仓库侧完成；R5 部分、R6 未验证、R8 已回填）**
- 覆盖仓库：`apollo-user-center`、`spark-iam`、`spark-user-web`
- 前置：§1「立即执行」已全部完成并提交
- 演练库进度：`apollo_dev_admin` 与 `apollo_test_admin` 均已确认处于 **0019**（表清单与源转储逐行一致）
- 配置基线：`authorization-server/src/main/resources/temp/` 已保存本地、开发、测试三份 Nacos 镜像；local 已适配 Passkey 落库方案，dev/test 仍是 `spark-iam-migration` 分支口径，需在 R0/R4 显式核对
- 配套文档：
  - [现行专题：spark-iam-overall-implementation-plan-20261015](036-spark-iam-overall-implementation-plan-20261015.md)：主执行计划（§2 + §4）
  - [passkey-2fa-mfa-rehearsal-checklist.md](../deploy/passkey-2fa-mfa-rehearsal-checklist.md)：演练步骤清单（阶段 0–11）
  - [016-passkey-rp-config-and-trusted-domain-plan.md](016-passkey-rp-config-and-trusted-domain-plan.md)：RP 配置门禁
  - [当前事实与验收摘要](../verification/current-document-baseline-20261019.md)：**本轮执行证据（R0–R8 实际命令与输出摘要）**
  - `docs/deploy/real-env-0039-execution-checklist-20260923.md`（真实环境 0019 → 0038 人工执行清单）——**已废弃**，旧脚本目录不再存在；新脚本口径见 `scripts/sql/v1/execution-manifest.json`
  - [passkey-2fa-mfa-release-plan-20260923.md](../deploy/passkey-2fa-mfa-release-plan-20260923.md)：**发布文档（注意事项 + 分阶段实施步骤 + 验收标准）**

> 执行口径修正（2026-09-23）：R3「从原始转储重导干净基线后一次性执行 0001–0038」按字面**不可行**——原始转储本身即 0019 状态基线，重放 0001/0003/0009/0012 会因既有结构报错。实际执行为「干净 0019 基线 + 修正后的 0020–0038 一次性回归」，证据见证据文档 §3.2。

---

## 1. 演练库与配置基线

| 项目 | 值 |
|---|---|
| 基线转储（开发库） | `/Users/zhouxinlei/Desktop/deploy/apollo_dev_admin.sql` |
| 基线转储（测试库） | `/Users/zhouxinlei/Desktop/deploy/apollo_test_admin.sql` |
| 源库 | `172.16.200.248:3306` MySQL 5.7.26 |
| 演练实例 | `127.0.0.1:3340` |
| 账号 / 密码 | `root` / `zxl298828` |
| 已建库 | `apollo_dev_admin`（已执行至 0019）、`apollo_test_admin`（进度待确认） |
| 回滚策略 | 可自由回滚和演练，不影响生产 |
| MySQL 客户端 | 本机未装 `mysql` CLI；通过 Docker `mysql:5.7` 或其他工具连接 |

迁移脚本目录：

```
# 以下为已废弃的旧脚本目录（仓库中已不存在，仅作历史记录）
apollo-user-center/scripts/sql/spark-iam-migration/mysql/    （0001–0038）
apollo-user-center/scripts/sql/spark-iam-migration/kingbase/ （0001–0038）
```

演练完成后修正的 SQL 原写回上述目录；该目录已废弃，新脚本一律进入 `scripts/sql/v1/` 并登记 `scripts/sql/v1/execution-manifest.json`。

### 1.1 本地 Nacos 镜像基线

`authorization-server/src/main/resources/temp/` 中已准备：

| 文件 | 当前口径 | 演练用途 |
|---|---|---|
| `apollo-user-iam-local.yaml` | 已适配 Passkey RP 落库方案，`passkey.clients` 已退役 | 本地演练目标形态参照 |
| `apollo-user-iam-dev.yaml` | `spark-iam-migration` 分支口径的开发配置快照 | R4 与实际 Nacos 比对，生成开发环境增量 |
| `apollo-user-iam-test.yaml` | `spark-iam-migration` 分支口径的测试配置快照 | R4 与实际 Nacos 比对，生成测试环境增量 |

这些文件只是演练输入和变更前快照，不是运行期自动加载源；真实发布仍以环境 Nacos 为准。禁止未审核差异前直接覆盖 Nacos。若文件存在工作区与暂存区不一致，先单独审查并提交配置快照，避免后续引用半提交版本。

> 2026-09-23 更新：`apollo-user-iam-dev.yaml`、`apollo-user-iam-test.yaml` **已按 local 目标形态修正并发布到各自 Nacos**（补齐 `spark-iam.passkey.max-credentials` 与 `spark-iam.verification.encryption-key`（密钥与 local 一致）、把退役键位 `totp-enrollment.encryption-key` 换成 `ttl`/`max-attempts`），并注明本环境 RP 基线由 `web-issuer` 主域派生。发布后重新导出与快照**逐字节一致**（dev `55dace41…`、test `b76c3b95…`），diff 与核对见[当前事实与验收摘要](../verification/current-document-baseline-20261019.md)。

---

## 2. 待执行步骤总览

| 轮次 | 内容 | 前置 | 产出 |
|---|---|---|---|
| R0 | 演练库与本地配置基线确认 | — | 两个库迁移进度 + temp 配置版本与差异记录 |
| R1 | 构建与静态验证 | — | 各仓测试数量与结果 |
| R2 | SQL 迁移 0020–0038 演练 | R0, R1 | 每步 precheck/postcheck、修正记录 |
| R3 | SQL 修正后全量回归 | R2 全部通过 | 干净基线一次性通过、schema 快照 |
| R4 | Nacos / 本地配置核对 | R1 | 逐项配置值与判断 |
| R5 | Passkey 发布演练（阶段 0–11） | R2, R4 | 演练清单各阶段 checkbox |
| R6 | 真机验收 | R5 阶段 7 | 设备信息 + 结果 |
| R7 | SQL 修正定稿 + 交接清单 | R3 | 修正已提交、真实环境执行清单 |
| R8 | 文档回填 | R7 | 执行计划 + 演练清单 + 台账 |

---

## 3. 各轮次详细步骤

### R0：演练库与本地配置基线确认

```sql
-- 确认 0019 产物存在
SELECT table_name FROM information_schema.tables
WHERE table_schema = 'apollo_dev_admin'
  AND table_name LIKE '%migration_failure%';

-- 确认 0020 产物尚不存在
SELECT table_name FROM information_schema.tables
WHERE table_schema = 'apollo_dev_admin'
  AND table_name LIKE '%passkey%';

-- 确认 apollo_test_admin 进度
SELECT table_name FROM information_schema.tables
WHERE table_schema = 'apollo_test_admin'
  AND table_name LIKE '%migration_failure%';
```

- 记录 `apollo_dev_admin`：0019 产物存在？0020 产物不存在？
- 记录 `apollo_test_admin`：是否已执行至 0019？如未执行，补齐到与 dev 相同进度。

同时确认 `authorization-server/src/main/resources/temp/` 下三份 Nacos 镜像存在且内容完整，记录文件版本；local 作为 Passkey 落库后的目标形态参照，dev/test 作为 `spark-iam-migration` 分支迁移前快照。

---

### R1：构建与静态验证

| # | 命令 | 通过标准 |
|---|---|---|
| 1.1 | `cd spark-iam && export JAVA_HOME=$(/usr/libexec/java_home -v 1.8) && mvn -o install -DskipTests` | BUILD SUCCESS |
| 1.2 | `cd apollo-user-center && mvn -o test -pl authorization-server` | 通过（允许已知 golden vector 失败，标注） |
| 1.3 | `cd spark-user-web && git checkout feat-passkey && pnpm install && pnpm run type-check` | 通过 |
| 1.4 | `cd spark-user-web && pnpm exec vitest run` | 通过 |

记录各步测试数量与结果。

---

### R2：SQL 迁移 0020–0038 演练

在 `apollo_dev_admin` 上执行，从 0020 开始。

#### 迁移步骤清单

| 序号 | 脚本 | 不可回滚 | precheck | postcheck |
|---|---|---|---|---|
| 1 | 0020-authentication-passkey-cutover | **是** | 备份 `sys_application_mfa`、`sys_application_verification_policy` | Passkey 表已建、MFA 已迁移 |
| 2 | 0021-flow-2fa-task-alignment | 否 | — | Flow 任务已对齐 |
| 3 | 0022-application-client-minimum-acr | 否 | — | 列已加 |
| 4 | 0023-webauthn-verification-purpose | 否 | — | 列已修改 |
| 5 | 0024-flow-group-definition | 否 | — | 表已建 |
| 6 | 0025-flow-default-group-seed | 否 | — | 种子已写入 |
| 7 | 0026-application-client-acr-loa-map | 否 | — | 列已加 |
| 8 | 0027-flow-browser-authentication-seed | 否 | — | 种子已写入 |
| 9 | 0028-verification-policy-legacy-target-acr-cleanup | 否 | 旧值分布 | 清理完成 |
| 10 | 0029-verification-policy-enrollment-guidance | 否 | — | 列已加 |
| 11 | 0030-webauthn-challenge-table-comment | 否 | — | 注释已更新 |
| 12 | 0031-tenant-login-policy-passkey | 否 | — | 列已加 |
| 13 | 0032-passkey-multi-credential | 否 | — | 表/列已改 |
| 14 | 0033-public-registration-user-type | 否 | — | 列已加 |
| 15 | 0034-tenant-passkey-config | 否 | — | 表已建 |
| 16 | 0035-drop-application-client-site-domain | 否 | 列存在 | 列已删 |
| 17 | 0036-flow-edge-drop-action | 否 | action 值分布 | 列已删 |
| 18 | 0037-flow-edge-waiting-directive-precheck | 否 | 只读 | mismatch = 0 |
| 19 | 0038-drop-application-endpoint | 否 | 列存在 | 列已删 |

#### 执行规则

- 每步先读脚本内容，不盲目执行。
- precheck → 执行 → postcheck，每步记录。
- 失败时：分析 → 修正脚本 → 回滚到该步之前 → 重试。
- **0020 不可回滚**：失败时恢复备份表 → 修正脚本 → 重导基线到 0019 → 重试。
- 修正写回 `scripts/sql/spark-iam-migration/mysql/`，同步检查 Kingbase。（旧脚本集已废弃）
- 修正记录格式：原始错误 → 分析 → 修改内容 → 重试结果。

#### `apollo_test_admin`

- dev 库全部通过后，在 test 库上从当前进度继续执行相同脚本。
- 如 test 库进度落后（仍在基线），先补齐 0001–0019 再从 0020 开始。

---

### R3：SQL 修正后全量回归

0020–0038 全部通过后执行：

1. 删除 `apollo_dev_admin` → 从原始转储重新导入干净基线。
2. 一次性顺序执行全部已修正的 0001–0038。
3. 全量 postcheck（每个脚本关键断言一次跑完）。
4. 确认零错误、零跳过。
5. 导出 schema 快照并归档到发布证据。
6. `apollo_test_admin` 同理。

---

### R4：Nacos / 本地配置核对与收敛

R4 必须区分三类输入：`temp/apollo-user-iam-local.yaml` 是已适配 Passkey 落库方案的目标参照；`temp/apollo-user-iam-dev.yaml` 和 `temp/apollo-user-iam-test.yaml` 是 `spark-iam-migration` 分支口径的变更前快照；环境 Nacos 是实际发布配置来源。先导出并比对实际 Nacos，再生成各环境增量，不能把 dev/test temp 文件直接视为最终配置，也不能用 local 文件直接覆盖其他环境。

| # | 配置 key | 预期值 | 本地值 | 判断 |
|---|---|---|---|---|
| 4.1 | `spark-iam.enabled` | `true` | | |
| 4.2 | `spark-iam.authorization-server.production-mode` | 本地可 `false` | | |
| 4.3 | `issuer` | 实际地址 | | |
| 4.4 | `key-mode` | `provided` | | |
| 4.5 | `storage-mode` | `redis` | | |
| 4.6 | `allow-legacy-secret` | `false` | | |
| 4.7 | `pkce-policy` | `s256-only` | | |
| 4.8 | `mfa-resend-cooldown` | `>= 5s` | | |
| 4.9 | `flow.session.storage-mode` | `redis` | | |
| 4.10 | verification / TOTP 相关键 | 按当前代码契约配置，密钥按环境隔离 | | |
| 4.11 | `web-issuer` | 前端交互页地址；本地可为 `http://localhost:3000` | | |

Passkey 收敛口径：

1. `spark-iam.passkey.clients` 已退役；实际 Nacos 若仍存在，按 `0034` 口径迁移到 `tenant_passkey_config` 后删除。
2. Nacos 仅保留 `spark-iam.passkey.max-credentials`。
3. **RP ID 和 origins 基线直接读取 `web-issuer`**（`rp_id` = `web-issuer` 的 host，`origins` = `web-issuer` 的精确 origin）：local 为 `localhost` / `http://localhost:3000`，dev 为 `spark-user-web.apollo-dev.svc.cluster.local` / `http://spark-user-web.apollo-dev.svc.cluster.local`，test 为 `spark-user-web.apollo-test.svc.cluster.local` / `http://spark-user-web.apollo-test.svc.cluster.local`；内部 HTTP 域可保持 Cookie 非 Secure，不假设公网 HTTPS。
4. dev/test 的非 Passkey 差异单独列清单，区分演练阻塞项和后续配置漂移项。

变更 Nacos 前先导出备份；变更后重新导出 diff，并同步更新 temp 下的对应快照。

---

### R5：Passkey 发布演练

按 `docs/deploy/passkey-2fa-mfa-rehearsal-checklist.md` 阶段 0–11 全量执行。

| 阶段 | 内容 | 前置 |
|---|---|---|
| 0 | 准备（配置核对已在 R4 完成） | — |
| 1 | 预检（构建、路由契约） | R1 |
| 2 | 备份（演练库快照） | R2 |
| 3 | 冻结与排空 | 阶段 2 |
| 4 | SQL 0020 cutover 确认 | R2 已验证 |
| 5 | 发布（部署新版本） | 阶段 3 |
| 6 | 核心认证回归 | 阶段 5 |
| 7 | 真机验收 | 阶段 6 |
| 8 | 多节点并发 | 环境 |
| 9 | USB / FIDO2（跳过 DEFERRED） | — |
| 10 | 灰度与指标 | 阶段 7 |
| 11 | Go / No-Go | 全部 |

---

### R6：真机验收

| # | 内容 | 前置 | 记录 |
|---|---|---|---|
| D-1 | 未绑定引导、切换器、Conditional UI | 浏览器 + 测试账号 | 设备/浏览器/截图 |
| D-2 | `ON_HIGH_ACR` 触发 | 策略启用 | 同上 |
| D-3 | `mfa-strong` Passkey 第二因素 | HTTPS + 真机 | 同上 |
| T-22 | macOS/iPhone/Windows/Android 逐平台 | 对应设备 | 型号/OS/浏览器/结果 |

无证据的项标注「未验证」。

---

### R7：SQL 修正定稿 + 真实环境交接

1. 确认所有修正已写回仓库。
2. `git add` + `git commit`（不 push）。
3. 输出真实开发/测试环境执行清单：
   - 从 0019 起需执行的脚本文件名（按序）
   - 每个脚本的 precheck / postcheck SQL
   - 注意事项（0020 不可回滚、0036 需清缓存等）
   - 回滚方案
4. 真实环境 SQL 由人工执行，不在本任务范围。

---

### R8：文档回填

| 文档 | 回填内容 |
|---|---|
| `033-execution-plan-20260923.md` | §2 E-2/E-3 状态 + §4 D-1/D-2/D-3/T-22 |
| `docs/deploy/passkey-2fa-mfa-rehearsal-checklist.md` | 各阶段 checkbox 与证据 |
| spark-iam 任务台账 | 对应 T-xx 条目 |

---

## 4. 硬性规则

### 环境与构建

- `apollo-user-center` 构建必须显式 JDK 8。
- `spark-iam` 测试带 `-am`；假失败先 `mvn install` 再重试。
- `spark-user-web` 先 `git checkout feat-passkey`。
- 按仓库分别提交，只 commit 不 push。

### 演练库

- `127.0.0.1:3340` 仅用于演练，可自由回滚。
- 脚本修正写回仓库，不要只在数据库里改。
- 0020 不可回滚：失败时恢复备份 → 修正 → 重导基线到 0019 → 重试。
- 全量回归前必须从原始转储重新导入。

### 已定边界

- master 不配置 `minimum_acr_value`，allowlist 保持为空。
- USB / FIDO2 维持不做。
- 审计留存计划已设计完成、待实施，本轮不做。

### 先核实再动手

- 文档状态可能滞后；先核实再实施。
- 本地 origin 用 `http://localhost`；不要默认存在公网 HTTPS。

---

## 5. 交付要求

1. 每完成一步给出命令与输出摘要。
2. 阻塞项标注原因。
3. SQL 修正记录：原始错误 → 分析 → 修改 → 重试结果。
4. 真机无证据标「未验证」。
5. 按仓库分别提交（只 commit 不 push）。
6. 报告五段式：**已完成 / 未完成 / 风险 / 下一步 / 实际检查结果**。

---

## 6. 验收标准

- [x] R0：演练库当前状态有验证证据（dev/test 均 0019，temp 三份镜像与实际 Nacos 逐字节一致）
- [x] R1：三个仓库构建/测试通过（1264 / 134 用例，type-check 通过）
- [x] R2：0020–0038 每步有 precheck + postcheck（dev 逐步 + test 逐步，含 1 处脚本修正）
- [x] R3：干净基线全量回归一次性通过（口径修正为 0019 基线 + 0020–0038，两库 106 表）
- [x] R3：最终 schema 快照已归档（仓库内快照已于后续清理）
- [x] R4：Nacos 配置逐项核对完成（local/dev/test 实际导出比对 + 增量清单）
- [x] R5：演练清单阶段 0–11 全部有记录（阶段状态逐项登记，含未验证原因）
- [x] R6：真机有设备信息 + 结果或标注阻塞（无设备，全部标注**未验证**）
- [ ] R5：Go/No-Go 有明确结论（前置阶段未完成，本轮**不给结论**）
- [x] R7：SQL 修正已提交到仓库（`0036` MySQL 5.7 兼容修正）
- [x] R7：真实环境执行清单已输出
- [x] R8：所有状态回填到对应文档
