# AI 对抗式代码审计计划（spark-iam-server）

- 主目录编号：**053**（原 pending 0010）
- 日期：2026-11-04
- 状态：**已执行（run-2，2026-11-04/05）**。执行产物见 [`docs/security/ai-audit-20261104/`](../security/ai-audit-20261104/README.md)：1 confirmed（high）、7 needs_validation、3 rejected；修复方案与 Path 改造计划为设计稿，未修改代码。本文件保留为审计方法与范围记录，不再作为待开工计划。
- 审计基线：`2f6a05e`（执行前重新固定 HEAD，并把 SHA 写入证据目录）
- 审计范围：`authorization-server`、`user-web-bff`、`security-crypto`、`integrations`、`shared-kernel`
- 只读依赖：`spark/spark-iam`（协议内核与认证框架）、`spark/spark-user-web`（前端契约）、`spark/apollo-gateway-server`（部署边界）
- 不在范围：生产环境渗透、拒绝服务、社工、第三方供应商系统、真实用户数据、未授权的外部网络探测

---

## 0. 结论先行

本计划不是“跑一遍扫描器”，而是把 **AI 作为红队研究员**使用：每个审计单元先提出可证伪的攻击假设，再同时用两条独立路径（代码路径证明 / 本地可复现 PoC）取证，最后由对抗验证者尝试推翻。只有**能指到文件行号、能说明前置条件、能被复现或被代码路径严格证明**的结论才进入报告；其余降级为“疑似/待验证”，不冒充漏洞。

静态侦察已经给出 5 个高价值起点（详见 §4）：

1. `/admin/**` 的 Bearer 校验接受**任意客户端签发的用户 Access Token**，未校验 client、audience 或 scope；
2. 全仓**未发现方法级授权注解**（`@PreAuthorize` / `hasAuthority` 等 0 处），管理面权限目前主要靠“登录 + 租户隔离 + 21 个敏感操作守卫”；
3. 4 个历史裸前缀（`/password-security`、`/user-role-relation`、`/social-provider-secret-audit`、`/openapi/sms`）不在 `/admin/**` 拦截器路径内，实际匿名可达性必须在 W0 运行时确认；
4. 工单能力可按模板生成并执行任意 SQL，且 **`QUERY_DRIVEN` 模板的 save/update 阶段会先执行前置查询**，该阶段没有步进守卫；
5. 约 556 个 `/admin/**` 端点中只有 **21 个**接入 `@SensitiveOperationGuarded`，高危面覆盖存在系统性缺口。

这些是**审计假设**，不是已确认漏洞。H-01/H-02 若在本地复现成功，按“认证/授权绕过”定为 Critical。

---

## 1. 目标与非目标

### 目标

- 以攻击者视角回答四个问题：
  1. 未登录者能到哪里？
  2. 任意已登录用户（含第三方应用用户）能到哪里？
  3. 单一租户管理员能否越出租户、越出角色、越出 MFA？
  4. 拿到 Redis、数据库、构建产物或一条内部服务凭据后，能放大到什么程度？
- 产出一份可执行的**发现登记册**（confirmed / suspected / refuted 三态），每条含代码位置、前置条件、攻击路径、影响、修复建议与回归测试建议。
- 为下一阶段修复提供排序，而不是追求“发现数量”。

### 非目标

- 不重复审计已闭环项：051 步进主链路、050 内省范围登记、048 失败契约、049 契约分发。只审计它们的**残余缺口**（例如覆盖遗漏、参数绑定、旁路）。
- 不做业务功能验收、性能压测、代码风格审查、依赖升级建议清单。
- 不在共享 dev 环境做破坏性 SQL、批量撞库、短信轰炸或持久化后门。
- 不把“框架源码里存在某能力”直接当成宿主已启用；以宿主装配、配置与运行期证据为准。

---

## 2. 攻击者模型

| 编号 | 攻击者 | 初始能力 | 主要目标 |
| --- | --- | --- | --- |
| A1 | 未登录公网用户 | 可访问注册/登录/协议端点 | 账号接管、枚举、短信/邮件滥用、开放重定向 |
| A2 | 第三方应用普通用户 | 持有任一已登记 client 的 Access Token / ID Token | 用普通用户令牌访问管理面、读取他人数据 |
| A3 | 单租户管理员（低权限角色） | 合法管理会话 + 自己的 MFA 因子 | 越权调用未授权端点、跨租户、任意 SQL、读取密钥 |
| A4 | 会话窃取者 | 拿到 BFF Cookie / CSRF Token / 一次性证据 | 会话固定、CSRF、证据重放、租户切换 |
| A5 | 内鬼 / 基础设施失陷 | Redis、数据库、密钥目录或 CI 产物 | 令牌伪造、会话注入、密钥外带、审计抹除 |
| A6 | 供应链攻击者 | 依赖、构建、发布包 | 恶意依赖、快照替换、配置默认值利用 |

信任边界按仓库既有定义：`/oauth/**` 协议面、`/bff/**` 应用会话面、`/admin/**` 管理面、`/internal/**` 服务间面。**同进程部署不等于可以跨边界调用**，审计时按四个独立信任域处理。

---

## 3. 攻击面地图（静态侦察结果）

| 面 | 规模 / 入口 | 关键代码锚点 | 首要风险 |
| --- | --- | --- | --- |
| 管理面 | 96 个 Controller、约 556 个 `/admin/**` 处理方法 | [IamAdminBearerInterceptor.java](../../authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/shared/infrastructure/security/IamAdminBearerInterceptor.java)、[SpringWebConfiguration.java](../../authorization-server/src/main/java/com/github/sparkzxl/oauth/bootstrap/config/SpringWebConfiguration.java) | 令牌受众、功能级授权、租户上下文、步进覆盖 |
| 协议面 | `/oauth/**`、`/.well-known/**` | `spark-iam` 协议内核 + 宿主装配 | redirect/PKCE/state/nonce/code 重放、client 认证 |
| BFF 面 | `/bff/**` 5 个控制器 | [ApolloWebBffAuthenticationFilter.java](../../user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/infrastructure/security/ApolloWebBffAuthenticationFilter.java)、[BffAdminApiController.java](../../user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/interfaces/controller/BffAdminApiController.java) | CSRF、会话固定、开放重定向、代理边界 |
| 服务间面 | `/internal/interaction-completions`、`/internal/sensitive-operation/context-invalidations`、`/internal/security-audit/events` | 各 Controller + `*Service.authorize` | 默认凭据、常量时间比较、主体枚举、越权作废 |
| 公开账号面 | `/{tenant}/registration/**` | [PublicAccountHttpFilter.java](../../authorization-server/src/main/java/com/github/sparkzxl/oauth/administration/principal/infrastructure/security/PublicAccountHttpFilter.java) | 来源校验、票据绑定、限流、枚举、密码重置 |
| 历史裸前缀 | `/password-security`、`/user-role-relation`、`/social-provider-secret-audit`、`/openapi/sms` | 4 个 Controller | **不在 `/admin/**` 拦截器内**；匿名可达性未知，短信接口可被滥用 |
| 高危业务 | 工单 SQL、数据保护、签名密钥、OSS、社交登录、Flow | `WorkOrderSqlBuilder`、`WorkOrderServiceImpl`、`DataSourceManagerFactory` | 任意 SQL、SSRF、密钥外带、模板注入 |
| 密码学 | keyring、AES-GCM、HMAC、BCrypt/PBKDF2 | `security-crypto`、`PasswordUtils` | IV/AAD、密钥轮换、弱哈希参数、时序 |
| 持久化 | MyBatis-Plus 租户拦截器、88 处 `@InterceptorIgnore` | `*Mapper.java`、`*RepositoryImpl` | 漏租户谓词、缓存键污染、跨租户读写 |
| 日志/审计 | 458 处 `@HttpRequestLog`、审计 outbox | 各 Controller、`SecurityAuditOutbox*` | 口令/令牌/PII 入日志、日志注入、审计可抹除 |

> 说明：556 / 21 / 88 / 458 均由当前源码统计得出；执行审计时重新统计，避免基线漂移。

---

## 4. 优先攻击假设（按验证顺序）

### P0：先证伪，失败即阻断后续结论

#### H-01 管理面 Bearer 是否接受任意 client 的用户令牌？

- **代码事实**：拦截器只校验 `AuthorizationTokenType.ACCESS_TOKEN`、`isActive()`、非 `client_credentials`、存在 `identity`，**没有校验** `registeredClientId` 是否属于管理端、也没有校验 `aud` / scope。
- **框架事实**：`spark-iam` 在授权码与扩展 grant 签发时都会 `authorizationService.save(...)`（刷新轮换同一授权聚合），令牌在 Redis 有索引，可被 `findByToken` 查到。
- **攻击路径**：普通用户登录任一业务 client → 取得 Access Token → `curl -H "Authorization: Bearer <token>" /admin/user/page`。
- **判定**：若返回业务数据 → **Critical（认证/受众绕过）**；若 403/401，记录实际阻断层（全局 SecurityFilterChain？client 限制？）并解释原因。
- **验证**：本地起 AS + MySQL/Redis，注册一个测试 client，走授权码 + PKCE 拿令牌；分别用管理端令牌与第三方令牌请求 3 个只读、3 个写入端点。

#### H-02 管理面是否存在服务端功能级授权？

- **代码事实**：`authorization-server` 主源码未发现 `@PreAuthorize` / `hasAuthority` / 权限守卫（0 处）；`userType` 只在揭示审计拦截器里使用。
- **攻击路径**：创建“只读”角色管理员 → 直接调用删除/改密/发布 Flow/轮换密钥端点 → 观察是否仅靠前端隐藏按钮。
- **判定**：低权限角色能完成未授权写操作 → **Critical/High（垂直越权）**；若所有管理员按设计等价，则记录为“产品模型确认”，并转为检查租户隔离与 MFA。
- **注意**：不要用真实数据；用测试租户 + 不存在 ID / dry-run 路径，避免不可逆副作用。

#### H-03 四个历史裸前缀是否匿名可达？

- **代码事实**：`SpringWebConfiguration` 只把 `/admin/**` 交给 `IamAdminBearerInterceptor`；裸前缀不在其中。
- **未知**：`sparkzxl-jwt-starter` / 全局 SecurityFilterChain 是否统一要求认证，静态源码不在本仓，必须运行期确认。
- **攻击路径**：无 Cookie、无 Bearer，直接请求：
  - `GET /openapi/sms/sendVerificationCode?mobile=...&smsTemplateEnum=...`（短信滥用 / 成本攻击）
  - `POST /password-security/page`、`/user-role-relation/page`、`/social-provider-secret-audit/page`（安全策略与密钥审计读取）
- **判定**：任一返回 2xx → **Critical/High**；若全部 401/403，记录实际拦截器，并把这些路径列为“依赖全局链”的脆弱点（后续新增过滤器时容易回归）。

#### H-04 工单能力是否等于“管理员可执行任意 SQL”？

- **代码事实**：
  - `WorkOrderSaveDTO` 只接收 `templateId` + 字段值，SQL 由模板生成并存入 `WorkOrder.orderSql`；
  - `save` / `update` 在 **`QUERY_DRIVEN` 模式下、没有步进守卫**时会先执行 `preQuerySql`；
  - `executePrepared` 用 `ScriptUtils` 在**模板指定的数据源**上执行多语句；
  - 异常信息 `"数据库操作失败: " + errorMsg` 回显给调用方，错误日志打印完整 SQL。
- **攻击路径**：低权限管理员（若能管理模板）创建 `QUERY_DRIVEN` 模板 → 前置查询指向敏感表 → 保存工单即触发查询；或构造模板在目标数据源执行 DML/DDL。
- **判定**：模板管理权限与执行权限未分离 → **Critical/High**；仅平台级超管可用 → 降为中危配置风险，但仍需检查数据源越租户与错误回显。
- **验证**：本地独立库，创建只读账号与测试表；模板/字段/工单三层权限分别用不同角色验证。

#### H-05 敏感操作守卫覆盖是否完整？

- **代码事实**：556 个管理端点、21 个 `@SensitiveOperationGuarded`；架构测试只保证“标注了注解的方法体内必须调用守卫”，**不保证“所有危险端点都标注”**。
- **攻击路径**：枚举未标注但具副作用/高价值的端点：工单 save/update、数据源配置、社交 provider 配置、租户 SSO 策略、角色/授权分配、用户更新、OSS 配置、Flow 定义修改。
- **判定**：未覆盖端点可造成凭据/密钥/租户级影响 → **High**；纯展示/低影响端点降级。
- **产出**：一张“端点 × 数据敏感度 × 副作用 × 是否需 step-up”的矩阵，作为修复 backlog。

### P1：高价值，需完整攻击链

| 编号 | 假设 | 代码锚点 | 验证要点 |
| --- | --- | --- | --- |
| H-06 | 88 处 `@InterceptorIgnore` 中存在缺少显式 `tenant_id` 谓词或缓存键未带租户的读写 | 各 `*Mapper.java`、`*Cache.java` | 逐条核对“忽略隐式条件后，显式条件是否等价”；构造双租户同 ID 数据 |
| H-07 | TOTP 同一时间窗内可重放；SMS 验证码可撞库/重放；挑战与主体/租户/参数绑定不完整 | `ApolloTotpVerificationMethodHandler`、`SmsCodeServiceImpl`、`SensitiveOperationChallengeService` | 捕获同一 6 位码重复提交；并发消费同一证据；改参数后重放 |
| H-08 | BFF 会话/CSRF 边界存在旁路：`/bff/login` 开放重定向、`/bff/logout` 未受保护、代理头注入 | `ApolloWebBffAuthenticationFilter`、`BffResponseAssembler.normalizeReturnTo`、`RestTemplateBffAdminApiClient` | 构造 `return_path=//evil`、`/\evil`、编码绕过；伪造 `X-Tenant-Id` / 签名头 |
| H-09 | OAuth 协议实现存在 redirect_uri 前缀匹配、PKCE 降级、state/nonce 缺失、code 重放/并发兑换 | `spark-iam` 协议内核；宿主 `ApolloSsoTenantIsolationFilter` | 建立协议负向矩阵：错误 redirect、无 PKCE、plain challenge、重复 code、跨 client code |
| H-10 | `aud` / resource / 内省范围跨 client 穿透 | `ApolloTenantIntrospectionScopePolicy`、`ApolloIntrospectionScopeProperties` | 关闭 `caller-audience-match` 时的跨 client 内省；未登记目标；限流绕过 |
| H-11 | 服务间默认 token 已入库，未覆盖 env 的部署可被预测 | `bootstrap.yml` 中 `INTERACTION_COMPLETION_SERVICE_TOKEN` / `SENSITIVE_OPERATION_CONTEXT_INVALIDATION_TOKEN` 默认值 | 检查所有 profile、部署清单、K8s env；用默认值调用内部端点 |
| H-12 | 密钥/口令明文回显或落库：`appSecret`、社交 provider secret、数据源密码 | `ApplicationVO`、`SocialProviderConfigVO`、`DatasourceConfig` | 逐字段核对 `@JsonIgnore`、掩码、加密与审计；检查日志与前端复制行为 |
| H-13 | 458 处 `@HttpRequestLog` 可能记录请求体中的口令、验证码、Token、Secret | 各 Controller、`sparkzxl-log` 切面 | 抓取日志，构造含敏感字段的请求，确认是否脱敏 |
| H-14 | OSS/附件上传存在 SSRF、路径穿越、越权下载、分片竞态 | `OssStorageManagementController`、`OssAttachmentAccessController`、`FileChunkController` | 自定义 endpoint 指向内网；`../` 文件名；他人 attachmentId；并发完成分片 |
| H-15 | 社交登录存在 provider 回调 SSRF、账号绑定接管、state 未绑定 | `ApolloSocialInteractionService`、`SocialCallbackUriFactory`、`SocialProviderConfig*` | 伪造 provider 响应；绑定已存在主体；复用 state；issuer 校验 |
| H-16 | Flow 引擎存在表达式/模板注入或任意动作执行 | `PlatformFlow*`、`TenantFlow*`、`FlowDraftImpactAnalyzer` | 在 Flow 定义中注入 SpEL/OGNL/模板；退役的 edge action 是否仍可触发 |
| H-17 | 公开注册/找回密码存在账号枚举、限流绕过、票据替换、邮件/短信滥用 | `PublicRegistrationController`、`PublicAccountRequestVerifier`、`PublicAccountHttpFilter` | 时序枚举；替换流程字段；并发 CAS；XFF 伪造；ALTCHA 关闭时降级 |
| H-18 | 依赖/构建链存在已知 CVE 或可变快照 | `pom.xml`、`init/SHA256SUMS`、发布脚本 | SBOM + CVE 查询；检查 SNAPSHOT、仓库优先级、校验和 |
| H-19 | Redis/数据库失陷可导致会话注入、令牌伪造或审计抹除 | `RedisBffSessionStore`、`RedisAuthorizationService`、`SecurityAuditOutbox*` | 反序列化类型、键前缀隔离、审计删除端点（051 已下线，验证是否彻底） |
| H-20 | 错误契约泄露堆栈、SQL、内部地址或主体信息 | 全局异常处理、`WorkOrderServiceImpl`、协议错误渲染 | 触发 4xx/5xx，检查响应体与 `error_description` |

### P2：补充与回归

- 会话固定 / 登出后令牌仍有效 / 多标签页竞态；
- 租户初始化、删除、恢复的级联与残留；
- 附件与导出功能的公式注入（CSV/Excel）、文件名头注入；
- 头像/邮件模板/公告等富文本的存储型 XSS（管理面与登录页）；
- CORS、CSP、HSTS、缓存头（`no-store`）一致性；
- 审计 outbox 的可靠性、重复投递与顺序。

---

## 5. 三条攻击树（用于串联单点发现）

### 树 A：第三方普通用户 → 管理面

```text
注册任一 client 的普通账号
  → 走授权码 + PKCE 取得 Access Token
  → 直接 Bearer 访问 /admin/**（H-01）
  → 若同时缺少功能级授权（H-02）
  → 读取本租户用户/应用/审计，或写入角色/客户端密钥
  → 若租户上下文可伪造（H-06）
  → 跨租户扩散
```

### 树 B：低权限租户管理员 → 任意 SQL / 密钥

```text
合法管理会话（自己的 MFA 可过）
  → 找到未接入 step-up 的高危端点（H-05）
  → 工单模板 save 触发前置查询（H-04）
  → 或数据源配置指向内网库（H-14/H-12）
  → 读取/篡改业务数据，或外带数据库凭据
```

### 树 C：内部凭据泄露 → 会话/审计操纵

```text
拿到仓库默认 service-token（H-11）
  → 调用 /internal/sensitive-operation/context-invalidations 作废他人挑战（DoS）
  → 若 Redis/DB 可达（H-19）
  → 注入 BFF 会话 / 篡改审计 outbox
  → 掩盖痕迹
```

> 每条树只在“每一跳都有证据”时才升级为完整攻击链；缺一跳就拆回单点发现。

---

## 6. 工作波次与排期

| 波次 | 内容 | 预计 | 产出 |
| --- | --- | --- | --- |
| W0 基线与边界 | 固定 SHA；本地起服务；枚举实际 SecurityFilterChain 与匿名路径；统计端点/注解/忽略项；建立测试租户与双库 | 0.5–1 天 | 边界事实表、可复现环境、基线统计 |
| W1 认证与协议 | H-01、H-09、H-10、H-11；BFF 回调/登出；client 认证；PAR/内省/撤销 | 2–3 天 | 协议负向矩阵、令牌受众结论 |
| W2 管理面与租户 | H-02、H-03、H-05、H-06、H-08、H-12；IDOR、mass assignment、租户签名重放 | 2–3 天 | 权限矩阵、跨租户 PoC、step-up 覆盖表 |
| W3 高危业务 | H-04、H-14、H-15、H-16、H-17 | 2–3 天 | 任意 SQL/SSRF/接管的可复现结论 |
| W4 密码学与存储 | H-07、H-13、H-18、H-19、H-20；密钥、哈希、日志、依赖 | 1–2 天 | 密码学与泄露面结论 |
| W5 验证与交付 | 去重、复现、严重性校准、修复建议、回归测试清单、报告 | 1 天 | 发现登记册、执行摘要、修复 backlog |

单人 + AI 编排约 **7–10 个工作日**；W1/W2 可并行，但 W3 依赖 W2 的租户结论，W5 必须收口全部 P0。

**第一批只做 W0 + H-01/H-02/H-03/H-04/H-05**：这五项决定系统是否“默认安全”，其余在其结论上展开，避免把时间花在低价值边角。

---

## 7. AI 编排方式

### 7.1 角色

| 角色 | 职责 | 约束 |
| --- | --- | --- |
| Scout | 每个模块一个，产出入口、过滤器、数据流、信任边界 | 只读，不改代码；输出必须带 `file:line` |
| Hunter-A（授权视角） | 从“谁能调用”出发，构造越权/租户/会话路径 | 必须给出前置条件与成功判据 |
| Hunter-B（注入视角） | 从“输入如何到达 sink”出发，构造 SQL/模板/SSRF/XSS | 必须给出 source → sink 的完整链路 |
| Verifier | 独立复现，优先尝试推翻；检查是否被上游过滤器/校验阻断 | 不参考 Hunter 的结论，只看证据 |
| Consolidator | 按根因去重、校准严重性、映射修复 owner | 不新增未经复现的结论 |

Hunter-A 与 Hunter-B **不得共享中间结论**；同一假设至少两条独立路径，防止“一个模型自洽地编故事”。

### 7.2 流水线

1. **Recon**：按模块并行，输出攻击面地图与候选 sink 清单。
2. **Hypothesis**：每个 sink 生成 1–3 条可证伪假设，写明“如果安全，应该看到什么”。
3. **Probe**：静态追踪（调用链、过滤器、注解、配置）优先；能本地运行的写最小 PoC。
4. **Refute**：Verifier 复跑；检查是否有全局链、参数校验、权限注解、事务/状态机阻断。
5. **Dedup**：同一根因合并（例如“所有未标注端点”合并为一条系统性发现 + 端点清单）。
6. **Report**：confirmed / suspected / refuted 三态；suspected 必须写“缺哪一条证据”。

### 7.3 提示词契约（每个审计单元）

```text
角色：你是授权服务器红队研究员，只读审计，不修改生产代码。
输入：仓库路径、目标模块、基线 SHA、允许的本地测试范围。
任务：
1) 列出该模块的入口（路由/过滤器/定时任务/内部端点）与信任边界；
2) 对每个高风险 sink 提出可证伪假设；
3) 用 file:line + 调用链证明或否定；
4) 若可在本地复现，给出最小命令/测试，不执行破坏性操作；
5) 输出严格 JSON（schema 见附录 B）。
禁止：把“可能存在”写成“存在”；引用不存在的文件/行号；使用真实用户数据；
      对共享环境做批量请求；隐藏不确定性。
```

### 7.4 反幻觉规则

- 任何“漏洞”必须能回答：**谁**在**什么前置条件**下，向**哪个入口**发**什么输入**，到**哪个 sink**，产生**什么影响**。
- 代码引用必须可在当前 SHA 检出；行号漂移时以符号名 + 代码片段为准。
- 运行期结论必须附命令、响应状态/片段（脱敏）；静态结论必须附调用链。
- 同一结论出现两个互相矛盾的证据时，标记 `disputed`，不强行下结论。
- 不允许用“框架应该会校验”作为安全论据；必须找到校验点或运行期证据。

---

## 8. 验证方法

### 8.1 静态

- **路由与过滤器枚举**：Controller 注解、`WebMvcConfigurer`、`FilterRegistrationBean`、`SecurityFilterChain`、`@InterceptorIgnore`。
- **数据流**：请求 DTO → Controller → Application Service → Repository/Mapper → SQL/模板/HTTP client。
- **定向 semgrep 规则**（本地新增，不入产品代码）：
  - `@RequestMapping` 路径不在已知前缀；
  - `@RequestBody` 直接进入 `JdbcTemplate` / `ScriptUtils` / `Runtime.exec` / `RestTemplate`；
  - `String.format` / 字符串拼接进入 SQL；
  - `@JsonIgnore` 缺失的 `password|secret|token` 字段；
  - `MessageDigest.isEqual` 之外的 secret 比较；
  - `ObjectInputStream` / `readObject` / 多态反序列化。
- **Git 考古**：对安全修复提交（051、050、048、049）做反向审查，确认修复是否有旁路、是否只修了一个入口。

### 8.2 动态（仅本地/隔离环境）

- 启动最小依赖（MySQL/Redis；必要时 Nacos 用本地配置替代），建立两个租户、三种角色、一个第三方 client。
- 用 `curl` / `httpie` 做协议与权限矩阵；用浏览器验证 BFF Cookie、CSRF、Passkey（localhost 安全上下文）。
- 每次请求记录：方法、路径、身份、输入、状态码、响应摘要（脱敏）、服务端日志片段。
- 破坏性测试只对**一次性测试库**执行，并在测试后重建；禁止对共享 dev 执行 DDL/批量写。

### 8.3 证据分级

| 级别 | 含义 | 可用于 |
| --- | --- | --- |
| E1 | 本地可复现 PoC + 运行日志 | Critical/High 定级 |
| E2 | 完整代码路径证明 + 单元测试复现 | High/Medium |
| E3 | 代码路径证明，但缺少运行期条件 | Medium，标注“待环境验证” |
| E4 | 仅模式匹配/经验判断 | 仅作线索，不进报告正文 |

---

## 9. 严重性与置信度

| 级别 | 判据（满足其一） | 示例 |
| --- | --- | --- |
| Critical | 未认证管理面访问；任意用户令牌越权；跨租户读写；令牌伪造；RCE | H-01/H-02/H-03 复现成功 |
| High | 单租户内垂直越权；任意 SQL；密钥/口令泄露；存储型 XSS 进管理面；MFA 绕过 | H-04/H-05/H-07 |
| Medium | 需要高权限或复杂前置的越权；SSRF 受限；审计缺失；信息泄露 | H-12/H-14 |
| Low |  defense-in-depth 缺失、配置脆弱性、低影响信息泄露 | 缺 CSP、错误信息过细 |
| Info | 设计确认、文档不一致、需要产品决策 | “所有管理员等价” |

置信度单独标注：`confirmed`（E1/E2）、`suspected`（E3）、`refuted`。**严重性不因置信度低而上调**。

---

## 10. 交付物

建议目录（执行时创建，不放入产品源码）：

```text
docs/security/ai-audit-20261104/
├── README.md                 # 执行摘要、范围、基线 SHA、结论统计
├── surface-map.md            # 入口/过滤器/信任边界/数据流
├── findings.md               # 人读版发现登记册（按严重性排序）
├── findings.json             # 机器可读（附录 B schema）
├── evidence/                 # 每次验证的命令、响应、日志（脱敏）
├── poc/                      # 可复现脚本/测试（默认不执行破坏性动作）
└── remediation.md            # 修复建议、owner、回归测试、复测计划
```

修复不混入审计分支：每个 confirmed 发现单独开修复分支/PR，附回归测试；审计证据只读保留。

---

## 11. 退出标准

- 5 个 P0 假设全部有结论（confirmed / refuted / disputed），且 disputed 写清缺证条件。
- 所有 Critical/High 发现满足：可复现或代码路径严格证明 + 影响说明 + 修复建议 + 回归测试建议。
- 完成一张“556 端点 × 敏感度 × 副作用 × step-up 覆盖”矩阵，未覆盖项有明确处置。
- 完成“匿名可达路径”清单（含 4 个裸前缀与 `/internal/**`），并说明实际阻断层。
- 完成双租户隔离抽检（至少覆盖用户、应用、客户端密钥、审计、附件 5 类资源）。
- 报告经一名人类评审者复核；所有 `suspected` 不被写成 `confirmed`。
- 修复 backlog 已按 owner 拆分，Critical 项有目标版本/截止时间。

---

## 12. 约束与合规

1. **只读审计**：审计期间不改产品代码；PoC 放独立目录/分支，默认不自动执行。
2. **环境**：优先本地；共享 dev 只做只读与低频请求，先与 owner 约定窗口；禁止生产。
3. **数据**：只用合成数据；不下载、不导出真实用户数据；证据中的手机号/邮箱/令牌一律脱敏。
4. **破坏性动作**：DDL、批量删除、密钥轮换、租户删除只对一次性测试库；执行前备份并记录回滚。
5. **速率**：限流/暴力破解类测试设置硬上限（例如 ≤20 次/分钟），不做拒绝服务。
6. **披露**：发现先内部登记，修复后再决定是否沉淀为 ADR/回归用例；不在公开渠道披露未修复漏洞。
7. **AI 使用**：不把源码、密钥、真实数据发送到未批准的第三方模型；审计提示词与输出留在受控目录。

---

## 13. 前 48 小时行动清单

- [ ] 固定基线 SHA，确认工作区干净；记录 JDK/Maven/Node 版本。
- [ ] 本地起 AS + BFF + MySQL + Redis；准备两个租户、三种角色、一个第三方 client。
- [ ] 枚举实际生效的 `SecurityFilterChain` 与 Filter 顺序（启动日志 / 调试端点 / 临时测试）。
- [ ] 用无凭证请求验证 `/admin/**`、4 个裸前缀、`/internal/**`、`/bff/**` 的实际状态码。
- [ ] 复现 H-01：第三方普通用户令牌 → `/admin/user/page`。
- [ ] 复现 H-02：只读角色 → 一个写入端点（用不存在 ID，观察是否在权限层被拒）。
- [ ] 复现 H-03：`/openapi/sms/sendVerificationCode` 无凭证请求（不发真实短信，先看是否进入业务层）。
- [ ] 读 `WorkOrderServiceImpl` / `WorkOrderSqlBuilder`，用测试库验证 save 阶段前置查询（H-04）。
- [ ] 生成 556 端点 × step-up 覆盖矩阵（H-05），标出前 20 个最高风险未覆盖端点。
- [ ] 把以上结果写入 `surface-map.md` 与 `findings.json`，开一次 30 分钟评审，决定是否进入 W1–W3。

---

## 附录 A：首批审计单元

| 单元 | 入口 | 重点 |
| --- | --- | --- |
| A-01 管理面鉴权 | `IamAdminBearerInterceptor`、`SpringWebConfiguration` | 令牌受众、租户签名、过滤器顺序 |
| A-02 BFF | `ApolloWebBffAuthenticationFilter`、`BffAdminApiController`、`BffResponseAssembler` | CSRF、会话、代理、重定向 |
| A-03 协议面 | `spark-iam` 协议内核 + 宿主装配 | redirect/PKCE/state/nonce/code、client 认证 |
| A-04 内省与撤销 | `ApolloTenantIntrospectionScopePolicy`、`*Introspection*` | 跨 client、受众、限流、缓存 |
| A-05 租户隔离 | 88 处 `@InterceptorIgnore`、`*RepositoryImpl`、缓存 | 显式谓词、缓存键、双租户 |
| A-06 敏感操作 | `SensitiveOperationGuard`、`*Challenge*`、`*EvidenceTracker` | 覆盖、绑定、重放、并发 |
| A-07 工单/数据源 | `WorkOrder*`、`DataSourceManagerFactory` | 任意 SQL、数据源越租户、错误回显 |
| A-08 密钥/数据保护 | `security-crypto`、`DataProtectionAdminController`、`IamSignKeyController` | 密钥读取、轮换、揭示审计 |
| A-09 OSS/附件 | `OssStorageManagementController`、`OssAttachmentAccessController`、`FileChunkController` | SSRF、穿越、越权、竞态 |
| A-10 公开账号 | `PublicAccountHttpFilter`、`PublicRegistrationController`、`PublicAccountRequestVerifier` | 来源、票据、限流、枚举 |
| A-11 社交登录 | `ApolloSocialInteractionService`、`SocialProviderConfig*` | state、绑定、SSRF、secret |
| A-12 Flow | `PlatformFlow*`、`TenantFlow*`、`FlowDraftImpactAnalyzer` | 注入、动作退役、租户覆盖 |
| A-13 审计/日志 | `SecurityAuditOutbox*`、`@HttpRequestLog` | 完整性、脱敏、删除面 |
| A-14 依赖/构建 | `pom.xml`、`init/`、发布脚本 | CVE、SNAPSHOT、校验和 |

## 附录 B：Finding JSON Schema

```json
{
  "id": "H-01-01",
  "title": "任意 client 的 Access Token 可访问 /admin/**",
  "status": "confirmed | suspected | refuted | disputed",
  "severity": "critical | high | medium | low | info",
  "confidence": "E1 | E2 | E3 | E4",
  "cwe": "CWE-639",
  "owasp": "API1:2023 / API5:2023",
  "commit": "<sha>",
  "entrypoint": "GET /admin/user/page",
  "files": [
    {"path": "authorization-server/.../IamAdminBearerInterceptor.java", "lines": "88-120"}
  ],
  "preconditions": ["持有任一已登记 client 的普通用户 Access Token"],
  "attack_path": ["...", "..."],
  "observed": {"status": 200, "summary": "..."},
  "expected": {"status": 403, "reason": "..."},
  "impact": "...",
  "evidence": ["evidence/H-01-01/curl.txt", "evidence/H-01-01/server.log"],
  "fix": "...",
  "regression": ["新增测试：...", "负向矩阵：..."],
  "notes": "运行时若被全局链阻断，必须记录实际阻断层"
}
```

## 附录 C：常用命令

```bash
# 固定基线
git -C spark/spark-iam-server rev-parse HEAD
git -C spark/spark-iam-server status --short

# 端点与守卫统计（示例）
grep -rn "@RequestMapping(\"/admin" --include=*.java authorization-server/src/main | wc -l
grep -rn "@SensitiveOperationGuarded" --include=*.java authorization-server/src/main | wc -l
grep -rn "@InterceptorIgnore" --include=*.java authorization-server/src/main | wc -l

# 匿名可达性（只读，低频）
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1:8701/admin/user/page
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1:8701/password-security/page -X POST \
  -H 'Content-Type: application/json' -d '{}'

# 本地构建（审计前确认基线可构建）
mvn -pl authorization-server -am -q -DskipTests package
```

> 所有命令在执行前确认目标环境是本地/隔离环境；状态码与响应片段写入 `evidence/`，不写入产品文档正文。

---

## 维护规则

- 本计划开工后移入主目录并按主索引重新编号；执行中每完成一个波次，更新本文件状态与证据目录。
- 发现登记册与修复 backlog 分开维护：审计只负责“证明问题”，修复按项目流程单独立项。
- 若审计结论改变架构边界（例如新增统一授权层），必须补 ADR，并同步 `docs/knowledge-base/oauth-server-ddd/`。
