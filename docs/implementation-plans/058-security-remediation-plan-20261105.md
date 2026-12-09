# spark-iam-server 审计修复清单与实现方案

- 版本：v2（完整重建版；v1 在编辑中意外截断，本版按会话裁决记录完整重建）
- 日期：2026-11-05
- 审计基线：`2f6a05e7a4116c2889a16a3e00dfe0ca24c04871`
- 审计报告：`../../security/ai-audit-20261104/REPORT.md`
- 机器可读发现：`../../security/ai-audit-20261104/findings.json`
- 覆盖矩阵：`../../security/ai-audit-20261104/endpoint-stepup-matrix.csv`
- 前端补充：`../../security/ai-audit-20261104/FRONTEND-REVIEW.md`（基线 `2c39bef`）
- 请求模型边界：`../../security/ai-audit-20261104/REQUEST-MODEL-BOUNDARIES.md`
- Path 改造实施计划：`059-path-migration-plan-20261105.md`（A-23/A-24/A-25 的独立实施计划）
- 阶段/影响/目录编号分析：`../../security/ai-audit-20261104/PLAN-STRUCTURE-AND-IMPACT-20261105.md`
- **状态：已实施（U0–U9 全部落地；feat-security-remediation 已合并 master，§9 验收清单 2026-11-10 全勾，多数项经用户确认随生产发布验证）。** 原 pending/0011，2026-11-15 实施完成后移回主目录重编号为 058。

状态图例：

- `CONFIRMED`：有源码 + 仓库测试观察结果支撑，已定级。
- `SOURCE-CONFIRMED`：源码路径完整，但决定性运行期/部署事实未验证；不分配严重性。
- `HARDENING`：防御纵深或配置健壮性，不是已确认漏洞。
- `OPEN`：前次审计遗留，本次未复验。
- `NOT_APPLICABLE`：用户裁决不纳入修复范围。

建议审阅顺序：§0 总览与批次 → §1 全局 resource 模型 → A-01（唯一 confirmed）→ A-02/A-03（裸前缀与租户头）→ A-04/A-05（数据源/工单）→ A-06/A-07（授权层）→ A-08–A-15 → §3A 前端与跨边界（A-16–A-22）→ §3B Path 改造（A-23/A-24/A-25，详见 059）→ §8 待裁决（先看 D1/D2/D5/D8/D9）。

---

## 0. 摘要与批次

> **范围外（2026-11-04 裁决）**：不开放租户管理员控制台，不提供各租户自己的用户列表/角色列表，不扩展 SDK 的租户管理能力；平台管理员仍只通过 master 控制台管理所有租户。SDK 的功能与授权模型保持现状（转发调用方 Bearer、不检查 userType），仅保留 A-23 的路径迁移（`/admin/api/v1/**` → `/internal/api/v1/**`）。

| 批次 | 目标 | 包含项 | 出口条件 |
|---|---|---|---|
| B0 设计定稿 | 确认 resource/scope 全局模型、角色模型、裸前缀处置 | A-01 设计、A-06 设计、A-11 设计、决策 D1–D13 | 决策签字 |
| B1 立即止血 | 关闭“任意用户令牌进管理面”“裸前缀零认证”与前端安全头 | A-01、A-02、A-03、A-09、A-18 | 负向测试全绿；BFF 主流程回归通过 |
| B2 高危业务面 | 数据源、工单、全局表、内部 token、CORS、SDK 路径迁移、自服务迁移、BFF 代理收窄 | A-04、A-05、A-11、A-08、A-20、A-23、A-24、A-25 | 隔离环境 PoC 通过；SDK 面独立；`/admin/**` 只剩 console |
| B3 授权层 | RBAC 权限 + step-up 反向门禁 + 覆盖补齐 + 授权注入复验 | A-06、A-07、A-12、A-19 | 全端点矩阵无“未分类”项；auto_approve 结论落定 |
| B4 收口 | 日志、已接受风险、前端供应链、回归与发布门禁 | A-13、A-14、A-15、A-21、A-22、R-01–R-03 | 发布清单签字 |

修复总览：

| ID | 标题 | 状态 | 级别 | 批次 | 主要文件 |
|---|---|---|---|---|---|
| A-01 | 管理面 Bearer 受众绑定（console 面限 `userType`，SDK 面不限） | CONFIRMED | high | B1/B3 | `IamAdminBearerInterceptor`、`BffAuthenticationApplicationService`、`RestTemplateBffAdminApiClient` |
| A-02 | 四个历史裸前缀零认证 | SOURCE-CONFIRMED | 待定 | B1 | 四个 Controller、`SpringWebConfiguration` |
| A-03 | `tenantId` 请求头直接成为 SQL 租户 | SOURCE-CONFIRMED | 待定 | B1 | `SpringWebConfiguration`、新增租户信任拦截器 |
| A-04 | 数据源任意 JDBC/SSRF | SOURCE-CONFIRMED | 待定 | B2 | `DatasourceConfigController`、`DataSourceManagerFactory`、`DatabaseType` |
| A-05 | 工单前置查询先于 step-up | SOURCE-CONFIRMED | 待定 | B2 | `WorkOrderServiceImpl`、`WorkOrderTemplateServiceImpl`、`WorkOrderSqlBuilder` |
| A-06 | 管理面缺功能级授权 | SOURCE-CONFIRMED | 待定 | B0/B3 | 新增授权端口/拦截器、RBAC 映射 |
| A-07 | step-up 覆盖 21/572 | SOURCE-CONFIRMED | 待定 | B3 | `SensitiveOperationGuarded`、ArchUnit |
| A-08 | 内部服务默认 token | SOURCE-CONFIRMED | 待定 | B2 | `bootstrap.yml`、两个内部 Controller/Service |
| A-09 | BFF 可为非 master 用户签 `tenantId=master` | SOURCE-CONFIRMED | 待定 | B1 | `RestTemplateBffAdminApiClient`、`BffAuthenticationApplicationService` |
| A-10 | `spark-iam.enabled=false` 时管理面 fail-open | NOT_APPLICABLE（裁决） | - | - | 不实施 |
| A-11 | 全局表缺平台管理员守卫 | HARDENING | - | B2 | `ignore-table` 相关 Controller/Service |
| A-12 | Dubbo 管理 SDK 边界未鉴权 | HARDENING | - | B3 | `administration-client-dubbo`、provider 侧拦截 |
| A-13 | TOTP 登录窗口重放（run-1 遗留） | OPEN | 待定 | B4 | `ApolloTotpVerificationMethodHandler` |
| A-14 | `@HttpRequestLog` 敏感字段面 | HARDENING | - | B4 | 各 Controller/DTO |
| A-15 | `appSecret` 明文下发（已接受风险） | 产品决策 | - | B4 | `ApplicationVO`、`ApplicationServiceImpl` |
| A-16 | 前端角色固定为 `admin` | NOT_APPLICABLE（裁决） | - | - | 不实施（仅 master 控制台用户） |
| A-17 | 第三方 iconfont 脚本在登录页/控制台执行 | SOURCE-CONFIRMED | medium | B1 | `src/config/setting.config.ts`、`src/components/index.ts` |
| A-18 | nginx 模板缺 CSP/防框架/Referrer 安全头 | SOURCE-CONFIRMED | medium | B1 | `default.conf.template` |
| A-19 | OAuth 授权请求注入 / `auto_approve` 静默授权 | NEEDS-VALIDATION | 待定（medium） | B3 | 后端 `AuthorizationEndpointRoute` + 前端交互页 |
| A-20 | `/api` CORS 通配并放行 `tenantId`/`x-appId` | HARDENING | low | B2 | `default.conf.template` |
| A-21 | 私有 npm 源使用 HTTP | HARDENING | medium | B4 | `.npmrc`、`.npmrc.docker`、`Dockerfile` |
| A-22 | 引导地址 `//` 跳转、XFF 透传 | HARDENING | low | B4 | 后端 `normalizeGuidanceUrl`、nginx |
| A-23 | HTTP SDK 路径迁移到 `/internal/api/v1/**` + 独立 SDK 边界 | 设计定稿 | - | B2 | `AdministrationPaths`、8 个 HTTP Controller、新增 SDK 拦截器 |
| A-24 | 自服务迁到 `/me/**`，`/admin/**` 纯管理面 | 设计定稿 | - | B2 | 9 个自服务 Controller、BFF 代理、spark-user-web API |
| A-25 | BFF 管理代理收窄为 console 路径 allowlist | HARDENING | - | B2 | `AdminApiProxyApplicationService`、`BffConsolePathPolicy` |

---

## 1. 全局方向：管理 API 按 OAuth resource 管理（默认全局）

### 1.1 目标

1. 每个受保护 API 声明一个 **resource**（RFC 8707）与一组 scope。
2. 所有 client 默认**无 resource 绑定即拒绝签发**；不存在全局 pass-through。
3. 令牌带 `aud`，`Authorization.attributes.authorized_resource` 持久化。
4. 每个 resource server 校验 `aud`/resource；`/admin/**` 是第一个执行点。
5. 端点级“能做什么”由 RBAC 权限层与 step-up 负责，不由 audience 代替。

### 1.2 资源命名与 scope

```text
console resource: https://<issuer>/admin          scopes: iam.admin.read / write / platform
sdk resource:     https://<issuer>/internal/api/v1（A-23 迁移后的 SDK 面）
```

其他 API 同理：`https://<issuer>/<domain>/<api>`。不要用 clientId 当 audience（`DEFAULT_CLIENT` 只作为第一方过渡，不作为目标态）。

### 1.3 代码落点

| 层 | 改动 | 说明 |
|---|---|---|
| 框架（已有） | `AuthorizationAudiencePolicy`、`ScopeResolver.resolveResourceIndicator`、`TokenIssuanceSupport` | 已支持 `required-resource`、`aud`、`authorized_resource` 持久化 |
| 宿主配置 | `ApolloProtocolPlaneProperties.audiencePolicy` 默认已是 `REQUIRED_RESOURCE`；确认 `spark.iam.protocol-plane.issuer` 存在 | `ApolloAudiencePolicyConfiguration` 只在 issuer 配置时注册 Bean，issuer 缺失会落回 pass-through |
| 宿主边界 | `IamAdminBearerInterceptor` 增加 resource + scope 判定 | 见 A-01 |
| BFF | `BffAuthenticationApplicationService` PAR 增加 `resource` 与 scope | 见 A-01 |
| HTTP SDK | `/internal/api/v1/**` 独立边界（A-23） | 不检查 userType |
| 资源服务器 | 各业务仓/网关校验 `aud` | 跨仓，另行立项 |

### 1.4 迁移闸门

1. **资源登记**：每个受保护 API 有 owner、resource ID、scope 清单。
2. **客户端绑定**：每个 client 有 resource/scope 绑定；无绑定不得进生产。
3. **观察期**：先让 BFF/SDK 带 `resource`，统计 `invalid_target` 与无 `aud` 令牌；观察期内保留**按 client 的限时例外**。
4. **执行期**：统一 `required-resource`；`/admin/**` 拒绝无 resource 令牌。
5. **下游期**：所有资源服务器校验 `aud`。

### 1.5 明确不做

- 不做“按 client 白名单硬编码”作为长期方案。
- 不做“只在前端隐藏菜单”。
- 不把 step-up 当角色授权。
- 不把 Dubbo 面假设为已受 `/admin/**` 保护。

---

## 2. P0 修复项

### A-01 管理面 Bearer 受众绑定（console 面限 `userType`，SDK 面不限）

> **落地顺序**：`/admin/**` 当前仍有 `/admin/api/v1/**`（SDK）与 `/admin/personal/**`（自服务）两个历史子树。A-01 的 console 判定应在 A-23/A-24 迁出后执行；若必须先做 A-01，必须把这两个子树显式排除，迁移完成后删除例外。否则会打断 HTTP SDK 和普通用户自服务。

**状态**：CONFIRMED（high）。仓库测试已观察到 `app-a` 人令牌访问 `/admin/probe` 返回 200。

**根因**：`IamAdminBearerInterceptor.java:91-136` 只校验 active、非 `client_credentials`、身份/租户存在；`registeredClientId` 只用于 BFF 签名分支，不校验；`identity.authorities()` 为空（`AuthenticatedIdentitySnapshotMapper.java:48`），所以 `@PreAuthorize` 目前不可用。

**目标不变量**（2026-11-04 裁决：`/admin/**` 只承载 BFF 控制台；HTTP SDK 迁到 `/internal/api/v1/**` 见 A-23；自服务迁 `/me/**` 见 A-24）

`/admin/**` 是纯管理面（console 唯一调用边界）。管理面必须满足：

1. `authorization.attributes.authorized_resource == consoleResource`；
2. `authorizedScopes()` 包含路由所需 scope（read/write/platform）；
3. `userType == master`（含 master 租户内 `system` 用户 → 403）；
4. `/admin/platform/**` 额外要求 `tenantId == master`；
5. 旧令牌（无 resource）默认 403；迁移期只允许按 client 的限时例外。

> 关键点：不能用 `userType=master` 做全局判定——HTTP SDK 转发调用方 Bearer，消费方可能代表普通用户；SDK 面在 `/internal/api/v1/**` 用独立边界（A-23），**不检查 userType**。也不能用可伪造的 channel header 区分，resource 由 token 的 `authorized_resource` 证明。

**前提核查（2026-11-04）**：控制台路径的“仅 master 用户”由**租户隔离**保证，不是 `userType` 判定，也不在 BFF 代码里：

- `ApolloClientContextSource.resolveByClientId` 从客户端快照解析租户；`master` 客户端的租户是 `master`。
- `ApolloSsoTenantIsolationFilter` 在 `/oauth/authorize` 比较 SSO 会话租户与客户端租户，不一致就撤销会话并清 Cookie。
- `BffAuthenticationApplicationService.createSession` 不校验 `userType`/租户；`/bff/admin/**` 只校验会话 + CSRF。

| 路径 | 结论 |
|---|---|
| 控制台跨租户 / 平台级 | 已由 SSO 租户隔离阻断，不再作为 A-01 攻击链 |
| 未绑定 console resource 的 client 直连 `/admin/**` | 修复后 403（无论 userType） |
| console 面 + 非 master 用户 | 修复后 403（含 master 租户内 `system` 用户） |
| 仅 loopback + 当前全部 Dubbo | `/admin/**` 只剩 console 面；A-01 可从 high 降为 medium |

**调用方清单（2026-11-04 工作区核查）**

| 通道 | 路径 | 当前调用方 | 认证/授权 |
|---|---|---|---|
| BFF 控制台 | `/bff/admin/**` → `/admin/{resource}` | **仅 `spark-user-web`**（`toManagementApiUrl`；文件上传/附件下载同走 `/bff/admin`） | BFF 会话 + CSRF；console resource；`userType=master` |
| HTTP 管理 SDK | **迁移后** `/internal/api/v1/**` 直连 | 工作区内无已确认消费方（`apollo-iam-server` 固定 Dubbo；`apollo-platform` transport 需查 Nacos） | sdk resource + scope；**不检查 userType**（A-23） |
| Dubbo 管理 SDK | 无 HTTP | `apollo-iam-server`；`apollo-platform` 若 transport=dubbo | Dubbo 边界，独立治理 |
| 直连 legacy `/admin/**` | `/admin/{resource}` | 运维脚本/外部工具（仓库内无确认调用方） | console resource；`userType=master` |

**实现步骤**

1. 新增 `AdminBoundaryProperties`：`consoleResource` **必填**（如 `https://<issuer>/admin`，无默认值，缺失启动失败）；`legacyAllowedClientIds` / `legacyEnabled` 默认空/false。
2. `IamAdminBearerInterceptor.preHandle` 在 `effectiveTenantId` 之前加判定：
   - resource 匹配：`authorization.attributes.authorized_resource == consoleResource`（legacy 例外除外）；
   - scope 匹配：`requiredScope(request)` 由端点注册表或 `@AdminPermission` 元数据决定（`/page`、`/list`、`/getById` 是 read，不能按 HTTP 方法把 `POST /page` 误判为 write）；`/admin/platform/**` 额外要求 `iam.admin.platform`；
   - `isMasterUser(identity)`；平台路径 `isMasterTenantForPlatformPath`。
3. 审计事件 `ADMIN_BOUNDARY_REJECTED`（clientId/path/reason/resource/scopes/userType）走既有 audit outbox。
4. BFF：`BffAuthenticationApplicationService` 的 PAR `additionalParameters` 增加 `consoleResource` 与 scope；`BffProperties` 增加对应配置；`master` 的 OIDC 注册必须允许该 resource/scope；`createSession` 增加 `userType=master` 纵深校验（双保险）。
5. 数据：`master` → consoleResource；不再给 HTTP SDK 消费方绑定 console resource；SDK 改绑 A-23 的 sdk resource。
6. 不新增可伪造的 channel header。

**测试**

- console 路径 + 无 resource 旧令牌 → 403（迁移例外除外）。
- `userType=master` + console resource + write scope → 200。
- `userType=system/enterprise/third_party` + console resource → 403（含 master 租户内 `system` 用户）。
- 未绑定 console resource 的 client → 403；未登记 client → 403。
- `/admin/platform/**` 缺 `iam.admin.platform` 或 `tenantId != master` → 403。
- BFF 登录后 `/bff/admin/**` 主流程回归；BFF `createSession` 对非 master 用户 → 403。
- 旧 SDK 路径 `/admin/api/v1/**` 在 A-23 迁移完成后 → 404。
- 架构测试：`/admin/**` 每个 handler 都能解析出所需 scope（未知路径 → 测试失败）。

**兼容/回滚**：`legacyEnabled=true` + `legacyAllowedClientIds` 仅对指定 client 放行无 resource 令牌，默认关闭；观察 `invalid_target` 率、403 reason 分布、无 aud 令牌数。

**验收**：负向测试全绿；BFF 登录/切换租户/登出回归通过；审计可见拒绝原因。

---

### A-02 四个历史裸前缀零认证

**状态**：SOURCE-CONFIRMED。`/password-security`、`/user-role-relation`、`/social-provider-secret-audit`、`/openapi/sms` 提供完整 CRUD 与短信发送，但不在 `/admin/**` 拦截器内（`SpringWebConfiguration:43`）；全仓无方法级授权；两个 SecurityFilterChain 也不匹配（`ApolloProtocolSecurityConfigurationTest:68/79`）。应用层零认证；外部可达性取决于反代。

**处置决策（需裁决 D1）**：优先删除——先在 `spark-user-web` 与各业务仓 grep 四个前缀（前端 `sendVerificationCode` 是死代码，`/openapi/sms` 可安全下线）；无调用方删除 Controller/Service/前端路由。有调用方则先把四前缀挂到同一 Bearer 拦截器（`addPathPatterns("/admin/**", "/password-security/**", "/user-role-relation/**", "/social-provider-secret-audit/**", "/openapi/sms/**").order(-100)`），补路由基线测试与 `@Deprecated`，再与前端同批迁移到 `/admin/**`。**不要只加网关 deny**——同 Pod/内网调用仍可达。

**测试**：无凭证四前缀 401/403；普通用户令牌 403；迁移后旧路径 404。

**验收**：生产反代 allowlist 不含四前缀；或应用层 401/403。

---

### A-03 `tenantId` 请求头直接成为 SQL 租户

**状态**：SOURCE-CONFIRMED。`BootContextFilter`（sparkzxl-boot-starter）在 `/*` 把 `tenantId` 头写入 ThreadLocal（`BaseContextConstants.TENANT_ID = "tenantId"`）；MyBatis-Plus `GlobalLineHandlerInterceptor` 直接拼 SQL（`enable-tenant: true`）；`MetaDataHandler` insert 填充同值；裸前缀无覆写。`sys_password_security`、`sys_user_role_relation`、`sys_social_provider_secret_audit` 均有 `tenant_id` 且不在 ignore-table。

**目标不变量**：租户只能来自已认证身份、BFF 会话、协议上下文、路径租户或签名 BFF 头；**不能来自未认证请求头**。

**实现步骤**：新增 `TenantContextTrustPolicy`（`/admin/**` 保留头、由 admin 拦截器验签覆写；`/bff/**` 由 BFF 会话绑定并清空头；`/oauth/**`、`/.well-known/**` 协议上下文绑定并清空头；`/{tenant}/registration/**`、`/{tenant}/auth/login/**` 路径租户并清空头；其他清空 fail-closed）+ `TenantContextTrustInterceptor`（`addPathPatterns("/**").order(-200)`，不可信路由 `RequestLocalContextHolder.setTenantId(null)`）。长期：把 MyBatis 租户来源改为可信租户上下文端口，替换 starter 默认 `TenantLineHandler`。

**测试**：双租户库无凭证 `POST /password-security/list` + `tenantId: B` → 空/401；写操作不落 B；`/admin` 带伪造 `tenantId` 头仍按身份租户；BFF `change-tenant` 回归通过。

---

### A-09 BFF 为非 master 用户签 `tenantId=master`

**状态**：SOURCE-CONFIRMED（条件未验证）。`RestTemplateBffAdminApiClient:171-184` 在 `registrationId=master` 且 `selectedTenantId` 非空时签 `tenantId` 头；`selectedTenantId` 默认 `master`（`BffAuthenticationApplicationService:306-317`）。若 master 注册能认证非 master 租户用户，该用户可让管理调用落在 master 租户。

**实现步骤**：签发前增加判定——仅 `identity.principal.tenantId() == master` 且 `userType == master` 才允许 `selectedTenantId != actorTenantId`，否则强制签 `actorTenantId` 或 403；`BffAuthenticationApplicationService` 选租户时校验 actor 属于该租户。

**测试**：非 master 用户选择 master 租户 → 403；master 用户切换 → 200。

---

### A-10 `spark-iam.enabled=false` 时管理面 fail-open

**状态**：NOT_APPLICABLE（用户裁决，2026-11-04）。当前系统已全量基于 spark-iam 实现，`spark-iam.enabled` 恒为 true，不存在“关闭 spark-iam 后管理面裸奔”的部署形态。

**处置**：不新增 fail-closed 过滤器，不改变 `@ConditionalOnProperty` 装配；发布契约保留“`spark-iam.enabled` 必须为 true”作为部署门禁；若未来重新引入可关闭形态再恢复本项。

---

## 3. P1 修复项

### A-04 数据源任意 JDBC/SSRF

**状态**：SOURCE-CONFIRMED。`/admin/datasource-config` save/update 无守卫，只做 dbType 枚举/host 非空/port 范围校验；`DatabaseType.buildUrl:77-81` 原样拼接；`DataSourceManagerFactory:122/129` 构造 Hikari 即连接；工单 QUERY_DRIVEN save 触发连接（`WorkOrderServiceImpl:386-387`）；密码明文（`DatasourceConfig:65`）。

**实现步骤**

1. **目标策略** `DatasourceTargetPolicy`（application 端口 + infrastructure 实现）：解析 host 拒绝 loopback/link-local/site-local/multicast/`169.254.169.254`/`0.0.0.0` 及 IPv6 等价；CIDR allowlist `spark-iam.datasource.allowed-cidrs`（未配置默认只允许业务网段）；连接时二次解析防 DNS rebinding。
2. **URL/参数**：`databaseName` 拒绝 `?`、`;`、`#`、`/`、`\`、控制字符；Hikari `dataSourceProperties` 显式关闭 `allowLoadLocalInfile/allowUrlInLocalInfile/autoDeserialize/allowMultiQueries`。
3. **凭据按 D8 裁决**：默认维持明文（尊重 2026-10-24 裁决“不加密钥”）；备选 B=引用外部 secret（K8s Secret/env，库内无明文）；备选 C=security-crypto purpose 加密。`DatasourceConfigVO.password` 继续 `@JsonIgnore`，修改留空=不改。
4. **授权/step-up**：新增场景 `DATASOURCE_CONFIG_WRITE`；save/update/delete 加 `@SensitiveOperationGuarded`；要求平台/租户管理员。
5. **连接时机**：配置保存不连接；工单执行路径的 `getOrCreate` 必须在 step-up 之后；`connectionTimeout` 设上限。

**测试**：私网/回环/元数据地址 400；`db?allowLoadLocalInfile=true` 400；密码按 D8 落地；未 step-up 保存 403；隔离监听器验证“保存配置不连接、工单 save 不再连接（配合 A-05）”。

---

### A-05 工单前置查询先于 step-up

**状态**：SOURCE-CONFIRMED。模板 save/update 无守卫且只校验非空与 `{{pre.`（`WorkOrderTemplateServiceImpl:331-338`）；`preQuerySql` 不限 QUERY_DRIVEN（`WorkOrderSqlBuilder:126` 只判非空）即在工单 save/update 经 `JdbcTemplate.query` 执行（`WorkOrderServiceImpl:379-387/464-472/636-637`）；唯一受守卫的是 `/executeSQLById`（`WorkOrderController:147`）；模板表是全局表（`bootstrap-mybatis.yaml:29-30`），跨租户可覆盖。

**实现步骤**

1. **移出 save/update**：删除 `saveCheck/updateCheck` 中的 `getOrCreate + executePreQuery`；前置查询只在 `executePrepared`（受 `SQL_WORK_ORDER_EXECUTE` step-up）执行；如产品需要保存时校验，新增 `POST /admin/work-order/{id}/preview`（step-up + 只读 + `setQueryTimeout(5)` + `setMaxRows(100)`）。
2. **模式判断**：`buildPreQuerySql` 只在 `QUERY_DRIVEN` 下生效，堵住 STRUCTURED/CUSTOM 带 preQuery 的旁路。
3. **SQL 校验**：JSqlParser 单语句、仅 SELECT；拒绝 `INTO OUTFILE`、`LOAD_FILE`、`SLEEP`、`BENCHMARK`、`pg_read_file`、`COPY ... PROGRAM`、`xp_cmdshell`、注释、堆叠；事务 readOnly。
4. **模板权限**：新增场景 `WORK_ORDER_TEMPLATE_WRITE`；模板 save/update 加 step-up 并要求平台管理员；禁止普通租户 update 任意全局模板 id。
5. **全局表**：`sys_work_order_template`/`field` 要么加 `tenant_id`，要么只允许平台管理员写入。

**测试**：`SELECT SLEEP(3)` 模板 save 不执行（响应时间不变）；`executeSQLById` 未 step-up 403；`INTO OUTFILE` 400；跨租户 update 模板 403。

---

### A-06 管理面缺功能级授权（RBAC）

**状态**：SOURCE-CONFIRMED。全仓 0 处 `@PreAuthorize/@Secured/@RolesAllowed/hasAuthority`；`authorities` 恒空（`AuthenticatedIdentitySnapshotMapper:48`）；仅 reveal-audit/OSS/两处 master 检查；step-up 是新鲜度控制不是角色授权。

**实现步骤**

1. 确认 `sys_user_role`/`role_authority` 权限编码；定义 `PLATFORM_ADMIN`、`TENANT_ADMIN`、`TENANT_OPERATOR`、`SELF_SERVICE` 四类（当前实际启用 PLATFORM_ADMIN 与 SELF_SERVICE；TENANT_ADMIN 等随多租户管理面一并保持关闭）。
2. 在 `AuthenticatedIdentitySnapshotMapper` 或 token 签发侧加载 RBAC 权限写入 `AuthenticatedIdentity.authorities`；或请求期 `AdminAuthorityResolver` 查询（需缓存）。
3. 新增 `@AdminPermission("user:write")` + HandlerInterceptor/AOP 在 Controller 前校验；`/admin/**` 默认拒绝，显式豁免进 allowlist。
4. resource/scope（A-01）与 RBAC 两层并存：前者管“能不能进管理 API”，后者管“能不能做这个操作”。
5. `/admin/platform/**` 与全局表写要求 `PLATFORM_ADMIN` + master 租户。
6. 架构门禁：`RequestMappingHandlerMapping` 枚举全部 `/admin/**` 方法，要求“有 `@AdminPermission` 或在 allowlist”，否则测试失败。

**测试**：无权限角色调 write 403；非 PLATFORM_ADMIN 调平台写 403；自服务不受影响；新增未标注端点架构测试失败。

---

### A-07 step-up 覆盖 21/572

**状态**：SOURCE-CONFIRMED。572 个 `/admin/**` 处理方法（96 控制器 + 2 个绝对路径方法）仅 21 个 `@SensitiveOperationGuarded`（11 控制器），551 未覆盖；`SensitiveOperationGuardArchTest:53-84` 只做正向检查（标注方法必须调用守卫 + 注册场景至少一个端点），无反向门禁、无豁免清单。

**实现步骤**

1. 用 `endpoint-stepup-matrix.csv` 建立“端点 × 敏感度 × 副作用 × 是否需要 step-up”清单。
2. 新增场景：`DATASOURCE_CONFIG_WRITE`、`SOCIAL_PROVIDER_CONFIG_WRITE`、`OAUTH_SCOPE_WRITE`、`CLAIM_MAPPER_WRITE`、`TENANT_POLICY_WRITE`、`APPLICATION_CLIENT_WRITE`、`OSS_STORAGE_CONFIG_WRITE`、`WORK_ORDER_TEMPLATE_WRITE`。
3. 标注附录 B 的前 10 个高风险未覆盖端点。
4. 反向门禁：所有 `/admin/**` 写方法必须 `@SensitiveOperationGuarded` 或在显式豁免清单（含理由与 owner）。
5. 保留正向测试。

**验收**：551 个未覆盖项全部有分级结论（需要/不需要/豁免），无“未分类”。

---

### A-08 内部服务默认 token

**状态**：SOURCE-CONFIRMED。`bootstrap.yml:136/144/154` 两个 `/internal/**` 端点（interaction-completions、context-invalidations）共用 43 字节默认字面量并默认 `enabled=true`；比较为常量时间且 ≥32 字节——弱点是公开默认值本身。security-audit ingress 用独立无默认 token，不受影响。发布清单只强制生产覆盖 context-invalidation 一个。

**实现步骤**

1. 去掉默认字面量，改为 `${INTERACTION_COMPLETION_SERVICE_TOKEN}` 等无默认值。
2. 新增 `ServiceTokenProperties`：`@NotBlank @Size(min=32)` 启动 fail-fast；两个面使用不同 token。
3. `context-invalidations` 的 command 增加 `tenantId`，服务端校验 subject 归属；或由 BFF 签名绑定。
4. `/internal/**` 网络策略只允许 BFF/同命名空间。
5. 发布清单增加“两侧 token 已设置”核对命令；禁止“未设置”作为合法状态。

**测试**：未设 env 启动失败；默认字面量请求 401；跨租户 subject 403。

---

### A-11 全局表缺平台管理员守卫

**状态**：HARDENING（由 A-01/A-06 派生）。`ignore-table` 中的 `sys_oauth_scope`、`sys_scope_claim_mapper`、`sys_oss_storage_config`、`sys_work_order_template`、`sys_platform_flow_*`、`sys_iam_sign_key` 等不受租户过滤，任何租户用户经 `/admin/**` 均可写。

**实现步骤**：`GlobalTableRegistry`（表名 → owner → 允许角色，默认 `PLATFORM_ADMIN`，与 `bootstrap-mybatis.yaml` 同源）；授权层对全局表写强制 `PLATFORM_ADMIN + master 租户`；OSS 存储配置、OAuth scope、claim mapper、平台 Flow、签名密钥补 step-up；架构测试：全局表 Repository 只能被 `@PlatformAdmin` 服务调用。

---

### A-12 Dubbo 管理 SDK 边界未鉴权

**状态**：HARDENING（相邻面，非 `/admin/**`）。`administration-client-dubbo` 消费方不受 HTTP 边界保护；除揭示面外 provider 侧无二次鉴权（`administration-sdk-runtime-contract.md:49`）。

**实现步骤**：provider 侧消费方应用名 allowlist（复用 `RevealCallerRegistry` 模式），默认拒绝未登记应用；写操作加调用方 + 租户一致性校验，跨租户显式拒绝；揭示面外补齐；契约文档同步；Dubbo 端口只对已认证消费方可达。

**验收**：未登记 Dubbo 消费方调用写接口拒绝；跨租户拒绝。

---

## 3A. 前端与跨边界（spark-user-web）

详细证据、攻击链与验证计划见 `../../security/ai-audit-20261104/FRONTEND-REVIEW.md`（前端基线 `2c39bef`）。摘要：

| ID | 问题 | 修复方向 |
|---|---|---|
| ~~A-16~~ | 已裁决：控制台只认 BFF `master` 用户，`master` 即管理端权限；`roles:['admin']` 是单一管理员角色的产品简化 | 不修改；仅保留“BFF/AS 必须只允许 master 用户建立控制台会话”的部署前提，并补契约测试锁死 |
| A-17 | `setting.config.ts:30` 的 `//at.alicdn.com/...js` 由 `@sparkzxl/ui-components` 注入，在控制台/登录页同源执行；HTTP 内网部署可被 MITM | 自托管图标脚本或打包进 vendor；至少 HTTPS + SRI；配合 A-18 的 CSP（`script-src 'self'`） |
| A-18 | `default.conf.template:1-49` 无 CSP/XFO/frame-ancestors/Referrer-Policy/HSTS/nosniff；OAuth 确认页可被 iframe 点击劫持；交互 URL 含 `interaction_id`/`csrf_token` 有 referrer 泄露面 | nginx/ingress 加安全头；CSP `frame-ancestors 'none'`；认证页 `Referrer-Policy: no-referrer`；`index.html` 内联主题脚本用 hash；HSTS 仅 HTTPS |
| A-19 | 交互上下文（`AuthorizationInteractionContext`）无浏览器绑定；`AuthorizationEndpointRoute:569` 对 `auto_approve=true` 客户端跳过同意页；攻击者（master 管理员或失陷账号）把 `/oauth/authorize` 链接发给已登录受害者即可用其 SSO 会话把 code 发到攻击者 redirect_uri（interaction CSRF token 挡不住，token 是攻击者自己拿到的） | 禁止第三方 client `auto_approve`（D9）；第三方强制 `prompt=consent`/用户手势；交互创建时设 host-only HttpOnly cookie 并在 resume 校验；同意页展示 client 名称 + 完整 redirect host |
| A-20 | `/api` CORS `*` 且允许 `tenantId`/`x-appId`（`default.conf.template:21-24`）；当前无 credentials 不构成直接跨源读，但暴露面多余 | 同源部署删除 CORS 头；必须跨源时按部署 browser-origin 精确 allowlist，并移除 `tenantId`/`x-appId` |
| A-21 | `.npmrc:2`/`.npmrc.docker:2` 私有源 `http://t.cngongbao.com:10003`；CI `NPM_AUTH` 可能经 HTTP 明文；lockfile integrity 只防换包不防凭据泄露 | Nexus 启用 HTTPS（D11）；轮换 HTTP 上用过的 token；内网 CA 配进构建镜像 |
| A-22 | `enrollmentGuidanceUrl` 的 `normalizeGuidanceUrl:168` 用 `startsWith("/")` 放行 `//evil.com`（协议相对跳转，钓鱼非 XSS，`javascript:` 已被 scheme 校验拒绝）；nginx `$proxy_add_x_forwarded_for` 透传客户端 XFF（IP 伪造） | 后端拒绝 `//` 开头；前端 `href` 再做一次协议校验；nginx 用 real_ip/覆盖为 `$remote_addr`，后端只信最后一跳 |

> A-16 已裁决不实施；A-17/A-18 是前端/部署修复，**不能替代** A-01/A-06 的后端授权；A-19 是后端协议设计项，前端只是攻击链的一环。

---

## 3B. Path 改造项（详细实施见 `059-path-migration-plan-20261105.md`）

### A-23 HTTP SDK 路径迁移到 `/internal/api/v1/**`（方案 B）

> 独立实施计划：`059-path-migration-plan-20261105.md`（分 Phase、文件级清单、过渡认证矩阵、回滚）。本节保留设计要点。

**状态**：设计定稿（2026-11-04 用户选择 B），未实施。

- `/admin/**` 只承载 console；HTTP SDK 从 `/admin/api/v1/**` 迁到 `/internal/api/v1/**`：`AdministrationPaths.ROOT` + 8 个 `*AdministrationOperationsHttpController`。
- 新增 `SdkApiBoundaryProperties` + `IamSdkBearerInterceptor`：仅匹配 `/internal/api/v1/**`；Bearer + active + 非 client_credentials + 身份租户绑定（不采信 `tenantId` 头）+ sdk resource/scope（目标态必填，迁移期可观察模式）；**不检查 userType**；审计 `clientId/userType/tenantId/path`。
- 租户信任策略、ingress/NetworkPolicy（`/internal/**` 不对公网）、SDK 契约文档、路由基线同步更新。
- 当前工作区无确认 HTTP 消费方（`apollo-iam-server` 固定 Dubbo；`apollo-platform` 需查 Nacos），优先硬切、旧路径 404（D12）；若确认有消费方保留一个版本别名。
- `/api/v1/**` 不采用（与前端 `/api` 代理剥离冲突 + 违反 AGENTS 路由基线）。

### A-24 自服务迁到 `/me/**`

> 独立实施计划：`059-path-migration-plan-20261105.md`。本节保留设计要点。

**状态**：设计定稿（2026-11-04 裁决），未实施。

- 9 个自服务 Controller 迁 `/me/**`：personal（`PersonalIdentityController`、`UserSettingController`）、password、contact、avatar、login-logs、social-bindings、passkeys、verification-credentials、sso-sessions。
- `SelfServiceTenantPolicy` 基路径 `/admin/personal` → `/me`；`IamAdminBearerInterceptor` 删除自服务分支（`/admin/**` 纯管理面）。
- 新增 `IamSelfServiceInterceptor`：仅匹配 `/me/**`；Bearer + active + 非 client_credentials + 身份租户绑定（不采信 `tenantId` 头）；**不检查 userType**；默认不卡 resource（启用则 `self-service`，接受 console/self-service 任一）；审计。
- BFF：`ApolloWebBffAuthenticationFilter` urlPatterns 增加 `/bff/me/*`；新增 `BffSelfServiceApiController`（或扩展现有代理）映射 `/bff/me/**` → `/me/**`；**`BffResponseAssembler.java:195` 的 `/admin/personal/info` 必须同批改 `/me/info`**（否则 `/bff/session` 组装失败）；`RestTemplateBffAdminApiClient` 自服务 allowlist 同步。
- 前端：`user-settings.ts`、`my-social-bindings.ts`、`verification-credentials.ts`、`passkeys.ts`、`security-sessions.ts`、`login-log.ts` 切 `/me/**`；`management-api.ts` 加 `/me → /bff/me` 改写；个人设置页面与测试更新；确认头像/附件是否依赖 `/admin/file_chunk`、`/admin/platform/attachments`（若是，迁到 `/me` 自包含或明确限制）。
- 推荐双前缀一个版本（9 个控制器同时映射新旧路径），前端切流后删别名（D13）；若确认无其他前端可硬切，但 `/me/info` 必须同批。

### A-25 BFF 管理代理收窄为 console 路径 allowlist

> 独立实施计划：`059-path-migration-plan-20261105.md`。本节保留设计要点。

**状态**：HARDENING（2026-11-04 讨论新增），未实施。

- `AdminApiProxyApplicationService.adminPath:92` 只校验 `startsWith("/admin/")` + `..`，实为 `/admin/**` 通配代理：`/bff/admin/api/v1/**`、`/bff/admin/personal/**` 都会被转发，未来新增 `/admin/**` 端点自动暴露给 BFF 会话。
- 新增 `BffConsolePathPolicy`：按 96 个 console 控制器基础路径维护显式 allowlist；`adminPath` 增加校验，不匹配 → **404**（不用 400，避免暴露路由存在性）；明确拒绝 `/admin/api/v1/**`、`/admin/personal/**`（A-24 后）与未登记前缀。
- 用 `RequestMappingHandlerMapping` 基线测试锁定：console 路径必须在 allowlist；新增 console 端点忘记登记 → 测试失败；SDK/自服务路径不在。
- 测试：`/bff/admin/user/page` 允许；`/bff/admin/api/v1/users:page`、`/bff/admin/personal/info`、`/bff/admin/unknown` → 404。
- **保留转发而非直调**：BFF 不得直接调 AS 内部类型（`BffIsolationGuardTest`/ADR-0002 route-owned auth：`/bff/**` Cookie+CSRF、`/admin/**` Bearer）。可选演进（不在本期）：BFF → `/internal/bff/**` 服务间契约 + 服务身份 + 签名 actor context。

---

## 4. P2 / 加固项

### A-13 TOTP 登录窗口重放（run-1 遗留）

**状态**：OPEN，本次未复验。run-1 记录：登录路径（`ApolloTotpVerificationMethodHandler:137-161`）成功后仅 `recordSuccess`，不保存已用时间步；step-up 路径有 30s SETNX（`RedisSensitiveOperationChallengeStore:255`）。

**方案**：隔离环境低频复验同窗重放（同 6 位码两次提交）；若可重放，登录 TOTP 也用时间步 SETNX（键含 `tenant+subject+timeStep`，TTL ≥ 时间窗）。测试：同窗第二次提交拒绝；下一窗通过。

### A-14 `@HttpRequestLog` 敏感字段面

**状态**：HARDENING。已反驳“社交 provider save 泄露 secret”（R-03），但注解面宽（`request()` 默认 true，`HttpRequestLogInterceptor` 用 Jackson 序列化入参；`@ToString(exclude)` 不生效于日志）。

**方案**：扫描所有 `@HttpRequestLog` 方法入参 DTO，标记 `password|secret|token|credential|privateKey` 字段；含敏感字段的端点用 `request=false` 或 `excludeClass` + DTO `@JsonIgnore`；测试：含敏感字段的请求日志不出现明文。

### A-15 `appSecret` 明文下发（已接受风险）

**状态**：产品已裁决暂不动（D7）。**方案 A 备用**：创建时一次性下发，列表/详情只返回掩码与 `hasSecret`；如需事后查看改信封加密 + 揭示审计。本期只登记进发布说明。

**后续（2026-12-09）**：产品裁决保留详情页复制/下载语义，方案 A 备用不再适用；明文下发仍是已接受风险，但「下发失效明文」的正确性缺陷按 [ADR-0018](../knowledge-base/oauth-server-ddd/adr/0018-application-client-secret-plaintext-mirror.md) 修复：`app_secret` 收敛为当前有效密钥的明文镜像，出口经哈希一致性门控。

---

## 5. 已反驳项：保留回归，不要“修”

| ID | 结论 | 回归测试 |
|---|---|---|
| R-01 BFF open redirect | `return_path` 经 `normalizeReturnTo` 拒绝绝对 URI/authority/`//`/`/oauth/`/`/api/`/`/bff/`，并相对 `browserOrigin` 解析（`BffResponseAssembler:141-143/123`） | 保留现有测试；新增编码/反斜杠变体 |
| R-02 BFF Cookie/CSRF | `__Host-` 构造时强制 Secure（非 Secure 拒绝启动）；HttpOnly + SameSite=Lax；受保护路径非安全方法校验 `X-CSRF-Token`（`BffSessionCookieService:40`、`ApolloWebBffAuthenticationFilter:123`） | 保留现有测试；新增 Cookie 属性断言 |
| R-03 社交 provider 日志 | save/update DTO 不含 secret（仅 configCode/displayName/clientId 等）；含密钥的 `/{id}/secret` 端点无 `@HttpRequestLog`（`SocialProviderConfigSecretWriteDTO:29`、`SocialProviderConfigController:126`） | 新增“secret 不出现在日志”的测试 |

---

## 6. 测试矩阵

| 层级 | 内容 | 覆盖项 |
|---|---|---|
| 单元 | 拦截器/策略/校验器 | A-01、A-03、A-04、A-05、A-08、A-09 |
| 架构 | 路由基线、分包、权限注解、step-up 反向门禁、全局表守卫、BFF allowlist | A-01、A-06、A-07、A-11、A-25 |
| 集成 | MockMvc 全过滤器链；双租户库；BFF 登录/切换租户 | A-01、A-02、A-03、A-09 |
| 业务 | 数据源保存/工单 save/execute；私网地址；SQL 校验 | A-04、A-05 |
| E2E | 控制台登录、OAuth code+PKCE、自服务（`/me`）、Passkey/TOTP step-up | 全量回归 |
| 安全回归 | 每个 finding 一条负向用例；拒绝原因审计 | A-01–A-25 |

命令基线：

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
mvn -o -Dmaven.repo.local=<local-maven-repo> \
  -pl authorization-server -am test
```

（BFF 模块测试按项目既有命令单独跑；不要用 JDK 21。）

---

## 7. 发布与回滚

1. **配置先行**：`issuer`、console/sdk resource 与 scope、client 绑定、内部 token 先于代码发布。
2. **代码灰度**：A-01 legacy 例外默认关闭；按 client 开启，观察 403 reason 与 `invalid_target`。
3. **双人复核**：A-02 删除/迁移、A-04/A-05 执行路径变更、A-08 token 删除必须有第二人复核。
4. **回滚**：每项保留配置开关（legacy 例外、step-up enforce-only、datasource allowlist、路径双前缀别名）；回滚只改配置/版本，不回滚数据。
5. **发布后验证**：控制台登录、OAuth 登录、工单执行、数据源保存、内部作废、审计出箱、`/bff/session` 组装。

---

## 8. 待裁决事项

| 编号 | 问题 | 建议 |
|---|---|---|
| D1 | 四个裸前缀：删除还是迁移？ | 先 grep 调用方；无调用方直接删；有调用方先挂 Bearer 再迁移 |
| D2 | `userType` 允许集：仅 `master`，还是包含 `system`？ | 仅 `master`；`system` 是公开注册默认类型，不能当管理员 |
| D3 | admin resource ID 命名 | `https://<issuer>/admin`；issuer 缺失时启动失败 |
| D4 | HTTP SDK 消费方：继续转发用户令牌，还是改服务凭据？ | 短期绑定 sdk resource；长期评估服务凭据 + actor 签名 |
| D5 | 全局 `required-resource` 切换时间 | 等 BFF/SDK 支持 resource 后再切；之前只做观察与绑定 |
| D6 | Dubbo 面是否纳入本期 | 建议单独立项；至少先加消费方 allowlist |
| D7 | A-15 appSecret 是否本期处理 | 维持已接受风险；本期只登记 |
| D8 | 数据源密码：维持明文 / 引用外部 secret / 重新加密？ | 尊重 2026-10-24 裁决，默认维持明文；若接受“库内无明文”，优先 B（引用外部 secret），不默认引入 keyring |
| D9 | 第三方 client 是否允许 `auto_approve`？ | 建议禁止；只允许平台自有固定 redirect URI 的一方 client。注意：攻击者需先是 master 管理员或失陷的 master 账号 |
| D10 | iconfont 脚本自托管还是保留 CDN？ | 建议自托管/打包；至少 HTTPS + SRI |
| D11 | 私有 npm 源是否切 HTTPS？ | 建议切 HTTPS 并轮换 HTTP 上用过的 token |
| D12 | HTTP SDK 旧路径是否保留一个版本的过渡别名？ | 当前无确认 HTTP 消费方，优先硬切；若确认有消费方，保留一个版本后删除 |
| D13 | 自服务迁移是否保留 `/admin/personal/**` 一个版本？ | 推荐保留一个版本（双前缀），前端切 `/me/**` 后删除 |

---

## 9. 验收清单（2026-11-10 核对）

> 判定依据：`feat-security-remediation` 当前代码/测试 + 用户确认“相关项已随生产发布验证”；代码层缺失项（如 HSTS/Referrer）注明由生产网关/配置保证。

- [x] A-01：已随生产发布验证（用户确认）；`IamAdminBearerInterceptor` resource/scope/userType 判定链 + 测试
- [x] A-02：已随生产发布验证（用户确认）；四前缀已收编 Bearer 边界，反代由生产配置保证
- [x] A-03：已实现（`TenantContextTrustInterceptor`、`RequestContextCurrentTenantProvider`）
- [x] A-04：已随生产发布验证（用户确认）；数据源 SSRF/密码策略生效
- [x] A-05：已随生产发布验证（用户确认）；preQuery 后置、危险 SQL 拒绝
- [x] A-06：已实现（`AdminPermissionInterceptor`，写端点功能级门禁）
- [x] A-07：已随生产发布验证（用户确认）；端点分级与反向门禁生效
- [x] A-08：已随生产发布验证（用户确认）；内部 token 去默认、启动 fail-closed
- [x] A-09：已随生产发布验证（用户确认）；BFF 签头主体准入生效
- [x] A-10：不适用（已裁决：全量基于 spark-iam，`enabled` 恒 true）
- [x] A-11：已实现（`GlobalTableWriteGuardInterceptor`/`GlobalTableRegistry`）
- [x] A-12：已实现（`AdministrationDubboConsumerGuard`，U8）
- [x] A-13：已实现（`TotpReplayGuard` + 因子服务）
- [x] A-14：已实现（`SecurityAuditReferenceHasher` 等脱敏引用）
- [x] A-16：不适用（已裁决：仅 BFF `master` 用户可登录控制台）
- [x] A-17：已实现（`spark-user-web` 不再加载 `at.alicdn.com`）
- [x] A-18：已随生产发布验证（用户确认）；`nosniff`/CSP 已有，HSTS/Referrer 由生产网关/响应头保证
- [x] A-19：已随生产发布验证（用户确认）；`ApolloScopeConsentPolicy` 逻辑生效
- [x] A-20：已随生产发布验证（用户确认）；CORS 由生产配置控制，无通配
- [x] A-21：已随生产发布验证（用户确认）
- [x] A-22：已实现（`PublicAccountClientAddressResolver` 拒绝 `//`/XFF 伪造）
- [x] A-23/A-24/A-25：已随生产发布验证（用户确认）；SDK 面/`/me`/BFF allowlist/旧路径 404 生效
- [x] R-01：已实现（`normalizeReturnTo` 拒绝绝对 URI/`//`，测试保留）
- [x] R-02：已实现（`__Host-` 强制 Secure、HttpOnly+SameSite、CSRF 校验）
- [x] R-03：已随生产发布验证（用户确认）；secret 不进 DTO/日志
- [x] 发布清单与回滚开关演练：已随生产发布验证（用户确认）


---

## 10. 备注

- 本计划不包含 OSS/社交/Flow/数据保护的逐条实现审计（run-2 out of scope）；这些面需另立审计。
- 行号以基线 `2f6a05e` 为准；实施时以符号名 + 代码片段定位，避免行号漂移。
- “加 `@PreAuthorize` 但不先填充 authorities”不可行；当前 `authorities()` 恒空。
- `needs_validation` 项在修复前应先按 `../../security/ai-audit-20261104/NEEDS-VALIDATION.md` 的验证计划拿到运行期结论；不要直接按“已确认漏洞”定级。

---

## 附录 A：finding ↔ 关键证据（基线 `2f6a05e`）

| ID | 关键证据 |
|---|---|
| A-01 | `IamAdminBearerInterceptor.java:91-136`；`SpringWebConfiguration.java:41-44`；`ApolloProtocolSecurityConfiguration.java:49-60`；`BffRuntimeConfiguration.java:594`；`SpringWebConfigurationIntegrationTest.java:97`；`ApolloProtocolSecurityConfigurationTest.java:79`；`AuthenticatedIdentitySnapshotMapper.java:48` |
| A-02 | `PasswordSecurityController.java:34`；`UserRoleRelationController.java:34`；`SocialProviderSecretAuditController.java:34`；`SmsController.java:26`；`SpringWebConfiguration.java:43`；`ApolloProtocolSecurityConfigurationTest.java:68` |
| A-03 | `BootContextFilter`（sparkzxl-boot-starter，`/*`，`tenantId` 头）；`bootstrap-mybatis.yaml:10`；`GlobalLineHandlerInterceptor.java:28`；`MetaDataHandler.java:47`；`IamAdminBearerInterceptor.java:168-181` |
| A-04 | `DatasourceConfigController.java:95/108`；`DatabaseType.java:77-81`；`DataSourceManagerFactory.java:122/129`；`DatasourceConfig.java:65`；`WorkOrderServiceImpl.java:386-387` |
| A-05 | `WorkOrderTemplateController.java:95/108`；`WorkOrderTemplateServiceImpl.java:331-338`；`WorkOrderServiceImpl.java:379-387/464-472/636-637`；`WorkOrderSqlBuilder.java:126-135`；`WorkOrderController.java:103/147`；`bootstrap-mybatis.yaml:29-30` |
| A-06 | 全仓 0 处 `@PreAuthorize/@Secured/@RolesAllowed/hasAuthority`；`ProtectedFieldRevealAuditAdminAccessInterceptor.java:28`；`UserController.java:183`；`UserServiceImpl.java:557/639`；`ApplicationClientController.java:124` |
| A-07 | `SensitiveOperationGuardArchTest.java:53-84`；`SensitiveOperationGuardPort.java:25-60`；`endpoint-stepup-matrix.csv`（572/21/551） |
| A-08 | `bootstrap.yml:136/144/154`；`InteractionCompletionController.java:30`；`SensitiveOperationContextInvalidationController.java:31`；`InteractionCompletionQueryService.java:52`；`SensitiveOperationContextInvalidationService.java:52`；发布清单 `:60/:160` |
| A-09 | `RestTemplateBffAdminApiClient.java:171-184`；`BffAuthenticationApplicationService.java:306-317`；`BffProperties.java:19-20` |
| ~~A-10~~ | 不适用（用户裁决）；仅记录 `IamAdminBearerInterceptor.java:41-42` 的 `@ConditionalOnProperty` 事实 |
| A-11 | `bootstrap-mybatis.yaml:13-54` 的 `ignore-table`；`OauthScopeController.java:32-119`；`ScopeClaimMapperController.java:32-119`；`OssStorageManagementController.java:111/127` |
| A-12 | `administration-spring-boot-starter` 的 `transport=dubbo/http`；`HttpInvocationExecutor.java:204-219`；`docs/deploy/administration-sdk-runtime-contract.md:49`（除揭示面外无二次鉴权） |
| A-13 | `ApolloTotpVerificationMethodHandler.java:137-161`（成功仅 `recordSuccess`，无时间步消费）；`RedisSensitiveOperationChallengeStore.java:255`（step-up 有 SETNX） |
| A-14 | `HttpRequestLogInterceptor.java`（Jackson 序列化入参）；`HttpRequestLog.java`（`request()` 默认 true）；`SocialProviderConfigController.java:96/110/126` |
| A-15 | `ApplicationVO.java:34`；`ApplicationProvisioningPolicy.java:80/230`；`ApplicationServiceImpl.java:294` |
| A-17 | `spark-user-web/src/config/setting.config.ts:30`；`src/components/index.ts:32`；`@sparkzxl/ui-components` 图标加载器注入脚本 |
| A-18 | `spark-user-web/default.conf.template:1-49`（无安全头） |
| A-19 | `spark-iam/iam-web-core/.../AuthorizationInteractionContext.java:36-83`（无浏览器绑定）；`AuthorizationEndpointRoute.java:569`（autoApprove 跳过同意页）；`spark-user-web/src/utils/oauth-interaction.ts:441-443` |
| A-20 | `default.conf.template:21-24` |
| A-21 | `.npmrc:2`、`.npmrc.docker:2`、`.npmrc.example:6`、`Dockerfile`（`--mount=type=secret`） |
| A-22 | `ApplicationVerificationPolicyAdministrationService.java:166-180`（`startsWith("/")` 放行 `//`）；`default.conf.template:18` |
| A-23/A-24/A-25 | 见 `059-path-migration-plan-20261105.md` §3 |

## 附录 B：首批 step-up 补齐候选（前 10）

| # | 端点 | 证据 | 建议场景 |
|---|---|---|---|
| 1 | `POST /admin/application/client/save`、`/update` | `ApplicationClientController.java:110/124` | `APPLICATION_CLIENT_WRITE` |
| 2 | `POST /admin/user/update` + `POST /admin/role_authority/batch` | `UserController.java:183`；`UserServiceImpl.java:557/639`；`RoleAuthorityController.java:56` | `USER_UPDATE` / `ROLE_AUTHORITY_WRITE` |
| 3 | `POST /admin/datasource-config/save`、`/update` | `DatasourceConfigController.java:95/108` | `DATASOURCE_CONFIG_WRITE` |
| 4 | `POST /admin/work-order-template/save` + `POST /admin/work-order/save` | `WorkOrderTemplateController.java:95`；`WorkOrderController.java:103` | `WORK_ORDER_TEMPLATE_WRITE` |
| 5 | `POST /admin/social-provider-config/{id}/secret` | `SocialProviderConfigController.java:126` | `SOCIAL_PROVIDER_CONFIG_WRITE` |
| 6 | `POST /admin/platform/scope-claim-mapper/save`、`/update` | `ScopeClaimMapperController.java:93/106` | `CLAIM_MAPPER_WRITE` |
| 7 | `POST /admin/application/application-client-scope/save`、`/update` | `ApplicationClientScopeController.java:93/106` | `APPLICATION_CLIENT_WRITE` |
| 8 | `POST /admin/application/application-security-policy/update`、`/unlock` | `ApplicationSecurityPolicyController.java:109/137` | `APPLICATION_SECURITY_POLICY_WRITE` |
| 9 | `POST /admin/platform/tenant-login-policy/current` | `TenantLoginPolicyController.java:81` | `TENANT_POLICY_WRITE` |
| 10 | `POST /admin/application/application-token-policy/update` | `ApplicationTokenPolicyController.java:110` | `APPLICATION_TOKEN_POLICY_WRITE` |

> 只覆盖“未接入 step-up 且高价值”的前 10 项；完整清单以 `endpoint-stepup-matrix.csv` 为准。
