# Path 改造实施计划（/admin /me /internal/api/v1 /bff）

- 版本：v1（2026-11-05）
- 状态：**已实施（2026-11-05）**——Phase 0–3 随 U1/U3/U4/U5 落地（SDK 硬切、`/me` 双前缀→U5 删别名、BFF allowlist 收窄）；Phase 4 文档随各单元同批完成；真机回归与旧路径流量观测待运维（见 tracker U5 偏差）。原 pending/0012，2026-11-15 移回主目录重编号为 059
- 关联：`058-security-remediation-plan-20261105.md`（原 0011）A-23（SDK 路径）、A-24（自服务 `/me`）、A-25（BFF 收窄）；A-01（console 授权）为后续独立项
- 基线：spark-iam-server `2f6a05e`；spark-user-web `2c39bef`

---

## 1. 目标与范围

### 目标

```text
/admin/**            console 管理面（纯管理，不含 SDK/自服务）
/me/**               登录用户自服务
/internal/api/v1/**  HTTP 管理 SDK 契约
/internal/** 其余     服务 token 端点（不属本计划，保持不动）
/bff/admin/**        console 的浏览器代理
/bff/me/**           自服务的浏览器代理（新增）
```

### 范围

- A-23：`/admin/api/v1/**`（8 个 Controller + SDK 客户端常量）→ `/internal/api/v1/**`
- A-24：`/admin/personal/**`（9 个 Controller）→ `/me/**`；BFF 新增 `/bff/me/**`
- A-25：`/bff/admin/**` 收窄为 console allowlist（SDK/自服务路径 404）
- 相关路由基线、BFF 契约测试、前端 API 路径、文档

### 不在范围

- A-01 的 console resource + `userType=master` 授权判定（本计划完成后单独实施；过渡期旧路径保留现状）
- A-02 四个 legacy 前缀退役
- 多租户管理员 / 租户用户角色列表（已裁决不开放）
- `administration-client-dubbo`（不走 HTTP，不变）

---

## 2. 目标前缀与调用方

| 前缀 | 调用方 | 认证 | 本计划是否改 |
|---|---|---|---|
| `/admin/**`（console） | `/bff/admin/**`、运维脚本 | Bearer + console resource + `userType=master`（A-01 后） | 只删除 SDK/自服务子树 |
| `/me/**` | `/bff/me/**`、个人中心 | Bearer + 身份租户；不检查 userType | 新增 |
| `/internal/api/v1/**` | HTTP 管理 SDK 消费方 | Bearer + 身份租户 + sdk resource；不检查 userType | 新增 |
| `/internal/**` 其余 | BFF/网关 | 服务 token | 不变 |
| `/bff/admin/**` | `spark-user-web` | Cookie + CSRF | 收窄为 console allowlist |
| `/bff/me/**` | `spark-user-web` 个人设置 | Cookie + CSRF | 新增 |

---

## 3. 文件级变更清单

### 3.1 spark-iam-server：SDK 路径（A-23）

| 文件 | 当前 | 改后 | 备注 |
|---|---|---|---|
| `integrations/administration-client-http/.../internal/AdministrationPaths.java` | `ROOT = "/admin/api/v1"` | `ROOT = "/internal/api/v1"` | 所有 SDK 路径常量自动跟随 |
| `.../principal/interfaces/http/UserAdministrationOperationsHttpController.java` | `@RequestMapping("/admin/api/v1")` | `/internal/api/v1` | |
| `.../OrganizationAdministrationOperationsHttpController.java` | 同上 | 同上 | |
| `.../OrganizationGroupAdministrationOperationsHttpController.java` | 同上 | 同上 | |
| `.../StationAdministrationOperationsHttpController.java` | 同上 | 同上 | |
| `.../RoleAdministrationOperationsHttpController.java` | 同上 | 同上 | |
| `.../RoleAuthorityAdministrationOperationsHttpController.java` | 同上 | 同上 | |
| `.../MenuAdministrationOperationsHttpController.java` | 同上 | 同上 | |
| `.../platform/interfaces/http/PlatformAdministrationOperationsHttpController.java` | 同上 | 同上 | |

新增 SDK 边界：

| 文件 | 内容 |
|---|---|
| `.../administration/shared/infrastructure/security/IamSdkBearerInterceptor.java`（新增） | 仅匹配 `/internal/api/v1/**`：Bearer + `findByToken(ACCESS_TOKEN)` + active；拒绝 client_credentials；身份/租户必需；用身份租户绑定 `OauthContext`；**不检查 userType**；校验 sdk resource/scope（目标态必填；迁移期可用 `spark-iam.sdk.enforce-resource=false` 观察模式，上线后关闭）；审计 |
| `.../bootstrap/config/SdkApiBoundaryProperties.java`（新增） | `spark-iam.sdk.resource`、`spark-iam.sdk.enabled`、read/write scope |
| `.../bootstrap/config/SpringWebConfiguration.java` | 注册 `IamSdkBearerInterceptor` 到 `/internal/api/v1/**`（order -100） |

### 3.2 spark-iam-server：自服务路径（A-24）

| 文件 | 当前 | 改后 |
|---|---|---|
| `.../principal/interfaces/PersonalIdentityController.java` | `/admin/personal` | `/me` |
| `.../principal/interfaces/UserSettingController.java` | `/admin/personal` | `/me` |
| `.../principal/interfaces/SelfPasswordChangeController.java` | `/admin/personal/password` | `/me/password` |
| `.../principal/interfaces/SelfContactChangeController.java` | `/admin/personal/contact` | `/me/contact` |
| `.../principal/interfaces/SelfAvatarController.java` | `/admin/personal/avatar` | `/me/avatar` |
| `.../platform/interfaces/MyLoginLogController.java` | `/admin/personal/login-logs` | `/me/login-logs` |
| `.../principal/interfaces/MySocialBindingController.java` | `/admin/personal/social-bindings` | `/me/social-bindings` |
| `.../iam/authorization/interfaces/PasskeyManagementController.java` | `/admin/personal/passkeys` | `/me/passkeys` |
| `.../iam/authorization/interfaces/VerificationCredentialController.java` | `/admin/personal/verification-credentials` | `/me/verification-credentials` |
| `shared-kernel/.../security/SelfServiceTenantPolicy.java` | 基路径 `/admin/personal` | `/me` |
| `.../administration/shared/infrastructure/security/IamAdminBearerInterceptor.java` | 含 `SelfServiceTenantPolicy` 分支 | 删除该分支（`/admin/**` 纯管理） |
| `.../administration/shared/infrastructure/security/IamSelfServiceInterceptor.java`（新增） | - | 仅匹配 `/me/**`：Bearer + active；拒绝 client_credentials；身份/租户；身份租户绑定；**不检查 userType**；不采信 `tenantId` 头；审计 |
| `.../bootstrap/config/SpringWebConfiguration.java` | - | 注册 `IamSelfServiceInterceptor` 到 `/me/**`（order -100） |

### 3.3 spark-iam-server：BFF（A-24/A-25）

| 文件 | 改动 |
|---|---|
| `user-web-bff/.../infrastructure/security/ApolloWebBffAuthenticationFilter.java` 或 `BffRuntimeConfiguration.java` | urlPatterns 增加 `/bff/me/*`（会话 + CSRF） |
| `user-web-bff/.../interfaces/controller/BffAdminApiController.java` | 保持 `/bff/admin/**`；路径校验交给 allowlist |
| `user-web-bff/.../interfaces/controller/BffSelfServiceApiController.java`（新增） | 映射 `/bff/me/**` → `/me/**`，会话 + CSRF 前置 |
| `user-web-bff/.../application/service/AdminApiProxyApplicationService.java` | `adminPath` 增加 console allowlist 校验；不匹配 404；新增 `selfServicePath` 校验 |
| `user-web-bff/.../infrastructure/api/RestTemplateBffAdminApiClient.java` | 路径校验/目标 URI 支持 `/me/**`；或新增 `RestTemplateBffSelfServiceApiClient` |
| `user-web-bff/.../application/service/BffResponseAssembler.java:195` | `/admin/personal/info` → `/me/info`（**必须同批改**） |
| `user-web-bff/.../infrastructure/config/BffRuntimeConfiguration.java` | `/bff/me/*` 过滤器注册；admin 客户端 base URL 不变 |
| `BffAdminApiControllerTest` / `RestTemplateBffAdminApiClientTest` / `BffAdministrationPathContractTest` / `BffRuntimeConfigurationTest` / `BffResponseAssemblerTest` | 路径样例、allowlist、`/me/info` 更新 |

### 3.4 spark-user-web

| 文件 | 改动 |
|---|---|
| `src/utils/management-api.ts` | `toManagementApiUrl` 保留 `/admin/**` → `/bff/admin/**`；新增 `toSelfServiceApiUrl`（`/me/**` → `/bff/me/**`）或统一 `toBffApiUrl` |
| `src/components/http-client.ts` | `onRequest` 调用统一改写；删除 `tenantId` 头的逻辑保留 |
| `src/api/user-settings.ts` | `/admin/personal/**` → `/me/**` |
| `src/api/my-social-bindings.ts` | 同上 |
| `src/api/verification-credentials.ts` | 同上 |
| `src/api/passkeys.ts` | 同上 |
| `src/api/security-sessions.ts` | 同上 |
| `src/api/login-log.ts` | 同上 |
| `src/views/personal/setting/**` | 路径/文案/导航中的 `/admin/personal` 引用 |
| `src/utils/file-upload.ts` / `use-attachment-access` | 确认个人头像/附件是否走 `/admin/file_chunk`、`/admin/platform/attachments`；若是，迁到 `/me` 或明确限制 |
| 相关 spec（`user-settings.spec.ts`、`verification-credentials.spec.ts`、`passkeys.spec.ts`、`security-sessions.spec.ts`、`management-api.spec.ts`） | 路径断言更新 |

### 3.5 文档与基线

| 文件 | 改动 |
|---|---|
| `AGENTS.md` | 路由前缀增加 `/me/**`、`/internal/api/v1/**`；删除 `/admin/**` 含自服务的描述；明确 `/admin/**` = console |
| `docs/knowledge-base/oauth-server-ddd/02-authentication-and-bff-boundaries.md` | `/admin/personal/**` → `/me/**`；BFF 代理说明 |
| `docs/deploy/administration-sdk-runtime-contract.md` | HTTP SDK 路径 `/internal/api/v1/**`；网络前提 |
| `docs/guides/administration-user-page-rbac-sdk.md` | HTTP 示例路径 |
| `docs/deploy/passkey-*` 当前运行手册 | `/admin/personal/passkeys` → `/me/passkeys` |
| `docs/implementation-plans/028-*` 等历史计划 | 标注“已迁移”，不改历史正文 |
| `ControllerRouteBaselineArchitectureTest` / `PhaseZeroArchitectureBaselineTest` | 路由基线更新 |
| `BffAdministrationPathContractTest` | BFF allowlist 契约 |

---

## 4. 分阶段实施

### Phase 0：盘点与冻结（0.5 天）— ✅ 已完成（2026-11-05，工作区静态盘点）

#### P0-1 HTTP SDK 消费方 `transport` 实际值（已确认，均为 dubbo）

| 消费方 | SDK 依赖 | transport 实际值 | 证据 |
|---|---|---|---|
| `apollo-iam-server` | `iam-business` → `administration-spring-boot-starter` | **dubbo** | 用户确认（2026-11-05）；`docs/architecture/administration-consumption-and-integration-boundary.md:360`（transport 显式配置）；`local-bff-par-acceptance-20261017.md:19` 记录 transport=http 仅为本地禁用 Dubbo 时的启动前提 |
| `apollo-platform` | `apollo-platform-service` → `administration-spring-boot-starter` | **dubbo** | 用户确认（2026-11-05）；`start/src/main/resources/bootstrap.yaml:72-78` 的 `spark.iam-server.administration` 块整段注释（示例值 `transport: dubbo`）；`AdministrationHttpConfiguration`（`havingValue="http"`）未激活；starter 对缺失/非法 transport 启动即 fail-fast（`AdministrationClientAutoConfiguration.administrationTransportSelection`），故运行值只能来自 Nacos 且与注释示例一致 |

结论：**工作区内无 HTTP SDK 消费方**，D12 硬切成立（Phase 3 删旧别名无需为 SDK 消费方保留窗口）；`/internal/api/v1` 前缀全工作区无既有占用，无冲突。

#### P0-2 仓库外调用方 grep（范围：spark / work-apollo / work-framework / work-localization / personal / references，排除 target/node_modules/dist/.git）

| 旧路径 | 代码调用方 | 文档引用 | 说明 |
|---|---|---|---|
| `/admin/api/v1/**` | **无** | `apollo-iam-server/docs/architecture/administration-consumption-and-integration-boundary.md:45、:348` | A-23 落地后同批同步该文档两处路径 |
| `/admin/personal/**` | `spark-user-web`（唯一调用方；`http-client.ts:88-90` 经 `toManagementApiUrl` 将 `/admin/**` 改写 `/bff/admin/**`）：`user-settings.ts`、`verification-credentials.ts`、`passkeys.ts`、`login-log.ts`、`my-social-bindings.ts`、`security-sessions.ts`、`user.ts` + 对应 spec | `bff-session.ts:13` 注释 | 前端全部 `/admin/personal/**` 端点逐一核对，均命中 059 §3.2 的 9 个 Controller（含 `UserSettingController` 的 basic-info/consents/authorizations/sso-sessions），无计划外端点 |
| 误匹配（非本服务调用方） | `apollo-iam-server` 的 `/admin/personal-users`（`PersonalUserManagementController`）；`apollo-iam-server` / `apollo-user-center` 各自服务的 `/admin/**`（enterpriseAuth、user、tenant、file_chunk、platform/attachments 等） | - | 均为其他服务自身路由，不调用 spark-iam-server；服务不同进程，同名前缀不构成冲突 |
| 运维脚本/外部工具直连 | 仓库内无确认调用方 | `REQUEST-MODEL-BOUNDARIES.md` | 待运维核实（P0-4） |

#### P0-3 个人头像/附件依赖（已确认：头像上传不依赖 `/admin/file_chunk`，展示依赖 console 域 attachments）

| 链路 | 路径 | 归属 Controller | 是否 A-24 范围 |
|---|---|---|---|
| 头像上传 | `/bff/admin/personal/avatar/upload` | `SelfAvatarController`（platform/interfaces） | ✅ 9 个 Controller 内，随迁 `/me/avatar/upload` |
| 头像展示（稳定引用换发短期地址） | `/admin/platform/attachments/access-url` | `OssAttachmentAccessController`（platform/interfaces，console 域） | ❌ 不迁；**A-25 console allowlist 必须包含 `/admin/platform/attachments/**`**，否则 user-dropdown / user-panel / passkey-account-card / UserViewModal 头像渲染 404 |
| 附件下载 | `/bff/admin/platform/attachments/download` | 同上 | ❌ 同上 |
| 通用上传字段 | `/bff/admin/file_operate/upload`（`FILE_UPLOAD_ACTION` 默认 action） | `FileOperateController`（platform/interfaces） | ❌ 不迁；进 A-25 allowlist |
| 分片上传 | `/admin/file_chunk/multipart/check\|init\|merge\|abort`（`setting.config.ts:33-36` → wrappers `chunkUploadConfig`） | `FileChunkController`（platform/interfaces） | ❌ 个人设置未用分片（avatar 走 SpFileUpload 简单上传）；管理端大文件字段可用；进 A-25 allowlist |
| 登录链会话增强 | `/admin/tenant/getByTenantId`（BFF `AdminApiProxyApplicationService:49`） | TenantInfoController（console 域） | ❌ A-25 allowlist 必含（REQUEST-MODEL-BOUNDARIES §7.2.1 已登记） |

结论：9 个自服务 Controller 迁移即可闭环头像上传；A-25 allowlist 必须覆盖附件访问、文件上传、分片、tenant 只读四类 console 路径，否则个人设置与登录链路被打断。

#### P0-4 流量基线与冻结（待运维核实，Phase 1 开工前补齐）

- [ ] 旧路径访问量取数：NGINX access log（`/admin/api/v1`、`/admin/personal`）、`@HttpRequestLog`/audit 表、网关指标；工作区无法取数，交运维。
- [x] 冻结：自 2026-11-05 起新增端点不得落在 `/admin/personal/**`、`/admin/api/v1/**`。
- [x] 路由基线测试当前快照：`authorization-server/src/test/java/org/apollo/oauth/architecture/ControllerRouteBaselineArchitectureTest.java`、`BffAdministrationPathContractTest.java`；基线 spark-iam-server `2f6a05e`（工作区仅 docs 未提交修改）、spark-user-web `2c39bef`。
- [x] 回滚窗口确认：D12 SDK 硬切（无消费方）+ D13 自服务双前缀一个版本；回滚 = 切回旧版本镜像，无数据变更。

**出口**：调用方清单（P0-1/P0-2）✅、旧路径基线流量（P0-4 待运维）、回滚窗口确认 ✅。

### Phase 1：后端新路径 + 旧路径别名（1–2 天）

- 8 个 SDK Controller：`@RequestMapping({"/internal/api/v1", "/admin/api/v1"})`；
- 9 个自服务 Controller：`@RequestMapping({"/me", "/admin/personal"})`；
- 新增 `IamSdkBearerInterceptor`、`IamSelfServiceInterceptor`；
- 旧路径继续走现有 admin 边界（过渡期不改旧行为）；
- 新增路由基线/拦截器测试。

**出口**：新旧路径都能工作；旧路径行为与改造前一致；新路径负向测试通过。

### Phase 2：BFF + 前端切换（1–2 天）

- BFF 新增 `/bff/me/**` 代理与 `/bff/me/*` 过滤器；
- `BffResponseAssembler` 改 `/me/info`；
- `spark-user-web` 切 `/me/**` + `/bff/me/**`；
- SDK 消费方升级 HTTP SDK 版本（如有）；
- 观察旧路径流量下降。

**出口**：控制台个人设置全流程通过；`/bff/session` 正确组装；旧路径流量归零或仅剩少量。

### Phase 3：收窄 BFF + 删除别名（1 天）

- `AdminApiProxyApplicationService` 增加 console allowlist：
  - `/bff/admin/api/v1/**`、`/bff/admin/personal/**` → 404；
  - 未登记 console 前缀 → 404；
- 删除 Controller 的旧 `@RequestMapping` 别名；
- 删除旧路径拦截器/例外；
- 旧路径 404。

**出口**：`/admin/**` 只剩 console；`/bff/admin/**` 只放行 console；旧路径 404 指标归零。

### Phase 4：清理与文档（0.5 天）

- 更新 AGENTS、架构文档、SDK 契约、运行手册；
- 删除兼容代码/测试分支；
- 记录发布说明与回滚步骤。

---

## 5. 过渡期认证矩阵

| 路径 | Phase 1–2 | Phase 3 后 |
|---|---|---|
| `/admin/**`（console） | 现有 admin 边界（任意 active 人令牌） | A-01 后 console resource + `userType=master` |
| `/admin/personal/**`（旧） | 现有自服务语义（身份租户） | 404 |
| `/admin/api/v1/**`（旧） | 现有 admin 边界（SDK 调用） | 404 |
| `/me/**`（新） | 自服务拦截器（身份租户，不检查 userType） | 同左 |
| `/internal/api/v1/**`（新） | SDK 拦截器（身份租户 + sdk resource，不检查 userType） | 同左 |
| `/bff/admin/**` | 通配代理（现状） | console allowlist |
| `/bff/me/**`（新） | 会话 + CSRF → `/me/**` | 同左 |

> 过渡期**不要**先执行 A-01 的 console resource/userType 判定，否则旧 `/admin/api/v1/**` 和 `/admin/personal/**` 会被打断；A-01 放在 Phase 3 后单独实施。

---

## 6. 测试矩阵

| 层级 | 用例 |
|---|---|
| SDK 契约 | `AdministrationPaths.ROOT` = `/internal/api/v1`；8 个 Controller 映射正确；SDK 客户端路径与 Controller 匹配 |
| SDK 边界 | 无 Bearer → 401/403；sdk resource + `userType=system` → 200；console resource → 403；未绑定 client → 403；`tenantId` 头被忽略 |
| 自服务 | `/me/info` 普通用户 200；`/admin/user/page` 403；`tenantId` 头被忽略；userType 任意 |
| BFF | `/bff/me/**` 会话 + CSRF；`/bff/admin/user/page` 允许；`/bff/admin/api/v1/**`、`/bff/admin/personal/**` 404 |
| 路由基线 | 所有 `/admin/**` console 路径在 BFF allowlist；SDK/自服务路径不在 |
| 前端 | personal API 全走 `/me`；`/me` 改写为 `/bff/me`；文件上传/头像 |
| E2E | 控制台登录、个人设置、改密、Passkey、社交绑定、登录日志 |
| 兼容 | 旧路径 Phase 1–2 正常；Phase 3 后 404 |

---

## 7. 风险与回滚

| 风险 | 处理 |
|---|---|
| `BffResponseAssembler:195` 漏改 `/me/info` → `/bff/session` 失败 | Phase 2 必须与 BFF 同批；加测试 |
| `SelfServiceTenantPolicy` 同时被 admin 拦截器使用 | Phase 1 保留旧分支；Phase 3 删除并加测试 |
| `apollo-platform` transport 未知 | ✅ Phase 0 已确认 dubbo（P0-1），工作区无 HTTP SDK 消费方，D12 硬切成立 |
| 个人头像/附件依赖 `/admin/file_chunk` | ✅ Phase 0 已确认（P0-3）：头像上传不依赖 file_chunk；展示依赖 console 域 `/admin/platform/attachments`，A-25 allowlist 必须包含 |
| 旧路径仍有外部调用 | Phase 3 前看流量；保留一个窗口的别名/告警 |
| 路由基线测试大面积失败 | 先更新基线测试再改 Controller；按模块提交 |
| 回滚 | 保留旧 `@RequestMapping` 别名与旧 SDK 版本一个窗口；回滚只改版本/配置，无数据变更 |

---

## 8. 验收清单

- [ ] `AdministrationPaths.ROOT = /internal/api/v1`，8 个 Controller 全部迁完
- [ ] 9 个自服务 Controller 全部迁到 `/me/**`
- [ ] `IamSdkBearerInterceptor` / `IamSelfServiceInterceptor` 生效；`/admin/**` 不再含 SDK/自服务
- [ ] BFF `/bff/me/**` 上线；`/bff/session` 使用 `/me/info`
- [ ] `spark-user-web` 全部个人 API 走 `/me/**`
- [ ] BFF allowlist 生效：`/bff/admin/api/v1/**`、`/bff/admin/personal/**` 404
- [ ] 旧路径 Phase 3 后 404；旧路径流量归零
- [ ] 路由基线、BFF 契约、前端测试、E2E 全绿
- [ ] AGENTS/架构/SDK 契约/运行手册更新
- [ ] 回滚步骤演练

---

## 9. 与 A-01 的关系

本计划只改路径与边界，不改变“谁有管理权限”：

- Phase 1–2：旧路径保持现状，新路径使用新的 SDK/自服务边界；
- Phase 3：旧路径删除，`/admin/**` 纯 console；
- A-01（console resource + `userType=master`）在本计划完成后单独实施，直接作用于纯 console 的 `/admin/**`，不需要 SDK/自服务例外。
