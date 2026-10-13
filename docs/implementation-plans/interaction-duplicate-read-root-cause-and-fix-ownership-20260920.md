# 重复读取的链路成因与修复归属：spark-iam 还是 apollo-user-center

> 配套证据：[interaction-endpoint-duplicate-read-audit-20260920.md](interaction-endpoint-duplicate-read-audit-20260920.md)（tid 索引与原始日志片段）
> 统一修复方案：[duplicate-read-unified-remediation-plan-20260921.md](duplicate-read-unified-remediation-plan-20260921.md)
> 结论日期：2026-09-20　审计环境：本地 `authorization-server`（local profile）

## 0. 结论

**主责在 spark-iam（框架侧），具体缺陷是"执行上下文传递缺失"；apollo-user-center 承担业务只读模型的复用与自身冗余读取。**

> 2026-09-20 已按本判定落地第一批修复（A1/A2/A3、B1、D1、D2），落地内容、与本文原方案的差异、验证证据与未完成项见 **§7**。

三条判据：

1. 框架已经为**同一类缺陷**提供过既定解法（`TrustedFlowContextMaterializer`，见 §3），但只覆盖了 Flow resume 一处；认证处理器 SPI、交互页面解析 SPI、授权端重新进入三处仍是"只传标识符、各自回查"。这说明重复读取不是新的设计取舍，而是**既有修复模式的补全缺口**。
2. 其中两条重复（页面解析、授权端重新进入）**在宿主侧无法消除**——框架手里已经持有已校验的 `RegisteredClient`，但 SPI 出参只有 `clientId`/`HttpServletRequest`；宿主只能靠缓存规避，而缓存会与现有"协议边界取新快照"的安全属性冲突。
3. 租户维表（`tenant_info`/`tenant_login_policy`）属宿主业务模型，框架对其无契约，归宿主。

### 归属判定表

| # | 现象 | 证据 | 归属 | 建议调整侧 |
| --- | --- | --- | --- | --- |
| A1 | `resume` 客户端快照 4 张表各 2 次 | tid `1e1220ae…`（实测） | 框架：`AuthenticationRequest` 不带已解析客户端 | spark-iam |
| A2 | `authorize` 客户端快照 2 次 | tid `62bd93a6…`/`6d129379…`/`350de416…`（实测） | 框架：`AuthorizationInteractionPageResolver` 只收 request | spark-iam |
| A3 | `resume` 成功路径预期第 3/4 次解析 | 代码推断（本轮未走完） | 框架：`AuthorizationEndpointRoute.authenticate` + `ConsentTask` 各自解析 | spark-iam |
| B1 | 交互快照每请求 2 次（宿主）+ 2 次（框架） | tid 全部交互类请求 | 宿主 2 次=实现冗余；框架 2 次=`claim` 防重放语义，可合并 | apollo-user-center（先）+ spark-iam |
| C1 | `tenant_info`/`tenant_login_policy` 每链路 2–5 次 | tid `43480906…`/`26657eae…`/`55220c6a…`/`1e1220ae…` | 纯宿主业务模型 | apollo-user-center |
| C2 | `/oauth/token`、`/oauth/introspect` 客户端认证失败路径上 `sys_application_security_policy` 同参数读 2 次 | 2026-09-21 修复后统计：tid `37fe043f…`、`b9e2d1af…`（审计文档 §10） | 宿主实现冗余：同一组件两次加载同一策略行，仓储无缓存 | apollo-user-center |
| D1 | 协议错误 `not_found`/`invalid_interaction`/`invalid_credentials` → HTTP 500 | tid `5d344a25…`/`3de889b8…`/`1e1220ae…` | 框架自洽性：自己定义的错误码未登记 | spark-iam |
| D2 | `command.method` 只认大写枚举名，策略下发小写 | tid `3de889b8…`/`44a7cd3b…` | 契约归属框架；同响应双表示归属宿主 | spark-iam（归一化）+ apollo-user-center（一致性） |

## 1. 判定判据（后续同类问题可复用）

| 判据 | 归属 |
| --- | --- |
| 缺陷来自框架定义的扩展点出入参，或框架自身执行链；且**每个宿主都必须重复实现同一份规避代码**才能解决 | 框架 |
| 框架已提供机制、但宿主未接入（例如 `TrustedFlowContextMaterializer`） | 宿主 |
| 缺陷只存在于宿主业务模型（租户策略、只读投影、缓存与失效策略），框架无相关契约 | 宿主 |
| 框架定义的概念与框架自身目录/枚举不自洽（错误码、取值域） | 框架 |

## 2. 逐条链路成因

### 2.1 A1 `resume`：客户端快照 2 次（已实测）

```
host  AuthorizationInteractionServiceImpl#trustedClient        → 快照 #1（4 条 SQL）
host  ApolloPasswordAuthenticationMethodHandler#authenticate
        → clientRepository.findByClientId(request.clientId())  → 快照 #2（同 4 条 SQL）
```

根因：`AuthenticationRequest` 的字段只有 `tenantId / clientId / interactionId / command / now`（`spark-iam/iam-authentication/…/authentication/AuthenticationRequest.java`），**没有已解析的 `RegisteredClient`**；框架也没有请求级或交互级的客户端上下文。处理器要拿 client 只能回查仓储。

归属：**框架**。宿主若要自行规避，只能引入缓存——而 `ApolloRegisteredClientRepository` 明确以"每次协议查询取新快照"作为安全属性（禁用凭据、租户归属、策略行都要即时生效），缓存即降级该属性。

### 2.2 A2 `authorize`：客户端快照 2 次（已实测）

```
framework AuthorizationEndpointRoute#authorizeInternal → findRegisteredClient(clientId)   #1
framework AuthorizationInteractionService#loginRequired → pageResolver.resolve(type, request)
host      TenantInteractionPageUrlResolver#resolve → registeredClientRepository.findByClientId   #2
                                                   → policyQuery.findByApplicationId（tenant_info + tenant_login_policy）
```

根因：`AuthorizationInteractionPageResolver.resolve(AuthorizationInteractionType, HttpServletRequest)`（Boot2 与 Boot3 各一份同名接口）只暴露 request；框架此时**已经持有 client**，却无法传下去。

归属：**框架**。宿主侧无解——要么重复解析，要么对 client 做缓存（同上冲突）。

### 2.3 A3 `resume` 成功路径预计再解析 1–2 次（代码推断，本轮未观测）

- `AuthorizationEndpointRoute#authenticate(transaction)` → `authenticateInitial` → `authorizeInternal` → `findRegisteredClient`（第 3 次）；
- 需要同意时 `ConsentTask#initiate`/`resume` → `clientRepository.findByClientId(context.clientId())`（第 4 次）。

即一次成功 resume 可能有 3–4 次客户端快照加载；按 Apollo 的快照实现（4 条 SQL/次）折算为 12–16 条 SQL。本轮口令错误，未走到该分支，需在受控账号演练中确认。

### 2.4 B1 交互快照 4 次读写

| 层 | 调用 | 次数 | 性质 |
| --- | --- | --- | --- |
| 宿主 | `InteractionContextRunner#resolveContext` → `interactionStore.findById` | 1 | 绑定 OauthContext 需要 |
| 宿主 | `AuthorizationInteractionServiceImpl#findActive` → `findById` | 1 | 与上一步同源，纯冗余 |
| 框架 | `AuthorizationInteractionOrchestrator#validateInteraction` → `findById` | 1 | 防重放/CSRF/主体绑定校验 |
| 框架 | `resumeInternal` → `interactionStore.claim` | 1 | 原子领取，防并发重复提交 |

归属：宿主的第 2 次是**实现冗余**，把 Runner 已解析的 `AuthorizationInteractionContext` 传给应用服务即可消除；框架的两次是**刻意设计**（`claim` 的原子性是并发正确性要求），可以合并成一次 `validateAndClaim`，但优先级低于 A1/A2。

### 2.5 C1 租户维表多次读取（纯宿主）

框架不涉及租户域；`TenantInfoRepositoryImpl`、`TenantLoginPolicyRepositoryImpl` 是无缓存裸查，而同一模块的 `ApplicationRepositoryImpl`、`ApplicationMfaRepositoryImpl` 走 `CacheService`——同一模块内**缓存策略不一致**是宿主实现问题，与框架无关。

### 2.6 D1 协议错误渲染成 500（框架自洽性）

框架定义了 `OAuth2ErrorCodes.NOT_FOUND`、`INVALID_INTERACTION`、`INVALID_CREDENTIALS`，但 `DefaultProtocolErrorCatalog` 未登记它们，未命中即回退 `SERVER_ERROR_DESCRIPTOR`（`spark-iam/iam-core/…/response/DefaultProtocolErrorCatalog.java:95`）。宿主目前只能整体替换渲染器 Bean（Apollo 就是这么为 Passkey 错误码做 workaround 的），每新增一个框架错误码都要宿主再复制一次。

归属：**框架**（自己定义的错误码应自己登记，并开放增量注册）。

## 3. 关键对照：框架已有既定解法

spark-iam 对"resume 阶段重复加载注册客户端"**已经认定为缺陷并给出模式**：

- `spark-iam/docs/10-flow-engine-and-extension.md`：宿主提供 `TrustedFlowContextMaterializer` 时，"引擎不再调用 `ClientAttributeResolver`，避免 resume 阶段重复加载注册客户端"；
- `DefaultFlowEngine`（`iam-flow-parent/iam-flow/…/engine/DefaultFlowEngine.java:168`、`:220`）：有物化器则物化，无物化器才回退 `ClientAttributeResolver`（该回退实现正是调用 `RegisteredClientRepository#findByClientId`）；
- Apollo 已接入：`OauthContextTrustedFlowContextMaterializer`（`authorization-server/…/iam/authentication/infrastructure/flow/`），只读已绑定的 `OauthContext`，不重复解析客户端。

结论：框架内已有"**上下文物化优先、标识符回填兜底**"的既定契约，只是尚未覆盖认证处理器 SPI、页面解析 SPI 与授权端重新进入三处。因此 A1/A2/A3 属于框架**既有模式的补全覆盖**，不是要重新设计。

## 4. 建议调整方案

### 4.1 框架侧（spark-iam）

| 编号 | 调整 | 关键约束 |
| --- | --- | --- |
| F1 | 把已解析的 `RegisteredClient` 纳入**执行上下文**并沿 SPI 传递：`AuthenticationRequest` 增加可选 client（重载构造 + 访问器）；`AuthorizationInteractionPageResolver` 增加 default 方法 `resolve(type, request, client)`；`AuthorizationEndpointRoute` 解析后写入执行上下文 | 作用域仅限**一次执行**（一个 HTTP 请求 / 一次交互恢复），不得跨请求；复用框架既有 `OauthContextHolder` 作为载体，不新建 ThreadLocal；Boot2 与 Boot3 两份 SPI 同步；不得把框架绑死到 Flow |
| F1（实际落地形式） | 见 §7.1：改为框架提供"单次执行域客户端复用" + 宿主仓库接入，**未改 SPI 签名** | 同上作用域约束；未接入的宿主行为不变 |
| F2 | 交互存储提供 `validateAndClaim(interactionId, csrfToken, subject)`（或允许宿主传入已校验上下文） | 保留 `claim` 的原子语义与失败回填行为，不降低并发正确性 |
| F3 | 登记框架自有错误码（`not_found`、`invalid_interaction`、`invalid_credentials`、`challenge_not_found` 等）并开放**增量注册** API | 兼容既有宿主对渲染器 Bean 的替换方式，避免重复 workaround |
| F4 | `AuthenticationMethod` 提供 canonical wire value（或 `of()` 归一化大小写），与交互响应下发的取值域统一 | 不破坏既有命令解析 |

### 4.2 宿主侧（apollo-user-center）

| 编号 | 调整 | 依赖 |
| --- | --- | --- |
| H1 | 交互快照只读一次：`InteractionContextRunner` 把已解析的 `AuthorizationInteractionContext` 传给应用服务 | 无（可立即做） |
| H2 | 统一租户只读模型：`tenant_info` + `tenant_login_policy` + `tenant_auth_page_profile` 合成一次投影 + 缓存 + 失效点，供 `/oauth/interactions/{id}`、`/{tenant}/auth/login/policy`、`/{tenant}/registration/policy`、`resume` 共用 | 无（可立即做）；失效必须挂到租户资料/策略/认证页配置写入路径 |
| H3 | 在 F1 落地前**不引入线程级 client 缓存**；如需过渡，只允许"同一 interaction 执行内复用"，并在客户端、密钥、策略变更后显式失效 | 依赖 F1 的作用域定义 |
| H4 | 统一登录方式 wire 契约（`enabledLoginMethods` 与 `authenticationMethods` 不再给出两种表示） | 与前端联调 |
| H5 | 补架构守卫：断言一次 `resume` 的客户端快照加载 ≤ 1 次、一次登录页链路的 `tenant_info`/`tenant_login_policy` 查询 ≤ 1 次 | 沿用现有 guard 测试模式（如 `StageOneArchitectureGuardTest`） |

### 4.3 不建议

- 不要把租户策略概念推进框架——框架须保持通用，并为未来非 Flow 宿主保留能力。
- 不要用跨请求长 TTL 缓存替代 F1：会让"禁用客户端/轮换密钥"在窗口期内继续可用，破坏现有安全属性。
- 不要只修宿主缓存而不修 SPI：`authorize` 与页面解析两条重复在宿主内无法消除，且下一个宿主会重复踩坑。

## 5. 验证方式

1. 复用 `scripts/interaction-duplicate-read-audit.sh` 复跑，按 tid 断言：
   - 一次 `resume` 请求内 `sys_application_client`、`_policy`、`_secret`、`_scope` 各 **1** 次；
   - 交互快照读写 ≤ 2 次；
   - 登录页链路 `tenant_info`、`tenant_login_policy` 各 ≤ 1 次。
2. 安全回归：客户端被禁用、密钥轮换、策略行下线后，**同一请求内**不得复用旧快照（证明 F1 的作用域确实只到一次执行）。
3. 未完成的前置：A3 的 3/4 次解析需在凭据正确的受控演练中确认；`/bff/*` 下游仍需 BFF 会话。

## 6. 风险与前置

| 项 | 说明 |
| --- | --- |
| 发布联动 | 框架改动需 spark-iam 版本发布 → apollo-user-center 升级；Boot2 与 Boot3 两份实现必须同步，遗漏会造成两条线行为不一致 |
| 兼容性 | F1/F2/F4 必须是新增重载或 default 方法，避免破坏其他宿主与既有扩展实现 |
| 排查成本 | 本轮已确认日志为异步批量落盘（1–3 分钟）且重启截断文件；复跑必须按"发请求 → 等待 → 按 tid 取"执行 |
| 未验证 | A3 的实际解析次数；`/bff/session`、`/bff/context-tenant` 的下游表读取 |

---

## 7. 修复落地（2026-09-20）

### 7.1 框架侧（spark-iam）

| 编号 | 变更 | 文件 |
| --- | --- | --- |
| A1/A2/A3 | 新增"单次执行域内的注册客户端复用"，把复用范围严格限定为一次 HTTP 请求；未开启域时行为与修复前完全一致 | `iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/client/RegisteredClientExecutionScope.java`（新增） |
| A1/A2/A3 | **在 `RegisteredClientRepository` 层提供包装装饰器**：命中执行域即复用，未命中则解析并回填；解析异常不缓存 | `iam-authorization-server/.../server/client/ExecutionScopedRegisteredClientRepository.java`（新增） |
| A1/A2/A3 | **装配期自动包装宿主的仓储 Bean**（`BeanPostProcessor`，`postProcessAfterInitialization`），宿主业务代码无需任何接入，也不存在"漏接"；已是装饰器的实例不重复包装 | `iam-spring-boot2-parent/iam-spring-boot-autoconfigure/.../server/RegisteredClientExecutionScopeBeanPostProcessor.java`、Boot3 同名类；在两条发行线的 `IamAuthorizationServerAutoConfiguration` 中以 `static @Bean` 注册 |
| A1/A2/A3 | 两条发行线各新增请求级过滤器（`/*`），负责开域/关域 | `iam-spring-boot2-parent/iam-spring-web/.../server/client/RegisteredClientExecutionScopeFilter.java`、`iam-spring-boot3-parent/iam-spring-web-jakarta/.../jakarta/server/client/RegisteredClientExecutionScopeFilter.java`（新增） |
| A1/A2/A3 | 注册过滤器 Bean，顺序取 `Ordered.HIGHEST_PRECEDENCE`（**最外层**），条件用**按名称**判断 | `IamAuthorizationServerWebAutoConfiguration`（Boot2 / Boot3 各一处） |
| D1 | 标准协议错误目录登记框架自身声明的交互/认证/验证错误码（`not_found`、`invalid_interaction`、`invalid_credentials`、`social_bind_required`、`unsupported_type`、`invalid_code`、`identity_unresolved`、`challenge_*` 4 个、`verification_*` 7 个），未命中不再回退 `server_error` | `iam-core/.../response/DefaultProtocolErrorCatalog.java` |
| D1 | `not_found` 状态策略显式返回 404（其余新登记码按既有策略返回 400，`invalid_credentials` 刻意不用 401，避免触发前端全局登录失效） | `iam-core/.../response/DefaultIamErrorStatusPolicy.java` |
| D2 | `AuthenticationMethod.of` 同时接受声明值（`PASSWORD`）与策略下发值（`password`） | `iam-authentication/.../authentication/AuthenticationMethod.java` |
| 契约测试 | 目录期望集合扩展 + 新增"框架自有错误码不得回退 server_error"断言；`of()` 大小写等价断言 | `DefaultProtocolErrorCatalogTest`、`AuthenticationContractsTest` |
| 执行域测试 | 域外/域内/嵌套/空值 4 类断言 + 过滤器开域关域与异常路径断言 | `RegisteredClientExecutionScopeTest`、`RegisteredClientExecutionScopeFilterTest` |
| 包装测试 | 装饰器：域内只解析一次、域外逐次解析、被拒绝不缓存、空委托拒绝；BeanPostProcessor：包装宿主 Bean、不重复包装、忽略无关 Bean | `ExecutionScopedRegisteredClientRepositoryTest`、`RegisteredClientExecutionScopeBeanPostProcessorTest` |
| 发行线守卫 | 新增的同源薄壳（BeanPostProcessor）登记进 Boot2/Boot3 同源允许清单 | `Boot2Boot3DuplicationBoundaryTest` |
| 顺序与注册守卫 | 断言执行域过滤器**确实被注册**、覆盖 `/*`、顺序不晚于上下文中任何其他过滤器 | `IamAuthorizationServerWebAutoConfigurationTest`（Boot2 / Boot3）、`SparkIamAuthorizationServerAssemblyTest`（宿主侧） |
| OauthContext 配平守卫 | 三个绑定入口各加"bind/close 一一对应 + 收尾后 `OauthContextHolder` 为空"断言：协议过滤器（成功路径 + IOException 路径）、交互 Runner（成功 + IO 异常 + 运行时异常）、`/admin/**` 拦截器（preHandle 绑定 → afterCompletion 关闭） | `OAuth2ContextAttributeFilterTest`（Boot2 / Boot3）、`InteractionContextRunnerTest`、`SparkIamAdminBearerInterceptorTest` |

与 §4.1 原方案的差异：原方案 F1 建议改 SPI 签名（`AuthenticationRequest` 携带 client、页面解析 SPI 增加带 client 的重载）。实施时选择**执行域复用 + 装配期包装**，原因是：`iam-authentication` 不依赖 `iam-authorization-server`（`RegisteredClient` 定义在后者），改 SPI 需要把客户端类型下沉到 `iam-core` 或引入 `Object` 型入参；执行域方案不触碰任何 SPI 签名、不新增全局状态语义（仅 ThreadLocal 域）、对未开启域的调用方零行为变化，且同时消除 authorize 与 resume 两条链路的重复（页面解析重复无法通过宿主侧改动消除）。

另一处修订来自评审意见"业务侧可能真会漏掉"：最初版本要求宿主在自己的 `RegisteredClientRepository` 实现里显式调用 `find`/`cache`，属于"约定式接入"，新增宿主或新增仓储实现时很容易遗漏。现在把查找与缓存整体上移到**框架在装配阶段对仓储 Bean 的包装**：注入点是接口类型的组件一律拿到装饰器，业务侧既不需要、也无法漏掉接入代码；只有显式注入宿主具体实现类（而非 `RegisteredClientRepository` 接口）时才会绕过包装，这一点在框架文档中需作为例外说明。

### 7.1.1 过滤器时机核对（评审提出的顺序问题）

核对结论分两层，且第一层确实发现了缺陷：

| 参与者 | 顺序 | 是否在域内 | 说明 |
| --- | --- | --- | --- |
| Boot `OrderedCharacterEncodingFilter` | `HIGHEST_PRECEDENCE` | 域外 | 只做字符编码，不解析客户端 |
| `AuthorizationServerCorrelationFilter` | `HIGHEST_PRECEDENCE + 10` | 域外 | 只写 correlation ID，不解析客户端 |
| **`RegisteredClientExecutionScopeFilter`** | `HIGHEST_PRECEDENCE`（修订后） | —— | 执行域入口 |
| Spring Security 过滤器链 | `-100` | 域内 | 客户端认证相关解析落在域内 |
| `SsoSessionAuthenticationFilter` | `+20` | 域内 | |
| `OAuth2ContextAttributeFilter` | `+21` | 域内 | 协议上下文绑定 |
| `ApolloSsoTenantIsolationFilter`（宿主） | `+22` | 域内 | |
| 控制器 / Flow 任务 / 宿主 SPI | 最后 | 域内 | A1/A2/A3 的重复点全部在此 |

1. **顺序层面**：修订前执行域过滤器位于 `HIGHEST_PRECEDENCE + 11`，只有 correlation 与字符编码过滤器早于它，二者都不解析客户端，因此未出现"域开启晚于解析"的问题；但该安全性依赖"correlation 恰好只做 correlation"这一隐含前提，属于偶然安全。现已把执行域过滤器提到 `HIGHEST_PRECEDENCE`，成为框架内最外层过滤器，并把该不变量写成测试。
2. **注册层面（真实缺陷）**：修订前的注册方法使用裸 `@ConditionalOnMissingBean`，被同一配置类中**更早注册**的 `authorizationServerCorrelationFilterRegistration` 匹配掉，导致 `registeredClientExecutionScopeFilterRegistration` **根本没有注册**——执行域从未开启，装饰器永远命中不到，宿主侧复用静默失效（行为等价于修复前）。这正是评审担心的"可能永远不会找到请求域的 RegisteredClient"，只是成因不是顺序而是条件注解。修复方式与框架既有惯例一致：第二个 `FilterRegistrationBean` 改用 `@ConditionalOnMissingBean(name = "…Registration")`（对照同类的 `sensitiveEndpointProtectionFilterRegistration`）。

> 该缺陷此前的测试没有覆盖：过滤器单测直接 `new` 过滤器，装配测试只断言装饰器包装，都不检查"过滤器是否真的注册进上下文"。现已在框架两条发行线与宿主装配测试中补齐该断言（含"顺序不晚于任何其他过滤器"）。

### 7.1.2 OauthContextHolder 的泄漏守卫

`OauthContextHolder.CURRENT` 是**静态 ThreadLocal**，而容器线程会复用：任一绑定入口忘记关闭，下一个请求就会继承上一个请求的身份与租户——这是安全级缺陷，比客户端快照失配严重得多。既有防线（binder 快照/恢复、协议过滤器 try-with-resources、交互 Runner 的作用域内异常包装、`/admin/**` 的 afterCompletion、以及"请求结束后 holder 为空"的既有断言）已覆盖主要路径，但缺少"**绑定次数必须等于关闭次数**"这一直接不变量。

本轮按三个绑定入口补齐配平断言（用一个包装 binder 同时统计 bind 与 close，断言 `outstanding == 0` 且收尾后 holder 为空）：

| 入口 | 测试 | 覆盖路径 |
| --- | --- | --- |
| 协议端点 `OAuth2ContextAttributeFilter` | `closesEveryBoundContextIncludingTheExceptionPath`（Boot2 + Boot3） | 正常返回、`IOException`（绑定 2 / 关闭 2） |
| 交互端点 `InteractionContextRunner` | `InteractionContextRunnerTest` 三个既有用例追加配平断言 | 正常、`IOException`、运行时异常 |
| `/admin/**` `SparkIamAdminBearerInterceptor` | `closesTheBoundContextInAfterCompletion` | `preHandle` 绑定 → `afterCompletion` 关闭 |

> 守卫有效性用"故意违反"探针验证过：临时注释掉 `SparkIamAdminBearerInterceptor#afterCompletion` 中的 `close()` 后，`closesTheBoundContextInAfterCompletion` 立即失败（`expected: <1> but was: <0>`），恢复后重新全绿。

> 两类执行域（安全上下文 vs 解析复用）的职责边界、四条"不可合并"约束与新增资源的判定规则，已写入框架文档 `spark-iam/docs/18-oauth-context-binding.md` §18.4.1，并在 `OauthContextHolder`、`OauthContextScope`、`RegisteredClientExecutionScope`、两个执行域过滤器、`ApolloOauthContextBinder`、`ApolloRegisteredClientRepository` 的 Javadoc 中互相交叉引用，避免后来者把两个 ThreadLocal 合并。

### 7.2 宿主侧（apollo-user-center）

| 编号 | 变更 | 文件 |
| --- | --- | --- |
| A1/A2 | `ApolloRegisteredClientRepository` **保持零缓存**：只做快照解析，重复读取由框架装配期包装统一消除（宿主不再需要任何接入代码） | `iam/protocol/infrastructure/repository/ApolloRegisteredClientRepository.java`（类注释说明复用由框架提供） |
| B1 | 交互快照每请求只读一次：入口层通过 `runWithContext` 把已解析快照交给应用服务，应用服务不再 `findById`；过期判定与移除语义保持一致 | `interaction/application/service/InteractionContextRunner.java`、`AuthorizationInteractionService.java`、`AuthorizationInteractionServiceImpl.java`、`interfaces/AuthorizationInteractionController.java` |
| D1（宿主隐性缺陷） | 删除与 `ApolloProtocolFailureRenderingConfiguration` 竞争的第二个 `IamProtocolFailureRenderer` Bean 与冗余的交互目录；目录收敛为"框架标准目录 + Apollo 文案覆盖"，`challenge_*` 只做产品文案覆盖 | `interaction/infrastructure/AuthorizationInteractionFailureConfiguration.java`、删除 `AuthorizationInteractionFailureCatalog.java`、`bootstrap/config/ApolloProtocolFailureRenderingConfiguration.java` |
| 守卫测试 | 控制器守卫测试改为断言"应用服务收到入口层快照"且**一次请求只读一次交互存储**；异常渲染测试改用生产目录，消除"测试用交互目录、生产用标准目录"的分叉 | `AuthorizationInteractionControllerContextBindingTest.java`、`AuthorizationInteractionExceptionAdviceTest.java` |
| 装配守卫测试 | 断言宿主提供的 `RegisteredClientRepository` Bean 被框架包装为 `ExecutionScopedRegisteredClientRepository`（宿主侧无法漏接） | `SparkIamAuthorizationServerAssemblyTest.java` |

> **框架升级注意事项**：`DefaultProtocolErrorCatalog` 新增标准描述符后，其他宿主若此前把同码描述符作为 custom descriptors 传入该目录，会在类初始化时因"duplicate error descriptor"失败（Apollo 本轮即命中此冲突并已按上表修正）。升级到本版本的宿主需二选一：删除重复项（推荐，框架已提供默认描述），或改用"先查宿主覆盖清单、再回退标准目录"的包装目录（Apollo 对 passkey/challenge 文案即采用该方式）。

### 7.3 验证证据

| 范围 | 命令 | 结果 |
| --- | --- | --- |
| 框架核心 + Web + Boot2 装配（Java 8） | `mvn test -pl :iam-core,:iam-authentication,:iam-authorization-server,:iam-spring-web,:iam-spring-boot-autoconfigure -am` | BUILD SUCCESS（web 220、装配 145） |
| 框架 Boot3 装配（JDK 21） | `mvn test -pl :iam-spring-web-jakarta,:iam-spring-boot3-autoconfigure -am` | BUILD SUCCESS（装配 112，含 Boot2/Boot3 同源守卫） |
| 宿主定向 | `mvn test -pl authorization-server -am -Dtest='AuthorizationInteraction*,InteractionContextRunnerTest,ApolloRegisteredClientRepositoryTest'` | 70 tests / 0 failures / 0 errors |
| 宿主全量 | `mvn test -pl authorization-server -am` | **1172 tests / 0 failures / 0 errors / 1 skipped**，BUILD SUCCESS |

### 7.4 未完成 / 待验证

| 项 | 状态 | 说明 |
| --- | --- | --- |
| 线上日志复核（客户端快照 2 次 → 1 次） | **已完成（2026-09-21）** | 重启后实测：`/oauth/authorize` 客户端快照 4 张表各 ×1、单请求 SQL 由 11 降到 6；`authorize/auto`、`token`、`introspect`、`revoke`、`logout` 同样各 ×1。口径与逐端点统计见审计文档 §10（`scripts/protocol-endpoint-table-read-stats.sh`） |
| C2 `sys_application_security_policy` ×2（协议端点客户端认证尝试） | **已修（2026-09-21）** | 按 `ApplicationCredentialAttemptProtector` 的既有模式落地：`allows()` 返回携带策略的 `ClientAuthDecision`，`recordFailure()`/`reset()` 复用，一次尝试（成功或失败）只读 1 次；未改成跨请求缓存（锁定策略变更需立即生效）。新增 `ClientAuthenticationSecurityGuardTest` 固化"每次尝试仓储只调用一次"，并以探针验证守卫可失败（故意让 `recordFailure` 重新查库 → 3 个用例红，恢复后全绿） |
| C1 租户维表缓存（`tenant_info` / `tenant_login_policy` / `tenant_auth_page_profile` 投影复用） | 未做 | 属宿主只读模型改进，涉及租户资料/策略/认证页写入路径的失效点，建议单独一轮实施 |
| F2 交互存储 `validateAndClaim` 合并 | 未做 | 宿主侧已消除重复读取；框架侧 `findById` + `claim` 两次访问保留（`claim` 的原子语义用于并发正确性），收益低于风险 |
| A3 实际解析次数 | 代码层面已由执行域覆盖 | 需一次凭据正确的受控演练按 tid 确认 |
| `/bff/session`、`/bff/context-tenant` 下游 SQL | 未验证 | 仍需真实 BFF 会话 |

> **后续进展（2026-09-21，本表当日快照的更新）**：上表中"未做/未验证"的项全部已落地或已验证——
> C1 已完成并复测（审计文档 §12）、C2 已完成并复测（§10.3）、C3 三类同表重复已修并复测（§13、§14）、
> A3 已由 V2 实测确认（§11.2）、`/bff/session` 与 `/bff/context-tenant` 下游链路已验证（§11.3）。
> 框架侧 F2 也已实施，但实现方式与原设想不同：未新增 `AuthorizationInteractionStore.validateAndClaim`，
> 而是复用编排器既有的 `claimValidatedInteraction` 把 `resume`/`deny`/`complete*Flow` 统一为
> "一次原子领取 + 失败回填"（审计文档 §16）。跨请求客户端快照（当时未列入本表）另立 X1 并已复测（§15）。
> 仍未实施的候选优化与验证缺口见统一修复方案 §5、§7 的"剩余候选"行。
