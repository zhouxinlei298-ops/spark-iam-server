# 模块与限界上下文

## 1. 拆分粒度

当前架构不采用“一个限界上下文对应一个 Maven 模块”。稳定粒度是：

- Maven 模块表达稳定的一级业务边界、发布候选边界和依赖边界。
- 每个业务模块统一采用 `authorization-server` 的 `interfaces`、`application`、`domain`、`infrastructure`
  标准 DDD 分层；每个子域（bounded context）作为模块内一级目录，内部各持一套完整的
  `interfaces`/`application`/`domain`/`infrastructure` 四层，子域之间通过 Application Contract / Port 协作。
- 子域表达模块内部的业务职责，不要求立即物理拆分；ArchUnit 和公开 Application Contract
  约束同模块内各子域之间的依赖。
- 依赖方向为 `interfaces -> application -> domain`；`infrastructure` 实现 Domain/Application 定义的
  Repository、Port 和 Gateway，并由 `authorization-server` 的进程级装配完成绑定。Domain 不依赖其他三层，Application 不依赖
  Interfaces 或 Infrastructure 的具体实现。
- 只有出现独立团队、独立发布、独立容量或强故障隔离需求时，才继续拆模块或服务。

当前仅保留少量业务/基础模块，避免十余个 Maven 模块带来的构建、装配和循环依赖复杂度。

命名采用业务能力而非项目名前缀：

- `administration` 描述 `authorization-server` 内的管理业务子域，并与外部 `/admin/**` 接口保持自然对应。
- Keycloak 的 Admin Console、Admin REST API 命名只用于接口表层，不作为本方案的领域模块名称。
- 不使用 `admin-management`，因为 `admin` 与 `management` 语义重复。
- 不使用裸 `management`，避免与健康检查、指标等运维 Management Interface 混淆。
- 不使用 `admin-api` 或 `admin-server` 作为管理子域名称，因为它拥有领域模型、应用服务和持久化，不是独立服务。
- `user-web-bff` 描述当前唯一的 Web BFF 技术边界；出现多个 BFF 后再按前端改为 `console-bff`、`portal-bff` 等名称。

## 2. `shared-kernel`

职责：

- `TenantId`、`SubjectId`、`ApplicationId` 等稳定值对象。
- 通用领域错误标识、分页值对象和审计 Actor Snapshot。
- 少量稳定的跨模块 Domain/Integration Event 基础定义。
- 时间和 ID 生成抽象，不包含技术实现。
- 跨模块安全契约词汇：Header 名称（如 `OauthConstant.X_APP_ID`、`TenantContextSignature`）。运行期 HMAC/AES 原语、材料来源与 purpose 服务归 `security-crypto` 技术库，BFF 与授权服务器同批使用同一新格式契约；shared-kernel 不再读取材料或实现签名。

禁止放入：

- Spring Bean、数据库 Entity、Mapper 或 Repository。
- 用户、组织、应用等具体业务模型。
- HTTP、Redis、Nacos、JWT 工具类。
- 为消除编译错误而临时下沉的 Service 或 DTO。

## 3. `administration` 管理子域

该子域位于 `authorization-server` Maven 模块内，负责“管理面”和 `/admin/**` Resource API；其内部包含以下限界上下文。

### 3.1 Identity 子域

- 用户主体、账号状态、资料、用户组和用户设置。
- 用户凭证资料和 MFA 绑定信息的生命周期管理。
- 向 SparkIAM 的 `CredentialVerificationAuthenticator` SPI 提供受控实现，并保留 `UserIdentityQuery`。
- 不向授权服务器暴露密码哈希或数据库 Entity。

迁移来源包括 `User*`、`UserGroup*`、`UserSetting*`、`UserMfa*` Controller、Service、Repository、
Entity 和 Mapper。

### 3.2 Organization 子域

- 租户、企业、组织、组织组、岗位、站点和工作空间。
- 组织树、成员归属和租户有效性查询。
- 向 Identity、Access 和 Authorization Server 提供只读 Membership Snapshot。

### 3.3 Access 子域

- 角色、角色组、菜单、资源和权限关联。
- RBAC/ABAC 策略计算。
- `/admin/**` 的用户权限上下文和权限 Snapshot。

### 3.4 Application 子域

- 应用、OAuth Client、redirect URI、post-logout URI 和 Scope。
- Application MFA 策略和应用资源配置。
- 向授权服务器提供 `RegisteredClientSnapshotQuery`；租户登录策略由 Platform 子域统一提供。
- `sys_application*` 表族的唯一写入权。

### 3.5 Federation Configuration 子域

- 社交/企业身份供应商定义、配置和 Secret Reference。
- 供应商启停、租户绑定和属性映射规则。
- 仅管理配置；外部 IdP 授权、回调和登录状态属于授权服务器运行时。

### 3.6 Platform 子域

- 字典、参数、数据源、文件、模板和工单等平台辅助能力。
- 当前阶段留在 Administration 中；达到独立演进条件后再拆出。

### 3.7 当前结构

Administration 采用子域优先的组织方式。Identity、Organization、Access 等子域作为模块内一级目录，
每个子域内部各持一套 `interfaces`/`application`/`domain`/`infrastructure` 四层；进程级装配（启动类、
Web/调度/BFF 配置、全局异常等横切）位于 `authorization-server` 模块根装配区，不塞进业务子域。

```text
authorization-server/
└── src/main/java/org/apollo/oauth/administration/
    ├── identity/
    │   ├── interfaces/{http,dubbo,operations}
    │   ├── application/{service,model,convert}
    │   ├── domain/{model,repository}
    │   └── infrastructure/{entity,mapper,repository,adapter,security}
    ├── organization/            # 同结构，按需增减 application/event、infrastructure/job 等
    ├── access/
    ├── application/             # 应用/OAuth Client 子域
    ├── sociallogin/
    ├── platform/
    └── shared/                  # 管理面共享内核：contract（供授权运行时消费的 Snapshot/Query 端口）、constant、model、cache、utils
```

上述各子域内的职责目录按实际代码需要创建，不要求每个子域齐备四层、不要求为了目录对称建立空包。

### 3.8 落位约定

- `protection`（受保护字段与历史迁移）与 `organization` 的受保护属性能力同样按
  `interfaces`/`application`/`domain`/`infrastructure` 组织，不按"特性包"平铺：历史迁移的端口在
  `protection/application/port`、结果模型在 `application/model`、JDBC 与 SDK 适配器在
  `infrastructure/adapter`、配置在 `infrastructure/config`。
- `@Configuration`/`@ConfigurationProperties` 只能落在子域 `infrastructure`（如 `infrastructure/config`）或
  `bootstrap` 装配层；落在 `application`/`interfaces`/子域根目录会让"应用层依赖部署配置"看起来成立，
  并由 `SpringConfigurationPlacementTest` 阻断。
- 部署配置与领域对象分离：`shared/infrastructure/config` 读取 `apollo.deployment.*` 与 `apollo.trusted-domains.*`，
  装配 Spring-free 的 `DeploymentContract` 以及 `shared/domain/model` 的 `DeploymentTrustedDomains`、
  `DeploymentIssuerAddresses`；`application` 层只依赖这些领域类型，不导入配置类。
- 子域名与层名同名时（`application` 子域的 `application` 层）目录为 `application/application`；
  不要因为路径深就把配置类、装配类放进 `application/application/service`。
- 请求/线程上下文与框架身份对象只能由 `infrastructure` 读取：当前认证用户经
  `shared/application/port/AuthenticatedUserContext` 端口消费，由 `shared/infrastructure/security` 的
  `RequestContextAuthenticatedUserContext` 实现（读取 `RequestLocalContextHolder`，缺失或非法一律按登录过期
  fail-closed）。同一约定见 `iam` 的 `CurrentTenantProvider`、`CurrentSubjectProvider`。
- 请求上下文只有一个来源与一个写入者：`/admin/**` 由 `` 绑定有效租户（`/admin/personal/**`
  固定为操作者租户，跨租户管理需 BFF 签名校验）与操作者，公开入口（如 `/{tenant}/registration`）按路径租户显式绑定；
  绑定统一经 `ApolloOauthContextBinder`，同租户嵌套为 no-op、异租户嵌套直接失败。业务层经
  `shared/application/port` 的 `AuthenticatedUserContext`（fail-closed）、`CurrentTenantProvider`/`CurrentSubjectProvider`
  （原值读取）、`RequestContextScope`（`bindTenant`/`runAsTenant`/`markAsSystemActor`）访问，不得引用
  `RequestLocalContextHolder`（`RequestContextIsolationTest` 守卫），端口与绑定契约由
  `RequestContextPortBindingTest` 固定。
- 拦截器归属按"它守护谁"判定：守护单个子域前缀的守卫留在该子域（如只守 `/admin/platform/**` 的
  `platform/infrastructure/security/TenantAuthPageAssetGeneratedCrudGuard`）；守护全部 `/admin/**` 且不依赖任何
  子域实现的横切边界组件落在 `shared/infrastructure/security`；拦截器的**注册**（路径前缀、order、启用条件）
  属于进程装配，只放在 `bootstrap`（`SpringWebConfiguration`）。不要把装配配置误当成组件归属，
  也不要把横切边界组件塞进某个业务子域。
- 缺上下文一律 fail-closed：读端口按原值语义透传，要求租户/主体存在的调用点必须在同一处显式校验
  （`ArgumentAssert.notEmpty`、`TenantFlowAccessGuard.assertTenantContext`、`AuthenticatedUserContext.requiredTenantId`、
  `iam.protocol.application.port.CurrentActorProvider.requiredActorSubjectId`），不得把空租户静默传给仓储查询或
  缓存键；只有明确允许缺省的读点（空租户返回空页等）才保留原值语义并写明理由。审计引用这类"操作者必须存在"的
  读取不得回退到宿主默认主体。

### 3.9 异常、Advice、Interceptor、Filter 落位契约

- 不建立全模块统一的 `exception` 包。异常按所有权分层：
  - 跨进程稳定错误码与客户端异常：`integrations/administration-api` 的 `shared` 包；
  - 管理面跨子域契约异常：`administration/shared/contract/<capability>`；
  - 应用编排异常：`<context>/application/exception`；
  - 领域不变量异常：`<context>/domain/exception`，强绑定聚合时可留在 `domain/model`；
  - 基础设施适配异常：`<context>/infrastructure/exception` 或具体功能目录；
  - 技术库契约异常：`security-crypto` 的 `api`；工具专属失败留在 `infrastructure/<feature>`。
- 所有可抛出的 `Throwable` 子类必须以 `Exception` 或 `Error` 结尾；`*Failure` 只允许表示非异常的
  状态枚举、实体或失败清单，例如 `BffAuthenticationFailure`、`HistoricalProtectedFieldMigrationFailure`。
- 全局 HTTP 异常处理属于进程装配，不属于业务子域：
  - `authorization-server`：`bootstrap/support/advice`；
  - `user-web-bff`：`interfaces/advice`。
  `@RestControllerAdvice` / `@ControllerAdvice` 不得放进 `shared`、`application`、`domain` 或 `infrastructure`。
- `GlobalExceptionHandler` 只处理 Apollo 自有、类型明确的异常（SMS、OSS 内容/凭据、数据保护、Flow 契约、Passkey
  配置等）；通用 Web/JDK 异常由框架 `DefaultExceptionHandler` 处理，不得在 Global 中增加
  `@ExceptionHandler(Exception.class)` 或 `Throwable.class`，否则会越过协议和交互边界。
- 拦截器与 Filter 的实现随它保护的边界：
  - 子域前缀守卫留在 `<context>/infrastructure/security`；
  - 全局 `/admin/**` 等跨子域守卫留在 `administration/shared/infrastructure/security`；
  - 上下文传播 Filter 可留在 `infrastructure/context`；
  - 进程级拦截器固定放在 `bootstrap/interceptor`。
- 注册与顺序只放在配置层：`authorization-server` 放 `bootstrap/config`，`user-web-bff` 放
  `infrastructure/config`。实现类不得为了注册方便搬进 `config`。
- 目录契约由 `CrossCuttingPlacementArchitectureTest` 与
  `CrossCuttingRegistrationPlacementContractTest` 守卫；新增例外必须在同一变更中更新契约与守卫。

## 4. `authorization` 运行时子域

该子域与 `administration` 同处 `authorization-server` Maven 模块，负责授权面，包括 OAuth/OIDC 协议以及完成授权所需的认证交互。

### 4.1 Protocol 子域

- Discovery、JWKS、Authorize、Token、UserInfo、Introspection、Revocation 和 OIDC Logout。
- Authorization、Authorization Code、Refresh Token、Consent 和 Interaction Store。
- Administration Client Snapshot 到 SparkIAM `RegisteredClient` 的适配。Snapshot 查询、结构准入、Token 策略
  override 与安全域映射分别由独立 Adapter 负责；`ApolloRegisteredClientRepository` 只是 SparkIAM Repository
  的薄入口。
- `RegisteredClient.id` 使用 Apollo `appId`；TTL 只转换为 `ClientTokenPolicyOverride`，最终由 SparkIAM effective
  token policy 裁决；tenant / application / site domain 进入 SparkIAM 前组装为不可变 security domain snapshot。
- 受管签名密钥生命周期与 `sys_iam_sign_key` 元数据：kid、算法、状态、外部私钥位置、内容摘要和乐观锁版本。
- `sys_iam_sign_key` 只保存密钥元数据；私钥 JWK、KMS/Vault 凭据和任何可恢复私钥参数都不得进入数据库。

### 4.2 Interaction 子域

- 登录、Consent、MFA、TOTP Enrollment、拒绝授权和恢复授权流程。
- `AuthorizationInteractionController` 及其 Request/Response DTO。
- 只接受 opaque `interactionId` 和服务端 Interaction CSRF。
- 管理授权服务器 Cookie `SPARK_IAM_SSO`。

### 4.3 Authentication 子域

- 用户名密码、短信、CA、TOTP 等认证方式的编排。
- MFA Challenge、Assurance 和登录风险策略。
- 通过 Administration Facade 验证用户和凭证，不新增对 Administration Entity/Repository 的直接读取；已登记的历史债务由 `StageOneArchitectureGuardTest` 约束为只减不增。
- 认证成功只形成 `AuthenticatedIdentitySnapshot`，Token 仍由 Protocol 子域签发。

### 4.4 Federation Runtime 子域

- 外部 IdP 授权、回调、Profile 标准化和本地账号绑定编排。
- Direct、Interaction、Binding Flow 的 State/Ticket。
- 通过 Administration 查询供应商配置，不直接写供应商配置表。

### 4.5 SSO 子域

- 授权服务器 SSO Session 的创建、轮换、解析和撤销。
- 只服务于 OAuth/OIDC 授权交互，不作为业务应用 BFF Session。

### 4.6 Audit 与 Observability 子域

- `audit` 拥有 IAM 安全审计 Outbox、审计事实和同事务安全事件写入边界。
- `observability` 拥有 IAM 运行时统一事件、事件保留租约和只读管理查询接口。
- 平台/租户 Flow 配置发布、解析缓存与解析审计仍归 `administration.platform`；只有 Flow 运行时观测事实进入 `iam.observability`。
- 授权服务器事件只写入 `sys_iam_event` 的 `AUTHORIZATION_SERVER` 维度；旧 `sys_auth_server_event` 已退役。

### 4.7 当前结构

Authorization Server 同样采用子域优先的组织方式，Protocol、Interaction、Authentication 等子域作为
模块内一级目录，每个子域内部各持一套四层；进程级装配位于 `authorization-server` 模块根装配区。

```text
authorization-server/
└── src/main/java/org/apollo/oauth/iam/
    ├── authentication/          # 主体认证与附加验证：PASSWORD/PASSKEY/SOCIAL、TOTP/SMS_OTP/RECOVERY_CODE
    │   ├── application/{service,command,event}
    │   ├── domain/{model}
    │   ├── infrastructure/{config,handler,mapper,entity,repository,security}
    │   └── interfaces/{http}
    ├── federation/
    │   ├── oauth2/
    │   ├── oidc/
    │   └── social/{application,domain,infrastructure}
    ├── interaction/
    │   ├── application/{service,model}
    │   ├── domain/{model}
    │   └── interfaces/{http}
    ├── protocol/
    │   ├── application/{service}
    │   ├── domain/{model,repository}
    │   └── infrastructure/{config,repository,security}
    ├── audit/                   # 安全审计 Outbox 与投递（横切支撑能力，非业务子域）
    ├── observability/           # IAM 可观测事件采集与留存（横切支撑能力，非业务子域）
    └── shared/                  # 横切共享基础件，只放无独立生命周期的内容
        ├── context/             # 可信 tenant/OAuth context 绑定与执行
        ├── contract/            # 少量稳定的跨子域模型契约
        └── security/            # 通用密钥生成与摘要工具
```

上述各子域内的职责目录同样按需创建，不要求所有子域机械拥有完全相同的目录集合。

### 4.8 对外数据模型统一契约

HTTP 请求/响应模型与被多适配器共用的传输模型，全模块统一落在 `<子域>/application/model`，入参 `*DTO`、
出参 `*VO`、处理结果 `*Result`。`interfaces` 只保留控制器与适配器，不再出现 `*DTO`/`*VO`/`*Request`/
`*Response` 型数据模型；`domain/model` 只保留领域对象与值对象，禁止 HTTP/序列化/校验注解。
该落位由 `ApiModelPlacementArchitectureTest` 固定。

唯一的例外是出站适配器对上游响应的建模（当前只有 `administration/shared/infrastructure/client/AreaResponse`），
它不属于本服务对外契约，留在 `infrastructure`。跨进程稳定契约（BFF、网关、外部客户端共用）不属于本规则范围，
仍单独放在 `integrations/administration-api` 或子域 `shared/contract`，不得与 HTTP 契约重复定义同一语义。

历史包袱：`administration/shared/domain/model/{dto,vo}` 的 `CustomDTO`/`CustomVO` 是 2023 年代码生成器时代
的遗留，已登记为待抽出的跨子域共享契约，抽取完成后应从守卫的例外清单中删除。

`iam.shared` 不是业务子域，也不承载任何具备独立生命周期的能力。允许放入：可信 tenant/OAuth
context 绑定、稳定契约模型、通用密钥/摘要工具等无状态基础件。禁止放入：带有
`application`/`domain`/`infrastructure`/`interfaces` 完整分层的模块（例如审计、可观测留存这类有
实体、Mapper、Controller、定时任务的能力）、具有单一所有者的业务规则、领域模型、Flow Task、
认证方法或附加验证实现，以及仅为消除编译依赖而临时下沉的 Service 或 DTO。`iam.shared` 对业务
子域与支撑能力只能是单向被依赖，反向依赖属评审约定（2026-09-14 起不再设 ArchUnit 规则，
`SharedInfrastructureIsolationTest` 只守卫与 Web BFF 的部署边界）；确实需要业务能力时，
在 `shared` 内定义端口，由子域实现。

授权服务器禁止：

- 保存 BFF Session 或定义 `spark-user-web` 私有应用会话。
- 新增对 Administration Mapper、Entity 或 Repository 的引用；需要 Administration 数据时走
  `administration.shared.contract` 的 Query/Snapshot 契约（跨进程客户端走 `administration-api`）。
  存量直读是**已登记债务**，由 `StageOneArchitectureGuardTest` 以「白名单消费者 + 引用数只减不增」
  约束：口径覆盖 `domain.repository` 接口与 `infrastructure` 的 entity/mapper/repository，当前基线
  21 处引用 / 9 个已知消费者，只允许随迁移逐步减少。
- 让前端提交可信的 `client_id`、`redirect_uri` 或 Scope 恢复授权事务。
- 在协议 Controller 中直接处理管理业务写操作。

## 5. `user-web-bff`

职责：

- 管理端专用 `master` confidential OIDC Client。
- `/bff/login`、`/bff/callback`、`/bff/session`、`/bff/logout`。
- `/bff/admin/**` Cookie 认证、CSRF 校验和下游 Bearer 转发。
- `state`、PKCE verifier、nonce、return path 和服务端 Token Store。
- 独立 Cookie `__Host-apollo-bff` 和独立 Session Store。
- Access Token 懒刷新、Refresh Token 轮换并发控制和应用级 Logout。

禁止：

- 使用 `SsoSessionService`、`SsoSessionCookieService` 或 `SPARK_IAM_SSO`。
- 直接调用授权服务器内部 `AuthorizationService`、Store 或 Token Handler。
- 直接调用 Administration Repository/Mapper。
- 为其他第三方客户端提供共享 BFF Session。
- 依赖 `OAuth2ClientFlow`、`FlowResolver`、`FlowEngine`、`FlowTask` 或 FlowDefinition/binding 管理契约。BFF 不拥有本地身份物化和动态 Flow 的配置所有权。

`OAuth2ClientFlow` 仅用于身份联邦宿主：上游 OAuth2/OIDC 协议完成后，宿主必须执行本地身份映射、绑定、登录策略和
SSO/票据等动态节点。Web BFF 是 OIDC Relying Party；它通过 `OidcLoginCoordinator` 完成固定协议校验，原子消费
`ExternalLoginEvidence` 后创建自己的 `BffSession`，不解析或执行任何 `FlowDefinition`。

同进程部署只是一种装配方式，模块交互仍使用 OIDC 和 Bearer HTTP 语义，以保留未来独立部署能力。

### 5.1 当前结构

Web BFF 整体即一个 BFF 子域，包根为 `org.apollo.oauth.bff`，内部按 DDD 四层组织：

```text
user-web-bff/
└── src/main/java/org/apollo/oauth/bff/
    ├── application/
    │   └── service/               # 登录 / 回调 / 退出、session、token、代理和租户切换 focused services
    ├── interfaces/
    │   └── controller/            # BffController：HTTP 参数和响应适配
    ├── domain/
    │   └── policy/                # Apollo 产品准入策略，例如管理端租户切换
    └── infrastructure/
        ├── security/              # ApolloWebBffAuthenticationFilter、BffSession/Cookie/Store、TokenRevocation、UserIdentityLoader
        ├── api/                   # Administration API HTTP client 与信任 Header 组装（签名契约定义在 shared-kernel）
        └── audit/                 # BFF 安全审计事件与可靠入口
```

应用层保持 focused services：`BffAuthenticationApplicationService` 编排登录、回调与退出，
`BffSessionApplicationService` 管理会话读取与撤销，`BffTokenApplicationService` 管理懒刷新与轮换，
`AdminApiProxyApplicationService` 管理下游代理，`TenantSwitchApplicationService` 执行租户准入与审计，
`BffResponseAssembler` 统一产品响应转换。`BffService` 只保留为 Controller 面向当前 API 的薄 facade，
不得重新聚合业务规则。

SparkIAM BFF starter 只提供显式启用的 Cookie、CSRF、session store 等安全 building blocks，不注册 Controller、
Filter、代理或路由。Apollo 拥有 `/bff/**` 产品 API、会话模型、租户切换策略、管理代理、审计事件和响应结构，
并通过 `SparkIamBffSessionStoreAdapter` 将自己的 BFF session store 接入 SparkIAM BFF Runtime。

## 6. `authorization-server` 进程级装配

职责仅包括：

- Spring Boot 启动类和进程级配置。
- Administration、Authorization 运行时和 Web BFF 的模块装配。
- Nacos、Dubbo、Seata、数据源和 Web 容器启动配置。
- 进程级健康检查和部署 Profile。
- 可执行 Jar `finalName`、`spring.application.name` 和部署服务名可继续使用 `apollo-user-center`。

禁止新增业务 Controller、Domain Service、Repository、Mapper 或 Session Store。

建议包结构：

```text
authorization-server/
└── src/main/java/org/apollo/oauth/
    ├── JapIdsApplication.java
    └── config/
```

若 `user-web-bff` 后续物理拆出，`authorization-server` 只需删除该 Maven 依赖和装配配置，Administration 与
Authorization Server 的领域边界不受影响。

独立 `bootstrap` 模块并非当前架构；其取舍和重新评审条件见[ADR-0007](adr/0007-unified-authorization-server-module.md)。

## 7. `integrations` 与 SDK Contract

`integrations/administration-api` 是 Administration 对其他进程公开的协议无关契约模块，包含：

- 按 Identity、Organization、Access、Application 等能力拆分的 `*AdministrationOperations`。
- Command、Query、Result、分页结果、稳定错误码和调用上下文定义。
- Dubbo 与 HTTP 均可表达的同步业务语义，不包含 Controller、Dubbo 注解或 HTTP 类型。

`integrations/administration-api` 不得依赖 Spring MVC、Dubbo、Retrofit、RestTemplate、数据库 Entity、内部 Domain
Model 或 Repository。需要跨进程传输的类型使用稳定字段和明确版本语义，不能直接复用持久化实体。

`integrations` 是 `packaging=pom` 的 User Center SDK 聚合父模块，聚合模块本身不包含 Java 代码：

```text
integrations/
├── pom.xml
├── administration-api
├── administration-client-dubbo
├── administration-client-http
└── administration-spring-boot-starter
```

- `administration-api` 只承载对外 SDK 契约，不混入 Controller、Dubbo 注解、传输适配或持久化实现。
- `administration-client-dubbo` 通过 Dubbo 代理实现 `integrations/administration-api`。
- `administration-client-http` 通过同步 HTTP 调用实现相同接口，默认基于 `RestOperations`。
- `administration-spring-boot-starter` 根据显式配置选择 Dubbo 或 HTTP 实现，并在配置缺失或冲突时快速失败。
- Administration 服务端的 Dubbo Service 和 HTTP Controller 都调用同一 Application Service，不复制业务逻辑。

`oauth-client` 与现有 `user-dubbo-client` 已一次性删除，不提供旧 artifact、包名或接口兼容层。稳定错误语义见
[Administration 错误码与故障语义](06a-administration-error-codes.md)。

## 8. Contract 边界

### 8.1 模块内 Contract（administration 子域 → authorization 运行时）

ADR-0007 统一模块后，以下 Contract 的提供者（administration 子域）与消费者（authorization 运行时）
同处 `authorization-server` 模块。它们已迁入 `administration/shared/contract/` 包，由 ArchUnit
包级守卫强制，不再作为独立 Maven 模块。

| Contract | 提供者 | 消费者 | 返回值/行为 |
| --- | --- | --- | --- |
| `UserIdentityQuery` | Administration | Authorization Server | `AuthenticatedIdentitySnapshot` |
| `CredentialVerificationAuthenticator` | SparkIAM | Administration 实现、Authorization Server 调用 | `Optional<AuthenticatedIdentity>` |
| `RegisteredClientSnapshotQuery` | Administration | Authorization Server | `RegisteredClientSnapshot` |
| `TenantLoginPolicyQuery` | Administration Platform | Authorization Server | `LoginPolicySnapshot` |
| `FederationProviderQuery` | Administration | Authorization Server | `FederationProviderSnapshot` |
| `PermissionSnapshotQuery` | Administration | Admin Resource API | `PermissionSnapshot` |

### 8.2 跨进程 Contract（integrations/administration-api → 外部消费方）

`integrations/administration-api` 子模块只承载面向跨进程消费方的公开协议无关契约（`*AdministrationOperations`
及其 Command/Query/Result），不含模块内部端口与 Snapshot。

依赖方向（由 `AdministrationApiRemoteBoundaryGuardTest` 固定）：

- 服务端**非适配器**代码（`administration` 各子域的 `application`/`domain`/`infrastructure`、`iam` 运行时）
  只能依赖 `administration/shared/contract/**`，不得依赖 `administration-api`；
  `interfaces/**`（Dubbo/HTTP 适配器）是唯一允许引用 `administration-api` 的服务端位置。
- `administration/shared/contract/**` 不得依赖 `administration-api`（绝对规则，当前实测为 0）。
- `administration-api` 不得再出现 `*Facade`/`*Snapshot` 命名的内部语义类型（绝对规则，当前实测为 0）。
- 存量违规按“只减不增”棘轮记录：生产代码引用 14 次/4 个类，测试代码 18 次/5 个类（2026-10-15 校准；
  令牌生命周期面按 D3 退役后重新实测，`AdministrationExceptionCodeRegistrationGuardTest` 为验证 `ADMN_*`
  过线而引用契约异常族，属已登记的测试消费者），完成迁移后必须同步下调基线。

| Contract | 提供者 | 消费者 | 返回值/行为 |
| --- | --- | --- | --- |
| `*AdministrationOperations` | Administration | `integrations` 客户端 / 外部服务（2026-10-14 起为 `apollo-iam-server` 服务端直连；`apollo-auth-server` 不再接入） | `Command` / `Query` / `Result`（Dubbo 或 HTTP） |
| `administration/shared/contract/**` 的 Facade/Query/Snapshot | Administration 子域 | IAM 授权运行时、其他 Administration 子域 | 进程内只读快照与端口（非跨进程） |
| OIDC Protocol | Authorization Server | Web BFF | 标准 HTTP 协议 |
| Admin Resource API | Administration | Web BFF / 外部客户端 | Bearer HTTP API |

跨模块 Snapshot 必须不可变，不包含 ORM 注解、密码哈希、Secret、Token 或数据库内部删除字段。

## 9. 表与状态所有权

当前保持同库，但建立子域级唯一写入权：

| 表族/状态 | 写入模块 |
| --- | --- |
| `sys_user*`、用户 MFA/设置 | Administration |
| 企业、租户、组织、岗位、站点 | Administration |
| 角色、菜单、权限关联 | Administration |
| `sys_application*` | Administration |
| `sys_social_*` 供应商配置 | Administration |
| Authorization、Code、Token、Consent、Interaction、`sys_iam_sign_key` | Authorization Server / `iam.protocol` |
| 登录/MFA Challenge、Federation State/Ticket | Authorization Server |
| `SPARK_IAM_SSO` Session | Authorization Server |
| BFF Session、PKCE state、return path、服务端 Token | Web BFF |

跨模块查询只能通过 Application Contract、只读 Projection 或事件维护的读模型完成，不能共享 Repository。

## 10. 继续细拆的触发条件

Administration 或 Authorization Server 内部子域只有同时满足至少两项条件，才进入新的架构评审：

- 有独立负责团队和稳定代码所有权。
- 发布频率长期明显不同。
- 有独立扩缩容或故障隔离需求。
- 数据所有权已经清晰且跨域事务可控。
- 现有 Maven 模块构建时间或变更冲突成为主要效率瓶颈。

不能仅因目录较大或类数量较多就创建新的 Maven 模块。

## 11. 已完成演进结论

- 领域 API 不再暴露数据库 Entity；管理面通过 Query、Facade 和不可变 Snapshot 向授权运行时提供必要信息。
- 管理面与授权运行时均按子域切片归位，且同处 `authorization-server`；不再保留独立 `administration` 或 `bootstrap` Maven 模块。
- BFF 拥有独立 Cookie、Session、OIDC Client 与 Token 生命周期，不与授权服务器 SSO 共享状态。
- `integrations/administration-api` 与 Dubbo/HTTP 客户端已切换为协议无关契约，旧 `user-dubbo-client` 和空 `oauth-client` 不提供兼容层。

未来新迁移、物理拆分或上线工作必须单独建立[实施计划](../../implementation-plans/README.md)，不能回写为本知识库的阶段路线图。
