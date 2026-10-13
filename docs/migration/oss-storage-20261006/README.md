# OSS O1 / O1b SQL与用户代码生成交接

2026-10-06。本文件交付结构与契约。**用户已确认0046表建好，并随后明确授权代理执行生成器（模块5，作者zhouxinlei）；Java持久层已生成，业务及SDK尚未实现**。代理未执行数据库迁移，0047执行状态未确认。本轮只允许OSS基础设施与现有附件链路，不实施审计归档、历史查询、源数据清理或归档菜单。

## 当前源码与证据

| 独立仓库 | 分支 / HEAD | 已有差异（保留） | 依赖基线 |
| --- | --- | --- | --- |
| sparkzxl-framework | feature-2.0.1 / 592524555570051ba8799ce8cd842c569cec85fe | 未跟踪.idea | OSS 2.0.1-SNAPSHOT，Java 8；RustFS AWS SDK BOM 2.42.0 |
| apollo-user-center | feat-passkey / fc1123eb4bbf1f9b620a7e11911947372d6faa52 | 3个.idea文件、实施计划README修改及4个未跟踪计划资产 | Java 8 / Boot 2.7.9；OSS 2.0.1-SNAPSHOT、MinIO 8.6.0、Nacos 2.5.1 |
| apollo-user-web | feat-passkey / bb55d981796534ee9df42f2d8ba9fe048d964c12 | 干净 | Vue 3 / Vite 5.4.14，实际package.json为antdv-next 1.5系列；非Arco基线 |
| phoenix-framework | feat-localization-adaptive / fcef18cad9bb0aa3814a54129def0f78d7f4a288 | 未跟踪.idea | Java 8，OSS 1.0.6-SNAPSHOT，MinIO 8.6.0、Aliyun 3.17.2；没有RustFS适配 |
| apollo-file | feat-oss-refresh / 37768d390285ef9d09068877cb182dfdec747ead | 未跟踪.idea | Java 8 / Boot 2.7.15；Phoenix OSS 1.0.6-SNAPSHOT、MinIO 8.6.0、Nacos 2.5.1 |
| apollo-dataflow | spark-iam-migration / 02374e55b3f2f4662ace03d5c58dec1533a5e200 | AGENTS.md修改、未跟踪.idea | Java 8 / Boot 2.6.6；Phoenix OSS 1.0.6-SNAPSHOT、MinIO 8.6.0、Nacos 2.5.1 |

三服务分别使用JDK8运行离线`mvn -o -pl <module> dependency:tree`均成功，完整相关依赖树见同目录三个`*-dependencies.txt`。这是本地Maven解析证据，不证明部署中的Jar、供应商版本、Nacos内容或文件落点。Framework/Phoenix无目标模块AGENTS，依据根README/POM及源码检查；中心/Web/dataflow已读取最近AGENTS。SDK源码目录不在当前可写根，实际修改时须通过工具权限流程；本轮没有修改这些目录。

## SQL执行与迁移门禁

正式编号为0046 / 0047，已经登记两库execution-manifest。执行顺序：0046结构 → 0047字典 → 用户代码生成 → 生成产物审查 → 业务实现及环境验收。manifest登记不表示授权执行。

- [MySQL 0046](../../../scripts/sql/spark-iam-migration/mysql/0046-oss-storage-foundation-mysql.sql)
- [Kingbase 0046](../../../scripts/sql/spark-iam-migration/kingbase/0046-oss-storage-foundation-kingbase.sql)
- [MySQL 0047](../../../scripts/sql/spark-iam-migration/mysql/0047-oss-purpose-dictionary-mysql.sql)
- [Kingbase 0047](../../../scripts/sql/spark-iam-migration/kingbase/0047-oss-purpose-dictionary-kingbase.sql)

用户已确认表建好；本轮生成器成功读取本机MySQL `apollo_admin`元数据，不能将其视为其他部署环境；Kingbase采用已确认的业务schema（必须设置正确search_path）。不记录口令。MySQL要求5.7.8+；Kingbase采用PostgreSQL兼容模式，仍需真实实例验证。

执行前导出结构与可恢复数据备份，并以本次执行前导出的 `sys_attachment_record`、`sys_dict`、`sys_dict_category` 结构为准完成核对。先**单独执行SECTION 0**，任何异常非空停止；不要无条件跑整文件。0046要求6个新表、8个新附件列均不存在；0047要求字典编码及保留ID未占用。首次DDL故意不使用IF NOT EXISTS掩盖异构结构。MySQL DDL不可事务回滚；部分成功后核对执行台账和实际结构、制定余项修复，不能盲目重放。Kingbase可在明确事务中执行DDL并在后验失败时回滚。

每个新表/新增字段都有中文注释。两库使用同一schema-contract.json生成语义；DATETIME(3)/TIMESTAMP(3)均为应用转换后写入的UTC无时区时间，TINYINT/SMALLINT均用Integer表达0/1。所有新主键为应用ASSIGN_ID Long，不使用数据库自增。JSON用TEXT映射String，由应用校验schema、大小及敏感信息。状态为固定字符串编码。MySQL5.7不依赖CHECK；合法状态、用途一致性、布尔范围、不可变位置及正数限制由业务事务强制执行，尚未实现。

所有新表全局管理或内部持久层不能被租户插件错误追加tenant_id；显式配置Mapper边界。上传会话含tenant_id，但每次请求还需owner_subject_id鉴权。附件原主键是`(tenant_id,id)`，不能改成仅id，也不能按裸id缓存后跳过鉴权。引用关系由应用事务维护，不依赖跨库外键；严禁公开通用删除配置以绕过引用检查。clientId仅允许小写ASCII，唯一索引使用MySQL utf8mb4_bin；Kingbase部署排序规则须验证同等唯一语义。

sys_oss_publication_target是版本分配/目标行锁内部表；不能仅靠进程锁分配单调版本。发布任务同一目标版本唯一，request_id幂等。目标租约/fencing只能保护DB提交，远端还需Nacos CAS（实际client版本2.5.1，服务端版本及API能力待确认）及回读；不能用DB fencing冒充远端互斥。

0047仅初始化内置展示字典，不能证明CRUD/批量导入/分类删除保护已实现。禁用保留历史展示及读取；PUBLIC_ASSET不改桶策略。保留ID2061006000000000100～104已写预检，冲突时先重新分配并同步双库，不覆盖既有记录。

## 生成表及范围

目标模块均为`authorization-server`；选择模块序号5（administration/platform）。基础包`org.apollo.oauth.administration.platform`。

| 表 / 生成类型 | 生成范围 | 输出限制 |
| --- | --- | --- |
| sys_oss_storage_config / OssStorageConfig | Entity、Mapper/XML、Repository；管理骨架可留在隔离目录供后续改造 | 不接入通用CRUD；DTO/VO不能回显secret_ref，更不能密钥；凭据输入使用专用只写DTO |
| sys_oss_purpose_binding / OssPurposeBinding | Entity、Mapper/XML、Repository；管理骨架待后续DDD改造 | 不允许租户浏览器任意选择clientId；可信用途/作用域验证 |
| sys_oss_storage_check_task / OssStorageCheckTask | **仅Entity、Mapper/XML、Repository** | 不生成或接入Controller、通用Service/DTO/VO |
| sys_oss_publication_target / OssPublicationTarget | **仅Entity、Mapper/XML、Repository** | 内部版本及租约，不公开CRUD |
| sys_oss_config_publication / OssConfigPublication | **仅Entity、Mapper/XML、Repository** | 内部发布队列，不公开payload_json CRUD |
| sys_oss_upload_session / OssUploadSession | **仅Entity、Mapper/XML、Repository** | 内部状态机，由现有FileChunk入口操作；不公开uploadId/桶/对象键/clientId |
| sys_oss_upload_record / OssUploadRecord | 仅生成到隔离目录，对照并合并8个新增字段 | 原Entity/Mapper/Repository/Controller/Service/Convert/DTO全都禁止整体覆盖 |

Entity → `infrastructure.entity`；Mapper → `infrastructure.mapper`；Repository接口 → `domain.repository`；实现 → `infrastructure.repository`；XML → `authorization-server/src/main/resources/mapper`。应用行为待O1b后落`application.service`，纯命令/结果不含HTTP注解；HTTP DTO与校验/Jackson落`interfaces.model`，Controller落`interfaces`。

**生成器风险**：MybatisPlusGenerator当前所有层enableFileOverride，自定义输出会生成通用Controller、Service、DTO/VO，并把HTTP模型输出到application/model；TINYINT映射Integer、SMALLINT映射Boolean，不适合Kingbase状态字段。不要原样对生产源码目录执行all。建议你在隔离checkout/临时输出目录生成上述明确表清单，禁用Controller及customFile输出（内部表）、禁用覆盖，状态SMALLINT固定Integer。此前交接约定由用户执行；用户在本轮明确授权代理运行现有生成器，代理按模块5、作者zhouxinlei执行，无需手写替代骨架。

生成前扫描同名文件：新6类当前无同名产物，AttachmentRecord已有Entity、Repository、Mapper及相关业务链路。先保存git diff，生成后保留产物清单及新diff，不覆盖旧附件逻辑。若模板只能全量生成，所有产物先留在隔离目录，内部表的HTTP产物不得进入运行源码。完成后告知“生成完成”、产物目录/目标库schema及实际生成范围；随后检查生成类型、DDD、复合主键、密钥边界、租户和路由。

## 历史数据与回退

本轮不猜测历史部署配置：新附件定位列可空，历史状态UNRESOLVED。先导出按租户、桶、原对象键/URL的清单，再以已确认历史Endpoint/账号能力和真实HEAD/回读建立config_id/client_id/location_revision证据；未知项隔离，不能直接设为当前默认配置。旧主体归属未知也不能凭同租户MD5授权。回填SQL待有真实映射后单独交付。

保留旧运行配置直到Nacos新版本及旧文件读取通过。回退保留新增表/列和原位置，不能恢复默认桶猜测；一旦已写业务数据禁止DROP回退。远端回退以DB受控恢复后发布更高publicationVersion。远端namespace/group/DataId原文、差异、摘要、权限范围、回退版本尚未取得，本轮没有发布或修改远端。

## 未关闭的O0环境项

实际MinIO/RustFS/Aliyun部署版本、私有桶/账号管理API、旧附件来源、Nacos namespace/group和服务端CAS支持、共同SecretStore及消费端解析权限均未核实。不能把secret_ref字段当成已完成秘密分发。apollo-file初始化长期凭据下发的外部直连调用方尚未确认；已定位InitializationServiceImpl。dataflow后台入口至少包括FileUploadJob、TradingAnnouncementMqConsumer、FileContext，均需显式操作域，不能只改HTTP。

代理未执行数据库迁移、OSS、Nacos、浏览器、多实例验收。O1b生成及持久层审查完成，O2～O6仍未完成；审计归档启动门禁不满足。

## O1b生成执行结果（2026-10-06）

用户后续指令已授权代理调用MybatisPlusGenerator，模块5、作者zhouxinlei。使用现有main的gen.author/gen.moduleKey/gen.tables非交互分支，表清单为0046六张新表及sys_attachment_record；没有选择all。原生成器及数据源配置未修改。

在隔离临时目录运行成功，共91文件；六张新表仅合入30个持久层文件（Entity、Mapper、XML、Repository接口及实现）。所有通用Controller、Service、DTO/VO和Convert留在临时目录，不接入运行源码。附件只从生成产物合并8个新增字段，保留旧Entity的serialVersionUID和唯一@TableId，未覆盖旧Mapper、XML、Repository及业务代码。生成器原始附件产物错误输出双@TableId，已避免合入。

[产物清单](generation-result.json)记录调用入口、作者、模块、临时输出及保留文件。已核对六表所有123字段的Java类型及映射、附件新增字段，源码采用LF。编译验证见[验证记录](verification.md)。已建表的生成元数据证据不等于双库迁移后验、真实OSS/Nacos或业务验收。后续实现仍须检查全局Mapper租户边界、CAS/乐观锁配置、业务授权及只写凭据接口。

## 0048表名调整（2026-10-06）

目标物理表为`sys_oss_upload_session`、`sys_oss_upload_record`。Java类型及Mapper/Repository现已同步规范为`OssUploadSession`、`OssUploadRecord`，VO和缓存builder一并重命名；实体映射、租户清理登记和清缓存SQL同步改用目标名。schema-contract描述0048后的最终结构；0046是已建表的原始步骤，继续保留旧名及八列增量DDL，不能重放或改写为目标名后在已建库执行。生成清单保留真实生成历史，另记录后续映射调整。

- [MySQL 0048](../../../scripts/sql/spark-iam-migration/mysql/0048-oss-upload-table-rename-mysql.sql)
- [Kingbase 0048](../../../scripts/sql/spark-iam-migration/kingbase/0048-oss-upload-table-rename-kingbase.sql)

当前已建库：核对0046六表及附件八列后，只在授权维护窗口执行0048；0047按字典是否已初始化及其预检独立确认，不盲目重放。空白库按0046、0047、0048顺序建立最终结构。先停止普通上传、分片上传、后台任务及租户清理，排空请求并备份，单独运行0048 SECTION 0。旧名缺失、新名占用（包括新旧并存）、附件字段不全均停止；已完成改名也不能重复运行DDL。核对前后行数、结构、索引及历史位置不变，归档后验，再部署新映射。表索引名保持不变，不复制或回填文件记录。

回退必须停用新版本并排空请求，确认旧名未占用后，将两表反向RENAME，再部署旧映射。MySQL用一条RENAME语句包含两表；Kingbase用一个事务包含两条ALTER TABLE。不得删除新增列或历史文件位置。用户于2026-10-06确认0048已执行；本代理未执行迁移，也未独立核验真实数据库后验。

## Java类型及缓存迁移（2026-10-06）

运行源码统一使用OssUploadSession、OssUploadRecord家族。原生成清单仍记录真实生成文件路径，currentRetainedFiles记录现行路径；现有FileOperate/FileChunk入口保持不变。缓存前缀改为`apollo_authorization:oss_upload_record:v2`，新版本不读取包含旧AttachmentRecord类名的缓存，首次访问从数据库重建。旧`apollo_authorization:file_attachment_record:*`缓存最长8小时自然过期；部署须排空旧实例后统一切换，避免混跑及回写旧缓存。缓存失效不等于对象授权验收，租户/主体检查仍按O4推进。无需持久化类型别名或旧Java兼容类；数据库表无需再次改名。

## O3 管理接口与页面验证

受控配置管理、绑定和手动刷新已接入事务发布队列，Web页面及加密凭据部署解析已实施。详见[实施与验证边界](environment/management-api-ui-verification-20261006.md)。桶能力/账号权限及真实发布、服务运行、浏览器、多实例验收尚未完成；计划仍保持部分实现/部分验证，不能启动审计归档。

## O3 桶任务与密钥文件

[桶管理、本地根密钥及真实只读验证](environment/bucket-management-verification-20261006.md)记录配置版本门禁、持久化检查队列、私有桶判定、供应商能力边界和最新证据。用户选择继续AES-GCM文件方案，不接入现有数据保护服务。当前两桶私有检查真实通过，创建/账号管理及队列环境验收尚未完成。

## 0049范围与格式增量交接（2026-10-06）

[SQL、完整语义与生成字段清单](0049-handoff.md)已交付；未执行迁移、未生成新骨架。采用服务级目标、显式挂载与ALL/SELECTED租户范围，取消consumer_services建议；平台不增加大小字段。0046/0048原始DDL和当前schema-contract保持既有基线，0049另有交接契约。此前生成授权不延伸至本轮。

2026-10-06基线合并：用户确认本地0049已执行，范围/格式结构现并入0046，0048负责最终改名，manifest不再登记0049。本地库不重放；未来空白开发/测试库按合并0046、0047、0048初始化。生成已按本轮最新授权执行，详见[更新后的交接](0049-handoff.md)。

最新生成状态：MybatisPlusGenerator、作者zhouxinlei、模块5执行成功；78个隔离产物中合入10个新持久层文件，4实体只合并12个字段。记录见[range-format-generation-result.json](range-format-generation-result.json)，Center相关12项及编译通过。
