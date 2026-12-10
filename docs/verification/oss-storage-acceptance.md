# OSS 验证结论与剩余验收

整理日期：2026-10-19。以下合并的是 2026-10-06 至 10-07 的历史记录，本轮没有重新运行 SDK、HTTP、浏览器、数据库或 Nacos 验收。源码、历史测试与当前环境状态分开判断。

## 1. 合并结论

| 主题 | 历史证据与边界 |
| --- | --- |
| 结构与生成 | 六表持久层曾按本地元数据生成；不证明目标环境迁移或当前 schema 一致。废弃生成清单不再作为当前契约。 |
| 管理与桶检查 | 曾验证配置/绑定/发布任务与管理页面，并执行私有桶只读检查；创建、账号权限和真实队列竞争按环境验收。 |
| 多目标与格式规则 | 记录过服务级目标、格式策略、版本与在途冻结处理；不代表所有历史消费服务现在可接入。 |
| 上传、持久层与事务 | 记录了普通上传去重复 IO、远端 IO 与短事务分离、Mapper 接入、会话归属/CAS 和清理规则回归。 |
| SDK 边界 | 发布与凭据类型收敛到宿主，框架保留客户端/供应商能力；历史 Spark Core 27、Phoenix 36、Center 149 项及后续本地依赖同步后 Center 152 项记录保留为当轮结果。 |
| 状态枚举 | 持久化编码保持兼容，Mapper 通过枚举 code 绑定；历史 132 项通过不代表当前数据库执行。 |
| 代码风格与目录 | 属于已完成的实现过程记录，合并后不单独保留任务文档。当前目录以源码为准。 |

## 2. 真实 SDK 验收原结论


2026-10-06，用户确认两个桶已建立，并授权仅在 `oss-acceptance/20261006/<运行标识>/` 内上传、下载、分片合并、取消及清理登记对象。地址 http://127.0.0.1:9000，凭据从本地受限文件解析，不记录凭据或签名 URL。

Sparkzxl 与 Phoenix 分别使用当前编译源码，在两个桶逐一执行：固定 handle 上传、HEAD 大小验证、下载逐字节验证、60 秒签名 URL 实际读取、另一桶同键不存在验证；真实两分片（5 MiB + 1 KiB），先上传第 2 片，缺片合并拒绝，再补第 1 片，handle 校验与完成、完整内容回读；另建会话执行取消，供应商 listParts 返回 404。每轮仅清理登记对象，HEAD 确认对象不存在。两套程序均退出 0。

验收发现并修复两套 CustomRustfsClient 的签名有效期误用天单位，改为秒；删除完整预签名 URL 日志。两套模块独立离线构建通过。

### 安全结果日志

#### spark

```text
BUCKET_ORDINARY=test-bucket; WRITE_READ_METADATA_SIGNED_URL_ISOLATION=PASS
BUCKET_MULTIPART=test-bucket; MISSING_REJECT_ORDERED_COMPLETE_READ_ABORT=PASS
BUCKET_CLEANUP=test-bucket; REGISTERED_OBJECTS_REMOVED=PASS; PREFIX=oss-acceptance/20261006/fe2fa55f-4f28-40de-b6d0-02c71e0c5458/
BUCKET_ORDINARY=test-bucket-secondary; WRITE_READ_METADATA_SIGNED_URL_ISOLATION=PASS
BUCKET_MULTIPART=test-bucket-secondary; MISSING_REJECT_ORDERED_COMPLETE_READ_ABORT=PASS
BUCKET_CLEANUP=test-bucket-secondary; REGISTERED_OBJECTS_REMOVED=PASS; PREFIX=oss-acceptance/20261006/fe2fa55f-4f28-40de-b6d0-02c71e0c5458/
```

#### phoenix

```text
BUCKET_ORDINARY=test-bucket; WRITE_READ_METADATA_SIGNED_URL_ISOLATION=PASS
BUCKET_MULTIPART=test-bucket; MISSING_REJECT_ORDERED_COMPLETE_READ_ABORT=PASS
BUCKET_CLEANUP=test-bucket; REGISTERED_OBJECTS_REMOVED=PASS; PREFIX=oss-acceptance/20261006/2b8c5ef1-2fdb-4669-85b9-668dd84948a5/
BUCKET_ORDINARY=test-bucket-secondary; WRITE_READ_METADATA_SIGNED_URL_ISOLATION=PASS
BUCKET_MULTIPART=test-bucket-secondary; MISSING_REJECT_ORDERED_COMPLETE_READ_ABORT=PASS
BUCKET_CLEANUP=test-bucket-secondary; REGISTERED_OBJECTS_REMOVED=PASS; PREFIX=oss-acceptance/20261006/2b8c5ef1-2fdb-4669-85b9-668dd84948a5/
```

### 证据边界

本次桶间验证为顺序执行，不代表并发、轮换、在途代际、应用 HTTP 链路或多实例验收。分片上传请求由原生 S3 客户端传输，列表、校验合并、回读与取消使用 SDK handle/执行器；尚未验证应用分片会话和浏览器续传。未修改桶策略、ACL 或生命周期，也未改 Nacos 或执行 SQL。匿名读取和 Range 验收仍待补充。

## 3. 本地 HTTP 与浏览器验收原结论


日期：2026-10-07。状态：真实本地联调与最终构建已完成，本地提交完成；未推送、未发版。

### 已验证的真实链路

- 本地 Center 健康返回 HTTP 200；Java 8，`local` profile，使用默认 Maven 仓库中的 Spark OSS 2.0.1-SNAPSHOT。
- 管理员 `master` 身份通过正常密码与 TOTP 登录完成自动化 BFF 会话；不绕过 MFA。脚本从运行环境读取登录凭据，从受控文件读取 OSS 凭据；认证材料仅在本地受限临时目录中保存，不纳入源码。
- 通过真实 BFF/Center 接口：存储配置列表、受控分发选项、配置新增/编辑、凭据必填拒绝（HTTP 400）、编辑沿用凭据、读取不含 accessKey/secretKey/secretRef、clientId 保持不可变。管理面生成 `oss-…` 编码，不将 `master` 当作全部存储配置的客户端编码。
- 真实管理配置 ID `2107732625409036289`，当前 revision 3；格式为 `doc,docx,jpeg,jpg,pdf,png,xls,xlsx`；对象前缀为 `oss-acceptance/20261007/center/`。已在受控前缀创建普通上传、单段直传和真实两段分片测试附件；回执仅保存在受限临时目录，最终清理已完成后保留在本地受限目录。
- 指定 RustFS `user-sys` 桶：签名 HEAD 和只读列表 HTTP 200。未修改桶策略、ACL、生命周期或账号。
- 未登录的 OSS 管理与附件 ID 访问入口均返回 HTTP 403。
- 分发目标 ID `2107733638713888768`：只服务 `apollo-user-center`，SELECTED 租户为 master，本地 Nacos namespace `998b79c4-8597-47ac-851b-b459f2428ad6`，DEFAULT_GROUP，`apollo-oss-config.yaml`。
- Nacos 原目标不存在（404）。首份快照来自已经提交的数据库任务 `2107733638908076033`；worker 首先报告 `BOOTSTRAP_REQUIRED`，没有无条件覆盖现有配置。受控首次创建后，完整回读与数据库原任务一致，worker 确认 `PUBLISHED`，publicationVersion 1，SHA-256 `f70f01254b494825cdd25a33e6a315ff71ffa250bc5b2dcf02c48582964c07ec`。Center 已实际消费该版本：`apolloOssRuntimeHealth` 为 UP，effectiveVersion 1，摘要与发布任务一致。这是首次启动证据；下述版本 2 已包含实际用途绑定并完成上传下载验证。

### 联调发现与修复

1. Vite 配置加载时使用应用 `@/` 别名导致开发服务启动失败，已修正为相对导入；前端启动并进入真实 OSS 管理页面，编辑表单的服务账号字段为空、clientId 禁用编辑，type-check 退出 0；候选格式同步到后端实际支持范围。
2. 本地默认凭据文件别名为相对路径，与解析器固定绝对路径要求冲突，配置保存返回 400。`bootstrap-local.yml` 默认目录改为 `${user.dir}/secret` 后实际保存与编辑成功。
3. 格式规则原仅支持 PDF/图片，拒绝用户要求的 Office 文档。补充 Office 容器与结构解析，并同步上传会话媒体类型；POI/Commons IO/Compress 版本对齐，回归原有 Excel 导出。
4. 可执行包包含 `resources/temp` 内的临时环境配置。资源规则排除 `temp/**`，重建后不含该配置文件；已有签名/KEK 打包方式按独立部署约定保留。包内不含本次 OSS 账号文件、OSS 根密钥或 OSS 密文目录。
5. `secret/oss-config.key` 曾被暂存，已移出暂存区，保留原文件。本次提交准备明确排除所有 secret、IDE 和无关变更。

### 桶策略、用途绑定与真实上传下载

用户自行将 RustFS 桶改为私有。随后明确业务附件也可能公有：BUSINESS_ATTACHMENT/PUBLIC_ASSET 绑定不再强制私有桶验证，审计用途继续要求当前版本私有验证；管理表单与检查提示同步调整。实际桶仍保持用户设置的私有策略，未为测试改回公有。私有验证任务 `2107750808936185856` SUCCEEDED，bucketExists/privateBucketVerified 为 true；本任务没有修改桶策略。用途绑定已通过实际 BFF 保存：serviceName `apollo-user-center`、scopeType `TENANT`、scopeId `master`、purpose `BUSINESS_ATTACHMENT`、storageConfigId `2107732625409036289`、enabled true。

绑定发布任务 `2107750851501101058` 生成版本 2，Center runtime UP、effectiveVersion 2，SHA-256 `8f0a99ff71787e2e5920516d8c990b333cad1aaf7e8be733ae0fdfc741839933`。普通 PNG 上传附件 `2107750993972101120` 已实际登记。

真实下载发现 Spark/Phoenix OssUtils 通过字符串替换与 URL 解码改写签名链接：路径分隔符丢失导致端口解析错误，同时编码解码会破坏签名。两个 SDK 改为基于 URI 的原始路径/查询拼接，新增 URL/String 重载、域名尾斜杠、编码对象名与签名查询回归测试；两者测试通过，Spark 本地安装后重启 Center。相同 endpoint/domain 的实际短期签名 GET 与鉴权下载 HTTP 200，字节一致。自定义域名仍须由反向代理维持签名所要求的 Host；本次未验证跨 Host 的部署。

单段直传 PUT 200、合并登记成功；真实两段分片（首段 5 MiB）PUT 均为 200、合并成功，签名 GET 内容摘要一致。另一个会话只上传首段时合并被拒绝（业务 code 500），随后取消成功。以上对象和会话仅在授权测试前缀中。

八种已配置格式均完成真实 HTTP 上传并分别通过重新签发的短期 GET，内容长度一致；伪造 PNG/XLSX/PDF 内容均被拒绝。受上传频率限制的请求返回业务失败，等待后重试通过。声明 4096 字节但只传输 4095 字节的直传在合并时返回 `ACTUAL_SIZE_MISMATCH`。

已引用配置将前缀改为 `oss-acceptance/20261007/center-next/` 时真实 HTTP 400，历史定位保护生效。仅修改配置名称后，配置进入 revision 3/version 2，发布任务升到版本 3，`PUBLISHED` 摘要 `6c2c190bb9167e6c960c4b76f1f06c7acf67756e8c725a195ea6e86eae680819`；Center runtime UP、effectiveVersion 3，旧行业附件短期 GET 仍成功。

发布版本、环境、渠道仍待用户指定。可执行包构建、本地 SDK 安装和本地 Nacos 发布不等于应用已发版。

### 最终访问验收与清理

IntelliJ 重新加载 Center Maven 项目并重启 `Application-local` 后，本地进程带上前述 bucket-check、publication 和 runtime 三个开关。`/actuator/health` 返回 `UP`，`apolloOssRuntimeHealth` 为 `UP`，生效配置为版本 3，SHA-256 `6c2c190bb9167e6c960c4b76f1f06c7acf67756e8c725a195ea6e86eae680819`。

master 管理员请求租户内附件 `2107750993972101120` 的 `/api/bff/admin/platform/attachments/access-url`：业务信封 `code=200`、`success=true`，服务签发短期访问地址，过期时间为 `1791367795729`。traceId `6dcfd83e2f4d45d39d02f7c5d42ea661.2107774163245789184`。证据只记录“已签发”和过期时间，不保存或展示签名 URL、签名参数或凭据。

随后以租户 `330700` 身份请求 master 归属的同一附件：业务信封为 `code=500`、`errorCode=B0001`、`errorMessage=附件不存在`、`result=null`；traceId `efebffa9f1e945c48c1e50b313442597.2107773822638944256`。响应没有地址或对象位置。预期描述中的“附件归属不匹配”没有暴露，原因是租户过滤仓储先使记录不可见，`ManagedOssFileStorage.requireRecord` 之后才处理更具体的归属错误；这是存在性隐藏语义，仍然 fail-closed。测试后浏览器工作租户已切回 master。

早先 runtime 关闭时，master 请求同一入口返回业务 `code=500` 和“受控OSS运行配置尚未启用”；traceId `59be879d453945aeaa4578783dbe2339.2107772339113660416`。该条只证明开关 fail-closed，不作为跨租户授权证据。

RustFS 清理完成：15 个真实测试对象删除成功；19 个清理清单键终态均验证为 404，其中 4 个在清理前已不存在。删除接口返回 204 属正常。结果和清单仍保存在 `/private/tmp/oss-resume-20261007/`，不进入源码。

### 管理面 Tab 回归

重启依赖后重新登录本地 Web，先在真实浏览器中复验 `用途绑定` 与 `配置分发目标` 的行内 `编辑`。两处按钮均可点击并打开对应弹窗；用户直接关闭浏览器只是终止了当时的观察会话，不能作为行为正确的证据。

检查同时确认两处结构性缺陷：OSS 页把同一份 `activeTab` 内容渲染进每个 Tab pane，导致当前 Tab 内容在 DOM 中最多重复三份；分发目标 `row-key` 缺少 Vue 绑定，传入的是字面量函数文本而不是取数函数。已改为 `contentRender` 按 Tab item 分发内容，并绑定 `record.definition.id`。修复后配置、绑定、目标三个 Tab 均只渲染各自内容；真实点击用途绑定编辑弹入 `master/BUSINESS_ATTACHMENT`，点击分发目标编辑弹入既有 Nacos 目标，`vue-tsc` 通过。Web 本地提交为 `325e498`。

### 验证与未完成项

针对性回归 19 项通过；扩大 OSS/附件/架构/导出回归 154 项通过（失败 0、错误 0）。最终可执行包反应堆 package 通过，authorization-server 测试结果为 1499 项通过（失败 0、错误 0、跳过 2）。构建过程中 `TenantScopedTableRegistryArchitectureTest` 发现租户表基线漏登记 `sys_oss_upload_session` 和 `sys_oss_publication_tenant`，已在 `TenantScopedTableRegistry` 补齐后复跑通过。日志位于本地受限目录 `/private/tmp/oss-integration-20261007/`，不将凭据、完整签名 URL 或原始远端配置写入此文档。

过期重取、真实非 master 跨租户拒绝及最终清理已完成。用途绑定、PNG 普通上传、八种格式、单段/分片完成、短期地址/下载、伪造拒绝、尺寸不符、缺片取消、引用位置保护和元数据刷新后的历史读取已有真实证据。本次记录的是跨租户拒绝；跨主体拒绝未在最终访问验收中重复执行，仍属于后续真实环境验收项。

### 当前本地启动与构件

本任务当前本地进程使用与回归对齐的依赖，并启用以下本地运行参数：

```text
--spark.iam.oss.bucket-check.enabled=true
--spark.iam.oss.publication.enabled=true
--spark.iam.oss.runtime.enabled=true
```

后续由 IDE 启动时需要重新加载 Maven 并使用相同本地参数；这三个开关未写入其他环境或冻结消费者的部署配置。

最终可执行包：`authorization-server/target/apollo-user-center.jar`，273974261 字节，SHA-256 `3a9bba09a6c720c2d8baa3d7c8371a32c97f2b7231f94b6f309657d1daa85019`。包内为 POI 5.3.0、Commons IO 2.16.1、Commons Compress 1.26.2 和 Spark OSS 2.0.1-SNAPSHOT；无临时环境配置文件、OSS 账号文件、OSS 根密钥或 OSS 密文目录。包内仅存在既有数据保护签名/KEK 资源，仍遵循独立部署约定，不将构建成功表述为正式发布。

## 4. 目标环境验收状态

**已全部完成、已发布生产**（2026-12-10 用户确认）：E-07/E-08 的实际依赖制品、配置发布/订阅、有效版本与有效期、健康、权限、上传/分片/失败清理及回滚均已在目标环境验收通过。逐项留证细节待补录，补录前以本行状态为准。

入口为 [环境验收台账](../deploy/current-environment-acceptance-20261019.md) 与 [OSS 实施计划](../implementation-plans/021-oss-storage-file-upload-plan-20261006.md)。
