# SparkIAM 安全机制说明（问题 → 运作 → 代码链路）

> 本文说明本次整改各项机制的**设计意图、运作方式与代码链路**，便于理解与后续维护。
> 计划来源：0011（安全整改）、0012（Path）、054（标准 OIDC 退出，取代 trusted-sso-logout-intent）；代码位置以类名为准。

## 1. 管理面 Bearer 受众（A-01）

**解决什么问题**：任意 client 的人令牌可直接调用 `/admin/**`，管理面只校验“令牌有效”，不校验受众与 scope。

**运作机制**：`/admin/**` 是纯 console 边界，令牌必须同时满足：
1. `authorization.attributes.authorized_resource == consoleResource`（固定 URN **`urn:apollo:iam:console`**，AS/BFF 两侧配置逐字节一致）；
2. `authorizedScopes()` 含路由所需 scope（read/write；
   `/admin/platform/**` 另需 platform）；
3. `userType == master`；平台路径另需**身份租户 == master**（管理员租户用户；工作租户切换不影响）；
4. 旧令牌（无 resource）一律 403，无迁移例外。

**代码链路**
- `IamAdminBearerInterceptor.preHandle`（判定链）→ `reject(reason)`（审计+日志）；
- `AdminBoundaryProperties`（consoleResource/read/write/platform scope）；
- BFF 侧：`BffAuthenticationApplicationService`（登录 PAR 携带 resource/scopes）、`RestTemplateBffAdminApiClient`（转发用户 Bearer）。

**测试**：`IamAdminBearerInterceptorTest`。

## 2. 租户头信任（A-03）

**解决什么问题**：`tenantId` 请求头原先被直接写入 ThreadLocal，用于拼接 SQL 租户条件，伪造头即可跨租户读数据。

**运作机制**：`TenantContextTrustInterceptor` 只对受信路由保留租户头，其余清空；服务端从可信上下文（会话/令牌/客户端快照）派生租户。

**代码链路**：`TenantContextTrustInterceptor` → `RequestContextCurrentTenantProvider` → MyBatis 租户拦截器。

## 3. 功能级授权（A-06）

**解决什么问题**：管理面原先只有“是否登录”，无“能否执行该写操作”。

**运作机制**：写端点标注 `@AdminPermission`，`AdminPermissionInterceptor` 在执行前校验权限点；未标注的端点按只读处理。

**代码链路**：`AdminPermissionInterceptor` + `@AdminPermission` → 管理端角色/权限数据。

## 4. 全局表写守卫（A-11）

**解决什么问题**：全局表（跨租户共享）可被任意租户写，导致跨租户数据覆盖。

**运作机制**：`GlobalTableWriteGuardInterceptor` 拦截全局表写操作，仅平台管理员可写。

**代码链路**：`GlobalTableWriteGuardInterceptor` → `GlobalTableRegistry`（登记全局表）。

## 5. Dubbo 消费方准入（A-12）

**解决什么问题**：未登记的 Dubbo 消费方可直接调用管理写接口。

**运作机制**：Dubbo 管理操作实现入口校验消费方（`AdministrationDubboConsumerGuard`），未登记拒绝。

**代码链路**：`*.interfaces.operations.*DubboImpl` 入口 → `AdministrationDubboConsumerGuard`。

## 6. TOTP 重放守卫（A-13）

**解决什么问题**：同一 TOTP 窗口内验证码可被重复使用。

**运作机制**：`TotpReplayGuard` 记录已使用的时间窗/计数器，重复使用拒绝。

**代码链路**：`SensitiveOperationFactorService` → `TotpReplayGuard`。

## 7. 标准 OIDC 退出与免确认绑定（2026-11-10 取代可信意图）

**解决什么问题**：BFF 退出必经 AS 确认页打断体验；同时不能简单跳过确认（防退出 CSRF 与旧 hint 重放）。
自定义 `logout_intent` / HMAC 票据方案已删除，改为标准 OIDC RP-Initiated Logout。

**运作机制**：
1. BFF 在服务端会话保存登录时拿到的 ID Token（`apollo.idToken`），退出时作为 `id_token_hint`；
2. 退出地址为标准四参数：`client_id` / `id_token_hint` / `post_logout_redirect_uri` / `state`；
3. Provider 校验 hint：签名、`iss`、`aud` 含 `client_id`、`azp`（存在必须相等）、多值 `aud` 无 `azp` 拒绝；
4. 策略为 `CONFIRMATION_NOT_REQUIRED` 时：hint 必填，并比对 `sub` 与 `sid` 与当前浏览器 SSO 会话一致，
   一致后按 `sessionId + generation` 撤销该固定会话；不一致/缺失/无效一律 `invalid_request`，不降级确认页；
5. 策略为 `CONFIRMATION_REQUIRED` 时：hint 缺失进共享 Redis 确认页，hint 无效 `invalid_request`；
6. `sid` 由 Provider 在授权时从服务端 SSO 会话写入授权码证据，签发 ID Token 时写入，绝不来自请求参数。

**代码链路**
- 策略：framework `LogoutConfirmationPolicy`（两值 + 旧值别名）→ server `LogoutConfirmationPolicyQuery`
  → `LogoutConfirmationPolicyConfiguration`（DB 权威、失败关闭）；
- 端点：framework 两代 `OidcLogoutEndpointController`（策略分派 + 绑定校验 + 固定会话撤销）；
- sid：`SsoSessionAuthenticationFilter` → `IamWebRequestAttributes.SSO_SESSION_ID`
  → `DefaultAuthorizationEndpointRequestConverter`（`authentication_session_id` 证据）
  → `IdTokenClaimsBuilder`（`sid`）；
- BFF：`BffSession.idToken` → `OidcEndSessionRequest.build(..., idTokenHint)` → `BffLogoutApplicationService`。

**测试**：`OidcLogoutConfirmationFreeTest`（Boot2/Boot3 各 18）、`LogoutConfirmationPolicyConfigurationTest`、
`BffLogoutApplicationServiceTest`、`IdTokenClaimsBuilderTest`、`DefaultAuthorizationEndpointRequestConverterTest`。

## 8. 退出确认策略与版本（H06）

**解决什么问题**：不同 client 需要不同退出策略（master 需确认、其他应用免确认）；策略变更后旧确认记录不可复用。

**运作机制**：
- 策略来源：`sys_application_client_policy.logout_confirmation_policy`
  （`CONFIRMATION_REQUIRED` / `CONFIRMATION_NOT_REQUIRED`；无行默认免确认；master 由迁移脚本置为**确认页**（2026-11-11 裁决），三方默认免确认；旧值 `TRUSTED_INTENT_ALLOWED` 仅过渡解析）；
- 确认记录携带 `policyVersion`（策略枚举名），`claim`/`complete` 比较当前策略，旧记录/跨版本拒绝（fail-closed）；
- Redis Lua 条件内比较版本，保证原子性。

**代码链路**：server `LogoutConfirmationPolicyQuery` → framework `LogoutConfirmation`（`policyVersion`）→ `InMemoryLogoutConfirmationStore`/`RedisLogoutConfirmationStore`（claim/complete 版本条件）→ 两代 `OidcLogoutEndpointController`。

## 9. BFF 认证流程提取

**解决什么问题**：BFF 会话认证流程（Cookie/路径/CSRF/拒绝响应）散落在宿主 filter，与框架重复、难复用。

**运作机制**：框架提供 `BffServletAuthenticationFlow<S>`，宿主只实现 `Ports`（读会话/刷新/写属性/清 Cookie/观测）；Cookie/路径/CSRF/失败响应均有框架策略类。

**代码链路**：framework `BffServletAuthenticationFlow`、`BffPathPolicy`、`BffCookiePolicy/Writer`、`BffAuthenticationRejection`、`BffSignedOutUri`；宿主 `ApolloWebBffAuthenticationFilter`（Ports 适配）。

## 10. 路径迁移（0012）

**解决什么问题**：`/admin`、`/me`、SDK 面、BFF 面路径混用，旧前缀裸奔。

**运作机制**：SDK 硬切 `/internal/api/v1`，自服务迁 `/me`，BFF 收窄 allowlist，旧路径删除/404；各面独立 Bearer 边界。

**代码链路**：`SpringWebConfiguration`（拦截器注册与路径）、`IamSdkBearerInterceptor`、`IamSelfServiceInterceptor`、`BffAdminApiControllerAllowlist`。

## 11. 存储 SPI

**解决什么问题**：多后端（memory/redis/组合）的存储切换与测试隔离。

**运作机制**：`IamStorageBackend`/`IamStorageBackendFactory` + `IamCompositeStorageBackend`；按模式/能力解析后端，缺能力显式失败。

**代码链路**（spark-iam）：`iam-core/.../storage/spi/*`、`IamMemoryDomainBackendFactory`、`FlowMemoryBackendFactory`、`WebAuthnChallengeMemoryBackendFactory`。
