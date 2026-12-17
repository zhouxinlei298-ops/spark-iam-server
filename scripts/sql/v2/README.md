# v2 双数据库增量脚本

本目录从新增公开账号操作记录能力开始同时维护 MySQL 与 PostgreSQL；不改写 v1 历史执行记录，也不证明 PostgreSQL 全库基线已具备。按目标数据库只选对应目录，执行清单见 [execution-manifest.json](execution-manifest.json)。

`0001-public-account-operation.sql` 创建空操作记录表，不修改用户。该表用于公开注册及密码重置的同库幂等基础，当前尚未接入完整 PROCESSING/COMPLETED 流程，真实投递仍关闭。

执行前核对目标库、公开入口关闭状态、现有结构、备份与历史迁移记录；目标存在同名表时先核对结构，不重复执行或直接删除。执行后检查联合主键、过期索引、表注释及 13 个字段注释。MySQL 要求 InnoDB；PostgreSQL 主键文本列采用 C 排序规则。

代码回滚时关闭公开入口并保留已提交操作记录；不得通过删表解除幂等绑定。清理策略及保留期限仍需专项验证。本轮仅在本任务隔离 MySQL 8.4.11 / PostgreSQL 17.6 验证，未执行目标环境迁移。

`0002-public-password-reset-revocation.sql` 创建空撤销待办表。记录固定租户、流程、内部主体及改密后版本，当前仅支持 PENDING 追加；不含原始账号、密码或票据，不执行撤销。校验联合主键、待办扫描索引、表注释及 6 个字段注释。该脚本只补充同库可靠意图基础，完整执行器和撤销时效尚未验收。

两张表均须保留供故障恢复；关闭入口或回滚代码不得自动清空操作/撤销记录。`0002` 并无已验收的清理策略，不能跟随浏览器流程过期自动删除尚未执行的撤销待办。

`0003-public-password-reset-revocation-dispatch.sql` 为已有待办增加认领版本、尝试次数、认领截止、退避时间、固定失败分类与完成时间，共 13 列。仅对新增 `updated_at` 为 0 的行回填创建时间，不触发外部撤销。执行前关闭入口与执行器，先确认 0002 已执行且新增列尚不存在；执行后检查新增列默认值、认领扫描索引及全部表/列注释。两方言按各自清单执行，不交叉执行。

执行内核默认关闭，实际撤销适配器也默认不可用；仅修改开关不能使其执行。已有默认关闭的有界扫描调度；尚无人工重置 FAILED 的接口。数据库认领版本只能隔离待办状态的过期写入，不保证外部撤销的幂等或凭据世代隔离。实际适配、端到端超时/时效和公开密码重置接入仍需验收。


`0004-credential-generation.sql` 为用户表增加独立 `BIGINT credential_generation`（初始值 1，正数约束），为撤销表增加可空的同名字段及正数约束。用户行 `version` 继续只用于乐观锁；历史 `credential_version` 保留原含义。历史撤销任务的世代保持 NULL，不从当前用户或行版本推算，也不改写历史状态。后续执行器、完成查询必须拒绝空世代；本增量迁移本身不构成旧代码的安全升级。

执行前关闭入口及执行器，确认用户表基线和 0003；执行后核对两列类型、默认值、约束与中文注释，并核对历史待办世代仍为空且其他字段未变。世代增量溢出必须失败关闭，不得回绕。只有条件改密同事务递增、原始认证快照及所有实际资源服务器在线校验接通并验证后才可启用。代码回滚须保持入口和执行器关闭并保留新增字段，禁止恢复仅按离线 JWT 验签的使用方式。

`sys_users.is_delete` 必须使用与框架全局配置兼容的数值 `0/1` 列（当前隔离基线为 `SMALLINT`）。PostgreSQL 目标若仍是物理 `BOOLEAN`，不得执行 0004 后启用入口；必须先由人工按目标库迁移流程统一列类型。本目录不提供该历史列的改型脚本，也不能用 PostgreSQL 手写 `FALSE` 测试结果替代此检查。


`0005-upload-initialization-version.sql` 为既有 `tenant_info` 增加 `BIGINT NOT NULL DEFAULT 0 upload_init_version`，用于上传初始化与租户注销共同使用的租户目录 CAS。按各数据库 manifest 执行并核对字段注释；执行前关闭上传初始化与租户注销入口并确认租户目录基线。该步骤独立于公开账号功能开关，升级代码前须完成，所有实例使用相同协议后再启用上传或注销。冲突要求重试整个初始化或注销事务，版本取得与会话/删除写入共同回滚。回滚代码时保留字段，不允许新旧协调协议混跑。此目录不提供完整 OSS 或租户表基线。

`0006-template-subject-hardening.sql` 将 `sys_template` 收敛为主体类型封闭枚举（user/role/organization/menu/station，与后端 `AttributeSubjectType` 一致）：物理清除软删的主体类型行与全部非主体类型死模板、保留 id 最大行去重、修正历史种子命名错误（user 行曾被写作「角色模板」），并以 `tenant_info` 全集为驱动源、5 类编码逐一查缺补插，使所有租户立即收敛到每类主体一份模板行（存量租户可能缺少任意子集，不能只补新增的 3 类）；最后新增租户级编码唯一索引 `uk_tenant_template_code`。应用侧 `TemplateSubjectDefaultsService` 懒补齐与字段保存的 `ensureTemplateByCode` 保留为安全网，新租户由引导种子直接写入 5 行。执行前确认唯一索引尚不存在；如重复行上挂有 `sys_template_field` 字段配置，先人工核对再执行（去重保留 id 最大行，被删行的字段成孤儿）。PostgreSQL 目标须已完成 `is_delete` 数值化（与 0004 同一前提）。

`0008-datasource-config-reshape.sql` 将 `sys_datasource_config` 从历史 `url + driver_class_name`（均 NOT NULL）改为基线的 `db_type/host/port/database_name`。当前代码按后者映射且不写旧列，结构不一致会让数据源管理与工单执行直接报错（SELECT `Unknown column`、INSERT 因 NOT NULL 无默认值失败）。本步骤假定目标表为 0 行：直接新增四列并删除旧两列；行数 >0 时禁止直接执行——须先备份、加列时放开 NOT NULL、从旧 `url` 人工解析回填（禁止猜测）、再收严并删旧列。执行前确认新列尚不存在；执行后按 `data_type`/字符长度/可空性/注释核对四列，并确认旧列已删除。两方言按各自清单执行，不交叉执行。

`0011-tenant-info-global-tenant-id.sql` 为 `tenant_info.tenant_id` 增加全局单列唯一索引。请求键派生租户 ID 依赖该约束兜底并发创建；逻辑删除不会释放租户 ID。执行前必须关闭租户创建与聚合初始化入口，并确认大小写不敏感重复、空白、超长和保留命名空间 `t-<32位小写hex>` 预检为零行；如存在重复或大小写差异，先人工裁决并归一，不得自动改写存量数据。执行后核对唯一索引名称、单列、非截断、唯一且有效。MySQL 基线已同步该索引；PostgreSQL/KingbaseES 增量仍须按目标库独立验收，金仓验收物料与台账见 [kingbase-verification-checklist.md](kingbase-verification-checklist.md)。

合并说明：安全整改分支已使用 0009（console resource 绑定）与 0010（清点/批量绑定模板），因此租户唯一索引迁移顺延为 0011。若目标库已执行 master 原 0009 租户唯一索引脚本，需核对同一索引结构并登记迁移映射，不因重编号重复修改结构；各脚本仍遵循各自人工执行门禁。

`0015-existing-application-security-policy-backfill.sql`（MySQL 与 PostgreSQL 同语义）为问题 #18 的存量数据止血：为 platform-iam 的 4 个存量应用（省统一登录-H5 AP20261016102、三方测试2 AP20261023101、测试应用 AP20261107101、Apollo IAM 专用内省 apollo-iam-introspection）幂等回填默认防护策略（5/5/900/900），`ip_allowlist`/`ip_blocklist` 留空，不抄任何环境维护的测试 CIDR。脚本只新增回填 ID 段 2026121701–2026121704 四行、不改既有行；执行前后各输出计数与行明细，重复执行零新增。新建应用路径已由应用创建默认值修复，本脚本只覆盖存量；生产执行另行按发布单审批。

## 手工脚本附页（manualScripts）

`sys_platform_flow-clean-dml.sql`（仅 MySQL）是停服维护窗口的平台 Flow 基线重置脚本：清空 `sys_platform_flow_*` 系列表后仅回填 5 个平台默认 Flow 的已发布版本，与 `FlowContentHashTool` 的维护窗口流程配套使用。它不是编号迁移步骤，登记在 execution-manifest.json 的 `manualScripts` 附页中；执行前必须备份并核对默认定义与内容摘要，不得自动执行、不得在业务时段运行。PostgreSQL 无对应维护场景，不提供该方言版本。
