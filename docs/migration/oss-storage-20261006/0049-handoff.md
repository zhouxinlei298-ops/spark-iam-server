# 0049 服务级发布范围与附件格式交接

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

2026-10-06更新：用户已确认本地库0049执行完成，并要求在OSS尚未完成开发期间合并建库基线。代理未执行或独立核验迁移；代码生成已按本轮授权完成，多目标/格式策略尚未完成。0049结构已并入两库0046，0048仍负责最终表名调整；执行清单不再包含0049。已有本地库禁止重放0046～0048，也不再执行0049。

## 交付文件与执行边界

- MySQL合并0046（旧脚本集已废弃）
- Kingbase合并0046（旧脚本集已废弃）
- [结构交接契约](0049-schema-contract.json)：新增字段、类型、空值、默认值、中文注释及新表索引的机器可读清单。schema-contract.json现表达合并基线经0048改名后的最终结构；这是用户确认的本地状态，不是代理独立数据库后验。

目标库：本次既有MySQL apollo_admin；其他环境必须确认实际业务库。Kingbase采用目标业务schema及PostgreSQL兼容模式，执行前核对current_schema()/search_path，不能默认public。MySQL 5.7.8+；JSON采用TEXT/String，在应用中严格校验，不依赖MySQL 5.7忽略的CHECK。引用完整性沿用0046的应用事务模式，不新增跨库外键；真实双库执行尚未验证。

空白开发/测试库按合并0046 → 0047 → 0048初始化。0046新增八张表（含两关系表），旧附件补十列，上传会话/配置/目标直接包含范围和格式字段；0048只改上传表名称并核对新增字段保留。先备份、单独执行各脚本结构预检，再执行建库及后验，不无条件整目录重放。MySQL DDL隐式提交，Kingbase执行需按实际模式和维护安排处理；真实双库执行仍未由代理验证。

本地已经执行0049的库不再执行任何合并脚本。原0049仅保留在[历史目录](history/0049-applied-local/README.md)，不在执行manifest中，不用于未来新库初始化或开发测试自动迁移。既有本地行数、位置、版本、任务和授权关系不变；本次未访问数据库。

旧运行时仍不理解新范围/格式字段，保持发布/消费开关关闭，直到生成产物审查、动态目标/租户范围/格式链路及真实验收完成。回退保留结构和业务数据，不DROP，远端仍以更高版本受控发布。

## 目标与授权语义

复用sys_oss_publication_target，namespace_id/group_name/data_id唯一约束保留，队列、分配版本、回读版本、摘要、租约、防护令牌均继续按target_id隔离。DataId由业务侧受控定义，不进入SDK；不按租户拆DataId。示例编码沿用用户原文apollo-platorm、zj-platorm及apollo-oss-config-platorm.yaml，不能擅自修正名称。

| 新目标字段 | 完整含义 |
| --- | --- |
| service_code VARCHAR(64)，可空 | 单一固定消费服务身份；ASCII受控登记编码，部署端固定匹配，HTTP请求不能指定或覆盖。现有三服务及未来登记服务均经业务侧受控目录验证，不在SDK硬编码。NULL仅用于旧目标待确认；启用必须非空。目标曾发布后身份、namespace/group/dataId不可原地变更，建立新目标并单独处理旧订阅撤销。 |
| name VARCHAR(128)，可空 | 管理展示名称；NULL仅旧目标待确认，启用必须非空，不参与授权。 |
| tenant_scope VARCHAR(16)，默认SELECTED | ALL覆盖服务有权处理的全部租户；SELECTED只允许关系表列出的非空可信租户标识。默认SELECTED且无明细代表无租户资格，不能当ALL。 |
| enabled Integer，默认0 | 0停止目标新管理发布资格，1启用；首次禁用目标或绑定不得授予消费资格。关闭调度本身不能撤销远端已发快照，应先在同一目标发布撤销版本并核对消费生效/有效期，再停目标调度。 |
| revision Long，默认1 | 目标定义版本；服务允许范围、租户明细、挂载、启停每次有效变更在锁定目标的同一事务中递增，所有受影响目标分别入队；不替代publicationVersion或配置revision。 |
| version Long，默认0 | 管理并发修改CAS版本，更新WHERE id/version，检查受影响行数；不等于发布防护令牌。 |

新增sys_oss_publication_tenant为目标指定租户明细，sys_oss_publication_config为显式配置挂载。都是内部治理关系，主键id为应用ASSIGN_ID Long；target_id/config_id为Long，tenant_id为String。关系采用物理增删，不增加软删除或enabled列，避免唯一索引允许多个含糊授权行。新增、删除和目标revision更新/相关队列构建必须同一事务。ALL不得保留明细；SELECTED启用前至少一行有效租户；更改模式必须整组校验。不能从请求、旧配置或现有绑定自动推断租户。

| 表/约束 | 作用 |
| --- | --- |
| sys_oss_publication_tenant，uk_oss_publish_tenant(target_id,tenant_id) | 每个目标租户唯一，非空；按目标查完整范围。租户存在性、可信编码和删除规则由管理事务检查。 |
| sys_oss_publication_config，uk_oss_publish_config(target_id,config_id) | 每个目标每份配置仅一条挂载；不由绑定隐式创建。 |
| ix_oss_publish_config(config_id,target_id) | 配置规则/读写/凭据变化时，反查所有受影响目标并逐目标分配版本/入队。 |
| 两关系表created_at/created_by/updated_at/updated_by | UTC毫秒时间和可信操作主体；不存密钥、主体凭证或签名URL。 |

挂载是配置可以进入目标快照的必要条件，不能单独创建用途绑定或将首次禁用绑定转成历史授权。新写要求固定服务身份、目标租户范围、配置挂载、启用的可信用途绑定、配置writeEnabled和格式规则全部成立；历史读要求记录租户/主体鉴权、原位置、合法历史资格、当前挂载和readEnabled。合法历史资格只继承同target_id前一版本，并与当前挂载/租户范围取交集；显式卸载或缩小范围撤销后续新操作的读取资格。启用绑定仍引用时拒绝卸载或缩小到不含该绑定租户，先调整绑定。新目标不得从其他目标复制历史授权。

ALL不是越过文件鉴权的通行证。SELECTED即使有PLATFORM用途绑定也只对明细租户适用，不能由平台默认绑定扩展为其他租户。快照必须显式携带固定服务身份、租户范围与其完整明细，构建器/消费端/每次业务操作共同校验；仅过滤TENANT绑定不能防止PLATFORM兜底越权。租户和主体鉴权包括缓存命中、下载、恢复、任务/MQ。超期fail-closed及在途handle代际语义继续保留。

apollo-file和apollo-dataflow是多租户共享服务，各自一个受控目标、专属group、完整的授权范围快照；ALL覆盖其有效配置/绑定集合，并不向其发布平台所有配置。固定租户专属服务可用SELECTED及独立DataId。Center治理数据库全景与Center自身目标消费分开。namespace/group/dataId及Nacos读取账号、本地密文挂载和供应商权限一起形成隔离；快照过滤不能替代秘密挂载隔离。

## 格式与校验字段

sys_oss_storage_config新增file_format TEXT可空，沿用旧业务字段含义，冻结为JSON小写扩展名数组，例如["jpg","jpeg","pdf","png"]。应用去重、按编码排序，限定受支持格式目录，拒绝点号、通配符、路径、正则、未知编码和非数组；格式到实际媒体类型/内容识别由服务端维护。NULL、空数组或无效规则禁止新上传，不解释成任意格式。迁移不猜白名单、不自动停历史读取、不变更原write_enabled；新运行时必须拒绝无规则的新写，管理启写须先补规则并递增配置revision。旧File/Dataflow file_format不在此SQL复制，先导出、人工确认含义和受支持格式，再通过受控管理更新。

规则revision使用已有配置revision，不增加平台文件大小字段。规则更新向所有挂载目标重新构建快照。消费服务本地的大小能力继续独立维护；普通/直传/单PUT/多片/任务/MQ仍必须校验实际对象字节数、声明大小、分片各片及总大小一致性。这是完整性检查，与平台大小上限无关。

| 表/字段 | 完整含义 |
| --- | --- |
| sys_oss_upload_session.upload_policy_revision Long，可空 | 初始化时配置revision；新会话必填正数。旧会话NULL不可默认为当前规则，停止恢复或单独复核。 |
| sys_oss_upload_session.upload_policy_json String，可空 | 初始化策略快照，版本化JSON形如{"schemaVersion":1,"fileFormat":["pdf"]}；不含凭据/签名URL/平台大小限制。新会话必填且严格校验；已有expected_size_bytes、part_size_bytes、expected_part_count继续用于完整性。 |
| sys_oss_upload_session.detected_media_type String，可空 | 完成阶段实际内容识别得到的规范媒体类型；NULL未验证，客户端media_type不能补入本列。只有真实类型与允许后缀一致且内容检查通过才完成/登记。 |
| sys_oss_upload_record.upload_policy_revision Long，可空 | 实际完成校验采用的配置规则版本；旧记录NULL不伪装已验证，也不自动失去历史读资格。 |
| sys_oss_upload_record.detected_media_type String，可空 | 实际检测类型；普通上传和直传完成均由后端写入，不能接收客户端自报。实际大小写现有size，摘要写已有verified_sha256，不新增重复大小字段。 |

配置收紧对新会话生效，在途按初始化规则完成，但完成时仍检查当前写资格；紧急停写可阻止完成。普通上传一次解析策略/handle；直传及单片/多片完成必须从固定位置回读真实内容，不能只检查文件名、MIME、第一片或HEAD。校验通过前不暴露可下载完成记录/成功缓存，失败进入状态机和受控清理。文件头检查不等于完整恶意内容检测；原有有效检测不得降级。全部旧校验列留空，不回填“已验证”。

## 代码生成交接

本地迁移已由用户确认完成；此次生成已按用户最新授权使用MybatisPlusGenerator执行，作者zhouxinlei；本轮最新指令授权了此次执行。目标模块authorization-server，模块5 administration/platform，作者zhouxinlei。Entity优先Lombok；不提前手写同等骨架。

| 表 / 类型 | 生成与合并范围 |
| --- | --- |
| sys_oss_publication_tenant / OssPublicationTenant | 新Entity、Mapper/XML、Repository接口/实现，仅内部持久层。 |
| sys_oss_publication_config / OssPublicationConfig | 同上，不生成公开通用CRUD。 |
| sys_oss_publication_target / OssPublicationTarget | 隔离输出后只合并serviceCode/name/tenantScope/enabled/revision/version六字段及映射；保留现有锁定/CAS/队列SQL和业务代码。 |
| sys_oss_storage_config / OssStorageConfig | 仅合并fileFormat；不得覆盖凭据只写、桶任务和不可变位置规则。 |
| sys_oss_upload_session / OssUploadSession | 仅合并uploadPolicyRevision/uploadPolicyJson/detectedMediaType，不覆盖状态机、租户/主体校验。 |
| sys_oss_upload_record / OssUploadRecord | 仅合并uploadPolicyRevision/detectedMediaType；保留(tenant_id,id)主键、既有业务/缓存/Converter与8列定位字段。 |

实体infrastructure.entity；Mapper infrastructure.mapper；Repository接口domain.repository；实现infrastructure.repository；XML authorization-server/src/main/resources/mapper。新主键/引用/版本BIGINT映射Long，VARCHAR/TEXT映射String，DATETIME(3)/TIMESTAMP(3)映射LocalDateTime；enabled TINYINT/SMALLINT显式Integer 0/1（不能让Kingbase生成Boolean）。

生成器原模板有enableFileOverride和全层生成风险：在隔离临时目录仅对以上六表生成，检查冲突后按字段合并；新两表仅保留持久层，不接入生成Controller/Service/DTO/VO，不覆盖现有同名文件。全局关系表即使包含tenant_id也属于治理表，不得让租户插件追加请求tenant_id后误裁剪管理查询；Mapper显式全局边界，上传表继续租户/主体隔离。已从本地apollo_admin元数据生成78文件，仅合入10个新持久层文件及4实体12个增量字段；类型与差异已核对，见[生成记录](range-format-generation-result.json)。下一步实现业务。

## 后续实现与验收

交接后仍须真正改造Definition、transport、queue、subscriber的固定DataId，以及全局builder和单目标scheduler：逐目标裁剪、继承该目标历史、各目标独立版本/CAS/回读状态，配置变更反查受影响目标，在同一管理事务登记各队列。发布开关与Center运行时消费拆开，三服务固定订阅身份及租户范围校验，不将业务DataId写进SDK。管理端按存储配置、配置分发、用途绑定展示。

一次性验证脚本核对合并0046、最终schema和不再含0049的manifest，验证后删除，不入库。验收覆盖双库约束与后验、ALL/SELECTED及平台绑定兜底、首次禁用不授权、显式卸载/租户撤销、多目标同版本隔离、配置更新多目标入队、CAS/回读/故障恢复、秘密未授权不解析；格式覆盖大小写、双后缀、伪造MIME、重命名内容、未知格式、普通/直传/单片/多片、在途规则版本和任务/MQ。静态检查、单测/构建、真实DB/Nacos/OSS、三服务、浏览器及多实例分开留证据。O3/O3b/O4及总验收未关闭，审计归档启动门禁不满足。

生成后验证：双库合并静态检查通过，26个字段Java映射/类型、唯一@TableId、全局关系Mapper边界及tenant_id无请求自动填充检查通过；Center相关12项单测及reactor编译成功。实际数据库完整后验、Kingbase执行、多目标/格式运行时仍未验收。
