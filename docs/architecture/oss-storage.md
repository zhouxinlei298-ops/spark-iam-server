# OSS 托管存储设计与数据语义

整理日期：2026-10-19。本文件合并原分散设计、契约、字段说明与迁移交接中的有效约束；API 草案和旧迁移不作为当前可执行接口或脚本。当前代码/实体/Mapper 是实现核对依据，字段表用于解释业务含义，不是重建数据库的 DDL。

## 1. 职责与可信边界

- 框架负责供应商 SDK、类型与客户端生命周期；宿主负责配置分发、租户/用途授权、发布快照有效期、凭据解析与附件规则。
- 发布方按固定服务、环境和目标维护完整快照；消费方只接受获准订阅的快照。目标范围、配置挂载、用途绑定分别校验，不因同租户或共享 Nacos 自动授权。
- 本仓继续托管配置与附件链路。历史 File/Dataflow 接入维持冻结，不因本设计重新开放；框架包升级前须完成各消费方业务边界适配。
- `oss.register: none` 不载入静态配置，快照不可用失败关闭，不回退占位凭据；配置步骤见 [托管指南](../guides/oss-register-none.md)。

## 2. 发布与凭据

配置 revision、不可变位置版本、目标发布版本分别维护。目标发布由持久化任务、租约/fencing、Nacos CAS 和回读共同保证；数据库锁不能代替远端并发控制。发布失败保留原有效目录，在途操作使用固定 handle，旧客户端按租约延迟关闭。

完整快照按目标独立递增版本并校验服务、环境、格式版本与有效期。管理响应、日志和任务结果不回显凭据或签名 URL。凭据受保护存储/引用由宿主解析，框架接收已解析的 SDK 配置，不承接发布和凭据业务模型。

## 3. 附件规则与上传

格式白名单为规范化小写字母或数字扩展名数组，最多32项；缺失或空集合拒绝新上传。脚本和可执行扩展名禁止配置，即使残留在历史策略中也再次拒绝上传。内置 Office、PDF 和图片格式执行类型专用实际内容检测；管理员可另行配置自定义扩展名，这类格式按通用字节流校验并标记 `application/octet-stream`，同时拒绝可执行文件和脚本内容特征。格式规则不改变历史文件读取资格，也不自动删除文件。业务用途可进一步收紧，不能放宽平台规则。对象长度和声明值必须一致，不能仅信任文件名或 Content-Type，内容格式检查不等于恶意文件检测。

普通上传本地验证一次，在固定位置完成写入与大小核对后登记；远端 IO 不持有数据库长事务。直传和分片在完成阶段回读实际对象并校验，验证通过前不得提供完成态下载引用。上传会话冻结初始化时位置和策略，完成时再次检查当前写资格。临时或未完成对象的清理由持久化状态承担，失败不能只依赖进程内回调。

## 4. 管理接口与实施来源

原 `/oss-storage-configs` 一类接口表是早期草案，已撤销为接口依据。实际管理入口与 DTO 按本仓 Controller、路由测试和前端调用核对，不据旧文档新建并行 CRUD。管理必须使用可信主体和租户，配置/用途/发布目标不能直接接受浏览器伪造的服务或权限。

- [OSS 实施计划](../implementation-plans/021-oss-storage-file-upload-plan-20261006.md)
- [供应商类型](../implementation-plans/022-oss-client-type-extension-plan.md)
- [零静态配置](../implementation-plans/035-oss-register-none-managed-only-handoff-20261015.md)
- [验证汇总](../verification/oss-storage-acceptance.md)

## 5. 字段语义

以下保留原字段业务语义，历史表名和服务名不是目标环境实测结果。执行变更前与当前实体、Mapper、数据库结构及版本逐项核对；任何不一致先登记差异，不从本表反向生成或重放旧 SQL。

### OSS存储配置（sys_oss_storage_config）

平台文件OSS存储配置；全局管理、数据平面凭据只保存受保护引用，不包含平台管理凭据

| 字段 | 语义与约束 |
| --- | --- |
| `id` | 存储配置；应用分配的正整数主键 |
| `client_id` | 全局唯一且不可变的OSS客户端标识；小写ASCII opaque编码，不等同租户标识 |
| `name` | 存储配置展示名称 |
| `purpose` | OSS用途编码：AUDIT_ARCHIVE审计归档、AUDIT_QUERY_RESULT审计查询结果、BUSINESS_ATTACHMENT业务附件、PUBLIC_ASSET公共资源；选择公共资源不自动公开桶 |
| `client_type` | 供应商类型：minio、aliyun、rustfs；消费SDK不支持时拒绝发布 |
| `endpoint` | 已登记允许范围内的服务地址；禁止userinfo、查询凭据及片段 |
| `region` | 供应商区域；NULL表示该类型不要求区域 |
| `domain` | 可选访问域名；不得包含凭据或签名URL |
| `bucket_name` | 固定存储桶名称；引用后禁止原地修改。审计用途要求私有桶验证，业务附件和公共资源不强制私有，也不自动公开桶 |
| `object_prefix` | 允许的对象键前缀；空串为桶根，非空必须以斜杠结尾 |
| `secret_ref` | 仅数据平面凭据受保护引用；禁止明文accessKey/secretKey及管理凭据 |
| `revision` | 配置版本；正整数且每次修改递增，凭据轮换刷新客户端 |
| `location_revision` | 不可变位置版本；引用后Endpoint、类型、桶、前缀及用途不允许原地变更 |
| `write_enabled` | 新写入开关：0拒绝新写、1允许新写；不影响历史读取 |
| `read_enabled` | 历史读取开关：0紧急禁读、1允许鉴权后读取；独立于新写 |
| `retired` | 墓碑：0正常、1退役；已引用配置保留且禁止物理删除 |
| `version` | 乐观锁版本；每次状态或配置修改递增 |
| `created_at` | 创建时间；UTC毫秒精度 |
| `created_by` | 创建主体标识；系统任务使用明确的SYSTEM主体 |
| `updated_at` | 最后更新时间；UTC毫秒精度 |
| `updated_by` | 最后更新主体标识；NULL表示未更新 |

### OSS用途绑定（sys_oss_purpose_binding）

OSS用途与作用域存储配置可信绑定；平台管理面维护，租户不得自行指定客户端

| 字段 | 语义与约束 |
| --- | --- |
| `id` | 用途绑定；应用分配的正整数主键 |
| `service_code` | 已登记消费服务；历史服务名不构成当前接入授权，未知服务拒绝 |
| `scope_type` | 绑定作用域：PLATFORM平台、TENANT租户；不能用NULL表示平台 |
| `scope_id` | 明确作用域标识：平台固定PLATFORM、租户为可信tenant_id |
| `purpose` | OSS用途编码：AUDIT_ARCHIVE审计归档、AUDIT_QUERY_RESULT审计查询结果、BUSINESS_ATTACHMENT业务附件、PUBLIC_ASSET公共资源；选择公共资源不自动公开桶 |
| `config_id` | 引用sys_oss_storage_config.id；用途必须一致，应用事务校验 |
| `enabled` | 新建及新绑定开关：0禁用、1启用；历史附件按原位置读取 |
| `revision` | 绑定版本；正整数且修改后递增 |
| `version` | 乐观锁版本；防止并发覆盖绑定 |
| `created_at` | 创建时间；UTC毫秒精度 |
| `created_by` | 创建主体标识；系统任务使用明确的SYSTEM主体 |
| `updated_at` | 最后更新时间；UTC毫秒精度 |
| `updated_by` | 最后更新主体标识；NULL表示未更新 |

### OSS存储检查任务（sys_oss_storage_check_task）

OSS连接及私有桶权限检查任务；内部任务，不生成公开通用CRUD

| 字段 | 语义与约束 |
| --- | --- |
| `id` | 检查任务；应用分配的正整数主键 |
| `operation_id` | 服务端生成的幂等操作标识；不含凭据 |
| `config_id` | 检查的存储配置标识 |
| `config_revision` | 检查绑定的配置版本；配置更新后旧检查失效 |
| `operation_type` | 检查操作：CONNECT、VERIFY_BUCKET、CREATE_BUCKET、GRANT_SERVICE_ACCOUNT |
| `status` | 任务状态：PENDING待执行、RUNNING执行中、SUCCEEDED成功、FAILED失败、UNSUPPORTED当前适配器不支持（不表示供应商一定没有此能力） |
| `capability` | 供应商能力：UNKNOWN未核实、SUPPORTED支持、UNSUPPORTED不支持 |
| `result_json` | 受控脱敏检查结果；各项读写及摘要检查独立，禁止密钥、签名URL和原始异常 |
| `cleanup_object_key` | 待清理的测试对象键；无删除权限或清理失败时记录，不含签名地址 |
| `error_code` | 脱敏失败原因码；不存异常正文 |
| `started_at` | 开始执行时间；UTC毫秒，NULL表示未开始 |
| `finished_at` | 检查完成时间；UTC毫秒，NULL表示未结束 |
| `lock_owner` | 持有实例标识；NULL表示无租约 |
| `locked_until` | 执行租约到期时间；UTC毫秒，NULL表示无租约 |
| `fencing_token` | 递增执行令牌；过期执行者不得提交结果 |
| `created_at` | 创建时间；UTC毫秒精度 |
| `created_by` | 创建主体标识；系统任务使用明确的SYSTEM主体 |
| `updated_at` | 最后更新时间；UTC毫秒精度 |
| `updated_by` | 最后更新主体标识；NULL表示未更新 |

### OSS配置发布目标（sys_oss_publication_target）

OSS配置发布目标及单调版本序列；事务行锁分配版本并串行发布，内部表

| 字段 | 语义与约束 |
| --- | --- |
| `id` | 发布目标；应用分配的正整数主键 |
| `namespace_id` | 实际Nacos命名空间ID；空串表示public，不是命名空间展示名 |
| `group_name` | 实际Nacos分组名称；不猜测环境值 |
| `data_id` | 受部署配置控制，当前服务为spark-oss-config.yaml；禁止浏览器任意指定 |
| `last_allocated_version` | 已分配的最大发布版本；事务行锁下递增，回退也使用更高版本 |
| `last_verified_version` | 回读版本及摘要一致的最大版本；0表示从未确认 |
| `last_verified_digest` | 最近回读确认的规范化快照SHA-256；不等于消费端生效 |
| `lock_owner` | 串行发布持有实例；NULL表示无租约 |
| `locked_until` | 发布租约到期时间；UTC毫秒，NULL表示无租约 |
| `fencing_token` | 防止过期发布者提交的递增令牌；远端还必须使用Nacos CAS |
| `created_at` | 创建时间；UTC毫秒精度 |
| `created_by` | 创建主体标识；系统任务使用明确的SYSTEM主体 |
| `updated_at` | 最后更新时间；UTC毫秒精度 |
| `updated_by` | 最后更新主体标识；NULL表示未更新 |

### OSS配置发布任务（sys_oss_config_publication）

OSS配置Nacos分发持久化任务；提交后异步发布、可恢复重试，不生成公开通用CRUD

| 字段 | 语义与约束 |
| --- | --- |
| `id` | 配置分发任务；应用分配的正整数主键 |
| `target_id` | sys_oss_publication_target主键；任务不能自行改变目标 |
| `request_id` | 自动变更或手动刷新的服务端幂等请求标识 |
| `schema_version` | 跨SDK数据模式版本；本期为1，不支持时拒绝整个快照 |
| `publication_version` | 目标内严格递增的发布版本；旧重试不得覆盖新版本 |
| `payload_json` | 规范化完整发布快照；只含secretRef和受控元数据，不含明文或平台管理凭据 |
| `payload_sha256` | 规范化UTF-8快照字节SHA-256；回读同算法校验 |
| `status` | 状态：PENDING待发布、PUBLISHING发布中、PUBLISHED回读确认、FAILED待重试、SUPERSEDED被新版本取代 |
| `retry_count` | 已失败重试次数；非负整数 |
| `next_retry_at` | 下一次允许重试时间；UTC毫秒，NULL表示无计划 |
| `published_at` | 远端回读版本及摘要通过时间；UTC毫秒，NULL表示未确认 |
| `error_code` | 脱敏发布失败原因码；禁止远端原始正文及凭据 |
| `fencing_token` | 领取任务时的目标租约令牌；过期持有者不可确认成功 |
| `created_at` | 创建时间；UTC毫秒精度 |
| `created_by` | 创建主体标识；系统任务使用明确的SYSTEM主体 |
| `updated_at` | 最后更新时间；UTC毫秒精度 |
| `updated_by` | 最后更新主体标识；NULL表示未更新 |

## 文件分片上传会话（sys_oss_upload_session）

大文件分片上传持久化会话；归属及固定位置由服务端生成，不以MD5授权

| 字段 | 语义与约束 |
| --- | --- |
| `id` | 上传会话内部记录；应用分配的正整数主键 |
| `session_id` | 服务端高熵会话标识；客户端仅持此标识，仍须租户和主体鉴权 |
| `tenant_id` | 创建会话的可信租户标识；所有请求及缓存命中必须一致 |
| `owner_subject_id` | 创建会话的主体标识；同租户其他主体不能复用 |
| `purpose` | OSS用途编码：AUDIT_ARCHIVE审计归档、AUDIT_QUERY_RESULT审计查询结果、BUSINESS_ATTACHMENT业务附件、PUBLIC_ASSET公共资源；选择公共资源不自动公开桶 |
| `config_id` | 会话固定存储配置标识；不能由浏览器指定 |
| `client_id` | 会话原全局客户端标识；跨请求按原目标打开新handle |
| `location_revision` | 创建会话时固定位置版本；凭据轮换可变、存储位置不可变 |
| `bucket_name` | 会话原桶名称；只能来自可信配置 |
| `object_name` | 服务端生成的原对象键；不得由客户端覆盖 |
| `provider_upload_id` | 供应商内部uploadId；单PUT或尚未初始化为NULL，不返回浏览器 |
| `upload_mode` | 上传模式：SINGLE单PUT、MULTIPART供应商分片 |
| `original_file_name` | 原文件名称展示信息；不可直接作为对象键或路径 |
| `media_type` | 服务端允许的媒体类型；不信任客户端声明 |
| `md5_hint` | 客户端MD5提示；NULL为未提供，不作为内容验证或所有权凭据 |
| `expected_size_bytes` | 预期文件总大小；正整数，单位字节，完成前核对实际对象 |
| `part_size_bytes` | 固定分片大小；正整数，单位字节，末片为剩余大小 |
| `expected_part_count` | 预期分片总数；1至供应商上限，与总大小及片大小关系校验 |
| `parts_json` | 持久化验证/清理证据对象：verifiedParts保存真实partNumber、大小及ETag，promotedObjects保存已尝试写入的最终对象键；禁止签名URL，不能重编号。清理保留已登记附件引用的最终对象 |
| `verified_size_bytes` | HEAD及回读核验的实际大小；单位字节，NULL表示未验证 |
| `verified_sha256` | 实际字节SHA-256；NULL为尚未校验，ETag不可代替摘要 |
| `etag` | 供应商实际ETag；NULL表示无可用值，不等同MD5 |
| `object_version_id` | 供应商对象版本标识；不支持版本时NULL |
| `status` | 状态：INITIATING初始化、UPLOADING上传、COMPLETING合并、VERIFYING验证、COMPLETED完成、ABORTING取消中、ABORTED已取消、EXPIRED过期、FAILED失败 |
| `version` | 状态机CAS乐观锁版本；合并与取消互斥，状态变更递增 |
| `expires_at` | 会话到期时间；UTC毫秒，到期拒绝签名及续传并进入清理 |
| `attachment_id` | 同tenant_id下最终附件标识；NULL表示未登记，远端成功后可幂等恢复 |
| `completed_at` | 验证及附件登记完成时间；UTC毫秒，NULL表示未完成 |
| `cleanup_status` | 残留清理状态：NONE无需清理、PENDING待清理、RUNNING清理中、DONE已清理、FAILED清理失败 |
| `retry_count` | 恢复登记或残留清理失败次数；非负整数 |
| `next_retry_at` | 恢复或清理下一次重试时间；UTC毫秒，NULL为无计划 |
| `error_code` | 脱敏失败原因码；不含明文凭据、签名URL和异常正文 |
| `lock_owner` | 完成或清理任务持有实例；NULL表示无租约 |
| `locked_until` | 任务租约到期时间；UTC毫秒，NULL表示无租约 |
| `fencing_token` | 任务递增防护令牌；防止过期执行者登记或清理 |
| `created_at` | 创建时间；UTC毫秒精度 |
| `created_by` | 创建主体标识；系统任务使用明确的SYSTEM主体 |
| `updated_at` | 最后更新时间；UTC毫秒精度 |
| `updated_by` | 最后更新主体标识；NULL表示未更新 |

## 附件新增字段

| 字段 | 语义与约束 |
| --- | --- |
| `oss_config_id` | 原存储配置标识；NULL表示历史位置未确认，禁止猜测默认配置 |
| `oss_client_id` | 原全局OSS客户端标识；NULL表示待确认，不能按当前租户或默认客户端回填 |
| `oss_purpose` | OSS用途编码：AUDIT_ARCHIVE审计归档、AUDIT_QUERY_RESULT审计查询结果、BUSINESS_ATTACHMENT业务附件、PUBLIC_ASSET公共资源；选择公共资源不自动公开桶；历史待确认时NULL |
| `oss_location_revision` | 原固定位置版本；NULL表示未确认，凭据轮换不改变该值 |
| `oss_object_version_id` | 供应商实际对象版本标识；不支持或历史未知为NULL |
| `owner_subject_id` | 有权使用该附件的归属主体；历史未知为NULL并进入人工鉴权处置 |
| `verified_sha256` | 实际文件字节SHA-256；历史或尚未回读验证为NULL，不以MD5/ETag冒充 |
| `oss_location_status` | 定位状态：UNRESOLVED历史待确认、CONFIRMED原位置已核实；新写必须CONFIRMED |

## 6. 旧迁移停用与防重放

原独立 OSS 交接所用 0046–0049、后续旧编号和 Kingbase 双方言脚本已退出当前执行入口，旧 schema JSON、生成结果和依赖快照不再维护。历史 0049 有用户报告本地执行，并曾并入当时基线；不能由此推断其他环境已执行，也不能对已有库重放旧建表。

当前 SQL 只按 [脚本说明](../../scripts/sql/README.md) 和 v1 execution manifest 执行；若现有结构没有对应可用迁移，应先制作新的 schema 差异与迁移方案，不能恢复已废弃脚本。生产备份、后验和回滚独立验收。
