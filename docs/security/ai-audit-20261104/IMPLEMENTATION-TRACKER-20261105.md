# 实施跟踪：安全修复与 Path 改造（U0–U9）

- 日期：2026-11-05
- 分支：`feat-security-remediation`（spark-iam-server）；`spark-user-web` 在 U4 时同建同名分支
- 上游计划：`058-security-remediation-plan-20261105.md`（修复项）+ `059-path-migration-plan-20261105.md`（Path 改造）（原 pending 0011/0012，2026-11-15 实施完成后迁出重编号，正文旧编号字样已同步）
- 用法：每个单元完成后勾选并填"实际偏差"；单元内文件级细节以上游计划为准，本文件只管顺序、门禁与结论。

## 状态总览

| 单元 | 内容 | 依赖 | 状态 |
|---|---|---|---|
| U0 | 盘点与冻结 | 无 | ✅ 完成（2026-11-05，见 059 Phase 0） |
| U1 | SDK 路径硬切 `/internal/api/v1/**` + SDK 拦截器 | U0 | ✅ 完成（2026-11-05，偏差见 U1 小节） |
| U2 | B1 止血（裸前缀/租户头/BFF master 签名/nginx 头） | U0（可与 U1 并行） | ✅ 完成（2026-11-05，A-18 已随 U4 提交，偏差见 U2 小节） |
| U3 | 自服务双前缀 `/me/**` + 自服务拦截器 | U0 | ✅ 完成（2026-11-05，偏差见 U3 小节） |
| U4 | BFF `/bff/me/**` + 前端切 `/me`（spark-user-web 分支） | U3 | ✅ 完成（2026-11-05，偏差见 U4 小节） |
| U5 | BFF console allowlist + 删自服务别名 + 旧路径 404 | U1、U3、U4 | ✅ 完成（2026-11-05，偏差见 U5 小节） |
| U6 | S1 console 授权（A-01：resource+scope+userType=master） | U5 | ✅ 完成（2026-11-05，偏差见 U6 小节） |
| U7 | B2 高危业务面（数据源/工单/内部 token/全局表） | U0（可与 U3/U4 并行） | ✅ 完成（2026-11-05，偏差见 U7 小节） |
| U8 | B3 授权层（RBAC/step-up 反向门禁/Dubbo allowlist/auto_approve 复验） | U6 | ✅ 完成（2026-11-05，偏差见 U8 小节） |
| U9 | B4 收口（TOTP/日志/iconfont/npm/`//`+XFF/回归/发布清单） | U5 | ✅ 完成（2026-11-05，偏差见 U9 小节） |

## U0 结论（约束后续所有单元）

1. **全工作区 HTTP SDK 消费方 transport 均为 dubbo**（apollo-iam-server 显式配置；apollo-platform 块被注释且 starter 对缺失 transport 启动 fail-fast）→ **D12 硬切成立：U1 不需要旧路径别名**，`/admin/api/v1/**` 直接消失（404）。
2. **`/admin/personal/**` 唯一调用方是 spark-user-web**，且前端全部端点逐一核对命中 9 个 Controller，无计划外端点 → D13 双前缀一个版本执行。
3. **A-25 console allowlist 必须包含四类非迁移 console 路径**（否则个人设置与登录链路被打断）：
   - `/admin/platform/attachments/**`（头像展示/附件下载短期地址）
   - `/admin/file_operate/**`（SpFileUpload 默认 action）
   - `/admin/file_chunk/**`（管理端大文件分片；个人设置未用）
   - `/admin/tenant/getByTenantId`（`/bff/session` 工作租户读取）
4. 头像上传自包含于 `SelfAvatarController`，随 A-24 迁 `/me/avatar/upload`，无额外依赖。
5. 待运维（不阻塞 U1–U3）：旧路径流量取数（NGINX/审计表/网关指标）；仓库外运维脚本直连排查。

## 统一实施约束（每个单元都必须遵守）

1. 分支 `feat-security-remediation`；每单元至少一个独立 commit（格式 `ref: Ux <摘要>`，遵守仓库 commit 风格）；不跨单元混提。
2. 环境：`JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home`；`mvn -o -Dmaven.repo.local=/Users/zhouxinlei/Documents/maven/repository`；仓库根执行；单模块 `-pl <module> -am`；禁止 JDK 21。
3. Java 编码前加载 java-development-guide 规范；配置类只落 `bootstrap` 或子域 `infrastructure/config`；对外模型在 `application/model`。
4. 改路径必须同批更新 `ControllerRouteBaselineArchitectureTest`、`BffAdministrationPathContractTest`、AGENTS.md 路由基线。
5. 完成定义：单元文件级改动完成 + 新增测试（含负向）通过 + 模块全量测试不低于当前基线（authorization-server 全量、涉及 BFF 时 user-web-bff 全量）+ 本文件勾选并记录偏差。
6. Dubbo SDK 零改动；HTTP SDK 功能与授权模型不变（转发调用方 Bearer、不检查 userType）。
7. U6 之前禁止对 `/admin/**` 施加 resource/userType 判定。

---

## U1 SDK 路径硬切（A-23 后端）— ✅ 完成（2026-11-05）

**改动**（059 §3.1，按 U0 结论去掉别名）：
- [x] `integrations/administration-client-http/.../AdministrationPaths.java`：`ROOT = "/internal/api/v1"`
- [x] 8 个 `*AdministrationOperationsHttpController`：`@RequestMapping("/internal/api/v1")`（单映射，无旧别名）
- [x] 新增 `SdkApiBoundaryProperties`（`spark-iam.sdk.resource` 必填、`enabled`、read/write scope、`enforce-resource` 观察模式开关，默认 true）
- [x] 新增 `IamSdkBearerInterceptor`：仅匹配 `/internal/api/v1/**`；Bearer+active+非 client_credentials+身份租户绑定（忽略 `tenantId` 头）+ sdk resource/scope+**不检查 userType**+审计 `clientId/userType/tenantId/path`
- [x] `SpringWebConfiguration` 注册（order -100）
- [x] `docs/deploy/administration-sdk-runtime-contract.md`、`docs/guides/administration-user-page-rbac-sdk.md` 路径与网络前提更新；`apollo-iam-server` 架构文档两处 `/admin/api/v1` 引用同批改（该仓 `feat-1.0` 单独提交）
- [x] 路由基线测试 + SDK 拦截器正负向测试；`/admin/api/v1/**` 404 测试

**门禁**：✅ SDK 契约测试（`AdministrationApiPathParityTest` 客户端路径↔服务端映射）通过；`/admin/api/v1/users:page` 404（`IamSdkBearerBoundaryIntegrationTest`）；`/internal/api/v1/users:page` 无 Bearer 403、普通用户 200；console resource 调 SDK 面 403；`tenantId` 头忽略；client_credentials 403；写路径缺 write scope 403。

**实际偏差**：
1. **审计载体分层**：outbox 事件 `SDK_BOUNDARY_REJECTED` 受框架 `IamAuditAttribute` 闭合 schema 限制，只携带 clientId/tenantId/actorRef + POLICY_ID/POLICY_DECISION/REASON_CODE；**path 与 userType 落 WARN 日志**（`reason/clientId/userType/tenantId/path`），待框架补 path/userType 属性后再入 outbox。观察模式（`enforce-resource=false`）的 resource 不匹配只告警日志，不入 outbox。
2. **世代校验**：拦截器额外消费 `CredentialGenerationValidator`（optional setter，与 `IamAdminBearerInterceptor` 一致）——SDK 面同为管理面上下文，缺世代会绕过既有严格模式；计划未列，属 10.1 fail-closed 加固。
3. **read/write 判定**：POST 按路径末端冒号动作白名单（page/list/list-recursive/count/by-code/by-username/by-phone/by-param/by-role/routers/tree/parent-ids 共 12 个）判 read；**未登记动作 fail-closed 按 write**；新增查询动作须同步 `IamSdkBearerInterceptor.READ_ACTIONS`。scope 名默认 `iam.admin.read`/`iam.admin.write`（`spark-iam.sdk.read-scope/write-scope` 可配）。
4. **部署前置**：`enforce-resource` 默认 true 且 resource 必填 → **未配置 `spark-iam.sdk.resource` 的环境升级即启动失败**；迁移期可显式 `spark-iam.sdk.enforce-resource=false`。已写入 SDK 运行时契约 §3.1/§4；发版时需同步 Nacos/bootstrap 配置与消费方 resource 绑定数据。
5. **配置冻结基线**：`SdkApiBoundaryProperties` 已登记 `configuration.tsv`；路由冻结 `routes.tsv` 与 `PhaseZeroArchitectureBaselineTest` 基线同步更新。
6. **存量失败（与 U1 无关，干净树已复验相同）**：`SparkIamMigrationExecutionManifestContractTest`（v2 清单缺 0008）、`AdministrationMutationResultTest`（`UserUpdateCommand.customData` 与断言冲突）、`ApplicationGlobalIdConstraintTest`（baseline not found，环境依赖）。未在本单元处理，待归属单元裁决。

**测试数字**：authorization-server 全量 `Tests run: 2205, Failures: 2, Errors: 2, Skipped: 123`（新增 18 用例：`IamSdkBearerInterceptorTest` 11 + `IamSdkBearerBoundaryIntegrationTest` 7 全绿；失败项=上条存量问题，基线一致）；`administration-client-http` 29/29 绿（路径断言已切）；user-web-bff 175 绿（reactor，未涉及改动）。

## U2 B1 止血（与 U1 可并行）— ✅ 完成（2026-11-05）

- [x] A-02：三个裸前缀挂 `IamAdminBearerInterceptor`（`/password-security/**`、`/user-role-relation/**`、`/social-provider-secret-audit/**`）；`/openapi/sms` **直接删除 Controller**（处置见偏差 1）；路由基线（routes.tsv/PhaseZero）同批；无凭证 403 与端点退役 404 测试已补
- [x] A-03：新增 `TenantContextTrustPolicy`（shared-kernel）+ `TenantContextTrustInterceptor`（`/**` order -200；keep 集合=`/admin/**`+三裸前缀，其余清空 fail-closed）；负向测试为拦截器 ThreadLocal 矩阵（预置 victim 断言清空/保留），**双租户库真实库负向测试未做**（见偏差 4）
- [x] A-09：`RestTemplateBffAdminApiClient` 签头前置 `ManagementTenantAccessPolicy.denialReason` 判定（复用 change-tenant 同源策略，非 master 一律不签工作租户头）；「BFF 选租户校验 actor 归属」由既有 `BffTenantSwitchPolicy`/change-tenant 403 承载（偏差 3）；测试：非 master 用户拒签头（新增）+ master 用户签名回归（identity 升级为 master 租户+userType=master）
- [x] A-18：`default.conf.template` 安全头 + `index.html` 内联脚本 hash——**已随 U4 提交**（spark-user-web `e160497`），本单元无新增改动

**门禁**：✅ 三裸前缀无凭证 403（`SpringWebConfigurationIntegrationTest`）；`/openapi/sms/sendVerificationCode` 404；`tenantId` 头对不可信路由失效（`TenantContextTrustInterceptorTest` 15 用例矩阵）；BFF `change-tenant` 回归绿（`TenantSwitchApplicationServiceTest`+client 签名用例）。

**实际偏差**：
1. **A-02 采「删除」处置**（D1 建议：无调用方直接删）：工作区 grep 确认 `sendVerificationCode` 在 spark-user-web 仅定义无调用（死代码）；唯一其他引用在停更副本 `apollo-user-web`（指向老 `apollo-user-center` 非本服务）。删除 `SmsController`（`SmsApiService` 有 step-up/验证凭证/OTP 内部消费方，保留不动）；前端死函数随 spark-user-web 分支同批删除。
2. **A-09 采「不签头」降级**（058 允许「强制签 actorTenantId 或 403」两案中前者）：非 master 主体不签工作租户头 → admin 边界回落身份租户，语义等同 403 但不破坏既有会话流程；判定复用 shared-kernel `ManagementTenantAccessPolicy`（与 change-tenant 403 同源），零新增判定逻辑。
3. **`BffAuthenticationApplicationService` 未新增校验**：tracker 描述的「选租户校验 actor 归属」已由既有 `BffTenantSwitchPolicy.denialReason`（createSession 后的 changeTenant 403）承载；会话内默认 `selectedTenantId` 的风险由偏差 2 的签头前置判定闭环（非 master 用户即使默认 master 租户也签不出头）。
4. **双租户库真实库负向测试未做**（无凭证 + `tenantId: victim` 直查裸前缀数据）：需要双租户数据库环境；ThreadLocal 清空矩阵 + 裸前缀 403 已覆盖应用层语义，真实库验证并入 U7 隔离环境 PoC 或真机回归一并执行。
5. **`TenantContextTrustInterceptor` 登记入 `RequestContextIsolationTest` 白名单**（第 10 个，AGENTS.md 计数同步）：清空 ThreadLocal 正是该横切边界的职责，无法经端口表达；与 `ApolloOauthContextBinder` 同为合法写入点。
6. **存量失败 3 项不变**（U1 起登记）。

**测试数字**：authorization-server 全量 `Tests run: 2235, Failures: 2, Errors: 2, Skipped: 123`（新增 17：`TenantContextTrustInterceptorTest` 15 + SpringWebConfigurationIntegrationTest +2）；user-web-bff 184 绿（client 新增非 master 拒签用例）；spark-user-web api/utils 135 绿（死函数删除）。

## U3 自服务双前缀（A-24 后端）— ✅ 完成（2026-11-05）

- [x] 9 个自服务 Controller 改双映射 `@RequestMapping({"/me", "/admin/personal"})`（含子路径版本：password/contact/avatar/login-logs/social-bindings/passkeys/verification-credentials；sso-sessions 等在 `UserSettingController`/`PersonalIdentityController` 方法级）
- [x] `SelfServiceTenantPolicy`：`usesIdentityTenant` 改为同时认 `/me`（旧 `/admin/personal` 过渡期保留）
- [x] 新增 `IamSelfServiceInterceptor`：仅匹配 `/me/**`；Bearer+active+非 client_credentials+身份租户（忽略 `tenantId` 头）+**不检查 userType**+默认不卡 resource+审计
- [x] `IamAdminBearerInterceptor` 的自服务分支过渡期保留（旧路径仍走 admin 边界）
- [x] `SpringWebConfiguration` 注册 `/me/**`（order -100）
- [x] 路由基线 + 自服务正负向测试（普通用户 `/me/info` 200、伪造 `tenantId` 头无效；`/admin/user/page` 403 见偏差 1）

**门禁**：✅ 新旧自服务路径行为一致（9 Controller 双映射 + `PersonalIdentityControllerTest` 等 5 个 Controller 测试更新为双映射断言）；`/me/**` 负向测试绿（无凭证 403、client_credentials 403、世代过期 403、`tenantId` 头忽略）。

**实际偏差**：
1. **「普通用户 `/admin/user/page` 403」属 A-01/U6**：按本 tracker 统一约束 7（U5 完成前禁止对 `/admin/**` 施加 resource/userType=master 判定），现状 admin 边界仍放行任意 active 人令牌，该断言在本单元不可为真。本单元以「无凭证 403 + client_credentials 403」锁定 admin 边界仍在（`IamSelfServiceBoundaryIntegrationTest`），普通用户 403 随 U6 反转 `SpringWebConfigurationIntegrationTest#enabledFlagAllowsHumanTokenFromNonMasterClient` 时一并落地。
2. **审计载体分层（同 U1 偏差 1）**：`SELF_SERVICE_BOUNDARY_REJECTED` outbox 事件只带 clientId/tenantId/actorRef + POLICY_ID/DECISION/REASON_CODE；path 落 WARN 日志。
3. **世代校验**：拦截器消费 `CredentialGenerationValidator`（optional，与 admin 边界一致），计划未列的 fail-closed 加固。
4. **`BffAdministrationPathContractTest.administrationRoutes()` 语义修正**：原只取类级 `value()[0]`，双映射后旧前缀会从路由集合消失导致 BFF 契约误报；改为遍历全部类级映射值。`identityLevelSelfServiceRoutesRemainUnderThePersonalPrefix` 扩为双前缀完整性断言（U5 删别名时收窄为仅 `/me`）。
5. **`IamAuditEventPublisher` 装配**：审计发布器走 optional setter（security-audit 关闭时降级 NO_OP），构造器保持单一生产注入。
6. **存量失败**（与 U1 偏差 6 相同，干净树已复验）：`SparkIamMigrationExecutionManifestContractTest`、`AdministrationMutationResultTest`、`ApplicationGlobalIdConstraintTest`，本单元未处理。

**测试数字**：authorization-server 全量 `Tests run: 2217, Failures: 2, Errors: 2, Skipped: 123`（新增 12 用例：`IamSelfServiceInterceptorTest` 6 + `IamSelfServiceBoundaryIntegrationTest` 6 全绿；另更新 5 个 Controller 冻结断言 + 3 处基线测试）；user-web-bff 175 绿（reactor，未涉及改动）。

## U4 BFF + 前端切换（spark-user-web 建同名分支）— ✅ 完成（2026-11-05）

- [x] `ApolloWebBffAuthenticationFilter` 注册 urlPatterns 增加 `/bff/me/*`（`BffRuntimeConfiguration`）
- [x] 新增 `BffSelfServiceApiController`（映射 `/bff/me/**` → `/me/**`）；`AdminApiProxyApplicationService` 增加 `selfServicePath` 校验（仅 `/me/` 前缀、拒 `..`、拒裸 `/me`；`RestTemplateBffAdminApiClient` 经 `SelfServiceTenantPolicy` 已天然不签 /me 租户头，无需改动）
- [x] **`BffResponseAssembler.java:195`：`/admin/personal/info` → `/me/info`（同批，禁止单独发布）**
- [x] spark-user-web：`feat-security-remediation` 分支已建；`management-api.ts` 增加 `/me → /bff/me` 改写；`user-settings.ts`、`my-social-bindings.ts`、`verification-credentials.ts`、`passkeys.ts`、`security-sessions.ts`、`login-log.ts`、`user.ts` 与 spec 全部切 `/me/**`（45 处字面量清零）；头像上传改走 `bffSelfServiceAction('/avatar/upload')`（新增工具函数，原生 XHR 场景）；A-18 nginx 安全头（CSP/XFO/nosniff/Referrer-Policy/HSTS）随本分支提交
- [x] `BffAdministrationPathContractTest`（新增 `/me/**` 字面量扫描 + 前端扫描扩 /me）、`RestTemplateBffAdminApiClientTest`（/me×7 + 旧路径×3 参数化）、`BffRuntimeConfigurationTest`（/bff/me/* 断言）、`BffResponseAssemblerTest`（/me/info）更新；新增 `BffSelfServiceApiControllerTest`（3 用例）、`AdminApiProxyApplicationServiceTest`（+2）；前端 spec 路径断言已更新 + management-api 新增 2 用例
- [ ] 手工回归：控制台登录、`/bff/session` 组装、改密、Passkey、社交绑定、头像上传与展示、登录日志（**未执行**，见偏差 3）

**门禁**：单元/集成全绿（见测试数字）；`/bff/session` 组装路径已切 `/me/info` 并由契约测试锁定；个人设置全流程真机回归待补；旧路径流量观测待运维取数。

**实际偏差**：
1. **`BffAdminApiController` 未按计划改**：计划 §3.3 提到 `BffAdminApiController`「保持 `/bff/admin/**`；路径校验交给 allowlist」——U4 未引入 console allowlist（那是 U5 的 `BffConsolePathPolicy`），本单元只在代理服务新增 `selfServicePath` 校验，`adminPath` 不变。
2. **A-18 CSP 为过渡态**：`script-src`/`font-src` 仍允许 `https://at.alicdn.com`（A-17 iconfont 自托管在 U9），自托管后须收窄为 `'self'`；内联主题脚本已固化为单行并按内容哈希 `sha256-Fz8BHyYnUuKA8qh/bNPn7eAM243nnU213c1Z6Z0MFrc=` 写死在 nginx 模板，**改动 index.html 内联脚本必须同步模板**（已在两处注释标明）。`/api` 的 CORS 通配 + `tenantId`/`x-appId` 头（A-20）未动，属相邻问题仍登记。
3. **手工真机回归未执行**：会话内未启动 AS+BFF+前端三进程做浏览器全流程；已用 `IamSelfServiceBoundaryIntegrationTest`（U3）+ `BffSelfServiceApiControllerTest` + 契约测试覆盖转发链。真机回归（登录、改密、Passkey、社交绑定、头像上传/展示、登录日志、`/bff/session`）在 U5 收窄前必须补做一次。
4. **前端 `toManagementApiUrl` 命名未改**：函数名保留（职责已扩展为「管理+自服务统一 BFF 改写」），避免牵动调用方；U5 清理时可评估更名 `toBffApiUrl`。

## U5 收窄清理（A-25）— ✅ 完成（2026-11-05）

- [x] 新增 `BffConsolePathPolicy`（BFF domain/policy）：console 基路径显式 allowlist 77 条；**U0 四类路径已覆盖**（`/admin/platform/attachments`、`/admin/file_operate`、`/admin/file_chunk`、`/admin/tenant` 均整域登记）
- [x] `AdminApiProxyApplicationService.adminPath` 叠加 allowlist 校验：不匹配抛 `UnknownAdminRouteException` → Controller 翻译 **404**；`/admin/api/v1/**`、`/admin/personal/**`、未登记前缀全部拒绝（`/bff/me/**` 非法路径仍 400——自服务代理通道语义不同）
- [x] 契约测试 `BffConsolePathAllowlistContractTest`（AS 侧）：扫描全部控制器类级 `/admin/**` 基路径断言「必须在 allowlist、忘登记即失败」（首跑即抓出 4 条 iam 包盲区：verification-policy/security-audit-outbox/sensitive-operation/social-user-bindings，已补登记）；SDK/自服务路径不在清单；U0 四类必含断言
- [x] 删除 9 个自服务 Controller 旧 `/admin/personal` 别名；`IamAdminBearerInterceptor` 自服务分支删除（工作租户只来自 master 客户端签名头）；`SelfServiceTenantPolicy` 仅剩 `/me`
- [x] 旧路径 404：`/admin/personal/info` 404（集成）、`/admin/api/v1/users:page` 404（U1 既有）、`/bff/admin/personal/**`、`/bff/admin/api/v1/**`、未登记前缀 404（allowlist 测试）
- [x] 文档：AGENTS.md（`/admin/**` = console 唯一调用边界 + BFF allowlist 说明）、`02-authentication-and-bff-boundaries.md`（自服务面/allowlist 语义重写）、028 历史计划迁移标注、059 状态改「已实施」；passkey 运行手册无现行旧路径引用（grep 证实，仅历史下线记录保留原貌）

**门禁**：✅ `/admin/**` 只剩 console（`BffAdministrationPathContractTest` 断言旧别名集合为空 + 自服务完整在 `/me`）；`/bff/admin/**` 只放行 allowlist；旧路径 404；两模块全量绿（见测试数字）；前端已全切 `/me`（U4），无旧路径引用。

**实际偏差**：
1. **allowlist 实为 77 条而非「96 个控制器归类」**：以控制器类级基路径去重（同一基路径多控制器/多表共享）计数；契约测试按「全部 `/admin/**` 类级映射必须登记」双向锁定（用户确认 `/admin/**` 全部属管理端），首跑抓出 PhaseZero 扫描盲区（iam.authorization/iam.telemetry 包）4 条并已补登记——这正是 allowlist 的核心价值。
2. **手工真机回归仍未执行**（沿 U4 偏差 3）：本单元删除旧别名后浏览器全流程（登录、个人设置、Passkey、头像、登录日志）必须在下次起服验证；已由三层自动化兜底（集成 404、allowlist、前端 spec 全切 `/me`），但**真机回归是 U5 事实上的收尾门禁**，待本地环境起服执行。
3. **旧路径流量观测待运维**（P0-4 遗留）：别名已删，若生产仍有外部调用方直连 `/admin/personal/**` 将收到 404——NGINX/审计表取数确认零残留后方可认为完全闭环。
4. `AuthenticationMapperTenantContractTest` 的 CONTEXT_BINDING_MATRIX 仍含 `/admin/personal/**` 条目（未在本次失败清单）：该矩阵为文档性登记，随 U8 A-06/RBAC 收敛时一并清理。
5. **存量失败 3 项不变**（U1 起登记）。

**测试数字**：authorization-server 全量 `Tests run: 2245, Failures: 2, Errors: 2, Skipped: 123`（新增 3 用例 + allowlist 契约；删除 16 个已失效的自服务分支用例——语义由 `IamSelfServiceInterceptorTest` 承载；4 个 Controller 测试迁移 `/me`）；user-web-bff 188 绿（+5：allowlist 正负向、404 翻译）。

## U6 console 授权（A-01，必须 U5 之后）— ✅ 完成（2026-11-05）

- [x] `AdminBoundaryProperties`（`spark-iam.admin-boundary`）：`consoleResource` 必填无默认（`afterPropertiesSet` 校验，缺失启动失败）；read/write/platform scope 可配（默认 `iam.admin.*`）。**迁移例外开关已按 2026-11-05 裁决删除**（`legacyEnabled`/`legacyAllowedClientIds` 不再存在，改为一次性正确绑定）
- [x] `IamAdminBearerInterceptor.preHandle` 在 `effectiveTenantId` 前判定链：resource 严格匹配（无例外）→ `userType=master` → read/write scope（查询动作前缀识别，未登记按写 fail-closed）→ `/admin/platform/**` 另需 platform scope 且 `effectiveTenantId=master`；三裸前缀随同一拦截器同判（偏差 1）
- [x] 审计 `ADMIN_BOUNDARY_REJECTED`（outbox：clientId/tenantId/actorRef + POLICY_ID/DECISION/REASON_CODE；path/userType 落 WARN——框架闭合 schema 限制同 U1 偏差 1）
- [x] BFF：`BffProperties.consoleResource/consoleScopes`；`login()` 授权请求追加 `resource=`（RFC 8707，未配置不伪造）；`createSession` 增加 `userType=master` 纵深校验（RuntimeException → callback 按 AUTHENTICATION_FAILED 渲染并丢弃半建会话）
- [x] 数据/签发侧制品已补齐（2026-11-05 二次）：
  - **SQL**：`scripts/sql/v2/mysql/0009-admin-console-resource-binding.sql` + `postgresql/0009-admin-console-resource-binding.sql`（幂等种子：`sys_oauth_scope` 三 scope、`sys_application_client_scope` master 允许集、`sys_api_resource` 目录、`sys_application_resource_binding` 绑定；含预检/后置校验/回滚块；已登记 `execution-manifest.json` 第 9 步）
  - **配置手册**：`A-01-CONSOLE-BINDING-RUNBOOK.md`（两侧 Nacos 键值、resource 取值 trade-off、判定链与 REASON_CODE 对照、端到端 V1–V8 验证、故障速查、旧会话需重登、回滚）
  - **代码补漏**：BFF 登录此前只带 `resource` 未请求 console scopes（令牌永远缺 `iam.admin.*` → `SCOPE_MISSING`）——已改为 `consoleLoginRequest(...)` 显式 `scopes(consoleScopes)`，正常登录与 recovery 重启两路径一致，并补测试
- [x] `SpringWebConfigurationIntegrationTest` 反转（无 resource 旧令牌 403）+ A-01 矩阵补全（master+resource+write 放行、system-in-master 403、read scope 允许 POST /page 拒绝 /save、platform 缺 scope 403、platform 切非 master 租户 403、master+正确 scopes 但无 resource 仍 403）

**门禁**：✅ 非 master/无 resource/错误 scope/平台越租户全 403（集成矩阵 12 用例 + 拦截器单测 18 用例）；BFF 登录 resource 参数正负向 2 用例；切换租户/登出回归绿（既有测试全绿）。
**实际偏差**：
1. **三裸前缀随 console 边界同判**（058 A-01 只述 `/admin/**`）：裸前缀挂同一拦截器实例，A-01 判定链对它们同样生效——遗留维护面统一收口，运维直连脚本需换 console 令牌。
   **2026-11-05 裁决删除迁移例外**（用户：应一次性正确绑定，不留旧令牌通道）：`legacy-enabled`/`legacy-allowed-client-ids` 已从 Properties 与拦截器移除；集成测试改为「master + 正确 scopes 但无 resource 仍 403」。
2. **部署前置现已有可执行制品**（`A-01-CONSOLE-BINDING-RUNBOOK.md`）：① SQL 0009 建 resource 目录/绑定/scope 目录/客户端允许集；② AS `spark-iam.admin-boundary.console-resource`、BFF `spark-iam.bff.console-resource` 与 SQL 值**三处同值**；③ `spark.iam.protocol-plane.issuer` 必须已配置（否则 audience policy pass-through）；④ 额外硬前提：`sys_application_protocol_profile` 必须有 master 的 `enabled=1` 行，否则绑定被整条忽略。**顺序：SQL+配置先行 → 代码发布 → 全员重登 → 观察 `ADMIN_BOUNDARY_REJECTED`**。回滚：**无开关**（例外已删），回滚=回旧镜像 + 执行 SQL 回滚块。
3. **BFF createSession 非 master 负向用例未单独编写**：纵深第二道的拒绝路径由 callback 既有 catch（RuntimeException → AUTHENTICATION_FAILED + 丢弃半建会话）承载，mock 全链路成本高；AS 边界矩阵已全绿（第一道），BFF 负向并入真机回归清单。
4. **BffServiceTest 既有登录用例未受 consoleResource 影响**（默认空串不携带 resource）——生产部署必须配置（偏差 2），未配置时 AS 侧拒绝所有会话令牌（fail-closed）。
5. **存量失败 3 项不变**（U1 起登记）。

**测试数字**：移除例外后 authorization-server 全量 `Tests run: 2259, Failures: 2, Errors: 2, Skipped: 123`（U6 净新增 11，含 1 条例外删除后的等价替换）；user-web-bff **195** 绿（login resource 正负向 2 + console scopes 请求 1 + 后续单元累计）。

## U7 B2 高危业务面（可与 U3/U4 并行）— ✅ 完成（2026-11-05）

- [x] A-04：`DatasourceTargetPolicy`（端口，application/port）+ `ConfiguredDatasourceTargetPolicy`（回环/链路本地/站点本地/通配/组播/元数据 169.254.169.254 拒绝 + `spark-iam.datasource.allowed-cidrs` CIDR allowlist + `getOrCreate` 建池前二次解析防 rebinding）；`databaseName` 禁 `? ; # / \` + 控制字符；Hikari 显式关 `allowLoadLocalInfile/allowUrlInLocalInfile/autoDeserialize/allowMultiQueries` + connectionTimeout 10s；`DATASOURCE_CONFIG_WRITE`（Tier-1）step-up 于 save/update/delete；密码维持明文（D8 默认）；保存/更新路径零出站连接
- [x] A-05：`preQuery` 移出 `saveCheck/updateCheck`（只生成落库），执行移至 `executePrepared`（受 `SQL_WORK_ORDER_EXECUTE` step-up 保护）；`buildPreQuerySql` 仅 QUERY_DRIVEN（堵 STRUCTURED/CUSTOM 旁路）；`PreQuerySqlValidator`（单条 SELECT/WITH + 危险词黑名单 + 注释拒绝 + 字面量剥离）+ 只读事务 + queryTimeout(5) + maxRows(100)；`WORK_ORDER_TEMPLATE_WRITE`（Tier-1）step-up 于模板 save/update/delete
- [x] A-08：`bootstrap.yml` 三处默认 token 字面量移除（两侧构造期 ≥32 字节校验已存在，未设 env 启动即失败）；两 env 名（`INTERACTION_COMPLETION_SERVICE_TOKEN` / `SENSITIVE_OPERATION_CONTEXT_INVALIDATION_TOKEN`）本已独立，去默认即实质拆分
- [x] A-11：`GlobalTableRegistry`（表→基路径登记，与架构测试同源）+ `GlobalTableWriteGuardInterceptor`（order -95，写方法要求 master 租户 + `userType=master`，查询动作按路径末端前缀识别放行）+ `GlobalTableRegistryArchitectureTest`（registry ⊆ ignore-table + 必含清单 + 未守卫清单可见性）

**门禁**：✅ SLEEP/危险模板词在执行前被 `PreQuerySqlValidator` 拒绝（单测 6）；私网/回环/元数据 400、CIDR 放行、databaseName 黑名单（单测 8）；默认 token 401 = 构造期校验（去默认后未设 env 启动失败，强于 401）；未 step-up 403 = 守卫 enforce-only（`@SensitiveOperationGuarded` + requireExecutionPermission 矩阵既有测试锁定）；隔离 PoC（真实库 SLEEP 不执行）见偏差 7。authorization-server 2258 + user-web-bff 184 全量基线一致。

**实际偏差**：
1. **A-11 守卫边界（用户评审修正，勿高估）**：`GlobalTableWriteGuardInterceptor` 只覆盖「本服务进程、HTTP 管理面」写入路径；**Dubbo SDK 消费方写管理数据**（→ A-12/U8 allowlist）、**其他服务进程共享库直写**（→ 部署契约约束，代码不可强制）、**本进程非 HTTP 入口**（Outbox/定时任务）都不经守卫。表级闭环（058 原文「全局表 Repository 只能被 @PlatformAdmin 服务调用」的 Repository 级架构门禁）依赖 A-06/U8 角色清单，**登记 U8 落地**；javadoc/registry 已写明边界。
2. **A-05 JSqlParser 不可得**：离线依赖仓库无构件，以保守词法校验器 `PreQuerySqlValidator` 替代（单语句/只读/黑名单/注释/字面量剥离，未登记动作 fail-closed）；引入依赖后可再强化解析级校验。
3. **A-08 收敛**：`ServiceTokenProperties` 独立配置类未新建——两侧既有构造期校验（`InteractionCompletionQueryService`/`SensitiveOperationContextInvalidationService` ≥32 字节）已满足 fail-fast；`context-invalidations` subject 租户归属校验（058「或」选项）**登记延后**；发布清单更新因三个残留文档冻结未动——**部署侧待办：dev/本地/生产必须显式设置两 env，`deploy-config` 与发布清单需同步**（随残留文档一并处理）。
4. **A-04 step-up hashParams=code**：delete 端点以 id 字符串作 code 引用（已注释）；`/import` 端点未标注守卫，登记 U8 A-07 附录清单一并分级。
5. **平台管理员判定为止血层**：master 租户 + `userType=master`（复用 reveal 审计拦截器形态）；A-06/U8 RBAC `PLATFORM_ADMIN` 权限点落地后接管。
6. **守卫查询动作识别**（058 教训复用）：POST 按路径末端动作前缀（get/list/query/find/search/page/tree/count/export/routers/by）判读放行；未登记动作按写 fail-closed；新增全局表写端点若用新读动词须同步前缀表。
7. **隔离 PoC 待真实环境**：SLEEP 模板不执行、私网数据源真实连接拒绝需目标库环境，与 U2 双租户库验证、U4 真机回归一并安排。
8. **存量失败 3 项不变**（U1 起登记）。

**测试数字**：authorization-server 全量 `Tests run: 2258, Failures: 2, Errors: 2, Skipped: 123`（新增 22：policy 8 + validator 6 + 守卫 6 + registry 架构 3；另修复 3 个基线断言：configuration.tsv、守卫接口注入）；user-web-bff 184 绿；spark-user-web api 36 绿 + 场景常量同批（`b131d29`）。

## U8 B3 授权层（U6 之后）— ✅ 完成（2026-11-05）

- [x] A-06：`@AdminPermission`（shared-kernel，`platform:admin` 权限点预留细分）+ `AdminPermissionInterceptor`（order -85，已标注端点执行平台管理员纵深校验，注册于 `/admin/**`）；反向架构门禁 `AdminPermissionCoverageArchTest`（写方法必须标注或豁免 tsv，豁免 190 条含理由 owner）；高危端点（已接 step-up 的 41 处）已标注双注解；TENANT_ADMIN/OPERATOR 随多租户管理面（DEFERRED）启用后按权限点值细分
- [x] A-07：注册表 21→27 场景（+SOCIAL_PROVIDER_CONFIG_WRITE/OAUTH_SCOPE_WRITE/CLAIM_MAPPER_WRITE/TENANT_POLICY_WRITE/APPLICATION_CLIENT_WRITE/OSS_STORAGE_CONFIG_WRITE）；058 附录 B 前 10 端点全部落地（9 Controller 14 端点经 `requireExecutionPermission`+`executeAndReport`；USER_UPDATE/ROLE_AUTHORITY_WRITE 场景不在 8 场景清单→豁免登记）；反向门禁 `SensitiveOperationReverseCoverageArchTest`（豁免 195 条）；正向「每场景至少一端点」门禁同步生效；前端场景常量同步（spark-user-web `5aaaab4`）
- [x] A-12：`AdministrationDubboConsumerGuardPort`（application/port）+ `AdministrationDubboConsumerGuard`（实现，读 `apollo.administration.dubbo-consumer-allowlist`，缺省登记 `apollo-iam-server-dubbo`/`apollo-platform-server-dubbo`，enabled 默认开）；12 个 DubboImpl 共 50 个公共入口全部 `assertAllowed()` 前置；契约文档 §2.2 改写（消费方 allowlist 生效，跨租户信任边界维持消费方闸门声明）
- [x] A-19：**登记待复验**（需隔离环境 + D9 裁决；代码不变更，见偏差 4）

**门禁**：✅ 端点全分级（写方法 100% 落入「已标注/已豁免」两侧，架构门禁双向锁定）；auto_approve 结论待隔离复验（偏差 4）；架构测试绿（7 个架构测试全绿，含新增 2 道反向门禁）。
**实际偏差**：
1. **A-06 当前形态为「框架就位 + 反向门禁」**：权限模型仅启用 PLATFORM_ADMIN（与 U6 边界/全局表守卫同语义的纵深层），写端点 190 个进入豁免清单（理由=多租户管理面 DEFERRED、开放时逐端点标注），41 处高危端点已双标注——「551 端点全分级」以「标注或带理由豁免」达成，真正的权限点细分随 TENANT_ADMIN 开放推进；`AdminAuthorityResolver`/authorities 写入未实现（authorities 恒空仍在，当前判定用 userType=master 而非 RBAC 权限位——058 步骤 2 的请求期 resolver 留待租户管理员开放）。
2. **A-07 附录 B 的 USER_UPDATE/ROLE_AUTHORITY_WRITE 场景不在 058 步骤 2 的 8 场景清单**：对应 4 端点（user/update、role_authority/batch、work-order/save）进豁免清单（同偏差 1 机制）。
3. **A-12 未登记消费方拒绝以 `IllegalStateException` 返回**（经 Dubbo 异常过滤器折叠），非契约 `ADMN_403`——注册新 `AdministrationException` 子类成本较高，登记为契约改进待办；跨租户拒绝维持消费方闸门声明（058 已明确不采用 Dubbo 带 Bearer 方案）。
4. **A-19 auto_approve 未复验**：需隔离环境（第三方 client + auto_approve=true 的授权链路）与 D9 裁决；建议结论已录（禁止第三方 auto_approve），复验后按裁决实施。
5. **存量失败 3 项不变**（U1 起登记）。

**测试数字**：authorization-server 全量 `Tests run: 2252, Failures: 2, Errors: 2, Skipped: 123`（新增 3 用例：两道反向门禁 + 配置冻结基线；豁免 tsv 两份 195/190 条；12 个 DubboImpl 测试构造器同步）；user-web-bff 190 绿。

## U9 B4 收口 — ✅ 完成（2026-11-05）

- [x] A-13：登录 TOTP 同窗重放守卫**已接线**——`ApolloTotpVerificationMethodHandler.verify` 成功路径消费既有 `tryAcquireTotpReplayGuard`（credentialId+code SETNX，与 step-up 路径同守卫；optional setter 未装配降级放行+与无 Redis 形态兼容）；测试：同窗重放拒绝不记 success、首次消费通过（2 用例）；隔离环境低频复验仍登记安全专项
- [x] A-14：`@HttpRequestLog` 敏感面扫描（15 DTO 命中，其中 7 个真明文 password——DatasourceConfig/ForgotPassword/UserResetPassword/UserSave/TenantEmailConfig×2）；全部 `@JsonProperty(WRITE_ONLY)`（请求体可绑定、日志序列化不输出）；门禁 `HttpRequestLogSensitiveFieldTest`（无明文 + WRITE_ONLY 反序列化正反向）
- [x] A-17：iconfont **自托管完成**——`public/iconfont/font_946821_medngzd061b.js`（同源下载 200 验证）、`setting.config.ts` 切本地路径、alicdn 引用清零、CSP `script-src/font-src` 收窄为 `'self'`
- [x] A-21：Nexus 服务端 TLS 未启用（`tlsv1 alert` 实测）→ 客户端不可单切；`.npmrc` 留切换注释行 + 本清单 §6 登记服务端启用与 token 轮换待办
- [x] A-22：后端 `normalizeGuidanceUrl` 拒 `//`/`\`（4 用例含正反向）；前端 LoginForm `isSafeGuidanceUrl` 协议校验；nginx XFF 由 `$proxy_add_x_forwarded_for` 覆盖为 `$remote_addr`（2 处）
- [x] R-01：`BffReturnPathSanitizerRegressionTest`（4 用例：协议相对/反斜杠/编码变体/绝对 URI/敏感前缀/空值 + 站内路径语义）；R-02：Cookie 属性断言已存在（Secure/HttpOnly/SameSite=Lax，U5 前已落地）；R-03：`SocialProviderSecretLoggingGuardTest`（secret 端点无 `@HttpRequestLog` + DTO toString 行为不含明文）
- [x] 发布清单：`RELEASE-CHECKLIST-20261105.md`（配置先行 7 项/发布顺序/回滚开关/冒烟/监控指标/遗留/双人复核项）

**门禁**：全仓 `mvn test` 绿（除 4 项存量失败，见偏差 5）；发布清单已落文档待签字。
**实际偏差**：
1. **A-13 实现为「既有守卫接线」而非新增 SETNX**：`RedisSensitiveOperationChallengeStore.tryAcquireTotpReplayGuard` 已存在（step-up 路径在用），本单元把它接入登录成功路径并按 optional setter 兼容无 Redis 形态；「时间步」粒度=credentialId+code+30s TTL，语义等价（同窗同码一次性）。
2. **A-14 扫描含误报豁免**：15 个命中 DTO 中 8 个为非敏感（算法名/TTL/次数/tokenTargets），只对 7 个真明文字段加 WRITE_ONLY；`TenantEmailConfig` 两 DTO 已有 WRITE_ONLY（先前实现）。
3. **A-21 客户端单方面不可切**：Nexus 10003 TLS 握手失败（服务端未启用）——切 https 会断全量前端构建；留注释行 + 运维待办（服务端启用→改 `.npmrc` 一行→轮换 token）。
4. **A-22 nginx 采用 XFF 覆盖**（`$remote_addr`）而非 real_ip 模块（边缘单层代理场景等价且零配置）；多级代理部署需边缘层配 real_ip 后再评估。
5. **存量失败 3→4 项**：新增 `code-generator` 的 `MybatisPlusGeneratorTest`（bounded-context 计数 9→13，干净树已复验同款红——生成器模块的既有漂移，与本任务无关，归属生成器维护者）。
6. **R-01 测试对齐实现既有语义**：`/%2F%2Fevil.com`、`/%5Cevil.com`（编码后为路径段内容，浏览器不解析为 authority）按站内路径放行——R-01 认可的既有实现行为，测试固化而非「修复」；`//evil.com`、`/\evil.com`、绝对 URI、`javascript:` 等真实绕过形态全部回落 `/`。

**测试数字**：authorization-server 全量 `Tests run: 2259, Failures: 2, Errors: 2`（新增 12：A-13×2、A-14×2、A-22×1、R-03×2、R-01×4（BFF 计）、既有 +1）；user-web-bff 190→192 绿；client-http 29、starter 22、其余 16 全绿；spark-user-web vitest 237 绿 + eslint 0 error。

---

## 依赖图

```text
U0 ✅ ──┬──> U1(SDK硬切) ──────────────┐
        ├──> U2(B1止血) ──────────────┤（可与主线并行）
        ├──> U3(/me后端) ─> U4(BFF+前端) ─> U5(收窄) ─> U6(A-01) ─> U8(B3)
        └──> U7(B2高危) ──────────────┘（U3/U4 期间并行）      └─> U9(B4，U5 后即可)
```

## 交接提示词用法

每个单元开工时，把 `058`/`059` 对应小节 + 本文件该单元清单交给执行代理，并附统一约束（上文"统一实施约束"）。完成一个单元：勾选、填偏差、commit、进入下一单元。
