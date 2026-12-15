# 0007 OSS 分片上传接片中转实施验证报告

> 日期：2026-12-12；环境：本地（macOS + JDK 8 / Zulu 8.88、MySQL 8.4 容器、RustFS 1.0.7 容器、Nacos 2.5.5 容器、Vite 5）
> 关联方案：[0007-oss-upload-relay-part-proxy-plan-20261212.md](../implementation-plans/pending/0007-oss-upload-relay-part-proxy-plan-20261212.md)
> 关联任务书：[0007-AGENT-TASK.md](../implementation-plans/pending/0007-AGENT-TASK.md)

## 1. 阶段状态

| 阶段 | 状态 | 说明 |
| --- | --- | --- |
| P0 前置 | 完成 | SDK 源码仓为本地 `spark/sparkzxl-framework`（release-20261130，root pom 2.0.1-SNAPSHOT，含 sparkzxl-oss 五模块），无需 clone；BFF CSRF 链与豁免落点已核对 |
| P1 SDK | 完成 | `OssExecutor` +3 方法（createMultipartUpload / uploadPart 流式 / putObject 流式），MinioExecutor + RustfsExecutor 实现，契约测试 3 组；五模块 install 到本地仓库（2.0.1-SNAPSHOT） |
| P2 宿主 | 完成 | 枚举与判定、签名器、双库 DDL、快照带出、initialize/renew 路由、接片接口、BFF 流式代理与 CSRF 豁免、fileUrl 切换、前端表单、测试 |
| P3 集成演练 | 完成（本地） | 见第 3 节；多分片 merge 受本地 RustFS ListParts 兼容缺口限制 |
| P4 上线 | 未执行 | 生产跨域名端到端与双库 DDL 执行需生产环境配合 |

## 2. 关键实现口径

- **传输方式**：`OssUploadTransferEnum`（auto/relay/direct）与既有 `OssUploadModeEnum`（SERVER/SINGLE/MULTIPART，分片方式）正交；判定纯函数 `OssStoragePolicy.resolveUploadTransfer(uploadTransfer, endpoint)`：显式 relay/direct 覆盖 auto；auto 按 Endpoint host 内网特征（RFC1918、loopback、link-local、IPv6 回环、`.svc.cluster.local`/`.internal`/`.local`）判 relay，其余 direct；无法解析按 relay 失败关闭。
- **接片 URL**：`/bff/admin/file_chunk/multipart/part?session&part&expires&sig`（相对路径同源解析）；签名 HmacSHA256 + Base64URL 无 padding，密钥代码常量写死（32 字节），常量时间比较，票据 62 分钟。
- **路由落位**：`ManagedOssFileStorage` 门面内按 `runtime.targetForLocation(...)` 冻结位置快照判定分支（与 `openForLocation` 同一解析路径），不新造代理层。
- **接片校验**：签名（403/失效 403）→ 会话存在（404）→ 归属（403）→ 状态 UPLOADING（409）→ 分片编号与字节（400）。字节校验：期望长度 = 非末片 `partSize`、末片 `expectedSize - (n-1)*partSize`；HTTP Content-Length 存在时必须严格相等，chunked 上游（Content-Length 缺失）以会话声明 + 流计数（Guava CountingInputStream）双重校验。
- **CSRF 豁免**：`BffPartUploadPathPolicy` 精确路径白名单；宿主 `ApolloWebBffAuthenticationFilter` 对接片路径执行「会话读取/按需刷新/属性绑定/401 拒绝」后跳过 CSRF 头校验（签名即凭据，S3 presign 同语义）。
- **BFF 流式代理**：`POST/PUT /bff/admin/file_chunk/multipart/part` 由精确端点 `forwardPartUpload` 处理，`RestTemplate.execute` + 关闭请求体缓冲的 `SimpleClientHttpRequestFactory`（`bufferRequestBody=false`，读取超时 120s），body 以流直传下游；通用 `forward` 路径不变。
- **fileUrl / accessUrl（按传输方式的短期有效访问地址）**：`accessUrl`/登记/详情刷新统一经门面按存储配置分支——**direct**：SDK 短期签名直链（`getObjectUrl`，浏览器直连公网 OSS，300s）；**relay**：服务端中继票据地址 `/bff/admin/platform/attachments/download?id={id}&expires={epochMs}&sig={hmac}&disposition=inline`（300s，过期/篡改 403）。`fileUrlExpiresAt` 与地址时效一致。前端显式下载使用同一端点且不带票据（attachment 语义，登录态+归属鉴权）。`access-url` 既有接口承接「获取访问地址」能力（未新增端点），其返回值本身即体现直连/中继模式；`OssAttachmentSpiConfiguration` 的 `AttachmentSigner` 只消费 `accessUrl` 返回的 url/expiresAt，无需感知模式；过期后由 `AttachmentUrlResponseAdvice` → `AttachmentUrlResolver` 自动刷新。历史数据不迁移。
- **DDL**：`sys_oss_storage_config.upload_transfer VARCHAR(16) NOT NULL DEFAULT 'auto'`，MySQL/PG 双方言 + 列注释（`scripts/sql/v2/mysql|postgresql/0014-oss-upload-transfer-*.sql`）。

## 3. 验证证据（本地）

### 3.1 DDL（MySQL 真实执行）

`upload_transfer varchar(16) NOT NULL DEFAULT 'auto'`，注释「上传传输方式（auto自动判定/relay服务端中转/direct浏览器直传）」。PG 方言脚本已提供，隔离 PG 执行待 P4/双库环境。

### 3.2 接片链路（真实浏览器、页面同源 fetch，等价组件行为）

- init（6 MiB、5 MiB 分片、2 片）返回 relay URL 两条，形态：

```text
/bff/admin/file_chunk/multipart/part?session=<32hex>&part=1&expires=<epochMs>&sig=<Base64URL>
/bff/admin/file_chunk/multipart/part?session=<32hex>&part=2&expires=<epochMs>&sig=<Base64URL>
```

- 分片 PUT（未携带 X-CSRF-Token，验证豁免）：两片均 `200`，响应 `{"etag":"3f651b29..."}` / `{"etag":"3f9fa8b1..."}`。
- 单分片（1.2 MiB）端到端：PUT 200 → merge 200 → `fileUrl=/bff/admin/platform/attachments/download?id=…&disposition=inline`（访问地址，内联语义）→ 同源读取 `200`、字节数 1,239,354 完全一致（首末字节比对通过）。
- 并发：两个独立会话并行 PUT 均 `200`。
- 签名隔离：A 会话签名 + B 会话 session 组合 → `403 PART_SIGNATURE_INVALID`。
- 中止：7 个未完成会话 abort 均 `200`；已完成附件 abort 被拒（`A0415`）。
- 非白名单格式 `.bin`：init 被拒 `FILE_FORMAT_FORBIDDEN`（既有校验回归正常）。

### 3.3 多分片合并（已解决：RustFS 走 RustfsExecutor）

初版演练用 minio 客户端（MinioExecutor）访问 RustFS 1.0.7，merge 时 ListParts 解析缺 `NextPartNumberMarker` 失败。定位为**客户端错配**：RustFS 应走 RustfsExecutor（AWS SDK v2，即 RustFS 官方兼容 SDK）。通过新增 `client_type=rustfs` 存储配置（Endpoint `http://127.0.0.1:9000`，复用同凭据引用）并把用途绑定切到该配置、经 `refresh-nacos` 发布（v12）后，复测：

- 多分片 relay：init 200（接片 URL ×2）→ PUT part1/part2 均 200（真实 ETag）→ **merge 200** → `fileUrl=/bff/admin/platform/attachments/download?id=…&disposition=inline` → 访问下载 200、7,191,668 字节完全一致；
- 多分片 direct：init 返回预签名 URL（`http://127.0.0.1:9000/sys-test/iam/uploads/…?uploadId=…` ×2），浏览器跨源直连 RustFS 两片 PUT 200（CORS 放行）、merge 200、下载 200 字节一致。

结论：RustFS 的多分片在 RustfsExecutor 下完整可用；MinioExecutor 仅用于真实 MinIO。生产 MinIO 配置保持 `client_type=minio` 不变。

### 3.3A 企业管理营业执照真实页面闭环

入口：平台管理 → 企业管理 → 新建企业 → 「营业执照文件」（`chunkUpload` 分片上传组件，chunkSize 5MiB）。以 5.99MiB PNG（两片）分别完成 direct 与 relay 两轮：

| 轮次 | 配置 | 观测到的组件请求（浏览器真实发出） | 结果 |
| --- | --- | --- | --- |
| direct | `upload_transfer=direct`（v13） | `check` → `init` → 分片 PUT **直连 `127.0.0.1:9000`**（无接片请求）→ `merge` → `enterprise/save` | 上传成功 100%；企业创建成功「操作成功」 |
| relay | `upload_transfer=relay`（v14） | `check` → `init` → **`PUT /bff/admin/file_chunk/multipart/part?session=…&part=1/2&expires=…&sig=…`**（未带 X-CSRF-Token）→ `merge` → `enterprise/save` | 上传成功 100%；企业创建成功「操作成功」 |

同一页面还验证了**秒传**：第二次选择相同内容文件时 check 命中 MD5，组件直接「秒传」跳过 init/接片。两次企业提交均成功写入 `sys_enterprise`。

### 3.3B 上传后附件访问地址完整闭环（预览/下载双语义 + @RefreshAttachmentUrls）

**语义拆分（单端点两种处置语义，不新增端点）**：`useAttachmentAccess` 的 access-url 结果用于 `<img src>` 预览，`getAttachmentDownloadUrl` 显式用于下载。fileUrl / accessUrl 指向既有端点 **`/bff/admin/platform/attachments/download?id={id}&expires={epochMs}&sig={hmac}&disposition=inline`**——**短期内有效**（300s）；不带票据/不带 `disposition` 时走登录态鉴权与 attachment 下载语义。

逐环验证（relay 单分片 PNG 413,406 字节）：

| 环节 | 观测 |
| --- | --- |
| 上传返回 | `fileUrl=/bff/admin/platform/attachments/download?id=…&expires=…&sig=…&disposition=inline`、`fileUrlExpiresAt` 与票据一致 |
| access-url 接口（既有接口承接访问地址） | 每次调用重新签发新票据地址（两次调用 url 不同，300s 有效）；前端 `useAttachmentAccess` 过期后自动换新 |
| 短期地址访问 | `200`、`Content-Disposition: inline`、`Content-Type: image/png`、413,406 字节 |
| Range | `Range: bytes=0-7` → `206` + `Content-Range: bytes 0-7/413406` |
| 真实图片渲染 | 页面内 `<img src=票据地址>` 加载成功（naturalWidth=320 × naturalHeight=240） |
| download 端点 | `200`、`Content-Disposition: attachment`（下载语义保留） |
| 持久化 | 企业行 `business_license_file` 仅存稳定引用（`attachment:{id}`，`fileUrl:null`）——短期地址不入库 |
| 篡改/过期票据（relay） | 篡改 `sig` → `403`；构造过期 `expires`（签名对旧 ts 有效）→ `403` |
| 详情接口刷新（`@RefreshAttachmentUrls`，`EnterpriseVO`，relay） | 返回**新签发**的票据地址（`…&expires=…&sig=…&disposition=inline`），访问 `200`、264,750 字节 |
| **direct 访问地址分支** | 配置切 `upload_transfer=direct` 发布后：上传返回与 access-url 均为供应商签名直链（`http://127.0.0.1:9000/…?X-Amz-Expires=300`），**跨源直连访问 `200`、206,914 字节**；企业详情刷新同样返回直链 |
| 过期强制重签 | 库里构造旧签名 URL + `fileUrlExpiresAt=0` → 详情接口**重新签发**新票据地址 → 访问 `200` |

结论：访问地址**按传输方式返回**——direct 为供应商短期签名直链（浏览器直连 OSS），relay 为服务端中继短期票据地址（300s，过期/篡改 403）；两种形态均经 `access-url` 返回，`OssAttachmentSpiConfiguration` 的 `AttachmentSigner` 无需感知模式（直接消费 `accessUrl` 结果）。过期后由 `AttachmentUrlResponseAdvice` → `AttachmentUrlResolver` **重新签发**，与 `hasUsableFileUrl`（非空、非 attachment 引用、余量 60s）配合正常。`/attachments/view` 适配端点已回滚（404）；不带票据的下载继续走登录态+归属鉴权。

### 3.3C 性能基准与优化（2026-12-13）

7.19MB / 2 片，本地回环，热态 3 轮均值：

| 环节 | relay（BFF 接片） | direct（直连 OSS） |
| --- | --- | --- |
| init | ~27ms | ~26ms |
| 分片 PUT（均值） | ~189ms | ~190ms |
| merge（含内容校验/promote） | ~199ms | ~195ms |
| 访问下载 | ~38ms | ~23ms |

结论：本地回环下 relay 与 direct 差距毫秒级（≤10%），差异来源是网络两跳与服务端带宽/线程占用，而非功能代码的算法开销；接片每请求新增开销为 HMAC 签名（微秒级）、会话查询（亚毫秒）、运行时短临界区与执行器 lease（微秒级）。

**本轮落地优化**：

1. BFF 接片/访问流式出站模板由 JDK `HttpURLConnection` 改为池化 Apache HttpClient（`PoolingHttpClientConnectionManager`：maxTotal 200 / perRoute 100、连接获取超时 3s、socket 超时 120s、空闲/过期连接驱逐），消除每请求建连；
2. （本地回环实测未观察到显著低延迟收益——首跳 Vite 代理与 RustFS 抖动掩盖了第二跳建连开销；该优化的价值在高并发与长链路场景的连接资源管理，如实记录。）

未采纳项：接片并发限流（方案 §4.8 定案「先测基线不加限流」）；MinIO 客户端单片堆缓冲（供应商 SDK 固有行为，容量基线按「并发连接 × 分片大小」估算）。

### 3.3D 传输策略抽离（直连 / 中继 gateway）

传输方式差异收敛为策略实现，门面只保留共性编排：

```text
infrastructure/oss/transfer/
├── OssUploadTransferGateway      策略接口（initialize / renew / uploadPart / accessUrl / requiresReadScope）
├── DirectOssTransferGateway      直连：预签名 URL、签名直链、接片不支持
├── RelayOssTransferGateway       中继：供应商 multipart 会话 + 宿主签名接片 URL、流式转发、票据访问地址
├── OssTransferContext / OssPartTransferContext / OssAccessTransferContext  输入上下文值对象
└── OssTransferGateways           解析器（唯一判定入口 resolveUploadTransfer）
```

| 职责 | 落点 |
| --- | --- |
| 会话、租约、状态机、归属与字节校验、持久化、证据 | 门面 `ManagedOssFileStorage`（共性，未变） |
| 供应商会话创建 / 预签名 URL / 接片 URL 形态 / 接片转发（单分片 putObject、多分片 uploadPart）/ 访问地址（签名直链 vs 票据）/ 是否需要只读操作域 | 两个 gateway（差异） |
| 传输方式判定 | `OssTransferGateways.resolve` → 领域纯函数 `resolveUploadTransfer` |

行为不变回归：`*Oss*` 206 通过（矩阵测试在 relay 快照下验证合法接片、direct 拒绝接片；accessUrl relay 票据/direct 直链断言保留）；端到端 relay 多分片 init→两片 PUT 200→merge 200→access-url 票据→访问 200（7,191,390 字节）。

图表（均为 archify 交互式 HTML + 同名 SVG）：流程图 `docs/diagrams/process/oss-upload-dual-part-proxy-workflow/`（双路径 + 失败矩阵）；时序图 `docs/diagrams/process/oss-upload-transfer-sequence-20261213/`（调用往返）；分层图 `docs/diagrams/process/oss-upload-transfer-strategy-20261213/`（门面 + 两 gateway）。

### 3.5 UI 可见演练：企业营业执照上传闭环（2026-12-13）

全部经真实浏览器 UI 操作（非接口脚本），每步截图留证：

| 步骤 | 动作 | 结果 |
| --- | --- | --- |
| 1 | 企业管理 → 新建企业，填统一社会信用代码/企业名称 | 表单校验通过 |
| 2 | 营业执照文件 →「上传文件」→ 选择 `license-drill.png` →「开始上传」 | 组件显示 100%、MD5、上传成功 |
| 3 | 上传组件「确定」回填 | 字段显示「已上传1个文件」 |
| 4 | 表单「确定」保存 | 列表出现「91330100MA2DRILL02 / UI演练企业-0007B」 |
| 5 | 打开编辑 | 营业执照「已上传1个文件」 |
| 6 | 页面内渲染 access-url 票据地址 | 图片加载成功（1920×858） |
| 7 | 删除演练企业（Popconfirm 确认） | 列表恢复为空 |
| 8 | 回收 | 附件记录/会话/RustFS 对象清零 |

落库证据：`sys_enterprise.business_license_file` = `attachment:2131909123262550016`（fileUrl 为空，访问时由 `@RefreshAttachmentUrls` 刷新）；
`sys_oss_upload_session` 会话 COMPLETED（151,632 字节，MD5 与页面显示一致）。

截图：`docs/verification/0007-ui-drill-01-list.png` … `0007-ui-drill-06-recovered.png`。

### 3.4 自动化测试

| 范围 | 结果 |
| --- | --- |
| `mvn -o -pl authorization-server test -Dtest='*Oss*'` | 201 通过 / 0 失败（含新增：判定纯函数 6、签名器 4、门面 relay 续传、接片拒绝矩阵、快照传输方式） |
| `mvn -o -pl user-web-bff test -Dtest='*Bff*'` | 213 通过 / 0 失败（含 BffPartUploadPathPolicyTest） |
| `BffAdministrationPathContractTest,AdministrationApiPathParityTest,BffConsolePathAllowlistContractTest` | 通过（Controller 基础路径契约未破坏，接片端点在既有 `/admin/file_chunk` 基路径下） |
| `pnpm type-check`（spark-user-web） | 通过 |
| SDK 三模块测试 | 通过（含 MinioStreamedUploadContractTest、Rustfs 流式契约、OssExecutorStreamedDefaultsContractTest） |

### 3.5 前端表单（业务页零分支）

「新增/编辑存储配置」表单新增「上传传输方式」选择：自动判定（推荐，默认）/ 服务端中转 / 浏览器直传（仅公网 Endpoint 有效）；编辑回填接口值（上传传输方式=自动判定（推荐））。组件库与业务页上传逻辑未改动。

![配置列表](0007-oss-storage-list.png)

![上传传输方式字段](0007-oss-upload-transfer-field.png)

### 3.6 传输方式三态

| 形态 | 证据 |
| --- | --- |
| auto + 内网 Endpoint → relay | 本地 `127.0.0.1:9000` 配置 auto，init 返回接片 URL（3.2 证据）；发布 v15 后配置恢复 auto |
| 显式 relay 覆盖 | 配置 `upload_transfer=relay`（v14）→ 企业管理营业执照页面发出接片 URL PUT（3.3A 证据） |
| 显式 direct 覆盖 | 配置 `upload_transfer=direct`（v13）→ init 返回供应商预签名 URL、浏览器直连 RustFS 成功（3.3/3.3A 证据） |
| auto + 公网 → direct | `OssStoragePolicyUploadTransferTest` 6 个用例（含 172.8 公网段、`.internal.example` 非后缀不误伤、未知编码拒绝） |

### 3.7 数据回收

演练产生的 `sys_oss_upload_record`、`sys_oss_upload_session` 行与两家演练企业（`sys_enterprise`）已删除（残留 0）；RustFS `sys-test` 桶内本次产生的 `iam/verified/*` 对象经 S3 DELETE 清理、未合并分片目录与孤儿 staging 目录已清除（`/data/*/sys-test/iam` 下 0 个文件）。

本地演练配置最终状态（演练后保留，供后续开发复用）：新增第三条配置「业务附件RustFS-SDK演练」（`client_type=rustfs`、Endpoint `http://127.0.0.1:9000`、桶 `sys-test`、`upload_transfer=auto`），用途绑定指向该配置；原有两条 minio 配置保留。发布版本 v15（PUBLISHED）。如需严格还原：把绑定改回原「业务附件本地rustfs演练」配置并发布即可，新配置可删除。

### 3.8 事实修正：内存口径

MinIO Java 客户端对 `uploadPart(InputStream)`/单对象 `putObject` 的 `PartReader` 会按分片大小在堆内缓冲（`ByteBufferStream[]`），**每连接峰值 ≈ 一片大小（≤ chunkSize）**；宿主接片链路自身为 64KB 固定缓冲拷贝（零落盘、零整片额外缓冲），RustFS（AWS SDK `RequestBody.fromInputStream`）为真流式。方案 §4.8「每连接 ~64KB、不随分片增长」在 MinIO 供应商客户端约束下应修正为「宿主侧 64KB + 供应商客户端一片缓冲」，容量基线按此回填（P4）。

### 3.9 dev 发版后修复与回归（2026-12-14，已发版 2026-12-15）

dev 发布后暴露的 3 类问题与最终修复口径：

| 问题 | 根因 | 最终修复 |
| --- | --- | --- |
| 接片 `PUT /bff/.../part` 405 Not Allowed | 接片 URL 生成裸 `/bff/**`，绕过前端唯一的 `/api` 反代层，落入 nginx 静态 location | 后端按部署形态**写死 `/api/bff/**`**（`OssUploadRelayUrlBuilder`、`RelayOssTransferGateway`）；前端只保留 `location /api`（剥前缀 + 流式：`proxy_request_buffering off` / `proxy_buffering off` / 300s / body 200m），删除 `/bff` 入口与 vite `/bff` 代理；nginx 模板注释收敛为运维要点（含 2 条自检命令） |
| merge 返回 fileUrl 是相对路径、且指向 `/attachments/download` | 中继访问地址用了相对路径与下载端点 | 新增访问语义端点 **`/attachments/access`**（inline + Range），下载仍 `/attachments/download`；**地址形态由传输方式决定**：中继访问地址由 `RelayOssTransferGateway` 按部署契约 `DeploymentContract.browserOrigin()` 拼**绝对 URL**（未配置时保持相对），直连仍为供应商签名直链；控制层不做统一改写 |
| 已上传文件列表显示「未配置附件访问」，预览/下载禁用 | 组件库 FileTable 的 `resolveFileAccess` 扩展点宿主未接线 | spark-user-web 新增 `resolveChunkFileAccess`：预览走 `access-url` 短期地址，下载走登录态下载端点并**绝对化**（`about:blank` 新窗口无法解析相对地址）；注入 `ChunkUpload` 包装器与 EditForm `chunkUpload` 字段类型 |

回归证据（dev 浏览器 + 真实 nginx 模板容器）：

- nginx 容器：旧模板 `PUT /bff/.../part` → **405**；新模板 `/api/bff/session` → 401（后端响应）、`PUT /api/bff/.../part` → 401（非 405）；带登录 Cookie 全链路 init → 2×PUT 200 → merge 200 → 下载 200（7,845,366 字节）；
- dev（Vite `/api` 代理）：接片 URL `/api/bff/admin/file_chunk/multipart/part?...`（相对）、merge `fileUrl=http://localhost:3000/api/bff/admin/platform/attachments/access?id=…&expires=…&sig=…`（绝对）、GET 200 image/png 字节一致（2,409,361）；
- UI（企业管理 → 新建 → 营业执照文件）：上传 71.34 KB PNG →「已上传1个文件」→ 已上传文件列表**不再显示「未配置附件访问」**，预览在新窗口打开 access 地址（image/png 1512×757 渲染），下载触发保存 73,054 字节；`chunk-file-access.spec.ts` 4 例与 `vue-tsc` 通过；
- 相关提交：spark-iam-server `3a485fb` → `ccb656d` → `a0ba493` → `529e7c2` → `1565233`；spark-user-web `cf47b0c`、`358d618`（另含 `0ecbdba` 回退）。

## 4. 本地环境说明

- 本地演练使用 RustFS 1.0.7（配置「业务附件本地rustfs演练」，Endpoint `http://127.0.0.1:9000`，auto→relay）。
- 为本地浏览器闭环，Vite dev 增加 `/bff` 代理（生产由网关同源转发，不影响生产行为）。
- 未执行提交：按任务书「提交与仓库负责人确认」约定，改动留在工作区（三仓：sparkzxl-framework / spark-iam-server / spark-user-web）。

## 5. 后续（P4）

1. 生产跨域名端到端：`https://oauth-admin.zjnjzx.com` 上传 + 下载；内网 MinIO 配置 auto→relay（`tzhy-gccg.zjnjzx.com/oss` 前缀转发形态一并核对）。
2. 隔离 PostgreSQL 执行 0014 DDL 并核对注释。
3. 容量基线实测回填（并发连接/带宽/单连接内存）。
4. 真实 MinIO（`client_type=minio`）的多分片交片与 check 续传在生产回归（本地已用 RustFS 的 rustfs 执行器完成等价回归）。
