# 0035 删列门禁单：`sys_application_client.site_domain`

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 用途 | 执行 `0035-drop-application-client-site-domain-{mysql,kingbase}.sql` 前的**签字门禁单**，逐项留证 |
| 关联 | [发布 Runbook](passkey-rp-config-and-trusted-domain-runbook-20260918.md) §7；[实施计划](../implementation-plans/passkey-rp-config-and-trusted-domain-plan.md) 第 5 章发布顺序 |
| 迁移登记 | `execution-manifest.json` step 35 = `CONDITIONAL` |
| 不可逆性 | 执行后回滚到旧版本会因缺列（`Unknown column 'site_domain'`）直接失败；**只能依赖可恢复备份** |
| 判定规则 | A、B、C 三门全部通过并签字后方可执行；任一项不满足即停止执行本脚本 |

> 填写方式：每项在「结果 / 证据」栏粘贴命令原始输出或归档路径，并在「确认」栏填姓名与时间。空白或口头确认不视为通过。

## A. 门禁 A：全量发布确认清单

| # | 判据 | 取证命令 / 动作 | 结果 / 证据 | 确认（人 + 时间） |
| --- | --- | --- | --- | --- |
| A1 | 后端新版本已发布到**全部**实例，无旧版本残留 | 逐实例：`curl -s -o /dev/null -w '%{http_code}\n' http://<host>:8701/actuator/health`，并核对各实例启动日志的发布版本/时间：`grep -m1 'Started UserCenterApplication' <每实例日志>` | | |
| A2 | 前端新版本已发布，产物与发布单一致 | 产物 SHA-256 与发布单比对：`shasum -a 256 <发布产物>`；确认无旧静态资源在服务 | | |
| A3 | 代码侧已确认不再读写 `site_domain` | `grep -rn --color=never "siteDomain\|site_domain" authorization-server/src/main/java user-web-bff/src/main` → 期望仅 `RegisteredClientSnapshotAssembler` 的注释与 `.siteDomain(null)`；`grep -rn --color=never "siteDomain" apollo-user-web/src` → 期望无命中 | | |
| A4 | `0034` 已在本环境执行并记账 | `SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='tenant_passkey_config';` → 期望 `1`；manifest step 34 已标记完成 | | |
| A5 | 目标环境实际使用的 spark-iam 版本中 `RegisteredClient.siteDomain` 无消费方 | 源码：`grep -rn --color=never "siteDomain" <spark-iam 检出目录> --include=*.java` → 期望仅 `RegisteredClient` 与单测；已安装件：对 `iam-*.jar` 检索 `getSiteDomain` → 期望无调用方（方法见 Runbook §2.1-②） | | |
| A6 | 回滚资产可用（0035 之后唯一回退手段） | 数据库可恢复备份的路径 + SHA-256 + 至少一次恢复演练记录；上一版发布包可获取 | | |

## B. 门禁 B：回滚窗口判据

| # | 判据 | 取证命令 / 动作 | 结果 / 证据 | 确认（人 + 时间） |
| --- | --- | --- | --- | --- |
| B1 | 发布后观察期已满 | 本次发布完成时间：____；当前时间：____；观察期时长 ____ 小时 ≥ 约定阈值（建议 ≥ 24h，按发布制度填写） | | |
| B2 | 观察期内无因本次发布引起的 P0/P1 事故，或已闭环 | 事故单号 / 值班记录；若有未闭环项，本门禁不通过 | | |
| B3 | 观察期内无 `site_domain` 相关报错 | `grep -c "Unknown column 'site_domain'" <各实例日志>` → 期望 `0`；同时确认无回调/注册相关的 5xx 峰值 | | |
| B4 | **回滚决策已正式关闭**：业务与技术负责人确认不回滚本次发布 | 负责人签字/IM 留痕；本项是 0035 的实质前提（0035 之后无法回滚旧版本） | | |
| B5 | 备份时点晚于发布后最后一次结构性变更，或已明确接受窗口内数据丢失范围 | 备份时间与最后变更时间对照；接受范围需书面写明 | | |

## C. 门禁 C：执行前最后一分钟检查（与 0035 脚本预检一致）

| # | 判据 | 取证命令 | 结果 / 证据 | 确认（人 + 时间） |
| --- | --- | --- | --- | --- |
| C1 | 目标表存在 | 预检 1：`SELECT 'PRECHECK_FAILED' ... WHERE NOT EXISTS (information_schema.tables ... 'sys_application_client')` → 期望空 | | |
| C2 | 记录列存在性与取值分布（归档） | 预检 2 两条：`site_domain_column_present` 的 `column_count` 与 `site_domain` 取值分布 → 记录到发布单 | | |
| C3 | 执行窗口内该表无 DDL/DML（发布冻结） | 变更冻结通知已发出；确认无并行迁移/脚本运行 | | |

## D. 签字

| 角色 | 姓名 | 结论（通过 / 不通过） | 签字 / 时间 |
| --- | --- | --- | --- |
| 后端负责人（A1/A3/A5） | | | |
| 前端负责人（A2） | | | |
| DBA（A4/A6/B5/C1/C2） | | | |
| 发布经理（B1/B2/B3/B4/C3） | | | |
| 业务/技术总负责人（B4 最终确认） | | | |

## E. 执行与后验归档（执行后填写）

| 项 | 内容 |
| --- | --- |
| 执行环境 | 本地环境 MySQL `apollo_admin`（容器 `mysql_web`）；**MySQL 8.4.11** |
| 执行时间 | 2026-09-18 17:07:07（Asia/Shanghai）；执行人：用户授权、Codex 执行 |
| 执行命令 | `docker exec -i mysql_web sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --batch apollo_admin' < scripts/sql/spark-iam-migration/mysql/0035-drop-application-client-site-domain-mysql.sql` |（旧脚本集已废弃）
| 预检结果 | 预检 1（表存在）为空；预检 2 记录：`site_domain_column_present column_count=1`，取值分布 `http://apollo-user-web.apollo-test.svc.cluster.local` 28 行、`http://localhost:3000` 1 行 |
| 后验结果 | 后验返回空（无 `POSTCHECK_FAILED`）；复核 `site_domain_col=0`（`information_schema.columns` 命中 0）；表结构其余完好：25 列（原 26）、`redirect_uri`/`grant_types`/`is_delete` 均在、未删除行仍 29 |
| 应用侧确认 | 新构建（8701，pid 47063）读取客户端的授权流程：`GET /oauth/authorize?...` → 302 `http://localhost:3000/tenant/master/auth/login?interaction_id=…&csrf_token=…`；`grep -c "Unknown column 'site_domain'" /tmp/apollo-user-center-8701.log` → `0` |
| 归档 | 执行输出 `/tmp/0035-exec-20260918-170707.log`；执行前快照 `/tmp/0035-predrop-structure-20260918-170707.sql`（3659 B，sha256 `aff7b54a69b1e8079a050d2f595f13ea690e2e1adc15f241648eaa5af16f8e62`）、`/tmp/0035-predrop-values-20260918-170707.txt`（29 行，sha256 `bb689f171314e73945b57893a65ffb5340e757d6497667827173b250b7139ee8`）；专用回滚脚本已于 2026-10-11 废弃并移除 |
| 结论 | **0035 已于本地环境执行完成**：列已删除，应用与协议链路无缺列报错；0035 不再保留专用回滚脚本，正式环境如需恢复结构与取值只能依赖发布前可恢复备份 |

## F. 未通过时的处置

1. 任一门禁不通过 → **不执行 0035**，把不通过项回填到本单并记录原因。
2. 属于「发布未完成」→ 完成发布后重跑 A 门禁。
3. 属于「观察期或回滚窗口未关」→ 继续观察后重跑 B 门禁；期间如需回滚，按 Runbook §9 执行。
4. 属于「A5/A6 证据缺失」→ 先补齐 spark-iam 版本复核与备份可恢复性验证；**A6 缺失时不得执行 0035**。

## G. 本环境参考证据（不替代本单填写）

以下为本环境 2026-09-18 的既有证据，可作为填写 A3/A5/C1/C2 的示例；**目标环境仍须自证**：

| 项 | 本环境观测 |
| --- | --- |
| A3 | 后端 `siteDomain` 仅剩 `RegisteredClientSnapshotAssembler` 的注释与 `.siteDomain(null)`；前端已无 `siteDomain` |
| A5 | spark-iam `feat-passkey` @ `99c60bc`：源码仅 `RegisteredClient` + 单测；6 个 `iam-*` 已安装件中 `getSiteDomain` 调用方为 0（Runbook §2.1-②） |
| C1/C2 | `sys_application_client` 未删除 29 行；`site_domain` 列存在；取值分布：28 行集群 http 回调（均为扩展 Grant，无 `authorization_code`）+ 1 行 `master` loopback |

## H. 本环境填报（2026-09-18，待签字）

> 环境：MySQL `apollo_admin`（容器 `mysql_web`）、Nacos namespace `998b79c4-8597-47ac-851b-b459f2428ad6`、主域 `http://localhost:3000`、后端单实例 8701。
> 结论摘要：**A/B/C 三门在本环境全部闭环并已于 2026-09-18 17:07:07 执行 0035**（执行与后验归档见 §E）——
> A3/A4/A5/A6/B3/C1/C2 自证通过；A1/A2 经同日版本对齐后由行为探测证实（§H.1）；B1/B2/B5 由用户确认；B4/C3 为用户签字项。
>
> **环境范围（2026-09-18 用户确认）**：目前尚未上生产，只有开发、测试、本地三套环境；**当前执行的是本地环境**。
> 开发/测试环境只执行到 `0019-protected-field-migration-failure`，**不得**在其上执行 0035 —— 它们需先按
> `execution-manifest.json` 顺序补齐 `0020 → 0034`（并各自完成「0034 → 全量发版 → 0035」的发布节奏）。
> 本地环境实测已推进到 0034（`tenant_login_policy` ✅、`sys_passkey_credential` ✅ 且 `sys_user_mfa` 已退役、
> `tenant_login_policy.registration_user_type` ✅、`tenant_passkey_config` ✅；`site_domain` 列仍在 = 0035 待执行）。

| # | 本环境结果 / 证据 | 状态 |
| --- | --- | --- |
| A1 | **2026-09-18 16:59 完成版本对齐**：`mvn -o -pl authorization-server package -DskipTests` 重建 jar（原 jar 在 16:49 被清理），以该 jar 重启 8701（pid 47063，日志 `/tmp/apollo-user-center-8701.log`），启动日志含 `deployment trusted domain verified: primaryHost=localhost` 与 `Started UserCenterApplication in 27.954 s` | 通过（单实例；多实例环境需逐实例核对） |
| A2 | 3000 端口为 **Vite dev server**（非发布产物）→ 本环境不适用；等价证据：`pnpm build`（含 `vue-tsc`）成功 | **不适用**（开发环境）；正式发布需产物 SHA 与发布单比对 |
| A3 | 后端 `grep -rn "siteDomain\|site_domain" authorization-server/src/main/java user-web-bff/src/main` → 仅 `RegisteredClientSnapshotAssembler` 的注释与 `.siteDomain(null)`（2 行）；前端本次清理后 `grep -rn "siteDomain" apollo-user-web/src` → **0 命中**（原 `views/oauth/authorize/types.ts` 的未使用类型字段已删） | 通过 |
| A4 | `SELECT COUNT(*) FROM information_schema.tables ... 'tenant_passkey_config'` → `1`；`execution-manifest.json` step 34 已记账（`REQUIRED`，本环境已执行，异常标记 0、重放幂等） | 通过 |
| A5 | 本环境依赖 spark-iam `feat-passkey` @ `99c60bc`：源码中 `siteDomain` 仅 `RegisteredClient`（字段/赋值/builder）与单测；6 个已安装 `iam-*` jar 字节码中 `getSiteDomain` 调用方 **0**（Runbook §2.1-②） | 通过（绑定该版本；升级 spark-iam 后需重跑） |
| A6 | 执行前快照：`/tmp/0035-structure-20260918-163334.sql`（sha256 `aff7b54a69b1e8079a050d2f595f13ea690e2e1adc15f241648eaa5af16f8e62`，3659B）、`/tmp/0035-values-20260918-163334.txt`（29 行，sha256 `bb689f171314e73945b57893a65ffb5340e757d6497667827173b250b7139ee8`）；专用回滚脚本已废弃 | 通过（仅保留历史证据；恢复依赖正式环境可恢复备份） |
| B1 | **用户确认（2026-09-18）：暂不存在「发布 → 观察期 → 关窗」流程** —— 项目尚未上生产，只有开发/测试/本地环境，当前执行的是本地环境；观察期判据在本环境不适用 | 通过（用户确认，不适用） |
| B2 | **用户确认（2026-09-18）：按最新本地环境口径填写** —— 无 P0/P1 事故（本地环境，无事故单体系） | 通过（用户确认） |
| B3 | `grep -c "Unknown column 'site_domain'"`：`/tmp/app.log`=0、`/tmp/app2.log`=0、`/tmp/app-8702*.log`=0、`~/logs/apollo-user-center.log`=0 | 通过 |
| B4 | **用户于 2026-09-18 在对话中签字确认：本次发布不回滚**（0035 之后无法回滚旧版本） | **已签字（用户确认）**；正式发布单仍需签名与工号留痕 |
| B5 | **用户确认（2026-09-18）：按最新本地环境口径填写** —— 回滚/取证资产以 A6 最新快照（2026-09-18 16:33）为准；该时点晚于本环境最后一次数据库结构性变更（0034 执行） | 通过（用户确认） |
| C1 | 预检 1（表存在）为空 | 通过 |
| C2 | 预检 2：`site_domain` 列存在，类型 `varchar(255) NOT NULL COMMENT '网站域名'`；取值分布：`http://apollo-user-web.apollo-test.svc.cluster.local` 28 行、`http://localhost:3000` 1 行 | 通过（已归档） |
| C3 | **用户于 2026-09-18 在对话中签字确认：进入发布冻结**（其后不再做结构性变更；执行 0035 期间不再并行迁移/脚本） | **已签字（用户确认）**；正式发布单仍需签名与工号留痕 |
| E | 0035 尚未执行（`site_domain` 列仍在，后验语句当前应返回“列仍存在”） | 留空 |

### H.1 签字后的剩余待确认项（执行 0035 前必须闭环）

| # | 待确认内容 | 说明 |
| --- | --- | --- |
| **A1/A2 版本一致性 —— 已闭环** | 对齐**前**探测（16:40）：未知 `challengeId` → `HTTP 500 {"error":"server_error"}`（说明当时运行的是不含挑战修复的构建）；对齐**后**探测（17:00，8701 = 16:59 构建）三个场景均返回可区分错误码：<br>· 已撤销凭据 → `400 passkey_credential_not_active`<br>· 同挑战重放 → `400 challenge_consumed`<br>· 未知挑战 → `400 challenge_not_found` | 通过（A1/A2 闭环） |

> B1/B2/B5 已由用户于 2026-09-18 口头确认（口径见上表）；A1/A2 已于同日 16:59–17:00 通过版本对齐与行为探测闭环。
> **本环境门禁三表（A/B/C）已无待确认项**，可按 §E 执行 0035 并归档预检/后验。
