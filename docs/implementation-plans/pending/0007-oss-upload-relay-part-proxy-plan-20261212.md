# OSS 分片上传接片中转实施计划（前端零改动）

> pending 编号 **0007**（2026-12-12 立项，2026-12-13 实施完成，见 §10）。
>
> 文档有效性（2026-12-13）：已实施。本页保留设计稿原文；**实际实现与设计稿的差异、最终口径与验证证据
> 以 §10 与验证报告 `docs/verification/0007-oss-upload-relay-part-proxy-verification.md` 为准**。

- 日期：2026-12-12（立项）/ 2026-12-13（实施完成）
- 状态：**已实施并本地全链路验收**（P0–P3 完成；P4 生产 E2E / PG DDL 实跑 / 容量基线待生产环境，见 §10.6）。
  SDK 源码仓已定位（`spark/sparkzxl-framework`），SDK 2.0.1-SNAPSHOT 已安装并被宿主消费。
- 涉及仓库：`spark-iam-server`（宿主，主要改动）、`sparkzxl-oss` SDK（框架，+2 方法）、
  `spark-user-web` 与 `sparkzxl-component-library`（**零改动**，仅验收）。
- 决策：分片上传由「浏览器直传 MinIO 预签名 URL」改为「浏览器 PUT 服务端接片接口 URL，
  服务端流式转发单片到内网 MinIO」；前端 urls 结构不变，组件零改动。

## 1. 背景与问题

生产接入事实（2026-12-12 用户确认）：

- MinIO 部署在内网（Endpoint `http://10.11.21.222:9000`），互联网不可达；
- 对外仅提供域名 `https://tzhy-gccg.zjnjzx.com/oss`（Nginx 前缀转发），**不会提供独立域名**；
- 现有分片上传是**浏览器直传**：`/multipart/init` 返回每片 MinIO 预签名 URL，浏览器直接 PUT 到
  预签名 URL（[CHUNK_UPLOAD_GUIDE.md](../../../spark-user-web/docs/CHUNK_UPLOAD_GUIDE.md)「直接 PUT 到 MinIO 预签名 URL」）。

由此产生两个死结：

1. **Host 死结**：SigV4 签名绑定 `host` 头。预签名 URL 用内网 Endpoint 签（Host=`10.11.21.222:9000`），
   互联网浏览器经域名访问时 Host 为 `tzhy-gccg.zjnjzx.com`，MinIO 校验必然 `SignatureDoesNotMatch`。
2. **路径前缀死结**：S3 path-style 第一路径段必须是 bucket 名。`/oss` 前缀「剥离 → canonical URI
   与签名不一致」，「不剥离 → MinIO 把 `oss` 当 bucket 名」——AWS S3 协议本身不支持子路径前缀部署。

现状中**下载已经是服务端中转**（`FileChunkController.downloadMultipartFile`、
`OssAttachmentAccessController.download` 均为服务端从 MinIO 取流写回响应），但**上传分片直传**与
**短期访问地址直连**两条链路仍依赖浏览器可达 MinIO 签名 URL：

- 上传：`/multipart/init` 返回每片 MinIO 预签名 URL（内网 Host，互联网不可达）；
- 短期访问地址：上传完成后返回的 `fileUrl`（`OssAttachmentAccessController.accessUrl` /
  `getObjectUrl` 生成的短期签名 URL）同样是内网 Host 直连，互联网浏览器预览/下载不可达。

本计划两条链路一并处理（上传改接片、短期访问地址改服务端下载接口）。

## 2. 方案选型

| 方案 | 结论 |
| --- | --- |
| 域名签名直传（SDK presign 用域名 + Nginx 保持 Host） | 被 `/oss` 前缀的 S3 path 语义卡死，排除 |
| 前端改中转（组件库 MultipartUpload 改为调后端接片接口） | 可行，但动组件库（三包发版 + 消费方升级 + 组件重写） |
| **接片 URL 中转（选定）** | `init` 返回的每片 URL 从「MinIO 预签名 URL」改为「服务端接片接口 URL（自家 HMAC 签名）」，urls 结构不变，**前端/组件库零改动** |

选型理由：接片 URL 与 S3 预签名 URL 同语义（短期、可校验、URL 即凭据），前端对「每片 PUT 到一个
URL」的既有逻辑完全复用；服务端所有 MinIO 签名在内网闭环发生，与公网域名/Nginx 前缀彻底解耦。

## 3. 目标与非目标

**目标**：

- 互联网用户在「域名 `/oss` 前缀、无独立域名」约束下完成单分片与多分片上传；
- **短期访问地址（`fileUrl`）一并切换为服务端下载接口**，浏览器预览/下载不再依赖直连 MinIO 签名 URL；
- 前端/组件库零改动（urls 结构不变；`fileUrl` 返回结构不变，仅内容换为服务端接口地址）；
- 续传（`check` 返回服务端 `listParts`）、秒传（MD5 命中）、中止逻辑保持；
- 服务端流式转发（不落盘、不整片入内存）。

**非目标**：

- 不申请独立域名、不改 Nginx 路由与 MinIO 端配置；
- 不改下载链路（已是服务端中转）；
- 不引入上传网关等新组件。

## 4. 详细设计

### 4.1 目标链路

```text
前端 MultipartUpload（零改动）
  ├─ POST /multipart/init  → { uploadId, urls[] }   ← urls 变为服务端接片 URL
  ├─ PUT  urls[i]（接片接口）→ 校验 HMAC → 流式 SDK uploadPart → 内网 MinIO → ETag
  ├─ POST /multipart/merge → 不变（服务端 completeMultipartUpload）
  ├─ GET  /multipart/check → 不变（服务端 listParts）
  └─ POST /multipart/abort → 不变
```

**双路径、调用时序与分层**（三张交互式图分工：流程图看分支与门控，时序图看调用往返，分层图看职责边界）：

1. 流程图（relay 主线 + direct 旁路，含失败矩阵 400/403/404/409）：

   ![双路径流程](../../diagrams/process/oss/oss-upload-part-proxy/oss-upload-dual-part-proxy-workflow.svg)

   [交互版 HTML](../../diagrams/process/oss-upload-dual-part-proxy-workflow/oss-upload-dual-part-proxy-workflow.html)

2. 时序图（初始化 → 分片上传 → 合并 → 访问地址 → 过期刷新）：

   ![调用时序](../../diagrams/process/oss/oss-upload-transfer-sequence/oss-upload-transfer-sequence-20261213.svg)

   [交互版 HTML](../../diagrams/process/oss-upload-transfer-sequence-20261213/oss-upload-transfer-sequence-20261213.html)

**实施后结构（2026-12-13，取代设计稿的“门面内分支”）**：传输方式差异已收敛为策略实现——
门面 `ManagedOssFileStorage` 只保留共性编排（会话/租约/状态机/校验/持久化/证据），
`DirectOssTransferGateway` 与 `RelayOssTransferGateway` 分别承担供应商会话、URL 形态、
接片转发与访问地址签发；`OssTransferGateways.resolve` 按发布目标的 `upload_transfer` 选择实现。
浏览器侧 URL 契约与错误矩阵不变。

3. 分层架构（门面共性 + 直连/中继两套 gateway）：

   ![传输策略分层](../../diagrams/process/oss/oss-upload-transfer-strategy/oss-upload-transfer-strategy-20261213.svg)

   [交互版 HTML](../../diagrams/process/oss-upload-transfer-strategy-20261213/oss-upload-transfer-strategy-20261213.html)

### 4.2 接片接口契约

```text
PUT /bff/admin/file_chunk/multipart/part
  （后端契约路径；浏览器同源可达由前端反代的 location /bff 提供，后端不感知前缀）
  ?session={sessionId}&part={n}&expires={epochMs}&sig={signature}
Body: application/octet-stream（单片原始字节）
响应: { "etag": "..." }
```

- 路径走 `/bff/admin/**` 后端相对路径：与页面同源（前端反代提供 location /bff），浏览器 PUT 自动携带 BFF 会话 Cookie，
  BFF 按既有 `BffConsolePathPolicy` 转发并注入 Bearer（后端 `/admin/**` 拦截链不变）；
- **CSRF 豁免落点（定案）**：豁免落在 BFF 的路径白名单（`/bff/admin/file_chunk/multipart/part` 免 CSRF 头校验，
  与 `BffConsolePathPolicy` 同机制）；接片**仍要求 BFF 会话**（同源 Cookie 自动携带）；
  无会话 → 401，签名非法/过期 → 403，两层独立；
- 失败语义：400 参数/签名非法；403 签名过期或篡改；404 会话不存在；409 会话状态冲突；
  500 供应商上传失败（保留重试语义）。

### 4.3 接片 URL 签名

- **签名串**：`sessionId + "|" + partNumber + "|" + expires`（严格拼接，参数各自不含分隔符）；
- **算法**：HmacSHA256 → Base64URL（无 padding）；
- **密钥（定案，写死）**：**代码常量写死**——HMAC-SHA256 固定密钥（32 字节）以常量形式落在
  `OssUploadRelayTicketSigner` 实现内，不新增配置项、不新增 keyring 用途（keyring 每用途一把密钥，
  维护成本不接受）；
- **安全取舍（如实声明）**：写死密钥存在「反编译可得 → 伪造接片 URL」的固有风险；缓解为双层防线——
  签名校验之外仍要求「会话存在 + UPLOADING + 主体归属」、`expires` 62 分钟时效、管理台内部上传场景；
  若将来接片面扩大（非管理台消费）再评估迁移 keyring；
- **校验**：常量时间比较（防时序侧信道）+ `expires` 未过期 + `part` 在 `[1, partCount]` 内；
- **有效期**：默认 62 分钟，与现有上传会话租约（`markInitialized` 的 62 分钟）对齐；
- **CSRF 口径**：签名即凭据（S3 presign 同语义），接片接口豁免 CSRF 头校验；但仍要求会话存在、
  状态为 UPLOADING 且归属当前主体；
- **密钥变更语义（定案）**：写死密钥无轮换——变更 = 发版；发版后旧 URL 最多 62 分钟租约内失效
  （中断在途上传），发布窗口与租约窗口叠加即可；多实例天然一致（同一代码）；

### 4.4 服务端处理链（接片）

1. 校验 `sig`/`expires`/`part`（§4.3）；
2. `find(sessionId)` 查会话 + `OssUploadSessionVerification.authorize` 归属校验（复用现有）；
3. `open(row, WRITE)` 取内网 OSS 句柄（复用 `OssOperationContextScope`）；
4. **单片字节校验（定案）**：按会话声明校验实际字节数（Content-Length + 流计数双重），
   非末片必须等于 chunkSize、末片 ≤ chunkSize，不一致 400；
5. **流式透传**：`request.getInputStream()` 直通 executor 的 `uploadPart`（64KB 固定缓冲，
   不落盘、不整片入内存）；
6. 返回 ETag；失败按现有会话状态机（FAILED/重试/租约）处理。

同片重试幂等：S3 multipart 同 uploadId 同 partNumber 重复上传为覆盖语义，接片接口无需额外幂等处理。

单分片场景（`partCount=1`）：同一接片接口，服务端按会话 `uploadMode` 走 SDK 流式 `putObject`
（替代原 `getPresignedObjectUploadUrl` 直传）。

### 4.5 SDK 改动（sparkzxl-oss）

**角色变化**：relay 形态下 SDK **不再生成每片预签名 URL**，而是「只创建供应商会话」+「服务端上传单片」；
接片 URL 由宿主自行构造（HMAC + 相对路径，见 §4.2/§4.3），与 MinIO 签名无关。

现有 `initMultiPartUpload`（返回 `UploadUrlsInfo`：uploadId + 每片预签名 URL）拆出会话创建，新增两个方法
（MinioExecutor / RustfsExecutor 各自实现）：

```java
// 只创建供应商 multipart 会话，返回 uploadId（不再生成每片 URL）
String createMultipartUpload(String bucket, String object, String contentType);

// 按 uploadId 上传单片（流式，服务端内网 SigV4），返回 ETag
String uploadPart(String bucket, String object, String uploadId,
        int partNumber, InputStream data, long size);

// 流式单对象上传（单分片场景），返回 ETag
String putObject(String bucket, String object, InputStream data,
        long size, String contentType);
```

- 实现要点：MinIO 侧包装 `MinioAsyncClient.uploadPart`/`putObject`（stream + objectSize）；
  RustFS 侧等价实现；全程内网 Endpoint；
- **签名实现归属 io.minio 库**：SigV4 由 `MinioAsyncClient` 在每次发请求前内部自动计算
  （规范化请求 → HMAC 派生密钥 → `Authorization` 头），凭证在 client 构造时绑定（endpoint + accessKey/secretKey）；
  宿主与 sparkzxl-oss 代码不出现签名算法——现有 `MinioStreamUploader` 已在使用
  `uploadPartBytesAsync(...).etag()` 的同款链路，`uploadPart` 只是补一个 executor 包装方法。
- 发版：三包统一版本（快照先验），宿主升级后联调；
- **版本线（事实确认）**：宿主 `sparkzxl-dependencies.version = 2.0.1-SNAPSHOT`（BOM 管理 oss 版本），
  SDK 改造落在 **2.0.1-SNAPSHOT 线**（Java 8 现行线；3.0.1-SNAPSHOT 为 Boot3 线，不混用）；
- **前置依赖**：SDK 源码仓本地缺失（远端线索 gitee `sparkzxl` 组织），实施前 clone 定稿。

### 4.6 initialize 改造（宿主）

**形态路由落位**：不新造「OSS 代理层」——现有 `ManagedOssFileStorage`（`OssFileStorage` 端口实现）
即宿主内 OSS 门面；新增领域枚举与判定纯函数，在门面内按形态分支：

```java
OssUploadTransfer transfer = OssStoragePolicy.resolveUploadTransfer(row.getUploadTransfer(), row.getEndpoint());
if (transfer == OssUploadTransfer.RELAY) {
    uploadId = executor.createMultipartUpload(...);   // SDK 只拿会话
    urls     = buildRelayUrls(row, uploadId);         // 宿主 HMAC 造接片 URL
} else {
    urls     = executor.getPresignedObjectUploadUrl(...); // direct，现有逻辑不动
}
```

- `OssUploadTransferEnum`（auto/relay/direct）：`domain/model/oss`，与现有 `OssUploadModeEnum` 同包、注释互指（§4.10）；
- `resolveUploadTransfer(uploadTransfer, endpoint)` 判定纯函数：`domain`（与 `OssStoragePolicy.validate` 同款风格），
  内网特征规则可单测；
- 路由分支与 `uploadPart` 入口：`ManagedOssFileStorage`（既有门面），不新建组件、不动 `OssFileStorage` 端口接口；

- 多分片：保留供应商 multipart 会话创建（uploadId 持久化不变），**不再生成供应商预签名 URL**，
  改为生成每片接片 URL（§4.2/§4.3）；
- 单分片：不再调 `getPresignedObjectUploadUrl`，生成一个接片 URL（`part=1`）；
- **单片大小前置校验（定案）**：`initialize` 增加「多分片且单片 < 5MB（末片除外）→ 拒绝」的显式校验，
  把 S3 约束前置到 init 报错（避免到 MinIO 侧才失败）；
- `OssUploadTicket.urls` 结构不变（仍是字符串列表），前端无感知；
- URL 形态：默认相对路径 `/bff/admin/file_chunk/multipart/part?...`（浏览器按页面源同源解析，
  生产即 `oauth-admin.zjnjzx.com`，无需任何 host 配置）；预留独立配置
  `spark.iam.oss.upload-relay.base` 仅在「脱离页面源消费」时覆盖为绝对地址；
  **不复用 `spark.iam.deployment.browser-origin`**（其职责是 OAuth redirect 准入 / Cookie 安全 / 部署契约校验的
  「来源校验契约」，与 URL 构造解耦；K8s 内网部署下它可能是内部地址，拼入会出错）。

**短期访问地址（`fileUrl`）切换**：

- 原链路：`getObjectUrl` 生成短期签名 URL 存入 `fileUrl`，浏览器直连 MinIO；
- 新链路（生成方式）：登记上传记录时**由宿主拼接相对路径**
  `/bff/admin/platform/attachments/download?id={id}`（与接片 URL 同口径，SDK 不再参与 fileUrl 生成）；
  浏览器经服务端下载接口取回，服务端调 SDK `getObject` 流式转发（内网 SigV4，支持 Range）；
- **`fileUrlExpiresAt` 语义（定案 Q9）**：保留写入（62 分钟策略）**仅展示**，下载接口鉴权不读它——
  鉴权以登录态 + 附件归属为准（`OssAttachmentAccessController.download` 既有链路），URL 本身不过期；
- 全局切换：与上传传输方式无关——公网 Endpoint（direct 传输方式）同样统一走服务端下载接口（前端零改动、鉴权统一、不暴露 MinIO）；
- **历史数据（定案）**：不迁移——`fileUrl` 本为短期地址（62 分钟到期），历史旧签名 URL 自然过期，
  新记录走新格式。

**访问域名（`domain` 字段）定位**：

- 中转方案下上传/下载全部走服务端内网闭环，`domain` 不再参与任何签名；
- 生产 `https://tzhy-gccg.zjnjzx.com/oss` 的 Nginx 前缀转发对数据面不再必需（保留给将来「外部直链分享」扩展）；
- `domain` 字段保留兼容（历史配置不删、可留空），将来启用「域名签名直链」时再作为专项评估（届时同样受 `/oss` 前缀 S3 path 语义限制）。

### 4.7 上传传输方式（按存储配置维度，auto/relay/direct）

中转向导本质上是**OSS 上传传输方式**：`relay` = 服务端中转，`direct` = 浏览器直传，
`auto` = 按 Endpoint 可达性自动判定。

**传输方式是存储配置维度的属性，不是全局配置**——spark-iam-server 管理多个文件存储配置，
**多配置不同 Endpoint 并存是既成事实**（本地演练即有「业务附件默认存储」与「业务附件本地rustfs演练」
两个不同 Endpoint 配置并存，生产更多），传输方式随配置独立设置：

- **落点**：`sys_oss_storage_config` 增加 `upload_transfer` 列（`VARCHAR(16) NOT NULL DEFAULT 'auto'`，
  取值 `auto`/`relay`/`direct`；MySQL/PG 双方言建列与注释）；领域枚举 `OssUploadTransferEnum`；
- **管理页**：「新增/编辑存储配置」表单增加「上传传输方式」选择：自动判定（推荐，默认）/ 服务端中转 / 浏览器直传，
  「浏览器直传」选项标注**仅对公网 Endpoint 有效**；显式 direct 视为运维知情决策，不做运行时拦截；
- **发布链路**：`upload_transfer` 随发布快照带出（`DatabaseOssPublicationSnapshotBuilder` 的 item 增加
  `uploadTransfer`）——宿主上传初始化读的是发布快照，必须带出才能生效；
- **init 判定**：每次 `/multipart/init` 按**该配置**快照中的 `upload_transfer` 判定：
  - `auto`：按 Endpoint host 特征判定——私有/内网地址（RFC1918 `10./192.168./172.16-31.`、loopback `127.`、
    link-local `169.254.`）或内网域名后缀（`.svc.cluster.local`、`.internal`、`.local`）→ `relay`（接片 URL）；
    其余（公网域名/公网 IP）→ `direct`（供应商预签名 URL）；
  - `relay` / `direct`：显式强制，覆盖 auto 的启发式误判（例如公网 IP 但防火墙仅办公网可达）；
- **前端零感知**：两种传输方式返回的 `urls` 结构完全一致，仅 URL 内容不同，前端组件无需分支逻辑；
- **回退**：生产异常时编辑该存储配置切换传输方式 → 保存发布生效（走既有配置发布链路，与「传输方式是配置的一部分」语义一致）；
- 方式价值：同一套代码同时支撑内网部署（中转）与公网 Endpoint 部署（直传），多配置可混合传输方式。
- **实现落点（2026-12-13 收敛）**：传输方式差异收敛到 `infrastructure/oss/transfer/` 的策略实现
  （`OssUploadTransferGateway` 接口 + `DirectOssTransferGateway` / `RelayOssTransferGateway` +
  `OssTransferGateways` 解析器），门面不再保留 `if (relay)` 分支；判定唯一入口仍是领域纯函数
  `OssStoragePolicy.resolveUploadTransfer`，与初始化、续传、接片、访问地址签发共用同一判定。

### 4.7.1 访问地址语义（定案修订，取代 §4.6 的单一票据口径）

访问地址**按传输方式分支**，均由既有 `access-url` / 上传响应 / `@RefreshAttachmentUrls` 返回，
`OssAttachmentSpiConfiguration` 的 `AttachmentSigner` 只消费 `accessUrl` 结果、无需感知模式：

| 传输方式 | accessUrl 形态 | 有效期与校验 |
| --- | --- | --- |
| direct | 供应商短期签名直链（SDK `getObjectUrl`，浏览器直连公网 OSS） | 300s；供应商侧签名失效即拒绝 |
| relay | 服务端中继票据访问地址 `/api/bff/admin/platform/attachments/access?id=&expires=&sig=`（**绝对 URL**） | 300s；端点校验签名，过期/篡改返回 403 |

**访问地址与下载地址分离（2026-12-14 修正）**：
- 地址形态由传输方式决定：**直连**输出供应商签名直链（绝对，SDK 生成）；**中继**输出服务端
  票据访问地址，由 `RelayOssTransferGateway` 按部署契约 `spark.iam.deployment.browser-origin`
  拼成**绝对 URL**（未配置时保持相对）。控制层不做统一改写，避免侵入直连模式。
- 访问地址（accessUrl / merge 返回的 fileUrl / `@RefreshAttachmentUrls` 刷新目标）指向
  `/attachments/access`：内联语义、支持 Range，用于 `<img>`/预览；接片 URL 仍为相对路径
  （浏览器按页面源解析）。
- 下载地址为 `/attachments/download`（attachment 语义，浏览器触发保存；保留 `disposition=inline`
  兼容历史地址）；前端显式下载不变。
- 两者共用同一鉴权与流式转发链路：带票据校验签名与时效，**同样要求登录态与归属**，
  票据只提供短期时效与防篡改，不用于匿名分享或外链分发。

**URL 前缀口径（2026-12-14 最终定案）**：接片 URL 与附件访问地址由后端**直接写死**
`/api/bff/admin/**`（含部署侧 `/api` 前缀），与前端既有请求形态一致；部署侧反代
`location /api` 剥掉 `/api` 后到达后端 `/bff/admin/**`。这是对当前单一部署形态的简化取舍：
不引入前缀配置、不再要求前端额外提供 `/bff` 入口；若将来部署形态变化（前缀不再是 `/api`），
同步调整 `OssUploadRelayUrlBuilder` 与 `RelayOssTransferGateway` 的路径常量和前端反代即可。
反代侧要求：`/api` 必须剥前缀、关闭请求/响应缓冲、超时 ≥ 300s、body ≥ 200m。

### 4.8 性能评估

| 维度 | 浏览器直传（理论基线，本场景不可达） | 接片中转（流式） |
| --- | --- | --- |
| 客户端上行带宽 | 1× | **1×（不变）** |
| 延迟 | 一跳 | 两跳，多出的内网跳 <1ms，无感 |
| 服务器带宽 | 0 | **2×（进+出）**，主要代价 |
| 服务器内存 | 0 | 每连接固定缓冲 ~64KB，不随分片增长 |
| 服务器 CPU | 0 | 缓冲拷贝约 1~5%；NIO `transferTo` 可近 0 |
| 服务器磁盘 | 0 | 0（流式不落盘） |
| 服务器并发连接 | 0 | = 并发上传客户端数 |

量化参考：单客户端 10MB/s 上传 ≈ 服务器 CPU 1~3%、内存 ~128KB、带宽 20MB/s；
千兆服务器网卡约可承载 50 个 10MB/s 并发客户端。瓶颈在服务器网卡与并发规模，
上线前按实际并发上传数测算容量基线（§7 验收项）。

**容量护栏（定案）**：先测基线不加限流（现有会话 fencing 已限单会话并发，管理台上传并发天然低）；
P4 按实测回填基线，超预算再上「每主体/全局并发上限」。

### 4.9 安全设计

- 签名密钥仅存服务器配置，不出响应、不进日志、不进发布快照；
- `part` 号绑定签名，防止跨片串用；`expires` 防长期重放；
- 接片仍需会话存在 + UPLOADING 状态 + 主体归属，签名与状态双层校验；
- 复用现有上传会话 fencing/租约，多实例下接片不越权；
- 审计沿用现有上传记录登记（actor/tenant/大小/摘要），接片失败计入会话状态。

### 4.10 术语边界（定案）

- **`uploadMode`（现有，`OssUploadModeEnum`）**：分片方式——MULTIPART / 单段，由文件大小决定；
- **`uploadTransfer`（新增，`OssUploadTransferEnum`）**：上传传输方式——relay / direct / auto，由存储配置决定；
- 两者**正交**：任何传输方式下分片方式均按文件大小独立判定；枚举注释与文档互指，避免「上传模式/传输方式」混用。

## 5. 影响面清单

| 仓库 | 改动 |
| --- | --- |
| sparkzxl-oss SDK | executor 接口 +2 方法（minio/rustfs 实现），三包发版 |
| spark-iam-server | 接片接口（Controller/Service/ManagedOssFileStorage）；initialize 生成接片 URL；
  `OssUploadRelayTicketSigner`（密钥代码常量写死，不进 keyring）；
  `upload-relay.base` 配置（仅「脱离页面源消费」场景）；BFF/CSRF 豁免接片路径；
  `sys_oss_storage_config.upload_transfer` 列（MySQL/PG 双方言 DDL + 实体 + `OssUploadTransferEnum`）；
  发布快照带出 `uploadTransfer`；契约与流式测试 |
| spark-user-web | OSS 配置表单增加「上传传输方式」选择（组件库零改动，仅业务页面）；端到端验收 |
| 部署 | 无新增密钥/配置（密钥代码常量写死）；容量基线测算 |

## 6. 分阶段实施

- **P0 前置**：确认 SDK 源码仓与版本档；密钥配置落地；确认 BFF 对 PUT + CSRF 的实际拦截行为；
- **P1 SDK**：+`uploadPart`/`putObject`，快照发版，宿主升级依赖；
- **P2 宿主**：签名组件 → 接片接口 → initialize urls 生成 → 单测（签名过期/篡改、part 越界、流式、状态机）；
  auto 判定与管理页「上传传输方式」显式选项**同批发布**（定案 Q11：存量内网配置本不可用，修复性质无回退顾虑）；
- **P3 集成**：本地 RustFS 全链路演练（单分片/多分片/续传/秒传/中止/并发/超大分片）；
- **P4 上线**：生产跨 `/oss` 域名端到端验收 + 容量基线回填。

## 7. 验收清单

- [ ] init 返回的 urls 为服务端接片 URL（含签名），前端组件无需任何改动完成上传
- [ ] 上传传输方式：auto 按内网 Endpoint 自动走中转、公网 Endpoint 自动走直传；配置显式 relay/direct 生效且随发布快照带出
- [ ] `upload_transfer` DDL 在隔离 MySQL 与 PostgreSQL 双库执行通过、表/列注释完整（双方言）
- [ ] 接片字节校验：非末片 = chunkSize、末片 ≤ chunkSize，不符 400；多分片单片 <5MB 在 init 即拒绝
- [ ] 接片接口：签名过期/篡改/part 越界/会话不存在/状态冲突 各拒绝且错误码稳定
- [ ] 流式：单片 5MB 上传服务器内存峰值 ≤ 1MB（缓冲），磁盘零写入
- [ ] 多分片 100 片、单分片、断点续传（listParts 跳过已传片）、秒传（MD5 命中）、中止
- [ ] 多实例接片不越权（fencing/租约）；并发上传容量基线（服务器带宽/连接数）
- [ ] 生产端到端：互联网浏览器经 `https://tzhy-gccg.zjnjzx.com/oss` 域名完成上传与下载
- [ ] 下载链路回归（服务端中转不变）

## 8. 回退

- 上传传输方式按存储配置切换（`upload_transfer`：`auto`/`relay`/`direct`，§4.7）——生产异常时编辑该配置切 `direct`
  回退到既有直传行为（仅对公网 Endpoint 有效），保存发布生效，无需发版；
- 接片接口与直传 URL 生成逻辑长期并存（不同配置可走不同传输方式），不删除直传分支；
- 版本级回退仍可用：宿主与 SDK 一起回退，已上传会话按现有状态机失败恢复。

## 9. 待确认问题（评审前定案）

1. ~~SDK 版本档~~ **已定案**：2.0.1-SNAPSHOT 线（宿主 BOM `sparkzxl-dependencies.version=2.0.1-SNAPSHOT` 管理）；
   **SDK 源码仓本地缺失**：远端线索 gitee `sparkzxl` 组织，实施前 clone；
2. ~~接片 URL 的最终形态~~ **已定案**：相对路径 `/bff/admin/...`（前端生产域名
   `https://oauth-admin.zjnjzx.com/` 与 MinIO 域名分离，接片/下载全部走前端同源 `/bff` 路径，不受影响）；
3. ~~BFF 对 PUT 请求的 CSRF 拦截~~ **已定案**：BFF 路径白名单豁免 + 仍要求 BFF 会话，401/403 分离（§4.2）；
4. ~~上传签名密钥的存放~~ **已定案（Q12）**：代码常量写死，不新增配置、不进 keyring
   （keyring 每用途一把密钥、维护成本不接受），安全取舍见 §4.3；
5. 并发上传规模与服务器带宽基线（决定是否需要连接限流）；
6. ~~`fileUrl` 切换范围~~ **已定案（Q10）**：消费方 = spark-user-web 前端自身（同源），与前端同批发布，无第三方联调。

## 10. 实施记录（2026-12-13）

### 10.1 已实施内容

| 阶段 | 状态 | 证据 |
| --- | --- | --- |
| P0 前置（SDK 源码仓、密钥、CSRF 行为） | 完成 | SDK 2.0.1-SNAPSHOT 已 install；BFF 豁免已实测 |
| P1 SDK（uploadPart/putObject 流式） | 完成 | `OssExecutor` +3 default 方法，MinIO/RustFS 双实现 + 契约测试 |
| P2 宿主（签名/接片/初始化/管理页/DDL） | 完成 | `*Oss*` 206 测试；双方言 DDL `0014` |
| P3 集成（本地 RustFS 全链路） | 完成 | 验证报告 §3.3/§3.3A/§3.3B/§3.3C/§3.3D |
| P4 生产 E2E / PG 实跑 / 容量基线 | **待生产环境** | 见 §10.6 |

### 10.2 与设计稿的差异（最终口径）

1. **访问地址按传输方式分支**（取代设计稿“统一票据地址”）：direct → 供应商签名直链 300s；
   relay → 服务端中继票据地址（`expires`+`sig`+`disposition=inline`）300s；分支收敛在
   `FileOperateService.accessUrl()` 返回值内，SPI `AttachmentSigner` 不感知模式（§4.7.1）。
2. **短期有效性**：relay 票据带签名与过期时间，过期/篡改 403；`@RefreshAttachmentUrls` 走既有
   resolver → `accessUrl` 自动换新票。移除了“非过期的同源相对路径”旧口径。
3. **未新增 `/attachments/view` 端点**：复用既有 `/attachments/download` 的 `disposition` 参数
   （默认 attachment 保持下载语义）。
4. **传输策略抽离**：门面内 `if (relay)` 分支收敛为 `DirectOssTransferGateway` /
   `RelayOssTransferGateway`（§4.7/§4.1）。
5. **接片接口使用 `UploadPartDTO` 接参**：`@ModelAttribute` 绑定查询串，URL 契约不变；
   必填缺失返回 400 `PART_REQUEST_INVALID`。
6. **BFF 流式代理池化连接**：接片/访问出站由 JDK `HttpURLConnection` 改为池化 Apache HttpClient
   （maxTotal 200 / perRoute 100，读取 120s），消除每请求建连；本地回环实测无显著低延迟收益，
   价值在高并发连接管理（如实记录）。
7. **性能实测**（7.19MB/2 片，本地回环，热态）：init ~27ms、分片 PUT ~189ms、merge ~199ms、
   访问下载 ~38ms；relay 与 direct 差距毫秒级（≤10%），差异来源为网络两跳与服务端带宽/线程占用。

### 10.3 演练结果（2026-12-13 复测）

| 场景 | 结果 |
| --- | --- |
| relay 多分片 init → 2×PUT → merge → access-url → 下载 | 全 200；ETag 真实；下载字节一致 |
| relay 续传（同 uploadId 再 init） | 200，同会话、重签 2 条接片 URL（不重建供应商会话） |
| relay 中止（UPLOADING） | 200 |
| direct 多分片（预签名直连）init → 2×PUT → merge → 直链访问 | 全 200；fileUrl/access-url 均为签名直链；直链访问 200（7,191,766 字节） |
| 缺参数接片（缺 expires） | 400 `PART_REQUEST_INVALID` |
| 篡改/过期票据 | 403（验证报告 §3.3B） |

### 10.4 关键实现位置

- 策略：`infrastructure/oss/transfer/`（接口 + 两实现 + 解析器 + 3 上下文）；
- 门面：`ManagedOssFileStorage`（initialize/renew/uploadPart/accessUrl 委托策略）；
- 接片：`FileChunkController`（`UploadPartDTO`）+ `FileChunkServiceImpl` + `OssPartRelayPort`；
- 访问：`OssAttachmentAccessController`（download + disposition）、`OssAttachmentAccessTicketSigner`；
- 前端：仅新增「上传传输方式」表单项（其余零改动）。

### 10.5 图表

- 三张交互式图（HTML + 同名 SVG）：流程图 `docs/diagrams/process/oss-upload-dual-part-proxy-workflow/`、时序图 `docs/diagrams/process/oss-upload-transfer-sequence-20261213/`、分层图 `docs/diagrams/process/oss-upload-transfer-strategy-20261213/`；
- 设计稿双泳道/时序图保留为历史参考（接片 URL、签名、流式路径未变）。

### 10.6 剩余门槛（P4）

- 生产跨域 E2E：互联网浏览器经 `https://tzhy-gccg.zjnjzx.com/oss` 完成 relay 上传/下载、direct 直传回归；
- 隔离 PostgreSQL 实跑 `0014` DDL 并校验注释；
- 容量基线：并发上传数 → 服务器带宽/内存/连接数实测回填 §4.8，超预算再上并发限流。


### 10.7 发版后修复（2026-12-14，dev 已发版 2026-12-15）

| 问题 | 修复 | 提交 |
| --- | --- | --- |
| 接片 PUT 405（dev nginx） | 接片/访问地址写死 `/api/bff/**`；前端只保留 `location /api`（剥前缀 + 流式），删 `/bff` 入口与 vite `/bff` 代理；nginx 模板注释收敛为运维要点 | iam `3a485fb`、`cf47b0c` |
| merge fileUrl 非可访问地址 | 访问地址改 `/attachments/access`（与 `/download` 分离）；中继策略按 `DeploymentContract.browserOrigin()` 拼绝对 URL（直连不动） | iam `ccb656d`、`a0ba493`、`529e7c2`、`1565233` |
| 已上传文件列表「未配置附件访问」 | spark-user-web 接入 `resolveFileAccess`（预览 access-url、下载登录态端点并绝对化），注入 ChunkUpload 包装器与 EditForm `chunkUpload` 字段 | web `358d618` |

回归证据见验证报告 §3.9；`*Oss*` 全量测试与 `vue-tsc` 通过，真实浏览器 UI 上传 → 列表 → 预览 → 下载闭环通过。
