# AGENTS.md

本文件为 Codex (Codex.ai/code) 在此代码库中工作时提供指导。更多背景与细节见文末「细节索引」。

## 指令优先级与自主执行

- 在运行时系统、开发者指令和工具权限约束范围内，**用户当前指令优先级最高**，优先于本文件、Skills 和历史说明；当前指令未变更的既有授权继续有效。
- 已授权、信息足够的修改任务直接完成检查、实现、相关验证和交付；常规实现细节自行判断，不重复请求许可。仅要求解释、审查或方案时，交付分析结果。
- 文档冲突按适用范围处理：更靠近目标文件的 `AGENTS.md` 优先于父级通用约定；Skills 的通用示例服从项目技术基线。只有关键歧义无法从现有材料消除，或操作需要尚未获得的授权时才提问，并继续不受阻的工作。
- Skills 按任务相关性选择，只读取所需资料；同一会话已读取且未变化的规则不重复加载。首次使用时简要说明用途，无需每次回复套用固定调度模板。
- 验证与改动风险匹配；纯说明文档检查内容、链接和差异，代码或构建配置运行受影响模块的相关检查。交付时报告结果、验证证据和实际阻塞。

## Java 工作方式

采用「项目 AGENTS.md + java-development-guide」：本文件规定版本、模块边界和验证命令；Java 编码、重构与评审默认优先加载 `java-development-guide` 规范技能，用规范确定命名、分包分层、异常与响应契约、日志与安全实现，再落到本项目基线。规范源位于 `../../java-development-guide/`，按当前决策读取相关章节。

规范技能与本文件冲突时以本文件为准，但不得以「按需」为由跳过规范。除该规范外不额外串联通用 Java/Spring、架构、测试或部署技能；用户明确要求或任务需要专项能力时再选择对应技能；本项目的图表要求继续适用。

## 项目定位与技术基线

这是一个以 **OAuth 2.0/2.1 授权服务器与 OpenID Connect Provider** 为核心、遵循
**领域驱动设计 (DDD)** 架构的 **多模块 Maven 项目**。语言与编译基线为 Java 8，Spring Boot 2.7.9，
当前运行数据库为 MySQL；后续实现必须同时考虑 PostgreSQL 兼容性，新增和修改的数据库能力按下述双数据库约束维护，不能以当前部署为 MySQL 为由引入未经隔离的专有语法。KingbaseES 不自动等同于 PostgreSQL，需单独验证其兼容性。
完整技术栈见[工程与运行基线](docs/knowledge-base/engineering-baseline.md#技术栈)。

最小验证命令：

| 目的 | 命令 |
| --- | --- |
| 构建 authorization-server 及反应堆依赖 | `mvn -pl authorization-server -am clean package` |
| 运行主应用（默认端口 8701） | `cd authorization-server && mvn spring-boot:run` |
| 跳过测试构建 | `mvn clean install -DskipTests` |

**本地启动/演练必带密钥目录**：local profile 启动与密钥依赖 E2E（`BffContractModeE2ETest`、
`ResourceContractDistributionE2ETest`）必须注入 `APOLLO_SECURITY_KEY_DIR=$PWD/security`
（keyring/保护密钥物料位于仓库根 `security/`，缺失启动失败；该目录不入库）。从仓库根
`export APOLLO_SECURITY_KEY_DIR=$PWD/security` 后再进入模块启动；在 `authorization-server/`
目录内直接启动时为 `$PWD/../security`。

构建全量命令、环境 Profile、配置来源、Dubbo 配置、进程入口与资源处理约定见
[构建与运行](docs/knowledge-base/engineering-baseline.md#构建与运行)。

## 项目职责与 OAuth 2.0/2.1 边界（强制）

本节规定本项目新增和修改代码时的架构边界，适用层级见「指令优先级与自主执行」。现有遗留实现不构成继续扩大职责的依据；发现与本节冲突时，
应隔离并制定迁移方案，不得复制或扩散冲突设计。

### 项目定位

- 本项目的核心职责是作为 OAuth Authorization Server 和 OIDC Provider，完成授权请求、资源所有者认证与同意、
  授权码和 Token 签发、刷新、撤销、内省、Discovery、JWKS、UserInfo、OIDC Logout，以及这些流程必需的
  SSO、MFA 和外部身份源认证编排。
- 用户、组织、角色、权限、应用、OAuth Client、Scope、凭证和身份源配置属于授权服务器的管理面；它们只能为
  身份治理、客户端治理、授权策略和协议运行提供可信数据，不得借此把项目扩展为通用业务中台。
- 字典、文件、工单等既有平台辅助能力只允许维护或按既定迁移计划收敛。与认证、授权、身份治理或客户端治理
  没有直接关系的新业务能力不进入本项目，应放入对应业务服务。
- 每个新增端点、模块、数据表和跨服务依赖都必须能说明它服务于哪一项授权服务器或支撑面职责；无法说明时，
  默认判定为越界，不得实现。

### OAuth 角色所有权

| 边界 | 本项目允许的职责 | 禁止混入的职责 |
| --- | --- | --- |
| Authorization Server / OIDC Provider | `/oauth/**`、`/.well-known/**`、授权交互、认证、Consent、Token、授权服务器 SSO、Federation Runtime | BFF 应用会话、业务页面状态、下游业务 API 聚合、替资源服务器执行领域鉴权 |
| Administration 管理面 | 管理身份、组织、权限策略、客户端、Scope、凭证和身份源配置，并向授权服务器提供稳定 Snapshot/Facade | 直接签发 Token、处理授权事务、读取或操作授权服务器 Store |
| Client / Web BFF | 发起授权请求，持有 `state`、`nonce`、PKCE verifier，处理 callback，管理应用 Session 和服务端 Token | 调用授权服务器内部 Service/Store、复用授权服务器 SSO Session |
| Resource Server | 校验 Access Token 的签名、`iss`、`aud`、有效期和 Scope，并执行领域权限判断；本项目的 `/admin/**` 属于该边界 | 登录用户、签发 Token、把业务权限判断反推给授权服务器 |

- `/oauth/**`、`/bff/**`、`/admin/**` 必须按路由保持协议、安全上下文、Cookie、错误模型和 Filter Chain 隔离；
  同进程部署不代表可以跨边界直接调用内部实现。
- `POST /oauth/interactions/resume` 完成点挂**交互完成回执**（通用协议侧能力，默认关闭，
  `spark-iam.interaction-completion.enabled=true` 才装配）：交互以已认证身份完成时记录短 TTL 回执
  （`interactionId → subject/tenant/clientId`，不含业务语义与认证材料），并提供部署内部查询端点
  `GET /internal/interaction-completions/{interactionId}`（服务凭据 Bearer + 常量时间比较 ≥32 字节；
  401 凭据失败 / 404 回执缺失；TTL 内可重复读取）。回执写入失败只记录告警，不阻断登录主流程。
  本服务**不承载业务策略**：企业认证阻断等业务判定由网关（apollo-iam-server）消费该回执自行执行。
  社交登录永久排除。
- 授权服务器只根据已登记客户端、授权策略和可信身份 Snapshot 生成协议结果；资源服务器负责判断 Token 能否访问
  具体业务资源。Scope/Claim 是授权输入，不等于领域对象级权限结论。
- OAuth 解决委托授权，不等同于用户登录协议。需要认证语义、ID Token 或标准身份 Claim 时必须显式使用 OIDC；
  未请求 `openid` Scope 时不得产生 OIDC 身份语义。

### HTTP 路由前缀与命名（强制）

路由前缀即安全边界，未在架构基线中声明的前缀一律视为越界。

- 对外 HTTP 接口只能落在已声明前缀内：`/oauth/**`（授权服务器协议）、`/.well-known/**`（发现）、
  `/bff/**`（BFF）、`/admin/**`（管理面 = console 唯一调用边界，BFF 经
  `BffConsolePathPolicy` allowlist 代理）、`/me/**`（登录用户自服务：Bearer + 身份租户、
  不检查 `userType`、不采信 `tenantId` 头，由 `IamSelfServiceInterceptor` 保护）、
  `/internal/api/v1/**`（HTTP 管理 SDK 契约面，2026-11-05 自 `/admin/api/v1/**` 硬切迁移，无旧路径别名）。
- 禁止新增 `/api/**`、`/passkey/**`、`/authenticators/**` 等未声明前缀。历史遗留的裸前缀
  （`/password-security`、`/user-role-relation`、`/social-provider-secret-audit`、`/openapi/sms`）
  只允许维护，不得复制此形态；迁移它们必须与前端同批发布。`/internal/**` 仅用于服务间入口
  （例如 BFF 到授权服务器的安全审计上报），不得被浏览器或管理面复用；唯一例外是
  `/internal/api/v1/**`——HTTP 管理 SDK 契约（用户 Bearer + sdk resource/scope，不检查
  `userType`，租户取身份租户），由 `IamSdkBearerInterceptor` 独立保护，不得与其他 `/internal/**`
  服务 token 面共用拦截器或认证模型。
- 基础路径统一为 `/admin/<域>/<资源>`：域段与本项目的 DDD 包对齐
  （`authentication`、`application`、`platform`、`protection`、`observability` 等），资源段使用 kebab-case，
  同一资源保持单复数与命名一致。
- 新增 `/admin/**` 之外的受控路由前缀时，必须同步更新 `SpringWebConfiguration` 中的 Bearer 拦截路径与安全
  Filter Chain。遗漏会导致租户与主体上下文缺失，接口在运行时 fail-closed；不得只依赖 Controller 能编译通过。
- 每个 Controller 的基础路径必须由测试锁定（断言类级 `@RequestMapping` 值），路径变更必须同步更新该测试、
  前端调用与实施文档。
- 前端 `httpClient` 的 `baseUrl` 取自 `VITE_APP_BASE_API`（开发值为 `/api`，开发代理会剥离该前缀），
  因此前端声明的路径必须是后端真实路径（例如 `/admin/authentication/passkeys`），不得再手工叠加 `/api` 前缀；
  `/admin/**` 前缀由请求钩子按部署形态改写为 BFF 路由。

### OAuth 2.0 兼容与 OAuth 2.1 安全基线

- 现有 OAuth 2.0 兼容能力必须明确标注所依据的规范、适用客户端和退出计划；不得以兼容为由降低新客户端的
  OAuth 2.1 安全基线。
- 新的用户交互客户端只允许 Authorization Code Flow，并强制 PKCE `S256`。公共客户端不得保存或发送
  Client Secret；机密客户端必须使用服务端可保护的凭证并接受客户端认证。
- Implicit Grant 和 Resource Owner Password Credentials Grant 不得用于新客户端或新流程。存量 Password Grant
  只能作为隔离的、可审计、可关闭的迁移兼容能力，必须受客户端白名单、最小 Scope、限流和退出计划约束，且不得
  声称符合 OAuth 2.1。
- Client Credentials Grant 只用于机密的机器客户端，不得表示终端用户身份，也不得签发需要用户上下文的 Claim。
- Redirect URI 必须精确匹配已登记值；授权请求必须防止 CSRF 和请求串改。OIDC 客户端必须校验 `state`、
  `nonce`、Issuer、Audience 和签名；授权服务器不得替客户端保存 PKCE verifier 或应用级 `state`。
- Access Token、Refresh Token、Authorization Code、Client Secret 和用户凭证不得出现在 URL、业务响应、文档、
  示例数据或日志中。生产协议流量必须使用 TLS；JWKS 只能发布公钥。
- Refresh Token 必须绑定客户端和原授权，受有效期、撤销及重放控制；面向公共客户端时采用轮换或具备等价安全性
  的发送方约束机制。Scope 必须按“客户端登记上限、用户授权和策略允许范围”的交集签发。
- 自定义 Grant、Claim、Scope 或 Token 交换只能作为有命名、有文档、有威胁模型的扩展，不能冒充标准 OAuth/OIDC
  语义，不能复用标准参数表达不同含义，也不能绕过标准端点已有校验。

规范基线至少包括 OAuth 2.0（RFC 6749）、Bearer Token（RFC 6750）、PKCE（RFC 7636）、Authorization Server
Metadata（RFC 8414）、OAuth 2.0 Security Best Current Practice（RFC 9700）以及项目实际启用的 OIDC 规范。
OAuth 2.1 以项目锁定的正式规范版本为准；无论版本状态如何，上述更严格的安全约束不得回退。

### 协议实现约束

- 标准 OAuth/OIDC 端点必须保持标准 HTTP 状态、Header、参数和错误结构，不得套用 Apollo 通用
  `code/message/result` 响应包装；业务管理 API 也不得反向复用协议错误模型。
- **SparkIAM 是 IAM 框架属性与 OAuth/OIDC 协议常量的唯一所有者。** 涉及 `spark-iam.*` 配置属性、默认值、
  OAuth/OIDC 参数名、错误码、response type、scope、prompt、PKCE 方法或客户端认证方法时，必须先在 SparkIAM
  中检索并直接引用其定义；不得在 `shared-kernel`、`administration-api`、`authorization-server`、`user-web-bff`
  或其测试中复制字面量、另建同义常量或维护并行默认值。
- 优先使用 `OAuth2ParameterNames`、`OAuth2ErrorCodes`、`OAuth2ResponseTypes`、`OidcScopes`、`OidcPrompts`、
  `OAuth2PkceMethods`、`OAuth2ClientAuthenticationMethods` 以及相应 SparkIAM Properties 类型。SparkIAM 尚无
  所需且语义属于通用 IAM / 标准协议的定义时，先在 SparkIAM 补充带测试的公共定义，再由 Apollo 引用；不得以
  `OidcClientDefaults` 一类 Apollo 本地默认值类作为替代。
- 数据库列名、序列化字段、业务审计正文、页面路由及纯 Apollo 业务配置仅在语义不属于 SparkIAM 协议属性或常量时
  才可保留本地文本；文本相同不等于语义相同，不能错误复用协议常量。
- 同一 OAuth/OIDC 路径只能有一个权威实现，禁止增加旁路 Controller、重复 Filter、测试专用后门或绕过
  Consent、PKCE、客户端认证、Redirect URI、Scope 校验的快捷入口。
- Issuer 必须是稳定且由部署显式配置的外部地址，并在 Discovery、Token 校验和 OIDC 元数据中保持一致；不得根据
  请求 Host、Pod 地址或内部端口动态推导。
- 修改端点、Grant、客户端认证、Token/Claim、Consent、Session、Logout 或密钥行为前，必须标明规范依据、所属
  OAuth 角色、威胁模型、兼容影响和回归用例。偏离标准或保留遗留行为必须有 ADR/迁移文档，不能只写代码注释。
- 协议变更至少回归 Authorization Code + PKCE、错误响应、Redirect URI、Scope、Token 生命周期、撤销、JWKS；
  涉及 OIDC 时还需回归 Discovery、`nonce`、ID Token、UserInfo 和 Logout。涉及边界调整时同步验证
  `docs/knowledge-base/oauth-server-ddd/` 中的依赖与会话约束。

## 模块与分层

### 模块结构

| 模块 | 用途 |
|--------|---------|
| `authorization-server` | 统一业务模块（按 [ADR-0007](docs/knowledge-base/oauth-server-ddd/adr/0007-unified-authorization-server-module.md)）：承载 OAuth 2.0/2.1 授权服务器与 OIDC Provider、认证交互、SSO、MFA、身份联邦运行时，以及用户/组织/权限/应用/身份源/平台管理面；同时包含进程级装配与启动类 `com.github.sparkzxl.oauth.bootstrap.IamServerApplication`。它由原 `oauth-server` 重命名，包名仍为 `com.github.sparkzxl.oauth`，可执行 Jar 的 `finalName`/服务名为 `spark-iam-server` |
| `user-web-bff` | 独立 Maven 模块，承载面向 `spark-user-web` 的 BFF 运行时（`__Host-apollo-bff` Cookie/Session、OIDC Client Flow、Bearer 转发），不依赖授权服务器/SSO 内部类型 |
| `security-crypto` | 运行期用途化 AES/HMAC 基础设施技术库及独立本机 cleanup 命令；业务只依赖 api purpose 服务，不向业务暴露 SecretKey，不随应用启动连接清理数据库 |
| `shared-kernel` | 跨模块稳定值对象与常量（`TenantId`/`SubjectId`/`ApplicationId` 及 SMS/MFA/OAuth 常量、`LoginStatus`、`SmsPlatformEnum`、`PhoneNumberUtil` 等）；禁止 Spring Bean、数据库 Entity 或工具类 |
| `integrations` | User Center SDK 聚合模块：`administration-api` 是 Administration **对外进程**公开的协议无关契约（`*AdministrationOperations`/`*Operations` 及其 Command/Query/Result、`PageResult`），不依赖 Spring MVC、Dubbo 或持久化；`administration-client-dubbo`、`administration-client-http` 适配该契约；`administration-spring-boot-starter` 提供 Spring Boot 自动配置。**模块内部**跨领域契约（Facade/Query/Snapshot、`AppTypeEnum` 等）位于 `authorization-server` 的 `administration/shared/contract/`，二者不得混放。`oauth-client` 已删除，`user-dubbo-client` 已删除，不得新增兼容依赖或接口 |
| `code-generator` | MyBatis Plus 代码生成器，用于生成实体、Mapper 和 Service 层 |

### DDD 分层架构 (authorization-server)

authorization-server 模块遵循标准的 DDD 分层：

```
authorization-server/src/main/java/com/github/sparkzxl/oauth/
├── administration/      # 管理面目标一级域：principal、oauth、authentication、platform、shared
├── iam/                 # 授权面目标一级域：authorization、telemetry、shared
├── bootstrap/           # 进程装配与 UserCenterApplication
└── ...                  # 其他模块内边界；跨 Maven 模块的稳定类型应放在 shared-kernel
```

领域收敛目标：`administration` 只保留业务边界 `principal`、`oauth`、`authentication`、`platform` 和
`shared`；`iam` 只保留 `authorization`、`telemetry` 和 `shared`。一级业务目录下的二级目录只表达 DDD 分层
（`interfaces`、`application`、`domain`、`infrastructure`）；三级及以后只能按技术或能力分组，不得新增
`oauth.client`、`principal.organization`、`iam.authorization.protocol` 这类嵌套业务域包。

2026-10-18 的 `identity`、`organization`、`access`、`sociallogin`、`application`、`protection` 以及
`iam.protocol`、`iam.interaction`、`iam.authentication`、`iam.federation`、`iam.audit`、`iam.observability`
是待收敛旧目录。实施必须按
[领域包收敛计划](docs/implementation-plans/040-domain-package-consolidation-plan-20261018.md)
分批迁移；过渡期间不得扩大旧结构，新类必须直接落入目标一级域和 DDD 层。模块和依赖方向的权威说明位于
`docs/knowledge-base/oauth-server-ddd/`；修改模块边界、会话或协议流前必须先阅读其中的架构基线和 ADR。

新增或迁移类型时，**对外数据模型（HTTP 请求/响应、被 HTTP 与 Dubbo/内部适配器共用的传输模型）统一落在
`application/model`，入参用 `*DTO`、出参用 `*VO`、处理结果用 `*Result`**；`application` 另只放协议无关命令与查询，
`domain` 只放领域对象与值对象，**`interfaces` 只放控制器与适配器，不得出现 `*DTO`/`*VO`/`*Request`/`*Response`
型数据模型**；Servlet 包装器、Entity、Mapper 与外部协议适配器落在 `infrastructure`。
跨进程稳定契约（BFF、网关、外部客户端共用）单独放在 `integrations/administration-api` 或子域 `shared/contract`，
不得与 HTTP 契约重复定义同一语义。出站适配器对上游响应建模可留在 `infrastructure`，属于唯一例外。
上述落位由 `ApiModelPlacementArchitectureTest` 固定。
用例步骤、业务条件与结果构造放在 `application/service`，通过端口调用持久化能力；不得为复用旧仓储而在应用层构造基础设施 Entity。Entity 映射、条件写入及纯持久化事务组件放在 `infrastructure/repository`，可靠待办执行器和扫描调度放在 `infrastructure/job`，不得把后台执行编排混入仓储包。

`@Configuration`/`@ConfigurationProperties` 属于外部配置适配与进程装配，只能落在子域 `infrastructure`（如
`infrastructure/config`）或 `bootstrap` 装配层，不得落在 `application`、`interfaces` 或子域根目录，也不得为了
省事塞进 `application/.../service`；该约束由 `SpringConfigurationPlacementTest` 固定。部署配置读取与领域对象分离：
配置在 `infrastructure/config` 装配，`domain` 类型只接收构造参数，保证 `application` 层不反向依赖基础设施配置。
请求/线程上下文（`RequestLocalContextHolder`、MDC、Servlet 类型、框架身份对象）只能由子域 `infrastructure` 读取；
`application`、`interfaces` 通过 `shared/application/port` 端口消费：`AuthenticatedUserContext`（fail-closed 的主体/租户/
操作人）、`CurrentTenantProvider` 与 `CurrentSubjectProvider`（原值读取，允许缺省）、`RequestContextScope`
（`bindTenant`/`runAsTenant`/`markAsSystemActor`）。`/admin/**` 的上下文唯一来源是 `IamAdminBearerInterceptor`
→ `ApolloOauthContextBinder`（同租户嵌套 no-op、异租户嵌套失败）；该拦截器保护全部 `/admin/**` 子域且不依赖任何
子域实现，按横切边界组件落在 `shared/infrastructure/security`，路径与顺序只在 `bootstrap` 的 `SpringWebConfiguration`
注册（子域内守卫则放该子域的 `infrastructure/security`）。业务层不得再次设置宿主 ThreadLocal，
也不得直接引用 `RequestLocalContextHolder`；该约束由 `RequestContextIsolationTest` 固定。
`CurrentTenantProvider` 是全仓库唯一的租户读取端口（iam 侧旧同名端口已删除）；除端口实现、唯一绑定器与登记豁免外，
**任何层**（含 `infrastructure`、`shared-kernel`）都不得直接依赖 `RequestLocalContextHolder`，
触碰白名单以字节码级固化在 `RequestContextIsolationTest#SANCTIONED_REQUEST_CONTEXT_ADAPTORS`
（当前 10 个：四个 shared 端口实现、`ApolloOauthContextBinder`、租户信任边界
`TenantContextTrustInterceptor`——清空不可信路由的 tenantId 头 ThreadLocal（A-03）、
SDK 适配器 `TenantContextResolver`、
iam 侧登记豁免 `SmsCodeServiceImpl`/`V2FlowSelectionResolver`、离线工具 `FlowContentHashTool`）；
新增条目必须写明理由并优先改为注入端口，白名单只减不增。值对象（如 `LoginStatus`）的租户归属由调用方
显式设置，不得在静态工厂里读取线程上下文。
缺上下文一律 fail-closed：要求租户/主体存在的读点必须在同一处显式校验（既有写法：
`ArgumentAssert.notEmpty(tenantId, "租户不能为空")`、`TenantFlowAccessGuard.assertTenantContext(...)`、
`AuthenticatedUserContext.requiredTenantId()`、`CurrentActorProvider.requiredActorSubjectId()`），不得把空租户静默
传给仓储查询或缓存键；仅当该读点明确允许缺省（例如空租户返回空页）时才保留原值语义，并在代码中写明理由。

`user-web-bff` 的源码根为 `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/`，它保持自身的 DDD 分层并只通过稳定契约或 HTTP
调用与其他边界协作。

## 强制工程约束

### 多租户与隐式租户条件

MyBatis-Plus 租户拦截器会隐式从 `RequestLocalContextHolder.getTenantId()` 的 `ThreadLocal` 读取租户并追加
`tenant_id` 条件。OAuth/OIDC 协议端点通常没有 Apollo 请求租户上下文，不能把该隐式条件用于按全局 `app_id`
查找注册客户端。租户拦截豁免按两级机制表达，新增豁免不得引入注解旁路：

- **表级豁免（默认）**：无 `tenant_id` 列的协议面表与平台级全局表，豁免统一登记在
  `authorization-server/src/main/resources/config/bootstrap-mybatis.yaml` 的
  `mybatis-plus.data.ignore-table`（如 `tenant_info`、`sys_iam_sign_key`、`sys_social_provider`），拦截器按表名跳过拼接，
  启动期无请求上下文的读写同样安全；**不得用 Mapper 类型级 `@InterceptorIgnore(tenantLine = "true")`
  表达表级豁免**——它绕开登记治理，且被 `AuthenticationMapperTenantContractTest` 对 0020 表明文禁止。
  带管理入口的全局表按 A-11 同步三处：`ignore-table`、`GlobalTableRegistry`、
  `GlobalTableRegistryArchitectureTest`，写守卫由 `GlobalTableWriteGuardInterceptor` 承担
  （master 租户 + `userType=master`）。
- **方法级豁免（例外）**：表带 `tenant_id` 而特定查询必须跳过隐式条件（全局唯一键回查、步进因子按主体
  归属租户访问等）时，才允许 Mapper 方法级 `@InterceptorIgnore(tenantLine = "true")`，并按 0020 契约
  （`AuthenticationMapperTenantContractTest`）登记白名单评审；豁免方法自身的 SQL 仍要写明可信查找键和
  逻辑删除条件，不要只在 Service 方法上标注该注解。存量 oauth 域按全局 `app_id` 查找注册客户端的
  方法级豁免由既有测试锁定，待专项收敛，不作为新增豁免的范例。

实现机制见 [多租户实现机制](docs/knowledge-base/engineering-baseline.md#多租户实现机制)。

### 数据库查询约束

- **业务持久化统一使用项目 MyBatis-Plus 体系。** Repository 通过 Mapper / 既有 Service 实现数据访问；专用 SQL 放在 Mapper 注解或 XML，并按 `databaseId` 隔离方言。不得在业务 Repository / Service 中直接使用 `JdbcTemplate`、手写 JDBC 连接或 `PreparedStatement` 绕过现有持久化框架。数据库元数据探测、迁移工具和隔离测试基础设施可按职责使用 JDBC，但不能扩散为业务数据访问实现。
- 持久化实现类沿用业务接口名加 `Impl` 的项目命名方式，不添加 `Mybatis` / `MyBatis` 等框架前缀。跨数据库实现优先使用 MyBatis-Plus、通用 SQL 和通用函数；遇到差异先评估通用表达式或调整实现，确有必要时才在基础设施层隔离方言，不把数据库专有能力作为默认方案。通用 SQL 不代表数据库故障时仍可写入：关键改密及待办提交必须维持事务一致性，数据库不可用时失败关闭；吞吐与高可用需通过有界事务、索引、容量验证及数据库高可用方案分别解决，不能用分布式锁替代持久化原子性。
- 普通业务事务优先使用 Spring `@Transactional`，由既有事务管理器处理提交与回滚。需要多个独立事务时，通过独立 Spring Bean 的方法代理表达边界，避免同类自调用失效；Redis 操作、外部调用及等待不得被无意包入长数据库事务。仅在注解不能合理表达边界时使用编程式事务，并说明具体原因。
- 多实例协调按职责选择 Redis 的原子登记、状态转换、冷却标记、队列或锁，不把分布式锁当作唯一手段。临时登记须有 TTL、持有者校验及丢失后的可靠恢复依据；Redis 故障不得静默绕过协调。登记结果不等于业务提交或撤销已生效，必须明确数据库与 Redis 双写失败及旧执行者迟到的处理方式。
- **MySQL / PostgreSQL 兼容性为新增和修改 SQL 的强制要求。** 优先采用两者共同支持的 SQL、JDBC 参数绑定与显式事务；涉及 Mapper 注解/XML、动态 SQL、DDL、索引、分页、锁及迁移脚本时均适用。不得将 MySQL 的 `BINARY expr`、`CAST(... AS BINARY)`、反引号、`INSERT IGNORE`、`ON DUPLICATE KEY UPDATE` 等直接作为通用 SQL；PostgreSQL 专有语法同样必须隔离。
- **涉及表结构的 SQL 必须同时维护表注释和全部字段注释。** 新建表、增加字段、修改字段语义或重命名时，同步提供准确、简短的中文注释，说明表/字段含义并保留必要单位、编码；完整状态取值、安全约束和操作流程放在配套文档，避免数据库注释过长。不得只写 SQL 文件头注释代替数据库元数据注释。MySQL 使用表/列 `COMMENT`，PostgreSQL 使用 `COMMENT ON TABLE` / `COMMENT ON COLUMN`，两种方言的说明语义保持一致。结构验证同时检查表及所有字段注释完整，不能仅验证字段存在或 SQL 能执行。
- 安全与并发控制优先使用固定主体、可信渠道绑定和版本条件更新；不得假定两种数据库的默认排序规则、大小写、尾随空格、NULL、受影响行数或锁行为一致。涉及精确比较、唯一约束、幂等、乐观锁与恢复渠道校验时，必须明确比较和并发语义，不能仅为消除语法错误而替换函数。
- 确需数据库专有能力时，在基础设施层通过 MyBatis `databaseId` 或明确的方言适配实现，业务应用层不判断数据库产品；MySQL 与 PostgreSQL 的对应实现和增量迁移须随同维护，不再采用 PostgreSQL 部署时临时从 MySQL 结构重建的方式。既有 MySQL 历史脚本不在无关任务中批量改写；触及的能力需说明历史迁移及目标数据库基线。
- 兼容性验证使用隔离的真实 MySQL 与 PostgreSQL，覆盖本次涉及的 SQL、事务、唯一约束、并发更新及回滚行为；不能用 H2、SQL 文本检查或单一数据库测试替代双数据库接受证据。条件不足时明确列出未验证数据库与剩余门槛，不宣称已兼容；不得操作未获授权的远程数据库。
- 在同一请求、同一服务方法或同一授权交互中，必须复用已经读取并校验过的实体、投影或领域 identity；不得为了映射字段再次查询同一业务对象。
- 如必须重新查询以获得最新状态、加锁、切换事务边界或读取不同字段投影，代码中应说明一致性原因；不得以“方便取字段”为由重复调用 Repository。
- 涉及用户、应用、租户、授权和权限等安全敏感对象时，优先由单次可信读取构造不可变快照（例如 `AuthenticatedIdentity`），下游只消费快照。
- 对可单测的重复查询风险，新增或修改测试时使用 Mockito `verify(..., times(1))` 等断言固定预期调用次数。

### Spring Bean 构造器约束

- 标注 `@Component`、`@Service`、`@Controller`、`@Repository` 或 `@Configuration` 的 Spring 托管类型必须只有一个构造器；优先使用唯一的显式构造器或 `@RequiredArgsConstructor`。
- 不得为测试、默认值或兼容性在 Spring Bean 上新增重载构造器，也不得同时使用会生成构造器的 Lombok 注解和手写构造器。测试需要可控时间、随机数、ID 或外部资源时，应把它们建模为显式依赖并通过命名 Bean / `@Qualifier` 注入，单测传入测试替身。
- 确有框架反序列化等例外时，必须在代码和测试中说明原因，并使用框架要求的单一可见构造器策略；不能依赖 Spring 对多个未标注构造器的推断行为。

### 部署配置绑定约束

- 新增或调整部署配置项时，优先使用 `@ConfigurationProperties` 配置类按 YAML 层级集中绑定；嵌套配置段使用静态嵌套配置类表达，默认值定义在字段上。
- 开关、间隔、地址、允许清单等可配置参数必须先落入配置模型；禁止新增散落的 `Environment.getProperty`、`@Scheduled` 属性占位符或按功能复制前缀的读取逻辑。条件装配优先通过配置类中的开关派生（例如集中定义的 `Condition`），确需 `@ConditionalOnProperty` 时只作为过渡并说明迁移边界。
- 配置类继续遵循外部配置适配位置约束，只能落在子域 `infrastructure/config` 或 `bootstrap`；领域和应用层只接收从配置类提取的显式构造参数。
- 新增或改变绑定层级时，补充针对性绑定测试；涉及 Profile 的关键参数应验证真实配置源能绑定到配置模型，不把未绑定 key 留给运行时隐式解析。

### 开关治理

开关按语义分四类，治理机制各不相同；新增开关前先归类，再选择对应机制：

| 类别 | 判据 | 机制 |
| --- | --- | --- |
| 装配期层级门控 | 启动期决定是否装配某个 `spark-iam.*` 能力，运行期不变化 | `@IamFeatureEnabled`（SparkIAM 注解，位于 `com.github.sparkzxl.iam.spring.boot.autoconfigure`）：按「全局 `spark-iam.enabled` → 特性 → `enabledProperty` 子能力」逐层判定 |
| 运行期热开关 | 运维豁免型开关，要求经 Nacos 热重绑后不重启生效 | 端口范式：properties 方法引用（调用期读取，非构造期快照）+ application 端口 + infrastructure 装配适配器；先例为 `SensitiveOperationSwitchPort`（`application/port`）与 `ApolloSensitiveOperationConfiguration`（infrastructure 装配）。此类开关明确排除在装配期门控外 |
| 业务域开关 | `spark.iam.introspection.scope.*`、`spark.iam.data-protection.bulk-task.*` |
| 非布尔条件 | 字符串/枚举条件（如 protocol-plane issuer）、工具内部 flag | 注解模型不覆盖，维持既有条件机制 |

新代码强制规则：

- `spark-iam.*` 装配期门控一律使用 `@IamFeatureEnabled`，禁止新增单层 `@ConditionalOnProperty(prefix = "spark-iam", name = "enabled")`——该形态丢失特性层级，存量单层门控按触达节奏迁移。
- 语义陷阱：`@ConditionalOnProperty` 的 `matchIfMissing` 默认 `false`，missing=禁用；框架 `IamFeatureEnabledRule` 中全局 `spark-iam.enabled` missing=启用，特性层 missing=禁用（`matchIfMissing` 默认 `false`，两侧一致）。三环境 `spark-iam.enabled` 均显式 `true`，全局层差异在现网不触发；迁移时必须核对两层语义，不静默改默认值。
- 运行期热开关不得迁移为装配期门控：`@Conditional` 仅启动期一次求值，会把「Nacos 不重启生效」退化为重启生效；注解管「要不要装配」，端口管「运行期豁免」，二者互补不可互替。

### 图表约束

- 涉及架构图、流程图、时序图、对比图、泳道图或将设计说明可视化的任务，必须使用 `archify` 技能产出交互式 HTML 作为图表权威源，统一放在 `docs/diagrams/process/<功能域>/<英文目录名>/` 下（按功能域归类，一源一目录；目录名用英文、不带日期）（2026-12-13 起 `.drawio` 源文件已废弃，历史版本见 git）。
- 每张图交付时用 archify 导出同名 SVG（auto 双主题）放在 HTML 同目录，供 markdown 引用；不再维护顶层 `.png`/`.svg` 预览。
- 图表内容遵循用户使用的语言，并清晰标识系统边界、模块职责和关键数据/控制流；「现状 + 规划」双层表达：未实现设计用虚线/「规划」标注保留语义，整图规划稿在副标题标注「【规划稿 · 大部分未实现】」。
- 图表与实现的一致性以代码为准；设计稿内容入图须标注来源文档与实现状态。索引见 `docs/diagrams/README.md` 与 `docs/diagrams/process/README.md`，审计与裁决记录见 `docs/diagrams/process/AUDIT-REPORT.md`。
- **所有图表统一放在 `docs/diagrams/process/`**，不再散落到 `docs/architecture/`、`docs/knowledge-base/`、`docs/implementation-plans/` 等子目录；目录索引见 `docs/diagrams/README.md`。

## 细节索引

本文件只保留强制规则；下列文档承载背景、操作细节与长期结论，冲突时以本文件为准。

| 内容 | 位置 |
| --- | --- |
| 技术栈、构建与运行、Profile、配置来源、Dubbo、进程入口、资源处理、代码组织模式 | [engineering-baseline.md](docs/knowledge-base/engineering-baseline.md) |
| OAuth Server DDD 架构基线（模块、子域、路由、会话、认证、依赖方向） | [architecture-baseline.md](docs/knowledge-base/oauth-server-ddd/architecture-baseline.md) |
| DDD 模块与限界上下文、表所有权与依赖约束 | [01-target-module-boundaries.md](docs/knowledge-base/oauth-server-ddd/01-target-module-boundaries.md) |
| 认证交互、Bearer 与 BFF 边界 | [02-authentication-and-bff-boundaries.md](docs/knowledge-base/oauth-server-ddd/02-authentication-and-bff-boundaries.md) |
| Administration 错误码与故障语义 | [06a-administration-error-codes.md](docs/knowledge-base/oauth-server-ddd/06a-administration-error-codes.md) |
| 架构决策记录（ADR） | [oauth-server-ddd/adr/](docs/knowledge-base/oauth-server-ddd/adr/) |
| 数据库脚本、执行清单与校验 | [scripts/sql/](scripts/sql) |
| 尚未完成的上线、迁移、灰度与回滚方案 | [docs/implementation-plans/](docs/implementation-plans/) |
| **发布与部署（发布单、执行清单、门禁与回滚）** | [docs/deploy/](docs/deploy/README.md) |
| 知识库索引 | [docs/knowledge-base/README.md](docs/knowledge-base/README.md) |
