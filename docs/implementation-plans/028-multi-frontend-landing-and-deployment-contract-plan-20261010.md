# 多部署前端落点与部署级配置契约实施方案

> **2026-11-05 迁移标注**：文中 `/admin/personal/**` 自服务路径已随 A-24/U3 迁至 `/me/**`、U5 删除旧别名；本文件为历史计划，正文保留原貌。


> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 文档状态 | Implemented-in-repo；2026-10-10 已完成后端契约、默认前端登记与临时管理台编码；2026-10-11 修订 Passkey 与管理台落点决策（见 §0、§10.1），并完成 `local` 激活演练（证据见 §13：落点分支、受控异常页、Passkey 注册、协议错误状态码）；用户于 2026-10-15 确认开发环境已发布，实际迁移版本与 Nacos 落点需只读回填；`platform-web` 与多域部署验收仍未执行 |
| 日期 | 2026-10-10；2026-10-11 修订 |
| 适用系统 | `apollo-user-center`（`authorization-server`、`user-web-bff`、`shared-kernel`）、`spark-user-web`、`platform-web`（后续统一前端） |
| 本计划负责 | 部署级地址/issuer 契约（`apollo.deployment` 三属性）、由前端登记表与租户绑定决定的**页面落点**、Passkey 归属与域名约束、以及这些改动的分阶段实施与回滚 |
| 本计划不负责 | 租户身份解析与租户一致性校验、租户认证页与管理端的请求边界与错误恢复、注册/找回事务闭环、**多租户多应用端到端验收**——均以[租户认证与管理端边界改造实施计划](025-tenant-auth-management-boundary-plan-20261007.md)为准（见 §1.4） |
| 关联文档 | [租户认证与管理端边界实施计划](025-tenant-auth-management-boundary-plan-20261007.md)、[租户认证页品牌与样式定制设计](../architecture/application-capability-management/租户认证页品牌与样式定制设计.md)、[部署可信域统一与 Passkey RP 配置实施计划](016-passkey-rp-config-and-trusted-domain-plan.md)、[部署可信域 Runbook](../deploy/passkey-rp-config-and-trusted-domain-runbook-20260918.md) |
| 关联图 | [交互页前端解析流程](../diagrams/process/bff/multi-frontend-interaction-routing/multi-frontend-interaction-page-routing.svg)、[部署视图](../diagrams/process/bff/multi-frontend-deployment/multi-frontend-deployment-20261010.svg) |
| 交付边界 | 本文档只定义部署级配置契约、前端登记与租户绑定模型、分阶段实施与验收；`platform-web` 仍属后续交付；不含租户自定义域名 |

## 0. 最终配置职责收敛决策（2026-10-10，已实施）

本节是用户最终确认的实施依据，取代本文此前关于额外可信域后缀、HTTP redirect 主机白名单及其 Passkey 复用的描述。正文旧口径已按本节清理；本节与后文冲突时以本节为准。

2026-10-11 补充决策：业务租户确实需要 Passkey，但 Passkey 入口与 ceremony 只能出现在 `spark-user-web` 统一认证前端；`platform-web` 不提供 Passkey，管理台也不迁移到 `platform-web`。该决策取代本文此前“业务租户长期不需要 Passkey”和“管理台是否迁移”的未决口径。

### 0.1 配置与事实来源

```yaml
apollo:
  deployment:
    browser-origin: https://iam.example.com
    internal-base-uri: http://127.0.0.1:${server.port}
    issuer: ${apollo.deployment.browser-origin}/api
    sso:
      hard-limits:
        min-idle-timeout: 1m
        max-idle-timeout-ceiling: 24h
        max-lifetime-ceiling: 24h
  interaction-frontends:
    default-app-id: spark-user-web
    frontends:
      - app-id: spark-user-web
        origin: ${apollo.deployment.browser-origin}
        base-path: /tenant/{tenant}
        contract-version: v1
        status: ACTIVE
        # 每个登记项仍须声明完整 v1 pages 映射，见 §4。
      - app-id: platform-web
        origin: https://platform.example.net
        base-path: /auth-center/{tenant}
        contract-version: v1
        status: ACTIVE
        # 独立公开 HTTPS 业务前端，永久不使用 Passkey。
```

此处为配置结构示例，pages 省略，不可直接作为完整运行配置。删除 `trusted-domains`、`interaction-frontend-policy`、`oauth-client-policy` 及其额外 origin 后缀/HTTP redirect 主机列表，不保留兼容 shim 或第二份名单。

| 职责 | 唯一事实来源 | 约束 |
| --- | --- | --- |
| 部署地址 | `apollo.deployment` | browser-origin、回环 internal-base-uri、同源 canonical issuer 及上下文校验保留 |
| SSO 硬上限 | `apollo.deployment.sso.hard-limits` | Apollo 唯一消费来源；SparkIAM 不再定义宿主硬上限 |
| 前端 origin、页面路径、状态与版本 | `apollo.interaction-frontends` | 保留 URI 形状、路径、重复 app-id、版本及状态校验；不再重复维护 origin 后缀名单 |
| 默认前端与 Passkey 展示边界 | `default-app-id` 对应登记项 | 默认前端承载管理台和唯一允许的 Passkey 前端入口；租户是否可用 Passkey 由 `tenant_passkey_config.origins` 决定，不由前端登记表重复决定 |
| 租户落点选择 | `tenant_interaction_frontend` + 已装载登记表 | 绑定只选择已登记 app-id；仅 DRAIN / DISABLED 按既定规则回退，孤儿绑定及非法配置 fail-closed |
| Passkey RP 配置 | `tenant_passkey_config.origins` | 租户配置中的 `origins` 是是否允许及允许哪些 Passkey origin 的唯一业务来源；服务端只校验字段形状、合法 HTTPS origin、RP ID/Origin 一致性和 WebAuthn 协议规则；不得使用部署可信域、前端登记表或 HTTP 名单替代该唯一契约 |
| OAuth redirect URI | `sys_application_client` | 保留登记 URI 精确匹配和协议 URI 安全规则；删除 Apollo 自定义 HTTP host 白名单，不因此放宽框架 HTTPS/回环例外策略 |
| 配置体检 | `ClientConfigDriftApplicationService` | 保留协议/登记一致性体检，删除对业务客户端套用管理端域后缀的错误判断 |

### 0.2 实现摘要与剩余任务

1. 删除 `ApolloDeploymentProperties.TrustedDomains` 及字段、旧 YAML 配置和相关重复名单。
2. 从 `DeploymentContract` 删除额外域后缀、HTTP host override 与相关派生；保留部署地址校验。
3. `InteractionFrontendRegistry` 校验登记形状与默认项；独立业务前端允许公开 HTTPS origin，不以默认管理端域名单限制。
4. Passkey 保存、运行读取、绑定 ceremony 和展示以 `tenant_passkey_config.origins` 为租户唯一业务契约；不得再调用 `DeploymentTrustedDomains.isTrustedOrigin/isTrustedRpId` 判定租户 origins/RP ID。其他 ACTIVE 前端不自动扩大或缩小租户 RP 范围，不新增前端 capability 字段。
5. 删除 OAuth 客户端 HTTP host 准入配置及启动校验；保留标准 redirect 精确匹配与适用协议安全规则，确认本地 HTTP 与生产 HTTPS 边界不被意外放宽。
6. 清理 `DeploymentTrustedDomains` 消费链与客户端漂移体检，避免把管理端、业务客户端、Passkey 三种范围混用。
7. 同步配置绑定测试、调用方构造测试、候选 YAML、部署 README、本文旧章节及相关当前使用说明。
8. Java 8 下完成受影响定向测试及 shared-kernel、user-web-bff、authorization-server reactor 测试/编译，检查 YAML、旧配置残留、文档链接和 0052 manifest 一致性。

仓库内实施与环境验收分开记录：2026-10-11 用户确认完整候选 `apollo-user-iam.yaml` 和 0052 已同步到本机 Nacos/本地演练环境，并已完成 `bootstrap-local.yml` 的 `local` 激活演练（证据与边界见 §13）。目标环境 Nacos、多实例 Redis、多域反代、`platform-web` 与浏览器端到端仍待交付/验收。本地演练不得替代目标环境验收；目标环境变更仍按发布流程执行。

## 1. 目标与边界

### 1.1 目标

1. 部署级地址与 issuer 契约收敛为 `apollo.deployment` 三个属性：`browser-origin`、`internal-base-uri`、`issuer`；删除 `web-issuer`、`server-issuer`、`server-internal-base-uri` 三个部署变量。
2. 支持多租户的认证交互页由不同前端项目承载：`spark-user-web` 与 `platform-web` 共存，重定向目标由服务端登记 + 租户绑定决定，浏览器参数永不参与。
3. 前端可切换而不触碰 issuer、协议链路、BFF 会话与 Passkey 信任链。
4. 把现有约定升级为结构约束：启动期校验失败即阻断，运行期不一致即拒绝。

### 1.2 非目标

- 不改 OAuth/OIDC 协议流程、授权码/刷新/撤销语义与 Consent 决策链。
- 不改 BFF 会话与 `/bff/**` 对外契约；公开访问前缀跟随部署级授权服务上下文（见边界计划）。
- 不引入租户自定义域名（涉及 Issuer、Cookie、TLS、反代边界，需独立 ADR）。
- 不开放任意 HTML/CSS/JS 或外部认证页（品牌设计已明确 `TEMPLATE_PACKAGE`/`EXTERNAL_PAGE` 为长期预留）。
- 本文档不修改 `spark-user-web`/`platform-web` 代码，只定义其必须实现的契约。
- **不处理[边界计划](025-tenant-auth-management-boundary-plan-20261007.md)自身的功能**：租户身份解析与一致性校验、租户认证页与管理端的请求边界与路由矩阵、注册/找回事务闭环、失效交互恢复、多租户多应用验收，一律只引用不重述、不改造。

### 1.3 术语

| 术语 | 含义 |
| --- | --- |
| 部署前端 | 一个可承载交互页的前端项目实例，以 `app-id` 标识（如 `spark-user-web`、`platform-web`） |
| 前端登记表 | 部署级（Nacos）声明 `appId → origin / basePath / 契约版本 / 页面集合 / 状态` |
| 租户绑定 | 租户 → 前端 `app-id`（DB，平台管理员维护，带发布版本） |
| 交互页契约 v1 | **形状约定**：页面类型集合、每页前端路径、同源反代前缀、契约版本；接口语义与租户一致性校验不在本计划定义（见边界计划） |
| 部署级配置契约 | `apollo.deployment.*` 三个属性及其派生视图与启动校验 |

### 1.4 职责边界（与既有计划的分工）

| 事项 | 归属 |
| --- | --- |
| 页面**落点**：某租户的认证交互页由哪个前端工程承载 | **本计划**（前端登记表 + 租户绑定 + 解析顺序） |
| 部署级地址与 issuer 契约（`apollo.deployment` 三属性） | **本计划** |
| Passkey 归属（仅 `spark-user-web` 前端）、域名/`rp_id` 约束与准入检查 | **本计划** |
| 租户身份解析：租户由可信 client 反查，路径租户只作定位与校验 | [边界计划](025-tenant-auth-management-boundary-plan-20261007.md) §5.2（本计划不重新定义） |
| 租户认证页与管理端的请求边界、路由矩阵（`/api/bff/**` vs `/oauth/interactions/**`） | 边界计划 §4.3、§5.1 |
| 注册/找回事务闭环、MFA/Consent 回归、失效交互恢复 | 边界计划 §5.3–§5.5 |
| **多租户多应用端到端验收**（≥2 租户 × ≥2 应用）与发布门禁 | 边界计划 §6 Phase 5、§7、§9 |
| 品牌与样式投影（`appearance`）契约 | [品牌与样式定制设计](../architecture/application-capability-management/租户认证页品牌与样式定制设计.md) |

本计划对边界计划的影响（需同步的一句话）：边界计划 §4.4 假设"租户认证运行时与管理端在同一个 Web 工程内拆分模块"。业务租户认证页迁到 `platform-web` 后，两者从"同工程两个模块"变成"两个工程"，边界更强；但请求矩阵与租户一致性校验规则**不变**。因此本计划的验收只覆盖落点解析与部署契约，多租户多应用端到端验收仍按边界计划执行（可在此基础上把"跨两个前端"作为新增维度补充）。

## 2. 现状评估（部署地址与 issuer 家族）

### 2.1 事实地图

| 键 | 绑定类 | 代码消费者 | 判定 |
| --- | --- | --- | --- |
| `web-issuer` | `DeploymentTrustedDomainConfiguration`（`@Value`） | `DeploymentTrustedDomains` → 交互页解析器、`ApplicationProvisioningPolicy`、Passkey RP 默认值、漂移体检 | 收敛为 `apollo.deployment.browser-origin` |
| `server-issuer` | 无（YAML 组合变量） | 仅作为其他键的取值来源 | 收敛为 `apollo.deployment.issuer` |
| `server-internal-base-uri` | 无（YAML 组合变量） | `spark-iam.oauth2.clients.master` 四个端点、`spark-iam.bff.admin-api-base-uri` | 收敛为 `apollo.deployment.internal-base-uri` |
| `apollo.authorization-server.issuer` | `@Value`（`DeploymentIssuerAddresses`、`IamSignKeyServiceImpl`、`ApolloSigningKeyConfiguration`） | 签名密钥元数据、漂移体检、启动校验 | **删除**，改读 `apollo.deployment.issuer` |
| `spark-iam.authorization-server.issuer` | 框架 `IamAuthorizationServerProperties` | 框架协议层：access token/id token 的 `iss`、Discovery、验签期望值 | 保留键名（框架所有权），取值改为 `${apollo.deployment.issuer}` |
| `spark-iam.authorization-server.dynamic-issuer` | 框架 `AuthorizationServerConfigurationSettings` | 启动校验只拒绝 `true` | **删除**（缺省即 `false`） |
| `spark-iam.passkey.{max-credentials,challenge-ttl,timeout}` | Apollo `ApolloWebAuthnRpProperties` | 注册上限、策略 challenge TTL、ceremony timeout | 保留（活跃配置） |
| `spark-iam.webauthn.{enabled,challenge-ttl}` | 框架 `IamWebAuthnProperties` | 框架 `WebAuthnVerificationMethodHandler` | 待确认（Apollo 未覆盖该 handler 则生效） |
| `spark-iam.bff.tenant-context-signing-secret` | Apollo `BffProperties` | 无消费者（已由 keyring `BFF_TENANT_CONTEXT_SIGNING` 取代） | **删除**（明文密钥形状） |
| `spark-iam.bff.cookie.*`（嵌套） | 框架 `IamBffProperties` | 框架 `BffCookiePolicy`（`@ConditionalOnMissingBean`） | **删除配置**（被 Apollo `BffRuntimeConfiguration#bffCookiePolicy` 覆盖，改了不生效） |
| `spark-iam.bff.frontend-base-uri` | Apollo `BffProperties` | `BffResponseAssembler`（回跳解析）、`BffLogoutApplicationService`（`/signed-out`） | **删除键**，改为注入 `DeploymentContract.browserOrigin()` |
| `spark-iam.bff.admin-api-base-uri` | Apollo `BffProperties` | `BffRuntimeConfiguration#bffAdminApiClient`（出站目标与校验） | **删除键**，改为注入 `DeploymentContract.internalBaseUri()` |

### 2.2 评估结论

1. **双 issuer 键同值双写**：`apollo.*` 与 `spark-iam.*` 两个键分别进入签名密钥元数据/漂移体检与协议签发；启动校验只比 host，`scheme`、端口、尾斜杠不同都能通过，运行期表现为 Discovery `issuer` 与客户端验签不一致。
2. **三处字面重复**：issuer 双键、BFF 拨号基址（`admin-api-base-uri` 手写同值）、前端主机名（Nacos 准入名单 + 前端 `VITE_APP_TRUSTED_HTTP_REDIRECT_HOSTS`）。字面重复而非占位符引用，是漂移的根因。
3. **一处死键**：`dynamic-issuer` 只被用来拒绝 `true`，缺省等价，属噪音。
4. **两处失效配置**：`tenant-context-signing-secret` 无消费者；嵌套 `cookie.*` 被覆盖。
5. **页面地址拼接两处**：`TenantInteractionPageUrlResolver` 与 `ApplicationProvisioningPolicy#tenantPageUrl` 各自拼 `/tenant/{tenant}/auth/...`，且页面名集合不一致（前者 `login/consent/verification/logout-confirm`，后者 `login/register/forgot-password/consent/mfa/mfa/enroll`）。多前端落地后管理台展示会与真实跳转分叉。

### 2.3 必须保留的三条边界

1. `internal-base-uri` 属 `user-web-bff`（与授权服务器同进程部署），是服务端到自身的拨号基址，**不是 issuer 家族成员**；`HttpTransportPolicy.validate` 在 `allow-http-endpoints=false` 下只放行回环 HTTP，它是该策略可满足的前提。
2. `browser-origin` 与 `issuer` 不是同一件事：`issuer` 是浏览器可见的 canonical 值（必须与 Discovery/验签一致），`browser-origin` 只用于默认前端页面与 BFF 回跳。
3. `issuer` 必须与 `browser-origin` 同源；其他交互前端 origin 是独立登记的落点事实，不反向参与部署地址派生。

## 3. 目标部署级配置契约

### 3.1 属性定义

| 属性 | 类型 | 语义 | 约束 |
| --- | --- | --- | --- |
| `apollo.deployment.browser-origin` | URI | 浏览器可达的前端页面 origin | 绝对 origin，无 path/query/fragment；部署主域权威源 |
| `apollo.deployment.internal-base-uri` | URI | 服务端进程内拨号基址（`user-web-bff` 专用） | 绝对 HTTP(S)；必须为回环；禁止浏览器可达 |
| `apollo.deployment.issuer` | URI | 授权服务器 canonical issuer | 必须与 `${browser-origin}` 同 scheme/host/port；其非空 path 就是授权服务上下文路径（如 `/api`、`/api/authorization-server`）；不得使用独立主机、根 path、query/fragment 或相对段 |

### 3.2 目标 YAML 形态（中文注释为交付要求）

```yaml
# ===== 部署级契约：全环境唯一需要人工声明的三个地址属性 =====
apollo:
  deployment:
    # 浏览器可达的前端页面 origin；部署主域、可信子域、http 准入默认值、
    # Passkey rpId 上限与 RP origins 校验均由它派生。它只描述"浏览器从哪里访问前端"。
    browser-origin: http://localhost:3000
    # 服务端进程内拨号基址，仅供 user-web-bff 的 OAuth 客户端（token/userinfo/jwks/revocation）
    # 与 /bff/admin 出站使用。必须回环：传输策略在 allow-http-endpoints=false 下只放行回环 HTTP。
    # 它不是 issuer，也不是浏览器地址，禁止配置为公开入口或前端 origin。
    internal-base-uri: http://127.0.0.1:${server.port}
    # 授权服务器 canonical issuer：Discovery、id_token/access_token 的 iss、
    # JWKS 与 private_key_jwt 验签必须共享同一个值。
    # 与 ${browser-origin} 同 scheme/host/port；其非空 path 是授权服务上下文路径，支持同一域名按
    # path 代理多个服务（如 /api/authorization-server）。启动校验拒绝独立主机、根 path、
    # query/fragment、空段和 . / .. 相对段；上下文路径从 issuer 派生，不重复配置。
    issuer: ${apollo.deployment.browser-origin}/api/authorization-server

spark-iam:
  authorization-server:
    # 框架协议键名保留（框架所有权），取值只引用部署契约。
    issuer: ${apollo.deployment.issuer}
  oauth2:
    clients:
      master:
        # issuer 与浏览器可见端点取 canonical issuer；服务端调用端点取进程内基址。
        issuer: ${apollo.deployment.issuer}
        authorization-endpoint: ${apollo.deployment.issuer}/oauth/authorize
        token-endpoint: ${apollo.deployment.internal-base-uri}/oauth/token
        user-info-endpoint: ${apollo.deployment.internal-base-uri}/oauth/userinfo
        jwks-endpoint: ${apollo.deployment.internal-base-uri}/.well-known/jwks.json
        revocation-endpoint: ${apollo.deployment.internal-base-uri}/oauth/revoke
        end-session-endpoint: ${apollo.deployment.issuer}/oauth/logout
        redirect-uri: ${apollo.deployment.issuer}/bff/callback
        post-logout-redirect-uri: ${apollo.deployment.issuer}/bff/logout-callback
  bff:
    # 不再声明 frontend-base-uri / admin-api-base-uri：user-web-bff 直接注入 DeploymentContract 值对象，
    # 分别取 browserOrigin（回跳基准）与 internalBaseUri（管理面出站目标）。
    enabled: true
    registration-id: master
```

规则：同一事实只允许一个定义点，其余一律用 `${}` 引用；不得再出现字面重复值。

### 3.3 装配与校验

| 代码单元 | 位置 | 职责 |
| --- | --- | --- |
| `ApolloDeploymentProperties` | `authorization-server/.../administration/shared/infrastructure/config` | `@ConfigurationProperties(prefix = "apollo.deployment")`；三个 URI 属性 + SSO 硬上限嵌套组 |
| `DeploymentContract` | `shared-kernel/src/main/java/org/apollo/oauth/sharedkernel/deployment` | Spring-free 不可变值对象：`browserOrigin()`、`issuer()`、`internalBaseUri()`、`primaryHost()` 与 issuer 上下文；构造即校验 |
| `DeploymentContractConfiguration` | `authorization-server/.../shared/infrastructure/config` | 装配 `DeploymentContract` 与 `DeploymentIssuerAddresses` |
| `ApolloDeploymentContractValidator` | `authorization-server/.../bootstrap/config` | `InitializingBean` 启动校验，失败阻断启动 |
| `BffProperties`（改造） | `user-web-bff/.../infrastructure/security` | 删除 `frontendBaseUri`、`adminApiBaseUri` 两个字段；其余字段不动 |
| BFF 消费点（改造） | `BffResponseAssembler`、`BffLogoutApplicationService`、`BffRuntimeConfiguration` | 改为注入 `DeploymentContract`：取 `browserOrigin()` 做回跳与 `/signed-out`，取 `internalBaseUri()` 做出站目标；`isHttpAdminApiBaseUri` 校验并入 `DeploymentContract` 构造 |

`shared-kernel` 无 spring-boot 依赖，因此只放 Spring-free 值对象；`@ConfigurationProperties` 类留在各自模块（依赖方向为 `authorization-server → user-web-bff → shared-kernel`，不可反向）。BFF 消费 `DeploymentContract` bean 是可行的：两模块同进程部署，`user-web-bff` 已依赖 `shared-kernel`。

明确排除的两种做法：① 让 `user-web-bff` 自己也绑一次 `apollo.deployment`（同一前缀双绑定）；② 把 `@ConfigurationProperties` 下沉到 `shared-kernel`（该模块没有 spring-boot 依赖）。

### 3.4 启动校验清单（fail-closed）

1. 三个属性均为绝对 URI，且 `browser-origin` 无 path/query/fragment。
2. `issuer` 规范化后必须与 `${browser-origin}` 同 scheme/host/port，且使用干净的授权服务上下文 path；path 为空/根、带 query/fragment、含空段或 `.`/`..` 时阻断启动。禁止独立主机。
3. `spark-iam.authorization-server.issuer` 规范化后（scheme/host/port/path 去尾斜杠）等于 `apollo.deployment.issuer`。
4. BFF 回跳基准必须等于 `browser-origin`、管理面出站目标必须等于 `internal-base-uri`；两者由"注入同一值对象"直接保证，键删除后不存在第二个来源可供比对。
5. `internal-base-uri` 为回环地址，且不等于 `browser-origin` 与 `issuer`。
6. 删除项若仍出现在配置中：`dynamic-issuer`、`apollo.authorization-server.issuer`、`spark-iam.bff.tenant-context-signing-secret` 视为配置错误（启动告警或阻断，按发布单约定）。

### 3.5 引用点替换清单

| 位置 | 现取值 | 目标取值 |
| --- | --- | --- |
| `spark-iam.oauth2.clients.master.issuer` | `${server-issuer}` | `${apollo.deployment.issuer}` |
| `...authorization-endpoint` / `...end-session-endpoint` | `${server-issuer}/...` | `${apollo.deployment.issuer}/...` |
| `...token/user-info/jwks/revocation-endpoint` | `${server-internal-base-uri}/...` | `${apollo.deployment.internal-base-uri}/...` |
| `...redirect-uri` / `...post-logout-redirect-uri` | `${web-issuer}/...` | `${apollo.deployment.issuer}/...` |
| `spark-iam.authorization-server.issuer` | `${server-issuer}` | `${apollo.deployment.issuer}` |
| `spark-iam.bff.frontend-base-uri` | `${web-issuer}` | **删除键**；`BffResponseAssembler`/`BffLogoutApplicationService` 注入 `DeploymentContract.browserOrigin()` |
| `spark-iam.bff.admin-api-base-uri` | 手写 `http://127.0.0.1:${server.port}` | **删除键**；`BffRuntimeConfiguration#bffAdminApiClient` 注入 `DeploymentContract.internalBaseUri()` |
| `spark-iam.authorization-server.pages.*` | 静态页面配置 | **删除配置键**；页面落点由 `TenantInteractionPageUrlResolver` 按前端登记表解析，未承接时框架保留内置交互响应（不下发外部 location） |
| 代码 `@Value("${apollo.authorization-server.issuer}")`（3 处） | 旧键 | `DeploymentContract.issuer()` |
| 文档：部署 Runbook、`docs/deploy/README.md`、前端 `.env*` | 旧变量名 | 新属性名 |

## 4. 前端落点模型（登记表 + 租户绑定）

### 4.1 前端登记表（部署级，Nacos）

```yaml
apollo:
  interaction-frontends:
    # 默认前端：未绑定租户的落点；其 origin 必须等于 apollo.deployment.browser-origin。
    default-app-id: spark-user-web
    frontends:
      - app-id: spark-user-web
        origin: ${apollo.deployment.browser-origin}
        base-path: /tenant/{tenant}
        contract-version: v1
        # 管理端前端：承担管理台（BFF）与 master 租户
        pages:
          - type: login
            path: /auth/login
          - type: register
            path: /auth/register
          - type: forgot-password
            path: /auth/forgot-password
          - type: consent
            path: /auth/consent
          - type: verification
            path: /auth/verification
          - type: logout-confirm
            path: /auth/logout-confirm
        # 受控异常页路径；省略时按 /auth/error。异常页默认由默认前端承载。
        error-path: /auth/error
        status: ACTIVE
      - app-id: platform-web
        origin: https://platform.example.com
        base-path: /auth-center/{tenant}
        contract-version: v1
        # 业务统一登录前端：只描述页面落点，不声明认证方式能力
        pages:
          - type: login
            path: /oauth/login
          - type: register
            path: /public/register
          - type: forgot-password
            path: /public/forgot-password
          - type: consent
            path: /oauth/consent
          - type: verification
            path: /oauth/verification
          - type: logout-confirm
            path: /oauth/logout-confirm
        # 该前端若被用作异常页承载方（默认前端或显式指定），必须实现此路径
        error-path: /auth/error
        status: DRAIN
```

字段约束：`app-id` 匹配 `[a-z][a-z0-9-]{0,63}` 且全局唯一；非默认 `origin` 必须是显式登记的公开 HTTPS origin；`base-path` 是以 `/` 开头的路径模板，`{tenant}` 占位符可选且最多出现一次（默认 `/tenant/{tenant}`）；非根模板不以 `/` 结尾，所有普通段只允许安全 path 字符；`pages.type` 非空、唯一且 ⊆ 已知页面集合；`pages.path` 是模板之后的绝对路径，只允许安全 path 段，不得包含 query、fragment、`..` 或保留的 `tenant` 段；`error-path` 是 origin 下的绝对路径（不含 query / fragment / `{tenant}`），省略时按 `/auth/error`，非法值启动期 fail-closed；`status ∈ {ACTIVE, DRAIN}`。不含 `{tenant}` 的模板不追加租户段，该前端必须自行保证每个已声明页面有可信租户投影来源。

**2026-10-11 补充（异常页路径去写死）**：受控异常页路径从解析逻辑中的硬编码 `/oauth/error` 改为**登记项字段**
`error-path`（默认 `/auth/error`）。异常页默认仍由默认前端承载（与租户绑定无关），因此"异常页只在某个前端存在"不会把用户送到
不存在的地址；调用方已知用户所在前端时可用 `InteractionFrontendRegistry#errorUrl(appId, errorCode, tenant)` 指定承载前端
（未登记或 `DRAIN` 回退默认前端）。一旦某前端被用作承载方，该前端必须实现对应路径：`spark-user-web` 已实现 `/auth/error`，
`platform-web` 接入时按本字段声明并实现。运营细节见 [../deploy/README.md](../deploy/README.md)。

**2026-10-11 补充（无租户公共页命名统一）**：无租户公共页统一走 `/auth/**`——受控异常页 `spark-user-web` 路由由
`/oauth/error` 改为 **`/auth/error`**，顶层退出确认兜底页由 `/oauth/logout-confirm` 改为 **`/auth/logout-confirm`**
（租户确认页仍是 `/tenant/:tenant/auth/logout-confirm`，由登记项 `pages[logout-confirm].path` 决定；无可信 client 时框架使用内置内联确认页）。
租户认证页保持 `/tenant/{tenant}/auth/**` 不变。异常页刻意不带租户段：租户未知（未登记 client、绑定未发布、交互记录已过期）时仍必须能渲染。
`platform-web` 的页面路径仍由自身登记项声明（示例中的 `/oauth/*` 是它自己的路由族，不影响本约定），但其 `error-path` 若沿用默认值即须实现 `/auth/error`。

**能力所有权（重要，已决策）**：本模型**只描述交互页落在哪个前端**，不描述认证方式能力——既不定义服务端具备哪些能力，也不声明某前端支持或缺少哪些能力。对页面而言认证方式是**运行期输入**：登录与验证所需的方法与开关随交互载荷和租户策略投影下发（其定义见[边界计划](025-tenant-auth-management-boundary-plan-20261007.md)）；主体级能力查询接口属管理台（见 §5.2）。本计划不定义、不转发、不校验能力。

因此"`platform-web` 不做 Passkey"由**配置纪律**承担，不进入模型：绑定该前端前，确认该租户 `allowed_login_methods` 不含 `passkey`（且验证策略不含 `WEBAUTHN`）。理由：① 若策略未启用，就没有可供过滤或拦截的对象，字段没有消费者；② 新增字段会成为与租户策略并行的第二处声明，两者冲突时无法判定以谁为准；③ `platform-web` 未实现 Passkey UI，用户不会看到入口，也不会失败，后果是"策略与事实不一致"而非报错。

多域形态下 `origin` 不再都是 `browser-origin` 的子域：第二个前端以独立公开 HTTPS origin 显式登记（见 §6.3）。

### 4.2 租户绑定（DB，平台管理员）

建议新增脚本 `0052-tenant-interaction-frontend-{kingbase,mysql}.sql`，并登记到 `scripts/sql/spark-iam-migration/execution-manifest.json`：（旧脚本集已废弃）

```sql
CREATE TABLE IF NOT EXISTS tenant_interaction_frontend (
  id BIGINT NOT NULL PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  frontend_app_id VARCHAR(64) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  published_version INTEGER NULL,
  version INTEGER NOT NULL DEFAULT 0,
  created_at TIMESTAMP NULL,
  updated_at TIMESTAMP NULL,
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
  CONSTRAINT uk_tenant_interaction_frontend_tenant UNIQUE (tenant_id)
);
```

表只存 `app-id`，不存 URL 与 origin；管理权仅平台管理员（登录页落点属钓鱼风险面，不开放租户自助）。缓存沿用租户行缓存范式：独立前缀 + 租户注销时按 `前缀:租户:*` 清理。

已决策：**绑定粒度仅租户级**（不做应用/client 级覆盖）；**管理界面纳入本期**——前端登记表为部署级 Nacos 配置，管理台只读展示（含 origin、basePath、契约版本、状态与默认项标记），租户绑定由平台管理员编辑并保留发布版本与审计。

### 4.3 解析顺序与失败语义

| 情况 | 行为 |
| --- | --- |
| 租户无绑定（NOT_FOUND） | 使用 `default-app-id` |
| 前端登记项为 `DRAIN`（运维显式退场该前端） | 使用 `default-app-id`；必须显式写状态，不走异常路径 |
| 绑定状态为 `DISABLED`（运维显式停用该租户绑定） | 使用 `default-app-id`；必须显式写状态，不走异常路径 |
| 绑定 `PUBLISHED` 且登记项 `ACTIVE`，但 `app-id` 未登记 | fail-closed + 告警，不回退默认 |
| `app-id` 已登记但该页不在 `pages.type` | fail-closed + 告警 |
| 交互类型不在前端登记契约内（例如账号选择） | 通过租户校验后返回 `null`，保留框架原交互响应行为；业务侧不维护静态页面地址 |
| `origin` 非法或非公开 HTTPS | 启动已阻断；运行期兜底同样拒绝 |

表中只定义**落点选择**的失败语义；位于其之前的既有校验（`client_id` 缺失时不下发外部页面地址、由框架内置行为渲染，client/策略/租户归属校验失败时的 `invalid_request`）保持不变，其租户语义见[边界计划](025-tenant-auth-management-boundary-plan-20261007.md) §5.2，本计划不改动、不重述。

页面地址由唯一入口拼装：`origin + base-path({tenant} 可选模板) + pages[type].path`；`ApplicationProvisioningPolicy#tenantPageUrl` 改为调用同一入口，禁止再自行拼接。

绑定操作的人工前置检查（写入发布 Runbook，见 §8.4）：绑定到 `platform-web` 前，确认该租户 `allowed_login_methods` 不含 `passkey`、验证策略不含 `WEBAUTHN`；特别禁止"`allowed_login_methods` 仅含 `passkey`"的租户绑到该前端——那会导致该租户无任何可登录方式。

### 4.4 与 issuer 相关约束

登记与绑定只影响交互页落点：`issuer`、BFF 回调、Passkey 信任链、Discovery、验签全部不变。这也意味着共存期**不需要**改动 `apollo.deployment` 三属性。

### 4.5 认证页公开数据面的同源代理要求（2026-10-31 补充）

公开认证页运行期消费两类授权服务数据：`GET /{tenant}/auth/login/policy`（含 appearance 品牌投影）与
`GET /public/auth-assets/{id}`（受控二进制，`immutable` 长缓存）。两者的安全模型都假设**与认证页同源**：

- 资产的 `Content-Security-Policy: sandbox` / `nosniff` 与"同源受控资产"前提（前端 appearance 解析只接受
  `/public/auth-assets/` 前缀）以同源部署为默认形态；
- 公开 policy 接口 `no-store`、无 CORS 头，**跨源浏览器直调会被 CORS 拦截**。

因此对**所有登记前端**（含未来第三方落点）的部署契约是：

1. 认证页前端必须经**同源反代**访问 policy 与资产（如 nginx `location /public/auth-assets`、
   `/{tenant}/auth/login/policy` 反代到授权服务器），浏览器侧不感知授权服务器 origin；
2. 若某前端确需跨源直调（无法同源代理），必须由网关/授权服务器显式增加 CORS 白名单，并同步评审
   `spark-iam-server/docs/architecture/application-capability-management/租户认证页品牌与样式定制设计.md`
   §5.2 的钓鱼防护假设——默认不开放；
3. 前端跳转传输层允许"同源同应用走 SPA 路由、跨源顶层导航"（`interaction-soft-nav`），该优化不改变
   本节同源代理要求，也不改变 location 由服务端解析的契约。

## 5. 交互页契约 v1

### 5.1 路由（形状由本计划固定，运行语义按边界计划）

- 登记项可以为已知页面类型的非空子集声明 `path`：`login`、`register`、`forgot-password`、`consent`、`verification`、`logout-confirm`；未声明的页面在该前端不可用。
- 页面 URL 是否带租户段由登记项 `base-path` 模板声明：`{tenant}` 是唯一可选占位符。默认管理端前端配置 `base-path: /tenant/{tenant}`、`path: /auth/login`，因此保持既有 `/tenant/:tenant/auth/login` 路由。
- 例如 `base-path: /auth-center/{tenant}`、`type: login`、`path: /oauth/login` 解析为 `/auth-center/:tenant/oauth/login`；`base-path: /auth-center` 或 `/` 则不追加租户段，`path: /login` 解析为 `/auth-center/login` 或 `/login`。
- 无可信 `client_id` 或前端未承接时由框架内置行为处理（退出确认使用内联 HTML 确认页），不再有全局兜底确认页配置

`ACCOUNT_SELECTION_REQUIRED` 不在契约 v1 页面名集合内（2026-10-11 决策）：租户解析器在通过 client、策略与租户归属校验后，对未承接的交互类型返回 `null`，由框架保留原交互响应行为；框架静态页面配置（`spark-iam.authorization-server.pages.*`）已移除，契约 v1 不新增 `account-selection` 页面名，租户前端登记表不承担账号选择页；客户端的 client、策略与租户归属校验失败仍保持 `invalid_request`。

**先分清两件不同的事**：

- **resolver 需要租户**：它的用途是**决定页面落在哪个前端**（登记表 + 租户绑定查找），与"是否把租户写进 URL"无关。即使 URL 里没有租户段，解析器仍然要 tenant 来做落点选择。
- **页面 URL 是否需要租户段**：这才是下面评估的问题。

**URL 里是否保留 `{tenant}` 段**：默认保留，因为它提供了交叉校验点和租户投影定位。对**带 interaction 的页面**（login/consent/verification），租户段本质上是**冗余信息 + 交叉校验点**——服务端可从交互反查租户与 client，前端也能从 `GET /oauth/interactions/{id}` 载荷的 `tenantSlug` 拿到租户，因此"跳转认证页"这件事本身确实不需要把租户写进 URL。但对**无 interaction 的页面**（注册、忘记密码），授权事务不存在，租户必须有来源：它们的策略接口本身就是租户维度（`/{tenant}/registration/policy`、`/{tenant}/auth/login/policy`）。

**租户段的运行期职责是"租户维度投影查询键"**：页面靠它取租户维度的公开投影（策略与品牌，如 `/{tenant}/auth/login/policy`、`/{tenant}/registration/policy`）。投影的字段、内容与治理不在本计划定义——策略与接口语义见[边界计划](025-tenant-auth-management-boundary-plan-20261007.md)，品牌投影见[品牌与样式定制设计](../architecture/application-capability-management/租户认证页品牌与样式定制设计.md)。需注意品牌只是投影中较重的一块而非唯一，因此不能把它当作"品牌专用键"，否则会误判为可以去掉租户段。

推荐保留租户段的依据：① 注册/找回必须自带租户来源；② 首屏品牌与策略现在与交互加载**并行**取（外壳用路由租户取 `appearance`，页面用 query 的 `interaction_id` 取交互），去掉租户段可能把它们变成串行；③ 交叉校验点消失（前端比对路径租户与 `interaction.tenantSlug`，`invalid_interaction` 就少一道发现错配的机会）；④ 已发布入口 URL 的兼容性。

对确实不需要 URL 租户段的前端（例如只承载交互型页面，或产品已提供其他可信租户来源），契约 v1 允许 `base-path: /`、`/auth-center` 等无占位符模板；此时服务端只做落点选择，不再追加 `/tenant/{tenant}`。若该前端同时声明注册或找回页，必须在接入前证明并验收其租户投影来源；不能证明时，应继续使用含 `{tenant}` 的模板。

因此契约 v1 的统一拼装形状是：`base-path({tenant} 可选模板) + configured-path`。是否写租户段、字面前缀是否叫 `/tenant`、是否叠加应用挂载段（如 `/auth-center`），由前端登记表声明。页面级 `configured-path` 可按前端路由命名，但只能从登记表精确声明，不能由请求参数决定。`base-path` 重复 `{tenant}` 会在启动期 fail-closed。

本节只固定**路由形状与版本**（供注册表与解析器使用）；租户身份从哪来、如何校验、请求走哪个模块、错误如何恢复，一律以[边界计划](025-tenant-auth-management-boundary-plan-20261007.md) §5.1–§5.2 为准。

### 5.2 接口与同源反代

- 每个前端 origin 必须把 `/api`、`/oauth`、`/public` 反代到同一授权服务器，保持浏览器同源，避免改动 CORS、`SameSite` 与 CSRF 语义。**这是落点模型对前端的唯一接口层要求。**
- **管理台专属接口不在新前端契约内**：`platform-web` 不承载管理台，不放行也不使用 `/bff/**`、`/admin/**`（含 `GET /admin/personal/verification-credentials/capabilities` 等主体级能力查询）。这些接口属 `spark-user-web` 管理面，是否反代按前缀精确收窄，不作为新前端的能力依据。
- 各接口的路径、语义、请求矩阵与租户一致性规则以[边界计划](025-tenant-auth-management-boundary-plan-20261007.md) §5.1–§5.2 为准；品牌投影字段以[品牌与样式定制设计](../architecture/application-capability-management/租户认证页品牌与样式定制设计.md)为准。本计划只登记"该前端实现同一套契约版本"，不重述清单。

### 5.3 契约版本与形状级测试

本计划只要求：两个前端共享同一套**形状级**测试——登记表声明的每个 `pages.type/path` 在前端路由中存在、`contract-version` 与前端实现一致、`base-path` 的 `{tenant}` 模板替换和 `pages[type].path` 拼装正确。行为级测试（交互接口调用与错误码、租户一致性、一次性凭据处理等）按边界计划与品牌设计各自的验收执行。契约形状变更必须同时更新登记表 `contract-version` 与形状级测试。

## 6. 部署形态与跨域影响

| 形态 | 优点 | 代价 |
| --- | --- | --- |
| 同 origin + 路径前缀 | cookie/SSO/Passkey/CORS 全不动，切换风险最低 | 两个 SPA 共用一个 origin，反代与 SPA `basePath` 需配置 |
| 不同子域 | 部署与版本独立 | 需要父域 SSO cookie；Passkey `rpId` 必须上提为注册域 |
| platform-web 直接接替 `browser-origin` | 终态最干净 | 需同步 BFF 回调、`post-logout-redirect-uri`、Passkey origins 与管理台落点 |

#### 6.1 同 origin 路径前缀 vs 子域：差异与影响

| 维度 | 同 origin + 路径前缀 | 不同子域 |
| --- | --- | --- |
| 页面地址 | `https://iam.example.com/auth-center/tenant/{t}/auth/login`；SPA 需配 `base` 与路由 base | `https://platform.example.com/tenant/{t}/auth/login` |
| SSO 会话（`SPARK_IAM_SSO`） | 天然共享（同一 host） | **不共享**：框架 SSO cookie 只写 `Path/Secure/HttpOnly/SameSite`，不写 `Domain`（`SsoSessionCookieService#header`），因此是 host-scoped；同一用户在管理台与 platform-web 之间会被要求各自登录，除非另立"SSO cookie 支持 Domain"的变更 |
| BFF 会话 cookie（`__Host-apollo-bff`） | 兼容：`__Host-` 要求 `Path=/`、无 `Domain`、`Secure` | 每个子域各一份 host-scoped cookie，无法跨域复用（`__Host-` 明确禁止 `Domain`） |
| CORS / SameSite | 不需要（浏览器始终同源） | 若不做同源反代，则必须开 CORS + 凭据 + `SameSite=None; Secure`，并扩大 CSRF/Origin 校验面 |
| Passkey | `rpId` 天然等于该 host，`origins` 只需一条 | `rpId` 必须上提为两个 origin 的共同可注册后缀；**改 `rpId` 会使既有凭据全部失效**，`origins` 需追加 |
| 落点登记 | 使用 `browser-origin` 或其子域 origin | 显式登记公开 HTTPS origin |
| 部署与回滚 | 两个 SPA 共用一个 origin/nginx，按前缀分流；回滚耦合在同一入口 | 独立域名、证书、发布与回滚，隔离更强 |
| 浏览器安全边界 | 共享 origin：localStorage/sessionStorage 与 Service Worker scope 共享，XSS 横向面更大 | 独立 origin，存储与权限边界天然隔离 |
| dev/test 落地 | 低：现有单主机名 + nginx location 分流即可 | 需要额外主机名解析与证书（当前是 `spark-user-web.apollo-dev.svc.cluster.local` 这类单一 svc 主机名） |

本节结论已在 2026-10-10 被实际情况推翻并取代：两个前端分开发版、域名不一致，因此按 §6.3 采用**多 origin 形态**。本节表格保留为差异与影响依据，其中"Passkey 需要上提 `rpId`"一项因 §6.3 第 5 条（Passkey 仅由 `spark-user-web` 前端提供）而不适用于当前范围。

#### 6.2 什么时候确实需要子域

子域不是"更高级的形态"，只在以下刚性需求出现时才选；其余情况路径前缀更省：

1. **独立交付与故障域**：`platform-web` 由不同团队/仓库/流水线交付，需要独立发布、独立回滚、独立限流，且不能与 `spark-user-web` 共享同一个 nginx 入口（路径前缀下一次错误 location 会同时影响两个前端）。
2. **独立域名与网络策略**：需要独立证书、独立 WAF/CDN、独立安全组或独立备案主体；或不同品牌要求对外域名不同。
3. **安全边界不同级**：一个前端面向大量外部用户且内容复杂，另一个是高权限管理台，需要浏览器存储、Service Worker scope、CSP 策略彼此隔离（独立 origin 才做得到）。
4. **终态就是独立域名**：如果 `platform-web` 会长期以自己的域名存在（而不是接替现有域名），那么一开始就上子域，避免"先路径前缀、后拆子域"的二次迁移。
5. **既有路径不可动**：`browser-origin` 根路径已被其他站点占用，或现有认证页路径已被外部文档/邮件/第三方对接引用而不能加前缀。

选择子域必须同时接受三件事：

- **Passkey `rpId` 上提到注册域**（如 `example.com`），并在 `tenant_passkey_config.origins` 追加新前端 origin；这会**作废既有凭据，用户需重新绑定**，且必须在上线试点前完成。
- **SSO 会话不共享**：cookie 无 `Domain` 且按 host 存储，用户在两个前端之间会被要求各自登录；若要共享，需先做"SSO cookie 支持 Domain"的框架变更（SSO cookie 名不带 `__Host-` 前缀，具备可行性），代价是重新评估 `SameSite`/CSRF 面。
- **登记公开 HTTPS origin**：新前端必须进入 `apollo.interaction-frontends`，缺少登记会让落点解析 fail-closed。

反之，若 `platform-web` 只是同一域名下的另一个 SPA、由同一流水线交付、终态仍是同一域名，则路径前缀形态在共存期与终态都不需要动 Passkey、SSO 与 BFF cookie。

三个判定问题：① `platform-web` 是否会被外部用户以独立域名直接访问？② 是否必须与 `spark-user-web` 独立发布/独立回滚？③ 终态是否保留独立域名？三问皆"否"选路径前缀；任一为"是"选子域，并按上述三项提前处理。本项目按②③命中（分开发版、域名不一致），已选多 origin（§6.3）。

#### 6.3 已定形态：两个前端分开发版、域名不一致（多 origin）

2026-10-10 确认：`spark-user-web` 与 `platform-web` 分开发版且域名不一致，因此采用**多 origin 形态**（登记表每项一个 origin），并接受以下约束：

1. `apollo.deployment.browser-origin` 只保留一个值：给"管理台/BFF 所在的前端"（决策 5 要求管理台落点恒等于该 origin）。issuer 是同 origin 下的授权服务上下文（例如 `${browser-origin}/api/authorization-server`），BFF 回调与 `post-logout-redirect-uri` 挂在该上下文之后；另一个前端以自己的 origin 出现在登记表中。
2. 第二个前端的公开 HTTPS origin 必须显式登记；未登记、形状非法或非 HTTPS 时落点解析 fail-closed。部署契约不再维护额外可信域后缀。
3. 每个前端各自负责把授权服务公开上下文（issuer path）、`/oauth`、`/public` 反代到同一授权服务器；issuer 仍需与 `${browser-origin}` 同源（`dynamic-issuer=false`，Host 不影响 `iss`）。
4. SSO 会话按域独立：cookie 无 `Domain`、按 host 存储，用户在不同域的前端之间会被要求各自登录。同注册域时可通过"SSO cookie 支持 Domain"的框架变更共享（SSO cookie 名不带 `__Host-` 前缀，具备可行性）；**不同注册域无法共享，属接受项**。
5. **Passkey 只由 `spark-user-web` 前端提供**，服务对象包含 `master` 租户和确有 Passkey 配置的业务租户；`platform-web` 永不提供 Passkey 登录或 Passkey 附加验证。该事实**不由多前端模型表达**：登记表不声明能力缺口。`tenant_passkey_config` 的 origin 只能指向 `spark-user-web` 域（`rp_id` 默认取 `browser-origin` 的 host，`origins` 默认取 `browser-origin`），**不上提 `rpId`、不重绑既有凭据、不向 `origins` 追加平台域**。业务租户被绑定到 `platform-web` 的页面不会有 Passkey 入口；需要使用 Passkey 时必须进入 `spark-user-web` 统一认证前端，这是产品边界而不是故障。
6. 能力与前端无关：解析器与登记表都不参与认证方式计算（登录方式由 `tenant_login_policy` 决定；主体级附加验证能力查询属管理台接口，见 §5.2）。本计划不定义、不转发、不校验能力，也不纳入能力口径讨论。
7. 租户映射：`master` 租户（管理台 BFF 客户端）绑定 `spark-user-web`；业务租户的业务统一登录可绑定 `platform-web`。需要 Passkey 的业务租户仍以 `spark-user-web` 作为唯一 Passkey 认证前端；绑定粒度保持租户级，无需 client 级覆盖。
8. 绑定操作的人工前置检查（写入发布 Runbook）：绑定到 `platform-web` 前必须确认该绑定页面无需承载 Passkey；已启用 Passkey 的业务租户在该前端看不到入口，应引导到 `spark-user-web` 完成 Passkey。服务端不做自动拦截，也不引入能力声明字段。

#### 6.4 Passkey 支持边界与域名拓扑

结论：**业务租户需要 Passkey；`spark-user-web` 是唯一提供 Passkey 登录和 Passkey 附加验证的前端；`platform-web` 不提供 Passkey。** 多前端登记表继续保持能力无关，`tenant_passkey_config.origins` 仍是租户 Passkey 可用 origin 的唯一业务来源。

业务租户启用 Passkey 时，`tenant_passkey_config` 的 `rp_id` 与 `origins` 只能表达 `spark-user-web` 的浏览器 origin；不得为 `platform-web` 追加 origin，也不得为跨前端共用而上提 `rp_id`。业务租户被业务页面绑定到 `platform-web` 时，该页面没有 Passkey 入口；需要注册、登录或附加验证时，用户必须进入 `spark-user-web` 统一认证前端。这是预期产品边界，不是解析失败。

管理台终态继续留在 `spark-user-web` / `browser-origin`，不迁移到 `platform-web`。因此不存在“先迁移管理台，再重绑 Passkey”的阶段；Passkey 与管理台共用同一浏览器 origin，是最小凭据重绑面。


## 7. 分阶段实施

| 阶段 | 改动 | 验证 | 门禁 | 回滚 |
| --- | --- | --- | --- | --- |
| M0 配置契约收敛 | 引入 `ApolloDeploymentProperties` + `DeploymentContract` + 校验器；BFF 消费点改注入契约并删除两个 URI 字段；YAML 全量改引用；删除废弃配置（见 §8.1） | 单测：契约构造/校验；本地启动；启动日志确认 issuer 与 Discovery 一致 | 启动校验全绿；本地登录冒烟 | 回滚 Nacos 版本 + 重启（不涉 DB） |
| M1 前端登记表上线 | 新增 `apollo.interaction-frontends`，仅登记 `spark-user-web`，无租户绑定 | 单测：解析顺序与 fail-closed 分支；本地登录/Consent/失败分支 | 行为与今天逐项一致（回归清单） | 删除配置项 + 重启 |
| M2 `platform-web` 对接契约 v1 + 管理界面 | 显式登记第二个公开 HTTPS origin（**不新增**可信域后缀，**不改** `tenant_passkey_config`）；前端实现路由 + 接口 + 同源反代（含授权服务上下文代理）；共享契约测试通过；先登记为 `DRAIN`；管理台提供登记表只读页与租户绑定编辑页（平台管理员） | 契约测试；手工访问 `DRAIN` 前端不影响解析；管理界面读写与审计 | 契约测试全绿；解析仍走默认前端；绑定写入有审计 | 移除登记项、隐藏管理入口 |
| M3 业务租户试点绑定 | 用管理界面绑定内部/试点业务租户（`master` 租户保持 `spark-user-web`）；观测落点解析失败计数与告警 | 试点租户页面落到目标前端并能完成登录提交；确认 `platform-web` 页面无 Passkey 入口；需要 Passkey 的业务租户在 `spark-user-web` 验证 ceremony（业务回归按边界计划） | 观测窗口内无落点 fail-closed 告警；Passkey 前端边界符合产品预期 | 通过管理界面改回未绑定（`default-app-id`） |
| M4 业务租户全量切换 | 业务租户全量绑定 `platform-web`；`spark-user-web` 继续承载管理台、`master` 租户和唯一 Passkey 前端；更新部署文档与 runbook | 全租户抽检落点正确、无错配；抽检启用 Passkey 的业务租户只能在 `spark-user-web` 完成 ceremony | 无落点 fail-closed 告警；无租户落在错误前端；Passkey 入口无跨前端泄漏 | 绑定回退到 `default-app-id` |
| M5 管理台终态守护 | **不迁移**：管理台、默认前端和唯一 Passkey 前端继续留在 `spark-user-web` / `browser-origin`；禁止为 `platform-web` 追加 Passkey origin 或上提 `rp_id` | 变更评审检查 `browser-origin`、默认登记项、`tenant_passkey_config.origins` 三者关系 | 任何拆分迁移提案必须另立方案并重新评审 Passkey 凭据与安全边界 | 不适用 |

### 本轮收敛结论（2026-10-10）

`025-tenant-auth-management-boundary-plan-20261007.md` 继续拥有租户身份解析、请求边界、注册/找回事务、失效恢复和多租户验收；本计划只拥有部署前端落点与部署级配置。两者不存在实现冲突：前端工程从同工程拆为独立工程后，请求矩阵与租户一致性校验仍由边界计划约束，页面 URL 只由本计划的登记表和租户绑定决定。

本轮已把 Apollo 实际消费的 SSO 硬上限合并进 `ApolloDeploymentProperties`；SparkIAM `SsoSettings.HardLimits` 没有 Apollo 以外真实调用点，因此候选部署配置不再声明 `spark-iam.sso.hard-limits`；框架默认模型保留在 spark-iam 仓库，未做修改。额外可信域与 HTTP redirect 主机名单已删除。

## 7.1 当前仓库执行状态

| 范围 | 当前状态 |
| --- | --- |
| M0 | 已在 `shared-kernel`、`user-web-bff`、`authorization-server` 内实现 `DeploymentContract`、Spring 装配与启动校验；废弃地址键只保留在启动器拒绝清单与历史文档中。已完成模块测试/编译；本机 Nacos 配置已同步，等待 `local` 激活后的启动与浏览器验收。 |
| M1 | 部署级 `apollo.interaction-frontends` 已支持 `pages: [{ type, path }]`；`temp/apollo-user-iam.yaml` 已完整同步到本机 Nacos，等待 `local` 演练回填证据。 |
| M2 | `platform-web` 未创建；但 `tenant_interaction_frontend`、管理 API、审计/乐观锁与 `spark-user-web` 临时管理页已完成，便于先维护默认前端与后续绑定。 |
| 页面契约 | URL 按 `origin + base-path({tenant} 可选模板) + pages[type].path` 拼装；`type` 先精确映射 `InteractionPage`，`path` 按前端实际路由声明，可为 `/auth/login` 或 `/oauth/login`。 |
| 外部依赖 | 本机 Nacos 与本地 0052 已同步；授权服务日志路径为 `logs/apollo-user-center.log`；`bootstrap-local.yml` 未激活演练。目标环境 Nacos、真实多实例缓存、多域反代、`platform-web` 路由/代理、端到端登录/注册/找回/Consent 均未验证。 |
| 本轮配置收敛 | `sso.hard-limits` 已进入 `apollo.deployment` 统一模型；额外 `trusted-domains` 与旧 `apollo.trusted-domains` 前缀删除。候选 YAML 与部署文档已补充多前端示例和逐属性契约。 |

发布顺序约束：删除登记项前必须先解除绑定（否则绑定变孤儿 appId，按 fail-closed 拒绝）。回滚时先回配置、再回绑定。

## 8. 变更清单

### 8.1 配置（Nacos）

- 新增：`apollo.deployment.{browser-origin,internal-base-uri,issuer,sso.hard-limits}`、`apollo.interaction-frontends.*`。
- 改引用：见 §3.5 表格。
- 删除：`web-issuer`、`server-issuer`、`server-internal-base-uri`、`dynamic-issuer`、`apollo.authorization-server.issuer`、`spark-iam.bff.frontend-base-uri`、`spark-iam.bff.admin-api-base-uri`、`spark-iam.bff.tenant-context-signing-secret`、嵌套 `spark-iam.bff.cookie.*`。
- 待确认：`spark-iam.webauthn.*`、`spark-iam.passkey.{challenge-ttl,timeout}` 的层语义标注。
- 安全项：`spark-iam.oauth2.clients.master.client-secret` 必须只存在于 Nacos 加密配置，不进入仓库。

### 8.2 数据库

- `0052-tenant-interaction-frontend-{kingbase,mysql}.sql`（含 precheck/postcheck 与幂等约束），同步 `execution-manifest.json`。

### 8.3 代码（本方案实现阶段）

- `authorization-server`：`ApolloDeploymentProperties`、`DeploymentContractConfiguration`、`ApolloDeploymentContractValidator`、`InteractionFrontendRegistry`、`TenantFrontendBindingQuery`（缓存优先）、`TenantInteractionPageUrlResolver` 改造、`ApplicationProvisioningPolicy#tenantPageUrl` 收敛、`MasterBffClientUriReconciler` 启动对账、`IamSignKeyServiceImpl`/`ApolloSigningKeyConfiguration` 改读契约；**不新增任何能力声明或能力过滤逻辑**。
- `shared-kernel`：`DeploymentContract` 值对象。
- `user-web-bff`：`BffProperties` 删除 `frontendBaseUri`/`adminApiBaseUri` 字段；`BffResponseAssembler`、`BffLogoutApplicationService`、`BffRuntimeConfiguration` 改为注入 `DeploymentContract`。

### 8.4 文档与前端

- 更新：`docs/deploy/README.md`、发布单命名对应的新发布单；历史部署可信域 Runbook 只保留为历史记录。
- 前端：`spark-user-web` 的 `VITE_APP_TRUSTED_HTTP_REDIRECT_HOSTS` 标注为前端自身额外限制；管理台新增前端登记表只读页与租户绑定编辑页（平台管理员，含发布版本与审计）；`platform-web` 按契约 v1 实现并接入灰度。

## 9. 验收与证据边界（仅覆盖本计划范围）

多租户多应用端到端验收不在此处重复定义，见[边界计划](025-tenant-auth-management-boundary-plan-20261007.md) §6 Phase 5、§7 验证矩阵、§9 完成标准；本计划只在其上追加"跨两个部署前端"这一维度。

| 级别 | 证据 |
| --- | --- |
| 静态 | 配置项引用检查（无字面重复）、契约类与校验器单测、架构测试（共享值对象无 Spring 依赖） |
| 编译 | `mvn -pl authorization-server,user-web-bff -am` 编译与定向测试 |
| 本地 HTTP | 落点解析的三类分支（未绑定 / 已绑定 / 不可信）与 fail-closed 表现；页面能落到目标前端并能完成一次登录提交（不覆盖业务回归） |
| 配置语义 | `spark-iam.webauthn.challenge-ttl`（handler 层）与 `spark-iam.passkey.challenge-ttl`（策略层）各调整一次并实测生效范围，结论写回配置注释与本文档 |
| 管理界面 | 登记表只读字段完整；绑定编辑覆盖 `DRAFT/PUBLISHED/DISABLED` 与审计；非平台管理员不可访问 |
| Passkey 落点 | 绑定到 `platform-web` 的租户，其登录页与验证页均不出现 Passkey 入口（配置纪律的结果）；不重复管理端 Passkey 业务回归（见边界计划与 Passkey 发布文档） |
| 能力无关性 | 前端登记表与解析器均不含认证方式字段；无论租户绑定哪个前端，公开投影的登录方式/验证方式完全一致（由租户策略与服务端能力决定） |
| 真实环境 | 试点租户页面落到目标前端；观测窗口内落点解析 fail-closed 告警为空（业务端到端回归按边界计划执行） |

不得以本地结果替代目标环境验收；不得在证据中省略 fail-closed 分支的实测。

## 10. 决策记录与未决项

### 10.1 已决策（2026-10-10；2026-10-11 修订）

| 决策项 | 结论 |
| --- | --- |
| 绑定粒度 | **仅租户级**；不实现应用/client 级覆盖 |
| 绑定异常语义 | **fail-closed + 告警**；仅显式 `DRAIN`（登记项退场）或 `DISABLED`（绑定停用）回退 `default-app-id` |
| `issuer` 取值 | 与 `${browser-origin}` 同源；issuer path 即授权服务上下文，可为 `/api` 或 `/api/<service>`；非法上下文阻断启动 |
| 管理台落点 | **恒等于默认交互页前端 origin，且终态不迁移到 `platform-web`**；因此删除 `spark-iam.bff.frontend-base-uri`，`browser-origin` 变更时管理台必须同批切换 |
| `challenge-ttl` 层语义 | 按建议执行：以实测确认 `spark-iam.webauthn.challenge-ttl`（handler 层）与 `spark-iam.passkey.challenge-ttl`（策略层）的生效范围，并在配置注释与文档中标注层语义 |
| 管理界面 | **属于本期交付**：登记表只读展示 + 租户绑定平台管理员编辑（含发布版本与审计） |
| 部署形态 | **多 origin（两个前端分开发版、域名不一致）**：登记表每项一个 origin；`browser-origin` 归管理台/BFF 所在前端；第二个域须显式加入可信后缀；SSO 会话按域独立 |
| Passkey 归属 | **业务租户需要 Passkey，但仅 `spark-user-web` 统一认证前端提供**；`platform-web` 的业务统一登录不提供 Passkey 登录与 Passkey 附加验证。Passkey 不跨域，`tenant_passkey_config` 只表达 `spark-user-web` origin，既有凭据无需重绑 |
| 配置分组与命名 | 保持 `apollo.deployment` 表达唯一部署地址事实，`apollo.interaction-frontends` 表达可多行的交互前端登记；代码概念继续用 `Frontend`，不改成更宽泛的 `External`，避免把第三方系统、外部 IdP 或任意外链混入交互页落点模型 |
| 能力所有权与前端边界 | **多前端模型不表达能力**：认证方式对页面是运行期输入（随交互载荷与租户策略投影下发，见边界计划）；主体级能力查询属管理台接口。"`platform-web` 不做 Passkey"由产品边界和配置纪律承担，不进入模型；前端登记表无需能力字段（详见 §6.4） |

| 前端与租户对应 | `master` 租户（管理台 BFF 客户端）→ `spark-user-web`；业务租户的业务统一登录可绑定 `platform-web`；业务租户的 Passkey 只能通过 `spark-user-web` 完成。由租户级绑定表达，无需 client 级覆盖 |
| 新前端接口面 | `platform-web` 只依赖租户认证页接口（反代 `/api`、`/oauth`、`/public`）；**不放行、不使用管理台专属接口**（`/bff/**`、`/admin/**`，含主体级能力查询 `/admin/personal/verification-credentials/capabilities`）。因此服务端能力口径与该前端无关，本计划不纳入该项讨论 |

### 10.2 已关闭的历史未决项（2026-10-11）

1. 业务租户是否需要 Passkey：需要。但 `spark-user-web` 是唯一 Passkey 前端，`tenant_passkey_config` 只登记该前端 origin；`platform-web` 不追加 Passkey origin，也不上提 `rp_id`。
2. 管理台是否随终态迁到 `platform-web`：不迁移。管理台继续使用 `apollo.deployment.browser-origin` 指向的 `spark-user-web`，不保留迁移阶段或兼容双落点。

### 10.3 已识别风险

1. 多 origin 下 SSO 会话不共享（框架 SSO cookie 无 `Domain`），同一用户在管理端与业务前端之间会被要求各自登录；属已接受的现状，如需共享须另立"SSO cookie 支持 Domain"变更。
2. 第二个前端必须显式登记为公开 HTTPS origin，遗漏会让落点解析 fail-closed。
3. 管理界面若允许修改绑定而无发布/审计约束，会把钓鱼风险面的控制权前移到操作界面；必须复用品牌配置的发布与审计模式。
4. **能力不再由模型自动拦截**：模型不拦"租户启用 passkey 却被绑到 `platform-web`"，后果是策略与事实不一致（用户看不到入口、不报错）；唯一需严防的是"`allowed_login_methods` 仅含 `passkey`"的租户被绑到该前端——会导致无可用登录方式，已列入 §4.3 的人工前置检查。凭据本身不会失效，切回管理端后仍可用。
5. `master` 前端的展示 preset：当前外壳对 `isMasterTenant(tenant)` 走本地 preset、不取服务端品牌投影。迁到 `platform-web` 时应把它变成展示配置或统一走服务端投影，避免两个前端各写一份 `master` 特例（属展示分支，不得参与安全编排，见边界计划 §4.4）。

## 11. 与现有文档的关系

- 本文档在 [品牌与样式定制设计](../architecture/application-capability-management/租户认证页品牌与样式定制设计.md) 的"运行时不改页面归属"边界上，新增"页面归属可配置但不改协议"的部署级结论；品牌配置仍不参与页面解析。
- 本文档替代 [部署可信域计划](016-passkey-rp-config-and-trusted-domain-plan.md) 中 `web-issuer` 作为唯一主域声明的命名部分，并取代其额外可信域与 Apollo HTTP redirect 主机名单契约。
- **多租户职责归[租户认证与管理端边界计划](025-tenant-auth-management-boundary-plan-20261007.md)**：租户身份解析、租户一致性校验、请求边界与路由矩阵、注册/找回事务闭环、失效交互恢复、多租户多应用端到端验收。本文档只在其上增加"页面落在哪个前端"与"部署级地址/issuer 契约"两层，不重新定义上述任何一项（见 §1.4）。
- 边界计划 §4.4 需补一句说明：租户认证运行时与管理端从"同工程两模块"变为"两个前端工程"后，其请求矩阵与一致性规则不变。

以下议题**不在本计划范围**，仅登记指针，避免在本文档内被顺带改造：

| 议题 | 归属 |
| --- | --- |
| 品牌投影字段与 Schema（`appearance`） | [品牌与样式定制设计](../architecture/application-capability-management/租户认证页品牌与样式定制设计.md) |
| 品牌在两个前端的渲染取舍（是否渲染、复用同一份已发布快照） | 品牌设计 + 前端实现，本计划只要求"投影按租户、与前端无关" |
| 客户配置漂移体检、Passkey RP 配置落库 | [部署可信域统一与 Passkey RP 配置实施计划](016-passkey-rp-config-and-trusted-domain-plan.md) |
| OIDC 退出落点与 `/signed-out` | [OIDC 客户端退出专项](026-oidc-rp-initiated-logout-plan-20261009.md) |

## 12. 附录：`interaction_id` 生成与页面路径参数的关系

| 环节 | 事实 | 位置 |
| --- | --- | --- |
| 生成 | 授权端点判定需要登录/同意/附加验证时，`newInteractionContext(...)` 生成 `interactionId` 与 `csrfToken`：各取 32 字节 `SecureRandom` 后 base64url 无填充（43 字符、256 位熵），**不透明、不编码租户/客户端/类型** | spark-iam `AuthorizationInteractionOrchestrator#generateInteractionId` |
| 内容 | 上下文保存原始 `AuthorizationEndpointRequest`（client_id、redirect_uri、scope、state、nonce、code_challenge…）、subject、`issuedAt/expiresAt`、`consumed` 与 attributes（`csrf_token` 等）；TTL 默认 5 分钟（`spark-iam.authorization-server.web.interaction-ttl`） | `AuthorizationInteractionContext` |
| 存储 | `interactionStore.save/claim/consume`；Apollo 为 `storage-mode: redis` → `RedisAuthorizationInteractionStore`（框架内存实现仅在非 redis 时装配），`claim/consume` 保证并发下最多一个调用方领取 | spark-iam `iam-redis-spring-web` |
| 页面地址 | 先由 `AuthorizationInteractionPageResolver.resolve(type, clientId)` 得出页面 URI（Apollo = `TenantInteractionPageUrlResolver`，路径按登记表 `base-path({tenant} 可选模板) + pages[type].path` 拼装），再由 `InteractionResponseRenderer#renderRedirect` 把 `interaction_id`、`csrf_token`（及少量 ui 参数、`expires_in`）作为**查询参数**拼接 | spark-iam 渲染器 |
| 最终形态 | `{origin}{basePath 存在占位符时替换 {tenant}}{pages[type].path}?interaction_id=…&csrf_token=…` | — |
| 租户来源 | 路径 `{tenant}` 来自 client_id → `RegisteredClient` → `tenant_login_policy` 的服务端反查；与 `interaction_id` 无编码关系，靠"同一 client 推导"保证一致 | Apollo `TenantInteractionPageUrlResolver` |
| 一致性校验 | `GET /oauth/interactions/{id}` 载荷含 `tenantSlug`，前端 `assertAuthorizationInteractionTenant` 比对路径租户，不符即 `invalid_interaction`；提交侧只带 `interaction_id` + `csrf_token`，不传租户/客户端/回调 | 边界计划 §5.2 |

对本计划的直接含义：① 前端登记表与租户绑定只影响页面 `base`（origin/basePath/page），不改变交互的生成、存储与消费，因此**切换前端不需要迁移交互数据**；② 进行中的交互不会被"改绑定"继承——灰度窗口内已打开的旧前端登录页仍由原页面完成，新交互才落到新前端；③ 多实例与多前端都要求同一交互存储可达。

## 13. `local` 激活演练记录（2026-10-11）

环境：`authorization-server` local profile（JDK 8，额外环境变量仅 `APOLLO_SECURITY_KEY_DIR`，Nacos namespace `998b79c4-8597-47ac-851b-b459f2428ad6`）+ `spark-user-web` Vite dev server（3000）；日志 `logs/apollo-user-center.log`。启动后 `ApolloDeploymentContractValidator` 输出
`deployment contract verified: browserOrigin=http://localhost:3000, issuer=http://localhost:3000/api, internalBaseUri=http://127.0.0.1:8701`，且**无** `InteractionPageResolverStartupValidator` WARN（宿主已提供解析器）。

### 13.1 落点分支矩阵

| 绑定状态（`tenant_interaction_frontend`） | 结果 |
| --- | --- |
| 无绑定 | 回退 `default-app-id`：302 → `/tenant/master/auth/login?interaction_id=…&csrf_token=…` |
| `DRAFT` | fail-closed：302 → `/auth/error?error=temporarily_unavailable&tenant=master`（受控异常页；演练时为旧路径 `/oauth/error`，2026-10-11 统一改名为 `/auth/error`），日志 `reason=tenant interaction frontend binding is not published` |
| `PUBLISHED` | 按登记表拼装落点，302 正常 |
| `DISABLED` | 回退默认前端，302 正常 |
| 绑定到未登记前端（`platform-web`） | fail-closed + 日志 `tenant interaction frontend is unregistered: tenantId=master, appId=platform-web` |

绑定变更通过管理台「交互页前端绑定」页完成（登记表只读展示 + 绑定编辑 + 发布版本/乐观锁递增均验证）。

### 13.2 页面可达性与受控异常页

登录页、注册页（从登录页「注册账号」进入）、Consent 页、附加验证页、退出确认页均在前端实际渲染并正确加载交互上下文（应用名、scope、已登录会话）。异常页按分类渲染，已验证 `temporarily_unavailable`（认证页面暂不可用）与 `invalid_client`（应用接入异常）两类，含处理措施提示与「返回应用 / 复制排查信息」（演练时路径为 `/oauth/error`，2026-10-11 统一改名为 `/auth/error`）。

### 13.3 协议错误与 Passkey

- 未登记 client 直接访问 `/oauth/authorize`：**400 `invalid_client`** 且无 `WWW-Authenticate`；`/oauth/token` 保持 401 + `Basic`（依赖 spark-iam `AUTHORIZATION` 契约，见发布 README）。
- Passkey：在 `http://localhost:3000` 完成一次真实注册 ceremony（`sys_passkey_credential` 新增 `Passkey-2`，`rp_id=localhost`），说明本租户的 HTTP origin 已按内网口径放行且 ceremony 可跑通。

### 13.4 演练中发现并修复的缺陷

`TenantFrontendBindingSnapshot` 缺少可反序列化构造器，绑定缓存写入 Redis 后**所有后续请求都 fail-closed**（首次读库成功后不可用，直到 12h TTL 过期）。修复：补无参构造 + setter + `Serializable`，并让缓存读失败回落数据库；新增序列化往返回归测试。

### 13.5 未覆盖与边界

- Passkey **断言（登录）**未在本机跑通（需要在同一浏览器持有凭据并完成用户存在性校验）；
- `platform-web` 尚未交付，多前端仍只在单前端下验证；跨域、Passkey `rpId` 上提与凭据重绑未验证；
- 目标环境 Nacos、多实例 Redis、多域反代与证书未验证，本记录不构成目标环境验收；
- 绑定缓存 TTL 12h：**绕过管理台直接改库不会失效缓存**，落点最多滞后一个 TTL（演练中通过显式清键规避）。

演练结束后本机绑定恢复为「无绑定」（租户回到 `default-app-id` 兜底）。
