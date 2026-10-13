# 平台 OSS 配置与文件上传实施计划

> **当前交付范围（2026-10-07用户确认）**：先交付 `apollo-user-center` 的 OSS 改造与调试。`apollo-file`、`apollo-dataflow` 保留当前代码，暂停实施与清理；本文此前涉及两服务的后续安排暂缓。Center 的真实联调结果单独验收，不以消费方延期判定 Center 不可交付，也不把源码回归当作真实联调完成。


> **SDK边界收敛（2026-10-07）**：用户已确认两个OSS框架只承担供应商SDK对接及通用客户端能力。发布协议、服务/环境校验、租户用途授权、快照有效期及凭据引用解析归属Apollo业务侧；本次实现迁入Center。下文历史记录中的“SDK凭据解析SPI”和“SDK发布运行时”已被此决定替代。File、Dataflow保持冻结；其旧API引用需在恢复开发时迁移，不能直接升级本次收敛后的框架包。


- 日期：2026-10-06
- 状态：实施中；O0本地基线检查及O1 SQL/契约交接稿已交付，O1b已按用户后续授权运行生成器并完成持久层产物合并。SDK/业务实现与环境验收尚未完成。
- 仓库：`sparkzxl-framework/sparkzxl-oss`、`apollo-user-center`、`apollo-user-web`；联动 `work/phoenix-framework/phoenix-oss-starter`、`apollo-file`、`apollo-dataflow`，逐仓库验证。
- 源码检查基线：Apollo `feat-passkey` / `245223e9e`；Framework `feature-2.0.1` / `59252455`。执行前重新核对并保留无关变更。
- 后置任务：[审计归档与历史查询](audit-archive-history-query-plan-20261006.md)。本计划不实施其表、任务或审计中心菜单。

## 1. 目标与范围

完成平台文件存储配置、用途枚举/字典、固定 clientId 路由、SDK 不可变操作上下文及客户端生命周期、Bucket开通/权限，以及现有 FileOperateController/FileChunkController 普通附件与大文件链路改造。复用现有数据库和对象存储，不新增中间件。

允许提前定义 AUDIT_ARCHIVE/AUDIT_QUERY_RESULT 用途及其存储绑定，但不启动归档、历史扫描、审计源清理。密钥不回显，桶默认私有。用户亲自执行代码生成；代理先交付带完整中文表/字段注释的SQL和生成清单。

## 2. 当前证据与缺口

| 当前实现 | 证据 / 缺口 |
| --- | --- |
| `OssTemplate` | 从线程上下文选择 clientId；缺失时使用初始化默认执行器。归档必须显式选择固定 clientId，缺配置时失败，不能回退默认客户端 |
| `JdbcOssConfigProvider` | 支持数据库加载但维护本地列表缓存；refreshCache 仅刷新配置，不能刷新现存 executor；需处理并发、空配置、版本和多实例一致性 |
| `OssExecutorFactoryContext` | executor 按 clientType/clientId 缓存；当前没有配置版本替换 API；旧客户端需安全释放，禁止关停进行中的请求 |
| 上传、元信息、下载 | 支持 File 上传、getOssMetadata、downloadFile；没有通用 InputStream 上传选项、自定义 metadata 写入、条件创建、对象版本定位 |
| 本地文件清理 | 三个 executor 在 finally 中按 delete 参数删除，失败时也删；String 路径重载默认 delete=true，归档先采用 File + false |
| MinIO 客户端 | 多个方法用 try-with-resources 关闭 obtainClient 返回的共享对象；需验证当前依赖的实际行为并修正生命周期 |
| 下载流 | MinIO/RustFS 回调后未自动关闭流；需统一同步回调与 SDK 关闭契约 |
| exists | MinIO 未单独处理不存在；RustFS 使用 ACL 请求。统一 HEAD/stat，区分资源不存在、权限、网络错误 |
| 上传响应 | ETag 传入构造方法但未返回；响应大小源于本地。ETag 不能统一作为内容摘要 |
| Apollo 依赖 | authorization-server 已声明 OSS starter、MinIO、RustFS；部署实际启用类型及 SNAPSHOT 内容尚未验证 |
| 字典 | 现有 `sys_dict_category`、`sys_dict`；sys_dict 有 data_type/data_code/data_value/data_name/status。需补内置编码保护及一致性校验 |
| IAM 留存任务 | sys_iam_event 默认 enabled=true、days=30；当前直接分批删除，部署值待核对。归档目标表必须改为验证后清理 |

源码入口：

- [OssTemplate](../../../../sparkzxl-framework/sparkzxl-oss/sparkzxl-oss-core/src/main/java/com/github/sparkzxl/oss/OssTemplate.java)（本机相邻仓库引用，移植文档时按 Framework 路径定位）。
- [IAM 留存配置](../../authorization-server/src/main/java/org/apollo/oauth/iam/observability/infrastructure/properties/IamObservabilityRetentionProperties.java)。
- [IAM 留存删除实现](../../authorization-server/src/main/java/org/apollo/oauth/iam/observability/infrastructure/job/IamObservabilityRetentionStore.java)。
- [迁移索引](../../scripts/sql/README.md)、[工程基线](../knowledge-base/engineering-baseline.md)。

本轮证据仅为静态源码阅读；没有证明运行中的依赖版本、桶权限、真实文件完整性或多节点恢复行为。

### 2.1 上下文与目标 Bucket 路由审查（2026-10-06）

结论：普通 ThreadLocal 隔离不同线程，同线程严格成对 push/poll 的嵌套切换可恢复上层绑定；切换频率本身不是串配置的根因。但当前隐式路由不能保证上传目的地正确，存在以下静态可确认的风险路径，真实误上传尚未运行复现。

| 风险 | 触发条件与后果 | 修复要求 |
| --- | --- | --- |
| 异步丢失上下文后默认回退 | Holder 实际为普通 ThreadLocal，虽然 import TTL，但未使用；新任务线程没有调用线程绑定，OssTemplate 选择 primaryExecutor（初始化取配置列表第一项）。使用 FileUploadContext 时桶也来自该默认配置，可写入默认桶 | 后台任务显式传 clientId；缺目标立即失败，不依赖 TTL 自动传播或默认回退 |
| 残留/错误恢复 | 手动 push 未在 finally poll、嵌套 clear 清除外层、线程池复用残留，可选中上一次绑定；仅默认 listener 配对不足以保护全部调用 | 封闭作用域校验栈归属，统一显式路由；补异常、嵌套和线程复用测试 |
| tenantId 被直接当 clientId | DefaultUploadListener 无条件 push 请求 tenantId，可能覆盖外层固定归档 clientId；相同 tenantId 不能表达多个用途，ID 不存在通常报错，命中其他配置则选错目的地 | 租户鉴权与用途到 clientId 的可信绑定分离，默认租户监听器不得覆盖归档目标 |
| 一次上传多次解析目标 | FileUploadContext 先取 bucket，再调用对象名生成器，后再次取 executor；自定义回调泄漏上下文或并发配置变更可出现 A 桶与 B 客户端组合 | 一次解析不可变目标快照，同一 executor/位置/revision 执行操作；回调不能改变已解析目标 |
| Provider 并发与过期缓存 | Jdbc provider 用未同步 ArrayList，load/refresh 竞争；未知ID返回null仍加入列表，后续查询可NPE；executor key仅type/id，不随配置更新 | 原子不可变配置快照、唯一ID、校验返回ID、空值不缓存；revision 刷新并安全切换客户端 |
| 桶参数缺少配置边界 | OssTemplate/Executor 接受调用方 bucketName，未要求其等于配置桶或允许桶；选对 clientId 也可因错误参数写另一有权限桶 | Apollo 由绑定解析可信桶/前缀，不接受任意上传目的地；存储账号最小权限兜底 |
| 多请求分片不固定目标 | 当前 FileUploadContext 合并/列片使用当前配置桶；Apollo合并/取消亦读取当前 executor 配置，配置切换后不保证与初始化相同 | 上传会话保存并验证 clientId、桶、对象键、uploadId及位置版本；附件下载保存原clientId，不依赖当前默认目标 |

O2/O3 验收新增：两客户端各自不同桶的并发隔离、同线程 A→B→A 异常恢复、线程池连续任务、异步缺绑定拒绝、tenant listener 覆盖拒绝、对象名回调切换、配置刷新竞争、同clientId轮换、分片跨请求目标固定、错误桶/前缀拒绝。Mock 断言实际 executor 和 bucket 参数；真实两桶验证对象实际位置。不得仅以没有抛异常作为路由正确证据。

### 2.2 现有文件入口复用与适配

Apollo 已有 FileOperateController（/admin/file_operate/upload、/admin/file_operate/download）以及 FileChunkController（/admin/file_chunk 下初始化、合并、取消、下载等）。链路为 FileOperateServiceImpl/FileChunkServiceImpl → FileUploadContext → OssTemplate，不能再建立第二套普通附件上传实现。

FileOperateServiceImpl.uploadFile 使用默认 @OSSUpload，即 tenantId 路由；下载按 fileUrl 查 sys_attachment_record，再依当前上下文选择执行器。AttachmentRecord 当前保存 file_bucket、object_name、full_path 等，但没有原 clientId/配置标识与用途。需要联动现有入口，避免新配置管理上线后普通附件仍依赖旧隐式路由。

改造范围：

- 普通附件上传从可信业务用途和租户绑定解析固定 clientId；由服务端限定用途，浏览器不得任意指定归档用途、clientId、桶或前缀。
- sys_attachment_record 增量补存储配置标识/clientId、用途与必要的位置版本，并补中文字段注释；由用户执行相关代码生成。旧记录依已确认的历史部署配置回填，无法确定的记录标记待处理，禁止按当前默认客户端猜测。
- 下载优先以附件ID定位并鉴权，使用记录中的原存储位置；已有 fileUrl 接口先保持必要兼容但只允许解析可信附件记录，不按传入URL远程抓取。路由迁移如需进行须同步前端调用与测试，不能在本次配置改造中随意破坏存量入口。
- 分片初始化保存固定配置、桶、对象键、uploadId和租户/主体，列片、合并、取消校验同一会话目标；同时检查缓存键隔离及会话归属。
- 审计归档复用底层显式存储访问能力，保留专门批次、文件清单及鉴权入口，不通过普通附件上传生成归档，也不允许普通附件下载绕过归档权限与保留控制。

O3 增加普通附件和分片兼容回归；O0 盘点旧附件配置与回填依据，O1 SQL与用户生成清单同时包含 sys_attachment_record 的增量变化。O5 验证现有上传组件、下载、分片及文件存储配置页面，不能只验新页面。

### 2.3 FileChunkController 大文件上传专项分析与改造

当前是“后端初始化预签名URL → 浏览器直传对象存储 → 后端合并登记附件”的链路，并非分片数据经过 Controller 转发。前端 setting.config.ts 已引用 /admin/file_chunk/multipart/init 和 /merge，协议调整须联动现有上传组件。

| 问题 | 静态证据与影响 | 必须处理 |
| --- | --- | --- |
| 会话仅按 MD5 定位 | FileChunkUploadCacheKeyBuilder.getTenant 返回空，服务以 key(md5) 读写；会话无主体/租户归属校验，同MD5可能复用、查看或取消其他上传会话 | 服务端生成高熵 sessionId，按租户/主体/用途鉴权；MD5仅作提示，不是所有权凭据或全局秒传授权 |
| 未固定跨请求目标 | FileUploadInfo无clientId/bucket/配置版本；列片、合并、取消读取当前上下文配置 | 新建独立上传会话保存不可变位置描述，每个请求据此打开SDK handle；不持久化客户端或明文凭据 |
| 客户端可提供内部字段 | Controller直接接受SDK FileUploadInfo，未对请求参数启用 @Valid；模型包含uploadId/objectName等内部字段，数字只有NotNull无范围约束 | Apollo专属初始化DTO，服务器生成uploadId/对象键；新建与恢复分开，续传只接受sessionId；验证大小、分片数/大小、后缀及数量关系 |
| 单分片虚假完成 | merge用 chunkCount==1 短路为成功，直接保存客户端size，没有检查对象存在 | 单分片也HEAD确认实际大小及对象来源、校验状态；不能将客户端MD5视为真实内容摘要 |
| 未校验完整分片集合 | SDK MinIO/RustFS读取Part后重新按1..N编号，无会话预期数量/大小校验 | 保留实际partNumber、排序并检查重复/缺片/超范围、每片及总大小，合法集合才完成；缺片不能悄然形成较小对象 |
| 完成与登记非原子 | 远端合并后DB保存/Redis删除可能失败；没有会话状态CAS和完成幂等返回 | INITIATING/UPLOADING/COMPLETING/VERIFYING/COMPLETED/ABORTING/ABORTED/EXPIRED/FAILED状态机，合并取消互斥；远端已完成时通过目标与元信息恢复登记 |
| 会话到期与预签名续期 | 缓存TTL一小时、签名URL一小时；缓存丢失不能保证远端分片清理；初始一次生成全部URL | 持久化会话元数据，Redis仅加速；授权续期、批量申请分片URL；超时任务清理未完成分片及孤立对象 |
| 下载缓存边界 | 附件缓存key只有id，缓存命中后不重新检查租户/对象权限；下载无@OSSUpload且使用当前executor | 每次读取含缓存路径均鉴权，再按原clientId定位；GET /list改有界分页及明确权限 |

MD5秒传读取DB仍可能受MyBatis租户插件保护，不能凭服务代码断定实际跨租户DB泄露；但租户插件不保护全局Redis会话/附件缓存，也不代替同租户主体授权。真实端到端验证此边界。

建议新增 sys_file_upload_session（中文表注释：大文件分片上传会话），字段包括session_id、tenant_id、owner_subject_id、purpose、config_id/client_id、location_revision、bucket_name/object_name、provider_upload_id、expected_size_bytes、part_size_bytes、expected_part_count、实际校验摘要、status、version、expires_at、最终attachment_id及脱敏错误码。全部字段中文注释，SQL/代码生成清单交用户，由用户执行生成。SDK提供通用 MultipartUploadDescriptor（不可变位置+uploadId）及初始化、列片、签名、完成结果、取消能力；Apollo拥有持久化、授权、状态和业务附件登记。

完成接口应返回实际对象大小、ETag、对象版本及可用校验信息，不只boolean；SDK不把multipart ETag当文件MD5。签名URL为有时效访问凭据，不记录完整URL。已签URL无法仅通过取消数据库状态立即撤销；单PUT需短TTL与孤立对象清理，分片需实际Abort。

下载另核对SDK Range实现：夹取超出文件末尾的end、后缀范围、非法/多范围行为、206/416和实际Content-Length一致；不能把文件记录不存在/ID非法静默返回空200当正常下载。

验收：真实多分片断网续传、URL续期、跨配置切换、同MD5跨租户/主体、缺片与乱序、客户端伪造uploadId/size、单PUT未上传就完成、重复合并、合并/取消并发、远端完成DB失败恢复、缓存过期/丢失、旧会话和分片清理、跨租户缓存命中、Range下载。O2 SDK与O3现有附件适配同步纳入，不以小文件上传通过替代大文件验收。

## 3. 职责边界

- SDK负责通用配置解析、不可变快照、显式目标API、客户端代际及资源租约、对象与分片操作；不依赖SparkIAM或Apollo业务枚举。
- Apollo平台管理负责用途、字典保护、配置凭据、租户绑定、上传会话、附件记录、授权与状态恢复。
- apollo-user-web平台管理增加文件存储配置；复用并适配现有小文件/分片组件，协议变更联动调用方。
- 后续审计任务消费已验收SDK能力；不在本阶段建立归档业务。

## 4. 用途枚举与数据字典

`OssPurposeEnum` 位于 Apollo 平台管理 domain 下，禁止未知编码自动映射到默认用途。字典类型固定 `oss_purpose`：data_code 与 data_value 均使用枚举编码，data_name 用于展示。

| 编码 | 名称 | 默认要求 |
| --- | --- | --- |
| AUDIT_ARCHIVE | 审计归档 | 私有、长期保存、验证后清理源数据 |
| AUDIT_QUERY_RESULT | 历史审计查询结果 | 私有、短期保存、到期回收 |
| BUSINESS_ATTACHMENT | 业务附件 | 可公有或私有，由业务决定；服务接口按业务主体鉴权 |
| PUBLIC_ASSET | 公共资源 | 只有明确批准公开的内容使用；不自动修改桶策略 |

规则：每份 OSS 配置一种用途，同用途可有多份配置；编码不可由通用字典 CRUD 新增、改写、删除。名称、排序、说明可改，禁用仅阻止新建/新绑定。已有文件仍展示且允许按权限读取。保护必须覆盖接口、批量导入、分类删除等同类写路径。启动/发布检查枚举与内置字典编码一致，缺项或未知项阻止新绑定并报告，不静默补成任意用途。

## 5. 配置与固定 clientId

### 5.1 数据模型（建议命名，落地时校对现有表）

| 表 | 关键字段和约束 |
| --- | --- |
| sys_oss_storage_config | id、全局唯一且不可变 client_id、name、purpose、client_type、endpoint、domain、bucket_name、object_prefix、secret_ref、revision、write_enabled、read_enabled、created/updated 信息。region 等供应商选项只通过明确的类型适配扩展 |
| sys_oss_purpose_binding | purpose、业务范围/租户作用域、config_id、revision；每一明确作用域+用途唯一。平台配置全局管理，租户只能使用显式授予的绑定 |
| 配置检查记录 | 可独立表或挂到检查任务；保留配置 revision、各项检查结果、时间、脱敏原因码，不保存凭据和原始供应商异常正文 |

不要使用 NULL 参与唯一索引表示平台作用域；选用明确 scope_type/scope_id 或专门平台绑定结构，验证 MySQL/Kingbase 的唯一性行为。client_id 全局唯一，SDK 的 clientId 缓存不能混入不同租户同名配置。

启停区分新写与历史读：停止新写不应使历史归档失联；紧急禁读可独立操作并告警。已有引用的 clientId、用途、存储类型、Endpoint、桶及前缀不可原地改变；迁移位置建立新配置。凭据轮换保留 clientId，revision 增加。禁止硬删除已引用配置，保留墓碑和审计。

### 5.2 密钥与动态刷新

优先复用当前受保护数据/SecretStore能力，实施前确认可用端口。数据库保存 secret_ref 或加密材料；列表/详情只展示是否已配置及必要脱敏标识；不回显密钥，不记录请求体、明文或携密 URL。上传归档不得把存储凭据写入 manifest。

SDK 提供显式按 clientId 获取执行器或带 clientId 的调用接口。Apollo 再校验用途、绑定、读写状态和允许前缀。未找到配置、类型不匹配、配置禁用时 fail-closed。若临时使用上下文作用域必须 finally 恢复，异步任务重新显式绑定。

刷新同时覆盖 provider 与 executor：用 revision 创建新客户端并原子替换，旧客户端待在途请求完成后关闭；失败保留明确状态，不能把旧凭据成功当成新版本检查成功。多实例通过已有配置通知能力或有界轮询数据库 revision 收敛，不引入消息中间件。检查结果绑定 revision；配置变更后旧检查失效。审计归档使用固定配置，不受默认 primaryExecutor 缓存影响。

Endpoint 是外部连接入口，仅平台授权人员可配置；禁止携带凭据的 URL，依据部署允许的存储地址范围控制 SSRF，允许经过明确登记的内网存储，不照搬禁用全部内网的规则。

### 5.3 SDK 不可变操作上下文与配置快照（强制能力）

本次改造必须由 sparkzxl-oss SDK 提供，不是仅由 Apollo 在调用前手动保存几项配置。参照 SparkIAM `OauthContext` 的不可变值对象与 Resolver → Binder → Scope/Manager 生命周期，以及其独立的 RegisteredClientExecutionScope 解析复用机制；只借鉴模式，不让 OSS 依赖 iam-core，不复用 OAuth clientId/安全身份语义。

参考源码：SparkIAM `iam-core/.../context/OauthContext.java`、`OauthContextManager.java`、`OauthContextScope.java` 及 `docs/18-oauth-context-binding.md`。OauthContext 的属性 Map 是防御拷贝并只读，但不保证任意属性值深度不可变；OSS 应使用有类型字段及不可变值，不能把可变 Configuration 或客户端直接塞入 attributes。

建议 SDK 契约（名称实施时冻结）：

| 能力 / 类型 | 职责 |
| --- | --- |
| OssOperationContext | final 不可变操作目标：固定 clientId、配置/位置版本、存储类型、Bucket、允许前缀与必要来源信息；不得保存明文密钥或可变 Configuration 引用 |
| OssOperationContextResolver | 按显式 clientId 一次加载并校验配置，构造防御拷贝快照；校验返回的配置ID与请求一致；失败不缓存、不回退默认客户端 |
| OssOperationContextBinder / Scope / Manager | 可选同步嵌套作用域；同一目标复用，冲突默认拒绝，显式独立子操作可开新域并恢复外域；异常关闭恢复旧上下文，最外层移除；只允许受控入口写入 |
| OssOperationHandle / ExecutionScope | 为操作固定同一客户端代际与快照，用 AutoCloseable 管理使用租约；客户端是运行资源，不能序列化进上下文。上传/HEAD/回读/生成URL使用该 handle，不重新解析 ThreadLocal |
| 显式目标 API | 调用方传 context/handle；OssTemplate 与 FileUploadContext 接入同一语义，旧接口仅在受控兼容入口创建一次操作域 |

一次操作先解析并打开 handle，再执行对象名生成、上传和验证；每个方法不得再次用当前栈顶或默认配置解析目标。对象名生成器即使切换上下文，也不能改变已经固定的 Bucket/执行器。配置刷新只影响新操作，旧操作使用其已固定代际，旧客户端待使用者释放后关闭；权限紧急撤销仍须阻止后续操作，快照不能被当作永久授权或绕过禁读禁写。

区分“目标一致性”与“配置缓存性能”：固定目标是数据安全契约，缺失必须失败；解析缓存仅为复用，不能像普通缓存未命中那样回退到默认目的地。目标快照/执行器代际复用限于有界操作域，避免全请求永久持有或跨任务泄漏。

异步任务不自动传播 ThreadLocal，也不序列化 handle。任务创建时持久化经过授权的存储目标描述；执行线程按原目标校验权限并打开独立 handle，使用当前有效凭据访问相同位置。分片跨请求及长期归档仅持久化固定位置，不长期冻结旧凭据；位置变化创建新配置。客户端选择与 Bucket 参数同时来源于同一快照，禁止 A 客户端搭配未授权 B 桶。

Apollo 负责用途、租户、绑定和访问授权，解析出允许使用的显式 clientId；SDK 负责配置快照、客户端代际、作用域恢复及对象目标一致性。现有 FileOperateController/FileChunkController 继续复用，底层迁移到该 SDK API；审计任务采用显式 handle，不再依赖 DefaultUploadListener 把 tenantId 当作 clientId。

验收：一次操作同clientId只解析一次；A→B→A嵌套恢复与异常关闭；跨线程不继承隐式目标；对象名回调切换不改变已固定目标；并发配置刷新不混合旧Bucket与新执行器、不关闭在途客户端；Configuration/集合后续修改不影响快照；上下文/日志/序列化不含密钥；缺目标拒绝；分片跨请求和历史读保持原位置；真实双桶落点验证。该 SDK 能力是 O3 配置接入的前置门禁，全部 OSS 验收是后续审计归档任务的启动门禁。

### 5.4 表注释、字段注释与代码生成交接（强制）

所有新增表必须具有中文表注释，所有字段必须具有中文字段注释。注释不仅说明名称，还需解释用途编码、状态取值、时间语义、单位、作用域和敏感信息边界。MySQL 使用 TABLE/COLUMN COMMENT；Kingbase 使用 COMMENT ON TABLE/COLUMN，语义保持一致。不得只在本计划中说明而遗漏实际建表 SQL。

下表为拟定表名与表注释；最终编号、字段类型及约束在 O1 冻结：

| 表名 | 中文表注释 |
| --- | --- |
| sys_oss_storage_config | 平台文件 OSS 存储配置 |
| sys_oss_purpose_binding | OSS 用途与作用域存储配置绑定 |
| sys_oss_storage_check_task | OSS 存储连接及桶权限检查任务 |
| sys_file_upload_session | 大文件分片上传会话 |
| sys_attachment_record（增量） | 附件记录：补固定存储定位与用途 |

检查记录确定采用独立 sys_oss_storage_check_task，避免仅在页面显示瞬时结果。表名在实施前检查冲突，改名须同步本计划、SQL与生成清单。

字段注释至少覆盖以下语义；实际 SQL 对全部字段逐一添加注释：

| 字段类别 / 示例 | 注释要求 |
| --- | --- |
| id、config_id、batch_id、task_id | 主键/引用对象及关联含义，不以“ID”作为唯一说明 |
| client_id | 全局唯一且不可变的 OSS 客户端标识；用于固定客户端路由 |
| purpose | OSS 用途编码，枚举 OssPurposeEnum；列出允许编码或引用稳定字典类型 oss_purpose |
| scope_type、scope_id、tenant_id | 平台/租户作用域含义、可信租户标识；说明平台作用域的明确表达方式 |
| client_type、endpoint、bucket_name、object_prefix | 存储类型允许值、服务地址、桶名、允许访问的对象键前缀 |
| secret_ref | 存储凭据的受保护引用，不存储明文密钥 |
| revision | 配置版本号，凭据变更后递增并用于刷新客户端 |
| write_enabled、read_enabled | 是否允许新写入/历史读取，分别说明布尔值含义 |
| archive_status、cleanup_status、status | 完整合法状态编码及其业务含义，不同状态字段不混用同一套编码 |
| occurred_at、range_start、range_end、cutoff_at | 发生时间、范围起止/开闭区间、归档选择截止时间及存储时区约定 |
| created_at、verified_at、expires_at、retain_until | 创建、验证、临时结果到期、归档保留至时间；允许为空时说明未发生或未设定含义 |
| record_count、size_bytes、scanned_bytes、duration_ms | 记录条数、压缩文件字节数、已扫描字节数、耗时毫秒；压缩/解压计数分开命名 |
| sha256、schema_version、object_version_id | 文件字节 SHA-256、文件模式版本、存储供应商对象版本标识；不将 ETag 等同摘要 |
| lock_owner、locked_until、fencing_token | 持有实例、租约到期时间、递增防止过期执行者提交的令牌 |
| error_code、retry_count、truncated | 脱敏失败原因码、失败重试次数、结果是否因限额截断 |
| query_conditions_json、payload_json | 版本化受控查询条件/脱敏结果内容；禁止凭据及未授权敏感内容 |
| created_by、updated_by、updated_at | 创建/更新操作主体及更新时间；系统任务主体按现有约定明确表达 |

**代码生成由用户本人执行。** 实施代理先交付可审阅的建表 SQL、全部表/字段注释、索引与约束、迁移说明及代码生成清单。数据库迁移是否执行也由用户明确安排，不能把交付 SQL 视为已执行。

用户完成必要的建表准备后，在现有 code-generator 中执行代码生成，并告知生成完成。代理不得代为启动生成器，也不得在用户生成前手写 Entity、Mapper、Repository/Service、Controller 等同等生成骨架来绕过这一交接。用户生成后，再检查产物、依照 DDD 分层和路由规范调整，完成必要的业务代码与测试。

生成交接清单包含：目标库与 schema（不记录口令）、表列表及中文说明、字段/主键类型映射、目标模块与各层包路径、生成范围、文件冲突检查及不得覆盖的现有文件。纯任务/清单内部表不生成公开通用 CRUD；凭据配置表不生成可回显密钥的接口。具体模板能力由生成器核对，不假定自动产物已满足安全边界。

## 6. Bucket 开通与权限

分开“创建/接入私有桶”和“授予服务账号权限”。业务附件和公共资源的桶访问策略由实际业务决定，可公有或私有；审计用途保留私有桶要求。第一阶段需完成对应接入及真实权限检查；账号授权按实际供应商能力逐项交付，不以公开策略代替。

| 操作 | 契约 |
| --- | --- |
| 连接检查 | 认证成功不等于桶可读写；只返回有界、脱敏检查结果 |
| 接入已有桶 | 检查指定桶/前缀，并验证上传、元信息读取、回读；不修改既有桶策略 |
| 创建桶 | 显式动作，要求管理凭据能力；同名桶需确认归属/权限，不把“已存在”当成功开通 |
| 权限验证 | 写入唯一测试对象、HEAD、回读摘要；需要删除权限的账号再验证清理。无删除权时记录待清理对象，由管理账号处理 |
| 账号授权 | 管理账号与业务账号分离；按桶/前缀授予最小权限，平台保存策略标识、能力和检查结果；不存回显的管理密钥 |
| 保留控制 | 支持时配置版本控制/保留锁/生命周期；供应商不支持明确标示，不伪装已开启 |

供应商管理适配必须先确认 MinIO、RustFS、Aliyun 对版本/部署的支持及管理 API，返回 SUPPORTED/UNSUPPORTED，禁止生成未经验证的策略。归档写读账号与到期删除账号尽可能分离。PUBLIC_ASSET 公开策略属于独立受控操作，不随选择用途自动执行。

涉及建桶/权限的外部操作在实际实施时先完成配置草稿、策略差异、影响范围和回退说明，再按用户授权与环境要求执行；本计划不授权执行迁移、建桶或改远端权限。

## 7. API与前端交付

拟新增 /admin/platform/oss-storage-configs、/{id}/checks、/{id}/bucket-operations、/admin/platform/oss-purpose-bindings。方法和DTO在O1冻结：检查/创建等副作用使用POST，列表GET有界分页；每类Controller基础路径由测试锁定。同步菜单权限和语言包。建桶/授权操作有独立权限、幂等操作ID、脱敏审计和实际能力结果。

现有 /admin/file_operate 与 /admin/file_chunk 先明确兼容边界，不能另建平行附件链路；新增Apollo专属初始化DTO与sessionId协议，联动现有前端。新文件记录保存原目标，旧记录回填依据可审查，未知位置拒绝猜测。

## 7.1 Nacos统一配置分发与Phoenix消费方（新增联动范围）

目标：Apollo User Center平台管理是OSS配置唯一维护入口，数据库为权威源；Nacos保存面向消费服务的版本化分发副本。apollo-file从Nacos消费平台配置，不再独立维护同一份OSS参数；apollo-dataflow的Phoenix OSS消费链路同步考虑。Nacos不是第二个可手工长期编辑的权威源，也不能假设刷新Spring属性就刷新了SDK客户端。

### 当前静态证据

- apollo-file HEAD e08b84f，apollo-file-server/pom.xml声明phoenix-oss-starter；bootstrap已有Nacos配置及shared-configs刷新，尚未核实实际远端OSS DataId内容。
- apollo-dataflow-service/pom.xml声明相同starter，FileUploadJob显式push tenantId并在外层清理；其OSS调用也需迁移固定目标及SDK快照，逐个检查定时任务、MQ监听等非HTTP入口。
- Phoenix Framework HEAD fcef18c：OSS使用普通ThreadLocal、缺失时默认primaryExecutor、JDBC列表缓存和按type/clientId缓存executor；MinIO分片合并重新编号、下载回调资源管理等与Sparkzxl属于同类设计。Phoenix当前主要为Aliyun/MinIO，不能假定具备RustFS能力或简单替换包名即兼容。
- apollo-file InitializationServiceImpl.loadOssConfig把Configuration转成Map，对AccessKey/SecretKey加密后返回调用方；push/poll未用finally。需核对前端直连依赖并联动移除长期存储凭据下发，采用服务端预签名/受控下载；加密后返回不等于没有分发凭据。

以上是源码事实，不表示Nacos配置已同步、当前部署已修复或跨服务验收通过。实施前读取各仓库最近AGENTS、POM/JDK、状态及实际依赖；Phoenix目录只读分析，本计划不授权提交、发布或修改远端配置。

### 数据分发契约

1. 定义与SDK类独立的共享schema，包含schemaVersion、publicationVersion、环境/作用域、服务授权范围、用途绑定、配置ID/clientId、位置版本、存储类型、Endpoint、Bucket、前缀和读写状态。客户端按类型适配，不把Java Configuration对象直接序列化当跨框架协议。
2. 凭据优先以可解析的secretRef分发；消费端业务代码需定义并实现凭据解析接口。若部署没有共同秘密存储，采用受控加密载荷及服务专用解密能力，启动前验证可用性。不能把无消费端解析能力的引用当成已完成，也不允许普通共享DataId明文散发所有AccessKey/SecretKey。
3. 早期固定DataId设计已由用户确认的服务级受控目标替代，采用各目标完整版本化目录，显式声明服务可使用的配置/用途；不向普通业务服务发布审计归档、平台建桶或账号管理凭据。数据平面与管理凭据分离。
4. **本段为早期设计，固定DataId要求已被服务级可控namespace/group/dataId替代；实现仍待改造，见0049交接。** 原方案：namespace/group沿用并核对目标环境的实际值；apollo-file、apollo-dataflow、apollo-user-center均监听这一DataId的变更。每个服务仅注册一次，核对本地/application配置优先级，禁止旧本地OSS配置静默覆盖。中心管理面读取数据库，中心运行时OSS与其他消费端一样读取Nacos已发布快照，避免中心提前使用未发布版本。平台页面显示发布版本/状态和已知消费端生效版本，无法获知时显示未知。

   单一DataId不能提供字段级订阅权限：不包含平台建桶/账号管理密钥，不直接发布全部明文Secret。使用secretRef或服务可解密的受控凭据载荷，消费服务按授权范围解析绑定；消费端筛选不等于阻止读取原配置，需要严格限定该DataId的读取账号。若未来必须强隔离凭据，保持该DataId为公共目录/绑定元信息，秘密材料另行受控获取。
5. **添加、更新、删除OSS配置后自动刷新Nacos**：中心数据库事务保存配置及待发布任务（建议sys_oss_config_publication，中文表注释：OSS配置Nacos分发任务），提交后异步发布，不在事务内调用远端Nacos。保存目标DataId/作用域、版本、摘要、状态、重试和脱敏错误；新表全字段注释及代码生成仍交用户。
6. 管理端提供 **“刷新Nacos配置”** 按钮，调用 `POST /admin/platform/oss-storage-configs/nacos-refresh`（契约在O1冻结）。它从已提交数据库重新构建完整受控快照并走同一发布队列，覆盖此前自动发布失败的恢复场景；不是把浏览器传入的配置直接写入Nacos。返回任务ID、版本和状态，显示待发布/发布中/已发布/失败；已发布不表示全部消费实例已生效。按钮独立权限、限频、幂等或合并重复请求，记录脱敏操作审计。配置删除仍需满足无历史引用等已有约束；有历史引用时采用停写/保留可读配置，不能通过Nacos刷新把旧文件定位移除。

   发布按每目标单调版本和持久化队列串行化，旧重试不能覆盖新版本；使用实际Nacos版本支持的CAS或等价可靠并发控制。回读核对版本/摘要，发布成功不冒充所有服务已生效。失败可重试、告警，发布延迟期间新配置不能被声明全局可用。
7. **apollo-file、apollo-dataflow、apollo-user-center监听Nacos变更并刷新OSS运行时**。监听回调交给有界后台更新执行器，版本顺序处理，不能直接清空在途客户端。消费端校验完整schema、重复clientId、类型支持、授权范围和版本；原子替换不可变快照，再按SDK代际更新客户端。无效更新拒绝并告警，既有有界操作可完成；新操作按明确的最近成功版本/失效期限策略处理。首次无有效配置fail-fast，不能回退其他桶。
8. 紧急禁读禁写和凭据撤销不允许无限期保留旧版本；明确传播时限、确认/检查机制和超期fail-closed策略。Nacos本地快照内容按敏感配置保护，禁止打印明文或完整密文/签名地址。
9. 清理消费服务自维护OSS配置之前，导出并比对当前配置、验证共享版本生效与原文件可读；凭据轮换在中心执行。不能先删旧配置再验证。带外改Nacos检测漂移，按版本受控恢复，不用后台覆盖正在调试的数据作为正常管理方式。

### 两套SDK同步修复矩阵

| 能力 | Sparkzxl OSS | Phoenix OSS |
| --- | --- | --- |
| 显式clientId、一次解析不可变context/handle | 同步设计与行为验收 | 同步实现相同契约，保持包名/依赖边界 |
| 配置版本、Nacos变化、旧客户端在途释放 | 原子快照及代际刷新 | 等价实现，不能只刷新OssProperties |
| 生命周期/流关闭/delete语义/exists | 按实际executor修复 | 检查相同路径并修复，独立验证 |
| 分片真实编号/大小完整性/完成结果 | 按契约补能力 | Aliyun/MinIO等实际类型等价验收 |
| 配置未知、异步缺目标、错桶前缀 | fail-closed | 相同失败语义；不恢复默认回退 |
| 凭据解析与供应商支持 | 声明能力 | 不支持类型明确拒绝，不伪装兼容 |

共同的是数据schema与行为契约，不要求Apollo File依赖SparkIAM或直接切换SDK。每个修复项追踪两仓库差异、对应测试及完成状态；本次相关缺陷不能只修Sparkzxl而遗留部署中的Phoenix同等风险。

### 消费方迁移与验收

apollo-file：平台绑定→Nacos只读副本→Phoenix不可变配置/handle→现有文件服务；初始化接口只返回业务所需描述或短期上传地址，不返回长期凭据；迁移直传调用方、大小文件与旧文件定位。

apollo-dataflow：相同配置来源，按其任务/业务用途绑定固定clientId；定时任务、MQ线程独立开handle；对象目标与原文件记录一致，不依赖tenantId恰好等于clientId。

测试覆盖发布失败/回读不一致/乱序/并发更新、重启加载/Nacos断连/非法schema、权限撤销、两套SDK新旧版本不兼容、轮换过程中上传、两服务不同授权范围、无长期凭据回显。逐仓库构建、真实Nacos发布与两服务实际上传/旧文件读取分别留证据。远端发布前准备具体DataId差异与回退版本并按当次授权执行。

### 固定配置发布与生效流程

数据库配置增删改（事务内登记发布任务）或管理端一键刷新 → 重建数据库最新完整快照 → 发布 `apollo-oss-config.yaml` → 回读确认版本/摘要 → 三服务监听 → 校验快照及版本 → 原子刷新SDK配置与客户端代际 → 新操作采用新版本，在途操作沿用原handle直至释放。

配置增删改接口返回数据库操作结果及发布状态，Nacos失败不冒充全局生效，不以跨系统伪事务回滚已提交数据。禁读禁写/凭据撤销按传播时限处理，超期告警并依既定策略拒绝新操作。服务首次启动加载同一DataId；Nacos重连主动核对最新版本，不只等待新事件。重复事件幂等，旧事件忽略，无效版本不得部分替换。中心自己的订阅结果不得反向更新数据库触发发布循环。

自动发布与按钮刷新共用schema、过滤、凭据保护和版本机制；用途绑定、启停、凭据轮换也触发自动发布。回滚以数据库受控恢复后发布一个更高版本表达，不能直接发布旧版本号被监听端忽略。

## 8. 实施阶段

| 阶段 | 内容 | 验收 |
| --- | --- | --- |
| O0 | 供应商/实际SDK/配置来源、旧附件目标、字典作用域、权限API确认 | 明确部署能力与旧数据回填依据 |
| O1 | SDK/API契约、表/字段完整中文注释、双库SQL、索引约束、生成清单 | 评审通过，不执行迁移或代码生成 |
| O1b | 用户安排建表准备并亲自代码生成 | 用户确认后开始依赖生成骨架的实现，不手写替代骨架 |
| O2 | SDK不可变快照/handle、路由、缓存版本、流/客户端生命周期、分片完整性 | 单次解析、上下文切换不改目标、并发刷新不关在途客户端、缺目标拒绝 |
| O2b | Phoenix SDK等价修复与schema适配 | 不可变目标、版本刷新、同类缺陷独立验证通过 |
| O3 | 平台配置、绑定、字典保护、密钥、桶接入/创建/权限 | 按用途选择私有验证；业务附件/公共资源允许公有或私有，审计用途真实私有验证；供应商能力如实标记；多实例配置刷新 |
| O3b | 中心→Nacos版本分发、消费端原子刷新与状态检查 | 固定apollo-oss-config.yaml；增删改自动发布/一键刷新/三服务监听通过；发布与生效分开，乱序/失效/断连与凭据保护验证 |
| O4 | 现有普通附件/大文件适配、上传会话、恢复与旧记录迁移 | 授权与缓存边界、重复完成、失败恢复、原目标下载通过 |
| O4b | apollo-file/dataflow迁移，移除重复配置维护及长期凭据下发 | 真实Nacos消费、后台入口与原文件定位通过，Phoenix修复已实际引用 |
| O5 | 平台配置页面、上传组件/接口联动 | 真实浏览器小文件、断网续传、URL续期、下载、权限入口通过 |
| O6 | 灰度、双桶/双实例、回滚与残留清理 | 故障恢复与容量门禁通过，出具OSS完成证据；方可启动后置任务 |

O2可在等待用户代码生成时独立推进；依赖新表的业务实现等待O1b完成。远端建桶、权限变更和迁移按当次授权执行。

## 9. 验证与发布

### 建议命令（执行前确认各仓库 AGENTS、JDK 与现有 scripts）

```bash
# Apollo：JDK 8，在 apollo-user-center 执行
mvn -pl authorization-server -am test
mvn -pl authorization-server -am package

# Framework：在 sparkzxl-framework 根目录，先核对 reactor 路径和 JDK
mvn -pl sparkzxl-oss/sparkzxl-oss-core,sparkzxl-oss/sparkzxl-oss-executor-minio-starter,sparkzxl-oss/sparkzxl-oss-executor-rustfs-starter -am test
# SDK 验证后如需供 Apollo 本地联调，按明确授权安装更新快照；不发布远端

# 前端：在 apollo-user-web，按 package.json 核对命令
pnpm type-check
pnpm build
```

针对配置隔离、同MD5跨租户/主体、非法内部字段、缺片/大小错误、单PUT未上传、重复合并、合并取消竞争、远端成功DB失败、签名/缓存过期、缓存命中授权和Range 206/416逐项验证。SDK单测/构建、数据库、真实OSS、浏览器和多实例证据独立记录。

SDK修复先验证再供Apollo联调；表迁移编号实施时分配（检查时最新0045），双库注释保持一致。配置停写与历史读分开；回退保留配置及原目标记录，不恢复默认客户端猜测。上线前处理旧分片会话兼容/停止新建窗口及孤立对象，不能直接删除全部旧文件。

指标覆盖配置刷新失败/滞后、目标冲突拒绝、上传与分片失败、会话积压/过期、恢复登记、残留清理；标签避免高基数。大文件任务不长期占用DB事务，签名URL不写日志。

## 10. OSS完成与后置任务启动条件

1. 显式clientId、单次不可变快照与handle已实现，正确目标有真实双桶证据。
2. 平台配置、用途字典及权限可用，固定clientId不等同tenantId。
3. 实际供应商Bucket接入/开通与最小权限验收；不支持自动授权时明确人工预授权边界。
4. FileOperate/FileChunk适配、固定上传会话、下载授权、旧附件定位及真实续传验收完成。
5. SDK与Apollo实际依赖一致，多实例刷新及失败恢复通过；用户代码生成交接完成。
6. Phoenix同类修复、Nacos版本分发及apollo-file/dataflow消费迁移验收完成；若该联动另期交付，必须明确标注未完成，不把OSS总计划标为完成或自动启动归档。
7. 发布/回退与未完成项有明确记录，影响归档正确性的缺口已关闭。

满足后再启动审计归档计划A0；本次仅拆分文档，不启动实施或创建新的聊天任务。

## 11. 实施进度（2026-10-06，更新至O3桶任务与本地密钥部分验证）

交付入口：[SQL、迁移与代码生成清单](../migration/oss-storage-20261006/README.md)、[SDK/API/Nacos契约](../migration/oss-storage-20261006/contracts.md)。此处状态不等同于已实现或已验收。

| 阶段 | 实现/交付 | 验证 | 环境及交接门禁 |
| --- | --- | --- | --- |
| O0 | 六仓库分支、HEAD、已有差异及相关说明检查；三服务实际Maven依赖解析 | 本地JDK8离线dependency:tree通过，源码入口已定位 | 部署SDK/供应商/私有桶能力、历史附件、秘密解析、Nacos目标待核实，O0未完全关闭 |
| O1 | 0046/0047/0048双库SQL、注释语义和生成清单已交付 | MySQL只读确认6张当前表存在、旧表名已移除、用途字典4行；manifest静态/契约检查通过 | 完整MySQL结构/约束后验及Kingbase实际验收未完成 |
| O1b | 用户确认建表后授权代理执行MybatisPlusGenerator：模块5、作者zhouxinlei；生成91文件，合入30持久层文件及附件8字段 | 六表字段/类型映射审查完成；编译结果见生成验证记录 | 生成交接已完成；业务CAS、租户边界及安全接口待后续实现 |
| O2/O2b | 两套SDK操作域、代际租约、原子刷新、资源/分片/Range修复、凭据SPI及RustFS适配已实现；DataId由业务侧定义 | 两套本轮各36项针对性测试通过；两套对两桶顺序真实上传/回读/签名/缺片拒绝/合并/取消/清理通过 | 真实并发/轮换/在途刷新及应用链路验收未完成 |
| O3/O3b | 字典保护、事务发布队列/快照、CAS与回读worker、三服务监听已实现；管理接口/页面、桶检查/创建任务及自动发布/刷新入口已接入；两SDK密文解析及三服务根密钥文件读取已实现 | 中心81项、两消费服务各6项测试及编译通过；Web类型/构建/相关门禁通过；RustFS两桶4项真实只读连接/私有验证通过 | 配置/绑定/目标/任务表均空；桶创建/任务恢复待真实验收；供应商账号管理API未集成；首版本需授权；真实DB竞争/Nacos/三服务/浏览器/多实例未验收 |
| O4/O4b | File独立识别checkUpload规则已修复；普通/H5/替换不使用识别大小规则；OSS范围/格式策略尚未适配 | File本轮16项单测及package通过，无真实普通附件/大文件/旧文件验收 | 等待SDK及会话骨架；旧配置不可先移除 |
| O5/O6 | 未开始 | 无浏览器/多实例/故障恢复证据 | 总体验收未完成 |

最初O1交接时未运行生成器；后续已按用户明确授权运行。已获授权执行限定前缀OSS验收及清理；没有提交、推送、发布依赖、执行迁移、修改桶策略/Nacos或启动审计归档。审计归档A0启动门禁**不满足**。

### O1注释修订（2026-10-06）

按用户反馈精简0046双库表/字段注释，业务约束及完整状态编码移入[字段语义说明](../migration/oss-storage-20261006/field-semantics.md)。同步schema-contract及SQL注释后验；字段类型、默认值、索引和约束未改变。双库注释一致性及结构不变静态检查通过，未执行迁移。

### O1b生成交接完成（2026-10-06）

用户确认表建好，并明确要求执行现有MybatisPlusGenerator、模块5、作者zhouxinlei，覆盖此前“由用户本人运行”的执行安排。已从真实本机MySQL元数据生成并安全合并持久层产物，详见[生成记录](../migration/oss-storage-20261006/generation-result.json)。没有接入内部表通用CRUD，也没有覆盖旧附件业务代码。O1b代码生成门禁解除；OSS总体验收和审计归档启动门禁仍未满足。

### 2026-10-06 上传表统一命名

用户授权将`sys_file_upload_session`、`sys_attachment_record`改为`sys_oss_upload_session`、`sys_oss_upload_record`。Java类型现统一为OssUploadSession/OssUploadRecord，物理映射、租户清理和缓存SQL、当前schema契约已同步；生成记录保留历史并补充映射。已建0046保持原始DDL，新增双库0048改名脚本及manifest门禁；用户于2026-10-06确认0048已执行；代理未执行迁移或独立核验数据库后验。Java家族及缓存builder同步规范重命名，缓存切换v2前缀避开旧类型序列化，部署需排空旧实例；真实数据库后验和历史文件读取仍需环境验收。

### SDK实现与验证进度（2026-10-06）

两套SDK独立构建和测试完成，操作域测试覆盖一次解析、嵌套恢复、线程复用/异步缺目标拒绝、跨工厂隔离、刷新在途租约、失败快照原子性及并发双客户端参数隔离；分片与Range测试覆盖编号、重复/缺失、大小和无效区间；MinIO资源测试覆盖not-found与权限异常区分、回调异常关闭下载流、失败保留本地文件和真实分片编号提交。每套20项单测通过，此处双客户端测试使用测试执行器，不代表真实双桶落点验收。日志：`/private/tmp/spark-oss-contract-test.log`、`/private/tmp/phoenix-rustfs-test.log`。Phoenix RustFS新增原生S3适配、SPI/自动配置及AWS SDK 2.42.0依赖，尚无真实RustFS上传证据。

目标环境已确认本机RustFS `http://127.0.0.1:9000`、`test-bucket`；Nacos namespace/group默认继承中心当前配置并支持显式覆盖。秘密解析选择独立SPI和环境变量引用，尚待实现。仅确认一个Bucket，真实双桶验收条件未齐备。未发布依赖、操作Bucket、执行数据库迁移或发布Nacos。

凭据解析SPI已在两套SDK分别实现：`OssSecretResolver`、不可序列化且日志脱敏的`OssCredentials`、`EnvironmentOssSecretResolver`。引用格式`env:ALIAS`，消费端本机读取`OSS_ALIAS_ACCESS_KEY`与`OSS_ALIAS_SECRET_KEY`，缺失及不支持的引用拒绝；尚未接入Nacos消费链路，不将SPI存在标为配置分发完成。追加2项引用/缺失/日志测试，两套回归各22项通过；日志`/private/tmp/spark-oss-secret-test.log`和`/private/tmp/phoenix-oss-secret-test.log`。中心及两框架`git diff --check`通过。

2026-10-06 Java命名后验证：中心JDK8离线clean test通过，文件列表/缓存租户清理/契约与迁移基线共15项通过，旧类型源码及编译产物残留为0。0048状态为用户确认已执行，数据库后验未独立验证；缓存切换方案已交付，真实Redis/历史读取仍待环境验收。

### Java命名、工程规范及快照消费（2026-10-06）

用户确认0048已执行，Java持久层家族统一为OssUploadSession/OssUploadRecord，VO和缓存构建器同步重命名；不新增平行文件控制器。中心clean后的15项相关测试通过，旧类型源码和编译残留为0；缓存键使用v2隔离旧序列化类型，真实数据库后验仍未由代理验证。

两框架79个本次Java文件已由子代理完成格式与中文注释整理，纯字段getter使用Lombok；handle/scope保留线程与关闭检查。两套版本目录解析和原子消费已实现，平台绑定统一PLATFORM/PLATFORM；未知schema、重复键、摘要篡改、重复标识、无权服务、缺少秘密、过期首次配置均失败关闭。支持乱序忽略、同版本摘要漂移拒绝及在途代际继续使用；目前还未接入真实Nacos监听或中心发布队列，不能标为O3b完成。

内置OssPurposeEnum固定四编码，OSS用途字典普通新增/批量写入、编码值修改、分类改名/删除及仓储删除路径保护已实现，展示与启停保留；中心8项新增/回归测试通过。字典禁用在后续配置新建/新绑定入口检查，历史读取无需字典启用；该后续入口尚待实现。

供应商复核继续修复两套遗留multipartUpload：MinIO使用原生对象上传而非同名Snowball对象归档，Aliyun/RustFS按实际编号关闭每片流、准确跳转、失败取消并HEAD核对大小。本地文件Content-Type修复为MIME类型，失败保留测试确认真实到达供应商mock；RustFS新增5项资源/分页/分片字节/失败取消测试。每套32项回归通过，此处仍为单元供应商测试，并非真实上传证据。

用户提供本机数据平面服务账号文件`secret/oss-config.key`，已将权限收紧为0600；文件只读解析器使用本地显式别名映射和`file:LOCAL_TEST`引用，拒绝不受控路径、未知别名、符号链接、宽松权限及重复字段。环境变量方式继续支持；Nacos不分发真实路径或明文密钥。文件已被用户暂存但尚未进入HEAD，新增secret目录忽略规则不能撤销既有暂存；本任务保留用户暂存状态，提交前须排除此凭据文件。

### RustFS 真实 SDK 验收增量（2026-10-06）

用户已建立两个测试桶并授权限定前缀测试。两套 SDK 对两个桶的上传、大小/内容回读、60秒签名读取、同键桶隔离、缺片拒绝、真实两分片乱序上传后校验完成、取消及登记对象清理通过。发现并修复两套签名有效期天/秒错误及完整签名 URL 日志。证据见 `../migration/oss-storage-20261006/environment/rustfs-real-sdk-acceptance-20261006.md`。此为顺序供应商/handle验收，不替代并发刷新、应用链路、Nacos、浏览器及多实例验收，O2/O2b仅部分真实验证，O3～O6及审计启动门禁仍未完成。

### O3b发布与消费代码闭环（2026-10-06）

DataId已从两套SDK移除，仅在Apollo业务侧定义。中心新增事务队列、完整数据库快照构建、租约/防护令牌、单调版本及幂等请求、旧任务替代、CAS与回读确认、可恢复worker和显式开关调度。历史授权目标从上一版持久化文档保留，配置位置冻结，凭据轮换要求递增配置版本。三服务新增专属Nacos客户端、启动/关闭监听、完整校验和原子消费，以及仅含版本/摘要/有效期的健康信息。runtime/publication开关未开启，没有远端写入。

按用户最新说明以User Center local配置为准；apollo-file、apollo-dataflow没有local profile，保持现有profile并支持显式OSS Nacos server-address/namespace/group。本地Nacos目标DataId只读404；数据库6个当前表存在、旧表名已移除、用途字典4行，配置/绑定/目标/任务表均空，39条旧文件记录全部UNRESOLVED。不得按测试桶猜测回填。部署/首版/回退方案见[环境评审](../migration/oss-storage-20261006/environment/nacos-runtime-deployment-review.md)，只读证据见该目录JSON。

集成构建使用隔离临时Maven仓库，未安装共享SDK快照或发布依赖。Mock单测与构建不能替代真实事务锁竞争、Nacos CAS/故障恢复、三服务运行及多实例验收。平台管理接口、自动入队与手动刷新入口仍待O3接入，O3b保持部分实现/部分验证，审计归档启动门禁不满足。

本轮最终验证：中心33项（包含平台管理员守卫3项）及两服务各3项测试通过，两套框架各34项测试通过。平台守卫要求master平台租户及当前数据库有效全局admin_role，不能仅凭master用户类型授权；管理HTTP接口尚未接入。所有新增Java按现有Eclipse格式器整理，三业务仓库diff-check通过；两SDK运行源码Apollo DataId出现次数为0。

### O3管理接口与页面（2026-10-06）

平台受控配置、绑定及刷新接口与Web页面已接入同一事务发布队列，凭据只写入、不回显或记录请求体；不可变标识、已引用位置保护、用途启用、新写/历史读取分离和配置轮换版本已实施。管理事务采用READ_COMMITTED避免新版本使用事务先前开启的旧快照。发布状态分别报告数据库版本与Nacos回读确认版本，消费端仍待环境核验。

新增凭据使用本地AES-256-GCM密文引用，根密钥由部署环境注入；两套SDK分别解析加密文件，三服务分别装配，不引入框架级Apollo DataId。现有服务账号文件不是加密根密钥，未创建或写入真实根密钥/密文。临时文件提交保留及回滚删除已有测试证据，真实挂载/密钥轮换待验收。

详见[本轮实施与验证](../migration/oss-storage-20261006/environment/management-api-ui-verification-20261006.md)。两SDK各36项与package通过，Center60项（含架构、请求上下文及现有分片/缓存回归）通过，两消费服务各3项及编译通过；Web类型、生产构建、相关门禁与新增源码ESLint通过。下文及前述O3b的33/34项记录属于前序验证，当前结果以本节为准。桶接入/创建/能力及实际账号授权尚未实现，O4文件链路与O5/O6真实验收仍待推进。没有写数据库/Nacos、安装共享依赖、提交或推送；审计启动门禁仍不满足。

### O3桶任务与凭据方案确认（2026-10-06）

用户授权生成并选择保留OSS专用AES-GCM根密钥方案：secret/oss-sealing.key已生成，0600且Git忽略，不复用Center数据保护KEK、不接入数据保护服务。三个业务服务支持部署侧根密钥文件读取，Center local配置已接入文件路径及服务账号别名；其他两服务不新增local、不复制真实密钥。

桶检查/创建受控任务、配置版本绑定、租约恢复与防护令牌、同目标串行领取及Web面板已实现。2026-10-07 按用户决定调整：BUSINESS_ATTACHMENT 和 PUBLIC_ASSET 允许公有或私有桶，启用绑定不强制私有桶检查；AUDIT_ARCHIVE 和 AUDIT_QUERY_RESULT 仍须当前配置版本成功的私有桶检查，不使用过期/失败结论。RustFS两现有桶的连接、策略及ACL只读检查共4项真实通过；没有创建桶、改策略/ACL、创建账号或写入数据库。服务账号管理API未接入，明确返回适配能力边界，不冒充供应商不支持或使用公开策略授权。

当前验证：Center81项、两消费服务各6项及编译通过，Web类型/生产构建/相关门禁通过；SDK本轮未改动。详见[桶任务及密钥证据](../migration/oss-storage-20261006/environment/bucket-management-verification-20261006.md)。真实检查队列竞争/创建恢复、账号权限、Nacos/三服务/浏览器/多实例仍待验收，O4及O5/O6未关闭；审计启动门禁仍不满足。

### 2026-10-06 消费服务范围补充评估

- 两个只读子代理完成发布/消费授权与业务调用链检查，见 `../migration/oss-storage-20261006/oss-consumer-scope-review.md`。
- 修复首次禁用绑定获得消费授权的问题；停用后仅继承上一已发布版本的合法历史目标。验证结果以本次测试报告为准。
- 配置允许消费服务多选为早期建议，已由服务级发布目标与显式挂载替代；不增加consumer_services字段。租户/主体鉴权、范围撤销和三服务真实验收尚未完成。
- O3/O3b/O4 尚未总体验收；审计归档启动门禁仍不满足。
- 本次增量验证：Center reactor 编译及发布构建器 6 项单元测试通过（0 失败、0 错误、0 跳过），diff-check 通过；未执行数据库/Nacos 写入。

### 2026-10-06 已确认管理设计与附件格式补充

- 按用户确认采用服务级可控发布目标、显式配置挂载和目标租户范围；共享服务不按租户拆 DataId，专属服务可配置独立 DataId。此方案替代 consumer_services 建议，尚待 SQL/生成交接及实现。
- 新增附件格式白名单、真实内容识别、会话策略版本和直传/分片完成校验设计。复用现有 file_format 语义及上传链路，不让客户端 MIME 或前端 accept 替代后端校验。
- 核查发现 File checkUpload 大小超限和部分未覆盖类型返回 true，列入 O4 修复与回归范围。
- 设计详见 `../migration/oss-storage-20261006/oss-publication-management-design.md`；本次仅修改设计文档，未修改数据库或运行配置，未宣称验收完成。

### 2026-10-06 文件大小职责修正

- 用户明确平台 OSS 配置不限制文件大小；不增加平台大小上限字段或 Nacos 策略。大小能力由消费服务维护，实际对象/声明/分片总大小一致性仍必须校验。

### 2026-10-06 0049增量交接

- 双库0049及CONDITIONAL manifest已交付，编号无冲突；复用目标增加固定消费身份、展示名称、ALL/SELECTED租户范围、默认禁用及定义/CAS版本，增加目标租户与配置挂载两关系表。
- 冻结file_format为规范化扩展名JSON数组，增加会话规则快照/版本和记录实际检测类型/版本；无平台大小字段，不猜旧规则或历史位置。
- [完整语义、预/后验、迁移与生成清单](../migration/oss-storage-20261006/0049-handoff.md)。新增/调整骨架等待此次迁移与生成交接；旧授权不自动延伸。
- 当前多目标裁剪/调度/动态DataId及格式链路仍未实现；不因SQL交付关闭O3/O3b/O4或审计启动门禁。

- 0049静态一致性检查及Center迁移清单3项通过；File新增10项校验回归及原6项全部通过，独立package成功。详见[本轮证据](../migration/oss-storage-20261006/environment/0049-handoff-and-file-check-verification-20261006.md)。仅单测/构建，不代表真实上传/多目标验收。

### 2026-10-06 用户确认本地0049及基线合并

- 用户确认本地0049已执行，后续开发/测试不再执行独立0049；其26列及两关系表已合并到双库0046，0048保留改名并补格式字段后验，0047字典不变。manifest移除0049，原稿移至migration/history仅供历史核对。
- 最终schema-contract已更新，旧生成记录继续保留；未生成新骨架、未自行读写数据库。当前状态以本节为准，前节“未执行”为交付时历史。
- 已升级本地库不重放0046～0048；空白库走合并0046 → 0047 → 0048。多目标与格式实现仍等待代码生成交接，O3/O3b/O4及审计门禁未关闭。

### 2026-10-06 范围/格式第二轮生成交接完成

- 用户最新授权使用现有MybatisPlusGenerator，作者zhouxinlei；模块5延续administration/platform。读取本地MySQL apollo_admin真实元数据，在隔离目录生成78文件，仅合入两关系表10个持久层文件及四实体12个字段。
- 新治理关系Mapper显式忽略请求租户拦截，租户明细tenant_id移除请求自动填充；已有锁定/队列/业务/附件复合主键映射保留。实体使用Lombok，无通用HTTP产物进入运行源码。
- 合并0046/0048、最终schema/manifest静态检查与26列Java类型/映射检查通过；Center迁移清单3项、快照6项、请求上下文1项、配置放置2项共12项通过，reactor成功。未执行迁移、Nacos写入或真实上传。
- 此次生成门禁解除；服务级多目标、租户运行时隔离、格式/分片回读、O5/O6仍未关闭，审计门禁不满足。


### 服务级多目标管理推进（2026-10-07）

schemaVersion=2、目标范围裁剪、显式挂载、按目标独立队列/版本、动态 namespace/group/DataId 发布与三个消费者的指定 DataId 监听已进入代码。Web 管理页接入分发目标、范围与挂载编辑，按目标展示确认状态，文件格式支持规范化目录且留空禁止新上传。目标和挂载 ID 以字符串输出，避免前端大整数精度损失；目标调度查询不再静默截断。

本轮 Center77项、File17项、Dataflow7项与反应堆编译通过；Web类型、生产构建、修改文件ESLint及组件/表单/AntDV语义门禁通过；0046–0048合并静态校验通过。详见[本轮多目标实现与验证](../migration/oss-storage-20261006/environment/multi-target-management-verification-20261007.md)。此前“多目标尚未实现”的记录为当时历史，不代表当前代码状态。

O3/O3b仍缺真实事务、Nacos、浏览器和多实例验收；O4平台格式策略尚未贯穿直传、分片合并、任务及MQ。两SDK与三消费者需协调升级v2，供应商账号管理与O5/O6未完成，审计启动门禁仍不满足。本轮没有执行迁移、写Nacos、操作Bucket/账号、提交或推送。


### 下一步：框架 clientType 可扩展契约（2026-10-07）

用户批准子代理建议，并限定为框架类型契约：参照OAuth2Grant定义OssClientType；第三方实现由消费方通过既有创建器/SPI扩展点注册，框架保留现有MinIO/Aliyun/RustFS实现。消费方不另建类型体系，消费方管理页面/能力目录接入不在本项范围。详细边界与验收见[clientType扩展计划](../migration/oss-storage-20261006/oss-client-type-extension-plan.md)。本项尚未实施，当前继续O4上传链路。

### O4 Center上传与持久层推进（2026-10-07）

Center普通上传、直传会话、归属校验、冻结格式、真实内容回读、最终对象登记和到期清理已进入代码；传输无关端口隔离MultipartFile/Servlet。按用户纠正，将四个OSS适配器的JdbcTemplate访问统一迁入MyBatis-Plus Mapper，保留版本与租约条件，补齐注释和统一格式。相关选择性回归120项通过，详情见[上传与持久层验证](../migration/oss-storage-20261006/environment/o4-center-upload-and-persistence-verification-20261007.md)。

O4整体保持进行中：File独立记录模型、Dataflow任务/MQ、历史位置、短期GET刷新及真实多实例验收仍需推进；目标撤销后的受控清理能力、供应商初始化孤儿会话恢复也未关闭。供应商扩展只保留下一步框架计划，不将本轮视为该契约已实施。审计启动门禁不满足。

### File普通上传与识别规则边界纠正（2026-10-07）

用户明确apollo-file普通附件上传不校验文件大小。file.security.check及file.security.size属于独立文件识别校验规则，仅供checkUpload入口使用；普通/H5上传及历史附件替换不调用该识别规则。已撤销此前把checkUpload接入通用上传与替换服务的改动；此前“集中校验”的证据为当时实现，按本节修正。后续O4接入不能据此增加普通上传大小上限；对象实际大小、声明大小及分片总量一致性仍属于完整性校验，不是大小上限。

边界回归：File普通上传超过识别上限、识别配置无效时仍可上传，历史替换不读取识别规则；识别超限仍拒绝。File服务模块测试19项通过，构建成功；未执行真实上传。

### 2026-10-07 File内容验证与租户数据源基础

用户确认apollo-file、apollo-dataflow通过多数据源隔离，租户ID直接等于数据源键，不建立第二套映射。File消费者会话和附件可信位置分别部署到每个租户数据库，与sys_attachment_record同库；不添加tenant_id，不共用Center表或默认库。后台任务先绑定经过授权的键再开始事务，结束poll本次绑定并恢复外层上下文。

File已实现独立内容验证及显式数据源作用域，39项本地测试通过；普通上传不使用独立识别大小规则，字节数匹配只校验完整性。新组件尚未接入接口，受控上传开关未开启。交付[双库SQL、结构契约与生成清单](../../../apollo-file/docs/migration/oss-storage-20261007/README.md)，双库64列静态检查通过，未执行数据库或生成器。

下一步在每个授权File数据源完成建表后验，使用既定MybatisPlusGenerator、作者zhouxinlei生成两表持久层，再接入可信租户授权、上传会话登记及清理。当前生成器Center连接/模块布局需适配File隔离输出后才能运行；不手写生成骨架替代交接。Dataflow任务/MQ和真实多实例验收仍待推进，O4/O4b未关闭。

### 2026-10-07 File两表职责评估后的结构收紧

按用户授权继续保留独立可信位置与上传会话。位置表为新受控附件唯一可信定位来源，附件旧定位字段只用于兼容且同事务更新；删除单值location_status，冻结规则保留为最终验证依据。会话分片参数仅MULTIPART必填，SERVER/SINGLE为NULL；终态清空active_hint，完成状态验证字节数显式非空以避免CHECK的NULL绕过。两方言最终为63列，静态契约检查通过。

终态会话需签名失效且经过缓冲、租约解除、清理责任结清并超过消费方配置保留期后才允许归档/删除。普通上传内容识别由用途规则明确，不因新增表自动调用独立checkUpload规则。建表、生成、业务接入及真实数据库验证仍待交接，不以静态检查替代。

### 2026-10-07 File建表确认与实际生成

用户确认File 0001已执行，并将本次生成入口指定为apollo-file/code-generator/src/main/java/org/apollo/file/generator/MybatisPlusGenerator.java，替代此前复用Center生成器的安排。代理只读核验其当前连接apollo_dev_business_wenzhou：两表63列及索引列顺序与契约一致，实际版本为MySQL5.7.26-log，SHOW CREATE没有CHECK，因此不能称为完整约束后验通过；未核验其他租户数据源或Kingbase。

File生成器增加OSS两表隔离输出入口，固定作者zhouxinlei，仅输出Entity/Mapper/Repository/实现/XML共10文件；已生成并合入，63字段Java类型核对通过。移除根据“状态/删除”备注猜Boolean的转换，避免字符串状态误映射。未生成内部表HTTP CRUD，未执行数据库迁移，未改Center生成器。

当前库不满足原MySQL8.0.16+强制CHECK条件。后续实现需明确MySQL5.7兼容方案并在持久化写入边界落实等价状态、完成证据、分片、租约及终态提示校验；受控上传开关继续关闭。CAS/清理和可信数据源授权尚未接入。

本次File生成后Java8 reactor（code-generator、apollo-file-server）39项测试通过，格式dry-run及diff检查通过。使用隔离缓存的Phoenix OSS已编译类副本验证，未安装/发布共享依赖；详情见File verification-20261007.md。File持久层生成交接已完成，业务接入及MySQL5.7约束补齐仍未完成。

### 2026-10-07 框架clientType扩展与并行基础实施

按用户要求先完成框架层OssClientType扩展：Sparkzxl/Phoenix提供内置三类型常量与消费方扩展值对象，创建器默认方法保持字符串实现兼容，JSON/配置/SPI维持原字符串；重复创建器注册冲突拒绝，快照允许合法扩展标识，未注册实现仍拒绝运行。消费者供应商定义/Center管理面不改。Phoenix44项、Sparkzxl core35项、MinIO4项、RustFS5项回归通过，现有三个供应商模块编译通过。

随后用户授权子代理并行实施。File交付MySQL5.7完整会话校验与窄初始化/归属查询/启动上传CAS（45项全量及追加7项定向回归）；Dataflow交付默认关闭的数据源作用域和显式任务引用（9项定向及start依赖链编译）。二者仍未完成整个上传、清理及任务/MQ接入，详见[本轮边界和证据](../migration/oss-storage-20261006/environment/client-type-and-parallel-implementation-20261007.md)。

用户另指出ManagedOssFileStorage自行创建事务及重复上传开销：事务已改为独立Spring持久化Bean声明式短事务，存储适配器NOT_SUPPORTED；普通上传本地验证一次并写未签名随机对象，直接登记，不再复用直传complete的远端下载和二次晋升。直传仍保留实际内容回读及未签名最终对象晋升，安全边界不因普通上传优化而解除。最终回归见本轮独立记录；没有真实延迟/吞吐量测量，不声称整体O4完成。

本轮Center最终OSS/文件/头像/AuthPageAsset范围回归125项零失败通过，包含普通上传一次PUT/一次HEAD/零回读以及声明式事务代理边界测试。详见[普通上传IO验证](../migration/oss-storage-20261006/environment/o4-center-server-upload-io-20261007.md)。本轮不代表Center全量或真实吞吐量验收。

### 2026-10-07普通上传复杂度收敛与File事务边界

Center普通上传保留必要的前端可访问地址能力，但不再复用直传会话租约状态机：成功路径为写入意图、一次PUT、一次HEAD、附件与意图原子完成，共3次数据库操作；PUT前本地拒绝不触发远端清理，PUT后失败才保留清理责任，且不覆盖活动清理租约。定向27项及扩大126项测试通过。直传/分片回读、未签名晋升和CAS不变。

apollo-file现有普通上传改为NOT_SUPPORTED，远程上传完成后由AttachmentRecordPersistence短事务登记附件；Java8全量48项测试通过。该路径尚未接入File受控写入意图/位置表，数据库登记失败后的孤儿对象补偿仍待O4业务接入，不以事务边界修复替代。

### 2026-10-07 clientType扩展端到端补充

Sparkzxl与Phoenix补充消费方扩展夹具：同一`partner_s3`标识同时通过OssClientCreator注册与OssExecutorFactory SPI资源解析，证明框架不依赖内置三类型白名单。该标识只在测试源码中存在，未加入框架生产常量、Center管理字典或数据库枚举。Sparkzxl OSS core 36项、Phoenix OSS starter 45项完整回归通过。第三方真实账号与桶操作仍未验收。

### 2026-10-07 File/Dataflow消费者模型收缩

用户确认apollo-file、apollo-dataflow不做过度设计：`sys_file_oss_upload_session`与`sys_attachment_oss_location`本质上不需要，此前目标是业务侧监听可信OSS配置。本节取代前述File两表职责、生成、MySQL5.7写入校验、Dataflow任务引用与专用数据源作用域安排。

File/Dataflow保留Phoenix OSS配置监听、快照校验、本地凭据解析和现有上传/附件记录模型；删除两表生成产物、会话校验、内容验证组件、任务引用及专用作用域代码。File现有普通上传只保留事务边界修复：远程上传在事务外，附件登记短事务提交。普通上传无大小上限，`checkUpload`仍仅用于独立识别规则。

用户已执行的File 0001两表保留为未使用数据库对象。代理不执行DROP；后续如需清理，必须单独交付只影响这两张空/未使用表的回滚SQL、数据核查和授权执行流程。当前O4b剩余工作收敛为：两个消费服务接入并验证可信配置订阅、现有上传/下载路径按快照目标生效、真实Nacos与存储验收；不再推进消费者会话、可信位置、任务引用或多库状态机。

### 2026-10-07 平台OSS管理与租户切换授权对齐

用户确认平台OSS管理权限与BFF切换租户的`denialReason`保持一致，不再叠加`admin_role`数据库计数。新增shared-kernel `ManagementTenantAccessPolicy`，按同一顺序校验管理端注册应用、认证主体原租户和用户类型均为master；BFF切换租户与Center平台OSS管理共用该策略。当前选中的工作租户不参与该准入，master管理主体切换到业务租户后仍可管理平台OSS配置。

移除`OssPlatformAuthorityMapper`及当前数据库角色查询，`OssPlatformManagementAccessAdapter`读取Admin Bearer冻结的OauthContext。BFF切换租户及OSS管理定向回归共42项通过（BFF21项、OSS相关21项），日志/private/tmp/oss-platform-access-aligned-test.log。未执行数据库变更；历史文档中“必须具备当前admin_role”的描述由本节取代。

### 2026-10-07 OSS管理风格重构

按用户要求对齐项目既有风格：后端拆分存储配置、用途绑定和分发目标Controller，采用标准page/list/getById/save/update/delete路由、显式DTO/VO、Swagger注解和非凭据入口请求日志；删除Controller手写Map和interfaces/dto包。分页改为真实offset+条件查询，避免把页码当作雪花ID游标。前端改为api路径对象、SpQueryForm/SpTable/pageconfig、模块化弹窗和AntDV语义按钮。后端OSS相关116项测试、前端类型/静态门禁和生产构建通过，证据见[风格重构记录](../migration/oss-storage-20261006/environment/oss-management-style-refactor-20261007.md)。
