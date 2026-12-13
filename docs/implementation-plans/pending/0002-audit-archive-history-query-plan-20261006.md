# 审计归档与历史查询实施计划

> pending 编号 **0002**（原编号 023）。

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../../deploy/current-environment-acceptance-20261019.md)。

- 日期：2026-10-06
- 状态：后置待启动；只有[OSS独立实施计划](../021-oss-storage-file-upload-plan-20261006.md)完成验收后才开启本任务。
- 仓库：`spark-iam-server`、`spark-user-web`〔2026-11-15 校准：原稿写 apollo-user-center，系产品化迁移前旧称〕；消费已完成的OSS SDK能力，不重复实施配置与上传基础设施。
- 决策：MySQL近期数据 + 现有OSS归档文件 + 后台文件扫描；不引入ClickHouse等中间件。
- 用户亲自执行代码生成；先交付完整中文表/字段注释的建表SQL及生成清单。

> **现状校准（2026-11-15，对照最新实现）**
>
> 1. **OSS 门禁口径（2026-12-10 更新）**：021 目标环境验收（有效快照/完整上传/故障恢复）**已完成、已发布生产**（2026-12-10 用户确认；O-01~O-06 留证细节待补录）。A0 门禁已满足，本计划可启动。
> 2. **迁移编号**：§9 原稿「当前源码已有 0045」过期——现行序列为 `scripts/sql/v2/{mysql,postgresql}` 双方言（增量已至 0013，基线整库脚本内联至 0013），本计划新表从 **v2/0014 起编号**（2026-12-10 再校准：0013 已被 tenant-bootstrap-template 占用）。
> 3. **0041 契约引用失效**：§3「tenant_id 按 0041 后契约」所指 0041（里程碑 M0 契约）已随里程碑组退役删除；tenant_id 语义以 `sys_iam_audit_record` 现行表结构为准。
> 4. **归档范围补评估**：`sys_client_auth_attempt`（凭据尝试防护，2026-10-06 后成为高频表）不在原稿 §3 范围表内，A1 冻结范围时补评估归档或留存清理归属（清理侧与 [0001 审计留存](0001-audit-retention-implementation-plan.md)衔接）。
> 5. **与 0001 的归档边界**：0001 Phase 1 用数据库归档表、Phase 2 P2-4 才切对象存储且明确以本计划为准——两份计划不重复建 OSS 归档；实施顺序上 0001 Phase 1 可独立先行。

## 1. 启动门禁与范围

OSS计划O6完成并满足其第10节后启动A0。门禁未通过时，不实现归档表/任务/历史查询页面，不启用归档或源清理；本文件只保留后续设计。先验收固定clientId、不可变操作快照、真实私有桶与权限、配置刷新、原位置读取和现有大小文件兼容。

本任务新增归档清单、可靠归档/清理、异步历史查询及结果导出；spark-user-web审计中心单独新增“审计归档管理”和“历史审计查询”菜单。平台OSS配置继续归属平台管理。

## 2. 数据模型与用户生成交接

所有表及全部字段中文注释落实到MySQL COMMENT和Kingbase COMMENT ON，包含状态合法值、时间边界/时区、计数单位、租户范围、敏感信息限制。

| 表名 | 表注释 |
| --- | --- |
| sys_audit_archive_batch | 审计数据归档批次 |
| sys_audit_archive_object | 审计归档文件清单 |
| sys_audit_job_lease | 审计后台任务执行租约 |
| sys_audit_history_query_task | 已归档审计数据查询任务 |
| sys_audit_history_query_file | 历史审计查询候选文件快照 |
| sys_audit_history_query_result | 历史审计查询临时结果 |

归档字段分别说明clientId为原固定客户端、Bucket/对象键为原位置、SHA-256为压缩字节摘要、record_count为记录条数、size_bytes为压缩字节数；租约token为防过期持有者提交的递增令牌；retain_until为保留至时间，expires_at为临时结果到期时间。完整字段结构按后续章节在A1冻结，不能用本段替代SQL逐字段注释。

A1先交付SQL、索引约束、生成包路径/范围及冲突清单；A1b由用户安排建表并亲自执行生成器，用户确认后再实现。代理不得运行生成器或手写同等骨架绕过交接，内部任务表不得生成公开通用CRUD。

### 2.1 A1 建表字段级草案（评审用，A1 冻结时定案）

> 2026-12-10 补充：字段级草案并入本计划，不另立 SQL 文件；A1 冻结时按本表产出正式双方言 SQL。
> 约定：主键为应用层雪花 ID（BIGINT，无自增）；时间统一 TIMESTAMP(3)（时区语义见冻结点 1）；
> 布尔字段方言隔离（MySQL TINYINT(1) / PostgreSQL BOOLEAN）；Kingbase 需单独验证，不自动等同 PostgreSQL；
> 迁移编号从 **v2/0014** 起。

**sys_audit_archive_batch（审计数据归档批次）**

| 字段 | 类型 | 中文注释要点 |
| --- | --- | --- |
| id | BIGINT | 主键（应用层雪花ID） |
| tenant_id | VARCHAR(64) | 租户领域隔离标识；平台级全局批次用平台租户标记 |
| category | VARCHAR(64) | 归档类别（security-audit-record / operate-log / login-log 等） |
| data_range_start / data_range_end | TIMESTAMP(3) | 数据范围起始（含）/ 截止快照（不含，原始事件时间） |
| snapshot_rule | TEXT | 可复现快照：确定成员集合的选取规则，不能仅存 MAX(id) |
| selection_rule | VARCHAR(255) | 选取规则摘要（类别/租户/日期分组、按字节拆分） |
| record_count | BIGINT | 记录条数 |
| manifest_sha256 | CHAR(64) | manifest 摘要（SHA-256，覆盖记录键与内容摘要） |
| archive_status | VARCHAR(16) | PREPARING/UPLOADING/VERIFYING/VERIFIED/FAILED |
| cleanup_status | VARCHAR(16) | NOT_STARTED/RUNNING/COMPLETE/FAILED |
| retry_count | INT | 重试次数 |
| lease_token | BIGINT | 租约递增 fencing token（更新/提交必须匹配） |
| created_at / updated_at / completed_at | TIMESTAMP(3) | 时间戳 |

索引：(archive_status, cleanup_status)、(tenant_id, category, data_range_start)。

**sys_audit_archive_object（审计归档文件清单）**

| 字段 | 类型 | 中文注释要点 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| batch_id | BIGINT | 所属归档批次 |
| client_id | VARCHAR(128) | 原固定客户端标识 |
| config_id | VARCHAR(128) | OSS 配置引用 |
| location_revision | VARCHAR(64) | 位置 revision（原位置读取校验；是否保留见冻结点 3） |
| bucket / object_key | VARCHAR(255/512) | 桶名 / 对象键（原位置；对象键不含账号或姓名） |
| format_version | VARCHAR(16) | 归档文件格式版本（UTF-8 JSON Lines + gzip） |
| size_bytes | BIGINT | 压缩字节数 |
| sha256 | CHAR(64) | 压缩字节摘要（SHA-256） |
| record_count | BIGINT | 记录条数 |
| version_id | VARCHAR(128) | 对象版本ID（供应商支持时） |
| retain_until | TIMESTAMP(3) | 保留至时间（到期删除前检查冻结与在途查询引用） |
| frozen | 布尔 | 冻结状态（冻结对象不参与到期删除） |
| verify_status / verified_at | VARCHAR(16) / TIMESTAMP(3) | PENDING/VERIFIED/FAILED / 校验通过时间 |
| created_at / updated_at | TIMESTAMP(3) | 时间戳 |

唯一 (bucket, object_key)；索引：batch_id、retain_until、verify_status。

**sys_audit_job_lease（审计后台任务执行租约）**

| 字段 | 类型 | 中文注释要点 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| lock_name | VARCHAR(128) | 租约名称（区分归档/清理/查询等任务类型，唯一） |
| holder | VARCHAR(128) | 持有者（实例标识） |
| expires_at | TIMESTAMP(3) | 到期时间（到期自动释放） |
| fencing_token | BIGINT | 递增 fencing token（防过期持有者提交） |
| created_at / updated_at | TIMESTAMP(3) | 时间戳 |

**sys_audit_history_query_task（已归档审计数据查询任务）**

| 字段 | 类型 | 中文注释要点 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| tenant_id | VARCHAR(64) | 租户领域隔离标识（跨租户平台查询单独授权） |
| subject_id | VARCHAR(64) | 提交主体引用（脱敏） |
| category | VARCHAR(64) | 归档类别（必选） |
| condition_json / condition_version | TEXT / VARCHAR(16) | 有类型查询条件 JSON（禁任意表达式/SQL/不受限正则）/ 结构版本 |
| range_start / range_end | TIMESTAMP(3) | 查询时间范围起始（含）/ 截止（不含） |
| progress | INT | 扫描进度（语义见冻结点 4） |
| status | VARCHAR(16) | 任务状态（枚举见冻结点 4，须含 RUNNING/SUCCEEDED/PARTIAL/FAILED/CANCELLED/TRUNCATED） |
| partial / truncated | 布尔 | PARTIAL（须标识未扫描范围）/ TRUNCATED（超限，要求缩小范围） |
| timeout_at | TIMESTAMP(3) | 超时时间 |
| error_code | VARCHAR(64) | 错误码 |
| result_count | BIGINT | 结果数 |
| unscanned_scope | TEXT | 未扫描范围（PARTIAL 时标识） |
| expires_at | TIMESTAMP(3) | 任务过期时间 |
| lease_token | BIGINT | 租约递增 fencing token |
| created_at / updated_at / completed_at | TIMESTAMP(3) | 时间戳 |

索引：(tenant_id, created_at)、status、expires_at。

**sys_audit_history_query_file（历史审计查询候选文件快照）**

| 字段 | 类型 | 中文注释要点 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| query_task_id | BIGINT | 所属查询任务 |
| archive_object_id | BIGINT | 归档对象引用（任务创建时快照） |
| object_key | VARCHAR(512) | 快照时的对象键 |
| sha256 | CHAR(64) | 快照时的压缩字节摘要 |
| scan_status | VARCHAR(16) | 扫描状态（枚举见冻结点 4） |
| error_message | VARCHAR(512) | 扫描错误信息（损坏/缺失等） |
| created_at | TIMESTAMP(3) | 时间戳 |

唯一 (query_task_id, archive_object_id)。

**sys_audit_history_query_result（历史审计查询临时结果）**

| 字段 | 类型 | 中文注释要点 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| query_task_id | BIGINT | 所属查询任务 |
| stable_record_key | VARCHAR(255) | 稳定记录键（源类别 + 源主键，唯一去重；构成规则见冻结点 5） |
| tenant_id | VARCHAR(64) | 租户领域隔离标识 |
| category | VARCHAR(64) | 源归档类别 |
| occurred_at | TIMESTAMP(3) | 原始事件发生时间（排序字段） |
| payload_json / payload_version | TEXT / VARCHAR(16) | 版本化脱敏 payload（不复制凭据和内部密钥引用）/ 结构版本 |
| expires_at | TIMESTAMP(3) | 临时结果到期时间（TTL 清理） |
| created_at | TIMESTAMP(3) | 时间戳 |

唯一 (query_task_id, stable_record_key)；索引：(query_task_id, occurred_at, id)、expires_at。

**A1 冻结点清单**

1. 时间字段时区语义：无时区 + 显式 UTC 记录，还是带时区（§4「时间明确时区/偏移」要求）。
2. 布尔字段方言：MySQL TINYINT(1) / PostgreSQL BOOLEAN，确认实体映射与生成器输出一致。
3. `location_revision` 是否保留：取决于 OSS 配置模型是否暴露位置 revision，不支持则删。
4. `progress` / `status` / `scan_status` 完整状态机枚举（查询任务须含 PARTIAL/TRUNCATED 语义）。
5. `stable_record_key` 构成规则：按类别定义「源类别 + 源主键」稳定键格式。
6. 租户语义：跨租户/平台批次与查询的 tenant_id 标记方式（平台租户标记 vs 空）。
7. `snapshot_rule` / `manifest_sha256` 序列化形态：可复现快照与 manifest 的具体结构。
8. 索引精确形态：按真实查询模式复核草案默认索引。
9. `condition_json` 有类型条件 schema：按归档类别定义，禁任意表达式/SQL/正则。

## 3. 归档范围与保留策略

| 表 | 处理策略 |
| --- | --- |
| sys_iam_audit_record | 首批可靠安全审计归档；event_id 幂等，tenant_id 语义以现行表结构为准（原「0041 后契约」已随里程碑组退役） |
| sys_operate_log、sys_login_log | 第二批；类别独立适配，源表+主键为稳定键；检查历史 CRUD 修改/删除路径 |
| sys_protected_field_reveal_audit | 敏感访问证据，独立权限和保留策略 |
| sys_platform_flow_resolution_audit、sys_iam_event | 运行诊断归档；替换相应直接过期删除链路 |
| sys_social_provider_secret_audit | 先排查用于密钥状态推导的读依赖；含 UNBIND，不可按 WRITE/ROTATE 限定；解除依赖后归档 |
| sys_iam_audit_outbox、sys_platform_flow_event_outbox | 投递队列，按确认完成状态短期清理，不进入通用历史明细扫描；重试/在途/死信不能按时间直接删除 |
| sys_iam_event_retention_lease、sys_protected_field_migration_failure | 状态辅助数据，不进入通用归档 |

保留天数、冻结规则、扫描限额均配置化。近期 30/90/180 天、临时结果 1～7 天仅为讨论范围，上线前根据业务追溯、合规要求和容量测量定值；不在迁移里直接启用清理。MySQL DELETE 不保证物理文件立即缩小；分区及空间回收另行评估唯一键、数据库版本和维护窗口。

## 4. 归档模型与可靠流程

建议表：sys_audit_archive_batch、sys_audit_archive_object、sys_audit_job_lease。批次记录租户、类别、数据范围、归档截止/快照、记录数、选取规则、manifest 摘要、状态、重试、租约 token；对象记录 clientId/configId、位置 revision、桶、键、格式版本、压缩大小、SHA-256、记录数、版本ID（支持时）、保留期限、冻结及校验时间。

文件采用 UTF-8 JSON Lines + gzip；每行包含源类别、稳定记录键、tenantId、原始事件时间和版本化 payload。Long ID 用字符串，时间明确时区/偏移，避免 JS 精度与时区歧义。保持原有脱敏边界。按类别、租户、日期分组、按目标文件字节数拆分，避免一条记录一个对象。对象键不包含账号或姓名。

步骤：

1. 以短数据库事务认领批次并保存确定的成员集合/可复现快照；不能仅保存 MAX(id) 假定并发记录全部可见。
2. 有界读取并流式生成本地文件，计算压缩字节 SHA-256；manifest 保存记录键与内容摘要，可验证源记录未变化。
3. 保存确定且不可复用到其他内容的对象键，File + delete=false 上传。重试发现同名文件时回读验证，内容不同报冲突，禁止覆盖。
4. HEAD 检查大小；回读同一对象版本（支持时）校验 SHA-256、解压可读性、模式版本及记录数。
5. 校验成功后事务标记 VERIFIED，并登记可查询清单；manifest 同步对象存储，清单数据库仍需备份。
6. 仅清理已归档且源内容未变化的成员，使用有界主键集合/条件删除。并发变更记录不得直接删，重新归档或拒绝其修改。数据库删除提交后更新清理进度；崩溃后可幂等恢复。
7. 完成标记 COMPLETE，释放本地文件。迟到写入的旧时间记录进入后续批次，不因日期已归档被遗漏。

状态分为 archive_status（PREPARING/UPLOADING/VERIFYING/VERIFIED/FAILED）与 cleanup_status（NOT_STARTED/RUNNING/COMPLETE/FAILED）。失败保留源数据；验证通过、清理失败可下载并继续清理，不重复创建已验证归档。

租约含持有者、到期时间和递增 fencing token，更新/提交必须匹配 token；长任务续租、失租即停止产生可见结果或清理。任何网络读取和上传不得放在长数据库事务中。对象条件创建尚未实现时，必须用唯一对象键、独占批次和写入权限约束并发；若不能保证不覆盖，则不启用自动源数据清理。

## 5. 异步历史查询

建议表：sys_audit_history_query_task、sys_audit_history_query_file（候选文件快照）、sys_audit_history_query_result。任务保存主体/租户、类别、条件JSON及版本、截止范围、进度、超时、错误码、结果数、截断标记、过期时间和租约 token。结果按 task_id + 稳定记录键唯一去重，保留版本化脱敏 payload 与排序字段；不复制凭据和内部密钥引用。

1. 必选类别、时间范围，先验授权并限额；从 VERIFIED 且未删除清单选取文件，固定 manifest 集合。
2. SDK 显式 clientId 读取，流式解压逐条过滤；按归档类别定义有类型的条件，禁止任意表达式、SQL或不受限正则。
3. 成员快照固定后新完成的归档不自动加入；页面明确“截至任务创建时可用归档”及覆盖范围，不能暗示覆盖所有历史。
4. 输出批次写临时结果，按发生时间+稳定键排序；任务完成后再允许普通分页。重试采用按文件检查点与幂等结果，避免重复记录。
5. 单文件损坏/缺失、超时、取消、失租时不能标为完整成功。若返回部分结果，必须 PARTIAL 并标识未扫描范围；数量上限触发 TRUNCATED，要求缩小范围。
6. 查询结果短期回收；导出文件使用 AUDIT_QUERY_RESULT 配置，保存任务与对象引用，权限和到期清理跟随结果。

限额：每任务文件数、压缩扫描字节、解压字节、单行长度、最大记录数、时长、磁盘配额；每租户/主体及全局并发；有界下载超时。防止压缩炸弹与恶意巨行。每次查看、下载、导出都重新鉴权，权限撤销后不能沿用任务创建时的许可；跨租户平台查询单独授权。结果表按量限额与TTL清理，不让结果复制再次扩大业务库。

近期和历史页面第一期显式切换，分别分页；未来统一查询另立计划，不按固定日期简单拼接两套结果。

## 6. 管理接口与前端

以下为拟新增契约，实施前在真实 Controller、Bearer 路由和前端代理中确认：

| 基础路径 | 能力 |
| --- | --- |
| /admin/observability/audit-archives | 列表/详情、文件下载、校验、重试、冻结与到期状态 |
| /admin/observability/audit-history-queries | 创建任务、状态、取消、结果分页、导出 |

具体 HTTP 方法与请求模型在 A1 冻结；读取 GET，创建 POST，更新 PUT/PATCH，下载专门 GET；副作用不放 GET。分页有稳定排序和最大页大小；异步请求返回任务标识与状态查询地址。协议错误与业务错误模型保持现有边界；类级路由以测试锁定。

### 6.1 spark-user-web 菜单与页面归属

沿用现有 `src/router/modules/audit-center.ts` 的审计中心路由与 `menu.audit_center` 名称，在其下新增独立 **“审计归档管理”** 菜单。建议路由 `/audit-center/audit-archive-management`，在实施时依现有命名与菜单来源冻结。文件 OSS 配置仍放“平台管理”，归档内容不放入存储配置页面。

| 菜单 / 页面 | 职责 |
| --- | --- |
| 平台管理 → 文件存储配置 | OSS 连接、用途、固定 clientId、桶权限、绑定；不展示归档明细 |
| 审计中心 → 审计归档管理（新增独立菜单） | 管理已上传 OSS 的归档批次与文件：类别/时间/租户/状态筛选、记录数/大小/归档时间/保留期限、详情、下载、校验、按失败阶段重试、冻结状态 |
| 审计中心 → 历史审计查询（新增菜单） | 提交条件查询、任务进度、结果分页及导出；归档详情可跳转并预填所属类别/时间/批次 |

归档管理默认展示已上传对象（包含待校验、验证失败、已验证及清理未完成），仅已验证且通过当前鉴权的对象允许正常下载/查询；其他状态显示明确的限制与恢复操作。尚未上传的失败批次通过“全部批次/失败任务”筛选查看，不能伪装为已存在归档文件。

列表以归档清单为准，不遍历 Bucket 暴露任意对象；详情展示批次和文件关系、原始数据范围、完整性与源数据清理状态，隐藏凭据及长期签名地址。单批多文件提供文件子列表；下载、校验、重试操作紧邻所属文件/批次。

菜单、路由、按钮均接入现有权限系统，并同步菜单数据迁移、语言包与 BFF 转发后的真实后端路径。归档查看权限控制菜单和路由入口，下载、校验、重试、冻结独立授权；仅前端隐藏按钮不能代替后端校验。平台管理员跨租户查看需独立权限，租户管理员不允许通过筛选参数切换租户。

下载链接短期且不持久化，优先后端流式鉴权。签名直链仅在明确需要时采用，签发审计不冒充下载完成证据。

权限拆分：配置查看/编辑/凭据轮换/绑定/建桶/授权，归档查看/下载/校验/重试/冻结，历史查询/查看/导出。按钮权限不能替代后端检查。平台跨租户动作须显式授权。配置与桶操作只写脱敏审计；查询、下载等管理行为记录独立元事件，避免逐条扫描生成审计导致递归放大。

## 7. 后置实施阶段

| 阶段 | 内容 | 验收 |
| --- | --- | --- |
| A0 | 确认OSS完成门禁，核对审计表量、保留要求、权限、限额 | 基础设施证据可追溯，不重新开发OSS |
| A1 | 归档/查询表、完整中文注释、双库SQL、API/状态、生成清单 | 字段语义及恢复策略评审通过 |
| A1b | 用户执行代码生成 | 用户确认后继续依赖表的业务实现 |
| A2 | 安全审计归档试点，只归档不清理 | 覆盖/摘要/恢复及真实存储验证通过 |
| A3 | 异步扫描、结果分页/导出、权限限额 | 部分/截断明确，无越权，结果与源样本一致 |
| A4 | 审计中心独立菜单和管理页面 | 已上传归档筛选、详情、下载、校验、重试、关联查询浏览器验收 |
| A5 | 校验后清理、直接留存删除切换、逐表扩展 | 变化/迟到记录保留，失租/崩溃不丢数据 |
| A6 | 灰度、容量、多实例、备份恢复 | 查询可用、清单恢复、冻结/到期清理及故障演练通过 |

## 8. 验证矩阵与命令

### 必测行为

- SDK：上传成功/超时/响应丢失、本地文件保留、连续调用、元信息差异、流异常关闭、配置不存在、403/404、凭据轮换、多线程刷新。
- 配置：枚举与字典一致、通用字典写路径保护、密钥不回显、不出日志、用途/前缀错误、停写可读历史、紧急禁读、已引用不可删改位置。
- 归档：相同 key 不同内容冲突、上传后进程崩溃、验证后清理前崩溃、删除后进度更新前崩溃、迟到记录、源内容被更新、租约失效和重复执行。
- 查询：类型条件、时间边界与时区、大 Long ID、稳定排序、重试去重、损坏 gzip、巨行/解压上限、任务过期、越租户、主体权限撤销、扫描覆盖范围。
- 实际基础设施：真实私有桶/服务账号、读写/删除权限分离、存储不可用、两实例并发与凭据刷新、备份清单恢复及抽样文件还原。

### 建议命令（执行前确认各仓库 AGENTS、JDK 与现有 scripts）

```bash
# Apollo：JDK 8，在 apollo-user-center 执行
mvn -pl authorization-server -am test
mvn -pl authorization-server -am package


# 前端：在 spark-user-web，按 package.json 核对命令
pnpm type-check
pnpm build
```

选择性 Java 测试按实际新增类名加 -Dtest，并在反应堆需要时使用 -Dsurefire.failIfNoSpecifiedTests=false。不要为共享 target 并行运行 Maven。新增 aliyun 能力时补相应模块验证。静态/单测、构建、真实数据库/OSS、浏览器、多节点证据分别记录，不能互相替代。

## 9. 迁移、灰度与回退

- 迁移编号在实施时从最新索引分配；现行序列为 `scripts/sql/v2/{mysql,postgresql}` 双方言、增量已至 0013，本计划新表从 **v2/0014 起**编号（2026-11-15 校准，原「0045」为旧编号系列；2026-12-10 再校准：0013 已被 tenant-bootstrap-template 占用）。同步 MySQL 与 PostgreSQL/Kingbase 脚本、README、预检/后验和必要回滚资产。
- 建表 SQL 必须包含完整中文表/字段注释，先交付用户审阅及代码生成清单；代码生成由用户亲自执行，生成完成后继续实现。
- 增量建表、初始化内置字典及权限；不改写原审计表历史值、不迁移明文凭据。表结构与字典唯一性需按实际库验证。
- OSS 基础设施源码与本地联调已完成，目标环境验收（有效快照、完整上传、故障恢复）已完成、已发布生产（2026-12-10 用户确认，见 [021](../021-oss-storage-file-upload-plan-20261006.md) 状态行与 §1 门禁；留证细节待补录），本任务确认实际依赖和绑定后即可启用归档。新归档/查询/源清理分别有开关，源清理默认关闭。
- 对 sys_iam_event 等已存在直接清理任务，在归档切换前确认部署配置并暂停相应删除；回退不得自动重新启用直接删除。
- 先小时间范围只归档，人工比对和真实下载查询通过后，允许该类别清理。限制每次清理数量与时间，不执行全表删除。
- 回退时停止新任务和源清理，保留表、归档对象、配置引用及结果。已经清理的源记录不会因回退应用自动恢复；恢复需从验证过的文件在隔离环境重建，评审后再处理原表。
- 到期对象删除前检查冻结、运行中的查询引用及保留期。对象删除与数据库事务非原子，使用 DELETING/DELETED 状态幂等恢复；清单保留删除证据。

## 10. 运行指标与容量验收

记录归档积压、批次耗时、上传/校验失败、源清理数量、失租次数、查询排队/扫描字节/耗时/失败/截断、临时结果量、孤立测试对象和配置版本落后实例。指标标签不包含用户ID、对象键、任务ID等高基数信息；详情放脱敏事件。

容量测试用实际记录分布测量：日增记录与字节、压缩率、每文件扫描时间、回读带宽、查询匹配率、结果表空间、并发对认证主链路的影响。后台 I/O、CPU 和数据库连接设置独立预算；达不到允许的影响范围时降低并发或拆分任务部署，不用未经测量的性能承诺通过验收。

## 11. 决策与完成标准

确认MySQL+OSS异步查询、验证后源清理、查询覆盖和部分结果显式表达。用途枚举、固定clientId、SDK快照与Bucket能力以OSS计划为唯一基础设施契约。本任务不修改其职责。

完成标准：归档完整且可恢复、历史数据可授权查询分页导出、审计中心独立菜单可用；源清理不丢变化或未归档记录，真实OSS/浏览器/多实例及恢复演练完成。

[整体设计参考图](../../diagrams/process/oss/oss-storage-audit-archive/oss-storage-audit-archive-20261006.svg)同时展示前置OSS与后置归档，不能据图把两任务并行启动。
