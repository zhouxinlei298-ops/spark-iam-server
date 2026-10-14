# OauthContext 绑定收敛实施计划（一次绑定 + 端点范围分发）

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 文档状态 | Implemented（P0 → P2 → P1 → P3 → P4 → P5 已实施，见第 12 节实施记录） |
| 版本 | 1.0 |
| 日期 | 2026-09-12 |
| 适用项目 | `spark-iam`、`apollo-user-center` |
| 流程图 | [oauth-context-binding-consolidation.drawio](../diagrams/oauth-context-binding-consolidation.drawio)（可编辑源文件） |
| 关联 ADR | [ADR-0011](../knowledge-base/oauth-server-ddd/adr/0011-spark-iam-tenant-boundary.md) |

## 1. 问题陈述

> 说明：第 1–2、5–11 节保留提案与决策过程；第 3–4 节已按最终实现更新（端点范围与客户端标识提取
> 下沉到框架，宿主只保留最小端口 `OauthClientContextSource`），实施结果与追加加固见第 12 节。

`OauthContext` 是请求级事实，但当前"租户上下文从哪里来、在哪里绑定"被拆散在多个层次：

| 现状组件 | 绑定来源 | 问题 |
| --- | --- | --- |
| `OAuth2ContextAttributeFilter`（`/*`） | `ApolloAuthorizeOauthContextResolver`（请求参数 `client_id`） | 只覆盖参数型 clientId，无法覆盖 Basic / JWT 客户端认证 |
| `AuthorizationInteractionContextFilter` | `InteractionOauthContextResolver` + `OauthContextManager.bind` | 与上一支同请求内重复绑定 |
| `ApolloAuthenticatedClientTenantContextExecutor`（`AuthenticatedClientRequestExecutor` 实现） | `AuthenticatedClientOauthContextResolver`（已认证 `RegisteredClient`） | 在边界已绑定后再绑一次，重复绑定；且形成"已认证/未认证两套策略" |
| `SparkIamAdminBearerInterceptor` | Bearer 主体 / 请求头 | 已是单一入口，保持 |

后果：

1. 同一请求两次解析、两层上下文，内层静默覆盖外层；
2. 两套租户来源（`OAuthClientContextSnapshot.tenantId` vs `RegisteredClient.attributes["tenant_id"]`）与两套策略（`ApolloProtocolPolicyService` vs `SecurityDomainReadPolicy`）可能分歧；
3. 隐式租户（MyBatis 拦截器）能否生效取决于"此刻 ThreadLocal 是否有值"，无值时退化为 `tenant_id = 'null'`，表现为静默失效。

## 2. 目标与不变量

1. **一次绑定**：任一请求只发生一次 `OauthContext` 绑定，发生在请求边界。
2. **端点范围显式映射**：由统一入口按端点范围选择来源，未命中不绑定（fail-closed）。
3. **内部只消费与校验**：grant / flow / executor 不再绑定；客户端认证完成后只做一致性断言。
4. **不改变过滤链隔离**：`/oauth`、`/bff`、`/admin` 仍各自独立链；后台边界继续由 `SparkIamAdminBearerInterceptor` 绑定。
5. **缺失即失败**：无上下文或无租户时 fail-closed，禁止回退猜测。

## 3. 目标机制

```text
请求
 ├─ 协议边界：OAuth2ContextAttributeFilter（urlPattern /*）
 │    └─ ProtocolEndpointOauthContextResolver（框架持有，端点范围 ← AuthorizationServerWebSettings）
 │         ├─ 端点范围 = authorize / token / userinfo / introspect / revoke / logout ... + 宿主 additional
 │         ├─ clientId ← TokenEndpointClientIdExtractor（none/post/basic/JWT，与转换器同一实现）
 │         ├─ 命中且提取到 clientId → 宿主 OauthClientContextSource（clientId → 租户/安全域）
 │         └─ 未命中或提取不到 → empty（不绑定，fail-closed）
 ├─ 管理边界：SparkIamAdminBearerInterceptor（/admin/**，保持不变）
 ├─ 交互边界：InteractionContextRunner（/oauth/interactions/**，控制器内绑定一次）
 └─ 内部：只消费 OauthContextHolder / RequestLocalContextHolder
      └─ 客户端认证完成后：断言"上下文 tenant == 已认证客户端 tenant"；
         未绑定上下文或不一致都 fail-closed（invalid_client）
```

解析职责的归并方式（最终实现）：

- `ProtocolEndpointOauthContextResolver implements OauthContextResolver<HttpServletRequest>`：由框架装配（Bean 名 `oauthContextResolver`，不可覆盖/重复注册），持有端点范围与 clientId 提取，命中后委托宿主端口；
- `OauthClientContextSource`（`iam-web-core`）：宿主唯一扩展点，只回答"这个 clientId 属于哪个租户/安全域"；
- `InteractionOauthContextResolver`：只服务交互接口层，由 `InteractionContextRunner` 在控制器内绑定一次。

> 与提案的差异：原方案要求宿主自建端点分发器并保留 `ApolloAuthorizeOauthContextResolver`；
> 实施时下沉到框架（见第 12.1.1 节第 3 条），宿主只保留最小端口，端点范围不再有第二份配置。

## 4. 切入点（Phase）

### P0：统一 clientId 提取（前置条件，先做）

- 把 `TokenEndpointRequestConverter` 中解析 clientId 的逻辑抽为共享组件（例如 `TokenEndpointClientIdExtractor`），**一次覆盖** `none` / `client-secret-post` / `client-secret-basic` / `private_key_jwt` / `client_secret_jwt`（含 `client_assertion` 的 `iss` 与 `sub` 兜底）；
- 协议端点解析器（最终为框架侧 `ProtocolEndpointOauthContextResolver`）复用该组件；
- 交付：对照测试（五种传输在 converter 与 resolver 上得到相同 clientId；缺失/畸形断言返回空且 fail-closed）。

### P1：端点范围分发 + 边界一次绑定

- 新增 `ProtocolEndpointOauthContextResolver`（端点范围取自 `AuthorizationServerWebSettings`，未命中返回 empty）；
- `OAuth2ContextAttributeFilter` 由框架注册到 `/*`（原实现只注册到 authorize 路径，token/introspection/revocation 拿不到上下文，见 12.1.1）；
- 交付：映射表测试（路径 → 期望来源 / 不绑定）、`endpoints.additional` 扩展点测试。

### P2：交互过滤器去绑定

- 删除 `AuthorizationInteractionContextFilter` 与 `CachedBodyHttpServletRequest`：控制器已能从路径变量 / DTO / `state` 取得 interactionId，不需要预读 body；
- 新增 `InteractionContextRunner`：解析 interactionId → 冻结快照 → 绑定一次 → 缺上下文按交互协议错误 fail-closed；5 个交互入口统一走它；
- 社交回调删除第二层 `oauthContextManager.execute(...)`（只消费边界/控制器已绑定的上下文）；
- 交付：交互回归（登录 / 附加验证 / Consent / social callback）+ "每请求一次绑定"断言 + 入口守卫测试。

### P3：认证后一致性断言替代重复绑定

- token 端点客户端认证完成后，断言 `OauthContextHolder`（或 `RequestLocalContextHolder`）租户 == 已认证 `RegisteredClient` 租户；不一致 fail-closed；
- 断言失败返回 **`invalid_client`**（已定稿：不泄露"上下文与客户端租户不一致"的内部原因，与客户端认证类错误同族）；
- **未绑定上下文同样 `invalid_client`**（2026-09-13 收紧，原实现无上下文时放行；见 12.1.2）；
- 策略源收敛：宿主最小实现与交互解析器共用同一 `SecurityDomainReadPolicy` 判定；
- 交付：认证前后租户一致性测试；两条策略一致性测试。

**P3 决策（2026-09-12 核实后定稿）：token 端点采用"只断言"，不做 enrich。**

依据（`rg "securityDomain\(\)|OAUTH_AUTHENTICATED_CLIENT|OauthContextHolder\.current\(\)"` 的结果）：

1. token / direct-grant 链路的上下文消费点全部读取 `OauthContextHolder.current()`——`V2FlowSelectionResolver`（Flow 选择）、
   `ApolloProtocolPolicyService`（协议策略，必要时返回 `securityDomain`）、`ApolloSecurityDomainConsistencyPolicy`（一致性门禁）、
   `ApolloAuthenticatedSubjectResolver`（受信主体解析）、`ApolloRequestContextBinder`（桥接 MyBatis 租户）；
2. **没有任何下游读取 `OauthContext.Source.OAUTH_AUTHENTICATED_CLIENT`**，也没有下游读取只有 `RegisteredClient`
   才有的额外属性——`AuthenticatedClientOauthContextResolver` 写入的内容（`tenantId` + 条件性 `securityDomain`）
   是边界解析器（现为框架 `ProtocolEndpointOauthContextResolver` + 宿主 `ApolloClientContextSource`）的严格子集；
3. 因此"enrich"不会给下游带来新信息，只会引入第二次绑定（或迫使绑定点从边界后移到认证完成处），与"一次绑定"目标相悖。

结论：绑定仍只发生在边界一次；客户端认证完成后只做一致性断言（未绑定上下文或不一致都返回
`invalid_client`）；`AuthenticatedClientOauthContextResolver` 随 executor 一并删除。**唯一必须补的动作**是
策略源收敛：边界解析器与交互解析器共用同一 `SecurityDomainReadPolicy` 端口——若两者对同一 client 判定不同，
会在删除后出现 `securityDomain` 有无的差异，因此 P3 让二者共用同一实现并加了一致性测试。

### P4：删除重复绑定 SPI

- `apollo-user-center`：删除 `ApolloAuthenticatedClientTenantContextExecutor`；`AuthenticatedClientOauthContextResolver` 若无剩余调用点则一并删除；
- `spark-iam`：删除 `AuthenticatedClientRequestExecutor` SPI 及其在 Boot2/Boot3 Web 自动配置中的装配（**公共 SPI 破坏性变更**）；
- 已确认该 SPI **无其它宿主在用**，因此不设兼容期，直接删除；仍保留调用点清零核对（Boot2/Boot3/示例/文档）；
- 交付：调用点清零核对、ADR 或破坏性变更说明、全量回归。

## 5. 取舍分析

| 方案 | 机制 | 优点 | 代价 / 风险 | 结论 |
| --- | --- | --- | --- | --- |
| A. 边界统一绑定（本计划） | 分发器按端点选来源，绑一次；认证后只断言 | 消除重复绑定与两套策略；隐式租户有确定来源；便于测试锁定 | P0 必须先统一 clientId 提取；需处理交互 body 缓存顺序；删除公共 SPI | **采用** |
| B. 保留 executor 重复绑定 | 边界绑一次 + 内部再绑一次 | 改动最小 | 内层静默覆盖外层；两套来源/策略分歧不可控 | 拒绝 |
| C. token 端点声明为"仅客户端级" | 边界不绑，内部绑一次 | 与"必须认证客户端"语义一致 | 下游无消费 `OAUTH_AUTHENTICATED_CLIENT` 的点（已核实），该方案不带来新信息；且绑定点离开边界、其它端点仍不一致 | **已拒绝**（P3 决策） |
| D. 边界绑 + 认证后 enrich | 认证后新建上下文再绑一层 | 下游可见已认证视角 | 无下游收益 + 实质第二次绑定（或绑定点后移） | **已拒绝**（P3 决策） |

其它取舍：

- **Basic / JWT clientId 提取**：不抽出共享组件就无法删除 executor（否则这两类客户端在边界解析为空），所以 P0 不可跳过；
- **交互 body 缓存**：body 缓存与 interactionId 提取属于交互协议适配，保留在 `AuthorizationInteractionContextFilter` 比下沉到通用分发器更安全；
- **SPI 删除**：`AuthenticatedClientRequestExecutor` 属公共 SPI，删除前必须确认无其它宿主引用，并提供迁移说明（改用边界上下文 + 断言）。

## 6. 验收标准

1. 每请求只发生一次绑定（计数 binder / spy 断言），覆盖 interaction、token、authorize、admin 四类入口；
2. 端点映射表断言：路径 → resolver → 期望上下文来源或不绑定；
3. clientId 提取对照：`none` / `client-secret-post` / `client-secret-basic` / `private_key_jwt` 四种传输一致；
4. token 回归：authorization_code、refresh_token、client_credentials、`extension_password`（含 TOTP / 短信 2FA）、`social_login_ticket`；
5. 交互回归：密码登录、Passkey 登录、附加验证（TOTP / 短信 / 恢复码）、Consent、社交 callback；
6. 装配断言：`OauthContextResolver<HttpServletRequest>` 与 `OauthContextResolver<RegisteredClient>` 各只有一个 Bean；
7. 两侧构建与测试全绿（SparkIAM 相关模块、Apollo `authorization-server`），`git diff --check` 通过。

## 7. 风险与回滚

| 风险 | 缓解 | 回滚 |
| --- | --- | --- |
| P0 覆盖不全（遗漏某种客户端认证传输） | 四传输对照测试 + token 回归 | 恢复 executor 绑定（保留 SPI 一个发布周期） |
| 交互请求在统一入口拿不到 interactionId | 顺序显式化 + 交互回归 | 恢复 `AuthorizationInteractionContextFilter` 绑定段 |
| 删除 SPI 影响其它宿主 | 删除前全仓调用点核对 | 恢复 SPI 并从 Web 自动配置重新装配 |
| 快照与注册客户端租户数据不一致 | P3 一致性断言显式暴露（fail-closed） | 修正数据后重新放开 |

## 8. 已定稿的决策（2026-09-12）

| 问题 | 决策 | 对实施的影响 |
| --- | --- | --- |
| `private_key_jwt` / `client_secret_jwt` 覆盖时机 | **P0 一次性覆盖**（与 `none` / post / basic 同批） | P0 的共享提取组件必须解析 `client_assertion` 的 `iss`（`sub` 兜底）；P4 删除 SPI 不需要分两次发布 |
| `AuthenticatedClientRequestExecutor` SPI 其它宿主 | **暂无其它在用** | P4 直接删除 SPI 与 Boot2/Boot3 装配，不设兼容期；仅保留破坏性变更说明 |
| token 端点认证后行为 | **只断言，不做 enrich** | 绑定仍只在边界一次；`AuthenticatedClientOauthContextResolver` 随 executor 删除；P3 唯一补救动作是两个策略源收敛 + 一致性测试 |

以上三项已闭环，计划可按 P0 → P1 → P2 → P3 → P4 顺序实施。

### 实施前置清单（P0 开动前）

1. 确认 `TokenEndpointRequestConverter` 现有 clientId 解析的完整分支（含 `client_assertion` 解析实现），作为共享组件的唯一事实来源；
2. 列出 `AuthenticatedClientRequestExecutor` / `ApolloAuthenticatedClientTenantContextExecutor` 的全部调用点（Boot2/Boot3/示例/文档）并归档为删除清单；
3. 明确 `ApolloProtocolPolicyService` 与 `SecurityDomainReadPolicy` 的收敛方向（谁委托谁），并准备一致性测试数据。

## 9. P5：0020 六表纳入隐式租户拦截（P0–P4 完成后实施）

### 9.1 目标

在 P0–P4 把上下文绑定收敛为"边界一次绑定"之后，移除 0020 六表
（`sys_passkey_credential`、`sys_webauthn_challenge`、`sys_user_verification_credential`、`sys_recovery_code`、
`sys_verification_challenge`、`sys_application_verification_policy`）Mapper 上的类型级
`@InterceptorIgnore(tenantLine = "true")`，让这些表重新**加入** MyBatis-Plus 隐式租户拦截。

注意：隐式拦截是**追加**条件，不替代显式谓词。因此 P5 保留现有显式 `tenant_id = #{tenantId}`
（双保险，且上下文与显式值不一致时命中 0 行、fail-closed），只删除"关闭拦截"的注解。

**INSERT 行为已确认（2026-09-12）**：MyBatis-Plus 的 `TenantLineInnerInterceptor` 在 INSERT 语句已包含
`tenant_id` 列时**跳过注入**，因此六表的 INSERT 路径（`sys_user_verification_credential`、`sys_recovery_code`、
`sys_application_verification_policy`）不会出现重复列，P5 的技术风险解除。

### 9.2 上下文覆盖矩阵（2026-09-12 核实）

| 访问 0020 表的路径 | 绑定入口 | 覆盖状态 |
| --- | --- | --- |
| `/admin/authentication/passkeys/**` | `SparkIamAdminBearerInterceptor` | ✅ 已覆盖 |
| `/admin/authentication/verification-credentials/**`（TOTP / 短信 / 恢复码） | 同上 | ✅ 已覆盖 |
| `/oauth/interactions/{id}`（GET） | `AuthorizationInteractionContextFilter`：URI 段提取 interactionId → 绑定 | ✅ 已覆盖 |
| `/oauth/interactions/resume`（POST） | 同上：`CachedBodyHttpServletRequest` 从 body 提取 interactionId → 绑定 | ✅ 已覆盖 |
| `/oauth/interactions/social/callback` | 同上：`isSocialCallback()` → `SocialInteractionState.interactionId(state)` → 绑定 | ✅ 已覆盖 |
| `/oauth/token`（`extension_password` + 2FA、`social_login_ticket`、refresh 等） | P0+P1 后的边界绑定（共享 clientId 提取覆盖 none/post/basic/JWT） | ✅ P0–P4 完成后覆盖 |
| `/bff/**` 转发到上述端点 | BFF 侧持有会话，转发到后端走 `/admin/**` 或 `/oauth/**` 对应绑定 | ✅ 已覆盖 |
| challenge 过期/超时清理任务 | 当前**不存在**任何 `@Scheduled`/后台任务访问六表（已核实：唯一命中是 `VerificationChallengeMapper.invalidatePending` 的 SQL，不是调度） | ⚠️ 未来风险 |

### 9.3 未覆盖 / 需加固的场景（纳入拦截前必须处理）

1. **部署未注册 `OauthContextResolver`**：`OAuth2ContextAttributeFilter` 是
   `@ConditionalOnBean({OauthContextManager, OauthContextResolver})`，缺 resolver 时过滤器根本不装配 →
   协议端点全部无上下文 → 纳入拦截后 0020 查询全部命中 0 行。**处理**：启动期增加显式校验（生产模式下
   必须存在可见的 resolver，否则 fail-fast），并在文档写明该前置条件。
2. **非 HTTP / 异步恢复 Flow（已定稿处理方式）**：challenge 过期/超时清理**按租户维度执行**，
   任务在循环内显式绑定该租户上下文（`OauthContextManager.run(tenantContext, ...)` 或显式传租户参数），
   因此不构成覆盖缺口。实现要求：清理任务必须逐租户遍历、绑定与断言租户一致、单租户失败不影响其它租户，
   并在本矩阵登记"任务 → 绑定方式 → 覆盖状态"。
3. **社交回调的第二层绑定**：`ApolloSocialInteractionService` 在回调中还会
   `oauthContextManager.execute(socialOauthContext, ...)` 绑定一次社交上下文。纳入拦截后，"当前上下文"
   取决于最后绑定的一层。**处理**：P3 的一致性断言需覆盖社交回调（断言社交上下文租户 == 交互上下文租户），
   或在 P4 一并收敛为只消费边界上下文。
4. **交互过滤器"未解析出 interactionId 时不绑定"分支**：`extractInteractionId` 为空时过滤器直接
   `chain.doFilter`（无上下文）。当前该分支应在控制器参数/交互校验阶段失败，不会触达 0020 表。
   **处理**：补负例测试（构造缺失/畸形 interactionId 的请求），断言不会以空租户访问六表。

### 9.4 变更与验证

变更：

- 删除六个 Mapper 的类型级 `@InterceptorIgnore(tenantLine = "true")`（保留类注释中"隐式拦截依赖上下文"的说明）；
- 更新 `AuthenticationMapperTenantContractTest`：断言方向从"必须有类型级忽略注解"改为
  "必须显式绑定 `tenant_id` 或登记为不透明主键流转"，并新增"上下文覆盖矩阵"断言（端点 → 绑定入口）。

验证：

1. 全量回归：交互（登录 / 附加验证 / Consent / 社交回调）、token（authorization_code / refresh /
   client_credentials / extension_password+2FA / social_login_ticket）、管理面（Passkey / 附加验证凭据）；
2. 多节点并发：WebAuthn challenge 与短信 challenge 双节点竞争、claim 后实例崩溃恢复；
3. 负例：模拟无租户上下文（清空 ThreadLocal / 不注册 resolver 的部署形态）→ 断言 fail-closed
   （0 行 / 明确错误），**不得出现静默成功或跨租户命中**；
4. 双库静态检查：六表语句在 MySQL 与 KingbaseES 下都能正确拼接 `tenant_id` 条件。

## 10. 修订：`AuthorizationInteractionContextFilter` 是否可移除（2026-09-12 评估）

### 10.1 现状职责

`AuthorizationInteractionContextFilter`（`/oauth/interactions` 前缀，`Ordered.HIGHEST_PRECEDENCE + 25`）实际承担五件事：

1. `wrapBodyIfNeeded`：为 POST/PUT 缓存 body（因为 Servlet 输入流只能读一次，MVC 读取 `@RequestBody` 前要抢读）；
2. `extractInteractionId`：社交回调从 `state` 参数、POST 从缓存的 JSON body、GET 从 URI 段解析 interactionId；
3. 用 `InteractionOauthContextResolver` 解析 `OauthContext`；
4. `oauthContextManager.bind(...)` 以 `OauthContextScope` 绑定整请求；
5. `writeFailure`：把逃出 MVC 的异常（含安全链包装成 `ServletException` 的情况）渲染为协议错误，避免落到 R/B0001。

### 10.2 结论：可以移除，逻辑移回交互接口层

**`InteractionContextRunner` 的用途（澄清）**：它不是现有代码，而是本计划提出的一个**极薄的绑定助手**，
职责只有一件事——把"解析 interactionId → 解析 `OauthContext` → 开启作用域执行动作 → 无法解析时按协议错误失败"
这四步收敛到一处，供交互接口层的各入口复用。需要它的原因是：

1. 交互入口有 5 个（`getInteraction` / `resume` / `deny` / `socialAuthorize` / `socialCallback`），
   每个都要"绑定一次 + 缺上下文 fail-closed"，手写会产生 5 份重复的失败分支；
2. 失败语义必须完全一致（同样的协议错误码与响应体），集中一处才能保证；
3. 给架构守卫测试一个可断言的统一入口（断言每个交互方法都经该助手执行）。

命名已定稿为 **`InteractionContextRunner`**（避免与 `JdbcTemplate` 一类框架模板混淆）。
形态约束：单类、单方法（如 `run(String interactionId, Supplier<T> action)`），不引入新的分层或 Spring 概念；
放置位置建议 `iam/interaction/application/service`（与交互应用服务同层）。
若评审认为连这一步抽象都不需要，也可退化为"在控制器内直接调用 `OauthContextManager.run(...)` + 私有 fail-closed 方法"，
但需接受失败分支的重复。

关键事实：**控制器已经能拿到 interactionId**——`POST /oauth/interactions/resume` 的请求 DTO 带 `interactionId`，
`GET /oauth/interactions/{id}` 是路径变量，社交回调是 `state` 参数。因此在控制器内解析上下文时，
**完全不需要预读 body**（1 消失），失败也变成普通 MVC 异常（5 由既有 `AuthorizationInteractionExceptionAdvice` 承接）。

目标形态：

```text
Controller（interaction 接口层）
  ├─ 取 interactionId：路径变量 / DTO / state 参数
  ├─ InteractionOauthContextResolver 解析 OauthContext（租户 + 客户端）
  ├─ oauthContextManager.run(context, () -> service.xxx(...))   // 唯一绑定点，scope 内执行
  └─ 异常交由 AuthorizationInteractionExceptionAdvice 渲染协议错误
```

随之可以：

- 删除 `AuthorizationInteractionContextFilter`；
- **不需要**为 interactions 引入端点分发（框架的 `ProtocolEndpointOauthContextResolver` 端点范围内不含 `/oauth/interactions/**`，协议过滤器对交互请求直接返回空，不会重复绑定）；
- P2 由"交互过滤器去绑定"改为"删除交互过滤器 + 控制器显式开启上下文作用域"。

### 10.3 取舍

| 维度 | 保留过滤器 | 移除过滤器、逻辑回接口层（采用） |
| --- | --- | --- |
| body 缓存 | 必须保留（抢读原始流） | 不需要（DTO 已含 interactionId） |
| 异常渲染 | 需处理 `ServletException` 包装 | 统一走 `@ControllerAdvice`，与其它端点一致 |
| 绑定位置 | 与接口逻辑分离，阅读成本高 | 与端点逻辑同处，显式可见 |
| 遗漏风险 | 过滤链装配遗漏（`@ConditionalOnBean`） | 控制器方法遗漏作用域 → 用共享 helper + 架构守卫测试约束 |
| 非 MVC 入口 | 过滤器可覆盖 | 必须显式绑定（清单登记） |

风险与缓解：

1. **控制器遗漏绑定**：提供统一 helper（如 `InteractionOauthContextTemplate.run(interactionId, action)`），并加架构守卫测试
   —— 断言 `AuthorizationInteractionController` 与社交回调入口的每个方法都通过该 helper 执行；
2. **协议错误契约变化**：确认 `AuthorizationInteractionExceptionAdvice` 对"交互不存在/租户不匹配/CSRF 失败"输出与过滤器一致的状态码与错误体，
   并补齐相应测试（原过滤器测试用例迁移到 advice/controller 测试）；
3. **一次性切换**：过滤器删除与控制器改造必须同批发布，避免出现"无人绑定上下文"的窗口（与 P5 的"先关后开"窗口合并考虑）。

### 10.4 对计划其它部分的影响

- P1：分发器范围缩小为"非交互协议端点"（interactions 不再经过它）；
- P2：改为"删除 `AuthorizationInteractionContextFilter` + `InteractionContextRunner` 统一绑定 + 守卫测试"；
- P4：删除清单新增 `AuthorizationInteractionContextFilter` 及其测试（测试用例迁移到 advice/controller 层）；
- P5：覆盖矩阵中"交互 GET/POST/社交回调"的绑定入口由"过滤器"改为"控制器 helper 作用域"。

## 11. 执行提示词（可直接作为实施任务的起点）

```text
实施 apollo-user-center/docs/implementation-plans/oauth-context-binding-consolidation-plan.md，
配套流程图同目录 oauth-context-binding-consolidation.drawio。

按顺序执行：P0 → P2 → P1 → P3 → P4 → P5（文档章节顺序与执行顺序不同，以本行为准）。

关键不变量：
1) 任一请求只发生一次 OauthContext 绑定，且发生在请求边界或交互接口层；
2) token 端点认证后只做一致性断言（失败返回 invalid_client），不做 enrich、不重绑；
3) 删除 AuthorizationInteractionContextFilter，交互入口统一经 InteractionContextRunner 绑定（缺上下文 fail-closed）；
4) 删除 AuthenticatedClientRequestExecutor SPI / ApolloAuthenticatedClientTenantContextExecutor /
   AuthenticatedClientOauthContextResolver，并收敛 ApolloProtocolPolicyService 与 SecurityDomainReadPolicy 两套策略源；
5) 0020 六表最后才重新开启隐式租户拦截（P5），保留显式 tenant_id 谓词；challenge 清理任务按租户显式绑定上下文。

每个阶段都要：先补/改测试再改实现；跑 mvn -o test -pl authorization-server（Apollo）与
SparkIAM 相关模块测试；保持三仓 git diff --check 通过；不得声称完成未在目标环境验证的数据库/浏览器/多节点项。

交付时报告：已完成 / 未完成 / 风险 / 下一步 / 实际检查结果（含命令与计数）。
```

## 12. 实施记录（2026-09-12）

按 P0 → P2 → P1 → P3 → P4 → P5 顺序实施完成。以下为最终落点。

### 12.1 各阶段落点

| 阶段 | 落点 | 关键文件 |
| --- | --- | --- |
| P0 统一 clientId 提取 | 新增共享 `TokenEndpointClientIdExtractor`（`iam-web-core`），覆盖 `none` / `client_secret_post` / `client_secret_basic` / `private_key_jwt` / `client_secret_jwt`（`client_assertion` 的 `iss`，`sub` 兜底）；`DefaultTokenEndpointRequestConverter` 与框架 `ProtocolEndpointOauthContextResolver` 共用 | `iam-web-core`：`TokenEndpointClientIdExtractor`、`DefaultTokenEndpointRequestConverter`；框架测试：`ProtocolEndpointOauthContextResolverTest`（含五种传输与转换器 clientId 对照）、`TokenEndpointClientIdExtractorTest` |
| P2 交互绑定回接口层 | 删除 `AuthorizationInteractionContextFilter` 与 `CachedBodyHttpServletRequest`；新增 `InteractionContextRunner`（解析 interactionId → 冻结快照 → 绑定一次 → 缺上下文 `not_found` fail-closed）；控制器 5 个入口全部经它执行；社交回调删除 `oauthContextManager.execute(...)` 第二层绑定 | Apollo：`InteractionContextRunner`、`AuthorizationInteractionController`、`ApolloSocialInteractionService` |
| P1 端点范围分发 | 端点范围与客户端标识提取<b>下沉到框架</b>：新增 `ProtocolEndpointOauthContextResolver`（Boot2 + Jakarta 两发行线），端点白名单直接取自 `AuthorizationServerWebSettings#endpoints()`，客户端标识复用 `TokenEndpointClientIdExtractor`；框架在宿主提供最小端口 `OauthClientContextSource` 时自动装配该解析器并由 `OAuth2ContextAttributeFilter`（注册到 `/*`）绑定一次。Apollo 不再自建分发器与解析器，只保留 `ApolloClientContextSource`（快照查询 + 租户/安全域选择）。**同时修正边界过滤器注册范围**：原先只注册到 `authorize` 路径，token/introspection/revocation 永远到不了解析器 | spark-iam：`ProtocolEndpointOauthContextResolver`、`OauthClientContextSource`、两发行线 `IamAuthorizationServerWebAutoConfiguration`；Apollo：`ApolloClientContextSource`、`ApolloClientContextSourceTest` |
| P3 只断言不重绑 + 策略收敛 | `ApolloClientContextSource` 只依赖 `SecurityDomainReadPolicy` 端口；`PolicyEnforcingClientAuthenticationProvider` 在认证成功后断言"已绑定上下文租户 == 已认证客户端租户"（`securityDomain` 一并断言），**不一致或未绑定上下文都返回 `invalid_client`**（2026-09-13 收紧，见 12.4）且不泄露内部原因，不 enrich、不重绑 | Apollo：`ApolloClientContextSource`、`PolicyEnforcingClientAuthenticationProvider`、`ApolloOauthContextPolicySourceConvergenceTest` |
| P4 删除重复绑定 SPI | 删除 `AuthenticatedClientRequestExecutor`、`AuthorizationGrantRouteBuilder#authenticatedClientRequestExecutor`、`AuthorizationServerInfrastructureFactory` 相关形参、introspection/revocation 控制器形参、Boot2/Boot3 装配；同步删除 `ApolloAuthenticatedClientTenantContextExecutor`、`AuthenticatedClientOauthContextResolver` | spark-iam：`AuthorizationGrantRoute`、`AuthorizationGrantRouteBuilder`、异常/原子控制器、两条发行线自动配置；破坏性变更说明见 `spark-iam/docs/plans/2026-09-12-authenticated-client-request-executor-removal.md` |
| P5 六表纳入隐式拦截 | 删除六个 Mapper 的类型级 `@InterceptorIgnore(tenantLine = "true")`，保留显式 `tenant_id` 谓词（双保险，不一致时 0 行 fail-closed）；启动期自检收敛到框架（`OauthContextBindingStartupValidator`：宿主自定义 binder + 既无 `OauthClientContextSource` 也无可见 resolver ⇒ fail-fast，仅用默认 binder ⇒ WARN），Apollo 侧不再重复实现；契约测试改为"不得关闭隐式拦截 + 上下文覆盖矩阵 + 方言中立 + 后台任务不得直接访问" | Apollo：`iam/authentication/infrastructure/mapper/*` 六个 Mapper、`AuthenticationMapperTenantContractTest`；spark-iam：两发行线 `OauthContextBindingStartupValidator` + `IamAuthorizationServerWebAutoConfiguration`、`docs/06-configuration-and-operations.md` |

### 12.1.1 装配缺口与加固（2026-09-12 复核）

复核发现两处"容易被忽略"的装配缺口，已修复并有测试锁定：

1. **过滤器注册范围过窄**：`OAuth2ContextAttributeFilter` 原先由共享工具方法注册到
   `webSettings.endpoints().authorize()`（默认仅 `/oauth/authorize`）。删除重复绑定 SPI 后，token /
   introspection / revocation 端点将没有任何边界绑定，而 `ApolloRequestContextBinder`、
   `V2FlowSelectionResolver`、`ApolloAuthenticatedSubjectResolver`、`ApolloProtocolPolicyService`
   都读取 `OauthContextHolder.current()`。现统一注册到 `/*`（与 §3 目标一致），是否绑定由分发器白名单决定。
   锁定测试：`SparkIamAuthorizationServerAssemblyTest#protocolBoundaryFilterBindsThroughApolloClientContextSource`
   （`/oauth/token` 在过滤器链内可见 tenant，交互路径不绑定）。
2. **框架没有默认 resolver，容易漏配**：框架无法为"请求 → 租户"提供默认映射，因此改为**启动期自检**：
   宿主提供自定义 `OauthContextBinder`（声明需要请求级上下文语义）却既没有 `OauthClientContextSource`
   也没有可见的 `OauthContextResolver<HttpServletRequest>` 时 fail-fast；只使用框架默认 binder 的部署仅 WARN，
   保持向后兼容。锁定测试：两发行线 `IamAuthorizationServerWebAutoConfigurationTest` 的
   `failsFastWhenAHostBinderIsRegisteredWithoutARequestResolver`。
3. **宿主侧解析器与分发器套娃**：原实现要求宿主同时维护"端点范围分发器 + 内层解析器"，端点范围还会与过滤器
   注册范围形成两处配置。现将两者下沉到框架：宿主只实现 `OauthClientContextSource`（clientId → 租户/安全域），
   框架负责端点范围（取自 `AuthorizationServerWebSettings`）、客户端标识提取（`TokenEndpointClientIdExtractor`）、
   请求级绑定与失败语义；Apollo 侧删除 `ApolloAuthorizeOauthContextResolver` 与
   `ApolloEndpointScopedOauthContextResolverConfiguration`。锁定测试：框架
   `ProtocolEndpointOauthContextResolverTest`（端点映射 + 五种传输 clientId 与转换器一致 + 交互/后台路径不绑定）、
   Apollo `ApolloClientContextSourceTest` 与 `SparkIamAuthorizationServerAssemblyTest`（端到端绑定、
   漏配 fail-fast）。

### 12.2 上下文覆盖矩阵（实施后）

| 访问 0020 表的路径 | 绑定入口 | 状态 |
| --- | --- | --- |
| `/admin/authentication/passkeys/**`、`/admin/authentication/verification-credentials/**` | `SparkIamAdminBearerInterceptor` | 已覆盖（未改动） |
| `/oauth/interactions/{id}`、`/resume`、`/deny`、`/social/authorize`、`/social/callback` | `InteractionContextRunner`（控制器内绑定一次；社交回调由 `state → interactionId`） | 已覆盖（P2） |
| `/oauth/token`（`extension_password` + 2FA、`social_login_ticket`、refresh 等） | `OAuth2ContextAttributeFilter` + 框架 `ProtocolEndpointOauthContextResolver` + Apollo `ApolloClientContextSource`（请求边界一次绑定） | 已覆盖（P0/P1/P3） |
| `/bff/**` 转发 | 转发后由服务端端点对应入口覆盖 | 已覆盖 |
| challenge 过期 / 超时清理任务 | 当前不存在此类任务（已核实：唯一 `@Scheduled` 均不访问六表），契约测试阻止未绑定任务直接访问 | 有守卫，无需改动 |

### 12.3 未在目标环境验证的项

1. 真实 MySQL / KingbaseES 上的 SQL 拼接执行（仅完成"方言中立"静态检查）；
2. 多节点并发（WebAuthn / 短信 challenge 双节点竞争、claim 后实例崩溃恢复）；
3. 浏览器端交互回归（密码 / Passkey 登录、TOTP / 短信 / 恢复码附加验证、Consent、社交回调）全链路；
4. `/bff/**` 转发链路的端到端租户一致性。

### 12.4 后续加固（2026-09-13）

| 项 | 决策 / 变更 | 落点与验证 |
| --- | --- | --- |
| P1 golden 时间炸弹 | `TokenIntrospectionHandler` 增加可注入 `Clock`（保留默认 `Clock.systemUTC()`）；两条发行线的 `OAuth2ProtocolMvcGoldenTest` 用 `Clock.fixed(2026-09-11T00:00:00Z)` 构造成员，golden 数值不变、语义不变 | `iam-authorization-server`：`TokenIntrospectionHandler`；`iam-spring-web` 216 全绿、`iam-spring-web-jakarta` 215 全绿 |
| P3.2 认证后断言收紧 | 协议端点客户端认证完成后：**未绑定上下文与租户不一致都返回 `invalid_client`**（原实现无上下文时放行） | `PolicyEnforcingClientAuthenticationProvider`；`PolicyEnforcingClientAuthenticationProviderTest#requestWithoutBoundContextFailsClosedAsInvalidClient` |
| P3.3 端点扩展点 | `AuthorizationServerEndpointSettings` 新增 `additional`（宿主追加协议端点）：进入协议端点范围与宿主安全链放行清单；配置键 `spark-iam.authorization-server.endpoints.additional`；路由仍由宿主提供 | `iam-web-core`：`AuthorizationServerEndpointSettings`、`AuthorizationServerConfigurationSettings.Endpoints#additional`、`AuthorizationServerSecurityEndpoints`；`ProtocolEndpointOauthContextResolverTest` + `IamAuthorizationServerWebAutoConfigurationTest#bindsHostDeclaredAdditionalProtocolEndpoints` |
| P3.4 文档对齐 | 计划第 3–4 节按最终实现重写，删除"宿主侧分发器"的过时描述；doc18（机制与接入）同步收紧语义与扩展点 | 本文件第 3/4/12 节；`spark-iam/docs/18-oauth-context-binding.md` |
| P3.1 版本策略 | 公共 SPI 破坏性变更（`AuthenticatedClientRequestExecutor` 删除）已确认除 `apollo-user-center` 外无其它宿主在用，随本次一次性升级，**`0.1.0-SNAPSHOT` 版本号不变** | 破坏性变更说明：`spark-iam/docs/plans/2026-09-12-authenticated-client-request-executor-removal.md` |

### 12.5 本地联调执行清单（P0/P2）

先本地联调、不推送/不发布 Nexus；按下面顺序执行并把结果回填到本表。

> **前置阻塞（2026-09-13 实测）**：`local` profile 启动 `authorization-server` 的过程被两处**既有**装配问题
> 依次挡住，均与本次上下文绑定/配置归并无关（本次提交未触碰相关类），需单独决策后再动：
>
> 1. **构造期 Bean 循环（已解除）**：
>    `flowGraphComposer → flowTaskRegistry → authenticationTask → authenticationMethodRegistry →
>    apolloSocialAuthenticationMethodHandler → socialLoginFlow → directGrantFlowResolver →
>    flowDefaultsProviderFactory → browserFlowDefaults → flowTaskRegistry`。
>    根因是框架侧 `flowTaskRegistry` / `FlowDefaultsProviderFactory` 在构造期强制实例化全部 task/provider，
>    而宿主的 provider 反向依赖 `FlowTaskRegistry`。已在 Apollo 侧做两处受控惰性化（行为不变，可回退）：
>    `V2FlowSelectionResolver` 的 defaults factory 改为首次兜底时解析、
>    `ApolloSocialAuthenticationMethodHandler` 的 `SocialLoginFlow` 改为处理请求时解析。
>    证据：日志不再报 `form a cycle`，可推进到 Bean 实例化阶段。
> 2. **内置流程引用未注册任务（已解除，2026-09-13）**：
>    原阻塞信息为 `Flow 'browser-default' references unregistered FlowTask 'mfa'`。
>    归属已定稿：任务名只描述机制，附加验证统一使用框架任务 `verification`
>    （页面语言 `mfa` ↔ 任务 `verification` ↔ ACR `urn:spark-iam:acr:mfa`）。
>    平台默认种子已收敛（`0005` + 增量 `0021-flow-2fa-task-alignment-{mysql,kingbase}.sql`），
>    宿主死常量 `ApolloFlowTaskEnums`（旧 `direct-grant-mfa`）已删除，不再保留任务名双向映射。
>
> 结论：步骤 1–2 已完成（依赖可达、框架构件安装、Apollo 单测全绿：`mvn -o test -pl authorization-server`
> = 944 tests 全绿、1 skipped）。步骤 3 及以后（真实启动、token 全量 grant、双库、多节点、浏览器、
> `/bff`）需要在**本地库执行 0021 迁移后**复跑：`mfa` 别名已不再注册，未迁移的环境仍会引用未注册任务。
> 脚本 `scripts/oauth-context-local-smoke.sh` 已就绪，迁移执行后可直接复跑。

> **口径对照（避免再次歧义）**
>
> | 层面 | 取值 | 说明 |
> | --- | --- | --- |
> | 页面 / 产品语言 | `mfa` | 面向用户的"第二因素"名称，仅出现在文案与页面名 |
> | Flow 任务 id | `verification` | 机制名；条件由组级 `verification-required-condition` 表达 |
> | 认证等级 URN | `urn:spark-iam:acr:mfa` / `urn:spark-iam:acr:mfa-strong` | 只使用已登记等级，历史别名不参与判定 |
> | 旧别名 | `mfa` / `mfa-condition` / `direct-grant-mfa` | 已废弃；仅由 `0021` 迁移改写存量数据 |

| 步骤 | 命令 / 操作 | 期望 |
| --- | --- | --- |
| 1 框架构建与安装 | `cd spark-iam && mvn -o install -DskipTests -pl :iam-core,:iam-web-core,:iam-authorization-server,:iam-spring-web,:iam-spring-boot-autoconfigure`（Boot3 追加 `:iam-spring-web-jakarta`，JDK 21） | 本地仓库更新为含 `OauthClientContextSource`、`ProtocolEndpointOauthContextResolver`、`additional` 的版本 |
| 2 Apollo 全量回归 | `cd apollo-user-center && mvn -o test -pl authorization-server` | 939 tests 全绿（1 skipped），无 `ClassNotFoundException` |
| 3 启动期自检 | 用联调配置启动 `UserCenterApplication`（Nacos 开启 `spark-iam.enabled=true`） | 启动成功；若去掉 `ApolloClientContextSource` 应报 `no OauthContextResolver<HttpServletRequest> bean is visible`，反向验证自检生效 |
| 4 租户绑定与断言 | `POST /oauth/token`（client_credentials / extension_password）、`POST /oauth/introspect`、`POST /oauth/revoke`；构造一次快照租户与客户端 `tenant_id` 不一致的数据 | 正常请求 200；不一致或未绑定上下文返回 `invalid_client`，日志分别出现 `Bound oauth context tenant does not match ...` / `No oauth context bound at the protocol boundary` |
| 5 双库 SQL | 同一套用例分别指向 MySQL 与 KingbaseES，观察 0020 六表语句 | INSERT 不出现重复 `tenant_id` 列；SELECT/UPDATE 条件拼接正确；无租户时命中 0 行而非跨租户命中 |
| 6 多节点并发 | 双实例 + 共享 Redis：WebAuthn / 短信 challenge 竞争、claim 后 kill 实例再恢复 | 只有一个实例 claim 成功；失败方 fail-closed；不出现跨租户命中 |
| 7 浏览器交互 | 密码 / Passkey 登录、TOTP / 短信 / 恢复码、Consent、社交回调；每次请求断言只绑定一次 | 全链路通过；`InteractionContextRunner` 计数为 1；缺 interactionId/快照/租户时返回交互协议错误 |
| 8 `/bff/**` 链路 | 经 BFF 走一遍登录与授权 | 后端租户上下文与 BFF 会话租户一致 |
| 9 扩展点验证 | 配置 `spark-iam.authorization-server.endpoints.additional[0]=/oauth/device` 并由宿主提供该端点 | 该路径进入协议端点范围并被安全链放行；未提供路由时 404（预期） |

回填要求：每步记录命令、结果计数、失败样例与结论；未通过项保留在表中，不标注为已完成。

### 12.6 后续加固：协议边界失败按端点契约渲染（2026-10-14）

**触发**：`/oauth/authorize` 上出现 `NoClassDefFoundError: OAuthClientContextNotFoundException`
（运行态 classpath 缺少该类，`catch` 无法链接），异常从协议边界过滤器逃逸，最终由宿主
`DefaultExceptionHandler` 渲染为业务信封 `{code:500, "请求失败", errorCode:"B0001",
errorMessage:"Filter execution threw an exception"}`——协议端点返回了宿主结构体。

**根因分层**：运行态构件缺类是直接原因；**协议边界失败没有协议渲染**是独立缺口——解析/绑定失败发生在进入
MVC 之前，`IamMvcFailureAdvice`（限定 `@IamWebEndpointContract` 控制器、且只处理 `Exception`）与端点自身的
协议渲染都看不到它，容器/宿主错误链必然把 `Error`/`RuntimeException` 变成宿主信封。

| 项 | 变更 | 落点与验证 |
| --- | --- | --- |
| 共享上下文解析 | 新增 `ProtocolEndpointFailureContextResolver`（`iam-web-core`，无 servlet 依赖）：按端点路径还原响应契约（authorize → `AUTHORIZATION`、token/introspection/revocation → `OAUTH2_PROTOCOL`、userinfo → `PROTECTED_RESOURCE`、logout/check_session → `OIDC_PROTOCOL`、`endpoints.additional` → `OAUTH2_PROTOCOL`），最长前缀匹配、与绑定范围同源 | `iam-web-core` 测试 7 例（契约映射、子路径、范围外为空、自定义/追加端点、空设置拒绝） |
| 边界渲染 | 两条发行线 `OAuth2ContextAttributeFilter` 只守护**进入链之前**的失败：解析或绑定抛出即用 `IamProtocolFailureRenderer` 渲染端点契约并打 `REPORTED_REQUEST_ATTRIBUTE`，不再调用链；进入链之后的失败保持原样传播（`IOException`/`ServletException` 语义不变） | 两条发行线过滤器测试各 10 例（原 5 例保留：入链在上下文中执行、链上受检异常传播、一次绑定、bind/close 配平；新增：链内异常不被改写、解析失败 500 `server_error` 且不进端点、绑定失败同样渲染、token 契约 401 + 挑战、authorize 契约 400 无挑战） |
| 装配 | 两条发行线 Web 自动配置把 `IamProtocolFailureRenderer` 与 `ProtocolEndpointFailureContextResolver` 注入过滤器 Bean（契约映射逻辑留在 `iam-web-core`，自动配置保持薄壳） | `mvn -o -pl iam-web-core,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am test`（JDK 8）BUILD SUCCESS：`iam-web-core` 139、`iam-spring-web` 244、`iam-spring-boot-autoconfigure` 164，全 0 失败；`mvn -o -pl iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am test`（JDK 21）BUILD SUCCESS：`iam-spring-web-jakarta` 243、`iam-spring-boot3-autoconfigure` 130（含 `Boot2Boot3DuplicationBoundaryTest` 23 例），全 0 失败 |

**未做/边界**：`IamResponsePolicyConsistencyVerifier` 未登记该过滤器（渲染器 Bean 本身即由唯一策略源派生，
无第二份策略实例；宿主覆盖渲染器 Bean 时才会出现分歧）；边界渲染只覆盖解析与绑定，端点自身失败仍由既有
渲染链负责。真实浏览器/多节点验收仍需在目标环境按 12.5 清单执行。
