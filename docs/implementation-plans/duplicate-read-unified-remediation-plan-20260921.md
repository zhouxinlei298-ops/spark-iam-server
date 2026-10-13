# 同表重复读取：统一修复方案（2026-09-21）

> 证据基线：[interaction-endpoint-duplicate-read-audit-20260920.md](interaction-endpoint-duplicate-read-audit-20260920.md)（tid 与逐端点统计）
> 归属判定：[interaction-duplicate-read-root-cause-and-fix-ownership-20260920.md](interaction-duplicate-read-root-cause-and-fix-ownership-20260920.md)
> 框架契约：`spark-iam/docs/18-oauth-context-binding.md` §18.4.1（两类执行域，不可合并）

## 0. 范围与总原则

范围：一次授权/登录链路上"同一张表被重复读取"的全部已知项，以及同源的契约不一致项（错误码渲染、认证方法取值域）。

总原则（后续所有修复都按这四条执行）：

1. **安全语义不降级**：身份/租户等安全上下文缺失必须 fail-closed；任何"复用"不得让禁用客户端、轮换密钥、锁定策略延迟生效。
2. **复用只允许"一次执行"域内**：不新增跨请求长 TTL 缓存用于安全敏感数据；作用域最外层关闭即清理。
3. **框架装配期提供、宿主零接入**：能由框架统一包装的不要求宿主实现（客户端快照即此模式）；纯宿主业务模型（租户投影、锁定策略）由宿主自己收敛。
4. **每项修复必须带可失败守卫**：守卫写好后必须做一次"故意违反 → 断言失败 → 恢复"的探针验证。

判定规则（新增资源时复用）：参与授权决策或身份判定 → 走安全上下文（fail-closed）；只是"同一请求内重复读没有收益"的解析/投影 → 走执行域或读模型缓存（可降级）。

## 1. 现状总览

| 编号 | 现象 | 归属 | 状态 | 关键证据 |
| --- | --- | --- | --- | --- |
| A1 | `resume` 客户端快照 4 张表各 2 次 | 框架（SPI 上下文缺失） | ✅ 已修 | tid `1e1220ae…`（修前） |
| A2 | `authorize` 客户端快照 2 次 | 框架（页面解析 SPI 只收 request） | ✅ 已修 | tid `62bd93a6…`（修前） |
| A3 | `resume` 成功路径预计 3–4 次解析 | 框架（授权端/ConsentTask 各自解析） | ✅ 代码覆盖，待有凭据验证 | 待 V2 |
| B1 | 交互快照每请求 2 次（宿主）+ 2 次（框架） | 宿主冗余 + 框架设计取舍 | ✅ 宿主已修；框架侧见 §3.4 | tid 全部交互请求 |
| C1 | `tenant_info`/`tenant_login_policy` 每链路 3–4 次 | 宿主读模型不统一、无缓存 | ✅ 已实现并**已复测**（2026-09-21，§3.3） | 复测：WARMUP 两行各 1 次；CACHED 两行 0 SQL；端点 SQL 6→4、3→1、3→1、2→0（审计文档 §12） |
| C2 | `/oauth/token`、`/oauth/introspect` 上 `sys_application_security_policy` 同参数读 2 次 | 宿主组件内重复加载 | ✅ 已修并**已复测**（2026-09-21） | 修前 tid `37fe043f…`、`b9e2d1af…`；修后 `token`/`introspect`/`revoke` 均 `sys_application_security_policy×1`，脚本输出"未发现同表重复读取" |
| D1 | `not_found`/`invalid_interaction`/`invalid_credentials` 渲染成 500 | 框架目录未登记自身错误码 | ✅ 已修 | tid `5d344a25…` |
| D2 | `command.method` 只认大写枚举名 | 框架取值域不自洽 | ✅ 已修 | tid `3de889b8…` |
| V1（BFF 下游链路验证） | `/bff/session` → `/admin/personal/info`、`/bff/context-tenant` → `/admin/tenant/getByTenantId` 的实际表读取 | ✅ 已验证（2026-09-21） | 审计文档 §11.3 | 下游各 1 条 SQL：`sys_protected_field_value×1`、`tenant_info×1`，无同表重复 |
| V2（凭据正确的 resume 路径验证） | 认证成功后 Flow 恢复阶段的客户端解析次数（A3 的实测确认） | ✅ 已验证（2026-09-21） | 审计文档 §11.2 | 成功路径各环节客户端快照均 ×1，A3 推断确认；`resume` 24 条 SQL 中另发现 C3 |
| C3 | `resume` 成功路径 3 类"同 SQL + 同参数"重复（`sys_application_client_scope×3`、`sys_platform_flow_{execution,edge,group}×2`、`sys_oauth_scope` 两组各 ×2） | 宿主仓储无缓存 + 单请求内跨组件重复调用 | ✅ 三类均已修并**已复测**（C3-1/C3-3 同意策略输入；C3-2 Flow 图） | 复测：`resume` 成功路径 24 条/17 组 → **11 条/11 组**，无同 SQL 同参数重复；C3-1/C3-3 缓存命中 0 SQL，C3-2 图行 2→1（审计文档 §13、§14） |
| F2 | 框架交互存储"先 `findById` 校验、再 `claim` 领取"，同一交互每请求读 2 次 | 框架 | ✅ 已修并**已复测**（见 §3.4、审计文档 §16） | 单测 + 并发守卫；线上 Passkey 登录成功，CSRF 失败后交互仍可恢复 |
| X1 | 一次登录由 5 个请求各解析一次客户端快照（跨请求未复用，12 条 SQL） | 宿主（框架只负责请求内复用） | ✅ 已实现并**已复测**（见 §3.6、审计文档 §15） | 实测：TTL 内相邻请求 `sys_application_client` **0 SQL**，超 60s 重新读取；`sys_application_client_secret` 始终 ×1；本环境 `master` 无策略行（按设计不做负缓存） |
| X2 | `tenant_sso_policy` 同一秒被 6 个并发请求各读一次 | 宿主（缓存已存在，缺单飞） | ✅ 已修并**已复测**（审计文档 §18.1/§18.5） | 复核修正：不是缺缓存，而是 30s TTL 到期瞬间的**缓存击穿**；改为按租户单飞。线上：15:13:08 控制台并发加载（400ms 内 9 个 tid）只读 **1** 次（`a884dc4c…`），修复前基线为同一毫秒 6 次 |
| X3 | 全局 Scope 目录（`sys_oauth_scope`）每个请求各读一次 | 宿主 | ✅ 已修并**已复测**（审计文档 §18.2/§18.5） | 首次读整目录 1 条 SQL（`09ce3396…`），同交互第 2 次及后续 12 次展示 **0 SQL** |
| X4 | `tenant_auth_page_profile` 登录页每次渲染各读一次 | 宿主 | ✅ 已修并**已复测**（审计文档 §18.3/§18.5） | 首次 `97580987…` 读 1 条，随后 9 次调用 **0 SQL**；写后失效 + 租户注销清理 |
| X5 | 框架 `isFlowInteraction(id,…)` 再读一次交互存储 | 框架 | ✅ 已修（审计文档 §18.4） | 新增 `isFlowInteraction(context,…)` 重载：复用宿主已加载快照，0 次存储读 |

## 2. 已落地（第 1 批，供回归对照）

| 侧 | 变更 | 关键文件 |
| --- | --- | --- |
| 框架 | 执行域 + 装配期包装装饰器 + 过滤器（最外层、按名称条件）+ 目录错误码登记 + `not_found→404` + `AuthenticationMethod.of` 大小写等价 | `RegisteredClientExecutionScope`、`ExecutionScopedRegisteredClientRepository`、`RegisteredClientExecutionScopeBeanPostProcessor`、`RegisteredClientExecutionScopeFilter`、`DefaultProtocolErrorCatalog`、`DefaultIamErrorStatusPolicy`、`AuthenticationMethod` |
| 宿主 | 交互快照每请求只读一次；渲染器收敛为单一提供者（删除竞争 Bean 与冗余交互目录）；仓储零缓存（复用由框架提供） | `InteractionContextRunner`、`AuthorizationInteractionService(Impl)`、`AuthorizationInteractionFailureConfiguration`、`ApolloProtocolFailureRenderingConfiguration`、`ApolloRegisteredClientRepository` |
| 守卫 | 执行域（域内 1 次/域外透传/异常关闭/嵌套）、过滤器注册与顺序、宿主装配包装、OauthContext 绑定配平（三入口）、目录错误码、`method` 大小写 | 两侧共 12 处测试（含"故意违反"探针验证） |
| 实测 | `/oauth/authorize`：客户端快照 4 张表 ×2 → ×1，单请求 SQL 11 → 6；`authorize/auto`/`token`/`introspect`/`revoke`/`logout` 均 ×1 | `scripts/protocol-endpoint-table-read-stats.sh`、审计文档 §10 |
| 已修（第 2 批） | C2：`ClientAuthenticationSecurityGuard` 策略改为"判定阶段解析一次、随 `ClientAuthDecision` 传递"，`recordFailure/reset` 复用；调用点 `PolicyEnforcingClientAuthenticationProvider` 改持 decision | 新增 `ClientAuthenticationSecurityGuardTest`（6 用例 + 探针验证），宿主全量 1179 tests 通过 |

## 3. 统一设计（实施记录；当前状态以 §1 总览为准）

### 3.1 复用机制的选型（决定：不引入第三种）

| 复用对象 | 机制 | 理由 |
| --- | --- | --- |
| 注册客户端快照 | 框架请求级执行域（已落地） | 跨组件（框架端点 + 宿主 SPI）共享，必须由框架装配期提供 |
| 应用安全策略（C2） | **组件内传递**（策略对象随判定结果带出） | 同一组件一次尝试内的两次读，最安全、零陈旧；不引入缓存 |
| 租户登录策略投影（C1） | 宿主读模型缓存（`CacheService` + 显式失效） | 跨接口共享的业务读模型，与既有 `ApplicationRepository`/`ApplicationMfaRepository` 模式一致 |

明确不做：跨请求长 TTL 缓存安全策略；把租户概念推进框架；为同一行数据维护两套缓存与失效语义。

### 3.2 C2：协议端点 `sys_application_security_policy` 重复读取

| 项 | 内容 |
| --- | --- |
| 现象 | `POST /oauth/token`、`/oauth/introspect`（客户端认证失败路径）同一策略行同参数读 2 次（SQL 与参数完全一致，间隔 8ms），随后才 INSERT `sys_client_auth_attempt` |
| 成因 | `ClientAuthenticationSecurityGuard.allows()` 调 `policy()` 做前置锁定检查（读 1）；失败后 `recordFailure()` 再调 `policy()` 取阈值跑 Lua 计数（读 2）；`ApplicationSecurityPolicyRepositoryImpl` 是裸 mapper，无缓存 |
| 归属 | 宿主（apollo-user-center） |
| 修法 | 让策略只加载一次并随判定结果传递：`allows(...)` 返回 `ClientAuthGuardDecision{allowed, policy}`；`recordFailure(decision)` 复用其中的策略；调用点 `PolicyEnforcingClientAuthenticationProvider` 改为持有 decision |
| 实施结果 | 已落地：`allows(...)` 返回 `ClientAuthenticationSecurityGuard.ClientAuthDecision{tenantId, appId, allowed, policy}`（含 `allowed/denied` 工厂供测试）；`recordFailure/reset` 改为接收 decision 并复用策略；判定为拒绝（IP 或锁定）时仍短路，不记账。**一次尝试（成功或失败）策略只读 1 次** |
| 兼容性 | `recordFailure` 仅一个调用点；`reset`/`unlock` 不变；对外 API 无变化 |
| 测试 | 计数断言：一次失败尝试 → `ApplicationSecurityPolicyRepository` 被调用 1 次；锁定态短路 → 0 次 `recordFailure` |
| 验证 | 复跑 `scripts/protocol-endpoint-table-read-stats.sh`，`token`/`introspect` 的 `sys_application_security_policy` 应为 ×1 |
| 风险 | 无（读取次数减少，策略即时性不变）；注意与 `PolicyEnforcingClientAuthenticationProvider` 上已有未提交改动协调 |
| 规模 | S（1 个组件 + 1 个调用点 + 1 个测试） |

### 3.3 C1：租户维表投影复用

| 项 | 内容 |
| --- | --- |
| 现象 | 一次登录页往返里 `tenant_info` 被 4–5 个入口各读 1 次、`tenant_login_policy` 被 3–4 个入口各读 1 次；认证页配置亦同 |
| 成因 | 宿主三个入口各自解析（`TenantAuthPolicyApplicationService`、`AdministrationTenantLoginPolicyQuery`、`resume` 链路），`TenantInfoRepositoryImpl`/`TenantLoginPolicyRepositoryImpl` 为无缓存裸查，而同模块 `ApplicationRepositoryImpl`/`ApplicationMfaRepositoryImpl` 已有 `CacheService` |
| 归属 | 宿主 |
| 修法 | ① 合成单一读模型 `TenantAuthPolicyProjection{tenant, status, loginPolicy, appearance}`，由 `tenant_info + tenant_login_policy + tenant_auth_page_profile` 一次装配；② 三个入口统一改走该投影；③ 用 `CacheService` 缓存（键 `apollo_authorization:tenant-auth-projection:{tenantId}`），在租户资料保存/更新/删除、登录策略保存、认证页配置发布/重置/回滚、租户数据删除路径显式失效；④ 把新键登记进 `TenantCacheEvictionService` 的租户前缀清单 |
| 实施结果 | 见下方"落地形态"：投影只覆盖**被重复读的两行**（租户资料 + 登录策略），认证页配置不纳入（本来只读 1 次/往返，且避免把嵌套视图对象放进缓存） |
| 测试 | 三入口共用投影的计数断言（每链路 `tenant_info` ≤1、`tenant_login_policy` ≤1）；写路径失效断言（更新策略后下一次读取拿到新值） |
| 验证 | 复跑 `scripts/interaction-duplicate-read-audit.sh`：`/{tenant}/auth/login/policy`、`/oauth/interactions/{id}` 的租户表次数各 ≤1 |
| 风险 | 失效点遗漏会导致策略更新延迟 → 用 `TenantCacheEvictionService` 前缀清单 + 失效断言覆盖；禁用租户仍 fail-closed（投影里带 `status`，不改变语义） |
| 规模 | M（1 个投影 + 3 个入口 + 4 处写路径 + 2 个测试） |

**落地形态（2026-09-21）**

| 组件 | 说明 |
| --- | --- |
| `TenantAuthPolicyProjection` | 不可变值对象（`tenant` + `loginPolicy`），提供 `tenantEnabled()` 统一"存在且启用"判定；**只做内存装配，不进入缓存** |
| `TenantAuthPolicyProjectionProvider` | 唯一读写入口：按行缓存——`tenant_info`（键 `apollo_authorization:tenant_info:{tenantId}:detail`）与 `tenant_login_policy`（键 `apollo_authorization:tenant_login_policy:{tenantId}:active`），兜底 TTL 12h，空值不缓存（`cacheNullValues=false`）；未命中时各读 1 次，租户禁用/缺失不读策略；`evict(tenantId)` 同时删除两个键，失效失败直接抛出以免留下陈旧策略 |
| 消费方改造 | `TenantAuthPolicyApplicationService`（登录页策略）、`AdministrationTenantLoginPolicyQuery`（授权交互 / 交互恢复）、`PublicRegistrationApplicationService`（注册页策略）三处改为只依赖该投影，不再直查两张表 |
| 失效点 | `TenantInfoServiceImpl#save`（默认登录策略写入后）/`#updateById` 成功后、`TenantLoginPolicyApplicationService#saveCurrent` 成功后调用 `evict`；租户注销由 `TenantCacheEvictionService` 的租户前缀清单覆盖（已登记 `CacheKeyDefinition.TENANT_AUTH_POLICY`） |
| 测试 | 新增 `TenantAuthPolicyProjectionProviderTest` 6 用例（一次读一次用、失效后重载、禁用/缺失不读策略、空租户短路、空租户失效 no-op），并以探针验证守卫可失败（临时绕过缓存 → `tenantAndPolicyAreLoadedOnceAndReusedWithinCacheLifetime` 失败，恢复后全绿）；宿主全量 1185 tests 通过 |

**实施事故与修正（2026-09-21 当天）**

第一版把 `TenantAuthPolicyProjection`（final 复合对象）整体放进缓存，重启后**所有登录相关端点返回 500**，日志根因：

```
SerializationException: Could not read JSON: Unexpected token (START_OBJECT),
expected START_ARRAY: need JSON Array to contain As.WRAPPER_ARRAY type information for class java.lang.Object
at [Source: {"tenant":["...TenantInfo",{...}], "loginPolicy":[...]}]
```

机理：框架缓存用 `RedisObjectSerializer`（`Jackson2JsonRedisSerializer<Object>` + `DefaultTyping.NON_FINAL` + `As.WRAPPER_ARRAY`），只给**非 final** 类型加最外层类型包装。`TenantAuthPolicyProjection` 是 final → 写入时没有最外层包装，读回时按 `Object` 反序列化要求包装数组 → 失败。既有缓存对象（`Application`、`ApplicationMfa`、`TenantPasskeyRpConfig`）都是非 final 实体，所以一直没暴露这个约束。

修正：改为**按行缓存普通实体**（不再缓存复合对象），并新增 `TenantAuthPolicyCachePayloadTest`：

1. 断言两个缓存行必须是非 final（守住宿列化器约束）；
2. 用**真实** `RedisObjectSerializer` 对 `TenantInfo`、`TenantLoginPolicy` 做序列化往返断言（无需启动应用即可验证载荷兼容性）。

宿主全量随之更新为 **1188 tests / 0 failures / 0 errors / 1 skipped**。

### 3.4 F2：交互存储 `validateAndClaim` 合并（可选）

| 项 | 内容 |
| --- | --- |
| 现象 | 框架 `AuthorizationInteractionOrchestrator.resume` 先 `findById`（校验 CSRF/主体）再 `claim`（原子领取），同一交互读 2 次；宿主侧已从 2 次降到 1 次 |
| 归属 | 框架 |
| 修法（已实施） | 未新增存储接口方法，直接复用编排器既有的 `claimValidatedInteraction`：把 `resume` / `deny` / `completeVerificationFlow` / `completeAuthenticationFlow` / `resendVerificationFlow` 五条路径统一为"**一次原子领取 + 校验，失败回填**"，并把 `completeFlowInteractionInternal` 改为接收已领取上下文。**不改仓储 SPI、不影响宿主** |
| 语义变化 | 校验失败（CSRF/主体/过期）时交互先被领取再回填，而不是"先校验、后领取"；结果对调用方不变（仍是 4xx，交互未丢失）。非 Flow 分支提前拒绝时同样先回填再抛错 |
| 测试 | 新增 `AuthorizationInteractionOrchestratorSingleReadTest`：① `resume` 只允许一次领取（`findById` = 0、`claim` = 1）；② CSRF 失败后交互仍在存储中；③ `deny` 并发只允许一方成功（探针验证：还原"先查后领"后 ① ② 断言失败） |
| 风险 | 并发语义敏感；领取/回填之间进程崩溃会丢失该次交互（与既有 `claimValidatedInteraction` 同一窗口，未新增风险面） |
| 规模 | S（框架编排器 1 处重构 + 3 条测试） |

### 3.5 V1/V2：验证缺口补齐

| 项 | 前置条件 | 步骤 | 期望 |
| --- | --- | --- | --- |
| V1 `/bff/session`、`/bff/context-tenant` | 受控本地账号 + 浏览器完成一次登录（拿到 BFF 会话与 Bearer） | 按 tid 抓 `/bff/session` → `/admin/personal/info`、`/bff/context-tenant` → `/admin/tenant/getByTenantId` 两条链 | `sys_users` ×1（走缓存）、`tenant_info` ×1；若 C1 落地则 ≤1 |
| V2 `resume` 成功路径 | 受控账号（口令正确） | `POST /oauth/interactions/resume` 走完认证 → Flow → 授权码 | 客户端快照 ×1（A3 已由执行域覆盖）；交互存储访问 ≤3 |

统一的验证入口：`scripts/interaction-duplicate-read-audit.sh`（交互/策略/BFF）+ `scripts/protocol-endpoint-table-read-stats.sh`（协议端点）。两者都以 tid 归并并输出「表 × 次数」，新增修复后只需对照期望列。

### 3.6 X1：跨请求客户端快照复用（宿主侧）

| 项 | 内容 |
| --- | --- |
| 现象 | 一次登录（`authorize` → 交互展示 → 至多 3 次 `resume` → `token`）由 5 个 HTTP 请求各自解析同一客户端快照，每次 3 条 SQL。框架执行域只覆盖**单次请求**，跨请求部分重复 12 条 SQL |
| 归属判定 | **宿主**。框架负责"请求内复用"（`RegisteredClientExecutionScope`，宿主零接入）；跨请求复用需要主机名下的存储、TTL 与写路径知识（谁在什么时候改客户端配置），框架无从得知，强行下沉会变成"框架替宿主决定缓存策略"。因此框架只在文档中给出契约（见 `spark-iam/docs/18-oauth-context-binding.md` 18.4.1），实现在宿主 |
| 修法 | `ClientProtocolSnapshotCache`（`apollo.oauth.client-protocol-cache.ttl-seconds`，默认 60s，`<=0` 关闭）只复用 **`sys_application_client` 行与 `sys_application_client_policy` 行**；`DatabaseRegisteredClientSnapshotQueryAdapter` 改走 `getByAppIdForProtocol`；两个仓储实现覆盖 `save/update/updateById/removeById/removeByAppId` 全部应用内写路径做写后失效；`TenantCacheEvictionService` 增加两个无租户段前缀的按 appId 清理 |
| 不缓存什么 | **`sys_application_client_secret` 永不缓存**：密钥轮换、`RETIRING`、`expires_at` 到期都在下一个请求立即生效，本方案不引入任何密钥层面的延迟窗口 |
| 载荷约束 | 只缓存非 final 普通实体（与 C1 事故同源约束），`ClientProtocolSnapshotCachePayloadTest` 用真实 `RedisObjectSerializer` 做往返断言；未命中不写空值，禁用/不存在的客户端不会被负缓存放大 |
| 残留风险 | 仅"绕过应用直接改库"的场景存在 ≤ TTL（默认 60s）的配置陈旧窗口；应用内任何写路径都即时失效。这是**刻意接受的取舍**，替代"先查后改再回填"式的复杂一致性方案 |
| 测试 | `ApplicationClientRepositoryImplTest`（7）、`ApplicationClientPolicyRepositoryImplTest`（4）、`ClientProtocolSnapshotCachePayloadTest`（5）；探针验证：移除 `update` 失效后"写后必须重读"断言失败 |
| 规模 | M（宿主 2 个仓储 + 1 个缓存组件 + 配置项 + 3 个测试类） |

## 4. 实施顺序与提交策略

| 阶段 | 内容 | 依赖 | 建议 |
| --- | --- | --- | --- |
| A1（宿主） | C2 | 无（需先与 `PolicyEnforcingClientAuthenticationProvider` 的未提交改动合并） | 先做：规模 S、风险低、直接消掉协议端点唯一的同表重复 |
| A2（宿主） | C1 | 无 | 次做：规模 M，涉及写路径失效点，需要一次专门回归 |
| A3（宿主/框架） | C3（`resume` 成功路径 Flow/scope 重复读取） | 先做调用点定位 | 规模 M：Flow 图是版本化内容，缓存需按 `flow_key+version`/内容摘要并在发布时失效；scope 目录同理 |

### C3 定位与实施（2026-09-21）

| 子项 | 调用链（已核实） | 处置 |
| --- | --- | --- |
| C3-1 `sys_application_client_scope` ×3 | 客户端快照 1 次 + `ApolloScopeConsentPolicy`（宿主实现框架 `ScopeConsentPolicy`）2 次，每次调 `listByAppIdForProtocol` | ✅ 已修：`ApplicationClientScopeRepositoryImpl.listByAppIdForProtocol` 接入既有（此前**闲置**）的 `application_scope_app_id:{APP_ID}` 缓存键，`replaceByAppId`/`removeByAppId` 写后立即失效 |
| C3-3 `sys_oauth_scope` 两组 ×2 | 同 C3-1：`ApolloScopeConsentPolicy` 每次求值读 `listConsentRequiredScopeCodes()` + `listHiddenFromConsentScopeCodes()` | ✅ 已修：`OauthScopeRepositoryImpl` 三个标志目录（consent_required / hidden_from_consent / discovery_enabled）按标志缓存，`save`/`update`/`removeById` 写后失效全部标志缓存；返回值改为防御性副本 |
| C3-2 `sys_platform_flow_{execution,edge,group}` ×2（`flow_definition_id=101`） | 宿主 `DatabaseVersionedFlowCatalog`（框架 `VersionedFlowLoader`/`FlowDefinitionLoader` 实现）每次解析读三张图行表；框架在一次 `resume` 里解析两次（授权路由判定 + Flow 执行/恢复） | ✅ 已修（2026-09-21，见下） |

**C3-2 实施（2026-09-21）**：图行按 `(source, definitionId, lockVersion)` 缓存（键 `apollo_authorization:flow_graph_rows:{SOURCE}:{DEFINITION_ID}:{LOCK_VERSION}`，TTL 60s 兜底）。

失效面确认结论：`FlowDraftNodeCommands.insert/remove/updateCondition` 全部经 `Scope.persist(...)` → `saveDraftGraph(...)`，与草稿图保存、发布一致地让定义行 `lockVersion + 1`（`PlatformFlowAdministrationService:524/616`、`TenantFlowAdministrationService:501/591`）→ **任何图内容变化都会换键**，不存在下发旧图的窗口；60s TTL 只用于兜住"绕过应用直接改库"的带外变更。缓存只包住 6 个原始行读取（平台/租户 × execution/edge/group 行表），派生的映射仍是纯内存转换。

**已验证的测试**：`ApplicationClientScopeRepositoryImplTest`（4 用例）、`OauthScopeRepositoryImplTest`（3 用例）、`DatabaseVersionedFlowCatalogTest`（新增 2 条缓存守卫：同 `lockVersion` 两次解析只读一次图行；`lockVersion` 递增后必须重读）、`FlowGraphCachePayloadTest`（2 用例：图行实体非 final + `ArrayList<实体>` 真实序列化往返），宿主全量 **1199 tests / 0 failures / 0 errors / 1 skipped**。

**C3 线上复测（2026-09-21，宿主 `2bc3ac0b4` + 框架 `9f113db`，本地 `local` profile）**：浏览器执行一次完整 Passkey 登录后按「表 + SQL + 参数」归并——

| 轮次 | tid | `resume` SQL | C3-1 `sys_application_client_scope` | C3-3 `sys_oauth_scope` 两目录 | C3-2 三张图行表 |
| --- | --- | --- | --- | --- | --- |
| 修前 | `66cb4985…` | 24 条 / 17 组 | 3 | 各 2 | 各 2 |
| 修后（冷缓存） | `2ea95a4c…` | 13 | 0（命中） | 各 1（首读入缓存） | 各 1 |
| 修后（热缓存） | `21fede7b…` | **11 条 / 11 组** | **0** | **0** | 各 1 |

同一轮回归：`/oauth/token`（`dd2c9f3f…`）7 条 SQL、`sys_application_security_policy×1`（C2 仍成立）；BFF 下游 `/admin/personal/info`、`/admin/tenant/getByTenantId` 各 1 条 SQL（V1 仍成立）；无任何同 SQL 同参数重复。详见审计文档 §14。

余留观察项（本轮不做）：一次登录里 `resume` 被调用 3 次，每次各解析一遍客户端快照（3 表 ×1/请求）——执行域按请求隔离，安全敏感快照不做跨请求长 TTL 缓存；若要收敛到"一次登录一次解析"需按交互/会话为键的失效面（与 C1 同源风险）。
| B（框架，可选） | F2 | 框架版本发布 | 与其他框架变更合并，避免频繁发版 |
| V | V1/V2 验证 | 受控账号 | 与 A1/A2 同环境执行 |

提交顺序：`spark-iam` 先（当前新增文件已 staged），`apollo-user-center` 后（按阶段提交）。两仓独立，无法单提交合并。

升级注意（框架）：`DefaultProtocolErrorCatalog` 新增标准描述符后，其他宿主若把同码描述符作为 custom descriptors 传入会 fail-fast；需删除重复项或改用覆盖式包装目录（Apollo 对 passkey/challenge 文案即此方式）。

## 5. 统一守卫与回归清单

| 层 | 守卫 | 覆盖 |
| --- | --- | --- |
| 框架 | 执行域（域内 1 次/域外透传/被拒绝不缓存/嵌套恢复/异常仍关闭）、过滤器注册 + 最外层顺序、错误码目录、`method` 大小写、OauthContext 绑定配平 | 已交付 |
| 框架 | F2 单次领取 + 并发唯一胜出 + 失败回填（`AuthorizationInteractionOrchestratorSingleReadTest`，含探针） | 已交付 |
| 宿主 | 装配包装断言、交互快照单读、C2 策略读取计数、C1 投影计数 + 写路径失效、C3 仓储读计数 + 写后失效（`ApplicationClientScopeRepositoryImplTest`／`OauthScopeRepositoryImplTest`／`DatabaseVersionedFlowCatalogTest`／`FlowGraphCachePayloadTest`） | 已交付 |
| 流程 | 每个新守卫必须做一次"故意违反 → 失败 → 恢复"探针，并在文档记录探针命令与失败信息 | 已形成惯例（见归属文档 §7.1.2） |

## 6. 风险登记

| 风险 | 影响 | 缓解 |
| --- | --- | --- |
| 把安全策略（锁定阈值等）改成跨请求缓存 | 锁定策略/阈值变更延迟生效 | 仍明确列为"不做"；C2 用组件内传递 |
| 客户端快照跨请求复用（X1） | 禁用客户端/改 redirect uri 在 TTL 内延迟生效；密钥轮换若缓存则会延迟 | 只复用客户端行与策略行、**密钥行永久实时读取**、`<=0` 可关闭、所有应用内写路径写后立即失效、TTL 默认 60s 仅兜带外改库；风险与失效点登记在审计文档 §15 |
| C1 失效点遗漏 | 租户策略更新后旧值继续生效 | 失效点清单化 + `TenantCacheEvictionService` 登记 + 失效断言测试 |
| 框架 SPI 变更破坏其他宿主 | 其他宿主编译/行为破坏 | 只用 default 方法或新增重载；Boot2/Boot3 双向同步并过同源守卫 |
| 日志异步落盘（1–3 分钟） | 统计/验证误判为"无日志" | 两个脚本都内建等待；文档写明必须"发请求 → 等待 → 按 tid 取" |
| 与宿主并行的本地改动冲突 | 修改被覆盖或行为不一致 | 实施前先确认工作区（如 `PolicyEnforcingClientAuthenticationProvider` 的未提交改动） |

## 7. 交付物清单

| 类别 | 文件 |
| --- | --- |
| 审计证据 | `docs/implementation-plans/interaction-endpoint-duplicate-read-audit-20260920.md`、`artifacts/interaction-duplicate-read-audit-20260920.log.txt` |
| 归属分析 | `docs/implementation-plans/interaction-duplicate-read-root-cause-and-fix-ownership-20260920.md` |
| 本方案 | `docs/implementation-plans/duplicate-read-unified-remediation-plan-20260921.md` |
| 复跑脚本 | `scripts/interaction-duplicate-read-audit.sh`、`scripts/protocol-endpoint-table-read-stats.sh` |
| 框架契约 | `spark-iam/docs/18-oauth-context-binding.md` §18.4.1 |
| 复测证据 | 审计文档 §10（协议端点统计）、§11（V1/V2）、§12（C1）、§14（C3）；脚本落盘等待 + tid 归并 |
| 新增实测证据 | 审计文档 §15（X1 全链路）、§16（F2 线上冒烟）；框架 `docs/18-oauth-context-binding.md` §18.4.1.1（跨请求复用契约） |
| 剩余候选（已实施） | X2 `tenant_sso_policy` 单飞、X3 全局 Scope 目录、X4 认证页品牌配置、X5 框架 `isFlowInteraction` 重载（§1 表与审计文档 §18） |
| 剩余候选（未实施） | ① 宿主 `InteractionContextRunner` 读 + 框架 `claim` = 每次 resume 2 次 Redis 读：要降到 1 次需要"先领取再绑定安全上下文"或把租户编进 interactionId，收益约 0.2ms/请求而改动面涉及安全上下文绑定顺序与 ID 契约 → **评估后不做**（见 §3.6 说明）；② 管理后台看板统计 COUNT（`sys_application`/`sys_work_order` 等，窗口内 6–9 次）：属"每请求各读一次"的看板刷新，不是同表重复；缓存会引入统计陈旧，建议改前端聚合或另立项 → **不做**。逐项证据见审计文档 §15.2.1、§17、§18 |
