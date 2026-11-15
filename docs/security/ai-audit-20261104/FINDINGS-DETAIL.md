# FINDINGS-DETAIL — spark-iam-server run-2

由 `findings.json` 派生；字段含义与 JSON 一致。

## admin-missing-function-authorization

- 结论：**needs_validation（待验证）**
- 标题： 管理面无服务端功能级授权，仅靠 Bearer 认证与少量 master 检查

authorization-server/src/main 与 user-web-bff/src/main 中 @PreAuthorize/@Secured/@RolesAllowed/hasAuthority/hasRole/@EnableMethodSecurity 均为 0；没有 @Aspect、SecurityContextHolder 使用或权限过滤器。管理面唯一的角色类检查是 /admin/protection/reveal-audit/** 的 userType=master，以及 OSS 平台管理与两处 master 租户判断，覆盖不到绝大多数端点。第 051 期 step-up 是“新鲜度/一次性证据”控制，不是角色授权，且挑战端点本身对任意登录用户开放。

**调用链（Trace）**

- 入口 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/interfaces/UserController.java:183` (authorization-server) — POST /admin/user/update 接收 UserUpdateDTO 并直接委托 userService。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/application/model/UserUpdateDTO.java:34` (authorization-server) — 请求体包含 userType，可提升目标用户类型。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/application/model/UserUpdateDTO.java:76` (authorization-server) — 请求体包含 rbacData，可覆盖角色/组织关系。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/application/service/UserServiceImpl.java:557` (authorization-server) — 条件满足时直接 saveRbacData 覆盖用户角色/岗位关系，无调用者权限比较。
- 汇点 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/oauth/interfaces/ApplicationClientController.java:124` (authorization-server) — 客户端 update 可改 redirectUri/scopes/grantTypes，无角色检查。

**证据（Evidence）**

- `authorization-server/src/main/java/com/github/sparkzxl/oauth/bootstrap/config/SpringWebConfiguration.java:43` — 仅注册认证拦截器，没有授权拦截器。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/shared/infrastructure/security/ProtectedFieldRevealAuditAdminAccessInterceptor.java:28` — 仅 reveal-audit 路径检查 userType=master，不是通用授权层。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/application/service/UserServiceImpl.java:639` — updateCheck 只校验 id 非空，不校验调用者是否有权修改目标用户/字段。
- `authorization-server/src/test/java/com/github/sparkzxl/oauth/architecture/SensitiveOperationGuardArchTest.java:53` — 架构测试只保证“标注了注解的方法调用守卫”，不保证危险端点都标注。

**阻断事实（Blockers）**

- 仓库内没有“低权限租户用户 vs 租户管理员”的角色数据与判定点，无法从源码确定产品是否本来就认为所有登录用户等价。
- 051 的 step-up 在非 master 租户当前可能 fail-closed（FACTOR_REQUIRED），会掩盖部分端点的可达性。
- 网关/WAF 是否在 /admin/** 前追加角色校验不在本仓库。

**验证计划**

- 本地/隔离： 隔离环境创建只读角色用户，携带其 Bearer 调用 POST /admin/user/update 修改自身 userType/rbacData，期望 403；若 2xx 则确认垂直越权。；同一用户调用 POST /admin/application/client/update 修改 redirectUri，观察是否仅靠前端隐藏。；核对真实角色模型与前端菜单/按钮权限是否只是展示层；若后端无对应判定，记录为系统性授权缺失。
- 部署侧： 核对部署配置与网络策略，确认运行期事实。

## bff-cookie-csrf-missing

- 结论：**rejected（已反驳）**
- 标题： BFF Cookie 缺少安全属性或 CSRF 校验（已反驳）

检查 BFF 会话 Cookie 与 /bff/admin/** 的 CSRF 控制。

**调用链（Trace）**

- 入口 `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/infrastructure/security/BffSessionCookieService.java:39` (user-web-bff) — 构造器检查 __Host- 前缀与 Secure 的关系。
- 传递 `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/infrastructure/security/BffSessionCookieService.java:44` (user-web-bff) — 缺省策略使用 Secure、HttpOnly、SameSite=Lax。
- 汇点 `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/infrastructure/security/ApolloWebBffAuthenticationFilter.java:123` (user-web-bff) — 非安全方法在受保护 BFF 路径上校验 CSRF。

**证据（Evidence）**

- `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/infrastructure/security/BffSessionCookieService.java:40` — __Host- Cookie 在非 Secure 时直接拒绝启动。
- `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/infrastructure/security/BffSessionCookieService.java:117` — 写入时沿用 secure/httpOnly/sameSite 策略。
- `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/infrastructure/security/ApolloWebBffAuthenticationFilter.java:123` — CSRF 校验在转发前执行。

**反驳理由**: 源码已强制 __Host- 前缀对应 Secure，并设置 HttpOnly 与 SameSite=Lax；受保护 BFF 管理路径的非安全方法要求 X-CSRF-Token。未发现所声称的缺失。与 run-1 源码一致（HEAD 未变）。

## bff-open-redirect

- 结论：**rejected（已反驳）**
- 标题： /bff/login return_path 开放重定向（已反驳）

检查 return_path 是否能把用户重定向到部署外站点。

**调用链（Trace）**

- 入口 `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/interfaces/controller/BffController.java:47` (user-web-bff) — /bff/login 接收 return_path。
- 传递 `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/application/service/BffResponseAssembler.java:132` (user-web-bff) — normalizeReturnTo 规范化 return_path。
- 汇点 `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/application/service/BffResponseAssembler.java:123` (user-web-bff) — 最终位置解析到部署 browserOrigin。

**证据（Evidence）**

- `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/application/service/BffResponseAssembler.java:141` — 拒绝绝对 URI、authority 和非 / 开头路径。
- `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/application/service/BffResponseAssembler.java:143` — 拒绝 /oauth/、/api/、/bff/ 前缀。
- `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/application/service/BffResponseAssembler.java:123` — browserOrigin.resolve 限制最终跳转域。

**反驳理由**: return_path 经过绝对 URI/authority/前缀拒绝，并相对部署 browserOrigin 解析；未发现可绕过到外部域名的路径。与 run-1 源码一致（HEAD 未变）。

## datasource-config-arbitrary-jdbc

- 结论：**needs_validation（待验证）**
- 标题： 管理面数据源配置可指向任意主机，并经工单前置查询建立 JDBC 连接（SSRF/凭据滥用）

/admin/datasource-config save/update 只做 dbType 枚举、host 非空、port 范围与长度校验，host/port/databaseName 原样拼进 JDBC URL；密码明文入库。工单 QUERY_DRIVEN 的 save/update（无 step-up）会调用 DataSourceManagerFactory.getOrCreate，HikariDataSource 构造即建立连接，随后执行模板中的 preQuerySql。因此任何通过 /admin/** 边界的用户可让服务端连接任意可达 host:port，并以攻击者提供的凭据执行 SQL；databaseName 可注入 allowLoadLocalInfile/allowUrlInLocalInfile 等 JDBC 参数。

**调用链（Trace）**

- 入口 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/interfaces/DatasourceConfigController.java:95` (authorization-server) — POST /admin/datasource-config/save 无 @SensitiveOperationGuarded。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/application/service/DatasourceConfigServiceImpl.java:276` (authorization-server) — 校验仅 dbType/host/port，无 allowlist 与 URL 语义检查。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/infrastructure/datasource/DataSourceManagerFactory.java:122` (authorization-server) — setJdbcUrl(dbType.buildUrl(host, port, databaseName)) 原样拼接。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/infrastructure/datasource/DataSourceManagerFactory.java:129` (authorization-server) — new HikariDataSource(config) 在构造期创建连接池并尝试连接。
- 汇点 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/application/service/WorkOrderServiceImpl.java:386` (authorization-server) — 工单 save 的 QUERY_DRIVEN 前置查询调用 getOrCreate + executePreQuery。

**证据（Evidence）**

- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/domain/model/DatabaseType.java:77` — urlTemplate.replace(...) 直接替换 host/port/db，无编码/转义。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/infrastructure/entity/DatasourceConfig.java:65` — password 字段明文映射，无加密注解。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/interfaces/DatasourceConfigController.java:108` — update 同样无守卫。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/application/service/WorkOrderTemplateServiceImpl.java:331` — 模板只校验非空与 {{pre. 占位符，未限制 SQL 语句类型。

**阻断事实（Blockers）**

- 需要出站网络可达目标 host:port；部署网络策略未在仓库内。
- 需要有效用户令牌（与 C1 同一前提）。
- 是否已存在可用数据源/模板，或攻击者能否自行创建（当前源码允许自行创建）。

**验证计划**

- 本地/隔离： 隔离环境启动一个受控 MySQL/监听器；用普通用户令牌保存 datasource 指向它，再创建模板与工单触发连接；观察监听器收到连接。；只做连接性验证，不执行破坏性 SQL；用一次性库与一次性凭据。
- 部署侧： 检查生产出站网络策略与数据源账号最小权限；修复方向是 host allowlist + 私网地址拒绝 + step-up。

## default-service-token

- 结论：**needs_validation（待验证）**
- 标题： 内部服务 Bearer 使用仓库内共享默认值（43 字节）

bootstrap.yml 为 interaction-completion 与 sensitive-operation context-invalidation 提供同一个默认 service-token 字面量（43 字节），并默认 enabled=true；比较是常量时间且要求 >=32 字节，所以弱点不是比较实现，而是“未设置 env 时使用公开默认值”。发布清单只明确要求生产覆盖 context-invalidation 的 token，interaction-completion 的清单段落允许“两侧均未设置”。

**调用链（Trace）**

- 入口 `authorization-server/src/main/java/com/github/sparkzxl/oauth/iam/authorization/interfaces/InteractionCompletionController.java:30` (authorization-server) — GET /internal/interaction-completions/{id} 先 authorize 再返回 subject/tenantId/clientId。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/iam/authorization/interfaces/SensitiveOperationContextInvalidationController.java:31` (authorization-server) — POST /internal/sensitive-operation/context-invalidations 接收任意 subject。
- 传递 `authorization-server/src/main/resources/bootstrap.yml:136` (authorization-server) — INTERACTION_COMPLETION_SERVICE_TOKEN 默认字面量。
- 传递 `authorization-server/src/main/resources/bootstrap.yml:144` (authorization-server) — SENSITIVE_OPERATION_CONTEXT_INVALIDATION_TOKEN 同一默认字面量。
- 汇点 `authorization-server/src/main/java/com/github/sparkzxl/oauth/iam/authorization/application/service/InteractionCompletionQueryService.java:52` (authorization-server) — MessageDigest.isEqual 常量时间比较；默认值可通过。

**证据（Evidence）**

- `authorization-server/src/main/resources/bootstrap.yml:154` — BFF 出站 client 也使用同一默认值（第三处引用）。
- `docs/deploy/sensitive-operation-stepup-release-checklist-20261031.md:60` — 生产必须 env 覆盖 context-invalidation token。
- `docs/deploy/sensitive-operation-stepup-release-checklist-20261031.md:160` — dev Nacos 未覆盖，取两侧 bootstrap 默认值。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/iam/authorization/application/service/SensitiveOperationContextInvalidationService.java:52` — 常量时间比较；无主体归属校验，可作废任意 subject 的挑战。

**阻断事实（Blockers）**

- 生产是否覆盖两个 env 无法从仓库确认（无 K8s/部署清单）。
- /internal/** 是否仅内网可达属于部署网络事实。
- interactionId 的熵与可见性未验证。

**验证计划**

- 本地/隔离： 隔离启动且不设置 env，用默认 token 请求两个内部端点：401 表示被拒，404/202 表示默认值被接受。；修复方向：删除默认值，启动时 fail-fast（如同 security-audit ingress 的 >=32 字节构造校验），并强制两侧 env。
- 部署侧： 检查生产部署清单/Nacos 是否显式覆盖两个 token；确认 /internal/** 网络策略。

## iam-admin-bearer-token-audience

- 结论：**confirmed（已确认）**
- 严重性： **high** (likelihood high, impact high)
- 置信度： high
- 标题： 管理面 Bearer 接受任意客户端签发的用户令牌（缺客户端/受众/角色绑定）

/admin/** 的唯一认证边界 IamAdminBearerInterceptor 只检查访问令牌是否 active、是否 client_credentials、是否存在身份与租户；不校验 registeredClientId、audience、scope 或管理角色。仓库自身的集成测试显式断言非 master 客户端（app-a）的人令牌可以访问 /admin/probe 并返回 200。两个 SecurityFilterChain 分别只匹配协议白名单与 /bff/**，都不匹配 /admin/**；由于存在自定义链，Spring Boot 默认的强制认证链不会装配。因此任何持有一个有效用户访问令牌的主体都能调用其租户内绝大多数管理接口（21 个 step-up 端点仍受一次性证据约束，但挑战端点对同一用户开放）；全局表（如 sys_oauth_scope、sys_scope_claim_mapper、sys_oss_storage_config、sys_work_order_template）不受租户过滤，影响可扩散到平台级配置。

**调用链（Trace）**

- 入口 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/shared/infrastructure/security/IamAdminBearerInterceptor.java:83` (authorization-server) — preHandle 读取 Authorization: Bearer。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/shared/infrastructure/security/IamAdminBearerInterceptor.java:91` (authorization-server) — 按 ACCESS_TOKEN 取值查找授权聚合，只校验 accessToken().isActive()。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/shared/infrastructure/security/IamAdminBearerInterceptor.java:99` (authorization-server) — 仅拒绝 CLIENT_CREDENTIALS；authorization_code / password / CA / social-ticket 等人令牌全部放行。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/shared/infrastructure/security/IamAdminBearerInterceptor.java:109` (authorization-server) — 读取 registeredClientId 但只用于 BFF 租户签名分支，从不校验其是否为管理客户端。
- 汇点 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/shared/infrastructure/security/IamAdminBearerInterceptor.java:131` (authorization-server) — 以该令牌的身份与租户绑定 OauthContext，后续所有 /admin/** 业务在管理上下文中执行。

**证据（Evidence）**

- `authorization-server/src/main/java/com/github/sparkzxl/oauth/bootstrap/config/SpringWebConfiguration.java:43` — IamAdminBearerInterceptor 只注册到 /admin/**，没有其他授权拦截器。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/iam/authorization/infrastructure/config/ApolloProtocolSecurityConfiguration.java:49` — 协议 SecurityFilterChain 仅 requestMatcher(protocolRequestMatcher)，不匹配 /admin/**。
- `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/infrastructure/config/BffRuntimeConfiguration.java:594` — BFF SecurityFilterChain 仅匹配 /bff/**。
- `authorization-server/src/test/java/com/github/sparkzxl/oauth/bootstrap/config/SpringWebConfigurationIntegrationTest.java:97` — enabledFlagAllowsHumanTokenFromNonMasterClient：registeredClientId=app-a 的人令牌访问 /admin/probe 期望 200 OK。
- `authorization-server/src/test/java/com/github/sparkzxl/oauth/iam/authorization/infrastructure/config/ApolloProtocolSecurityConfigurationTest.java:79` — assertPassesThrough(filterChain, "/admin/users")：/admin/users 不经过任何 SecurityFilterChain。
- `AGENTS.md:61` — 项目自述 /admin/** 属于 Resource Server，应校验 iss/aud/有效期/Scope 并执行领域权限判断；实现未做到。

**执行与观察结果**

- 攻击者视角： 一个只持有普通业务客户端用户令牌的租户用户，尝试调用管理面接口读取/修改租户配置。
- 载荷： GET /admin/user/page (Authorization: Bearer <token issued to a non-management client>), POST /admin/user/update (Authorization: Bearer <token>; body 包含 userType/rbacData)
- 观察结果： 2026-11-04 以 Zulu 8 离线执行：SpringWebConfigurationIntegrationTest 5/5 通过、ApolloProtocolSecurityConfigurationTest 2/2 通过、IamAdminBearerInterceptorTest 34/34 通过。其中 enabledFlagAllowsHumanTokenFromNonMasterClient 观察到 MockMvc GET /admin/probe 携带 app-a 的人令牌返回 200 OK、body=42；matchesOnlyIdmAndExplicitApolloPublicEndpoints 观察到协议 RequestMatcher 不匹配 /admin/users 与 /password-security；assemblesOnlyOneProtocolChainAndPermitsMatchedRequests 观察到 /admin/users 被 FilterChainProxy 直接放行。

## legacy-prefix-anonymous-reachability

- 结论：**needs_validation（待验证）**
- 标题： 四个历史裸前缀在应用层没有任何认证/授权控制

/password-security、/user-role-relation、/social-provider-secret-audit、/openapi/sms 四个控制器提供完整 CRUD（page/list/getById/save/update/delete/import/export）与短信发送，但都不在 /admin/** 拦截器路径内；全仓无方法级授权，两个 SecurityFilterChain 也不匹配这些路径。应用层对它们没有任何认证。

**调用链（Trace）**

- 入口 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/interfaces/PasswordSecurityController.java:34` (authorization-server) — @RequestMapping("/password-security")，含 save/update/delete/import/export。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/interfaces/UserRoleRelationController.java:34` (authorization-server) — @RequestMapping("/user-role-relation")，可读写用户-角色关系。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/interfaces/SocialProviderSecretAuditController.java:34` (authorization-server) — @RequestMapping("/social-provider-secret-audit")，可读写/删除密钥审计记录。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/interfaces/SmsController.java:26` (authorization-server) — @RequestMapping("/openapi/sms")，GET /sendVerificationCode 直接发送短信。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/bootstrap/config/SpringWebConfiguration.java:43` (authorization-server) — Bearer 边界只覆盖 /admin/**，四个前缀无对应注册。
- 汇点 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/application/service/SmsApiServiceImpl.java:57` (authorization-server) — 无调用者身份校验，直接生成验证码、调用短信策略并落库。

**证据（Evidence）**

- `authorization-server/src/test/java/com/github/sparkzxl/oauth/iam/authorization/infrastructure/config/ApolloProtocolSecurityConfigurationTest.java:68` — assertFalse(matcher.matches(request("/password-security")))：协议链明确不匹配该前缀。
- `authorization-server/src/test/java/com/github/sparkzxl/oauth/iam/authorization/infrastructure/config/ApolloProtocolSecurityConfigurationTest.java:79` — assertPassesThrough(filterChain, "/admin/users")：非协议路径被 FilterChainProxy 直接放行。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/application/service/PasswordSecurityServiceImpl.java:62` — page/list 直接走 MyBatis-Plus 仓储，无租户/身份断言。

**阻断事实（Blockers）**

- AS 端口 8701 是否被反向代理暴露这四个前缀，仓库内没有 ingress/路由清单；部署文档只说明 AS 应对内网 loopback 暴露。
- spark-iam.enabled 是否在 Nacos 为 true；为 false 时连 /admin/** 边界也不装配（更差，不是更安全）。
- 短信平台是否启用决定 /openapi/sms 是否产生真实成本。

**验证计划**

- 本地/隔离： 对隔离实例无凭证、低频请求四个前缀的只读端点（page/list/getById），记录状态码；2xx 即应用层无认证。；若外部不可达，仍应按“内部横向移动/同 Pod 调用”评估；修复方向是迁移到 /admin/** 或统一认证层。
- 部署侧： 检查生产反向代理/网关的路由 allowlist，确认这四个前缀是否被转发到 8701。

## legacy-prefix-tenant-header-trust

- 结论：**needs_validation（待验证）**
- 标题： 请求上下文无条件信任 tenantId 请求头，裸前缀可被跨租户读写

sparkzxl-boot-starter 的 BootContextFilter 在 /* 上以最高优先级把 HTTP 头 tenantId 原样写入 RequestLocalContextHolder；MyBatis-Plus TenantLineInnerInterceptor 随后用该值拼 tenant_id 条件，MetaObjectHandler 在 insert 时也用它填充 tenant_id。对于未被可信边界覆盖的四个裸前缀，未认证调用者可用 tenantId: <victim> 选择任意租户，读写/删除该租户的密码策略、用户-角色关系与密钥审计记录。

**调用链（Trace）**

- 入口 `sparkzxl-boot-starter/com/github/sparkzxl/boot/filter/BootContextFilter.java:42` (sparkzxl-boot-starter) — 遍历 REQUEST_CONTEXT_HEADERS，把 tenantId/version 头写入 RequestLocalContextHolder。
- 传递 `authorization-server/src/main/resources/config/bootstrap-mybatis.yaml:10` (authorization-server) — enable-tenant: true；tenant 列默认 tenant_id / loadKey tenantId。
- 传递 `sparkzxl-mybatis-starter/com/github/sparkzxl/mybatis/plugins/GlobalLineHandlerInterceptor.java:28` (sparkzxl-mybatis-starter) — getTenantId() 返回 new StringValue(RequestLocalContextHolder.get("tenantId"))，直接进入 SQL 谓词。
- 传递 `sparkzxl-mybatis-starter/com/github/sparkzxl/mybatis/mybatis/hander/MetaDataHandler.java:47` (sparkzxl-mybatis-starter) — insertFill 用同一 header 值填充 tenant_id。
- 汇点 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/shared/infrastructure/security/IamAdminBearerInterceptor.java:168` (authorization-server) — /admin/** 会用身份租户或 BFF 签名覆写该值；裸前缀没有对应逻辑。

**证据（Evidence）**

- `sparkzxl-core/com/github/sparkzxl/core/constant/BaseContextConstants.java:58` — TENANT_ID = "tenantId"，即攻击者可控的请求头名。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/infrastructure/entity/PasswordSecurity.java:35` — sys_password_security 有 tenant_id 字段，且不在 ignore-table 列表。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/infrastructure/entity/UserRoleRelation.java:50` — sys_user_role_relation 有 tenant_id，且不在 ignore-table 列表。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/infrastructure/entity/SocialProviderSecretAudit.java:42` — sys_social_provider_secret_audit 有 tenant_id，且不在 ignore-table 列表。

**阻断事实（Blockers）**

- 需要至少一个裸前缀在部署中可达（与 C3 同一阻断事实）。
- 需要知道/猜测受害租户标识；租户标识是 URL slug 且出现在 /{tenant}/auth/login，通常可枚举。
- Nacos 是否覆盖 mybatis-plus.data.enable-tenant 未在仓库内证明。

**验证计划**

- 本地/隔离： 隔离库准备两个租户 A/B；无凭证 POST /password-security/list 带 tenantId: B，观察是否返回 B 的行。；再用 POST /password-security/save 带 tenantId: B 写入一行测试策略，确认 B 可见；测试后清理。；禁止对共享 dev/生产执行；只在一次性测试库验证。
- 部署侧： 核对部署配置与网络策略，确认运行期事实。

## sensitive-operation-coverage-gap

- 结论：**needs_validation（待验证）**
- 标题： step-up 仅覆盖 21/572 个管理端点，且没有反向覆盖门禁

96 个 /admin 控制器共 570 个处理方法（加上 2 个绝对路径方法为 572），只有 21 个 @SensitiveOperationGuarded，分布在 11 个控制器；551 个端点未接入 step-up。架构测试只做正向检查（标注方法必须调用守卫）与场景覆盖，不要求危险端点必须标注，也没有豁免清单。

**调用链（Trace）**

- 入口 `authorization-server/src/test/java/com/github/sparkzxl/oauth/architecture/SensitiveOperationGuardArchTest.java:53` (authorization-server) — 仅校验标注方法调用 requireExecutionPermission。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/shared/application/port/SensitiveOperationGuarded.java:25` (authorization-server) — 注解本身不做运行时拦截，只是声明 + 架构测试标记。
- 汇点 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/interfaces/WorkOrderController.java:147` (authorization-server) — 21 个受守卫端点之一；同类写端点 save/update 未标注。

**证据（Evidence）**

- `authorization-server/src/main/java:1` — 统计：572 个 /admin 处理方法、21 个 @SensitiveOperationGuarded、551 个未覆盖。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/shared/application/port/SensitiveOperationGuardPort.java:25` — 21 个场景常量集中在删除/密钥/发布/密码重置等破坏性操作，未覆盖数据源、社交 provider、scope/claim、SSO/登录策略等配置写入。
- `authorization-server/src/test/java/com/github/sparkzxl/oauth/architecture/SensitiveOperationGuardArchTest.java:84` — 仅保证“注册场景至少有一个端点”，不保证端点覆盖。

**阻断事实（Blockers）**

- 端点的实际敏感度取决于产品角色模型与部署暴露面，源码无法单独定级。
- 部分未覆盖端点可能被设计为普通配置；需要产品确认分级。

**验证计划**

- 本地/隔离： 用矩阵 CSV（./endpoint-stepup-matrix.csv）逐项确认前 10 个高风险未覆盖端点的业务影响。；对低权限用户 dry-run（不存在 ID/只读路径），观察是否仅靠前端隐藏。；修复方向：建立“端点 × 敏感度 × 副作用”清单，对凭据/密钥/策略/跨租户写入默认要求 step-up，并加 ArchUnit 反向门禁。
- 部署侧： 核对部署配置与网络策略，确认运行期事实。

## social-provider-config-log-secret

- 结论：**rejected（已反驳）**
- 标题： 社交供应商配置保存把 clientSecret 写入请求日志（已反驳）

检查 @HttpRequestLog 是否会把社交 provider 的 clientSecret 序列化进日志。

**调用链（Trace）**

- 入口 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/interfaces/SocialProviderConfigController.java:96` (authorization-server) — save 端点带 @HttpRequestLog。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/application/model/SocialProviderConfigSaveDTO.java:56` (authorization-server) — save DTO 只有 configCode/displayName/clientId/allowedScopes/adapterSettings 等，无 clientSecret。
- 汇点 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/interfaces/SocialProviderConfigController.java:126` (authorization-server) — 真正的密钥写入端点 /{id}/secret 没有 @HttpRequestLog。

**证据（Evidence）**

- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/application/model/SocialProviderConfigSecretWriteDTO.java:29` — clientSecret 只在独立 SecretWriteDTO 中。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/interfaces/SocialProviderConfigController.java:125` — 密钥写入端点未标注 @HttpRequestLog，不会走请求日志切面。

**反驳理由**: 可达的 save/update DTO 不含密钥；含密钥的 /{id}/secret 端点没有 @HttpRequestLog。未发现该泄露路径。

## work-order-prequery-unguarded

- 结论：**needs_validation（待验证）**
- 标题： 工单前置查询在 step-up 之前执行，模板 SQL 无任何语义校验

工单模板 save/update 不做 SQL 语义校验，只检查非空与 {{pre. 占位符；preQuerySql 在任何模式下（不限于 QUERY_DRIVEN）都会被 buildPreQuerySql 取出，并在工单 save/update 时通过 JdbcTemplate.query 执行。工单 save/update 没有 @SensitiveOperationGuarded，唯一受守卫的是 /executeSQLById。模板表是全局表（ignore-table），可被任一租户用户创建/覆盖，其他租户使用同一模板时会在自己的数据源上执行被篡改的前置查询。

**调用链（Trace）**

- 入口 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/interfaces/WorkOrderTemplateController.java:95` (authorization-server) — 模板 save/update 无守卫、无权限检查。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/application/service/WorkOrderTemplateServiceImpl.java:331` (authorization-server) — validateQueryDrivenTemplate 只查非空与 {{pre.，无 SQL 解析/allowlist。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/application/service/WorkOrderServiceImpl.java:379` (authorization-server) — saveCheck 生成 preQuerySql 后立即 getOrCreate + executePreQuery。
- 传递 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/application/service/WorkOrderServiceImpl.java:636` (authorization-server) — JdbcTemplate.query(preQuerySql) 执行模板 SQL。
- 汇点 `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/application/service/WorkOrderServiceImpl.java:578` (authorization-server) — executePrepared 用 ScriptUtils 执行多语句，但该路径有 step-up 守卫。

**证据（Evidence）**

- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/interfaces/WorkOrderController.java:103` — 工单 save 无 @SensitiveOperationGuarded。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/interfaces/WorkOrderController.java:147` — 只有 executeSQLById 标注 SQL_WORK_ORDER_EXECUTE。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/platform/application/service/WorkOrderSqlBuilder.java:126` — buildPreQuerySql 只判断非空，不判断 sqlMode。
- `authorization-server/src/main/resources/config/bootstrap-mybatis.yaml:29` — sys_work_order_template / field 在 ignore-table，全局可见。

**阻断事实（Blockers）**

- 需要运行期数据源与至少一个模板字段；仓库内无法观察实际执行。
- 查询结果不回显（盲注/时间型），需用 SLEEP 或错误差异验证。
- 数据库账号权限决定 LOAD_FILE/OUTFILE 等副作用是否可行。

**验证计划**

- 本地/隔离： 隔离测试库：创建 STRUCTURED 模式模板，preQuerySql 设为 SELECT SLEEP(3)，保存工单，测量响应时间；确认前置查询在 save 阶段执行。；确认模板 update 可覆盖其他租户正在使用的全局模板（用两个测试租户验证）。；修复方向：模板写入与工单执行分离（模板仅平台管理员、加 step-up），前置查询改为只读且禁止多语句/危险函数，或移除 save 阶段的执行。
- 部署侧： 核对部署配置与网络策略，确认运行期事实。
