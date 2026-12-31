# AGENTS.md

本文件为 Codex (Codex.ai/code) 在此代码库中工作时提供指导。更多背景与细节见文末「细节索引」。

## 指令优先级与自主执行

执行优先级、自主交付、澄清时机与 Skills 选择的通用口径已在全局执行提示词与顶层 `AGENTS.md` 定义，本文件不再重复。项目补充两点：Skills 的通用示例服从本项目技术基线；验证强度与改动风险匹配——纯说明文档检查内容与链接差异，代码或构建配置改动运行受影响模块的相关检查。

## Java 工作方式

`java-development-guide` 的默认加载、项目基线优先与「不得以『按需』跳过」口径由全局执行提示词与顶层 `AGENTS.md` 定义，本文件不重复。项目特有补充：规范源位于 `../../java-development-guide/`，按当前决策读取相关章节；除该规范外不额外串联通用 Java/Spring、架构、测试或部署技能，用户明确要求或任务确需专项能力时再选择。

## 项目定位与技术基线

这是一个以 **OAuth 2.0/2.1 授权服务器与 OpenID Connect Provider** 为核心、遵循
**领域驱动设计 (DDD)** 架构的 **多模块 Maven 项目**。语言与编译基线为 Java 8，Spring Boot 2.7.18，
当前运行数据库为 MySQL；后续实现必须同时考虑 PostgreSQL 兼容性，新增和修改的数据库能力按下述双数据库约束维护，不能以当前部署为 MySQL 为由引入未经隔离的专有语法。KingbaseES 不自动等同于 PostgreSQL，需单独验证其兼容性。
完整技术栈见[工程与运行基线](docs/knowledge-base/01-engineering-baseline.md#技术栈)。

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
目录内直接启动时为 `$PWD/../security`。**沙箱/受限写环境内启动时必须同时整体重定向
user.home**（`-Duser.home=/private/tmp/spark-iam-home`，先创建目录）：缺它时 Dubbo 元数据缓存
写 `~/.dubbo` 等周期性失败并无限重试刷 WARN 堆栈（曾写满磁盘且 health=200 不暴露）；
启动后对日志做 60 秒增量采样自检。`-Ddubbo.meta.cache.dir` 实测无效，勿用。

**本地联调**：功能开发默认以本地环境契约启动——authorization-server `8701`（local profile）↔ 配套前端 `spark-user-web` `3000`（link 模式）；完整启动命令（密钥目录、沙箱内 `-o package` + `java -jar` 变体、60 秒日志采样自检与健康检查）见 [LOCAL_DEV_ENVIRONMENT.md](LOCAL_DEV_ENVIRONMENT.md)。

构建全量命令、环境 Profile、配置来源、Dubbo 配置、进程入口与资源处理约定见
[构建与运行](docs/knowledge-base/01-engineering-baseline.md#构建与运行)。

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
  `spark-iam.interaction-completion.enabled=true` 才装配）：短 TTL 回执（`interactionId → subject/tenant/clientId`）
  不含业务语义与认证材料，写入失败只告警、不阻断登录主流程；端点、鉴权与 TTL 读取语义以实现代码为准。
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
  `/internal/api/v1/**`（HTTP 管理 SDK 契约面：用户 Bearer + sdk resource/scope，不检查 `userType`，
  租户取身份租户）。
- 禁止新增 `/api/**`、`/passkey/**`、`/authenticators/**` 等未声明前缀。历史遗留的裸前缀
  （`/password-security`、`/user-role-relation`、`/social-provider-secret-audit`、`/openapi/sms`）
  只允许维护，不得复制此形态；迁移它们必须与前端同批发布。`/internal/**` 仅用于服务间入口
  （例如 BFF 到授权服务器的安全审计上报），不得被浏览器或管理面复用；`/internal/api/v1/**` 由
  `IamSdkBearerInterceptor` 独立保护，不得与其他 `/internal/**` 面共用拦截器或认证模型。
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

- 新的用户交互客户端只允许 Authorization Code Flow 并强制 PKCE `S256`；Implicit 与 Password Grant 不得用于
  新客户端或新流程，存量仅作隔离、可审计、可关闭的迁移兼容；Client Credentials 不得表示终端用户身份。
- Access Token、Refresh Token、Authorization Code、Client Secret 与用户凭证不得出现在 URL、响应、文档、示例
  或日志；生产协议流量必须 TLS；OIDC 客户端必须校验 `state`、`nonce`、Issuer、Audience 与签名。
- 兼容能力必须标注规范依据、适用客户端与退出计划，不得以兼容为由降低 OAuth 2.1 基线；自定义扩展必须有命名、
  文档与威胁模型，不得冒充标准语义。
- 完整细则（Redirect URI 精确匹配、Refresh Token 轮换、Scope 交集签发、RFC 规范清单等）见
  [docs/knowledge-base/08-oauth-security-baseline.md](docs/knowledge-base/08-oauth-security-baseline.md)。

### 协议实现约束

- 标准 OAuth/OIDC 端点保持标准 HTTP 状态、Header、参数与错误结构，不得套用 Apollo 通用
  `code/message/result` 包装；业务管理 API 也不得反向复用协议错误模型。
- **SparkIAM 是 IAM 框架属性与协议常量的唯一所有者**：`spark-iam.*` 配置、OAuth/OIDC 参数名、错误码、scope、
  prompt、PKCE 与客户端认证方法必须检索并引用 SparkIAM 定义，不得在本仓复制字面量或另建并行默认值。
- 同一 OAuth/OIDC 路径只有一个权威实现，禁止旁路 Controller、重复 Filter 与绕过 Consent/PKCE/客户端认证的
  快捷入口；Issuer 必须是部署显式配置的稳定外部地址。
- 修改协议行为前标明规范依据、OAuth 角色、威胁模型、兼容影响与回归用例；常量使用细则与完整回归清单见
  [docs/knowledge-base/09-protocol-implementation-constraints.md](docs/knowledge-base/09-protocol-implementation-constraints.md)。

## 模块与分层

### 模块结构

| 模块 | 用途 |
|--------|---------|
| `authorization-server` | 统一业务模块（决策依据 ADR-0007「统一授权服务器模块」）：承载 OAuth 2.0/2.1 授权服务器与 OIDC Provider、认证交互、SSO、MFA、身份联邦运行时，以及用户/组织/权限/应用/身份源/平台管理面；同时包含进程级装配与启动类 `com.github.sparkzxl.oauth.bootstrap.IamServerApplication`。包名 `com.github.sparkzxl.oauth`，可执行 Jar 的 `finalName`/服务名为 `spark-iam-server` |
| `user-web-bff` | 独立 Maven 模块，承载面向 `spark-user-web` 的 BFF 运行时（`__Host-apollo-bff` Cookie/Session、OIDC Client Flow、Bearer 转发），不依赖授权服务器/SSO 内部类型 |
| `security-crypto` | 运行期用途化 AES/HMAC 基础设施技术库及独立本机 cleanup 命令；业务只依赖 api purpose 服务，不向业务暴露 SecretKey，不随应用启动连接清理数据库 |
| `shared-kernel` | 跨模块稳定值对象与常量（`TenantId`/`SubjectId`/`ApplicationId` 及 SMS/MFA/OAuth 常量、`LoginStatus`、`SmsPlatformEnum`、`PhoneNumberUtil` 等）；禁止 Spring Bean、数据库 Entity 或工具类 |
| `data-protection-adapter` | 统一数据保护服务（`spark-data-protection`）的适配模块，包根 `com.github.sparkzxl.oauth.protection`，按 DDD 分层（`application` / `domain` / `infrastructure`）承载受保护字段的加密值存储、投影读取、解密揭示审计与批量保护任务执行；模块边界与验收以数据保护适配专项（029）为准 |
| `integrations` | User Center SDK 聚合模块：`administration-api` 是 Administration **对外进程**公开的协议无关契约（`*AdministrationOperations`/`*Operations` 及其 Command/Query/Result、`PageResult`），不依赖 Spring MVC、Dubbo 或持久化；`administration-client-dubbo`、`administration-client-http` 适配该契约；`administration-spring-boot-starter` 提供 Spring Boot 自动配置。**模块内部**跨领域契约（Facade/Query/Snapshot、`AppTypeEnum` 等）位于 `authorization-server` 的 `administration/shared/contract/`，二者不得混放。已删除的 `oauth-client`、`user-dubbo-client` 不得复活或新增兼容依赖 |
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

实施必须按
领域包收敛计划（实施计划）
分批迁移其登记的待收敛旧目录（administration 与 iam 两侧 2026-10-18 前遗留的 12 个业务包）；
过渡期间不得扩大旧结构，新类必须直接落入目标一级域和 DDD 层。模块和依赖方向的权威说明位于
[docs/knowledge-base/04-oauth-server-ddd-contract.md](docs/knowledge-base/04-oauth-server-ddd-contract.md)（DDD 契约标准版）。修改模块边界、会话或协议流前必须先阅读 04 契约对应章节。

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
→ `SparkOauthContextBinder`（同租户嵌套 no-op、异租户嵌套失败）；该拦截器保护全部 `/admin/**` 子域且不依赖任何
子域实现，按横切边界组件落在 `shared/infrastructure/security`，路径与顺序只在 `bootstrap` 的 `SpringWebConfiguration`
注册（子域内守卫则放该子域的 `infrastructure/security`）。业务层不得再次设置宿主 ThreadLocal，
也不得直接引用 `RequestLocalContextHolder`；该约束由 `RequestContextIsolationTest` 固定。
`CurrentTenantProvider` 是全仓库唯一的租户读取端口；除端口实现、唯一绑定器与登记豁免外，
**任何层**（含 `infrastructure`、`shared-kernel`）都不得直接依赖 `RequestLocalContextHolder`；
触碰白名单以字节码级固化在 `RequestContextIsolationTest#SANCTIONED_REQUEST_CONTEXT_ADAPTORS`
（清单与豁免理由以该测试为准）；新增条目必须写明理由并优先改为注入端口，白名单只减不增。
值对象（如 `LoginStatus`）的租户归属由调用方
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

实现机制见 [多租户实现机制](docs/knowledge-base/01-engineering-baseline.md#多租户实现机制)。

### 数据库查询约束

- 业务持久化统一使用 MyBatis-Plus 体系（Mapper/既有 Service），禁止业务代码直用 `JdbcTemplate` 或手写 JDBC；
  专用 SQL 按 `databaseId` 隔离方言。
- **MySQL / PostgreSQL 双数据库兼容为强制要求**：优先两者共同支持的 SQL；`BINARY`、`INSERT IGNORE`、
  `ON DUPLICATE KEY UPDATE` 等专有语法禁止直接作通用 SQL，确需专有能力时在基础设施层隔离；涉及表结构的
  SQL 必须同步维护表与全部字段中文注释。
- 事务优先 Spring `@Transactional`，Redis 与外部调用不得被无意包入长事务；兼容性验证必须提供隔离真实双库
  证据，不能用 H2 或单库替代。
- 细则归纳为 5 组（多实例协调、注释方言一致性、快照读取、重复查询约束、Mockito 次数断言等），见
  [docs/knowledge-base/10-database-query-constraints.md](docs/knowledge-base/10-database-query-constraints.md)。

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
| 运行期热开关 | 运维豁免型开关，要求经 Nacos 热重绑后不重启生效 | 端口范式：properties 方法引用（调用期读取，非构造期快照）+ application 端口 + infrastructure 装配适配器；先例为 `SensitiveOperationSwitchPort`（`application/port`）与 `SparkSensitiveOperationConfiguration`（infrastructure 装配）。此类开关明确排除在装配期门控外 |
| 业务域开关 | `spark.iam.introspection.scope.*`、`spark.iam.data-protection.bulk-task.*` | `@ConfigurationProperties` 绑定 + 配置类派生条件（遵循部署配置绑定约束），不做装配期注解门控 |
| 非布尔条件 | 字符串/枚举条件（如 protocol-plane issuer）、工具内部 flag | 注解模型不覆盖，维持既有条件机制 |

新代码强制规则：

- `spark-iam.*` 装配期门控一律使用 `@IamFeatureEnabled`，禁止新增单层 `@ConditionalOnProperty(prefix = "spark-iam", name = "enabled")`——该形态丢失特性层级，存量单层门控按触达节奏迁移。
- 语义陷阱：`@ConditionalOnProperty` 的 `matchIfMissing` 默认 `false`，missing=禁用；框架 `IamFeatureEnabledRule` 中全局 `spark-iam.enabled` missing=启用，特性层 missing=禁用（`matchIfMissing` 默认 `false`，两侧一致）。三环境 `spark-iam.enabled` 均显式 `true`，全局层差异在现网不触发；迁移时必须核对两层语义，不静默改默认值。
- 运行期热开关不得迁移为装配期门控：`@Conditional` 仅启动期一次求值，会把「Nacos 不重启生效」退化为重启生效；注解管「要不要装配」，端口管「运行期豁免」，二者互补不可互替。

### 图表约束

- 图表任务必须使用 `archify` 技能；完整约束（统一落点、SVG 导出、「现状 + 规划」双层表达、与代码一致性口径）见顶层
  [AGENTS.md「图表约束」](../../AGENTS.md)。仓库侧流程图副本见 `docs/knowledge-base/images/`，不再散落到本仓其他子目录。

## 细节索引

本文件只保留强制规则；下列文档承载背景、操作细节与长期结论，冲突时以本文件为准。

| 内容 | 位置 |
| --- | --- |
| 技术栈、构建与运行、Profile、配置来源、Dubbo、进程入口、资源处理、代码组织模式 | [engineering-baseline.md](docs/knowledge-base/01-engineering-baseline.md) |
| OAuth Server DDD 契约（标准归纳） | [oauth-server-ddd-contract.md](docs/knowledge-base/04-oauth-server-ddd-contract.md) |
| OAuth 2.1 安全基线、协议实现约束、数据库查询约束（完整细则；本文件为摘要红线） | [oauth-security-baseline.md](docs/knowledge-base/08-oauth-security-baseline.md)、[protocol-implementation-constraints.md](docs/knowledge-base/09-protocol-implementation-constraints.md)、[database-query-constraints.md](docs/knowledge-base/10-database-query-constraints.md) |
| 数据库脚本、执行清单与校验 | [scripts/sql/](scripts/sql) |
