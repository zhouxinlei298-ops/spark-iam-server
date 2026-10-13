# OSS凭据数据库存储切换

页面输入的服务账号凭据由 OSS_CREDENTIAL_SEALING 密钥环加密后存入 sys_oss_sealed_credential。配置及发布快照只保留 sealed:<id>。密文内绑定完整引用，拒绝跨引用替换。

部署前执行对应数据库的 0051-oss-sealed-credential 脚本。密钥材料继续使用 bootstrap-crypto.yml 的 env 或 file 引用；所有 Center 实例使用相同用途、keyId、版本和材料，并访问同一数据库。数据库密文和配置同时备份，密钥独立受控备份。凭据更新产生新引用，旧密文保留供历史快照使用，禁止自动删除。

sealed-secret-directory 已退役，无需共享文件卷。本地配置也已移除 secret-files.LOCAL_TEST；本地及正式环境均通过页面录入凭据。既有 file:LOCAL_TEST 配置需重新录入凭据并发布为 sealed 引用。

现有文件型 sealed 引用不会自动读取或迁移；当前为本地调试阶段，需重新提交页面凭据并重新发布配置。本次未执行数据库迁移或删除本地文件。

外部消费服务边界：当前数据库解析器属于 Center。仅向其他服务发布 sealed 引用不足以访问凭据；外部服务仍需独立受控的凭据分发/获取契约，不能默认共享 Center 数据库或其密钥。本次不把外部服务宣称为已完成集群验收。

## 2026-10-08 本地验收进度

新增 OssSealedCredentialPersistenceTest，使用隔离H2数据库、真实MyBatis-Plus SqlSessionFactory及现有Mapper XML，通过Spring事务代理验证：无事务调用拒绝、提交后独立实例读取、密文不含测试明文、Entity时间映射、主动回滚及配置保存异常回滚。业务SQL均走Mapper，不使用JdbcTemplate。H2验证不代替部署MySQL/Kingbase验收。

相关密文、配置、快照、上传和事务回归共56个测试通过。已启动本地服务的数据库健康为UP；OSS运行时effectiveVersion为0、OUT_OF_SERVICE。管理员会话可访问文件存储配置页面，当前列表为空；真实保存、发布及上传下载等待录入本地OSS验收配置。尚未重启服务或验证双实例。

### 2026-10-08 后续本地验收（以此节更新前述阶段状态）

- 管理员租户页面实际显示“本地 RustFS 业务附件”，clientId 为 `oss-444a4991f0a841628999fdd7f58d9c85`，用途 BUSINESS_ATTACHMENT，配置 revision=2，bucket=`user-sys`，允许新写及读取，格式白名单为 doc/docx/jpeg/jpg/pdf/png/xls/xlsx。页面未显示密钥。
- 桶检查弹窗重新核实 revision=2、最近任务 VERIFY_BUCKET=SUCCEEDED、桶存在、私有访问已验证、原因码无。页面同时明确账号供应商管理API尚未集成，不能据此宣称账号最小权限验收通过。不含凭据的临时截图证据为 `/tmp/oss-local-bucket-revision2-20261008.png`。
- 准确确认原3000端口Vite进程及其项目目录后，仅替换该前端进程；现通过 `pnpm dev:link --host 127.0.0.1` 启动。启动脚本将 VITE_LINK_COMPONENTS 指向相邻 `sparkzxl-component-library`；Vite transform 日志实际包含其 `packages/ui-components/src/components/MultipartUpload/index.vue`、`ChunkUpload/index.vue`、`FileUpload/index.vue` 及 `src/utils/upload-model.ts`。未发布组件包。
- `pnpm type-check:link` 通过；这属于源码链接静态检查，不代表上传成功。
- 配置分发目标列表为空，新增目标的消费服务下拉实际为空。源码 `OssManagementEnvironmentAdapter.dictionaryServiceCodes()` 将数据库服务目录与部署白名单取交集；缺省白名单仅为 `deployment-default`，与内置 `apollo-user-center` 服务编码不一致。
- 用户进一步明确消费服务应直接读取数据字典。已将消费服务选项及目标保存校验统一使用 `oss_service_code`，移除部署服务白名单属性和缺省 `deployment-default` 过滤，并撤回临时 `bootstrap-local.yml` 白名单。命名空间、Group、租户目录及其他发布校验继续保留。需要用户在IDE重启后端后验证字典选项生效；未自行停止后端。
- 当前尚未保存分发目标或用途绑定，也未发布快照。effectiveVersion 未在本轮重新核实。普通上传、MultipartUpload/ChunkUpload、稳定引用保存与重新加载、预览、下载内容一致性及拒绝路径均待后端重启后执行。此前56项回归和Mapper测试证据属于前一阶段，本轮未重跑，不宣称真实MySQL/Kingbase、集群或正式环境验收通过。

消费服务字典改造回归：使用 JDK8 执行 `mvn -pl authorization-server -am -Dtest=OssManagementEnvironmentAdapterTest -Dsurefire.failIfNoSpecifiedTests=false test`，4项测试通过，BUILD SUCCESS；日志 `/tmp/oss-service-dictionary-test.log`。涵盖无部署服务白名单的字典选项、字典外服务拒绝及注册租户校验。后端尚未重启，页面生效与实际发布仍待验证。

### 2026-10-08 重启后的页面绑定与真实上传验收

- 用户已在 IDE 重启本地 Center。`apollo-user-center` 服务下拉直接来自 `oss_service_code` 数据字典；本地分发目标、`apollo-user-center` + `master` + `BUSINESS_ATTACHMENT` 用途绑定已通过页面创建，发布任务确认 PUBLISHED。Nacos 快照与数据库 publication version 均为 4。
- 重启后健康端点显示整体 UP；`apolloOssRuntimeHealth` 为 UP，`effectiveVersion=4`，快照 SHA-256 前缀 `d8b3345e`，与页面确认的发布版本一致。
- 前端本地链接静态检查 `pnpm type-check:link` 在最终验收代码状态下通过。临时验收页使用 `SpFileUpload` 与 `SpChunkUpload`，普通上传成功返回稳定引用 `attachment:2108168670932013056`；短期地址下载 70 字节，SHA-256 为 `c414cd0e204de974f73753c7e28d7638e7b3691bb8b1a2bab6b25bb7fed7ce77`，与源 PNG 一致。
- 分片上传页面显示 init/分片/merge 完成，6.00 MB 进度到 100%，返回稳定引用 `attachment:2108168847369605120`；短期地址下载 6,292,015 字节，SHA-256 为 `0c9a86ff27f02c2bd4c96c945bd7f5b9813762e512d8f2e18c9afb89f2757893`，与源 PDF 一致。
- 拒绝路径：通过同一已登录浏览器提交 TXT，服务端返回“格式不允许”，稳定引用保持待上传；通过 Vite BFF 路径发起无 Cookie 凭证请求返回 401。直接请求 Center 8701 管理接口的无会话请求返回 403。未记录或展示密钥、Token 或短期地址。
- 浏览器边界说明：Codex 内置浏览器不暴露原生文件选择面板，本地验收通过页面把静态 URL 示例交给真实浏览器页签中的上传组件；HTTP 上传、BFF 会话、服务端解析和下载校验均为真实浏览器请求。该原生选择器交互仍未验收。
- 临时 `/platform/oss-acceptance` 页面、跳转按钮和示例静态资源仅用于本轮验收，验收后移除；保留 Center 的字典改造和既有工作区改动。本次不宣称 MySQL/Kingbase 发布验收、多实例并发、集群、正式发布或目标环境验收已完成。
- 临时前端资源移除并重启 Vite 后，`pnpm type-check:link` 再次通过；使用 JDK8 重跑 `OssManagementEnvironmentAdapterTest`，4项测试通过，BUILD SUCCESS。浏览器已回到文件存储配置页，页面上无临时验收入口。
