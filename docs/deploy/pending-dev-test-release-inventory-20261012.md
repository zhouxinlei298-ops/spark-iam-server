# 开发/测试环境待发布清单盘点（2026-10-12）

状态：**历史盘点（2026-10-12）**。用户于 2026-10-15 确认开发环境已发布；
本文中的“待执行/未做”不再代表当前 dev 状态，执行结果以 [deploy/README](README.md) 与目标环境只读核对为准。
基线口径：SQL 以**用户报告"开发/测试执行到 `0045`"**为准（2026-10-12 修正：此前误记为 `0046`）；
本文档不替代各环境的只读核对与后验。

## 1. 待执行 SQL（按依赖顺序）

| 顺序 | 脚本（mysql / kingbase 同名） | 归属计划 | 作用 | 门禁要点 |
| --- | --- | --- | --- | --- |
| 1 | `0046-oss-storage-foundation` | OSS 存储批次 | 六张新表 + 附件八列（先建旧名，最终名由 `0048` 取得） | 先单独跑 SECTION 0；要求六表与八列**均不存在**，任一异常非空即停 |
| 2 | `0047-oss-purpose-dictionary` | OSS 存储批次 | 内置展示字典初始化（保留 ID `2061006000000000100`～`104`） | 字典编码与保留 ID 未占用，冲突先重分配并同步双库 |
| 3 | `0048-oss-upload-table-rename` | OSS 存储批次 | 上传会话/记录表改名为 `sys_oss_upload_session`、`sys_oss_upload_record` 并对齐结构 | 停写停任务、排空请求、备份；旧名缺失或新名被占用即停；MySQL DDL 不可事务回滚 |
| 4 | `0050-oss-option-dictionary` | OSS 存储批次 | OSS 选项字典 | 字典占用预检 |
| 5 | `0051-oss-sealed-credential` | OSS 存储批次（凭据密封） | 密封凭据相关结构 | 需 `oss-sealing` keyring 材料就绪 |
| 6 | `0052-tenant-interaction-frontend` | 多前端落点与部署契约 | 租户 ↔ 交互前端落点绑定表 | 必须与 Nacos `apollo.interaction-frontends.*` **同批**发布 |
| — | `0049-oss-publication-scope-format` | **不适用** | 已确认为**本地一次性**脚本（本地已执行，语义并入 `0046`，`execution-manifest` 未登记） | **开发/测试不重放** |

路径判定：开发/测试在 `0045`，`0046` 尚未执行，因此走 `0046 → 0047 → 0048 → 0050 → 0051` 的**空白库路径**
（[OSS 设计与迁移约束](../architecture/oss-storage.md) 的"已建库只补 0048"路径**不适用**）；`0046` 与 `0048` 建议在同一维护窗口内连续完成，
此时上传相关表尚无业务数据，改名风险低于已建库补改名，但仍需停写排空以免并发写入。

补充：`0043`（Passkey 读模型）、`0044`（WebAuthn 快照）、`0045` 均 ≤ `0045`，按本口径视为已执行；
[Passkey 读模型迁移方案](../implementation-plans/017-passkey-read-model-migration-plan-20261005.md) 中"dev/test 未执行 `0043`"的表述以本次口径作废，
如需结论性证据可另做一次 schema diff 只读复核。

## 2. 待发布内容（按批次）

| 批次 | 计划 / 发布单 | 代码 | SQL | 配置 | 环境验收 |
| --- | --- | --- | --- | --- | --- |
| OSS 存储文件上传 | [实施计划](../implementation-plans/021-oss-storage-file-upload-plan-20261006.md)、[Center 发布单](oss-center-release-plan-20261007.md)、[OSS 设计与迁移约束](../architecture/oss-storage.md) | sparkzxl-framework OSS SDK `2.0.1-SNAPSHOT`；Center 管理面 + 运行时；消费端按冻结名单处理 | `0047`/`0048`/`0050`/`0051` | Nacos OSS 受控快照与凭据（见 [凭据说明](oss-database-credentials-20261008.md)） | **未做** |
| 多前端落点与部署契约 | [落点与部署契约计划](../implementation-plans/028-multi-frontend-landing-and-deployment-contract-plan-20261010.md) | 授权服务器落点解析 + `spark-user-web` 页面与受控异常页 | `0052` | `apollo.interaction-frontends.*`（`default-app-id`、`frontends[].pages[]`、`error-path`、`status`） | `local` 已演练；**dev/test 未做** |
| OIDC RP-Initiated Logout | [Logout 计划](../implementation-plans/026-oidc-rp-initiated-logout-plan-20261009.md) | Center + `spark-user-web`（退出确认页、`/signed-out`） | 无 | 无新增（`end_session_endpoint`/`post_logout_redirect_uri` 已登记项） | **未做**（待环境验收） |
| prompt 语义 + 交互恢复 + SSO 复用证据 | [本批发布单](sso-reuse-and-prompt-batch-release-plan-20261012.md)（ADR-0005 / 0004 / 0006） | spark-iam 两发行线；Center（BFF `prompt=consent` 白名单、恢复端点、会话证据写入） | 无 | 既有项：`interaction-ttl=2m`、`interaction-recovery-ttl=3m`、`bff.state-ttl=10m`、`error-path` | 本地真机全绿；**dev/test 未做** |
| platform-web 独立前端接入 | [接入评估](../implementation-plans/platform-web-onboarding-assessment-20261011.md) | `platform-web` 尚未交付 | — | — | **不参与本批**（评估阶段） |

## 3. 建议执行顺序（每个环境各做一遍）

1. **只读核对**：确认当前迁移版本为 `0045`，且 `0046` 六表与附件八列、`0048` 目标表名均**尚未存在**。
2. **OSS 批次结构**：`0046` → `0047` → `0048`（维护窗口内停写排空、备份）→ `0050` → `0051`；随后按 [Center 发布单](oss-center-release-plan-20261007.md) 发布 SDK/Center 与消费端配置。
3. **多前端落点**：`0052` 与 Nacos 落点登记同批；确认 `default-app-id` 指向实际承载前端。
4. **应用发布**：框架两发行线 → Center（授权服务器 / user-web-bff）→ 前端。
5. **逐项验收**：按各计划文档的验收清单执行并留证（静态 / 单测 / 真实浏览器 / 真实 MySQL+Redis / 部署代理）。

## 4. 门禁与风险

- `0046`/`0048` 必须按序执行：`0046` 建旧名与列，`0048` 才改名到最终物理名；两条 SQL 都不可与 Java 映射的启用顺序颠倒（映射已按最终名）。
- `0048` 是改名 DDL：必须维护窗口内停写执行，MySQL 不可事务回滚（回退 = 反向 RENAME，先确认旧名未占用）。
- `0052` 与 Nacos 落点配置必须同批，否则落点解析没有绑定可读，租户页会走受控异常路径。
- 本批 prompt/SSO 无 SQL、无新增配置项：历史会话按"无证据 → 仍要求交互"fail-closed，发布后首次真实登录自然产生带证据会话（回滚只需回退应用）。
- 交叉依赖：多前端落点依赖 `error-path` 与受控异常页（前端已具备）；OSS 批次依赖 keyring 材料与消费端配置发布。
- [发布与部署文档](README.md) 的「环境与状态速查」当前写着开发 `0020`–`0038` / 测试 `0039` / 本地 `0052`，与"开发/测试到 `0045`"不一致 —— **执行后按实际结果回填**。

## 5. 待用户确认 / 触发

1. 两个环境各自的实际迁移版本，以及是否按 §3 顺序执行；是否需要把 `0047`–`0052` 的逐脚本 precheck/postcheck 摘成可执行清单（OSS 批次已有 runbook，本清单只做汇总与交叉引用）。
2. 私服发布授权与构建目标（OSS SDK `2.0.1-SNAPSHOT`、Center 版本、框架两发行线）。
3. Nacos 变更窗口、Client 登记核对、反代与证书、多实例 Redis 演练窗口。
4. 明天发布范围：建议分两个窗口 —— 先 OSS 结构 + 应用，再落点/契约类（多前端落点、OIDC logout、prompt/SSO），避免结构变更与契约变更互相掩盖问题。

