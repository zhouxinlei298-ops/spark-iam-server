# 架构与信任边界 — spark-iam-server（run-2）

- 源码基线：`2f6a05e7a4116c2889a16a3e00dfe0ca24c04871`
- 范围：authorization-server（管理面、历史裸前缀、工单/数据源、内部端点）与 user-web-bff（路由/CSRF 边界，作为对照检查）。

## 1. 运行形态

单一 Spring Boot 2.7 Servlet 应用（`IamServerApplication`，`org.apollo.oauth.bootstrap`），HTTP 面如下：

| 面 | 前缀 | 预期信任域 | 源码中的控制 |
|---|---|---|---|
| OAuth/OIDC 协议 | `/oauth/**`、`/.well-known/**` | 公开 | `ApolloProtocolSecurityConfiguration` —— 最高优先级 `SecurityFilterChain`，对匹配的协议路径 `permitAll` |
| 管理 API | `/admin/**` | 已认证租户管理员（按 AGENTS.md 属 Resource Server 边界） | `SpringWebConfiguration` → `IamAdminBearerInterceptor`（order -100） |
| BFF | `/bff/**` | 浏览器会话 | `BffRuntimeConfiguration` —— `/bff/**` 的 `SecurityFilterChain`（`permitAll`）+ 选定路由上的 `ApolloWebBffAuthenticationFilter` |
| 服务间 | `/internal/**` | 服务到服务 | 各 Controller 自行校验共享 token |
| 公开账号 | `/{tenant}/registration/**`、`/{tenant}/auth/login/**` | 公开（按租户） | `PublicAccountHttpFilter`、请求校验器 |
| 历史裸前缀 | `/password-security`、`/user-role-relation`、`/social-provider-secret-audit`、`/openapi/sms` | **未定义**，历史上属管理面 | 未发现（不在 `/admin/**` 拦截器内） |

`user-web-bff` 是 `authorization-server` 的 Maven 依赖，其 `@Configuration` 被组件扫描进同一进程；它的 `SecurityFilterChain` 只匹配 `/bff/**`。

## 2. 请求上下文与租户选择

1. `BootContextFilter`（`sparkzxl-boot-starter`）注册在 `/*`、`HIGHEST_PRECEDENCE`，在 MVC 之前把 HTTP 头 `tenantId`、`version` 原样写入 `RequestLocalContextHolder`（见 `BootAutoConfiguration`）。
2. `IamAdminBearerInterceptor` 只对 `/admin/**` 生效；经 `AuthorizationService.findByToken(token, ACCESS_TOKEN)` 解析令牌后，按 `effectiveTenantId` 绑定 `OauthContext`：
   - 自服务路径 → 身份租户；
   - `/admin/**` 且 `registeredClientId == master` + BFF 签名租户上下文（60 秒窗口）→ 请求头指定的租户；
   - 其他 → 身份租户。
3. MyBatis-Plus `TenantLineInnerInterceptor`（`sparkzxl-mybatis-starter`，`GlobalLineHandlerInterceptor`）从 `RequestLocalContextHolder` 读 `tenantId`，除表名在 `mybatis-plus.data.ignore-table`（`bootstrap-mybatis.yaml`）清单中外，一律追加 `tenant_id = ?` 条件。
4. 因此 `/admin/**` 之外的控制器使用的租户，要么来自调用方传入的 `tenantId` 头，要么为空。

## 3. 当前实现中的授权模型

- 认证：按令牌值在 Redis 查 Bearer 访问令牌；要求 active、非 `client_credentials`、存在身份与租户；可选凭证世代校验。
- 管理边界**没有**客户端/受众/scope/角色校验。
- `authorization-server/src/main` 与 `user-web-bff/src/main` 中**没有**方法级授权（`@PreAuthorize`/`@Secured`/`hasAuthority`/`@RolesAllowed` = 0 处）。
- 仅有的角色类检查：`/admin/protection/reveal-audit/**` 的 `ProtectedFieldRevealAuditAdminAccessInterceptor` 要求 `userType == "master"`。
- Step-up：659 个 `/admin/**` 处理方法（含类级映射计数；方法级为 572）中 21 个标注 `@SensitiveOperationGuarded`，分布于 11 个控制器。`SensitiveOperationGuardArchTest` 只做正向检查（标注的方法必须调用守卫），无反向覆盖门禁。

## 4. 与发现相关的数据归属

- 租户表（示例）：`sys_password_security`、`sys_user_role_relation`、`sys_social_provider_secret_audit`、`sys_datasource_config`、`sys_work_order`、`sys_application*`。
- 全局表（在 `ignore-table` 中）：`sys_oauth_scope`、`sys_scope_claim_mapper`、`sys_oss_storage_config`、`sys_work_order_template`、`sys_work_order_template_field`、`sys_platform_flow_*`、`sys_iam_sign_key` 等。
- 动态数据源（`sys_datasource_config`）按租户隔离，但 `DataSourceManagerFactory` 用调用方提供的 host/port/database 拼接 JDBC URL，并在构造期即创建 Hikari 连接池。

## 5. 仓库中不可见的部署事实

- 入口/BFF 实际把哪些前缀路由到授权服务器（尤其四个历史裸前缀与 `/openapi/sms`）。
- 生产是否覆盖内部服务 token（`INTERACTION_COMPLETION_SERVICE_TOKEN`、`SENSITIVE_OPERATION_CONTEXT_INVALIDATION_TOKEN`）。
- 是否有租户开启公开自注册，以及哪些客户端允许普通用户登录。
- 真实租户角色模型（数据中是否区分“租户管理员”与普通租户用户）。
- `/internal/**` 与 AS 端口在不可信网络中的可达性。
