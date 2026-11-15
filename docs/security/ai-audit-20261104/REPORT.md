# 安全审计报告 — spark-iam-server（run-2，受限范围 standard）

- 运行编号：`spark-iam-server-20261104-run-2`  
- 生成时间： 2026-11-04T14:06:25+0800  
- 基线： `2f6a05e7a4116c2889a16a3e00dfe0ca24c04871`（worktree 仅有 docs 变更）  
- 方式：**standard、受限范围、源码优先**  
- 前次运行： `run-1`（quick, source-only, 0 confirmed / 7 needs_validation）  
- 覆盖账本：15 个单元 —— candidate 11、deferred 2、out_of_scope 2  
- 发现：**1 confirmed（已确认）**、7 needs_validation（待验证）、3 rejected（已反驳）  
- 执行边界：只运行仓库现有单元/集成测试（离线 Maven、无应用启动、无数据库、无外部网络）；未做运行期 PoC。

## 1. 结论先行

这次重走把 run-1 的线索收敛成一条**已观察到结果**的高危发现和一组**源码已定位、只差环境事实**的候选。

**Confirmed（有观察结果）**

| ID | 严重性 | 结论 |
| --- | --- | --- |
| `iam-admin-bearer-token-audience` | **high** | 管理面 Bearer 接受任意客户端签发的用户令牌（缺客户端/受众/角色绑定） |

最具决定性的观察来自仓库自带测试：

- `SpringWebConfigurationIntegrationTest#enabledFlagAllowsHumanTokenFromNonMasterClient`：MockMvc `GET /admin/probe` 携带 `app-a`（非管理客户端）的人令牌返回 **200 OK**；
- `ApolloProtocolSecurityConfigurationTest#matchesOnlyIdmAndExplicitApolloPublicEndpoints`：协议链不匹配 `/admin/users` 与 `/password-security`；
- `#assemblesOnlyOneProtocolChainAndPermitsMatchedRequests`：`/admin/users` 被 `FilterChainProxy` 直接放行。

也就是说，管理面只有“令牌是不是一个 active 的人令牌”这一道判定，没有“这个令牌是不是管理端签发的、主体是不是管理员”的判定。
后续所有高危链（数据源、工单 SQL、全局 scope/claim、OSS 配置）都建立在这一步之上。

**Needs validation（源码已定位，缺运行期/部署事实）**

| 优先级 | ID | 核心问题 | 第一个验证动作 |
| --- | --- | --- | --- |
| P0 | `legacy-prefix-tenant-header-trust` | `tenantId` 请求头直接成为 SQL 租户；裸前缀可跨租户读写 | 隔离库无凭证 `POST /password-security/list` 带 `tenantId: B`，看是否返回 B 的行 |
| P0 | `legacy-prefix-anonymous-reachability` | 四个历史裸前缀在应用层无任何认证，含完整 CRUD 与短信发送 | 隔离实例无凭证请求四个前缀的只读端点，记录状态码；再核对反代 allowlist |
| P1 | `datasource-config-arbitrary-jdbc` | 数据源 host/port/db 无 allowlist，工单前置查询触发任意出站 JDBC 连接 | 隔离监听器 + 普通令牌保存 datasource 并触发工单 save，观察连接 |
| P1 | `work-order-prequery-unguarded` | 模板 SQL 无校验，工单 save/update 在 step-up 前执行 preQuerySql | 隔离库用 `preQuerySql=SELECT SLEEP(3)` 的模板保存工单，测响应时间 |
| P1 | `admin-missing-function-authorization` | 全仓无方法级授权；管理面只有认证与少量 master 检查 | 只读角色用户调用 `POST /admin/user/update`，期望 403 |
| P1 | `sensitive-operation-coverage-gap` | 572 个管理端点仅 21 个 step-up，551 个未覆盖且无反向门禁 | 按矩阵 CSV 对前 10 个未覆盖端点做低权限 dry-run |
| P2 | `default-service-token` | 两个内部端点共用仓库内 43 字节默认 token，默认开启 | 不设 env 启动，用默认 token 请求两个 `/internal/**` 端点 |

> `needs_validation` 不带严重性。P0/P1 是**验证顺序**，不是已定级漏洞。

## 2. 范围与限制

覆盖：管理面 Bearer/授权、SecurityFilterChain 组合、四个历史裸前缀、请求上下文租户、工单模板与执行、数据源配置、step-up 覆盖、内部服务 token、BFF 重定向/CSRF、请求日志敏感字段。

未覆盖：`spark-iam` 协议内核（redirect_uri/PKCE/state/nonce/code 重放）、OSS/社交/Flow/数据保护逐条实现、登录 TOTP、部署清单与网关策略。

执行限制：没有 OS 级沙箱，因此**没有启动应用、没有连数据库、没有发起任何网络请求**。`confirmed` 仅来自仓库自带测试的观察结果；“真实令牌签发/部署路由/出站网络”仍属未验证事实。

## 3. 已确认（Confirmed）

### `iam-admin-bearer-token-audience` — 管理面 Bearer 接受任意客户端签发的用户令牌（缺客户端/受众/角色绑定）

- 严重性: **high**（likelihood high / impact high）
- 置信度： high

/admin/** 的唯一认证边界 IamAdminBearerInterceptor 只检查访问令牌是否 active、是否 client_credentials、是否存在身份与租户；不校验 registeredClientId、audience、scope 或管理角色。仓库自身的集成测试显式断言非 master 客户端（app-a）的人令牌可以访问 /admin/probe 并返回 200。两个 SecurityFilterChain 分别只匹配协议白名单与 /bff/**，都不匹配 /admin/**；由于存在自定义链，Spring Boot 默认的强制认证链不会装配。因此任何持有一个有效用户访问令牌的主体都能调用其租户内绝大多数管理接口（21 个 step-up 端点仍受一次性证据约束，但挑战端点对同一用户开放）；全局表（如 sys_oauth_scope、sys_scope_claim_mapper、sys_oss_storage_config、sys_work_order_template）不受租户过滤，影响可扩散到平台级配置。

**关键证据**

- `authorization-server/src/main/java/com/github/sparkzxl/oauth/bootstrap/config/SpringWebConfiguration.java:43` — IamAdminBearerInterceptor 只注册到 /admin/**，没有其他授权拦截器。
- `authorization-server/src/main/java/com/github/sparkzxl/oauth/iam/authorization/infrastructure/config/ApolloProtocolSecurityConfiguration.java:49` — 协议 SecurityFilterChain 仅 requestMatcher(protocolRequestMatcher)，不匹配 /admin/**。
- `user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/infrastructure/config/BffRuntimeConfiguration.java:594` — BFF SecurityFilterChain 仅匹配 /bff/**。
- `authorization-server/src/test/java/com/github/sparkzxl/oauth/bootstrap/config/SpringWebConfigurationIntegrationTest.java:97` — enabledFlagAllowsHumanTokenFromNonMasterClient：registeredClientId=app-a 的人令牌访问 /admin/probe 期望 200 OK。
- `authorization-server/src/test/java/com/github/sparkzxl/oauth/iam/authorization/infrastructure/config/ApolloProtocolSecurityConfigurationTest.java:79` — assertPassesThrough(filterChain, "/admin/users")：/admin/users 不经过任何 SecurityFilterChain。
- `AGENTS.md:61` — 项目自述 /admin/** 属于 Resource Server，应校验 iss/aud/有效期/Scope 并执行领域权限判断；实现未做到。

**观察结果**

2026-11-04 以 Zulu 8 离线执行：SpringWebConfigurationIntegrationTest 5/5 通过、ApolloProtocolSecurityConfigurationTest 2/2 通过、IamAdminBearerInterceptorTest 34/34 通过。其中 enabledFlagAllowsHumanTokenFromNonMasterClient 观察到 MockMvc GET /admin/probe 携带 app-a 的人令牌返回 200 OK、body=42；matchesOnlyIdmAndExplicitApolloPublicEndpoints 观察到协议 RequestMatcher 不匹配 /admin/users 与 /password-security；assemblesOnlyOneProtocolChainAndPermitsMatchedRequests 观察到 /admin/users 被 FilterChainProxy 直接放行。

**修复方向**

在 IamAdminBearerInterceptor 绑定上下文之前增加两道判定：(1) registeredClientId 必须属于显式配置的管理客户端允许清单（例如 master / 管理控制台 client）；(2) 主体必须具有管理 authority 或管理 scope（来自授权聚合的 authorizedScopes 或身份 authorities）。不满足返回 403。自服务路径（SelfServiceTenantPolicy 白名单）保持现有例外。同时把“管理客户端清单”做成 @ConfigurationProperties，禁止散落字面量；补充负向测试：非管理 client 令牌 403、无管理 authority 的用户 403、管理 client + 管理角色 200。

## 4. 待验证（Needs validation，按验证优先级排序）

### P0 `legacy-prefix-tenant-header-trust` — 请求上下文无条件信任 tenantId 请求头，裸前缀可被跨租户读写

sparkzxl-boot-starter 的 BootContextFilter 在 /* 上以最高优先级把 HTTP 头 tenantId 原样写入 RequestLocalContextHolder；MyBatis-Plus TenantLineInnerInterceptor 随后用该值拼 tenant_id 条件，MetaObjectHandler 在 insert 时也用它填充 tenant_id。对于未被可信边界覆盖的四个裸前缀，未认证调用者可用 tenantId: <victim> 选择任意租户，读写/删除该租户的密码策略、用户-角色关系与密钥审计记录。

**阻断事实**

- 需要至少一个裸前缀在部署中可达（与 C3 同一阻断事实）。
- 需要知道/猜测受害租户标识；租户标识是 URL slug 且出现在 /{tenant}/auth/login，通常可枚举。
- Nacos 是否覆盖 mybatis-plus.data.enable-tenant 未在仓库内证明。

**验证计划**

- 本地/隔离：隔离库准备两个租户 A/B；无凭证 POST /password-security/list 带 tenantId: B，观察是否返回 B 的行。；再用 POST /password-security/save 带 tenantId: B 写入一行测试策略，确认 B 可见；测试后清理。；禁止对共享 dev/生产执行；只在一次性测试库验证。
- 部署侧：核对部署配置与网络策略，确认运行期事实。

### P0 `legacy-prefix-anonymous-reachability` — 四个历史裸前缀在应用层没有任何认证/授权控制

/password-security、/user-role-relation、/social-provider-secret-audit、/openapi/sms 四个控制器提供完整 CRUD（page/list/getById/save/update/delete/import/export）与短信发送，但都不在 /admin/** 拦截器路径内；全仓无方法级授权，两个 SecurityFilterChain 也不匹配这些路径。应用层对它们没有任何认证。

**阻断事实**

- AS 端口 8701 是否被反向代理暴露这四个前缀，仓库内没有 ingress/路由清单；部署文档只说明 AS 应对内网 loopback 暴露。
- spark-iam.enabled 是否在 Nacos 为 true；为 false 时连 /admin/** 边界也不装配（更差，不是更安全）。
- 短信平台是否启用决定 /openapi/sms 是否产生真实成本。

**验证计划**

- 本地/隔离：对隔离实例无凭证、低频请求四个前缀的只读端点（page/list/getById），记录状态码；2xx 即应用层无认证。；若外部不可达，仍应按“内部横向移动/同 Pod 调用”评估；修复方向是迁移到 /admin/** 或统一认证层。
- 部署侧：检查生产反向代理/网关的路由 allowlist，确认这四个前缀是否被转发到 8701。

### P1 `datasource-config-arbitrary-jdbc` — 管理面数据源配置可指向任意主机，并经工单前置查询建立 JDBC 连接（SSRF/凭据滥用）

/admin/datasource-config save/update 只做 dbType 枚举、host 非空、port 范围与长度校验，host/port/databaseName 原样拼进 JDBC URL；密码明文入库。工单 QUERY_DRIVEN 的 save/update（无 step-up）会调用 DataSourceManagerFactory.getOrCreate，HikariDataSource 构造即建立连接，随后执行模板中的 preQuerySql。因此任何通过 /admin/** 边界的用户可让服务端连接任意可达 host:port，并以攻击者提供的凭据执行 SQL；databaseName 可注入 allowLoadLocalInfile/allowUrlInLocalInfile 等 JDBC 参数。

**阻断事实**

- 需要出站网络可达目标 host:port；部署网络策略未在仓库内。
- 需要有效用户令牌（与 C1 同一前提）。
- 是否已存在可用数据源/模板，或攻击者能否自行创建（当前源码允许自行创建）。

**验证计划**

- 本地/隔离：隔离环境启动一个受控 MySQL/监听器；用普通用户令牌保存 datasource 指向它，再创建模板与工单触发连接；观察监听器收到连接。；只做连接性验证，不执行破坏性 SQL；用一次性库与一次性凭据。
- 部署侧：检查生产出站网络策略与数据源账号最小权限；修复方向是 host allowlist + 私网地址拒绝 + step-up。

### P1 `work-order-prequery-unguarded` — 工单前置查询在 step-up 之前执行，模板 SQL 无任何语义校验

工单模板 save/update 不做 SQL 语义校验，只检查非空与 {{pre. 占位符；preQuerySql 在任何模式下（不限于 QUERY_DRIVEN）都会被 buildPreQuerySql 取出，并在工单 save/update 时通过 JdbcTemplate.query 执行。工单 save/update 没有 @SensitiveOperationGuarded，唯一受守卫的是 /executeSQLById。模板表是全局表（ignore-table），可被任一租户用户创建/覆盖，其他租户使用同一模板时会在自己的数据源上执行被篡改的前置查询。

**阻断事实**

- 需要运行期数据源与至少一个模板字段；仓库内无法观察实际执行。
- 查询结果不回显（盲注/时间型），需用 SLEEP 或错误差异验证。
- 数据库账号权限决定 LOAD_FILE/OUTFILE 等副作用是否可行。

**验证计划**

- 本地/隔离：隔离测试库：创建 STRUCTURED 模式模板，preQuerySql 设为 SELECT SLEEP(3)，保存工单，测量响应时间；确认前置查询在 save 阶段执行。；确认模板 update 可覆盖其他租户正在使用的全局模板（用两个测试租户验证）。；修复方向：模板写入与工单执行分离（模板仅平台管理员、加 step-up），前置查询改为只读且禁止多语句/危险函数，或移除 save 阶段的执行。
- 部署侧：核对部署配置与网络策略，确认运行期事实。

### P1 `admin-missing-function-authorization` — 管理面无服务端功能级授权，仅靠 Bearer 认证与少量 master 检查

authorization-server/src/main 与 user-web-bff/src/main 中 @PreAuthorize/@Secured/@RolesAllowed/hasAuthority/hasRole/@EnableMethodSecurity 均为 0；没有 @Aspect、SecurityContextHolder 使用或权限过滤器。管理面唯一的角色类检查是 /admin/protection/reveal-audit/** 的 userType=master，以及 OSS 平台管理与两处 master 租户判断，覆盖不到绝大多数端点。第 051 期 step-up 是“新鲜度/一次性证据”控制，不是角色授权，且挑战端点本身对任意登录用户开放。

**阻断事实**

- 仓库内没有“低权限租户用户 vs 租户管理员”的角色数据与判定点，无法从源码确定产品是否本来就认为所有登录用户等价。
- 051 的 step-up 在非 master 租户当前可能 fail-closed（FACTOR_REQUIRED），会掩盖部分端点的可达性。
- 网关/WAF 是否在 /admin/** 前追加角色校验不在本仓库。

**验证计划**

- 本地/隔离：隔离环境创建只读角色用户，携带其 Bearer 调用 POST /admin/user/update 修改自身 userType/rbacData，期望 403；若 2xx 则确认垂直越权。；同一用户调用 POST /admin/application/client/update 修改 redirectUri，观察是否仅靠前端隐藏。；核对真实角色模型与前端菜单/按钮权限是否只是展示层；若后端无对应判定，记录为系统性授权缺失。
- 部署侧：核对部署配置与网络策略，确认运行期事实。

### P1 `sensitive-operation-coverage-gap` — step-up 仅覆盖 21/572 个管理端点，且没有反向覆盖门禁

96 个 /admin 控制器共 570 个处理方法（加上 2 个绝对路径方法为 572），只有 21 个 @SensitiveOperationGuarded，分布在 11 个控制器；551 个端点未接入 step-up。架构测试只做正向检查（标注方法必须调用守卫）与场景覆盖，不要求危险端点必须标注，也没有豁免清单。

**阻断事实**

- 端点的实际敏感度取决于产品角色模型与部署暴露面，源码无法单独定级。
- 部分未覆盖端点可能被设计为普通配置；需要产品确认分级。

**验证计划**

- 本地/隔离：用矩阵 CSV（./endpoint-stepup-matrix.csv）逐项确认前 10 个高风险未覆盖端点的业务影响。；对低权限用户 dry-run（不存在 ID/只读路径），观察是否仅靠前端隐藏。；修复方向：建立“端点 × 敏感度 × 副作用”清单，对凭据/密钥/策略/跨租户写入默认要求 step-up，并加 ArchUnit 反向门禁。
- 部署侧：核对部署配置与网络策略，确认运行期事实。

### P2 `default-service-token` — 内部服务 Bearer 使用仓库内共享默认值（43 字节）

bootstrap.yml 为 interaction-completion 与 sensitive-operation context-invalidation 提供同一个默认 service-token 字面量（43 字节），并默认 enabled=true；比较是常量时间且要求 >=32 字节，所以弱点不是比较实现，而是“未设置 env 时使用公开默认值”。发布清单只明确要求生产覆盖 context-invalidation 的 token，interaction-completion 的清单段落允许“两侧均未设置”。

**阻断事实**

- 生产是否覆盖两个 env 无法从仓库确认（无 K8s/部署清单）。
- /internal/** 是否仅内网可达属于部署网络事实。
- interactionId 的熵与可见性未验证。

**验证计划**

- 本地/隔离：隔离启动且不设置 env，用默认 token 请求两个内部端点：401 表示被拒，404/202 表示默认值被接受。；修复方向：删除默认值，启动时 fail-fast（如同 security-audit ingress 的 >=32 字节构造校验），并强制两侧 env。
- 部署侧：检查生产部署清单/Nacos 是否显式覆盖两个 token；确认 /internal/** 网络策略。

## 5. 已反驳（Rejected）

- `bff-cookie-csrf-missing` — 源码已强制 __Host- 前缀对应 Secure，并设置 HttpOnly 与 SameSite=Lax；受保护 BFF 管理路径的非安全方法要求 X-CSRF-Token。未发现所声称的缺失。与 run-1 源码一致（HEAD 未变）。
- `bff-open-redirect` — return_path 经过绝对 URI/authority/前缀拒绝，并相对部署 browserOrigin 解析；未发现可绕过到外部域名的路径。与 run-1 源码一致（HEAD 未变）。
- `social-provider-config-log-secret` — 可达的 save/update DTO 不含密钥；含密钥的 /{id}/secret 端点没有 @HttpRequestLog。未发现该泄露路径。

## 6. 覆盖与退出状态

| 状态 | 单元数 | 说明 |
| --- | --- | --- |
| candidate | 11 | |
| deferred | 2 | |
| out_of_scope | 2 | |

未覆盖单元已在 `coverage-ledger.json` 标注 `out_of_scope` / `deferred`，并在 `unresolved` 写明缺口；本次不声称全量覆盖。

## 7. 修复 backlog 建议

| 优先级 | 动作 | Owner 建议 | 回归测试 |
| --- | --- | --- | --- |
| P0 | 管理面 Bearer 按路径分 resource：`/admin/**`（console）限 `userType=master`；`/admin/api/v1/**`（HTTP SDK）不限 userType；未绑定 resource → 403 | authorization-server / shared security | console 非 master → 403；SDK 面普通用户按设计放行；未绑定 resource → 403 |
| P0 | 四个裸前缀迁移到 `/admin/**` 或统一认证层；迁移前在网关侧拒绝 | authorization-server + 部署 | 无凭证请求四前缀 → 401/403 |
| P0 | 禁止从请求头直接取租户：裸前缀/非受控路由 fail-closed，或把 `tenantId` 头限定在可信过滤器后 | shared security + bootstrap | 带 `tenantId` 头无凭证请求 → 401/403；`/admin` 仍按身份租户 |
| P1 | 数据源配置加 host/私网 allowlist、密码加密、step-up；工单前置查询只读且禁止危险函数 | platform | 私网 host → 400；未 step-up 保存 → 403 |
| P1 | 模板写入与工单执行权限分离；save/update 不再执行 preQuerySql 或加 step-up | platform | `SELECT SLEEP` 模板 save 不执行；执行端点仍需 step-up |
| P1 | 建立端点风险分级与 step-up 反向门禁（未标注必须显式豁免） | shared + architecture tests | 新增高风险端点未标注 → 架构测试失败 |
| P2 | 删除内部 token 默认值，启动 fail-fast，生产强制 env | iam/authorization + deploy | 未设 env 启动失败；默认 token 请求 → 401 |

## 8. 产物清单

- `findings.json` — 机器可读（已通过 skill validator）
- `coverage-ledger.json` — 15 个覆盖单元（已通过 validator）
- `endpoint-stepup-matrix.csv` — 572 个 `/admin/**` 处理方法 × step-up 标注 × 文件行号
- `FINDINGS-DETAIL.md` — 每条 finding 的完整 trace/证据
- `NEEDS-VALIDATION.md` — 阻断事实与验证计划
- `evidence/boundary-unit-tests.txt` — 已执行测试的命令与结果

## 9. 诚实声明

本报告没有把源码推断写成“已复现漏洞”。`confirmed` 只有 1 条，因为它有仓库测试的观察结果；其余 7 条虽然代码路径完整，但决定性事实（真实令牌、部署路由、出站网络、运行期数据源）不在仓库内，按技能要求保留为 `needs_validation`，不分配严重性。
