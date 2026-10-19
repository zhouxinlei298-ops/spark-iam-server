# DDD 领域、契约与边界治理实施计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

日期：2026-10-18  
状态（2026-10-19）：**Phase 0–7 本地实施与验证记录保留，相关结构已进入当前 HEAD；具体发布、部署和目标环境验收未在本轮核实**。历史各轮“未提交”仅指当轮，不是当前 Git 状态。  
范围：`authorization-server` 内的 `administration` 与 `iam` Java 包结构、类归属、跨领域协作契约、`integrations/administration-api` 对外契约收敛，以及架构守卫  
不含范围：存量对外 HTTP 路由重命名、数据库表结构调整、前端路径调整、Nacos 配置 key 调整。删除确认废弃的 Administration API 方法和路由不属于“路由重命名”，属于本计划 Phase 7 的死契约清理。

## 1. 背景与决策

当前 `administration` 和 `iam` 的二级目录承载了过多业务子域。`organization`、`access`、`identity`、`sociallogin` 都围绕用户与租户主体衍生的管理能力展开；`application` 的核心是 OAuth Client、Scope、Token 策略等授权服务器治理能力。继续按旧目录理解边界，会让使用方误以为存在多个可独立演进的业务上下文。

本次确认收敛为更粗粒度的一级业务边界：

```text
administration/
  principal/
  oauth/
  authentication/
  platform/
  shared/

iam/
  authorization/
  telemetry/
  shared/
```

本次调整遵循以下约定：

1. 一级目录只表达业务边界。
2. 一级领域下的二级目录只表达 DDD 分层：`interfaces`、`application`、`domain`、`infrastructure`。
3. 三级及以后只允许技术性或能力性分组，例如 `model`、`service`、`port`、`repository`、`entity`、`mapper`、`config`、`flow`、`oss`、`security`。
4. 不再新增 `oauth.client`、`principal.organization`、`iam.authorization.protocol` 这类嵌套业务领域包。
5. 类名、表名、路由、DTO 字段、数据库结构和对外 SDK 在服务端机械迁移阶段保持不变，用命名表达历史语义和业务归属。
6. 迁移不能只改包名；已有跨领域 Entity、Mapper、Repository 依赖必须转为 Snapshot、Query、Command、Port 或应用服务编排。
7. 既有分层债务只允许收敛，不允许扩大。每个迁移批次后，架构守卫基线只能下调或保持不变。
8. `administration-api` 的收敛是独立的破坏性契约变更，安排在服务端包结构机械收敛之后的 Phase 7；不得把 SDK 重包、删除契约和服务端搬包混入同一个提交。

本文档中的包结构决策会取代旧架构文档中“`iam` 内继续按 `protocol`、`interaction`、`authentication`、`federation` 细分”的口径。后续第一批实施代码时，必须同步更新 `AGENTS.md`、OAuth DDD 架构基线和相关 ArchUnit 测试，避免文档、守卫和代码表达三个不同边界。

## 2. 当前基线

以下数据来自 2026-10-18 对 `authorization-server/src/main/java` 的静态 import 扫描，只作为迁移规模参考，不替代编译和测试结果。

### 2.1 当前文件规模

| 当前域 | Java 文件数 | 目标归属 |
| --- | ---: | --- |
| `administration.platform` | 662 | `administration.platform` |
| `administration.application` | 192 | `administration.oauth`，部分归 `administration.authentication` |
| `administration.organization` | 172 | `administration.principal` |
| `administration.shared` | 149 | `administration.shared` |
| `administration.identity` | 142 | `administration.principal` |
| `administration.access` | 117 | `administration.principal` |
| `administration.sociallogin` | 55 | `administration.principal` |
| `administration.protection` | 34 | `administration.platform` |
| `administration.authentication` | 1 | `administration.authentication` |
| `iam.authentication` | 125 | `iam.authorization` |
| `iam.protocol` | 65 | `iam.authorization` |
| `iam.interaction` | 46 | `iam.authorization` |
| `iam.federation` | 30 | `iam.authorization` |
| `iam.audit` | 24 | `iam.telemetry` |
| `iam.observability` | 19 | `iam.telemetry` |
| `iam.shared` | 2 | `iam.shared` |

### 2.2 跨目标域与分层债务

按目标一级域模拟语义归属后：

| 检查项 | 数量 | 说明 |
| --- | ---: | --- |
| 跨目标域 import | 241 个 import / 86 个类 | 包含跨域应用服务、契约、实体、Mapper、Repository 引用 |
| 跨目标域持久化依赖 | 130 个 import / 68 个被引用类型 | 指跨域引用 `Entity`、`Mapper`、`Repository` 或 `domain.repository` |
| 分层反向依赖 | 491 个 import / 332 个类 | 包含 `domain -> application/infrastructure/interfaces`、`application -> infrastructure`、`interfaces -> infrastructure` |
| IAM runtime -> administration 持久化基线 | 21 个引用 / 9 个类 | 已由 `StageOneArchitectureGuardTest` 固定，只允许减少 |

这些不是全部要在一个批次里修复的阻塞项，而是迁移时的边界治理清单。机械搬包不解决这些依赖；如果原样平移，旧耦合会被新包结构隐藏。

### 2.3 Administration API 当前基线

`integrations/administration-api` 目前有 111 个 Java 契约类型：16 个 `*AdministrationOperations`、95 个 Command / Query / Result / 树结构等模型，接口方法约 88 个。旧包仍然按旧管理子域和 `user-dubbo-client` 形态划分：

| 当前包 | 类型数 | 主要问题 |
| --- | ---: | --- |
| `api.access` | 12 | 角色、菜单、授权契约混在旧 access 包 |
| `api.enterprise` | 28 | 企业、资质、CA、主体和企业用户注册混放 |
| `api.identity` | 21 | 用户、密码、RBAC 复合模型混放，并反向依赖 access、enterprise、organization |
| `api.organization` | 18 | 组织、岗位、组织组混放，并依赖 identity 用户结果 |
| `api.platform` | 6 | 字典和区域契约 |
| `api.protection` | 9 | 数据保护契约独立于 platform |
| `api.shared` | 17 | 分页、调用上下文、错误码和异常 |

静态 import 显示的跨包耦合：

```text
identity     -> access、enterprise、organization
organization -> identity
enterprise   -> identity
```

当前已知新 SDK 消费方 `apollo-iam-server` 只使用以下核心方法：

| 契约 | 已使用方法 |
| --- | --- |
| `UserAdministrationOperations` | `pageUsers`、`getUserById`、`saveUser`、`updateUser`、`deleteUserById` |
| `OrganizationAdministrationOperations` | `pageOrganizations`、`getOrganizationById`、`saveOrganization`、`updateOrganization`、`deleteOrganizationById` |
| `RoleAdministrationOperations` | `pageRoles`、`getRoleById`、`saveRole`、`updateRole`、`deleteRoleById` |

`apollo-auth` 当前仍依赖旧 `apollo-user-center/user-dubbo-client`，没有接入新 `administration-api`。因此删除新 SDK 中的死方法不直接影响 `apollo-auth` 源码；旧系统契约退役需要另列 `apollo-user-center` / `apollo-auth` 迁移方案。

## 3. 目标包结构与规则

### 3.1 Administration

```text
org.apollo.oauth.administration/
  principal/
    interfaces/
    application/
    domain/
    infrastructure/
  oauth/
    interfaces/
    application/
    domain/
    infrastructure/
  authentication/
    interfaces/
    application/
    domain/
    infrastructure/
  platform/
    interfaces/
    application/
    domain/
    infrastructure/
  shared/
    interfaces/
    application/
    domain/
    infrastructure/
```

`principal` 承载与用户、组织、租户主体和访问控制直接相关的管理面能力；`oauth` 承载 OAuth Client、Application 主数据、Scope、Token 策略和协议配置治理；`authentication` 承载登录策略、认证 Flow、MFA 配置、客户端认证尝试控制和 SSO 配置；`platform` 承载平台辅助能力；`shared` 只承载跨域技术支撑和稳定跨域契约。

### 3.2 IAM

```text
org.apollo.oauth.iam/
  authorization/
    interfaces/
    application/
    domain/
    infrastructure/
  telemetry/
    interfaces/
    application/
    domain/
    infrastructure/
  shared/
    interfaces/
    application/
    domain/
    infrastructure/
```

`authorization` 承载 OAuth/OIDC 协议运行、授权交互、登录运行时、Consent、MFA 运行时、Federation Runtime、SSO、签名密钥等授权面能力；`telemetry` 承载授权运行时审计和可观测能力；`shared` 只保留 IAM 内部横切支撑。

### 3.3 包命名约束

| 规则 | 要求 |
| --- | --- |
| 一级业务域 | 只允许本文定义的粗粒度域 |
| 二级 DDD 层 | 只使用 `interfaces`、`application`、`domain`、`infrastructure` |
| 禁止嵌套业务域 | 禁止 `oauth.client`、`principal.organization`、`principal.access`、`iam.authorization.protocol` 这类包 |
| 技术能力包 | `flow`、`oss`、`security`、`password`、`social` 等可作为分层下的技术或能力分组保留 |
| 历史语义 | 通过类名、Entity 名、表名、路由和配置名保留，例如 `OrganizationService`、`UserRoleRelation`、`ApplicationClient` |
| 兼容包 | 不新增 deprecated 兼容包，不通过旧包 re-export 新类型 |

## 4. 一级域语义与映射

### 4.1 `administration.principal`

合并：

```text
administration.identity          -> administration.principal
administration.organization      -> administration.principal
administration.access            -> administration.principal
administration.sociallogin       -> administration.principal
```

职责：

1. 用户、账号状态、用户资料、用户凭证资料、用户设置。
2. 租户、企业、组织、组织组、岗位、站点、工作空间。
3. 角色、角色组、菜单、资源、RBAC/ABAC 管理面。
4. 社交账号绑定和社交身份源配置。
5. 用户、组织成员、角色关系的 Snapshot / Query 对外投影。
6. 租户主数据和租户初始化编排。

注意：租户初始化会触发应用和认证配置初始化，但初始化流程的所有权放在 `principal`。`principal` 只调用 `oauth` 和 `authentication` 的应用服务或 Port，不直接写入它们的表。

### 4.2 `administration.oauth`

主要迁移：

```text
administration.application      -> administration.oauth
platform 中 OAuth 支撑配置      -> administration.oauth
iam.authentication 中应用验证策略 -> administration.oauth
```

职责：

1. Application、Application Client、Client Secret、Redirect URI、Post Logout URI。
2. OAuth Scope、Client Scope、Scope Claim Mapper。
3. Grant Type、Endpoint、Protocol Profile、Token Policy、Security Policy。
4. API Resource 和应用资源绑定。
5. Client Config Drift 检测。
6. 向 IAM runtime 提供稳定的 `RegisteredClientSnapshot`、Token 策略快照、Scope 策略快照、Claim 映射快照。

`/admin/application/**` 是外部 HTTP 契约，本轮不改为 `/admin/oauth/**`。Java 包叫 `oauth` 不等于要改变管理端 URL。

### 4.3 `administration.authentication`

主要迁移：

```text
已有 administration.authentication              -> 保留
application 中 MfaTrustedDevice*               -> authentication
application 中 ClientAuthAttempt*              -> authentication
platform 中 TenantLoginPolicy*                 -> authentication
platform 中 TenantSsoPolicy*                   -> authentication
platform 中 TenantFlowSelection*               -> authentication
platform 中 Passkey RP 配置管理面              -> authentication
iam.authentication 中 ApplicationVerificationPolicy 管理面 -> oauth
```

职责：

1. 租户登录策略、注册策略、认证页策略。
2. Authentication Flow、Flow Selection、Flow Binding。
3. SSO 会话策略和租户 SSO 配置。
4. Passkey / WebAuthn 依赖方配置。
5. MFA 可信设备配置。
6. 客户端认证尝试与凭证尝试保护。

`ApplicationVerificationPolicy` 的管理入口属于应用 OAuth 安全策略，因此归 `administration.oauth`。IAM runtime 只消费该策略的运行时 Snapshot。

### 4.4 `administration.platform`

合并：

```text
administration.platform     -> 保留
administration.protection   -> administration.platform
```

职责：

1. 文件、OSS、数据源。
2. 字典、参数、区域、模板。
3. 工单、消息通知、SMS、邮件。
4. 登录日志、管理日志和平台辅助数据。
5. 数据保护、脱敏、加密字段注册与批量处理。

OAuth 配置、登录认证配置迁出后，`platform` 不再承担 OAuth 或认证策略所有权。它只能通过 Port 或事件与其他业务域协作。

### 4.5 `administration.shared`

职责：

1. 跨域稳定值对象和枚举。
2. 请求上下文、当前用户、当前租户、当前主体等横切 Port。
3. 多个业务域稳定复用的跨域 Contract。
4. 横切安全组件、缓存支撑、公共常量。

禁止放入：

1. 具体业务聚合根或 Entity。
2. Mapper、Repository。
3. 只服务单一领域的 Service。
4. 为了消除编译错误而临时下沉的业务模型。

### 4.6 `iam.authorization`

合并：

```text
iam.protocol          -> iam.authorization
iam.interaction       -> iam.authorization
iam.authentication    -> iam.authorization
iam.federation        -> iam.authorization
```

职责：

1. OAuth 2.1 / OIDC 协议端点。
2. Discovery、JWKS、Authorize、Token、UserInfo、Introspection、Revocation。
3. Authorization Code、Refresh Token、Consent、OIDC Logout。
4. 登录运行时、MFA 运行时、Federation Runtime、SSO Runtime。
5. 授权服务器签名密钥。

该域可以消费 Administration 的稳定 Snapshot / Query，但不能直接读取 Administration 的 Entity、Mapper 或 Repository。

### 4.7 `iam.telemetry`

合并：

```text
iam.audit          -> iam.telemetry
iam.observability  -> iam.telemetry
```

职责：

1. 授权面审计事件。
2. 协议运行日志、指标、追踪支撑。
3. 面向授权运行时的可观测读模型。

`iam.telemetry` 不承担管理面业务写入，不反向编排 `administration`。

## 5. 跨领域协作规则

### 5.1 基本原则

| 场景 | 允许 | 禁止 |
| --- | --- | --- |
| 对象引用 | 引用 `TenantId`、`UserId`、`ApplicationId` 等标识或值对象 | 直接持有对方聚合根或 Entity |
| 读取 | 通过 Snapshot、Query、DTO 获取裁剪后的投影 | 直接调用对方 Mapper / Repository / Entity |
| 写入 | 调用对方应用服务或 Port | 直接 `saveBatch` 对方表 |
| 状态传播 | 领域事件、集成事件、进程内事件 | 一个域绕过对方不变量修改对方数据 |
| 多域流程 | 应用服务编排、Process Manager、Saga | 一个应用服务直接操作多个域 Repository |
| 遗留模型适配 | ACL / Adapter 在边界处翻译 | 把旧 Entity 泄漏到消费方 |
| 聚合查询 | 独立读模型或 CQRS 查询适配器 | 把查询写成跨域 God Repository |

### 5.2 Port 放置规则

Port 不能成为 shared 的默认垃圾桶。按以下顺序判断：

1. **进程横切上下文 Port 放 shared。**  
   例如 `CurrentTenantProvider`、`CurrentSubjectProvider`、`AuthenticatedUserContext`、`RequestContextScope`。它们不表达某个业务域所有权，表达请求上下文契约。

2. **多个领域稳定复用的跨域契约放 shared contract。**  
   例如 OAuth Client Snapshot、Application Token Policy Snapshot、Scope Consent Policy Snapshot。此时必须在 Javadoc 中写清楚 owner、consumer 和一致性边界。

3. **单一消费方的业务 Port 放消费方。**  
   例如 oauth 需要读 principal 的用户状态，定义 `oauth/application/port/UserSummarySnapshotPort`；由 principal 侧 adapter 或进程装配实现。

4. **业务所有权明确的 Port 不下沉 shared。**  
   `ApplicationProvisioningPort` 属于 oauth 能力，`AuthenticationFlowProvisioningPort` 属于 authentication 能力，`ProtectedEntityRegistryPort` 属于 platform/protection 能力。

5. **实现类放提供方 infrastructure 或独立进程装配。**  
   接口表达消费方需要的语义，实现侧拥有持久化和规则解释。

### 5.3 稳定契约要求

跨域 Snapshot 和 Command 必须满足：

1. 只包含消费方需要的字段，不暴露完整 Entity。
2. 使用不可变对象或明确只读语义。
3. 不携带 MyBatis、Spring MVC、Spring Data 注解。
4. 不携带可变集合引用。
5. 时间、ID、租户、主体等字段使用明确类型或明确命名。
6. 缺失语义显式定义：返回 `Optional`、空集合、可空原值还是 fail-closed 异常。
7. 安全敏感字段默认不返回；确需返回时说明脱敏和审计要求。

## 6. 已识别的边界破坏点与处理方案

### 6.1 租户初始化链路

涉及类：

| 类 | 当前问题 |
| --- | --- |
| `TenantInfoServiceImpl` | 租户创建时编排认证 Flow 和租户初始化计划 |
| `TenantBootstrapPlanApplier` | 在 platform 侧直接保存角色、组织、用户、应用、模板等数据 |
| `TenantBootstrapPlanLoader` | 加载跨域初始化模型 |
| `TenantBootstrapPlanService` | 校验和组织跨域初始化数据 |
| `TenantAuthenticationFlowProvisioner` | authentication 侧直接依赖 oauth Entity 和 platform Entity / Repository |

问题：

1. `platform` 变成事实上的租户初始化总控。
2. `authentication` 直接依赖 `Application`、`ApplicationClient`、`ApplicationClientFlowBindingRepository` 和 `TenantFlowSelectionRepository`。
3. 租户初始化计划把多个域的 Entity 聚合在一个模型里。

处理：

1. 租户初始化编排归 `principal`，命名为 `TenantBootstrapApplicationService` 或等价应用服务。
2. `oauth` 提供 `ApplicationProvisioningPort` 或应用服务命令，例如 `ProvisionTenantApplicationsCommand`。
3. `authentication` 提供 `AuthenticationFlowProvisioningPort`，输入改为 `TenantFlowInitializationCommand`、`ClientFlowBindingSpecification`，不再接收 oauth Entity。
4. `platform` 提供 `PlatformTemplateProvisioningPort`，只负责模板类数据。
5. `TenantBootstrapPlan` 拆成各域能理解的 Command / Snapshot，不聚合其他域 Entity。
6. 事务边界先沿用单体服务内现有事务要求；引入跨进程后必须重新评估 Saga 和补偿。

### 6.2 OAuth 读取 principal 用户与菜单资源

涉及类：

| 类 | 当前问题 |
| --- | --- |
| `ApplicationResourceServiceImpl` | oauth 直接读取 `MenuRepository` 和 `Menu` |
| `ApplicationResourceRepositoryImpl` | oauth 直接读取 access 侧资源模型 |
| `ApplicationScopeUserServiceImpl` | oauth 直接读取 `UserRepository` 和 `User` |
| `WorkspaceServiceImpl` | organization 侧直接读取 oauth、platform、sociallogin 等多域持久化模型 |

处理：

1. principal 提供 `MenuResourceSnapshotPort`，返回菜单树、资源 ID 和资源元数据的只读投影。
2. principal 提供 `UserSummarySnapshotPort` 或 `UserAccessPolicyPort`，oauth 只判断授权所需状态。
3. oauth 只保存 `ApplicationId`、`MenuId`、`ResourceId`、`UserId` 等关联标识。
4. `WorkspaceServiceImpl` 拆分为租户工作空间写模型和独立 overview 查询模型；跨域展示数据由 CQRS 查询适配器组装。

### 6.3 用户角色关联 God Repository

涉及类：

| 类 | 当前问题 |
| --- | --- |
| `UserRoleRelationRepository` | 通配符 import 六个旧域的 Entity，暴露企业、角色、岗位、用户、平台、社交用户等查询 |
| `UserRoleRelationMapper` | 与 Repository 对应的 SQL 也跨多张表和多域模型 |

处理：

1. `UserRoleRelationRepository` 只保留 `user_role_relation` 本表或聚合自身相关的读写。
2. 新建 `UserRoleDirectory`、`OrganizationMembershipQuery`、`EnterpriseProfileQuery` 等语义化查询接口。
3. 每个查询返回 Snapshot，不返回跨域 Entity。
4. 禁止新增通配符 import。
5. 已有调用方按业务语义逐步迁移，不做一次性大爆炸重写。

### 6.4 数据保护反向认识业务实体

涉及类：

| 类 | 当前问题 |
| --- | --- |
| `BusinessProtectedEntityRegistryImpl` | protection 侧直接识别 `SocialUser` 等业务 Entity |
| `ProtectedFieldBulkBusinessGateway` | protection 侧直接依赖业务 Mapper 和业务表 |

处理：

1. platform/protection 定义统一的 `ProtectedEntityDescriptor`、`ProtectedFieldRegistryPort`、`ProtectedFieldBulkPort`。
2. principal 侧注册 `User`、`SocialUser` 等实体的受保护字段描述。
3. protection 只理解实体标识、字段名、加密用途、批量读写契约。
4. protection 不再 import 具体业务 Entity 和业务 Mapper。

### 6.5 IAM runtime 直读 Administration 持久化

已知消费类由 `StageOneArchitectureGuardTest` 固定：

| 类 | 说明 |
| --- | --- |
| `V2FlowSelectionResolver` | 读取 Administration Flow Selection 持久化 |
| `PasswordGrantProductionConfiguration` | 读取认证 Flow 配置持久化 |
| `ApolloSocialPrincipalResolver` | 读取社交身份配置持久化 |
| `AuthorizationInteractionServiceImpl` | 读取 OAuth Scope 持久化 |
| `ApolloApplicationTokenPolicyResolver` | 读取应用 Token 策略持久化 |
| `ApolloClaimMapperConfigProvider` | 读取 Scope Claim Mapper 持久化 |
| `ApolloDiscoveryScopeProvider` | 读取 Scope 配置持久化 |
| `ApolloScopeConsentPolicy` | 读取 Scope / Client Scope 持久化 |
| `ApolloSsoSessionPolicyResolver` | 读取 SSO 策略持久化 |

处理：

1. 保持当前 21 个引用、9 个消费类的 baseline。
2. 每处理一个场景，改为一类稳定 Snapshot / Query，并同步下调 baseline。
3. 合并 `iam.authorization` 时不得删除守卫或放宽 pattern。
4. IAM runtime 只消费语义化快照，例如 `RegisteredClientSnapshot`、`TenantFlowSelectionSnapshot`、`ScopePolicySnapshot`、`ClaimMapperSnapshot`、`SsoSessionPolicySnapshot`。

### 6.6 历史分层反向依赖

当前存在大量历史问题：

1. `application -> infrastructure`，尤其是 platform、principal 旧域。
2. `domain -> application`、`domain -> infrastructure`。
3. `interfaces -> infrastructure`。
4. Controller、DTO、Converter、Repository 实现和 Spring 配置的落位不完全统一。

处理原则：

1. 机械搬包批次不扩大反向依赖。
2. 编译报错时优先调整 import、接口和参数模型，不允许用通配符 import 或把类移入 shared 绕过。
3. 对已有债务建立 ArchUnit baseline，逐批下调。
4. 新增和修改类必须满足标准依赖方向：`interfaces -> application -> domain`，`infrastructure` 实现 domain/application 定义的接口。

## 7. 分批实施计划

### Phase 0：冻结基线并更新架构口径

目标：让文档、守卫和当前代码形成可比较基线。

任务：

1. 更新 `AGENTS.md` 中 `administration` 与 `iam` 的目标包结构和禁止规则。
2. 更新 OAuth DDD 架构基线中的子域拆分图、依赖方向和跨域契约规则。
3. 保留 `StageOneArchitectureGuardTest` 现有 21 个 IAM -> Administration 持久化引用基线。
4. 记录当前分层债务和跨域持久化债务。
5. 确认当前 Controller 路由、Dubbo 接口、SDK 契约和表结构没有变化。

验收：

1. `mvn -pl authorization-server -am clean package` 通过。
2. 架构守卫测试全部通过。
3. 文档和守卫明确旧二级业务域将被收敛。

### Phase 1：机械收敛 `iam`

迁移：

```text
iam.protocol        -> iam.authorization
iam.interaction     -> iam.authorization
iam.authentication  -> iam.authorization
iam.federation      -> iam.authorization
iam.audit           -> iam.telemetry
iam.observability   -> iam.telemetry
iam.shared          -> 保留 iam.shared
```

任务：

1. 更新 package 声明、import、测试包和资源引用。
2. 消除受影响文件中的 wildcard import。
3. 更新架构守卫中的旧包 pattern 和 baseline。
4. 保持类名、路由、Dubbo 接口、表名、Redis key、配置 key 不变。
5. 不改变任何运行时逻辑。

验收：

1. 不存在 `iam.protocol`、`iam.interaction`、`iam.authentication`、`iam.federation` 主源码包。
2. `iam.authorization` 二级只有 DDD 层。
3. `iam.telemetry` 二级只有 DDD 层。
4. `StageOneArchitectureGuardTest` 的 21 个引用基线不增加。
5. `administration -> iam.protocol/interaction` 继续保持 0。
6. `authorization-server` 全量构建通过。

### Phase 2：`administration.application` 重命名为 `administration.oauth`

迁移：

```text
administration.application -> administration.oauth
```

任务：

1. 消除旧目录中的 `application/application` 重复层级。
2. 迁移后二级目录只保留 `interfaces`、`application`、`domain`、`infrastructure`。
3. 保持 `/admin/application/**`、`/admin/application/verification-policy/**` 等路由不变。
4. 保持 `sys_application*`、OAuth Client、Scope、Token Policy 等表结构不变。
5. 保持 `administration-api` 对外 SDK 契约不变。
6. 更新 Mapper 扫描、TypeAlias、资源引用、Spring 装配和测试引用。

验收：

1. 不存在 `administration.application` 主源码包。
2. `oauth` 包下不新增嵌套业务域包。
3. Controller 注解中的路径与迁移前一致。
4. 架构测试中旧包 pattern 全部替换为新 pattern。
5. 构建和架构测试通过。

### Phase 3：合并 `principal`

迁移：

```text
administration.identity     -> administration.principal
administration.organization -> administration.principal
administration.access       -> administration.principal
administration.sociallogin  -> administration.principal
```

任务：

1. 按类逐个迁移，优先保留原类名，避免引入兼容类型。
2. 检查同名类、同名 Mapper XML、Spring Bean 名、Dubbo bean 名冲突。
3. 更新包声明、import、MyBatis 引用和测试。
4. 消除受影响的 wildcard import。
5. 不把旧 `organization`、`access` 等保留为三级业务包。

验收：

1. 四个旧一级域在主源码中不存在。
2. `principal` 二级只有 DDD 层。
3. 用户、组织、角色、菜单、社交登录路由不变。
4. Dubbo Operations、HTTP Controller 和 SDK 契约不变。
5. 构建、相关 Controller 契约测试和架构测试通过。

### Phase 4：语义归属修正

本阶段在机械迁移完成后执行，避免一次性改动过多路径。

#### Phase 4A：platform 归属收敛

迁移：

```text
administration.protection -> administration.platform
platform 中 OauthScope* -> administration.oauth
platform 中 ScopeClaimMapper* -> administration.oauth
platform 中 OAuth Token / Scope 支撑模型 -> administration.oauth
platform 中 TenantLoginPolicy* -> administration.authentication
platform 中 TenantSsoPolicy* -> administration.authentication
platform 中 TenantFlowSelection* -> administration.authentication
platform 中 Passkey RP 配置管理面 -> administration.authentication
```

任务：

1. 按表族和聚合所有权迁移，不按“方便编译”迁移。
2. 更新类名不改、表名不改、路由不改。
3. 如果 Mapper XML 使用完整类名，同步更新 XML。
4. 如果配置类使用 `@ConfigurationProperties`，保持前缀和字段不变。
5. 更新架构守卫的跨域 baseline。

#### Phase 4B：认证与应用策略归属修正

迁移：

```text
oauth 中 MfaTrustedDevice* -> administration.authentication
oauth 中 ClientAuthAttempt* -> administration.authentication
iam.authorization 中 ApplicationVerificationPolicy 管理面 -> administration.oauth
```

任务：

1. `MfaTrustedDevice*` 整组迁移，包含 Controller、Service、Repository、Entity、Mapper、DTO 和 Converter。
2. `ClientAuthAttempt*` 整组迁移。
3. OAuth 侧凭证保护逻辑改为消费 `CredentialAttemptProtectionPort`。
4. principal 侧凭证验证适配器也通过该 Port 消费，不直接依赖 authentication 内部服务。
5. `ApplicationVerificationPolicy*` 管理面迁到 oauth；IAM runtime 消费验证策略 Snapshot。

验收：

1. `authentication` 不因迁移新增对 oauth Entity / Mapper / Repository 的依赖。
2. `oauth` 不直接依赖 authentication 的 MFA / Client Attempt 持久化。
3. `iam.authorization` 不承载 `/admin/application/verification-policy` 管理面实现。
4. 对外路由、请求体、响应体不变。
5. 架构测试和受影响模块构建通过。

### Phase 5：跨域边界偿还

本阶段按风险和业务价值分批执行，不要求与机械搬包同批完成。

#### Phase 5.1：租户初始化重构

任务：

1. 将租户初始化编排移到 `principal`。
2. 定义 `ApplicationProvisioningPort`。
3. 定义 `AuthenticationFlowProvisioningPort`。
4. 定义 `PlatformTemplateProvisioningPort`。
5. 将 `TenantBootstrapPlan` 中的跨域 Entity 替换为 Command / Snapshot。
6. 保持新租户初始化结果与当前实现一致。

验收：

1. `principal` 不直接保存 oauth / authentication 表。
2. `authentication` 不接收 `Application` / `ApplicationClient` Entity。
3. `platform` 不再作为租户总编排器。
4. 现有租户初始化测试通过。
5. 新增跨域依赖测试覆盖 Port 调用和失败路径。

#### Phase 5.2：OAuth -> principal 快照化

任务：

1. 新增 `MenuResourceSnapshotPort`。
2. 新增 `UserSummarySnapshotPort` 或 `UserAccessPolicyPort`。
3. 改造 `ApplicationResourceServiceImpl`。
4. 改造 `ApplicationScopeUserServiceImpl`。
5. 删除 oauth 对 principal Entity / Repository 的直接依赖。

验收：

1. `oauth` 无 `principal...entity`、`principal...mapper`、`principal...repository` import。
2. 快照对象不可变且只包含授权所需字段。
3. 缺失用户、菜单或资源时的行为与现有契约一致。
4. 架构测试删除对应豁免或下调 baseline。

#### Phase 5.3：IAM runtime 稳定快照改造

任务：

1. 按 9 个已知消费类逐个或按表族改造。
2. 引入 Flow Selection Snapshot、Login Policy Snapshot、Social Provider Snapshot、Token Policy Snapshot、Scope Policy Snapshot、Claim Mapper Snapshot、SSO Policy Snapshot。
3. 每完成一类，下调 `IAM_ADMINISTRATION_PERSISTENCE_REFERENCE_BASELINE`。
4. 保留失败关闭语义，不因快照缺失产生默认放行。

验收：

1. baseline 最终从 21 降到 0。
2. 不新增任何 IAM -> Administration Entity / Mapper / Repository 引用。
3. OAuth/OIDC 授权、Token、Consent、SSO、Federation 回归通过。
4. 关键策略缺失场景有负向测试。

#### Phase 5.4：Protection 注册机制重构

任务：

1. 定义 `ProtectedEntityDescriptor`。
2. 定义 `ProtectedFieldRegistryPort` 和批量保护字段 Port。
3. principal 注册 `User`、`SocialUser` 等受保护字段。
4. 改造 `BusinessProtectedEntityRegistryImpl` 和 `ProtectedFieldBulkBusinessGateway`。

验收：

1. protection 不 import principal 业务 Entity / Mapper。
2. 新增受保护实体时通过提供方注册，不修改 protection 的业务识别逻辑。
3. 加密、脱敏、批量解密和检索索引测试通过。

#### Phase 5.5：God Repository 拆分

任务：

1. `UserRoleRelationRepository` 只保留本聚合能力。
2. 新增语义化查询接口和 Snapshot。
3. 按调用方迁移企业、岗位、角色、用户查询。
4. 删除跨域 wildcard import。

验收：

1. 不存在一个 Repository 接口暴露六个旧域 Entity。
2. 每个查询接口有明确消费语义和返回投影。
3. 权限上下文、用户列表、组织成员查询回归通过。

### Phase 6：架构守卫固化

新增或完善以下守卫：

| 守卫 | 规则 |
| --- | --- |
| `DomainPackageShapeArchitectureTest` | `administration` 与 `iam` 一级域固定；二级层固定；禁止新增嵌套业务域 |
| `DomainLayerDependencyArchitectureTest` | `interfaces -> application -> domain`；`infrastructure` 只实现内层接口；禁止指定反向依赖 |
| `CrossDomainPersistenceArchitectureTest` | 禁止跨一级域引用 `Entity`、`Mapper`、`Repository`；已有债务进入 baseline |
| `SharedOwnershipArchitectureTest` | shared 不允许业务 Entity、Mapper、Repository 和单领域 Service |
| `RuntimeAdministrationSnapshotArchitectureTest` | IAM runtime 只能消费 Administration Snapshot / Query，不能直读持久化 |
| `ControllerRouteBaselineArchitectureTest` | 迁移前后 HTTP 路由集合一致 |
| `ConfigurationBindingArchitectureTest` | 配置前缀、配置类位置和绑定字段不因包迁移变化 |

守卫要求：

1. 所有 baseline 使用具名常量和注释说明校准日期。
2. 每次还债后同步下调 baseline。
3. 禁止为了通过测试直接放宽 pattern。
4. 新增豁免必须写明类名、原因和移除条件。

### Phase 7：`administration-api` 对外契约收敛

本阶段是独立的破坏性契约变更。Phase 0 到 Phase 6 期间 `administration-api` 保持不变；进入 Phase 7 前必须重新确认消费方和运行期访问证据。

#### 7.1 收敛目标

`administration-api` 不复制服务端 DDD 四层，但必须表达清晰的对外能力和资源边界。新包根使用 `org.apollo.integration.admin.api`，与 `administration-client-dubbo`、`administration-client-http`、starter 的 `org.apollo.integration.admin` 家族保持一致：

```text
org.apollo.integration.admin.api/
  shared/
    error/
    paging/
    invocation/

  principal/
    user/
      UserAdministrationOperations
      command/
      query/
      result/

    organization/
      OrganizationAdministrationOperations
      StationAdministrationOperations
      OrganizationGroupAdministrationOperations
      command/
      query/
      result/

    enterprise/
      EnterpriseAdministrationOperations
      EnterpriseAuthAdministrationOperations
      EnterpriseCaAdministrationOperations
      EnterpriseQualificationAdministrationOperations
      EnterpriseSubjectAdministrationOperations
      command/
      query/
      result/

    access/
      RoleAdministrationOperations
      RoleAuthorityAdministrationOperations
      MenuAdministrationOperations
      command/
      query/
      result/

  platform/
    dictionary/
    area/
    protection/
      command/
      query/
      result/
```

契约规则：

| 规则 | 要求 |
| --- | --- |
| 包边界 | `principal` 承载用户、组织、企业、角色、菜单等主体与访问治理；`platform` 承载字典、区域和数据保护；`shared` 只承载分页、错误、调用上下文 |
| 类型命名 | 写入入参用 `Command`，读取入参用 `Query`，返回用 `Result` 或 `PageResult`；新增类型禁止 `Request`、`Response`、`DTO` |
| 跨资源引用 | 只允许 `UserRef`、`OrganizationRef`、`StationRef`、`RoleRef`、`EnterpriseRef` 等稳定引用模型，不嵌套另一个资源的完整聚合 Result |
| 协议中立 | 不依赖 Spring MVC、Dubbo、Retrofit、RestTemplate、Servlet、MyBatis、数据库 Entity 或内部 Domain Model |
| 兼容策略 | 不新增 deprecated re-export 包；已知消费方迁移完成后直接删除旧 `org.apollo.oauth.administration.api` 包 |
| HTTP 路由 | 除明确删除的死契约外，存量 `/admin/api/v1/**` 路由不变；Java 包迁移不改变 URL |

#### 7.2 第一批删除的继承死契约

以下 5 个方法来自旧 `user-dubbo-client` 契约形态，静态扫描未发现 `apollo-iam-server` 或 Spark 内业务调用方使用，确认废弃。必须按垂直切片删除，不能只删除 SDK 接口方法而保留 HTTP、Dubbo 和 Application Service 实现。

| 废弃方法 | 来源契约 | 删除路由 | 同步删除 |
| --- | --- | --- | --- |
| `organizationUserList` | `OrganizationAdministrationOperations` | `POST /admin/api/v1/organizations:users` | HTTP Controller、Dubbo Impl、HTTP Client、Dubbo Client、`AdministrationPaths.ORGANIZATIONS_USERS`、`OrganizationService.organizationUserList`、`OrganizationServiceImpl.organizationUserList`、对应投影测试 |
| `stationUserList` | `StationAdministrationOperations` | `POST /admin/api/v1/stations:users` | HTTP Controller、Dubbo Impl、HTTP Client、Dubbo Client、`AdministrationPaths.STATIONS_USERS`、`StationService.stationUserList`、`StationServiceImpl.stationUserList` |
| `getUserByPhoneNumberAndOrganizationId` | `UserAdministrationOperations` | `GET /admin/api/v1/users:by-phone-and-organization` | HTTP Controller、Dubbo Impl、HTTP Client、Dubbo Client、`AdministrationPaths.USERS_BY_PHONE_AND_ORG`、`UserService.getByPhoneNumberAndOrganizationId`、`UserServiceImpl.getByPhoneNumberAndOrganizationId` |
| `updateUserCustomData` | `UserAdministrationOperations` | `POST /admin/api/v1/users/{id}:custom-data` | HTTP Controller、Dubbo Impl、HTTP Client、Dubbo Client、`AdministrationPaths.USERS_CUSTOM_DATA`、`UserService.updateCustomData`、`UserServiceImpl.updateCustomData`、对应 Controller 测试 |
| `registerUser` | `UserAdministrationOperations` | `POST /admin/api/v1/users:register` | HTTP Controller、Dubbo Impl、HTTP Client、Dubbo Client、`AdministrationPaths.USERS_REGISTER`、`UserService.registerUser`、`UserServiceImpl.registerUser`、`UserRegistrationCommand`；若无其他使用，一并删除 `UserRegistrationDTO` |

注意：`ApolloSocialPrincipalResolver` 中的私有 `registerUser` 是社交登录运行时本地方法，不是 `UserAdministrationOperations.registerUser` 的调用方，不构成保留 Administration SDK 死方法的依据。

如果未来需要替代能力，必须定义新的聚焦契约：

| 未来场景 | 替代方向 |
| --- | --- |
| 按组织或岗位查成员 | 独立 `OrganizationMemberAdministrationOperations` / `StationMemberAdministrationOperations`，返回成员摘要或 `UserRef`，不返回完整 `UserResult` |
| 手机号和组织精确查人 | 显式 `FindUserByPhoneAndOrganizationQuery`，明确租户上下文、权限、审计、fail-closed 和脱敏规则 |
| 更新用户扩展数据 | `UpdateUserExtendedDataCommand`，只携带用户 ID、扩展数据、版本或预期条件 |
| 租户/组织/用户/权限复合初始化 | 独立 `TenantOnboardingAdministrationOperations`，不再挂在用户 CRUD 契约上 |
| 终端用户自助注册 | 属于 IAM 认证交互面，不进入 Administration 管理契约 |

#### 7.3 模型与接口收敛

1. `identity`、`organization`、`access`、`enterprise` 旧包全部消失，按目标包归入 `principal`。
2. `platform`、`protection` 归入目标 `platform`；`protection` 不再作为与 platform 并列的旧一级契约包。
3. `RBAC*` 复合模型归入 `principal/access`，只引用其他资源的 `Ref`，不引用完整 `OrganizationResult`、`StationResult`、`EnterpriseResult`。
4. `UserRegistrationCommand`、`EnterpriseUserRegisterCommand` 等跨资源复合命令必须删除或改造成独立 onboarding 契约。
5. `UserUpdateCommand` 不再同时承担普通更新和 custom data 更新；扩展属性更新使用独立 Command。
6. 裸 `Long`、`Boolean` 返回值在新增方法中禁止使用；存量方法在重包时必须评估为明确 `*Result`，不能机械改名后保留歧义语义。
7. 同步修正机器翻译风格的 Javadoc，例如“手机号编号”“forgot密码”，方法名和文档必须表达业务语义。

#### 7.4 消费方迁移

`apollo-iam-server` 当前只使用用户、组织、角色的基础 CRUD 方法，是第一批迁移对象：

1. 更新 Maven 依赖到收敛后的 `administration-api` 版本。
2. 将 SDK import 从 `org.apollo.oauth.administration.api.*` 切到 `org.apollo.integration.admin.api.*`。
3. 按目标包更新 `UserSdkConvert`、`OrganizationSdkConvert`、`RoleSdkConvert`。
4. 保持其自身 `UserRepository`、`OrganizationRepository`、`RoleRepository` 领域接口不变。
5. 在 `apollo-iam-server` 仓库单独执行构建和契约测试。

`apollo-auth` 不在本阶段强行迁移。它仍使用旧 `user-dubbo-client.organizationUserList`；该链路属于旧系统退役方案，不得因本计划误判为新 SDK 消费。

#### 7.5 Administration API 守卫

新增或完善以下守卫：

| 守卫 | 规则 |
| --- | --- |
| `AdministrationApiNamingArchitectureTest` | 新契约只允许 `Command`、`Query`、`Result`、`Ref`、`PageResult`；禁止新增 `Request`、`Response`、`DTO` |
| `AdministrationApiPackageShapeArchitectureTest` | 一级包固定为 `principal`、`platform`、`shared`；资源包不得跨包 import 具体聚合 Result |
| `AdministrationApiNoFrameworkArchitectureTest` | 禁止 Spring MVC、Dubbo、Retrofit、RestTemplate、Servlet、MyBatis 类型 |
| `AdministrationApiOperationModelCohesionTest` | Operation 只能引用同资源包模型和 shared / Ref 类型 |
| `AdministrationApiRemovedContractGuardTest` | 禁止恢复 5 个废弃方法和 5 个 HTTP 路径 |
| `AdministrationApiPathParityTest` | HTTP Client 路径常量与服务端 Controller 路由一致 |
| `AdministrationApiRemoteBoundaryGuardTest` | 服务端只有 interfaces 适配器可以依赖 `administration-api`；application、domain、infrastructure 不得依赖 |

#### 7.6 版本与发布策略

当前 `administration-api` 是 `1.0.0-SNAPSHOT`，已知工作区源码消费方 `apollo-iam-server` 未使用 5 个死方法。执行策略如下：

1. Phase 0 冻结当前 SDK 类型、方法、HTTP 路由和 Maven 消费方清单。
2. Phase 1 到 Phase 6 不修改 `administration-api`。
3. Phase 7A 先删除 5 个死方法和完整服务端实现，更新路由基线。
4. Phase 7B 将契约迁入 `org.apollo.integration.admin.api` 新包，并调整客户端和服务端 import。
5. Phase 7C 迁移 `apollo-iam-server`。
6. Phase 7D 删除旧包；不提供兼容 re-export。
7. 如发布过程中发现未纳入工作区的外部消费方，暂停删除，先发布过渡版本：旧方法标记 `@Deprecated(forRemoval = true)`，服务端路由返回 `410 Gone` 或稳定错误码；待消费方迁移后再继续删除。

#### 7.7 Phase 7 验收

1. 不存在 `org.apollo.oauth.administration.api` 旧包。
2. 5 个废弃方法、5 个 HTTP 路由、对应 Application Service 方法、HTTP/Dubbo Client 实现和路径常量全部删除。
3. 新包只包含 `principal`、`platform`、`shared` 一级能力边界。
4. 新增契约不出现 `Request`、`Response`、`DTO` 命名。
5. `apollo-iam-server` 已切换新包并通过自身构建和契约测试。
6. `administration-api`、client、starter、authorization-server 全部构建通过。
7. API 包形状、命名、协议中立、路径一致和已删除契约守卫全部生效。

## 8. 技术迁移注意事项

### 8.1 MyBatis 和持久化

1. 数据库表结构不变。
2. Entity 类名不变；包名可以变。
3. 检查 Mapper 接口包名、XML namespace、resultType、parameterType、typeAlias。
4. 检查 MapperScan、type-aliases-package 和手工 Bean 装配。
5. 检查数据库迁移脚本或初始化脚本中是否有 Java 全限定名。
6. 不因包迁移引入新的数据库 migration。

### 8.2 Spring 装配

1. 根包仍为 `org.apollo.oauth` 时，组件扫描通常不受影响，但仍需验证。
2. 检查显式 `@Bean` 方法返回类型和参数类型。
3. 检查 `@ConditionalOnBean`、`@ConditionalOnMissingBean`、`@Qualifier`。
4. `@Configuration` 和 `@ConfigurationProperties` 仍只能位于 `infrastructure/config` 或 bootstrap 装配层。
5. 配置前缀和 YAML key 不变。

### 8.3 对外契约

第一轮机械迁移和语义搬迁批次不得改变：

| 契约 | 要求 |
| --- | --- |
| HTTP 路由 | `@RequestMapping` 全路径保持不变 |
| 请求/响应 | 字段、类型、错误码、分页结构不变 |
| Dubbo | 接口、方法、Command/Result 不变 |
| SDK | `administration-api` 公共类型不删除、不改名、不改语义 |
| 数据库 | 表、列、索引、初始数据不变 |
| 前端 | 页面路径和 API path 不变 |
| Nacos | key、层级、默认值不变 |

### 8.4 Git 与评审

1. 每个 Phase 或语义表族独立提交，不混合无关业务修改。
2. 提交信息说明迁移来源包、目标包、外部契约不变和测试证据。
3. 大批量移动使用 `git mv`，便于 review 追溯。
4. 评审时重点检查 `git diff --stat` 中的非移动文件，确认只有 import、守卫、装配和测试更新。
5. 每个批次结束重新校准架构 baseline。

## 9. 验证策略

### 9.1 服务端包迁移批次

```bash
mvn -pl authorization-server -am clean package
```

如只修改测试或守卫，至少执行受影响测试：

```bash
mvn -pl authorization-server test -Dtest='StageOneArchitectureGuardTest,PhaseZeroArchitectureBaselineTest,ApiModelPlacementArchitectureTest,SpringConfigurationPlacementTest,CrossCuttingPlacementArchitectureTest,AuthenticationLayeringGuardTest'
```

### 9.2 Administration API 收敛批次

```bash
mvn -pl :administration-api,:administration-client-dubbo,:administration-client-http,:administration-spring-boot-starter,:authorization-server -am clean package
```

必须补充：

1. `AdministrationApi*ArchitectureTest` 全部执行。
2. Controller 路由基线测试全部执行。
3. HTTP Client 与服务端路由一致性测试全部执行。
4. Dubbo Client 契约测试全部执行。
5. 在 `apollo-iam-server` 仓库单独构建并运行 SDK 消费测试。
6. 已删除路由必须由 `AdministrationApiRemovedContractGuardTest` 固定为不允许恢复。

### 9.3 语义重构批次必须补充验证

| 场景 | 验证 |
| --- | --- |
| 租户初始化 | 新租户初始化、幂等初始化、部分失败回滚 |
| OAuth Client | Client 创建、Secret、Flow Binding、Token Policy、Scope 绑定 |
| 应用资源 | 菜单树查询、资源绑定、缺失资源失败路径 |
| 应用授权用户 | 用户授权、用户状态、租户过滤 |
| IAM runtime | Discovery、Authorize、Token、UserInfo、Introspection、Revocation |
| 认证策略 | Flow Selection、MFA、SSO、Passkey、验证策略 |
| 数据保护 | 字段注册、加密、脱敏、批量解密、检索索引 |
| 架构守卫 | 新包形状、分层方向、跨域持久化、shared 所有权 |

### 9.4 完成定义

整个任务完成的条件：

1. 目标包结构落地，旧一级业务域不再存在。
2. `administration` 与 `iam` 二级目录只表达 DDD 层。
3. 所有架构守卫覆盖新结构。
4. `iam.authorization -> administration` 持久化债务降到 0，或形成明确后续跟踪并继续只减不增。
5. 跨一级域 Entity / Mapper / Repository 直接依赖降到 0，或全部进入显式还债 baseline。
6. 文档、AGENTS、守卫和实际包结构一致。
7. 全量构建、受影响模块测试和架构测试通过。
8. `administration-api` 已收敛到 `org.apollo.integration.admin.api`，旧 `org.apollo.oauth.administration.api` 包删除。
9. 5 个继承死契约及其 HTTP、Dubbo、Application Service 链路全部删除，并有守卫禁止恢复。
10. `apollo-iam-server` 已切换到新 SDK 包并通过消费方验证。

## 10. 风险与回滚

| 风险 | 影响 | 缓解 |
| --- | --- | --- |
| Mapper XML 或 TypeAlias 遗漏旧包名 | 运行期启动失败或查询失败 | 迁移前全仓搜索全限定名；启动冒烟和 Mapper 契约测试 |
| Spring 条件装配失效 | Bean 缺失或重复注册 | 检查显式装配和上下文加载测试 |
| 架构测试 pattern 漏更新 | 旧债务漏判或误判 | Phase 0 冻结基线，每批重新统计 |
| 一次移动过多类 | 评审困难、冲突放大 | 按 Phase 和表族拆批，机械迁移与语义重构分离 |
| 同名类冲突 | 编译失败或 bean name 冲突 | 合并前生成同名类清单，保留业务化类名 |
| 外部契约被顺手修改 | 前端、SDK、Dubbo 消费方破坏 | 路由和 SDK 契约基线测试 |
| Administration API 包迁移影响未登记外部消费方 | 外部应用编译或运行失败 | Phase 0 登记 Maven 消费方；检查 HTTP/Dubbo 访问证据；发现外部消费方时先过渡废弃再删除 |
| 只删 SDK 方法但保留服务端死实现 | 边界收敛不彻底，后续被误用 | 按垂直切片删除 API、Controller、Dubbo、HTTP Client、Application Service 和测试 |
| shared 被当兜底包 | 领域耦合隐藏 | Shared Ownership 架构守卫 |
| 迁移掩盖性能或安全行为变化 | 授权流程回退 | 语义重构补充 OAuth/OIDC 与认证负向回归 |

单个服务内的包迁移没有数据库结构变更，回滚以 Git revert 为主。若批次已经发布，应按批次倒序回滚，并在回滚后重新运行架构守卫和启动冒烟。任何运行期 Redis key、Nacos key、表结构调整都不属于本计划，需要另行方案。

## 11. 执行顺序摘要

1. Phase 0：更新文档口径，冻结 Controller、SDK、表结构和架构债务基线。
2. Phase 1：机械收敛 `iam` 为 `authorization`、`telemetry`、`shared`。
3. Phase 2：`administration.application` 重命名为 `administration.oauth`。
4. Phase 3：合并 `principal`。
5. Phase 4A：`protection` 并入 `platform`，OAuth 和认证配置按所有权迁出 platform。
6. Phase 4B：MFA、Client Auth Attempt、Application Verification Policy 完成语义归属修正。
7. Phase 5：逐批偿还租户初始化、OAuth-principal、IAM runtime、Protection、God Repository 的跨域债务。
8. Phase 6：固化包形状、分层、跨域持久化和 shared 所有权守卫。
9. Phase 7：删除 Administration API 死契约，收敛为 `org.apollo.integration.admin.api` 的 `principal` / `platform` / `shared` 结构，迁移消费方并固化 API 守卫。

在 Phase 0 到 Phase 4 完成、且全量构建与架构守卫通过之前，不启动新的功能开发目录扩展。新类必须直接落入本文定义的一级域和 DDD 层。在 Phase 7 启动前，`administration-api` 只允许修 bug，不允许新增方法或模型；Phase 7 完成后，新对外契约只能落入新包。



## 执行记录（2026-10-18）

- Phase 0–4A 已完成包迁移和本地构建验证。
- Phase 4B：`MfaTrustedDevice*`、`ClientAuthAttempt*` 移入 authentication；Application Verification Policy 管理、存储和 Snapshot 查询适配移入 oauth，IAM 继续消费 shared Query/Snapshot。
- OAuth 的客户端认证和凭据认证尝试历史经 authentication 的 `AuthenticationAttemptAuditPort` 写入；principal 凭据验证经 oauth 的 `CredentialAttemptProtectionPort` 获取本次防护上下文。Redis 状态转换与审计失败隔离语义沿用原实现。认证尝试查询通过 `ApplicationTenantQueryPort` 读取应用租户，保留应用不存在和跨租户拒绝语义。
- Phase 5.1 已实施租户初始化边界收敛；Phase 5.2 已实施 OAuth-principal 快照化；Phase 5.3 已完成 IAM 持久化直连清零；Phase 5.4 已完成 Protection 注册机制重构；Phase 5.5、Phase 6 与 Phase 7 的本地源码迁移和构建验证已完成。Phase 7 依据用户确认仅覆盖工作区消费方，不做外部运行期访问验收或发布。

- Phase 4B 验证：Java 8，`mvn -o -pl authorization-server -am package` 全 reactor 成功；authorization-server 1620 tests，0 failures，0 errors，5 skipped。路由和 TableName 注解与迁移前比对一致；administration-api 无改动。

- Phase 5.1：TenantInfo、TenantBootstrap、TenantAdminBootstrap 的 27 个生产/测试文件迁入 principal，XML/FQCN 引用同步更新。租户保存事务、上下文作用域和初始化顺序保持不变。
- 初始化计划经 OAuth `ApplicationProvisioningPort`、authentication `AuthenticationFlowProvisioningPort`、platform `PlatformTemplateProvisioningPort` 执行；模板及字段改为无持久化注解的 ProvisioningCommand，由 platform 适配器创建 Entity 并维护 templateCode/templateId 关联。原 saveBatch 返回值处理保持不变。
- 客户端默认 Flow 绑定持久化从 authentication 提取为 OAuth `ApplicationClientFlowProvisioner`，authentication 不再接收 Application/ApplicationClient Entity；默认五类租户 Flow 选择、grant 解析和 INHERIT_TENANT 行为不变。
- 新增模板适配器属性/关联/写入顺序与失败传播测试、应用初始化失败中止模板调用测试、租户初始化所有权防回流测试。IAM 持久化债务仍为 21 引用/9 消费类，Administration → IAM runtime 仍为 17 引用/14 消费类，未提高基线。
- Phase 5.1 最终验证：Java 8，`mvn -o -pl authorization-server -am package` 七模块 reactor 全部成功；authorization-server 1625 tests，0 failures，0 errors，5 skipped（日志 `/tmp/phase51-verified.log`）。新增所有权及失败路径测试通过。`git diff --check` 通过；按同名类集合对比 HEAD 的路由/TableName 注解无差异；administration-api 无改动。未提交、推送、发布或执行外部环境验收。

- Phase 5.2：新增 OAuth 消费方 `MenuResourceSnapshotPort`、`UserSummarySnapshotPort`，由 principal infrastructure 适配原 Menu/Resource/User 仓储。接口及不可变快照归消费方 oauth，遵循 5.2 Port 放置规则；Javadoc 说明提供方、消费方及同步事务读取边界。
- `ApplicationResourceServiceImpl`、`ApplicationResourceRepositoryImpl`、`ApplicationScopeUserServiceImpl` 不再引用 principal Entity/Repository，6 个直接持久化 import 清零，并以 `OauthPrincipalSnapshotBoundaryTest` 固定零基线。
- 用户快照仅含 id/tenantId/username/name；资源授权关联仅含 id/type。菜单展示快照保留既有 HTTP 资源元数据，经 principal 展示适配器重建原 MenuInfoTree 响应，不改变树构建、资源分类和序列化字段。Lombok Value + Singular 及外层只读列表保证快照与源实体分离。
- 保留原仓储的租户可见性、过滤和排序；缺失菜单/资源仍为空，缺失用户仍拒绝准入或返回不允许登录。新增快照防修改、源实体变更隔离、菜单 JSON 等价、缺失资源/用户、准入名单去重与姓名映射测试。全局 IAM 持久化债务仍为 21 引用/9 消费类，Administration → IAM runtime 为 17 引用/14 消费类。
- Phase 5.2 最终验证：Java 8，`mvn -o -pl authorization-server -am clean package` 七模块 reactor 成功；authorization-server 1632 tests，0 failures，0 errors，5 skipped，日志 `/tmp/phase52-verified.log`。快照适配器、准入名单和零依赖守卫测试均通过；`git diff --check` 通过；路由/TableName 注解按同名类集合对比 HEAD 无差异；administration-api 无改动。未提交、推送、发布或变更外部环境。

- Phase 5.3 第一批（Token/SSO）：新增 shared contract 的 `ApplicationTokenPolicyQuery` / `ApplicationTokenPolicySnapshot` 和 `SsoPolicyQuery` / `SsoPolicySnapshot`。快照不可变，仅保留 TTL 覆盖与 SSO 开关/时长字段；Query Javadoc 明确数据 owner、运行时 consumer、同步读取与异常边界。
- OAuth、authentication 各自提供 QueryAdapter，沿用原仓储查询，不缓存、不捕获数据源异常、不把故障转成 Optional.empty。IAM 两个策略 Resolver 只消费 Query/Snapshot，原缺失配置继承部署基线、硬限制收敛、缓存 TTL/last-good 窗口、锁键与失效行为不变。
- IAM → Administration 持久化引用由 21/9 降为 16/7（引用/消费类）；下调 `IAM_ADMINISTRATION_PERSISTENCE_REFERENCE_BASELINE` 至 16，并从允许集合中移除两个已完成 Resolver，禁止回流。Phase 5.3 尚未完成，Scope/Claim、Flow、Social 等剩余 7 个消费类继续按批迁移。
- 新增适配器快照映射/空值保留/实体变更隔离/缺失行/故障原样传播测试，原 Token/SSO 解析器负向、缓存、并发与硬限制回归继续通过 Query mock 验证，不新增测试专用生产构造器。
- Phase 5.3 Token/SSO 批次验证：Java 8，`mvn -o -pl authorization-server -am package` 七模块 reactor 成功；authorization-server 1636 tests，0 failures，0 errors，5 skipped（日志 `/tmp/phase53-policy-package.log`）。其中 Token Resolver 9 项、SSO Resolver 13 项、新适配器 4 项、StageOne 架构守卫 3 项通过。`git diff --check` 通过；路由/TableName 与 HEAD 的同名类集合比对无差异；administration-api 无改动。未提交、推送、发布或操作外部环境。

- Phase 5.3 第二批（Scope/Claim）：新增 shared contract 的 `ScopePolicyQuery` / `ScopePolicySnapshot`、`ClientScopePolicyQuery` / `ClientScopePolicySnapshot`、`ClaimMapperQuery` / `ClaimMapperSnapshot`，由 OAuth infrastructure 适配原 Scope、客户端 Scope 和 Claim Mapper 仓储。沿用查询过滤/排序与同步读取规则，不引入缓存，不吞掉异常。
- `AuthorizationInteractionServiceImpl`、`ApolloDiscoveryScopeProvider`、`ApolloScopeConsentPolicy`、`ApolloClaimMapperConfigProvider` 改为消费不可变快照。展示元数据仅含 code/name/description；客户端授权投影仅含 code/autoApprove；Claim 投影保留运行时校验所需字段及诊断 ID，不输出 Entity 或审计字段。
- Consent 的 mandatory/offline_access 排除、隐藏 Scope 处理、Claim 的 enabled/sourceType/tokenTargets 校验及 openid 身份声明逻辑保持不变。数据源故障仍阻断 Consent/Claim 解析；Discovery 返回框架原有 null 降级信号；授权页目录读取失败仅降级展示名称，不修改授权 Scope。
- IAM → Administration 持久化引用由 16/7 降为 8/3（引用/消费类），守卫 baseline 收紧至 8，并移除四个完成类的豁免。剩余 `V2FlowSelectionResolver`（4）、`PasswordGrantProductionConfiguration`（2）、`ApolloSocialPrincipalResolver`（2）；Phase 5.3 仍未完成。
- 新增 Scope/ClientScope/Claim 适配器快照隔离、只读集合、空数据、无效配置透传和数据源故障测试，以及 Discovery 降级、Consent 隐藏 Scope 读取失败、Claim 数据源故障、授权页展示目录读取/失败回归。
- Phase 5.3 Scope/Claim 批次验证：Java 8，`mvn -o -pl authorization-server -am package` 七模块 reactor 成功；authorization-server 1649 tests，0 failures，0 errors，5 skipped（日志 `/tmp/phase53-scope-package.log`）。Scope/Claim/Discovery、授权交互、快照适配器及 StageOne 架构守卫通过。`git diff --check` 通过，路由/TableName 按同名类集合对比 HEAD 无差异，administration-api 无改动。未提交、推送、发布或操作外部环境。


- Phase 5.3 第三批（Flow/Social）：新增 `FlowSelectionSnapshot`、`TenantFlowSelectionQuery`、`ClientFlowBindingQuery`，由 authentication / OAuth 适配原租户选择仓储及客户端绑定 Mapper。保留原租户/客户端/flowType 查询条件和租户拦截器，缺失返回 null、故障直接传播；运行时只在权威 NOT_FOUND 时保留既有内置回退，不因快照缺失或读取故障新增默认放行。
- `V2FlowSelectionResolver` 与密码授权生产装配只依赖 Query。CUSTOM 缺失/禁用/无效继续失败关闭，版本固定、哈希校验、审计、指标和惰性默认工厂装配不变。
- 社交自动注册新增 principal 所有的 `SocialUserRegistrationPort`，消费不可变 Command、返回不含密码的 RegisteredUserSnapshot。实体构建、随机密码、UserCenterProtectionOperations 和仓储保存迁入 principal 适配器；保留原姓名/联系方式规范化、注册字段、失败包装和身份摘要。运行时保留可信提供者确认、绑定主体查询、自动注册开关和 registration_source 属性，保护或保存失败不返回映射主体。
- IAM → Administration 持久化引用由 8/3 降为 0/0；`IAM_ADMINISTRATION_PERSISTENCE_REFERENCE_BASELINE` 固定为 0，允许消费集合清空。Administration → IAM runtime 反向债务仍为 17 引用/14 类，未增加；后续阶段仍须继续按对应边界处理。
- Phase 5.3 完成验证：Java 8，`mvn -o -pl authorization-server -am package` 七模块 reactor 成功；authorization-server 1663 tests，0 failures，0 errors，5 skipped，日志 `/tmp/phase53-final-package.log`。Flow Resolver 9 项、密码授权装配 2 项、社交 Resolver 6 项、注册适配器 4 项、Flow 查询适配器 4 项及零基线架构守卫通过；完整 OAuth/OIDC/Consent/SSO/Federation 回归通过本地测试。
- `git diff --check` 通过；路由/TableName 与 HEAD 按同名类集合比对无差异；administration-api 无改动。Phase 5.4–5.5、6–7 尚未完成。未提交、推送、发布或操作外部环境，本地测试不等于部署/目标环境验收。


- Phase 5.4：新增 platform 注册描述符 `ProtectedEntityDescriptor`、`ProtectedFieldRegistryPort` 和 `ProtectedFieldBulkPort`；注册描述符独立于原 Protection JSON 策略描述符，不改变策略格式。principal 通过 `PrincipalProtectedFieldRegistry` 注册 User、SocialUser、Enterprise、EnterpriseAuth、EnterpriseSubject，并持有 Entity/Mapper 与字段读写适配。
- `BusinessProtectedEntityRegistryImpl` 和 `ProtectedFieldBulkBusinessGateway` 改为聚合业务提供方，不再直接引用 principal Entity/Mapper。原游标分页、单字段写回、物理列映射、明文/密文计数及失败关闭语义保留；空注册、重复注册在启动时拒绝，未知 owner/字段及失败写回继续拒绝。
- 新增提供方扩展示例、空/重复注册、五类实体注册、游标与 LIMIT 上限、单字段写回及失败路径测试；`ProtectionRegistrationBoundaryTest` 防止通用注册表/网关重新依赖 principal 持久化实现。新增业务类型可通过 provider 注册接入，无须修改 Protection 类型分支。
- Phase 5.4 完成验证：Java 8，`mvn -o -pl authorization-server -am package` 七模块 reactor 全部成功；authorization-server 1670 tests，0 failures，0 errors，5 skipped（日志 `/tmp/phase54-final-package.log`）。Protection 批量任务及既有加密/索引相关测试随全 reactor 回归通过；JSON 策略、数据库映射和 HTTP 路由未改变。
- `git diff --check` 通过；路由/TableName 按同名类集合对比 HEAD 无差异；administration-api 无改动。IAM 持久化债务维持 0/0，Administration → IAM runtime 维持 17/14。Phase 5.5、6–7 尚未完成；未提交、推送、发布或操作外部环境，本地测试不等于目标环境验收。


- Phase 5.5：`UserRoleRelationRepository` 仅保留 UserRoleRelation 聚合 CRUD 与关联记录查询。RBAC、组织成员、企业成员读取分别迁入专用 Query；owner 适配器复用原 Mapper/SQL，返回不可变且不含用户凭据的 Snapshot。展示转换保留现有 UserVO/RBAC JSON，JSONObject 扩展数据防御性深拷贝；关系仓储与 Mapper 的跨域 wildcard import 已删除。
- Phase 5.5 完成验证：Java 8，`mvn -o -pl authorization-server -am package` 七模块成功；authorization-server 1677 tests，0 failures，0 errors，5 skipped（`/tmp/phase55-verified-package.log`）。新查询参数/调用次数、顺序、展示 JSON 等价、快照隔离、失败传播与仓储聚合边界测试通过。首次全量验证发现新增守卫错误禁止聚合查询方法的 OrganizationId 命名，已修正为精确聚合方法清单后重跑成功，未修改生产语义以迎合测试。
- Phase 6：新增包形状、分层、跨域持久化、shared 所有权、IAM 稳定契约、完整 Mapping 注解与配置绑定结构七类守卫。依赖扫描覆盖普通 import、FQCN、通配 import 与 static import，并有扫描器自测。冻结 117 个映射类及 18 个配置类的注解/字段结构；既有 Spring 配置位置与绑定测试继续执行。
- Phase 6 校准债务（2026-10-18）：分层 561 条具名依赖边/581 次源码引用、跨域持久化 90 条边、shared 1 个历史 Service、IAM 非 shared.contract 的服务/配置依赖 14 条边。逐项 TSV 记录 consumer/target、原因和移除条件；不允许新增或替换依赖，还债必须同步下调具名常量及明细。此为现存债务固化，不表示全部分层债务清零；IAM → Administration 持久化仍零豁免。
- Phase 6 完成验证：Java 8 七模块 `package` 成功，authorization-server 1687 tests，0 failures，0 errors，5 skipped（`/tmp/phase6-final-package.log`）。守卫保留 shared.contract.identity 的既有稳定契约分组，不将其误判为嵌套业务实现。Phase 0–6 期间 administration-api 保持不变。
- Phase 7 准入决策：2026-10-18 用户明确确认“未对外使用，仅按工作区消费方完成本地迁移”。工作区源码/POM 复查仅发现 apollo-iam-server 为独立业务 SDK 消费方，使用用户/组织/角色基础 CRUD（15 个方法）；未发现使用五个待删契约。以用户确认替代本次无法获取的运行期访问证据，不声称已查验远程 HTTP/Dubbo 日志；不发布、不部署、不推送。


- Phase 7A：按用户已确认的工作区边界，五个废弃契约已从 API、HTTP/Dubbo Client、服务端 HTTP/Dubbo 适配器和 Application Service 垂直切片删除；同时删除 `UserRegistrationCommand`、无剩余调用方的 `UserRegistrationDTO` 及废弃契约测试。随组织成员/手机号组织查找入口退役，移除 Phase 5.5 的无剩余业务调用方 OrganizationMemberQuery/Adapter 和 Protection 查找桥接；RBAC 与企业成员 Query/Snapshot 保留。
- 新增 `AdministrationApiRemovedContractGuardTest`，固定 SDK/Application Service 方法及五个 HTTP 路径不得恢复；该测试位于 interfaces 适配器测试包，未放宽已发布契约消费守卫。路由基线精确减少 `users:by-phone-and-organization`、`users/{id}:custom-data`、`users:register`、`organizations:users`、`stations:users` 五项，无其他路由增减；所有 TableName 保持一致。
- 扩展 reactor 验证暴露 starter 原有上下文绑定测试未设置 `transport=http`，导致后置处理器未启用、三项测试失败；修正测试装配参数并新增 Dubbo 不安装 HTTP Binder 的负向测试。生产条件装配与上下文派生/恢复逻辑未修改，不通过放宽生产条件消除测试失败。
- Phase 7A 最终验证：Java 8，`mvn -o -pl authorization-server,integrations/administration-client-http,integrations/administration-client-dubbo,integrations/administration-spring-boot-starter -am package` 十一模块全部成功（`/tmp/phase7a-all-verified.log`）。authorization-server 1682 tests / 0 failures / 0 errors / 5 skipped；Dubbo Client 23、HTTP Client 29、starter 16 项均零失败。authorization-server 测试数量较 Phase 6 减少是退役入口对应测试移除，并新增两项删除守卫所致。
- `git diff --check` 通过；Phase 6 具名依赖基线复查无新增或替换依赖；未操作 Git 暂存区、提交、推送、发布、数据库或外部环境。apollo-iam-server 当前分支 `feat-1.0`、HEAD `748ebf9`，本批仅做消费方源码检查，未修改该仓库。
- Phase 7B–7D 尚未实施：目前 API 仍为旧包，剩余 110 个 Java 类型和 34 个裸 Long/Boolean 操作返回值；后续需要同批处理目标资源分包、RBAC Ref、独立扩展属性 Command、跨资源注册命令、平台混合 Operations 拆分、框架中立性、客户端与消费方迁移及新增契约守卫。源码预检仍发现 1 处 Spring DateTimeFormat、3 处 shared-kernel AttributeCondition 引用及 2 处 Fastjson JSONObject 引用，不能将机械重包当作整个 Phase 7 完成。


- Phase 7B 第一批（包与版本迁移）：110 个 API 类型迁入 `org.apollo.integration.admin.api` 的资源/command/query/result/shared 分组；HTTP/Dubbo Client、starter、服务端及 apollo-iam-server 消费方引用同步迁移，不保留 deprecated re-export。SDK 四个模块采用 `1.1.0-SNAPSHOT`；shared-kernel 保持 `1.0.0-SNAPSHOT`，新增独立版本属性，避免原 SDK 共用版本属性造成错误解析。移除 API 的 Spring DateTimeFormat，RoleResult/StationResult 扩展数据改为 Map，JSON 字段不变。
- 包迁移验证：Java 8 离线十一模块 `clean package` 成功（`/tmp/phase7b-clean-package.log`），authorization-server 1682 tests / 0 failures / 0 errors / 5 skipped，Dubbo Client 23、HTTP Client 29、starter 16 项零失败。清理构建排除旧包 target/classes 残留。追加包迁移/旧类型不可加载/协议中立性守卫，并更新异常族源码扫描路径；三个相关测试类共 8 项通过（`/tmp/phase7b-migration-guards.log`），未放宽已发布契约消费债务基线。
- Phase 7C 包迁移消费验证：apollo-iam-server 的三类仓储/转换器及四类管理测试同步改为新包、SDK 版本改为 1.1.0；领域仓储接口保持不变。使用 `/tmp/phase7-reactor/pom.xml` 临时联合 reactor 直接解析源模块，`-pl :iam-business -am test` 十一模块成功（`/tmp/phase7c-consumer-test.log`），未 install 到真实本地 Maven 仓库、未发布。临时聚合器最初的跨根路径导致类加载发现失败，改用 /tmp 下指向原仓库的目录软链后重跑成功，未通过跳过测试处理失败。
- 本批仅完成 Phase 7B/C 的机械迁移切片，整个 Phase 7 未完成：RBAC 跨资源 Ref、34 个裸 Long/Boolean 返回值、独立扩展属性 Command、企业注册命令边界、PlatformAdministrationOperations 拆分、AttributeCondition 边界及相应契约守卫仍待收敛。未新增 HTTP 路由或改动数据表；无提交、推送、发布、部署或目标环境验收。两仓库 `git diff --check` 通过。

- Phase 7B 第二批（平台能力内聚）：删除混合 `PlatformAdministrationOperations`，由 `platform.dictionary.DictionaryAdministrationOperations` 与 `platform.area.AreaAdministrationOperations` 分别拥有模型和方法（API 类型共 111 个）。HTTP/Dubbo Client 与自动装配按能力拆分；服务端使用两个独立 Dubbo Provider，每个仅实现一个 SDK 接口，避免依赖多接口实现的 Dubbo 首接口导出规则。HTTP Controller 保持原类和三个路由，仅内部按能力分别委派；无路由或数据表变更。
- 回归测试拆分后仍保留原字典/区域 HTTP 路径与请求、Dubbo 委派断言；装配测试验证两个能力分别存在，HTTP Binder 测试验证两个契约独立被包装。新增 3 项 Provider 边界/旧混合接口不可加载/字典空查询无服务调用/异常不吞掉测试。字典和区域转换逻辑、空值、查询过滤与失败传播保持原样，未顺带改变历史 HTTP 区域树参数行为。
- 本批验证：Java 8，离线十一模块 `clean package` 全部成功（`/tmp/phase7-platform-package.log`）；authorization-server 1687 tests，0 failures，0 errors，5 skipped；Dubbo Client 23、HTTP Client 29、starter 16 项全部通过。包迁移守卫及 Phase 6 路由/结构/具名依赖守卫随全量回归通过，未扩大任何债务基线。
- Apollo 消费回归：临时联合 reactor `-pl :iam-business -am test` 十一模块成功（`/tmp/phase7-platform-consumer.log`），iam-business 85 项通过。消费方不使用平台混合接口，本批无需追加修改其源码。两仓库 `git diff --check` 通过；无提交、推送、发布、数据库或外部环境操作。
- Phase 7 仍未整体完成：后续优先处理 RBAC 跨资源 Ref，再收敛返回模型、扩展数据 Command、企业 onboarding 命令边界与 AttributeCondition 依赖，并完成全套契约内聚守卫。平台混合 Operations 拆分不再属于待办项。

- Phase 7 语义收敛批（RBAC/返回值/onboarding/协议中立）：RBAC 复合读取从完整 Organization/Enterprise/Role/Station Result 改为稳定 Ref，只保留身份与必要展示字段，不携带审计、扩展属性、联系人或敏感字段；跨资源授权写入改为 AssignmentRef 标识模型。企业成员列表改返回 UserRef；企业+用户初始化迁入独立 `principal.onboarding.EnterpriseOnboardingAdministrationOperations`，复用原应用事务并返回 EnterpriseRef，普通 Enterprise CRUD 不再承载注册用户能力。
- 34 个存量裸 Long/Boolean 返回逐项区分为 17 个显式 Result：写操作返回实体 ID，组织 count 返回 count，布尔操作返回 success 并保留 false/null/异常语义。HTTP wire 兼容优先：版本化 Controller 仍返回原裸值，HTTP Client 在 SDK 边界包装/解包；Dubbo SDK 返回显式结果。`UserUpdateCommand.customData` 经代码路径核实从未进入服务端更新 DTO，删除该死字段，不新增扩展数据写路径；保存命令仍支持初始扩展数据。
- 协议中立性：`AttributeCondition` 移入 SDK `shared.query`，API 三个 Query 与 apollo 消费方不再依赖服务端 shared-kernel；administration-api POM 删除 shared-kernel 依赖。服务端 interfaces 层显式映射该值对象，保留字段、null 与列表拷贝语义，SDK toString 对 actualValue 脱敏。Protection 揭示/审计 SDK 模型与应用模型分离，仅 interfaces 适配器拥有契约转换；非 interfaces 生产代码 SDK 依赖债务从 14 降到 0，测试侧仅保留异常码注册守卫 1 项。
- 新增/完善守卫：SDK 命名与机器翻译文案、资源包形状与跨资源 Ref、无框架/无 Fastjson/无服务端 shared-kernel、Operation 内聚与裸 primitive 禁止、HTTP verb+path 全量 parity、RBAC 聚合额外字段泄露、返回值语义、onboarding 边界、Protection 契约映射与平台能力拆分。`PlatformAdministrationOperations` 与旧包类型不可加载；旧 `org.apollo.oauth.administration.api` 源码包为 0。
- 服务端/SDK 回归：Java 8 离线十一模块 `test` 成功（`/tmp/phase7-attribute-tests.log`）；authorization-server 1702 tests / 0 failures / 0 errors / 5 skipped，Dubbo Client 23、HTTP Client 29、starter 16 全部零失败。API 源码扫描无 Spring/Dubbo/Servlet/MyBatis/Fastjson/shared-kernel 依赖，Operations 无裸 Long/Boolean 返回。运行时契约与消费方架构文档已标注 1.1.0 新包，历史 2026-10-15 清单仅保留为迁移前基线。

- Phase 7 最终验收（本地工作区口径）：删除旧 `org.apollo.oauth.administration.api` 源文件与空目录；API 136 个源文件全部位于 `principal` / `platform` / `shared` 目标结构，Request/Response/DTO 命名为 0，服务端/框架/shared-kernel import 为 0，Operations 裸 Long/Boolean 返回为 0。五个废弃方法及路径未恢复；SDK/客户端/服务端路径 parity、包形状、命名、内聚、协议中立、已删除契约和远程边界守卫全部生效。非 interfaces 生产代码 administration-api 债务为 0。
- 最终清理验证：Java 8 离线十一模块 `clean package` 成功（`/tmp/phase7-final-clean-package.log`）：authorization-server 1702 tests / 0 failures / 0 errors / 5 skipped；Dubbo Client 23、HTTP Client 29、starter 16 全部零失败。`apollo-iam-server` 经 /tmp 联合 reactor 从源码解析 SDK 1.1.0 并执行 `:iam-business -am clean test` 成功（`/tmp/phase7-final-consumer-clean.log`）：iam-business 85 tests / 0 failures / 0 errors，相关 11 个 reactor 模块全部成功；未安装或发布 SDK 到真实 Maven 仓库。
- Phase 7 状态：A–D 的本地实施完成。边界说明：用户已确认未对外使用，未查验外部运行期 HTTP/Dubbo 流量；未执行目标环境验收、发布、部署、数据库变更、提交或推送。现有 HTTP 路由除 Phase 7A 已授权删除的五个死契约外保持不变，数据表/TableName 语义不变。

- Phase 7 后置交付审计（2026-10-18）：独立对比 HEAD 与工作区全部 Mapping/TableName 注解，路由差异仅为 Phase 7A 已授权删除的五个死路径（organizations:users、stations:users、users:by-phone-and-organization、users/{id}:custom-data、users:register），无新增路由；109 个当前 TableName 值无漂移。API jar 235 个 class 入口中旧 `org.apollo.oauth` 包为 0。
- 审计发现父 POM 全局 MapStruct 会传递进入 SDK 依赖树，已由 `integrations` 聚合父模块及 API POM 显式覆盖为 provided/optional；API runtime dependency tree 为空，HTTP/Dubbo/Starter runtime tree 不再携带 MapStruct 或 shared-kernel。新增 POM 守卫防止服务端源码生成依赖重新泄漏到发布 SDK。
- 新增 `AdministrationApiTransportCoverageArchitectureTest`：18 个 API Operations 均有 Dubbo Client 与服务端 Provider，16 个通用资源 Operations 另有 HTTP Client；Protection 揭示与审计两个安全面显式声明为 Dubbo-only。补齐缺失的 `DubboProtectedFieldRevealAuditAdministrationOperations` 及装配/委派测试。
- 安全收口：Protection 揭示审计 Dubbo 入口复用服务端派生 `RevealCallerProvider` + `RevealCallerRegistry`，未登记或缺失调用方在进入查询服务前返回 `ADMN_403`；注册调用方正常分页。新增 3 项审计准入测试，运行时契约文档中的“审计面已知不对称”残留已改为已收口。
- 后置审计最终验证：Java 8 离线十一模块 `clean package` 成功（`/tmp/phase7-post-audit-verified-package.log`），authorization-server 1706 tests / 0 failures / 0 errors / 5 skipped；Dubbo Client 24、HTTP Client 29、starter 16 全部零失败。Apollo 联合 reactor `:iam-business -am clean test` 成功（`/tmp/phase7-post-audit-consumer.log`），iam-business 85 tests / 0 failures / 0 errors。两仓库 `git diff --check` 通过；仍无提交、推送、发布、部署、数据库或目标环境操作。

- 本地运行证据（2026-10-18，用户报告启动成功后补充只读验证）：PID 80583 从当前工作区 `authorization-server/target/classes` 启动，监听 8701；OIDC Discovery 与 JWKS 可读。Actuator mappings 中 `users:register`、`users:by-phone-and-organization`、`organizations:users`、`stations:users`、`users/{id}:custom-data` 均不存在；beans 中新包 User/Area/Dictionary Operations 已加载，旧 `org.apollo.oauth.administration.api` 引用为 0。
- 本地健康状态：DB、Nacos config/discovery、Redis、Sentinel、ping 均 UP；聚合 health 为 `OUT_OF_SERVICE`，唯一原因是 `apolloOssRuntimeHealth.effectiveVersion=0` 且无有效 `validUntil`，对应尚未发布/订阅 OSS 运行时快照的既有门禁。因此“进程启动与改造契约加载”已本地验证，但 OSS 快照发布链路和完整业务 E2E 仍未验收；不将该状态表述为全量健康或目标环境验收。

- 版本决策更新（2026-10-18，用户确认）：Administration SDK 不升级为 1.1.0；API、HTTP Client、Dubbo Client 与 starter 全部恢复 `1.0.0-SNAPSHOT` 初始版本，apollo-iam-server 消费方同步恢复该版本。依据为远端 Maven 仓库可清空后重新发布，包结构重排无需通过版本号承载兼容断裂。此前执行记录中的 1.1.0 是当时实施口径，最新有效版本以本条和当前 POM 为准。

- 初始版本回归验证：新增 `AdministrationSdkVersionArchitectureTest` 固定 API、HTTP Client、Dubbo Client、starter 均为 `1.0.0-SNAPSHOT`，并禁止 1.1.0 坐标回流。Java 8 离线十一模块 `clean package` 成功（`/tmp/phase7-sdk-initial-version-verified.log`）：authorization-server 1707 tests / 0 failures / 0 errors / 5 skipped；Dubbo Client 24、HTTP Client 29、starter 16 全部零失败。Apollo 联合 reactor `:iam-business -am clean test` 成功（`/tmp/phase7-sdk-initial-version-consumer.log`），iam-business 85 tests / 0 failures / 0 errors。两仓库 `git diff --check` 通过；仍未提交、推送、清空远端仓库或发布。
