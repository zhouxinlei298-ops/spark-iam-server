# SparkIAM 数据迁移脚本

`scripts/sql/spark-iam-migration/` 是当前唯一数据版本目录。目录只按数据库分为 `mysql/` 与 `kingbase/`；脚本不按 DDL、DML、cleanup、clean-data 拆分目录或命名前缀。

## 执行顺序权威入口

执行顺序以 [`spark-iam-migration/execution-manifest.json`](spark-iam-migration/execution-manifest.json) 为准。
文件名前缀与 manifest `step` 使用同一套语义执行序号；两种数据库保持编号对齐。Kingbase 的
`0011` 为 MySQL 专属清数门禁预留并故意缺号，`0039` 为 MySQL 专属 Flow 摘要对齐门禁预留并故意缺号。
已执行过的脚本依据目标库执行台账断点续跑，不得为了走完清单而重放历史脚本。

所有新增 SQL 必须同步登记到 manifest；架构契约测试会校验 MySQL/Kingbase 目录中的每个
SQL 文件都被清单覆盖且只覆盖一次。

## 命名规则

```text
{execution-order}-{scope?}-{mysql|kingbase}.sql
```

`execution-order` 是四位数执行序号，必须与 manifest `step` 一致。脚本可以是 DDL、DML、
cleanup 或数据治理语句；操作类型不参与排序。条件分支、审批窗口和缺号说明必须写入 manifest。

```text
spark-iam-migration/
  mysql/
  kingbase/
```

## 执行顺序

下表是 manifest 的阅读摘要；执行时仍以 JSON 中每个 step 的门禁为准。

| 执行序 | 文件 | 内容 | 前置 |
|---:|---|---|---|
| 0001 | `0001-spark-iam-integration` | 租户登录策略表、应用安全策略表、MFA scene、应用 Secret 可空（不创建旧应用登录策略表） | Apollo 基线结构和脚本自身门禁 |
| 0002 | `0002-spark-iam-integration` | 租户登录策略安全默认值、应用类型与客户端授权配置收敛 | 0001 及前置校验 |
| 0003 | `0003-social-application-capability` | 社交登录重构与应用能力 P1-P4；文件内按历史 Section 0003-0007 顺序执行 | 0001-0002 + P0 门禁 |
| 0004 | `0004-flow-management` | Flow 管理组合基线 | 0001-0003；可恢复备份和破坏式重建窗口 |
| 0005 | `0005-flow-management-default-data` | 平台默认 Flow、执行边、租户归属与客户端绑定 | 0004 |
| 0006 | `0006-iam-binhub-baseline` | 可观测性、数据保护、安全审计、签名密钥与 BinHub 绑定表；文件内按历史 Section 0010-0014 顺序执行 | 0004-0005 |
| 0007 | `0007-binhub-username-normalization` | 将 username 长度统一为 128，基于结构化绑定生成 canonical `callbackId + uuid` username，并同步 MFA、清理 `user_ids` 汇总重复 | 0006 的 Section 0014 后验清零 |
| 0008 | `0008-social-login-legacy` | 删除旧标准社交配置/callback 表 | 0007 + BinHub 新链路验收 + 归档审批 |
| 0009 | `0009-protected-field-reveal-audit` | 创建受保护字段明文揭示审计表 | 0001-0008 |
| 0010 | `0010-operation-audit` | 重建 `sys_operate_log` 为 `@OptLogRecord` 只写入审计表 | 现有表已备份且确认无有效历史数据 |
| 0011 | `0011-duplicate-username-retention` | 仅 MySQL；重复 `sys_users` / `sys_user_mfa` 数据治理，保留每组最新记录并删除旧 ID 直接关联 | 条件执行：外部备份可恢复、0012 预检存在重复且已人工确认保留行 |
| 0012 | `0012-self-service-registration-username-unique` | 为 `sys_users`、`sys_user_mfa` 的 `(tenant_id, username)` 增加租户内唯一索引；大小写语义由建库/建表 collation 决定 | 0010 后验通过且 0012 全部数据预检清零；MySQL 如预检重复须先完成 0011 |
| 0013 | `0013-tenant-login-policy` | 存量库幂等补建 `tenant_login_policy`；不做重复结构后验 | 0012 后验通过 |
| 0014 | `0014-tenant-login-policy-initialize` | 为活跃租户直接初始化并验证 `tenant_login_policy` 安全默认值；不读取旧应用登录策略 | 0013 执行完成 |
| 0015 | `0015-application-capability` | 稳定期后清理旧 scope 表和字符串字段 | 0013 执行完成、0014 后验通过、P5 切换并稳定一个发布周期、备份恢复演练和人工审批 |
| 0016 | `0016-tenant-auth-page-branding` | 创建租户认证页品牌草稿与不可变发布版本表；不创建企业模板包或外部页表 | 0014 后验通过，脚本结构、指针与禁建表后验均为空 |
| 0017 | `0017-tenant-auth-page-assets` | 创建租户隔离的认证页受控位图资产表，仅允许 PNG/JPEG/WebP 且单资产不超过 2MB；不创建企业模板包或外部页表 | 0016 后验通过，资产列、MIME、大小与禁建表后验均为空 |
| 0018 | `0018-master-tenant-login-baseline` | 固化唯一活跃 `master` 租户的登录策略基线；缺失时补齐安全默认值，已有管理员策略不覆盖 | 0014 与 0017 后验通过，master 租户、策略结构与基线后验均为空 |
| 0019 | `0019-protected-field-migration-failure` | 创建受保护字段历史迁移的字段级失败清单表，只记录原因码，不含异常详情 | 0009 审计表已建，结构预检为空 |
| 0020 | `0020-authentication-passkey-cutover` | 创建 Passkey、WebAuthn challenge、验证凭据、恢复码、验证 challenge 和应用验证策略表；映射旧应用 MFA 策略并直接退役 `sys_user_mfa` | 新运行时已发布、`sys_user_mfa` 运行时引用清零、活跃交互排空、备份恢复演练和人工审批 |
| 0021 | `0021-flow-2fa-task-alignment` | 平台默认 Flow 附加验证任务名对齐：browser `mfa` → `verification`（保留任务级条件）、direct-grant `direct-grant-mfa` → `verification`（REQUIRED）；同步 101/102 的 `content_hash` | 0001-0020 完成或审计跳过；维护窗口（改写平台默认执行行与摘要） |
| 0022 | `0022-application-client-minimum-acr` | 为 `sys_application_client_policy` 增加 `minimum_acr_value`（information_schema 幂等列检查） | 0001-0021；表存在且列缺失或已存在；开启客户端最低 ACR 前执行 |
| 0023 | `0023-webauthn-verification-purpose` | 仅把 `sys_webauthn_challenge.purpose` 的列注释补为 `REGISTRATION/AUTHENTICATION/VERIFICATION`，不改类型与数据 | 0020 已建列；可在线执行 |
| 0024 | `0024-flow-group-definition` | 创建平台/租户显式 Flow 组表 `sys_platform_flow_group` / `tenant_flow_group`（幂等建表） | 0004 已建执行表；发布任何声明组的 Flow 前执行 |
| 0025 | `0025-flow-default-group-seed` | 把 browser 默认 Flow 的附加验证条件从任务级迁移到 `secondary-verification` 组，并收敛 101 的 `content_hash` | 0024 已建组表；101 处于任务级条件或已对齐状态 |
| 0026 | `0026-application-client-acr-loa-map` | 为 `sys_application_client_policy` 增加 `acr_loa_map`（JSON 对象 URN → LoA 秩 0-100，幂等列检查） | 0001-0025；开启客户端自定义 ACR 或最低 ACR 前执行 |
| 0030 | `0030-webauthn-challenge-table-comment` | 仅把 `sys_webauthn_challenge` 的表注释统一为 `WebAuthn挑战记录`，不改数据与结构 | 0020 已建表；可在线执行 |
| 0031 | `0031-tenant-login-policy-passkey` | 为活跃租户登录策略的 `allowed_login_methods` 幂等追加 `passkey`，保留管理员已选顺序与其它字段 | 0013/0014 已建 `tenant_login_policy`；目标租户应用已配置 `spark-iam.passkey.clients` 并已有绑定凭据 |
| 0032 | `0032-passkey-multi-credential` | 删除 `sys_passkey_credential` 的 `(tenant_id, user_handle)` 唯一键，允许同一主体登记多条共享同一稳定 userHandle 的 Passkey | 0020 已建表；多 Passkey 应用版本已发布，`findByUserHandle` 已按多行读取 |
| 0033 | `0033-public-registration-user-type` | 为 `tenant_login_policy` 增加 `registration_user_type`（默认 system），把 master 租户策略回填为 master，收敛 `self_registered` 用户类型并重命名默认角色为 `public_registration_user` | 0013/0014 已建 `tenant_login_policy`；读取该列的应用版本发布前执行 |
| 0034 | `0034-tenant-passkey-config` | 新增 `tenant_passkey_config`（每租户一行、`enabled` 默认 0、`rp_id`/`origins` 由部署可信域派生），并给出 Nacos `spark-iam.passkey.clients` 退役与导入口径；非破坏增量 | 0013/0014 已建 `tenant_info`；可在旧版本运行期间执行 |
| 0035 | `0035-drop-application-client-site-domain` | 删除无消费方的 `sys_application_client.site_domain`（MySQL 用 information_schema 包住的动态 DDL，Kingbase 用 `DROP COLUMN IF EXISTS`） | 0034 完成 **且新版本前后端已全量发布、回滚窗口已过**；执行后回滚旧版本会因缺列失败 |
| 0036 | `0036-flow-edge-drop-action` | 删除 Flow 结果边镜像列 `sys_platform_flow_edge.action` 与 `tenant_flow_edge.action`（编译期由 `route_directive` 派生、运行期无读取方）；回滚资产按 `route_directive` 回填 NEXT/TERMINATE/WAIT | 0035 完成或审计跳过；阶段 1 已发布（摘要不再含 `action`）且一次性重算入口已把全部已发布/已退役定义收敛到新算法、mismatch 日志为 0；执行前须清理解析缓存 |
| 0037 | `0037-flow-edge-waiting-directive-precheck` | **只读发布门禁**：预检 Flow 结果边是否残留已退役的 `route_directive='WAIT_FOR_RESUME'`（运行期 `FlowRouteDirective.valueOf` 直接抛异常）与 `outcome='WAITING'`；不写库、不改结构 | 在部署 WAITING 退役版本（spark-iam `98f54a1`、apollo-user-center `545cf908e`）之前执行，预检与后置校验必须无行返回；非空时按 `docs/migration/12-flow-waiting-outcome-retirement-runbook.md` 走产品路径重新发布整改 |
| 0038 | `0038-drop-application-endpoint` | 删除派生副本表 `sys_application_endpoint`（issuer 与协议端点由 `ApplicationProvisioningPolicy` 从 SparkIAM web settings 派生、租户认证页面由 `tenantPageUrl()` 派生，管理端只读展示）；脚本只含 `DROP TABLE IF EXISTS`，不带预检、后验与回滚资产 | 0037 完成或审计跳过；「端点派生化」版本已全量发布且回滚窗口已过（后端不再读写该表） |
| 0039 | `0039-flow-content-hash-alignment` | **仅 MySQL（Kingbase 待补）**。把 5 个平台默认 Flow 的 `content_hash` 收敛到 0036 之后的当前算法值：纯 SQL 对齐，替代「停服 → 离线工具重算 → 启动」中的重算步骤。写入前以元数据（`flow_type`/`display_name`/`description`）与执行行/结果边/组的结构指纹逐项守卫，任一不符或存在租户自定义定义即硬中止且不写入；幂等；尾部含回退 SQL | 0036 完成（`action` 列已删）且**尚未启动新版本**；含租户自定义 Flow 的环境改用 `--apollo.flow.content-hash.tool=apply`；执行后须清理 `*spark-iam:flow:*` 缓存 |
| 0040 | `0040-protected-field-index-key-version` | 为受保护字段投影增加可空 `index_key_version`，作为 N+1 索引重算完成度判定；不重写既有密文和投影 | 0006 已建投影表；预检与后验清零 |
| 0041 | `0041-audit-tenant-id-column` | 将 `sys_iam_audit_record.security_domain` 更名为 `tenant_id`，索引更名表达租户语义；不改写历史值，安全审计 JSON 键同步改为 `tenantId` 且不双读 | 停止仍写 `securityDomain` 的旧版本；`0006` 已建审计表且新旧列不得同时存在；预检与后验清零 |
| 0042 | `0042-backfill-application-token-policy` | 在新版忽略旧列前，把 `sys_application_client` 中仍生效的四类客户端 TTL 回填到 `sys_application_token_policy`；保留旧列不清理 | 当前项目未上线，确认无应用流量和客户端配置写入口后在首次发布前执行；新版应用契约已移除四类 TTL 字段，`sys_application_token_policy` 是唯一配置契约；`0003` 已建新旧表；重复行、非法 TTL、租户不一致或显式策略冲突必须先人工处理，预检与后验清零 |
| 0045 | `0045-update-application-icon` | 将所有租户的全部应用（含逻辑删除记录）图标统一更新为指定 OSS 地址 | 0044 已完成或按台账明确跳过；备份原 icon 值；后验返回空结果 |
| 0046 | `0046-oss-storage-foundation` | 平台OSS配置、绑定、检查、发布目标/队列、上传会话6表及附件8列；双库中文注释 | 用户批准O1b建表准备，预检无冲突，可恢复备份；不执行远端操作或未知历史回填 |
| 0047 | `0047-oss-purpose-dictionary` | 内置oss_purpose展示字典4项；不公开桶 | 0046，保留ID/编码预检清零；运行时写路径保护仍待O3实现 |

上表为阅读摘要；执行时仍以 `execution-manifest.json` 的门禁为准
（两种方言步骤编号对齐，仅 Kingbase 的 0011 和 0039 故意缺号）。

当前仓库只分发最终态 Flow 初始化路径：`0004` 建立包含
`current_published` / `claimed_at` 的完整结构，`0005` 负责结构预检、
规范化种子数据与严格后验。历史存量库的一次性升级脚本不随仓库分发；
已执行过该脚本的环境不得重放，只按 `0005` 的后验确认结构、种子
hash 与当前版本指针。

范围文件的 `SECTION` 注释是强执行边界。`SECTION` 编号保留原 01-14 计划中的历史阶段号，用于对齐既有实施文档；不代表当前文件执行序号。每个预检、更新和后验都必须按文件内顺序完成；任一预检或后验非空时停止，不得跳到下一 Section。

## 数据库约束

- MySQL 迁移脚本统一要求 MySQL 5.7.8+；Scope 字符串展开使用临时序列表和
  `SUBSTRING_INDEX`，不依赖 MySQL 8.0 的 `JSON_TABLE` / `REGEXP_REPLACE`。
- 旧客户端中的 `read` / `write` 是历史 OAuth2 泛化权限，不进入
  `sys_oauth_scope`。0003 迁移会输出淘汰清单，从客户端 Scope 上限和兼容字段中
  移除这两个 token，并要求每个客户端仍保留至少一个合法 scope。
- Kingbase 历史 Section 0005 依赖 `pgcrypto.digest()`；生产不允许创建扩展时，必须先批准等价迁移路径。
- 历史 Section 0004 的所有预检必须清零；未知、停用、重复 legacy scope 或授权准入空键记录不允许静默跳过。
- 历史 Section 0007 仅适用于确认无生产有效 MFA 数据的环境；预检非零时停止并转为数据转换方案。
- 0015 的 DROP 默认注释。存量库必须先完成 0013/0014，再完成运行时引用检查、双读指标为零、备份可恢复和人工审批后执行。
- 0004 Flow DDL 是破坏式重建边界，仅在可恢复备份和停机窗口执行。
- 历史 Section 0010 的 `attributes_json` 只能保存应用层脱敏后的属性，禁止保存 session、token、授权码或恢复凭据。
- 历史 0014 阶段执行顺序固定为 binding DDL → username DML → 新运行时验收 → legacy cleanup。
- 0008 不删除 `sys_third_login_user` 与 `sys_third_login_user_binding`；它们仍是 BinHub 运行时数据。
- 0007 提交后必须清理用户缓存或重启 `apollo-user-center`，避免旧 username 继续命中缓存。
- 0012 为 `sys_users` 与 `sys_user_mfa` 使用 `(tenant_id, username)` 唯一索引；该约束包含软删除用户，软删除后的 username 不能被同租户新账号或 MFA 凭据复用。应用与迁移不得对 username 硬编码大小写归一化，等值和唯一语义由数据库 collation 决定。提交后必须清理用户缓存或重启服务。
- 0011 是 MySQL 5.7 数据治理条件步骤：若 0012 预检存在重复，必须在 0012 前执行；执行前必须有可恢复外部备份。脚本只使用临时辅助表并在成功后删除，不提供持久备份表。Kingbase 无该脚本，编号 0011 缺失。
- 0013/0014 是已执行旧版 0001/0002 的目标库必需补充路径；0014 直接初始化租户新策略，不读取、不解析、不迁移任何旧应用登录策略。管理员已存在的策略保持不覆盖。旧应用登录策略表已在存量库删除；最终态初始化不创建该表，cleanup 也不包含对应 DROP。

## Flow 默认图 seed 摘要演进

平台默认浏览器流程 101 的种子图与 `content_hash` 在 0005/0021/0025/0027 及 0036 摘要
算法演进中的对照表（迁移 → 图结构 → 摘要 → 校验测试）见
[`flow-seed-digest-evolution.md`](flow-seed-digest-evolution.md)。
历史迁移文件中固化的摘要不随后续算法演进回改。

## master BFF 回调对账

master BFF 的 `redirect_uri` 与 `logout_redirect_uri` 不再提供环境专用 SQL。`authorization-server`
启动时以 `apollo.interaction-frontends` 中 `app-id=apollo-user-web` 的 origin 为唯一输入，分别写入
`${origin}/api/bff/callback` 与 `${origin}/api/bff/logout-callback`。前端未登记、默认前端不是
`apollo-user-web`、master 客户端不唯一或更新失败时阻断启动。

Flow 平台定义 `content_hash` 的对齐脚本已作为正式迁移步 `0039` 登记在
[`spark-iam-migration/mysql/0039-flow-content-hash-alignment-mysql.sql`](spark-iam-migration/mysql/0039-flow-content-hash-alignment-mysql.sql)
与 manifest step 39（**当前仅 MySQL**：Kingbase 的对应脚本待其 0020–0038 线路执行时补充，
补充方式为直接在 `kingbase/` 增加 `0039-…-kingbase.sql` 并登记同号 step）。
适用边界、验证结果与故障处置见
[`../deploy/passkey-2fa-mfa-release-plan-20260923.md`](../../docs/deploy/passkey-2fa-mfa-release-plan-20260923.md)
「阶段 C 常见故障与处置」。

- `0048-oss-upload-table-rename-{mysql|kingbase}.sql`：OSS上传会话/记录统一物理名称；已建0046不可重放，停写及备份后按预检/改名/后验执行，见OSS迁移说明。
- `0050-oss-option-dictionary-{mysql|kingbase}.sql`：初始化OSS供应商类型和消费服务字典；首次初始化，不覆盖已有展示或启停选择。消费服务仍按当前部署允许范围收敛。

OSS服务级分发范围及附件格式增量：0049双库SQL按CONDITIONAL登记，详见[0049交接](../../docs/migration/oss-storage-20261006/0049-handoff.md)。仅交付，尚未执行迁移或生成，不自动启用发布/消费。

2026-10-06更新：用户确认本地0049已执行，OSS范围/格式结构并入0046，0048保留最终改名；执行清单已移除0049，历史稿移出SQL执行目录。后续空白开发/测试库仅按合并0046、0047、0048初始化，本地已升级库不重放。

`0052-tenant-interaction-frontend-{mysql|kingbase}.sql` 首建租户交互页前端绑定表；只建表不导入数据。
租户绑定必须由平台管理员通过受审计管理接口维护，运行时落点解析随对应应用版本发布。

`0053-protection-mode-task-checkpoint-{mysql|kingbase}.sql` 首建 `sys_protected_field_mode_state`
与 `sys_protected_field_migration_task_checkpoint`。`0053` 是数据保护适配改造的迁移基线：
`0053` 以前的保护相关 SQL 只作历史记录保留，不修改、不补迁移、不提供兼容分支，也不在
`0053` 中承担旧 checkpoint 的删除或双读收敛；已有环境只校验 `0053` 的最终结构并允许重复执行。
