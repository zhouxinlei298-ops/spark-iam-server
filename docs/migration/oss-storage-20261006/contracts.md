# O1 OSS契约冻结草案（待生成产物及环境核实）

2026-10-06。接口及SDK契约用于后续实现；本文不是已可调用的API。OSS SDK各自包名保持`com.github.sparkzxl.oss`与`org.phoenix.oss`，没有SparkIAM依赖。本契约不提供审计归档业务。

## SDK操作域

- `OssOperationContext`：final有类型字段clientId/configurationRevision/locationRevision/clientType/bucketName/objectPrefix；只读、不包含Configuration、客户端、密钥或开放属性Map。位置描述可持久化；运行context/handle本身不实现Serializable，不提供Jackson自动输出。
- `OssOperationContextResolver`：只接受非空显式clientId；加载一次、校验返回clientId一致、正版本及支持类型；构造防御拷贝。未知、错误类型、错误位置拒绝，没有primary/default回退。
- `OssOperationManager.open(clientId)`返回`OssOperationHandle`；解析、取客户端代际、租约递增在统一的原子快照边界。不能先解析Provider再从另一个最新版本Factory选executor。
- Handle绑定context及executor租约，提供upload/metadata/download/presign/multipart操作，不公开可绕过桶/前缀的原始executor。upload传相对于允许前缀的受控对象键；禁止绝对路径、点段、反斜杠及穿越前缀。调用者不能覆盖桶。
- `OssOperationContextBinder/Scope`用于受控同步兼容入口：绑定同一handle可复用；冲突默认拒绝，显式`openIndependent`才允许子操作。owner线程及LIFO关闭校验，幂等close，错误顺序关闭不破坏栈；异常finally恢复外层，最外层remove。
- ThreadLocal不继承、不自动TTL传播。Handle不得跨线程使用；异步任务携带可信位置描述，在执行线程重新鉴权并打开独立handle。
- 一次有界操作所有上传、元信息、回读及URL生成复用原handle；对象名回调切换上下文不会改变目标。流回调同步执行，SDK负责关闭下载流；回调不得留存流。
- 客户端代际按clientId+revision缓存，immutable snapshot原子替换；构造/校验失败不能部分生效。旧代际retired后无新租约，在途refcount归零才shutdown；重复close不能导致负计数。工厂销毁停止新租约，释放时关闭旧客户端。凭据只进入客户端创建边界，不写context、持久化对象或日志。
- 版本刷新构造完整候选快照/新代际后原子发布；禁止修改Provider缓存后继续复用旧executor。Jdbc未知ID不缓存null、拒绝错误返回ID；集合和Configuration防御拷贝，缓存加载/刷新串行化或CAS。
- 兼容OssTemplate/FileUploadContext必须先开一次handle；无目标拒绝。DefaultUploadListener不得把tenantId覆盖为clientId，租户用途绑定由宿主完成。
- 文件上传成功后才依据delete参数删除本地文件；失败保留原文件。exists用HEAD/stat，仅明确NoSuchKey/NotFound返回false，权限/网络错误继续失败。MinIO共享客户端由代际管理，单方法不能try-with-resources关闭共享client。

`MultipartUploadDescriptor`只含固定位置描述、服务端对象键及供应商uploadId；持久化描述不含客户端或凭据。SDK列片保留实际partNumber、ETag及sizeBytes，分页获取完整供应商结果。完成前校验真实编号唯一、1..expectedCount连续、数量、每片期望大小（末片余数）及总大小；供应商最大数量/最小分片能力由适配声明，未知或不支持拒绝。单PUT也核对对象实际存在、大小及来源。

完成返回`MultipartCompletionResult`（bucket/objectKey/sizeBytes/eTag/objectVersionId/可用供应商校验字段），ETag不等于MD5。远端结果仍须HEAD/必要回读验证；不能返回裸boolean冒充完整性。Aliyun/MinIO/RustFS分别实现；Phoenix现已新增独立RustFS原生适配，支持性仍需真实环境验收。

## 平台API

所有接口平台管理授权，新增权限前后端同批；凭据及签名请求排除HTTP请求体日志。分页page>=1、size=1..100；方法级权限及绑定作用域在后端执行。

| 路径（基础/admin/platform） | 方法 | 业务 |
| --- | --- | --- |
| /oss-storage-configs | GET / POST | 有界查询 / 新建单用途配置；服务端生成并冻结clientId |
| /oss-storage-configs/{id} | GET / PATCH / DELETE | 安全详情 / 更新允许字段 / 无引用才删除；已有引用保留墓碑 |
| /oss-storage-configs/{id}/credentials | POST | 只写入凭据并递增revision；不回显secretRef或密钥 |
| /oss-storage-configs/{id}/access-state | POST | 独立writeEnabled/readEnabled；变更提交后登记发布 |
| /oss-storage-configs/{id}/checks | POST / GET | 创建检查 / 有界历史检查结果；绑定configRevision |
| /oss-storage-configs/{id}/bucket-operations | POST | 幂等operationId及明确动作，能力SUPPORTED/UNSUPPORTED；不接受任意策略正文 |
| /oss-purpose-bindings | GET / POST | 平台可信serviceCode+scopeType+scopeId+purpose绑定；不用租户ID充当clientId |
| /oss-purpose-bindings/{id} | PATCH / DELETE | CAS变更 / 停止新绑定，历史引用仍按附件定位 |
| /oss-storage-configs/nacos-refresh | POST | 从已提交DB完整重建快照，返回taskId/publicationVersion/publicationStatus；不接受浏览器快照正文 |
| /oss-storage-configs/publications | GET | 有界发布历史；仅状态、版本、摘要及脱敏原因，不回显payload |

配置列表/详情只展示credentialConfigured布尔及最后检查版本，凭据请求不可使用实体对象。已引用配置用途、clientId、clientType、Endpoint、region、Bucket、前缀及访问域名不可原地变更；新建配置并显式迁移。检查/建桶管理凭据来自独立秘密入口，永不写入运行快照。账号授权不支持时返回UNSUPPORTED和人工预授权边界，不用公开桶策略代替。

## 现有附件及分片入口

复用`/admin/file_operate`和`/admin/file_chunk`，新增Controller基础路径由测试锁定。普通上传用途由服务端业务入口确定；浏览器不提交clientId、Bucket、前缀或审计用途。下载优先attachmentId；旧fileUrl只查可信附件记录，绝不远程抓取URL。

分片初始化Apollo DTO仅允许originalFileName、sizeBytes、partSizeBytes、md5Hint及业务引用。服务端校验允许后缀/内容类型、容量及片数（用安全ceil除法），生成sessionId/objectKey/providerUploadId；不接受size之外的SDK内部FileUploadInfo字段。用途来自服务端绑定。响应sessionId、expiresAt、partCount及需要的短期签名；签名URL不记日志。

恢复/查询/列片、分片签名续期、完成、取消均只接受sessionId及受限partNumbers，权限来自可信租户/主体。兼容`multipart/init`和`multipart/merge`现有路径，但必须协调组件协议切换，不支持MD5-only旧会话授权。GET list有界分页，cache key含tenant/subject/session；缓存命中仍重新鉴权及读状态检查。

状态转移：INITIATING→UPLOADING→COMPLETING→VERIFYING→COMPLETED；UPLOADING可CAS→ABORTING→ABORTED，未完成会话到期进入EXPIRED并排清理。COMPLETING/VERIFYING期间取消拒绝，避免远端合并/取消并发；失败有原因码，恢复工作按原位置判断远端状态后进入验证/登记/清理。完成附件登记与会话COMPLETED在同一DB事务，按tenant+sessionId幂等；远端完成而DB失败则保留COMPLETING/VERIFYING，恢复HEAD后重试登记，不能再次覆盖上传目标。

Range：单一bytes范围，支持后缀及开区间，end夹取文件尾；非法/多范围明确416并正确Content-Range；206的Content-Length必须等于实际流长度。附件不存在404，跨租户/主体403或统一不泄露存在性的404，不返回空200。

## Nacos schemaVersion 1

DataId固定`apollo-oss-config.yaml`，namespaceId/groupName必须来自本次环境确认，不使用猜测值。JSON为规范化快照内容（按字段和clientId/绑定键稳定排序、UTF-8）；YAML信封保存该受控目录及SHA-256。摘要覆盖包括schemaVersion/publicationVersion/environment/validUntil/configs/bindings在内的全部内容字段，只有sha256摘要字段自身不参与。禁止直接序列化Java Configuration。拒绝重复YAML键、过大文档及别名膨胀。

| 字段 | 契约 |
| --- | --- |
| schemaVersion | 整数1；未知整份拒绝 |
| publicationVersion | 目标内严格递增正Long；旧/重复版本幂等忽略，重复版本摘要不同报告漂移 |
| environment | 明确环境标识及目标作用域，消费端必须匹配 |
| validUntil | UTC失效时间；明确传播时限，过期拒绝新操作，首次没有合法快照fail-fast |
| configs[] | configId/clientId/configRevision/locationRevision/purpose/clientType/endpoint/region/domain/bucketName/objectPrefix/readEnabled/writeEnabled/secretRef/authorizedServices |
| bindings[] | serviceCode/scopeType/scopeId/purpose/configId/bindingRevision/enabled；重复绑定拒绝 |
| sha256 | 规范化受控内容字节SHA-256 |

当前没有证明共同秘密存储存在。本期优先secretRef+消费端SecretResolver SPI；只有三服务真实可解析且权限最小化后才能发布。没有解析能力阻止首次生效，不允许把引用当作实现或退回共享DataId明文。若后续需要受控加密载荷，必须另行冻结算法、每服务密钥轮换及实际解密证据，不在本草案伪造支持。

DB保存与任务登记同事务、提交后异步发送。手动刷新共用队列；目标行锁分配版本、远端CAS、回读版本/摘要，旧重试被新版本supersede。消费端有界串行队列，完整校验类型、服务授权、版本、secret解析及全部新客户端候选后原子刷新。无效版本整份拒绝，首次无配置不能回退本地桶。Nacos重连主动核对最新版本。中心运行时也只消费发布版本，管理面读DB，订阅不得反写DB触发循环。

页面分别显示databaseRevision、publicationVersion/status及每实例已知effectiveVersion；没有可靠消费回执则显示UNKNOWN，PUBLISHED不等于全部实例生效。平台管理凭据绝不进入快照；消费方筛选也不能代替原DataId读取权限。
