# 部署可信域统一与 Passkey RP 配置落库实施计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 文档状态 | Implemented（2026-09-18 已按本计划实施，实施记录见第 8 章） |
| 版本 | 1.0 |
| 日期 | 2026-09-17 |
| 适用项目 | `apollo-user-center`、`spark-user-web`（`spark-iam` 仅只读核对） |
| 核心目标 | 部署域只保留一处权威声明；Passkey RP 配置落库为租户级一行并以数据库为唯一来源；清除 `site_domain` 与准入校验中的无效字段依赖 |
| 关键边界 | 白名单只统一来源、不收紧判定（https redirect_uri 保持放行）；RP 的 `rp_id`/`origins` 由部署常量派生，租户侧只读；`site_domain` 直接删列而非停写观察 |
| 迁移策略 | `0034` 增量脚本 → 后端与前端全量发版 → `0035` 删列脚本；Nacos `spark-iam.passkey.clients` 退役 |
| 关联文档 | [Passkey 与附加验证接入实施计划](014-passkey-2fa-mfa-implementation-plan.md)、[授权交互与安全域边界](../knowledge-base/spark-iam-authorization-interactions.md)、[数据库迁移索引](../../scripts/sql/README.md) |

## 1. 背景与证据

本计划的输入来自对本机环境的只读盘点：应用库 `apollo_admin`（`mysql_web` 容器）与本地 Nacos（`apollo-user-iam.yaml`）。盘点结论：

| 项 | 实测值 |
| --- | --- |
| `sys_application_client` 未删除行 | 29 行，分布在 15 个租户，`app_type` 全部为 `server` |
| 授权方式分布 | 28 行为 `refresh_token extension_password extension_ca`；1 行（`master:master`）为 `authorization_code refresh_token` |
| `redirect_uri` 取值 | 28 行为 `http://spark-user-web.apollo-test.svc.cluster.local/api/bff/callback`，1 行为 `http://localhost:3000/api/bff/callback`；无任何 https 值 |
| `site_domain` 取值 | 与 `redirect_uri` 同源的两组值；`logout_redirect_uri` 仅 master 行有值 |
| `sys_application_endpoint.issuer` | `http://localhost:8080`（13 行）、`http://localhost:8081`（16 行） |
| Nacos `web-issuer` | `http://localhost:3000`，`server-issuer = ${web-issuer}/api` |
| Nacos `spark-iam.passkey.clients` | 仅 `"[master:master]"`：`enabled=true`、`rp-id=localhost`、`origins=[http://localhost:3000]` |
| Nacos `allowed-http-redirect-uri-hosts` | `[localhost]` |

由此确认三个待解决问题：

1. **白名单与库值冲突**：`ApolloClientSpecification.isAllowedRedirectUri` 对 http 只接受 loopback 或例外名单内主机（[`ApolloClientSpecification`](../../authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/shared/contract/application/ApolloClientSpecification.java)），而例外名单只有 `localhost`，库里 28 行是集群内 http 域名。这些 client 会在 `RegisteredClientSnapshotAssembler` 与 `ApolloRegisteredClientRepository` 装配阶段被整条拒绝，从而影响业务侧 `extension_password`/`extension_ca` 登录——与这些 client 是否使用浏览器回调无关。
2. **部署域多处声明且已漂移**：`web-issuer`、`apollo.authorization-server.issuer`、SparkIAM web issuer、`allowed-http-redirect-uri-hosts`、`spark-iam.passkey.clients[].rp-id/origins`、`sys_application_endpoint.issuer` 各自表达域，实测出现 `localhost:3000`、`*.svc.cluster.local`、`127.0.0.1:8701/8080/8081` 四类主机名。
3. **`site_domain` 无消费方**：该列经 `RegisteredClientSnapshot` 透传到 `RegisteredClient.siteDomain`，但在本仓 `spark-iam` 源码中除字段、builder 与单测外无读取方，准入规格也不引用它。

## 2. 已确认决策

| 决策 | 结论 | 实施约束 |
| --- | --- | --- |
| 部署形态 | 单域名，所有应用统一走本服务的登录页 | 部署域只需一处声明，不引入第二处主域配置 |
| 白名单范围 | 只统一来源，不改变判定 | https redirect_uri 保持放行；http 例外判定结果与现状等价 |
| RP 配置粒度 | 每租户一行 | 租户内不再区分 client；端口签名 `resolve(tenantId, clientId)` 保持不变 |
| RP 配置权属 | 平台管理员维护，租户只读展示 | 租户管理员不能自行把 RP 指向未授权域 |
| 配置来源 | 数据库为唯一来源 | Nacos `spark-iam.passkey.clients` 退役；`max-credentials` 仍为部署配置 |
| 回调字段写入 | 只对含 `authorization_code` 的 client 写入 | 其余 client 写空串，避免无作用字段持续累积 |
| `redirect_uri` 校验 | 按授权方式收敛 | 必填规则不变；不含授权码时忽略其值 |
| `site_domain` | 直接删列 | 代码先行删除读写，DDL 在全量发版后执行 |
| `rp_id` 修改 | 租户已有 ACTIVE 凭据时禁止修改 | 变更需先撤销全部凭据，避免既有凭据静默失效 |

## 3. 实施内容

### 3.1 部署可信域权威源

- 权威源取 `web-issuer` 的 host 作为部署主域（当前 `localhost`），不新增重复的主域声明。
- 新增 `@ConfigurationProperties(prefix = "apollo.trusted-domains")`：
  - `allowed-subdomain-suffixes`：允许的子域后缀集合，默认为空表示仅主域精确匹配；
  - `enforce-at-startup`：默认 `true`，为 `false` 时启动不一致只记录 ERROR 而不阻断；
  - `plain-http-hosts`：可选显式覆盖；未配置时从主域派生，作为 `allowed-http-redirect-uri-hosts` 的默认来源。
- 由该属性派生的校验入口（唯一实现，其他位置只调用）：
  - `isTrustedOrigin(origin)`：精确 origin 必须落在主域或允许子域内；
  - `isTrustedRpId(rpId)`：`rpId` 必须等于主域或为主域的可注册后缀方向（`host.equals(primary) || host.endsWith("." + primary)`）；
  - `allowedPlainHttpRedirectHosts()`：供客户端准入的 http 例外判定使用。
- 替换三处散点：`OAuthClientControlProperties.allowedHttpRedirectUriHosts` 的默认值改为派生（显式配置仍可覆盖）；Passkey RP 保存与解析校验改为调用 `isTrustedOrigin`/`isTrustedRpId`；启动时校验 `web-issuer`、`apollo.authorization-server.issuer` 与 SparkIAM web issuer 同域，不一致按 `enforce-at-startup` 处理。
- 行为等价声明：本批不收紧 https redirect_uri，不改动 http 例外的既有判定结果，不改变任何协议行为。

#### 3.1.1 部署地址变量语义（Nacos dataId `apollo-user-iam.yaml`）

| 变量 | 语义 | 是否对外 | 消费方 |
| --- | --- | --- | --- |
| `web-issuer` | 浏览器可达的**前端页面地址**（前端 nginx 同源） | 是 | 代码直接读取（`TenantInteractionPageUrlResolver`、`ApplicationProvisioningPolicy`）；YAML 内派生 `spark-iam.bff.frontend-base-uri` 与 master 客户端 `redirect-uri` |
| `server-issuer` | 服务端**对外访问地址**（前端 nginx 将 `/api/**` 反代到授权服务器），即 OIDC `iss` | 是 | 纯组合变量，代码不直接读取；派生 `apollo.authorization-server.issuer`、`spark-iam.authorization-server.issuer` 与 BFF 客户端注册的 `issuer`/`authorization-endpoint` |
| `server-internal-base-uri` | 服务端**内部访问地址**（当前为 `127.0.0.1:${server.port}` 同 pod 回环），仅供服务端到服务端调用 | 否 | 纯组合变量；派生 BFF 客户端注册的 `token-endpoint`/`user-info-endpoint`/`jwks-endpoint`/`revocation-endpoint` |

实现约束：

- 三个变量必须保持同源派生（当前 `server-issuer = ${web-issuer}/api`、`server-internal-base-uri` 取 `server.port`），不得各自独立声明主机名。
- `web-issuer` 与 `server-issuer` 必须落在 3.1 的部署可信域内，纳入启动一致性校验；`server-internal-base-uri` 是内网回环地址，不参与可信域校验，也不得出现在任何对外元数据里。
- 排查提示（写入文档以免误判）：Java 侧没有 `server-issuer` / `server-internal-base-uri` 的直接绑定，改动它们只通过派生键生效；`web-issuer` 才是被代码直接读取的那个。
- 实现提示（Spring Boot 2.7.9）：框架**没有**提供「本服务基址 / 回环基址」成品属性。可获得的只有配置值 `server.port`、`server.address`（`ServerProperties`）、运行期真实端口 `WebServer.getPort()`（容器就绪后经 `ServletWebServerApplicationContext.getWebServer()`，或监听 `WebServerInitializedEvent`），以及仅测试可用的 `@LocalServerPort`（等价 `local.server.port`）。因此 `${server.port}` 只是静态占位符：`server.port=0` 时会解析为 `0`，`server.address` 绑定非回环网卡时回环地址也未必可达。本仓现有三处静态拼装（`server-internal-base-uri`、`spark-iam.bff.admin-api-base-uri` 及前者派生的四个端点），且没有任何代码读取真实端口——当前可用前提是端口固定（8701）。
- 已决策（2026-09-18）：**保留现有静态拼装，本批不做运行期端口解析，也不新增启动校验**。回环基址继续由 YAML 的 `server-internal-base-uri: http://127.0.0.1:${server.port}` 与 `spark-iam.bff.admin-api-base-uri` 表达。
- 已知限制（不在本批解决）：该写法仅在授权服务器端口固定时成立；若未来启用随机端口（`server.port=0`）或把 `server.address` 绑到非回环网卡，token/userinfo/jwks/revocation 与管理 API 转发会指向不可达地址，且因两处属性都没有 Java 绑定而在启动时无法发现。届时的改造方向是运行期取真实端口（`WebServerInitializedEvent` / `getWebServer().getPort()`）后重写这四个端点的 host，落点包装 BFF 的注册仓储或 HTTP 客户端工厂，避免改动 spark-iam。

**三个地址按「谁调用」划分，而不是按部署位置划分**：

| 客户侧注册端点 | 调用方（代码证据） | 应使用 | 是否进入前端/管理端契约 |
| --- | --- | --- | --- |
| `authorization-endpoint` | 浏览器重定向（`OAuth2AuthorizationUrlBuilder` 拼接跳转 URL、`BffLoginCoordinator` 追加参数） | 必须对外可达，即 `server-issuer` | 否 |
| `token-endpoint` | 服务端调用（`RestTemplateOAuth2TokenClient`） | 内网，即 `server-internal-base-uri` | 否 |
| `user-info-endpoint` | 服务端调用（`RestTemplateOAuth2UserInfoClient` / `RestTemplateOidcUserInfoClient`） | 内网 | 否 |
| `jwks-endpoint` | 服务端装配与 ID Token 校验（`OidcClientRegistrationAssembler`） | 内网 | 否 |
| `revocation-endpoint`（及未配置的 `introspection`、`end-session`） | 服务端撤销链路 | 内网 | 否 |
| `sys_application_endpoint` 的 `issuer`/`authorization_url`/`token_url` 等 | 管理端展示契约（`ApplicationProvisioningPolicy` 按 SparkIAM web settings issuer 派生） | 对外（等同 `server-issuer`） | 是（管理端可见） |

框架侧也印证了这个划分：`OAuth2ClientRegistration` 构造时强制 `tokenEndpoint` 非空，且仅当客户端含 `authorization_code` 或 `code` 响应类型时才强制 `authorizationEndpoint` 非空。

**适用范围（重要）**：上表的划分只适用于 apollo-user-center **自带的 BFF**——`user-web-bff` 是 `authorization-server` 的依赖模块，与授权服务器同进程部署，因此才允许把 `token`/`user-info`/`jwks`/`revocation` 指向回环地址。其他业务 client（apollo-auth 等独立服务、第三方接入方）**一律使用标准可到达的端点契约**：由对外 issuer 派生的标准端点，或该 client 自身网络路径能到达的授权服务器地址；授权服务器侧只接受标准 `/oauth/token`（扩展 Grant 同样如此），不得以内网地址或 Dubbo、管理端点旁路。任何对外发放的 client 注册、管理端端点契约与接入文档都**不得出现 `server-internal-base-uri`**；外部资源服务器校验令牌必须从 issuer 的对外地址获取 JWKS，回环 JWKS 只对同进程 BFF 成立。

由此形成两条硬约束：

- `authorization-endpoint`（以及后续如需启用的 `end-session`/登出跳转）**不得**使用 `server-internal-base-uri`，否则浏览器会被重定向到不可达地址，登录直接中断。
- `token-endpoint`、`user-info-endpoint`、`jwks-endpoint`、`revocation-endpoint` **不建议**使用 `server-issuer`：虽然经 nginx 也能通，但多一跳并把纯服务端调用暴露到外部入口。
- 对外契约与运行期调用不同源：管理端展示的 `sys_application_endpoint` 使用对外地址，运行期的 token/userinfo 使用内网地址；两者都必须与 `server-issuer` 对齐，本机 `8080/8081` 属于已记录的漂移，纳入 3.6 的体检项。
- 回环端点是**同进程部署的局部优化**，不得被泛化为通用契约：对外发放的注册、文档与接入说明一律使用标准可到达端点。

### 3.2 RP 配置落库与解析

- 新表 `tenant_passkey_config`：

| 列 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `tenant_id` | VARCHAR(64) NOT NULL | 租户 ID，唯一键 `uk_tenant_passkey_config_tenant` |
| `enabled` | TINYINT NOT NULL DEFAULT 0 | 该租户 Passkey 是否启用；默认关闭 |
| `rp_id` | VARCHAR(255) NOT NULL | 由部署常量播种，受可信域约束 |
| `origins` | VARCHAR(1024) NOT NULL | 逗号分隔的精确 origin，受可信域约束 |
| `version` | INT NOT NULL DEFAULT 0 | 乐观锁 |
| `created_at` / `updated_at` / `created_by` / `updated_by` | — | 审计字段 |

- 生命周期：登记进 `TenantScopedTableRegistry` 的租户数据表清单（架构测试会强制覆盖带 `tenantId` 的实体），从而自动纳入租户注销删除与注销前缓存清理。
- 播种：租户初始化链路为每个新租户写一行，`enabled=0`、`rp_id`/`origins` 取部署常量；与租户登录策略初始化保持同一触发点，避免新增第二个租户初始化入口。
- 解析实现（替换 `ApolloWebAuthnRpConfigurationFactory` 中的 lambda，保留 `@ConditionalOnMissingBean` 扩展位）：
  1. 租户行不存在或 `enabled != 1` → 返回空（fail-closed，等价于今天的「未配置」）；
  2. `rp_id`/`origins` 未通过可信域校验 → 记录 ERROR 并返回空，绝不返回半合法配置；
  3. 通过后返回 `WebAuthnRpConfiguration(tenantId, clientId, rpId, origins)`。
- 缓存：新增 `CacheKeyDefinition` 前缀与对应 CacheKeyBuilder（键形如 `前缀:租户:client`），读取走缓存、保存后失效；空结果不缓存，避免新配置延迟生效；租户级前缀登记进 `TenantCacheEvictionService`，多节点失效走既有 Redis 路径。
- `rp_id` 保护：保存时若该租户存在 ACTIVE `sys_passkey_credential` 且提交的 `rp_id` 与库内不一致，返回 400 与明确文案（提示先撤销全部凭据）；`origins` 允许修改但必须非空且落在可信域内。
- `ApolloWebAuthnRpProperties`：移除 `clients` map 的运行时读取；`max-credentials` 继续作为部署级上限（`PasskeyRegistrationPolicy` 不变）。

### 3.3 管理入口与只读展示

- 后端新增平台级接口 `/admin/platform/passkey-rp-config`：
  - `POST /page`、`GET /detail?tenantId=`、`POST /save`；
  - 仅平台管理员（master 租户运维角色）可写；保存复用 3.1/3.2 的校验，失败返回 400 与可定位的文案；
  - 变更落操作日志（沿用既有 `@HttpRequestLog` 与操作审计约定）。
- 前端：
  - 平台管理下新增菜单与路由 `platform/passkey-rp-config`，页面展示租户列表、启用状态、`rp_id`、`origins`，并提供编辑与保存；
  - 「登录与账号」页新增只读区块（启用状态、`rp_id`、`origins`），并提示 Passkey 需同时满足「登录方式包含 passkey」与本配置启用；
  - `TenantLoginPolicyView` 与对应前端类型新增只读字段 `passkeyRpEnabled`、`passkeyRpId`、`passkeyRpOrigins`。

### 3.4 准入校验收敛与 provisioning 对齐

- `ApolloClientSpecification`：redirect_uri 的 scheme/host 校验收窄为「仅当 grants 含 `authorization_code` 时执行」；不含授权码时忽略该值。必填规则保持不变（public client 仍必须有 redirect_uri，含授权码的 server client 仍必须有 redirect_uri）。
- `ApplicationProvisioningPolicy`：
  - 仅当默认 grants 含 `authorization_code` 时写 `redirectUri` 与 `logoutRedirectUri`，否则写空串；
  - 不再写 `siteDomain`；
  - server 应用默认 grants 与 `0002` 迁移取值对齐为 `refresh_token extension_password extension_ca`（本机 29 行中无 `client_credentials`，移除默认值不影响存量；`authorization_code` 与 `client_credentials` 改为管理员在客户端配置中按需勾选）。

### 3.5 `site_domain` 删除

- 代码清理（按组件）：
  - `ApplicationClient` 实体去掉字段与 `@TableField`；
  - `ApplicationClientSaveDTO`、`ApplicationClientUpdateDTO`、`ApplicationClientDTO`、`ApplicationClientVO` 去掉字段；
  - `RegisteredClientSnapshot` 去掉字段、4 个构造重载的对应参数与 getter，并同步全部构造点（主代码 2 处：客户端快照查询适配器与准入校验器）；
  - `ApplicationProvisioningPolicy` 停写、`ApplicationClientServiceImpl` 的合并逻辑去掉该字段；
  - `ClientSecurityDomainAdapter` 去掉透传，`RegisteredClientSnapshotAssembler` 组装 `RegisteredClient` 时该属性传 `null`（`spark-iam` 的字段保留但不消费）；
  - 前端 `ApplicationClientConfig.vue` 的 form model 去掉该字段；
  - 测试：所有构造 `RegisteredClientSnapshot` 的用例同步改造（≥8 处，含安全域适配器、注册客户端仓储与授权端点契约测试）。
- DDL：`0035` 执行 `DROP COLUMN site_domain`；MySQL 使用 `information_schema` 存在性判断包住的动态 DDL（沿用 `0022`/`0026`/`0029` 写法），Kingbase 使用 `DROP COLUMN IF EXISTS`；预检记录列存在性，后验确认列已不存在。
- 存量 28 行的列值随删列自然消失，不做单独数据清理。

### 3.6 配置漂移体检与一次性修复（运维中心）

3.1–3.5 解决的是「为什么漂移」和「校验收敛」；本节解决「怎么发现并一次性收敛」。四段式设计：

- **后端读接口 `POST /admin/platform/client-config-drift/scan`**：跨租户只读体检，逐行返回 `tenantId`、`appId`、字段、当前值、判定（`OK` / `DRIFT` / `BLOCKED`）、建议动作、可否自动修复、不可修复原因。判定必须复用运行期同一套规则（`ApolloClientSpecification.rejectionReason()`），不得在服务端或页面另写第二套判断。体检项：含授权码 client 的 `redirect_uri`/`logout_redirect_uri` 是否可被准入接受、Passkey 租户行 `rp_id`/`origins` 是否落在可信域内、`web-issuer` 与各 issuer 是否同域；原「`sys_application_endpoint.issuer` 与 `server-issuer` 是否一致」一项随 0038 删表退役（该表是派生副本，删表后不再存在可比对来源，见 §8.4）。
- **后端写接口 `POST /admin/platform/client-config-drift/plan` 与 `POST /admin/platform/client-config-drift/apply`**：`plan` 为 dry-run，返回逐行变更清单（旧值→新值）与计划指纹；`apply` 必须携带 `plan` 返回的指纹，指纹不匹配即拒绝。目标值只能来自 3.1 的可信域派生结果，接口只接受「要修的漂移类别」与指纹，不接受前端传入任意域名。写回复用既有 service/repository 路径与同一个准入校验器，逐行独立事务、失败项不阻断其余项并返回失败明细，便于分批收敛；重复执行命中 0 变更；apply 后使相关 client 的装配缓存与租户 RP 缓存失效。
- **分类拒绝（不自动处理）**：https 指向外部域的 client、多条回调、`logout_redirect_uri` 与回调不成对、非 `server`/`public` 类型、以及任何需要人工判断归属的行的漂移项，一律标记为 `BLOCKED` 并在清单中给出原因，不做自动改写。
- **前端页面**：运维中心新增菜单与路由 `ops-center/config-drift`（`roles: ['admin']`），沿用「受保护数据迁移」页的工具型布局——顶部说明、扫描按钮、按漂移类别分组的结果表格（支持筛选）、逐类「生成计划 → 确认执行 → 查看变更前后对照与执行结果」。页面不提供自由编辑域名的输入框。

与迁移脚本的分工：一次性、确定性的存量收敛仍优先由 SQL 脚本完成（并入 `0034` 或另立脚本，带预检与后验），体检页负责常驻发现、发布前核对与逐类修复。`site_domain` 已在 3.5 删列，因此不在体检项内。

### 3.7 BFF 客户端注册的归属与命名澄清

- 现状定性：`spark-iam.oauth2.clients.master` 是**本服务作为 OAuth2/OIDC 客户端**访问授权服务器的注册（管理台 BFF 登录使用），授权服务器侧的注册在数据库 `sys_application_client`；两者是同一逻辑客户端的两侧视图，其 `redirect-uri` 必须与 `sys_application_client.redirect_uri`（`app_id=master`）完全一致。
- 绑定关系：`spark-iam.oauth2.*` 由 spark-iam 的 `IamOAuth2ClientProperties` 绑定（Boot2/Boot3 两套 autoconfigure 加 `iam-client-configuration` 的 `OAuth2ClientRegistrationAssembler` 组装）；`spark-iam.bff.*` 由 spark-iam 的 `IamBffProperties`（仅 `enabled` 与 `cookie`）与 Apollo 的 `BffProperties`（注册标识、前端/管理基址、会话与 cookie 等）两个类共同绑定，**bff 段本身没有客户端注册字段**。
- 决策：本批**不把该段迁移到 `spark-iam.bff` 下**——迁移需要改 spark-iam 两套 autoconfigure 并保留旧前缀兼容，属于跨仓改动。本批改为命名与结构澄清：在该段上方明确标注它属于 BFF 客户侧注册；`provider-id` 去掉环境后缀（当前 `spark-iam-test` 会把环境名写入登录证据与完成记录），改为环境无关的稳定标识。
- 硬约束（改 key 前必读）：`spark-iam.oauth2.clients` 的 map key 即 registrationId，而 `BffTenantSwitchPolicy` 与 `RestTemplateBffAdminApiClient` 都存在 `APP_ID_MASTER.equals(registrationId)` 的硬比较。**仅改 key 会直接破坏租户切换与管理 API 转发**；若确需语义化 key，必须同时引入显式的管理注册标识配置（例如 `spark-iam.bff.management-registration-id`）替换这两处硬编码，并单独列任务与回归项。
- 双副本问题已解决（2026-09-18）：仓库内曾存在与 Nacos 同名 dataId 逐字节相同的副本 `authorization-server/src/main/resources/apollo-user-iam.yaml`，现已移除，**Nacos dataId `apollo-user-iam.yaml` 成为唯一来源**。该副本运行期本就未被加载（`bootstrap.yml` 只把它登记为 shared-config dataId，且不存在 `spring.config.import` 等 classpath 引用），删除不影响启动；后续新增或修改部署配置一律只改 Nacos。
- 边界规则沉淀：三条地址的分工与「回环端点仅限同进程 BFF」的约束属于长期稳定结论，已补进
  `docs/knowledge-base/oauth-server-ddd/02-authentication-and-bff-boundaries.md` 第 6.4 节；BFF 客户端注册的配置键约束以本文 3.7 为准。
  原学习书库已于 2026-10-03 移除。

## 4. 数据与接口变更

- 数据库新增 `tenant_passkey_config`（见 3.2），MySQL 与 Kingbase 双份 DDL，字段注释与实体 `@ApiModelProperty` 保持一致。
- 新增接口：`/admin/platform/passkey-rp-config`（`page` / `detail` / `save`），入参包含 `tenantId`、`enabled`、`rpId`、`origins`（数组）、`version`。
- 新增接口：`/admin/platform/client-config-drift/scan`、`/plan`、`/apply`（见 3.6），仅平台管理员可调用。
- 变更接口：`/admin/platform/tenant-login-policy/current` 新增只读字段 `passkeyRpEnabled`、`passkeyRpId`、`passkeyRpOrigins`。
- 部署配置变更：`web-issuer` 成为唯一主域声明；新增 `apollo.trusted-domains.*`；`spark-iam.passkey.clients` 退役；`spark-iam.passkey.max-credentials` 保留。
- 迁移脚本：`0034`（增量：新表、Nacos 导入、非破坏项）与 `0035`（删除 `site_domain` 列）各出 MySQL/Kingbase 两份，均登记 `scripts/sql/spark-iam-migration/execution-manifest.json` 与 `scripts/sql/README.md`。（旧脚本集已废弃）

## 5. 发布顺序、灰度与回滚

1. **执行 `0034`**：可在旧版本运行期间执行，只新增结构与数据，不改动既有列。
2. **全量发布后端与前端新版本**：不再读写 `site_domain`，Passkey RP 解析切换到数据库。
3. **执行 `0035`**：删除 `site_domain` 列。该步骤的 gate 必须写明「新版本已全量发布且回滚窗口已过」——执行后回滚到旧版本会因查询缺列直接失败。

配套要求：

- Nacos 导入：从 `apollo-user-iam.yaml` 的 `spark-iam.passkey.clients` 生成 INSERT，方括号键 `"[tenant:client]"` 解析为 `tenant_id`，导入行 `enabled=1`；导入前先执行预检（键格式、租户存在性、`rp-id`/`origins` 是否落在可信域内），导入后核对行数与取值。
- 灰度：`enabled` 默认 0，先开启 master 完成浏览器验收，再按租户逐个开启；`enforce-at-startup=false` 可在灰度期把启动一致性校验降级为告警。
- 回滚：Passkey 侧把租户行置 `enabled=0` 即可恢复「不可用」状态（Nacos 键已退役，不回退 Nacos）；可信域校验通过开关降级；`site_domain` 在 `0035` 之后不可回滚，只能依赖备份恢复。

## 6. 测试与验收

| 场景 | 期望 |
| --- | --- |
| 可信域三档判定 | 主域精确匹配通过、允许子域通过、域外被拒 |
| 启动一致性校验 | `enforce-at-startup=true` 时不一致阻断启动；`false` 时只记录 ERROR |
| RP 解析 | 租户行缺失或 `enabled=0` → 空；合法配置 → 返回；非法 `rp_id`/`origins` → 空且不缓存 |
| 缓存 | 保存后下一次解析立即生效；多节点经 Redis 失效生效 |
| `rp_id` 保护 | 租户存在 ACTIVE 凭据时改 `rp_id` 返回 400；无凭据时可改 |
| 准入 | extension-grant-only 带历史 http redirect_uri 可通过；含授权码的非法值仍被拒；public client 无 redirect_uri 仍被拒 |
| provisioning | 含授权码写两个回调字段；不含授权码写空串且不写 `site_domain` |
| `site_domain` 移除 | 快照装配、安全域适配器与相关测试全部改造通过；`ClientSecurityDomainAdapter` 不再暴露该值 |
| 体检判定一致性 | 同一 client 在体检结果与运行期装配中得到相同判定（复用同一准入规格） |
| 计划与执行 | dry-run 返回变更清单与指纹；指纹不匹配时拒绝执行；执行后返回逐行结果与失败明细 |
| 分类拒绝 | https 外部域、多条回调、非授权码类型的漂移项标记为 `BLOCKED`，不被自动改写 |
| 幂等与缓存 | 重复 apply 命中 0 变更；apply 后下一次客户端装配与 RP 解析立即使用新值 |
| 权限 | 非平台管理员调用 scan/plan/apply 被拒绝 |
| SQL 契约 | 双库 DDL 注释一致、manifest 与 README 已登记、脚本幂等重放且后验为空 |

回归命令：Java 8 下 `mvn test -pl authorization-server`（含 `org.apollo.oauth.architecture` 契约测试）；前端 `pnpm type-check`、`pnpm exec eslint`、`pnpm build`。

未验证项（实施前必须复核）：

- 线上库的 `grant_types` 分布与 `redirect_uri` 取值（本计划依据的是本机数据）；
- 线上部署的 `spark-iam` 版本中 `RegisteredClient.siteDomain` 是否确实无消费方，确认后方可执行 `0035`；
- 目标环境各 issuer 的实际取值（用于启动一致性校验的预演）。

> 2026-09-18 口径澄清：本项目执行环境即 `apollo_admin`（MySQL `mysql_web`）+ Nacos namespace
> `998b79c4-8597-47ac-851b-b459f2428ad6` + 部署主域 `http://localhost:3000`。上述三条已在该环境完成只读核对
> （结论与证据见第 8.3 节与[发布 Runbook](../deploy/passkey-rp-config-and-trusted-domain-runbook-20260918.md) §2.1）；
> 仅在更换环境（另一套库/Nacos/域名）或升级/替换 spark-iam 版本时，需重新执行这三条。

## 7. 假设与未决项

- 部署为单域名，主域由 `web-issuer` 表达。
- 授权服务器端口固定（当前 8701），不使用 `server.port=0`；`server-internal-base-uri` 与 `spark-iam.bff.admin-api-base-uri` 的静态拼装以此为前提。
- 平台管理者指 master 租户下的运维角色，接口沿用 `/admin/platform/**` 的既有拦截约定。
- 本批不清理存量 28 行的回调字段，也不收紧 https redirect_uri；这两项如需要，另立计划。
- 3.6 的体检与修复页面复用现有「运维中心」分组（locale 中的 `menu.platform_ops_console` 未被任何路由引用，不作为新增分组依据），并在 3.1、3.2 完成后实现。
- 本批不新增图表；如需架构图，另用图示流程产出 `.drawio` 与导出图。
- 迁移编号按当前最大编号 0033 顺延为 `0034`/`0035`；若实施时已被占用，改用下一个可用编号并同步登记 manifest 与 README。
- 已确认本应用未开启 Jackson 未知字段严格模式，旧前端多传 `siteDomain` 不会导致请求失败，但前端仍须与后端同批发布，避免出现读写两端不一致。

## 8. 实施记录（2026-09-18）

本节记录实施结果与相对计划的处理差异；章节内容未变，仍是设计口径。

### 8.1 落地位置

| 计划章节 | 落地位置 |
| --- | --- |
| 3.1 可信域权威源 | `DeploymentTrustedDomains`（唯一持有 `web-issuer` 并派生主域/可信判定）、`ApolloTrustedDomainsProperties`（`apollo.trusted-domains.*` 补充项）、`DeploymentIssuerAddresses`（只读持有两个 issuer 派生键）、`ApolloDeploymentTrustedDomainValidator`；`OAuthClientControlConfiguration` 改为显式名单优先、否则派生 |
| 3.2 RP 落库 | `tenant_passkey_config`（实体/Mapper/仓储/注册表）、`DatabaseTenantPasskeyRpConfigurationQuery`（缓存 + 可信域校验 + fail-closed）、`ApolloWebAuthnRpConfigurationFactory` 改为查询驱动并保留 `@ConditionalOnMissingBean`、`TenantPasskeyRpConfigApplicationService.provisionDefault` 接入租户初始化 |
| 3.3 管理入口 | `TenantPasskeyRpConfigController`（`/admin/platform/passkey-rp-config` page/detail/save）、`TenantLoginPolicyView` 增补只读字段、前端 `platform/passkey-rp-config` 页与「登录与账号」只读区块 |
| 3.4 校验收敛 | `ApolloClientSpecification` 的 redirect_uri 校验按 `authorization_code` 收敛；`ApplicationProvisioningPolicy` 默认 grants 对齐 `0002` 且只对含授权码的 client 写回调字段 |
| 3.5 `site_domain` 删除 | 实体、4 个 DTO/VO、`RegisteredClientSnapshot` 全重载、装配与安全域适配器、前端 form model、相关测试；DDL `0035` |
| 3.6 体检与修复 | `ClientConfigDriftApplicationService` + `ClientConfigDriftController`（scan/plan/apply）、前端 `ops-center/config-drift` 页 |
| 3.7 归属与命名澄清 | 本文 3.7 的 `spark-iam.oauth2.clients` 约束、`02-authentication-and-bff-boundaries.md` 第 6.4 节三个地址的分工与可达性 |
| 迁移 | `0034`（新表 + Nacos 导入模板与预检，MySQL/Kingbase）、`0035`（删列门禁），均已登记 manifest 与 `scripts/sql/README.md` |

### 8.2 相对计划的处理差异

1. **`provider-id` 去环境后缀落在 Nacos，不在本仓**。本批约定「不改 Nacos」，且该键只在 Nacos 的
   dataId `apollo-user-iam.yaml` 中存在，仓库内已无同名副本。因此本仓只落地命名澄清
   与该键的约束说明（见本文 3.7），把 `provider-id` 改为环境无关稳定标识
   作为**部署侧动作**在执行发布时一并完成；计划 3.7 的目标语义不变。
2. **3.6 的存量收敛未另立数据 SQL**。`redirect_uri` 与 `sys_application_endpoint.issuer` 的目标值依赖各环境
   实际 `server-issuer`／可信域，通用脚本无法静态表达；`Nacos spark-iam.passkey.clients` 的导入口径与预检已并入
   `0034` 注释与 `tenant_passkey_config` 导入口径，其余确定性收敛由体检页 `plan/apply` 承载（判定复用运行期同一套规则）。
   环境专用的 master BFF URI 脚本已废弃，由启动期 master BFF 回调对账取代。
3. **启动一致性校验比较 host**：`apollo.authorization-server.issuer` 与 `spark-iam.authorization-server.issuer`
   与主域同 host 即视为一致，端口/路径差异不算漂移（`server-issuer = ${web-issuer}/api` 属预期形态）。
4. **部署域绑定收敛到一个入口**（2026-09-18 追加，不改任何配置键）：`web-issuer` 的 `@Value` 只保留在
   `DeploymentTrustedDomains`，`TenantInteractionPageUrlResolver` 与 `ApplicationProvisioningPolicy` 改为注入它并
   删掉各自重复的 `validateWebIssuer`；两个 issuer 派生键收敛到只读的 `DeploymentIssuerAddresses`，供启动校验器与
   漂移体检共用。`server-issuer`、`server-internal-base-uri` 仍不引入 Java 绑定（回环基址维持 YAML 静态拼装，
   不参与可信域校验），避免出现第二处可读来源。

### 8.3 已执行验证

- Java 8 下 `mvn -o test -pl authorization-server`：1124 tests，0 failures，0 errors（1 skipped）。
- 新增定向测试：`DeploymentTrustedDomainsTest`、`ApolloDeploymentTrustedDomainValidatorTest`、
  `DatabaseTenantPasskeyRpConfigurationQueryTest`、`ApolloClientSpecificationRedirectConvergenceTest`、
  `TenantPasskeyRpConfigApplicationServiceTest`、`ClientConfigDriftApplicationServiceTest`、
  `TenantPasskeyConfigSqlContractTest`，以及 `ApplicationProvisioningPolicyTest` 增补用例。
- 前端：`pnpm type-check`、`pnpm exec eslint`、`pnpm build` 均通过。
- 未执行：Nacos 导出的真实数据导入、浏览器 WebAuthn 验收、双库 DDL 实跑（需目标库与维护窗口）。
  另：§6 的三条「未验证项」已在执行环境（`apollo_admin` + namespace `998b79c4-…`，部署主域 `http://localhost:3000`）
  完成只读复核，结论与证据见 [发布 Runbook](../deploy/passkey-rp-config-and-trusted-domain-runbook-20260918.md) §2.1：第 ① 条分布、
  第 ② 条（`siteDomain` 无消费方）与第 ③ 条（issuer 同域）在该环境的库与依赖版本上均成立，可直接执行 0034/0035；
  若升级/替换 spark-iam 版本或迁移到另一套库/Nacos/域名，需用同一方法在新环境重跑后再执行 0035。

### 8.4 应用端点表退役（2026-09-20）

#### 问题

- `sys_application_endpoint` 的 issuer / authorization_url / token_url / userinfo_url / discovery_url /
  logout_url / jwks_url / revoke_token_url 由 `ApplicationProvisioningPolicy` 从 SparkIAM web settings 派生后又存一份，
  `login_url` 等租户认证页面由 `tenantPageUrl()` 派生；管理端只读展示，运行期（授权、token、userinfo、JWKS、登出）
  一律读 SparkIAM 配置，不读该表。
- 副本只会随部署配置漂移：本机 `apollo_admin` 删除前 29 行全部指向 `localhost:8080/8081`（`login_url` 甚至被写成
  `…/oauth/token`），而页面显示的是派生值。3.6 的 `ENDPOINT_ISSUER` 体检项检查的正是这份副本与派生值是否一致，
  属自我比对，因此随删表一并退役（属 3.6 体检项收敛，其余类别不变）。

#### 实现

- 后端：`ApplicationProvisioningPolicy.defaultEndpoint()` 改为直接返回 `ApplicationEndpointVO`（协议端点与 6 个租户认证页面
  全部现算）；`ApplicationEndpointServiceImpl`/`ApplicationEndpointController` 收敛为只保留
  `GET /admin/application/endpoint/getByAppId`；删除 `ApplicationEndpoint` 实体、Mapper、仓储与实现、MapStruct convert、
  DTO/SaveDTO/UpdateDTO，以及应用创建/删除时的端点写入与清理；工作台 `AuthAccessStatsVO.applicationEndpointCount`
  与对应计数一并移除。
- 体检：`ClientConfigDriftCategory.ENDPOINT_ISSUER`、`endpointItem()`、`updateEndpointIssuer()` 与前端类别选项/类型同步退役。
- 迁移：新增 `0038-drop-application-endpoint`（MySQL/Kingbase，脚本只含 `DROP TABLE IF EXISTS`，不带预检、后验与回滚资产，
  一次性删除该派生表），登记 `execution-manifest.json` step 38 与 [数据库迁移索引](../../scripts/sql/README.md)。
- 前端：删除无人引用的 `workplace/components/auth-access-panel.vue`（其「应用端点」格即该计数），`AuthAccessStats` 类型、
  体检页类别下拉与副标题同步收敛；应用详情「端点信息（只读）」卡片保留，数据仍走 `getByAppId`，只是后端改为派生。

#### 验证与边界

- Java 8 下 `mvn -o test -pl authorization-server`：1172 tests，0 failures，0 errors（1 skipped），含
  `ApplicationProvisioningPolicyTest`、`WorkspaceServiceImplTest`、`ClientConfigDriftApplicationServiceTest`、
  `PhaseZeroArchitectureBaselineTest`（表基线移除 `sys_application_endpoint`）与
  `SparkIamMigrationExecutionManifestContractTest`（step 38 与文件前缀对齐）。
- 前端：`vue-tsc --noEmit --skipLibCheck`、`eslint`、`vitest run`（25 文件 / 118 用例）全部通过。
- 本机 `mysql_web / apollo_admin` 已执行删表（29 行派生副本直接丢弃，不保留回滚资产）。
  目标环境仍需按门禁在「端点派生化版本全量发布且回滚窗口已过」后执行，执行前不要用旧版本回滚。
