# 授权交互链路：同表重复读取审计（2026-09-20）

## 元信息

| 项目 | 内容 |
| --- | --- |
| 审计对象 | `/oauth/interactions/{interactionId}`、`/{tenant}/auth/login/policy`、`/oauth/interactions/resume`、`/bff/session`、`/bff/context-tenant` |
| 对照接口 | `GET /oauth/authorize`、`GET /{tenant}/registration/policy` |
| 环境 | 本地 `authorization-server`（`local` profile，`http://localhost:8701`，进程 30428），Nacos `127.0.0.1:8848` |
| 仓库状态 | `apollo-user-center` @ `feat-passkey`，HEAD `e00872bd7`，工作区改动仅 `.idea/workspace.xml` |
| 日志 | `apollo-user-center/logs/apollo-user-center.log`（MyBatis DEBUG 全量 SQL + `@HttpRequestLog` 控制器日志） |
| 复跑入口 | `scripts/interaction-duplicate-read-audit.sh` |
| 原始片段 | [artifacts/interaction-duplicate-read-audit-20260920.log.txt](artifacts/interaction-duplicate-read-audit-20260920.log.txt) |
| 成因与修复归属 | [interaction-duplicate-read-root-cause-and-fix-ownership-20260920.md](interaction-duplicate-read-root-cause-and-fix-ownership-20260920.md)（框架侧 vs 宿主侧判定） |
| 统一修复方案 | [duplicate-read-unified-remediation-plan-20260921.md](duplicate-read-unified-remediation-plan-20260921.md)（已修/待修/顺序/守卫/风险） |
| 审计结论 | **存在重复**：`/oauth/interactions/resume` 单请求内客户端快照 4 张表各读 2 次；`tenant_info`/`tenant_login_policy` 在登录页链路上被 2–5 个接口各读 1 次 |
| 修复状态 | 2026-09-20 已落地第一批：客户端快照改为**每请求一份**（框架执行域 + 宿主仓库接入）、交互快照每请求只读一次、框架自有错误码不再渲染成 500、`method` 大小写等价。详见归属文档 §7 |
| 审计阶段代码状态 | 审计与演练阶段为只读；修复在审计之后单独实施并附测试证据 |

---

## 1. 方法与限制

### 1.1 追踪方法

1. 每次请求在日志里的行首格式为 `时间 [correlationId.spanId] [tenantId: x] [LEVEL] pid [logger] : 消息`，`[correlationId.spanId]` 即本次请求的 tid；同一请求的所有 SQL 与控制台日志共用同一 tid。
2. 控制器层 `@HttpRequestLog` 打印 `请求接口:【URI】`，用于把 tid 映射到接口（`/{tenant}/auth/login/policy`、`/{tenant}/registration/policy` 两个公开策略接口**未加**该注解，只能按时间与 SQL 形态对应，文档中已单独标注）。
3. 交互标识来源：`GET /oauth/authorize?...&client_id=master&redirect_uri=http://localhost:3000/api/bff/callback&code_challenge_method=S256` → `302` 到 `http://localhost:3000/tenant/master/auth/login?interaction_id=…&csrf_token=…`。

### 1.2 日志侧限制（影响取证方式）

- **异步落盘**：日志文件写入有 1–3 分钟延迟且成批刷出。逐条 `tail` 会得到"零新增"的假象，必须"发请求 → 等待 → 按 tid 取"。
- **重启截断**：当日 16:19 / 16:33 / 16:34 三次重启都清空了该文件，重启前的轨迹已不可恢复；本审计只覆盖 16:34 之后的请求。
- 因此本审计的原始证据以 [artifacts/interaction-duplicate-read-audit-20260920.log.txt](artifacts/interaction-duplicate-read-audit-20260920.log.txt) 固定留存，避免再次被截断。

### 1.3 脱敏

原始片段仅保留 tid 匹配行；`csrfToken` 已替换为 `***REDACTED***`。日志里的 `/oauth/interactions/resume` 请求体在打印前已由 `AuthenticationCompleteCommandRequest#clear()` 清空密码，实测片段中不含密码原文。TID 为 `N/A` 的启动日志（含 Dubbo/Nacos 配置、Spring 生成口令等）未纳入附件。

---

## 2. 结论速览

| # | 重复类型 | 重复对象 | 次数 | 证据 tid |
| --- | --- | --- | --- | --- |
| 1 | 单请求内 | `sys_application_client`、`sys_application_client_policy`、`sys_application_client_secret`、`sys_application_client_scope` | 每张表 2 次 / 每请求 | `1e1220ae…`（resume）、`350de416…`/`6d129379…`/`62bd93a6…`（authorize 对照） |
| 2 | 跨接口 | `tenant_info` | 每个登录页生命周期最多 5 次 | `43480906…`、`55220c6a…`、`1e1220ae…`、`26657eae…`、`/bff/context-tenant` 下游（未验证，见 §6） |
| 3 | 跨接口 | `tenant_login_policy` | 每个登录页生命周期最多 4 次 | `43480906…`、`55220c6a…`、`1e1220ae…`、`26657eae…` |
| 4 | 同源（非表） | 授权交互快照（Redis 交互存储） | 每请求 2 次 | `8c708bf0…`、`a0701f6c…`、`55220c6a…`、`1e1220ae…` |

> 各条重复的链路成因与"改框架还是改宿主"的判定见 [interaction-duplicate-read-root-cause-and-fix-ownership-20260920.md](interaction-duplicate-read-root-cause-and-fix-ownership-20260920.md)：A1/A2/A3/D1 归 spark-iam，B1/C1/D2 一致性部分归 apollo-user-center。

---

## 3. tid 索引

`SQL 次数` 为本次请求实际下发的 MyBatis 语句数（`Preparing` 计数）；`表` 为涉及的表。

| tid（前 8 位） | 时间 | 接口 | HTTP | SQL 次数 | 表 |
| --- | --- | --- | --- | --- | --- |
| `62bd93a6` | 16:35:03 | `GET /oauth/authorize`（对照） | 302 | 11 | client ×2、client_policy ×2、client_secret ×2、client_scope ×2、sys_dict、tenant_info、tenant_login_policy |
| `8c708bf0` | 16:35:06 | `GET /oauth/interactions/{interactionId}` | 200 | 3 | tenant_info、tenant_login_policy、sys_oauth_scope |
| `56787637` | 16:35:27 | `GET /oauth/interactions/{interactionId}` | 200 | 3 | 同上 |
| `c17a5bc9` | 16:35:49 | `GET /bff/session` | 401 | 0 | 无（未进入下游） |
| `5d344a25` | 16:36:10 | `GET /oauth/interactions/{不存在}` | 500 | 0 | 无（`errorCode=not_found`） |
| `6d129379` | 16:36:19 | `GET /oauth/authorize`（对照） | 302 | 10 | client ×2、client_policy ×2、client_secret ×2、client_scope ×2、tenant_info、tenant_login_policy |
| `a0701f6c` | 16:36:37 | `GET /oauth/interactions/{interactionId}` | 200 | 3 | tenant_info、tenant_login_policy、sys_oauth_scope |
| `aa33607d` | 16:36:54 | `GET /oauth/interactions/{不存在}` | 500 | 0 | 无（`errorCode=not_found`） |
| `9d019461` | 16:36:54 | `GET /bff/context-tenant` | 401 | 0 | 无（BFF 认证过滤器拒绝） |
| `17133b16` | 16:36:54 | `GET /bff/session` | 401 | 0 | 无 |
| `80613271` | 16:36:59 | `GET /oauth/interactions/{不存在}` | 500 | 0 | 无 |
| `6615bb57` | 16:36:59 | `GET /bff/session` | 401 | 0 | 无 |
| `55220c6a` | 16:37:18 | `GET /oauth/interactions/{interactionId}` | 200 | 3 | tenant_info、tenant_login_policy、sys_oauth_scope |
| `26657eae` | 16:37:18 | `GET /{tenant}/registration/policy` ※ | 200 | 2 | tenant_info、tenant_login_policy |
| `43480906` | 16:38:11 | `GET /{tenant}/auth/login/policy` ※ | 200 | 3 | tenant_info、tenant_login_policy、tenant_auth_page_profile |
| `3de889b8` | 16:39:14 | `POST /oauth/interactions/resume`（`method` 小写） | 500 | 0 | 无（`errorCode=invalid_interaction`，见 §7.2） |
| `e6cd4e6f` | 16:40:39 | `GET /oauth/interactions/{已过期}` | 500 | 0 | 无（`errorCode=not_found`） |
| `4f3b2217` | 16:40:51 | `GET /oauth/interactions/{已过期}` | 500 | 0 | 无 |
| `350de416` | 16:41:27 | `GET /oauth/authorize`（对照） | 302 | 10 | 同 `6d129379` |
| `44a7cd3b` | 16:41:27 | `POST /oauth/interactions/resume`（`method` 小写） | 500 | 0 | 无（`errorCode=invalid_interaction`） |
| `1e1220ae` | 16:41:36 | `POST /oauth/interactions/resume`（`method=PASSWORD`，错误口令） | 500 | 13 | 见 §4.3 |
| `ea134191` | 16:52:38 | `GET /oauth/authorize`（对照） | 302 | ≥2 | 落盘不完整，仅作为复跑时的参考 |

※ 该 Controller 未标注 `@HttpRequestLog`，tid 与接口的对应依据是请求发起时间 + SQL 形态（`PublicTenantAuthPolicyController#get` / `PublicRegistrationController#policy`）。

---

## 4. 逐接口表读取清单

### 4.1 `GET /oauth/interactions/{interactionId}` — 3 条 SQL，无表级重复

证据：`8c708bf0…`、`a0701f6c…`、`55220c6a…`（三次独立请求结果一致）。

```
tenant_info                 SELECT ... FROM tenant_info WHERE (tenant_id = ?)
tenant_login_policy         SELECT * FROM tenant_login_policy WHERE tenant_id = ? AND status = 1
sys_oauth_scope             SELECT ... FROM sys_oauth_scope WHERE ...
```

注意：`trustedApplication()` 名义上要读 `sys_application` + `sys_application_mfa`，但这两张表走 `CacheService`，因此日志中**没有**对应 SQL——这也是本接口只出现 3 条 SQL 的原因。

### 4.2 `GET /{tenant}/auth/login/policy` — 3 条 SQL

证据：`43480906…`。

```
tenant_info                 SELECT ... FROM tenant_info WHERE (tenant_id = ?)
tenant_login_policy         SELECT * FROM tenant_login_policy WHERE tenant_id = ? AND status = 1
tenant_auth_page_profile    SELECT * FROM tenant_auth_page_profile WHERE tenant_id = ?
```

对照组 `GET /{tenant}/registration/policy`（证据 `26657eae…`）读的是同样的前两张表，无缓存，属于同一行的第三次读取。

### 4.3 `POST /oauth/interactions/resume` — 13 条 SQL，其中 4 张表各重复 1 次

证据：`1e1220ae…`（完整序列，按时间顺序）。

```
 1  tenant_info                 FROM tenant_info WHERE (tenant_id = ?)
 2  tenant_login_policy         FROM tenant_login_policy WHERE tenant_id = ? AND status = 1
 3  sys_application_client      FROM sys_application_client WHERE is_delete = 0 AND app_id = ? LIMIT 1   ← 第 1 轮
 4  sys_application_client_policy   FROM sys_application_client_policy WHERE app_id = ? LIMIT 1          ← 第 1 轮
 5  sys_application_client_secret   FROM sys_application_client_secret WHERE app_id = ? AND status IN … ← 第 1 轮
 6  sys_application_client_scope    FROM sys_application_client_scope cs INNER JOIN sys_oauth_scope s … ← 第 1 轮
 7  sys_application_client      FROM sys_application_client WHERE is_delete = 0 AND app_id = ? LIMIT 1   ← 第 2 轮
 8  sys_application_client_policy   FROM sys_application_client_policy WHERE app_id = ? LIMIT 1          ← 第 2 轮
 9  sys_application_client_secret   FROM sys_application_client_secret WHERE app_id = ? AND status IN … ← 第 2 轮
10  sys_application_client_scope    FROM sys_application_client_scope cs INNER JOIN sys_oauth_scope s … ← 第 2 轮
11  sys_application_security_policy FROM sys_application_security_policy WHERE tenant_id = ? AND app_id = ?
12  sys_users                  FROM sys_users WHERE tenant_id = ? AND username = ? AND status = 1 AND is_delete = 0
13  sys_client_auth_attempt    INSERT INTO sys_client_auth_attempt (…)     ← 口令错误，记录失败
```

第 3–6 行与第 7–10 行的 SQL 文本、参数（`master`）完全一致，是同一个客户端快照被完整加载两次。

### 4.4 `GET /bff/session`、`GET /bff/context-tenant` — 下游未验证（当轮快照）

本轮两个接口都在 BFF 认证过滤器处被拒绝（HTTP 401，`hasSession=false`，无 SQL）。按代码，它们各自会通过 BFF 内部客户端回环调用一个管理面接口：

| BFF 接口 | 下游管理面接口 | 下游表读取（按代码） |
| --- | --- | --- |
| `/bff/session` | `GET /admin/personal/info` | `sys_users`（走 `getByIdCache`）+ 受保护字段读投影 |
| `/bff/context-tenant` | `GET /admin/tenant/getByTenantId` | `tenant_info`（无缓存） |

即 `/bff/context-tenant` 是 `tenant_info` 同一行的第 4–5 次读取。该结论**只有代码依据，没有本轮日志证据**（见 §6）。

> **后续进展（2026-09-21）**：BFF 下游链路已在 §11.3 实测（两条链各 1 条 SQL，无同表重复）；`tenant_info`/`tenant_login_policy` 的跨接口重复由 C1 处理（§12）。

---

## 5. 重复点定位（根因）

### 5.1 单请求内：客户端快照被加载两次

| 步骤 | 调用点 | 说明 |
| --- | --- | --- |
| 第 1 轮 | `AuthorizationInteractionServiceImpl#trustedClient`（`authorization-server/…/interaction/application/service/AuthorizationInteractionServiceImpl.java:456`） | 宿主侧为校验租户归属，先取一次快照 |
| 第 2 轮 | `ApolloPasswordAuthenticationMethodHandler#authenticate`（`authorization-server/…/iam/authentication/infrastructure/handler/ApolloPasswordAuthenticationMethodHandler.java:55`） | SparkIAM 的密码处理器只拿到 `clientId`，又调一次同一个扩展接口 |
| 展开 | `ApolloRegisteredClientRepository#findByClientId` → `DatabaseRegisteredClientSnapshotQueryAdapter#findByApplicationId`（`authorization-server/…/administration/application/infrastructure/adapter/DatabaseRegisteredClientSnapshotQueryAdapter.java:61`） | 每次调用固定产生 4 条查询（client / policy / secret / scope） |

`ApolloRegisteredClientRepository` 的类注释明确写着"不引入缓存，每次协议查询取新快照，请求级复用以 authorize context resolver 为准"，所以框架侧每一次回调都是真实打库；而 `resume` 路径上没有人把第 1 轮的快照复用给第 2 轮。

同一模式在 `GET /oauth/authorize`（对照 tid `62bd93a6…`/`6d129379…`/`350de416…`）也成立：框架先解析客户端，宿主扩展 `TenantInteractionPageUrlResolver#resolve`（`authorization-server/…/iam/interaction/infrastructure/TenantInteractionPageUrlResolver.java:79`）再解析一次。

### 5.2 跨接口：租户维表无缓存，被链路上每个接口各读一次

| 表 | 读取点 | 缓存 |
| --- | --- | --- |
| `sys_application` | `ApplicationRepositoryImpl#getByAppId` | 有（`CacheService`，`:39`；本环境跨重启仍命中，实现为 Redis/Caffeine 二者之一） |
| `sys_application_mfa` | `ApplicationMfaRepositoryImpl#getMfaByAppIdAndScene` | 有（`CacheService`，`:40`） |
| `tenant_info` | `TenantInfoRepositoryImpl#getByTenantId`（`:24`） | **无** |
| `tenant_login_policy` | `TenantLoginPolicyRepositoryImpl#findActiveByTenantId`（`:29`） | **无** |
| `sys_application_client` / `_policy` / `_secret` / `_scope` | `ApplicationClientRepositoryImpl` 及各 Mapper | **无** |
| `tenant_auth_page_profile`、`sys_oauth_scope`、`sys_application_security_policy` | 本次各只出现 1 次 | 未确认（未做二次请求对比） |

因此登录页一次完整往返里，同一个 `tenant_id` 的 `tenant_info` 行会被 `/oauth/interactions/{id}`、`/{tenant}/auth/login/policy`、`/oauth/interactions/resume`（以及注册页策略接口、`/bff/context-tenant`）分别读取。

### 5.3 同源重复：交互快照读两次（非表）

`InteractionContextRunner#resolveContext` 先 `interactionStore.findById`（`authorization-server/…/interaction/application/service/InteractionContextRunner.java:87`），随后 `AuthorizationInteractionServiceImpl#getInteraction/resume` 内部的 `findActive()` 又读同一快照（同文件 `:914`）。该存储是 Redis 交互存储（`RedisAuthorizationInteractionStore`），不产生 SQL，但属于同一份状态被读两次。

---

## 6. 未验证项与前置条件

> **后续进展（2026-09-21）**：表中"下游 SQL"已在 §11.3 验证；"resume 成功路径"已在 §11.2、§14、§16 验证；"缓存状态对比"已由 §12（C1）、§13–§14（C3）、§15（X1）、§17–§18（端点与 X3/X4）覆盖。**仍未验证**：`sys_client_auth_attempt` 写入以外的副作用、多实例/集群下的缓存一致性。

| 未完成项 | 原因 | 补齐条件 |
| --- | --- | --- |
| `/bff/session`、`/bff/context-tenant` 的下游 SQL | 无 BFF 会话，请求在认证过滤器即 401 | 用受控本地账号完成一次浏览器登录，拿到 `APOLLO_USER_WEB_BFF_*` 会话与 Bearer，再复跑 |
| `resume` 成功路径（口令正确 → Flow 恢复 → 授权码） | 本轮使用不存在的用户名，仅到凭据校验即返回 | 受控本地账号；不得把口令写入文档或日志 |
| `sys_client_auth_attempt` 写入以外的副作用 | 未做 | —— |
| `tenant_auth_page_profile`、`sys_oauth_scope`、`sys_application_security_policy` 的缓存状态 | 需同一参数连续两次请求对比 | 复跑脚本连续执行两次并比对 |
| 多实例/集群下的缓存一致性 | 单实例本地环境 | 需独立环境与 Redis 多节点验证 |

前置条件（与 `docs/migration/09-spark-iam-local-debugging-and-data-refresh.md` 一致）：`8701` 应用、Nacos `8848`、MySQL `3306`、Redis `6379` 可达；`client_id=master` 已登记且 `redirect_uri` 为 `http://localhost:3000/api/bff/callback`。

---

## 7. 附带发现（同一轮演练观测）

### 7.1 交互协议错误被渲染成 HTTP 500

`not_found`、`invalid_interaction`、`invalid_credentials` 都不在 SparkIAM 标准错误目录里（`spark-iam/iam-core/…/response/DefaultProtocolErrorCatalog.java:95`：未命中即回退 `server_error`），于是：

| 场景 | tid | 观测事件 | 实际响应 |
| --- | --- | --- | --- |
| 交互不存在 | `5d344a25…` | `errorCode=not_found` | `500 {"error":"server_error"}` |
| `method` 书写错误 | `3de889b8…`、`44a7cd3b…` | `errorCode=invalid_interaction` | `500 {"error":"server_error"}` |
| 口令错误 | `1e1220ae…` | `errorCode=invalid_credentials` | `500 {"error":"server_error"}` |

前端无法区分"交互过期/参数错误"与"服务端故障"，会落到不可恢复的错误页分支。

### 7.2 命令 `method` 的取值与策略下发不一致

`/{tenant}/auth/login/policy` 下发 `enabledLoginMethods: ["password","passkey"]`（小写 wire value），而 `resume` 的 `command.method` 只接受枚举常量 `PASSWORD`/`PASSKEY`（`spark-iam/iam-authentication/…/authentication/AuthenticationMethod.java:35`）。用小写提交会直接被判为 `invalid_interaction`。前端必须做一次大小写映射，建议在文档中固化该契约。

### 7.3 演练副作用

`1e1220ae…` 那次 `resume` 写入了 1 行 `sys_client_auth_attempt`（`master` 租户、`master` 应用、用户名 `rehearsal-user` 的失败记录，`identifier` 为哈希）。除此之外本轮全部为读操作，未改任何代码、配置或表结构。

---

## 8. 建议（2026-09-20 当轮快照；后续已全部落地）

> 下表是首轮审计时的建议快照，保留用于对照。落地位置：P1 客户端快照请求内复用 → 框架执行域（§10）；P1 租户维表缓存 → C1（§12）；P2 交互快照合并 → 宿主单读 + 框架 F2（§16）；P2 错误目录 → D1（已修，§7.1）；P3 `method` 大小写 → D2（已修，§7.2）。

| 优先级 | 建议 | 预期收益 |
| --- | --- | --- |
| P1 | `resume` 把已解析的 `RegisteredClient` 随 `AuthenticationRequest` 传入密码处理器，或在请求作用域内缓存 `findByClientId` | 每请求少 4 条 SQL（客户端快照轮次减半） |
| P1 | 给 `tenant_info`、`tenant_login_policy` 加与 `sys_application` 一致的缓存/失效策略，或让 `/oauth/interactions/{id}` 的下发结果被登录页其他接口复用 | 登录页链路少 2–4 次同表查询 |
| P2 | 交互请求内合并两次交互快照读取（`InteractionContextRunner` 把 context 交给应用服务） | 少 1 次 Redis 往返，语义更清晰 |
| P2 | 补齐协议错误目录中的 `not_found` / `invalid_interaction` / `invalid_credentials` | 恢复 4xx 语义，前端可分支处理 |
| P3 | 统一 `method` 契约（下发即大写，或服务端兼容小写） | 消除一类必失败的客户端实现 |

---

## 9. 附件与复跑

- 原始片段：[artifacts/interaction-duplicate-read-audit-20260920.log.txt](artifacts/interaction-duplicate-read-audit-20260920.log.txt)（按 tid 分段，含 SQL 与控制台日志，`csrfToken` 已脱敏）
- 复跑脚本：`scripts/interaction-duplicate-read-audit.sh`

```bash
# 默认：等待 180s 落盘，输出到 /tmp/interaction-duplicate-read-audit-<时间戳>.log.txt
scripts/interaction-duplicate-read-audit.sh

# 指定等待时间与输出文件
AUDIT_WAIT_SECONDS=240 AUDIT_OUT=/tmp/audit.log scripts/interaction-duplicate-read-audit.sh

# 需要覆盖 resume 段时才执行（会写 sys_client_auth_attempt 失败记录）
AUDIT_INCLUDE_RESUME=yes AUDIT_USERNAME=<受控测试账号> scripts/interaction-duplicate-read-audit.sh
```

脚本行为：

| 项 | 说明 |
| --- | --- |
| 默认动作 | 只跑 `authorize` + `interactions` + `login/policy` + 两个 `/bff/*`（只读）；`resume` 默认 `SKIP` |
| `resume` 开关 | `AUDIT_INCLUDE_RESUME=yes`，使用错误口令，会写 `sys_client_auth_attempt` 一条失败记录，生产库禁用 |
| 目标地址守卫 | 只允许 `http://127.0.0.1*` / `http://localhost*` |
| 输出 | 按 tid 分段写出原始片段，`csrfToken` 替换、`interactionId` 截断 |
| 典型预期 | `interactions` 200、`login/policy` 200、`bff/session` 与 `bff/context-tenant` 401（未登录） |

> 本次已用 `AUDIT_WAIT_SECONDS=8` 做过一轮脚本自检：3 个 tid 落盘、HTTP `200/200/401/401`、`resume` 跳过，符合预期；正式复跑请用默认 180s 以上等待时间。

---

## 10. 协议端点同表读取统计（2026-09-21，修复后实测）

修复上线后按 `AuthorizationServerEndpointSettings` 声明范围逐个端点复核，验证"每请求客户端快照只读一份"，并补测此前未覆盖的端点。

### 10.1 口径

| 项 | 内容 |
| --- | --- |
| 环境 | 本地 `authorization-server`（local profile，8701，修复后代码：框架构件 2026-09-20 17:39 安装 + 宿主源码编译） |
| 工具 | `scripts/protocol-endpoint-table-read-stats.sh`（按 tid 归并，输出「端点 × 表 × 次数」并标注同表重复） |
| 请求方式 | 确定性只读探测；`token`/`introspect`/`revoke` 用错误 `client_secret` 触发客户端认证失败路径 |
| 等待 | 请求结束后等待 240s 让异步日志落盘（实测 1–3 分钟批量刷出） |
| 副作用 | `sys_client_auth_attempt` 失败记录：`token`、`introspect` 各 1 行（客户端被锁定后 `revoke` 走短路分支不再记录） |

### 10.2 统计结果

| 端点 | HTTP | SQL | 每张表次数 | 同表重复 |
| --- | --- | --- | --- | --- |
| `GET /oauth/authorize` | 302 | 6 | `sys_application_client×1`、`_policy×1`、`_secret×1`、`_scope×1`、`tenant_info×1`、`tenant_login_policy×1` | 无 |
| `GET /oauth/authorize/auto` | 302 | 4 | 客户端快照 4 张表各 ×1 | 无 |
| `POST /oauth/token` | 401 | 7 | 客户端快照 ×1、`sys_application_security_policy×2`、`sys_client_auth_attempt×1` | ⚠ `sys_application_security_policy×2` |
| `POST /oauth/introspect` | 401 | 7 | 同 `token` | ⚠ `sys_application_security_policy×2` |
| `POST /oauth/revoke` | 401 | 5 | 客户端快照 ×1、`sys_application_security_policy×1`（客户端已锁定 → 短路，不记录尝试） | 无 |
| `GET /oauth/userinfo`（无 Bearer） | 401 | 0 | — | 无 |
| `GET /oauth/logout` | 400 | 4（另一次探测为 1） | 客户端快照 4 张表各 ×1（提前返回的分支只读到 client） | 无 |
| `GET /oauth/check_session` | 404 | 0 | — | 无 |
| `GET /oauth/registration` | 404 | 0 | — | 无 |
| `GET /oauth/error` | 404 | 0 | — | 无 |
| `GET /.well-known/openid-configuration` | 200 | 0 | — | 无 |
| `GET /.well-known/jwks.json` | 200 | 0 | — | 无 |
| `GET /oauth/interactions/{id}`（对照，交互层绑定） | 200 | 3 | `tenant_info×1`、`tenant_login_policy×1`、`sys_oauth_scope×1` | 无 |

### 10.3 结论

1. **修复生效（live 验证）**：`/oauth/authorize` 的客户端快照由修复前「4 张表 × 2 次 = 8 条」降为「4 张表 × 1 次 = 4 条」，单请求 SQL 从 11 条降到 6 条；`authorize/auto`、`token`、`introspect`、`revoke`、`logout` 同样只读一份快照。执行域装饰器在真实流量上按预期命中。
2. **新发现（本次统计才暴露，已修）**：`/oauth/token`、`/oauth/introspect` 的客户端认证尝试上，`sys_application_security_policy` 被**同参数读 2 次**。成因：宿主侧 `ClientAuthenticationSecurityGuard` 的 `allows()`（前置锁定检查）与 `recordFailure()`（取阈值跑 Lua 计数）各自加载策略，仓库实现无缓存。**2026-09-21 已修**：策略改为判定阶段解析一次、随 `ClientAuthDecision` 传递给 `recordFailure()`/`reset()` 复用；成功路径的 `reset()` 同样复用（此前成功路径也是 2 次）。新增计数守卫测试并以探针验证可失败。复测需在应用重启后重跑本脚本，期望 `token`/`introspect` 的 `sys_application_security_policy` 变为 ×1。
   **复测结果（2026-09-21 09:4x，重启后）**：`GET /oauth/authorize` 6 条、`authorize/auto` 4 条、`POST /oauth/token` **6 条**（快照 4 + `sys_application_security_policy×1` + `sys_client_auth_attempt×1`）、`introspect` 6 条（同）、`revoke` **6 条**（同，说明客户端未处于锁定态、`recordFailure(decision)` 复用生效，而非短路）、`logout` 4 条；脚本输出 **"未发现同表重复读取"**。tid：`d739e9fa…`（token）、`403d8b03…`（introspect）、`210c7f1e…`（revoke）。
3. **口径提示**：`settings` 声明范围 ⊋ 实际注册路由。`check_session`、`registration`、`error` 出现在安全链与端点设置清单里，但框架 `AuthorizationServerMvcEndpointRegistrar` 当前只注册 `token`、`jwks`、`discovery`、`userInfo`、`introspect`、`revoke`、`authorize`、`logout`，因此这三个路径 404、零读取；若宿主后续补上路由（如 SSO 的 `check_session`），客户端快照复用已由执行域统一覆盖，无需另行处理。
4. **未归属 tid**：统计窗口外出现 `/oauth/interactions/...` 的请求（人工操作）与一条 `?` 记录，均非脚本发起；其中人工 `/oauth/interactions/resume` 轨迹也显示客户端快照 4 张表各 ×1，与修复后预期一致。

```bash
# 复跑本统计（会写 sys_client_auth_attempt 失败记录，生产禁用）
scripts/protocol-endpoint-table-read-stats.sh
```

---

## 11. V1/V2 实测：浏览器 Passkey 登录全链路（2026-09-21）

### 11.1 口径

| 项 | 内容 |
| --- | --- |
| 触发方式 | Chrome 打开 `http://localhost:3000/login` → 重新登录 → 登录页点「Passkey 登录」（Apple Passwords 内的 `admin` 通行密钥），人工完成 Touch ID |
| 交互 | `interaction_id=AfJa6gnbptd9WXf21F7vAEDV87zwQpUDUEDDPf3-8LE`（新交互；旧交互已过期曾导致 `/403?auth_error=authorization_failed`） |
| 证据 | 后端日志按 tid 归并，窗口起点 161169 bytes |

### 11.2 登录链路逐 tid（V2：成功路径）

| tid | 环节 | SQL | 表次数 | 同表重复 |
| --- | --- | --- | --- | --- |
| `db5e419c` | BFF callback → `/oauth/authorize` | 6 | 客户端快照 4 张表各 ×1、`tenant_info×1`、`tenant_login_policy×1` | 无 |
| `9f6f36d7` | `/{tenant}/auth/login/policy` | 3 | `tenant_info×1`、`tenant_login_policy×1`、`tenant_auth_page_profile×1` | 无 |
| `a94a788f` | `GET /oauth/interactions/{id}` | 3 | `tenant_info×1`、`tenant_login_policy×1`、`sys_oauth_scope×1` | 无 |
| `e18a6c45` | `POST /oauth/interactions/resume`（authentication.begin） | 6 | `tenant_info×1`、`tenant_login_policy×1`、客户端快照 4 张表各 ×1 | 无 |
| `66cb4985` | `POST /oauth/interactions/resume`（Passkey 断言完成 → Flow 恢复） | **24** | 见 §11.4 | ⚠ 3 类 |
| `e8f51b66` | `POST /oauth/token`（BFF 换令牌） | 9 | 快照 ×1、**`sys_application_security_policy×2`**、`sys_client_auth_attempt×1`、`sys_application_token_policy×1`、`sys_scope_claim_mapper×1` | ⚠ C2（**已修并复测**，见 §10.3、§17） |

**V2 结论**：A3 的推断得到实测确认——成功路径的客户端快照同样**每环节各 1 次**（`db5e419c`/`e18a6c45`/`66cb4985` 均为 ×1），执行域在 Flow 恢复链路上按预期命中；`resume` 内不再出现快照 4 张表 ×2。当时仍存在 C1（同一登录往返 `tenant_info`/`tenant_login_policy` 各 3 次）——**后续已修并复测**，见 §12。

### 11.3 V1：BFF 下游链路

| tid | 环节 | SQL | 表 | 说明 |
| --- | --- | --- | --- | --- |
| `bc4988e0` | `/bff/session` → `/admin/personal/info` | 1 | `sys_protected_field_value×1` | 用户行走 `getByIdCache` 命中缓存，**零 `sys_users` 读**；受保护字段读投影 1 次 |
| `cdaac779` | `/bff/context-tenant` → `/admin/tenant/getByTenantId` | 1 | `tenant_info×1` | 与 §10 预期一致 |

**V1 结论**：两个 BFF 接口的下游各只读一次目标表，无同表重复；`tenant_info` 的读取次数属于 C1 的跨接口重复范畴（本次登录往返里共 3 次）。

### 11.4 新发现 C3：`resume` 成功路径存在 3 类"同 SQL + 同参数"重复

对 `66cb4985` 按「表 + SQL + 参数」精确归并：24 条 SQL 归约为 **17 组**，其中 3 类是同 SQL 同参数的真重复：

| 表 | SQL（截断） | 参数 | 次数 | 归属线索 |
| --- | --- | --- | --- | --- |
| `sys_application_client_scope` | `SELECT cs.* ... INNER JOIN sys_oauth_scope s ... WHERE cs.app_id = ?` | `master` | **3** | 客户端快照 1 次 + Flow 内 scope 解析 2 次（宿主 `ApplicationClientScopeRepository`，无缓存） |
| `sys_platform_flow_execution` / `sys_platform_flow_edge` / `sys_platform_flow_group` | `... WHERE flow_definition_id = ?` | `101` | **各 2** | Flow 图解析对同一 `flow_definition_id` 读两遍；经宿主 `PlatformFlow{Execution,Edge,Group}RepositoryImpl`（无缓存） |
| `sys_oauth_scope` | `SELECT scope_code ... WHERE (display_on_consent = ? AND status = ?)` 与 `WHERE (consent_required = ? AND status = ?)` | `false,true` / `true,true` | **各 2** | 同意判定相关 scope 目录查询重复（宿主 `OauthScopeRepository`） |

即一次成功 `resume` 里约有 7 条 SQL 属于可消除的重复（24 → 约 17）。与 C1/C2 不同的是：这三类都发生在**单次请求内部、跨组件复用**的形态上，最接近已修复的 A1/A2（框架执行域）：

1. 若判定为"框架在同一执行里多次调用宿主 SPI"（Flow 解析、同意判定），修法应与 A1/A2 一致：由框架提供执行域内的复用，或宿主在**自有仓储层**做单次执行内复用；
2. Flow 图属于版本化内容（`flow_key + version`），若改为缓存需按版本/内容摘要为键并在发布时失效，风险与 C1 同源；
3. 下一步需先做一轮调用点定位（`PlatformFlow*RepositoryImpl`、`ApplicationClientScopeRepository`、`OauthScopeRepository` 的调用方），再决定修法与归属。

> 后续进展：调用点定位见 §13.1，修复见 §13.2（C3-1/C3-3）与 §13.3（C3-2），修复后的线上复测见 §14。

---

## 12. C1 复测：租户维表投影复用（2026-09-21）

### 12.1 口径

| 项 | 内容 |
| --- | --- |
| 版本 | C1 已修（按行缓存 `tenant_info` + `tenant_login_policy`，投影只做内存装配） |
| 方法 | 两轮相同请求：WARMUP（首次读，缓存未命中）→ CACHED（再次读，应命中缓存）；按 tid 归并统计 |
| 端点 | `GET /oauth/authorize`、`GET /oauth/interactions/{id}`、`GET /master/auth/login/policy`、`GET /master/registration/policy` |
| 等待 | 请求结束后 210s 让异步日志落盘 |

### 12.2 结果

| 轮次 | 端点 | SQL | 表次数 | 对比修复前 |
| --- | --- | --- | --- | --- |
| WARMUP | `GET /{tenant}/auth/login/policy` | 3 | `tenant_info×1`、`tenant_login_policy×1`、`tenant_auth_page_profile×1` | 两行由"每接口各读 1 次"变为**整条链路合读 1 次** |
| WARMUP | `GET /oauth/authorize` | 4 | 客户端快照 4 表各 ×1 | 修复前 6（含 `tenant_info`+`tenant_login_policy`） |
| WARMUP | `GET /oauth/interactions/{id}` | 1 | `sys_oauth_scope×1` | 修复前 3（含两张租户表） |
| CACHED | `GET /{tenant}/auth/login/policy` | 1 | `tenant_auth_page_profile×1` | **租户两行 0 SQL** |
| CACHED | `GET /oauth/authorize` | 4 | 客户端快照 4 表各 ×1 | 同上（租户两行 0 SQL） |
| CACHED | `GET /oauth/interactions/{id}` | 1 | `sys_oauth_scope×1` | 同上 |
| CACHED | `GET /{tenant}/registration/policy` | 0 | — | 修复前 2（`tenant_info` + `tenant_login_policy`） |

无任何同表重复（`⚠` 为空）。tid 索引：`c8634cdc…`（WARMUP 登录页策略，缓存未命中，两行各 1 次）、`8e3cf421…`（CACHED 登录页策略，仅认证页配置）、`a30594f7…`/`0b46b707…`/`82ebeb9f…`/`1d2c4b31…`（授权请求，仅客户端快照）、`25dd2ad3…`（交互展示，仅 scope）。

### 12.3 结论

1. **一次登录往返里 `tenant_info` 与 `tenant_login_policy` 各只读 1 次**（缓存命中后为 0 次），原先 3–4 次的跨接口重复读取消除；对应端点 SQL 分别从 6→4、3→1、3→1、2→0。
2. 认证页配置（`tenant_auth_page_profile`）不在缓存范围内（本就只读 1 次），因此 CACHED 轮次仍可见 1 条该表 SQL。
3. 修复过程中曾把 final 复合对象放进缓存，导致所有登录端点 500；已改为按行缓存普通实体，并新增 `TenantAuthPolicyCachePayloadTest`（非 final 约束 + 真实 `RedisObjectSerializer` 往返）钉住该契约。详见统一修复方案 §3.3「实施事故与修正」。

---

## 13. C3 定位与修复（2026-09-21）

### 13.1 定位结论（均已核实到调用点）

| 现象 | 根因 | 归属 |
| --- | --- | --- |
| `sys_application_client_scope` 同参数 ×3 | 客户端快照读 1 次；宿主 `ApolloScopeConsentPolicy`（框架 `ScopeConsentPolicy` 的宿主实现）在**同一次 resume** 里被求值 2 次（授权路由 + Flow 的 `ConsentTask` 两条装配线都注入该 SPI），每次读一次该关联 | 框架多次调用宿主 SPI + 宿主仓储无缓存 |
| `sys_oauth_scope`（`consent_required` / `display_on_consent`）各 ×2 | 同一次求值里 `ApolloScopeConsentPolicy` 还会读全局 Scope 标志目录，两次求值即两组各 ×2 | 同上 |
| `sys_platform_flow_{execution,edge,group}`（`flow_definition_id=101`）各 ×2 | 宿主 `DatabaseVersionedFlowCatalog`（框架 `VersionedFlowLoader`/`FlowDefinitionLoader`）每次解析都读三张图行表；框架在一次 resume 里解析两次（授权路由判定 + Flow 执行/恢复） | 同上 |

### 13.2 已修（C3-1 / C3-3）

- `ApplicationClientScopeRepositoryImpl.listByAppIdForProtocol` 接入**此前闲置**的 `application_scope_app_id:{APP_ID}` 缓存键（`CacheKeyDefinition.APPLICATION_SCOPE_APP_ID` + `ApplicationScopeAppIdCacheKeyBuilder` 早已存在但无人使用），写路径 `replaceByAppId`/`removeByAppId` 立即失效；租户注销由既有 `evictKeysOwnedBy(APPLICATION_SCOPE_APP_ID, 本租户 appId)` 覆盖。
- `OauthScopeRepositoryImpl` 三个标志目录按标志缓存（新键 `oauth_scope_flag:{FLAG}`，全局无租户段），`save`/`update`/`removeById` 写后失效；返回防御性副本，避免调用方污染缓存内容。
- 新增测试：`ApplicationClientScopeRepositoryImplTest` 4 用例、`OauthScopeRepositoryImplTest` 3 用例（含"只打库一次""写后失效""防御性副本"）。

### 13.3 已修（C3-2，Flow 图）

`DatabaseVersionedFlowCatalog` 的 6 个原始图行读取（平台/租户 × execution/edge/group 行表）改为按 `(source, definitionId, lockVersion)` 缓存（键 `apollo_authorization:flow_graph_rows:{SOURCE}:{DEFINITION_ID}:{LOCK_VERSION}`，TTL 60s 兜底）。

失效面确认：`FlowDraftNodeCommands.insert/remove/updateCondition` 都经 `Scope.persist(...)` → `saveDraftGraph(...)`，与草稿图保存、发布一致地让定义行 `lockVersion + 1`（`PlatformFlowAdministrationService:524/616`、`TenantFlowAdministrationService:501/591`）→ 任何图内容变化都会换键，无陈旧窗口。

测试：`DatabaseVersionedFlowCatalogTest` 新增 2 条守卫（同 `lockVersion` 两次解析只读一次图行；`lockVersion` 递增后必须重读）+ `FlowGraphCachePayloadTest`（实体非 final 约束 + `ArrayList<实体>` 真实序列化往返）。

---

## 14. C3 复测：`resume` 成功路径归并（2026-09-21）

### 14.1 口径

| 项 | 内容 |
| --- | --- |
| 运行版本 | 宿主 `2bc3ac0b4`（C3-1/C3-3/C3-2 全在版本内）、框架 `9f113db`；`local` profile，pid `55623` |
| 方法 | 浏览器强制执行一次完整 Passkey 登录（`/bff/login?prompt=login&return_path=/`），取日志偏移基线 `baseline=1102552`（11:05:49）之后的记录 |
| 落盘等待 | 请求全部结束后等待异步批量落盘，再按 tid 归并 |
| 重复判定 | 按「表 + 完整 SQL + 参数」三元组归并；**只有三元组完全相同**才计为重复（参数级配对，不是文本级） |

### 14.2 修前 / 修后对比（`POST /oauth/interactions/resume` 成功路径）

修前取 C3 定位轮次 tid `66cb4985…`（09:27:26，24 条 SQL / 17 组）；修后取热缓存轮次 tid `21fede7b…`（11:11:59，11 条 SQL / 11 组）。

| 表 | SQL 形态 | 修前 | 修后 | 说明 |
| --- | --- | --- | --- | --- |
| `sys_application_client` | `SELECT * ... WHERE is_delete = 0 AND app_id = ?` | 1 | 1 | 客户端快照 |
| `sys_application_client_policy` | `getByAppIdForProtocol` | 1 | 1 | 客户端快照 |
| `sys_application_client_secret` | `listUsableByAppIdForProtocol` | 1 | 1 | 客户端快照；`expires_at > now` 参数每请求不同 |
| `sys_application_client_scope` | `... INNER JOIN sys_oauth_scope ... WHERE cs.app_id = ?` | **3** | **0** | C3-1：接入 `application_scope_app_id:{APP_ID}` 缓存后命中 |
| `sys_oauth_scope`（`display_on_consent = false` 目录） | `SELECT scope_code ...` | **2** | **0** | C3-3：标志目录缓存后命中 |
| `sys_oauth_scope`（`consent_required = true` 目录） | `SELECT scope_code ...` | **2** | **0** | 同上 |
| `sys_platform_flow_execution` | `... WHERE flow_definition_id = ?` | **2** | **1** | C3-2：图行按 `(source, definitionId, lockVersion)` 复用 |
| `sys_platform_flow_edge` | 同上 | **2** | **1** | 同上 |
| `sys_platform_flow_group` | 同上 | **2** | **1** | 同上 |
| `sys_platform_flow_definition` | `WHERE flow_type = ? AND status = ?` | 1 | 1 | 定义行（命中缓存则 0） |
| `sys_application_client_flow_binding` | `WHERE client_id = ? AND flow_type = ?` | 1 | 1 | 绑定行 |
| `tenant_flow_selection` | `WHERE tenant_id = ? AND flow_type = ?` | 1 | 1 | 租户幅面选择 |
| `sys_protected_field_value` | `WHERE tenant_id = ? AND owner_type = ? AND owner_id IN (?)` | 1 | 1 | 保护字段 |
| `sys_platform_flow_resolution_audit` | `INSERT` | 1 | 1 | 解析审计（写） |
| `tenant_info` / `tenant_login_policy` | — | 1 / 1 | **0 / 0** | C1 投影缓存（前一批修复） |
| `tenant_sso_policy` | `SELECT * ... WHERE tenant_id = ?` | 1 | 0 | 本次由上游 `authorize` 请求（tid `ec96d1e8…`）读取，本请求不再读 |
| **合计** | — | **24 条 / 17 组** | **11 条 / 11 组** | 归并后无任何同 SQL 同参数重复 |

### 14.3 冷缓存 / 热缓存两轮对照

| 轮次 | tid | SQL | `sys_application_client_scope` | `sys_oauth_scope` 两目录 |
| --- | --- | --- | --- | --- |
| 冷（首次读入缓存） | `2ea95a4c…`（11:05:48） | 13 | 0（已命中） | 各 1 次（首读即写缓存） |
| 热（缓存命中） | `21fede7b…`（11:11:59） | 11 | 0 | **0** |

两轮之间相差的两条 SQL 正是两个 `sys_oauth_scope` 标志目录查询：C3-3 缓存在冷轮各读 1 次后即命中，热轮降为 0；C3-1 在冷轮就已命中（同一次登录更早的 `authorize` 已读入）。

### 14.4 同轮其他 tid（全链路）

| tid | 端点 | SQL | 表读取 |
| --- | --- | --- | --- |
| `ec96d1e8…` | 授权请求链 | 1 | `tenant_sso_policy×1` |
| `c8657934…` | 授权请求链 | 3 | 客户端快照三表各 ×1 |
| `25492b8b…` | 认证页 | 1 | `tenant_auth_page_profile×1` |
| `eaf1566d…` | `GET /oauth/interactions/{id}` | 1 | `sys_oauth_scope×1` |
| `cc7c3bf4…` / `1cc32d43…` | `POST /oauth/interactions/resume`（前两次） | 3 / 3 | 客户端快照三表各 ×1 |
| `21fede7b…` | `POST /oauth/interactions/resume`（成功） | 11 | 见 §14.2 |
| `dd2c9f3f…` | `POST /oauth/token` | 7 | 客户端快照三表 + `sys_application_token_policy` + `sys_scope_claim_mapper` + `sys_application_security_policy×1`（C2 回归仍成立）+ INSERT |
| `7636a773…` | `/admin/personal/info`（BFF 下游） | 1 | `sys_protected_field_value×1` |
| `62a56ba8…` | `/admin/tenant/getByTenantId`（BFF 下游） | 1 | `tenant_info×1` |

无一个 tid 出现同 SQL 同参数重复；V1（BFF 下游）结论在重启后复现。

### 14.5 未消除的跨请求读取（刻意边界）

同一次登录里 `resume` 被调用 3 次（`cc7c3bf4…`、`1cc32d43…`、`21fede7b…`），每次各自解析一遍客户端快照（3 张表各 1 次）→ 整条登录链路共 3 次。

这是 A1/A2 的既定边界：执行域（`RegisteredClientExecutionScope`）按**单次请求**隔离。跨请求部分已在 X1 处理（见 §15）：只复用客户端行与策略行、密钥行始终实时读取、所有应用内写路径写后立即失效、TTL 默认 60s 仅兜带外变更。

### 14.6 重复判定口径复核（修正一处文本级误判）

对同一轮 `/admin/workspace/*` 统计接口做参数级配对复核：

| tid | 端点 | 现象 | 判定 |
| --- | --- | --- | --- |
| `3bd89b24…`、`bb04f8e6…` | `/admin/workspace/security` | `sys_login_log` 有 4 条 `COUNT(*)`，其中两条 SQL 文本相同 | **不是重复**：参数分别是 `[2026-09-01, 2026-09-21]`（本月登录总数）与 `[2026-09-21, 2026-09-22]`（今日登录总数），对应 `getSecurityStats()` 的 `monthLoginCount` 与 `todayLoginCount`；另两条带 `status = true/false` |
| `89676ba9…` | `/admin/workspace/work-order` | 4 条 `sys_work_order COUNT(*)` 文本同形 | **不是重复**：`order_status` 分别为 无 / `0` / `1` / `2`（总数 + 三种状态） |

结论：统计卡片类接口不含同表同参数重复读取。同时说明**文本级归并会产生误判**，审计与脚本一律以「表 + SQL + 参数」为准。

### 14.7 结论

1. C3 三类"同 SQL + 同参数"重复已全部消除：`resume` 成功路径 **24 条 / 17 组 → 11 条 / 11 组**，归并后无重复。
2. C3-1、C3-3 在缓存命中时为 **0 SQL**（冷轮各 1 次首读）；C3-2 图行由每请求 2 次降为 **1 次**（图内容变更换键，见 §13.3）。
3. C2、C1、V1 在重启后的同一轮登录里均复现原结论；`/oauth/token`、BFF 下游链路无重复。
4. 复跑方式：`scripts/interaction-duplicate-read-audit.sh`（内含落盘等待，按 tid 归并）。
5. 限制：本轮为本地单实例 + 单节点 Redis，未覆盖多实例缓存一致性、集群 Redis 时钟/序列化差异与生产流量。

---

## 15. X1 复测：跨请求客户端快照复用（2026-09-21）

### 15.1 口径与预期

| 项 | 内容 |
| --- | --- |
| 修复内容 | 宿主 `ClientProtocolSnapshotCache`：只复用 `sys_application_client` 行与 `sys_application_client_policy` 行，TTL 默认 60s（`apollo.oauth.client-protocol-cache.ttl-seconds`，`<=0` 关闭）；`sys_application_client_secret` **始终实时读取** |
| 证据来源 | 一次完整 Passkey 登录（`authorize` → 交互展示 → 至多 3 次 `resume` → `token`）后按 tid 归并，逐条配对 `Preparing` + `Parameters` |
| 预期（冷缓存） | 首个请求：`sys_application_client×1`、`sys_application_client_policy×1`、`sys_application_client_secret×1` |
| 预期（TTL 内命中） | 后续请求：客户端行与策略行 **各 0 SQL**，密钥行 **仍 ×1**（密钥不缓存） |
| 预期（整体） | 一次登录的这 5 个请求由 15 条客户端相关 SQL 收敛为「3（首读）+ 1×N（密钥）」，且不影响 C1/C2/C3 结论 |

### 15.2 结果

运行版本：框架 `38c55bf` + 宿主 `f7721352d`，重启后 pid `60807`（13:38:05）。三次 `GET /oauth/authorize`（每次间隔跨/不跨 TTL）+ 一次 `POST /oauth/token`，按 tid 逐条配对 `Preparing` + `Parameters`：

| 轮次 | tid | 时刻 | `sys_application_client` | `sys_application_client_policy` | `sys_application_client_secret` | 合计 |
| --- | --- | --- | --- | --- | --- | --- |
| 冷（首读入缓存） | `f7eb3a5b…` | 13:40:34 | **1** | 1（`Total: 0`，本环境无该行） | 1 | 3 |
| 热（TTL 内，authorize） | `0080fd09…` | 13:40:38 | **0**（命中） | 1（缺行，按设计不做负缓存） | 1 | 2 |
| 热（TTL 内，token） | `6f546ec2…` | 13:40:38 | **0**（命中） | 1（缺行） | 1 | 2 + `sys_application_security_policy×1`（C2 无回归）+ 失败审计 INSERT |
| TTL 过期后 | `67009829…` | 13:43:23（+169s） | **1**（重新读取） | 1（缺行） | 1 | 3 |

结论（均已按参数级配对核实）：

1. **客户端行跨请求复用生效**：TTL 内两个相邻请求对 `sys_application_client` 都是 **0 SQL**；超过 60s 后自动重新读取，TTL 上界行为正确。
2. **密钥行始终实时读取**：四次请求中 `sys_application_client_secret` 均为 ×1，密钥轮换/停用/到期不存在任何缓存延迟窗口。
3. **策略行本环境无法复用**：本地 `master` 客户端没有 `sys_application_client_policy` 行（`Total: 0`）。按设计**未命中不写空值**，因此每次仍读 1 次；该行存在时同样会命中缓存（单测 `ApplicationClientPolicyRepositoryImplTest` 覆盖）。
4. 本环境可复用的两张表中实际命中 1 张（客户端行），单次请求由 3 条 SQL 降为 2 条；策略行存在时预期降为 **1 条**（仅密钥）。
5. C2 回归：`/oauth/token` 仍为 `sys_application_security_policy×1`，与本轮修复无关的链路未受影响。

### 15.2.1 真实登录全链路（浏览器 Passkey，13:47:14–13:47:19）

冷读发生在 13:46:30（tid `86c2ec2e…`：客户端行 ×1 + 策略行 ×1（缺行）+ 密钥行 ×1），此后 60s 内的整条登录链路全部命中客户端行缓存：

| tid | 端点 | SQL | 客户端相关读取 |
| --- | --- | --- | --- |
| `bc6e48ca…` | 登录页配置 | 1 | `tenant_auth_page_profile×1`（不需要客户端快照） |
| `ea952353…` | `GET /oauth/interactions/{id}` | 1 | `sys_oauth_scope×1` |
| `ca824641…` | `POST /oauth/interactions/resume` #1 | 2 | 策略行 ×1（缺行）+ 密钥行 ×1 |
| `4223b9d7…` | `POST /oauth/interactions/resume` #2 | 2 | 同上 |
| `968c6877…` | `POST /oauth/interactions/resume` #3（成功） | 11 | 策略行（缺行）×1 + 密钥行 ×1 + `sys_protected_field_value` + `sys_application_client_flow_binding` + `tenant_flow_selection` + `sys_platform_flow_definition` + `flow_execution` + `flow_edge` + `flow_group` + 解析审计 INSERT（各 ×1）+ `tenant_sso_policy`（缺行）×1 |
| `799fc1c4…` | `POST /oauth/token` | 6 | 策略行（缺行）+ 密钥行 + `sys_application_security_policy×1` + 失败审计 INSERT + `sys_application_token_policy`（缺行）+ `sys_scope_claim_mapper`（空） |

1. **`sys_application_client` 在这 6 个请求里 0 次打库**（修复前为 6 次）：跨请求复用按预期收敛。
2. 客户端快照相关 SQL 由修复前 18 条（3×6）降为 6 条，且 6 条全部是**必须实时的密钥行/缺行重读**。
3. 成功 `resume`（`968c6877…`）仍为 11 条、11 组，无同 SQL 同参数重复 → C3 结论未回归。

---

## 16. F2 线上冒烟（2026-09-21）

| 场景 | 操作 | 结果 |
| --- | --- | --- |
| 正常登录 | 浏览器 Passkey 完成 `resume` ×3 → `token`（宿主 `f7721352d` + 框架 `38c55bf`） | 登录成功，无 500、无协议错误 → F2 的"一次原子领取"未破坏主链路 |
| CSRF 失败 | 对有效交互提交错误 `csrfToken` | `400`；随后 `GET /oauth/interactions/{id}` 仍 `200` → **回填语义生效**，攻击/误提交不会消费合法交互 |
| 无主体 resume（curl） | 有效 CSRF 但无浏览器会话主体 | `400 invalid_interaction`，且交互仍可读（`200`）。归属：宿主既有行为——`AuthorizationInteractionServiceImpl.resume` 在 `step=LOGIN` 且 `subject` 为空时抛 `AuthorizationInteractionException.invalidRequest()`（错误码映射为 `invalid_interaction`），发生**在**框架领取之前，与 F2 无关 |

限制：交互存储是 Redis，日志中无 store 级读写记录，因此"每请求只领取一次"以单测 `AuthorizationInteractionOrchestratorSingleReadTest`（含并发与探针）为准；线上仅验证行为等价与失败回填。

---

## 17. F2 + X1 之后的协议端点全量回归（2026-09-21 13:5x）

复跑 `scripts/protocol-endpoint-table-read-stats.sh`（等待 240s 落盘），逐端点按 tid 归并：

| 端点 | HTTP | tid | SQL | 每张表次数 |
| --- | --- | --- | --- | --- |
| `GET /oauth/authorize`（冷） | 302 | `be1a3040…` | 3 | `sys_application_client×1`、`_policy×1`、`_secret×1` |
| `GET /oauth/authorize`（热，X1 命中） | 302 | `c53e3a2f…` | 2 | `_policy×1`、`_secret×1`（客户端行 **0**） |
| `GET /oauth/authorize/auto`（热） | 302 | `41309d8c…` | 2 | 同上 |
| `POST /oauth/token` | 401 | `5d4311d5…` | 4 | `_policy×1`、`_secret×1`、`sys_application_security_policy×1`、`sys_client_auth_attempt×1` |
| `POST /oauth/introspect` | 401 | `b8183bf9…` | 4 | 同 `token` |
| `POST /oauth/revoke` | 401 | `08cd95ea…` | 4 | 同 `token` |
| `GET /oauth/logout` | 400 | `fe35f663…` | 2 | `_policy×1`、`_secret×1` |
| `GET /oauth/userinfo`（无 Bearer） | 401 | `89e42121…` | 0 | — |
| `/.well-known/*`、`check_session`、`registration`、`error` | 200/404 | — | 0 | — |

**脚本结论：未发现同表重复读取。** 相对 §10.2 的修复后基线，`authorize` 由 6 条降为 2 条（热）、`token`/`introspect`/`revoke` 由 6 条降为 4 条——X1 对协议端点的收益已落地，F2 未引入新的同表重复。

同一窗口还暴露出两类**跨请求**重复（每个请求各读 1 次，非请求内重复），因而不算缺陷，但登记为后续候选：

| 表 | 同一秒内的独立请求数 | 说明 |
| --- | --- | --- |
| `tenant_sso_policy` | 6（13:56:02 六个 tid） | BFF/会话刷新链路每个请求各读一次租户 SSO 策略 |
| `sys_protected_field_value` | 4 | 个人信息类接口按用户读保护字段；跨请求缓存涉及个人数据访问控制，建议不做 |

---

## 18. X2/X3/X4：跨请求目录复用的三项修复（2026-09-21）

### 18.1 结论修正：`tenant_sso_policy` 不是"缺缓存"，而是**缓存击穿**

复查发现 `ApolloSsoSessionPolicyResolver` 早已有 30s LRU 缓存（`CACHE_TTL = 30s`，含 last-good + fail-closed 兜底，并有 `SsoPolicyCacheInvalidator` 失效入口）。14:56 观测到的"同一秒 6 次同参数查询"发生在 **TTL 到期瞬间**：6 个并发请求同时未命中，各自打库一次（经典 stampede），并把同一结果写 6 次。

| 项 | 处置 |
| --- | --- |
| X2 租户 SSO 策略缓存击穿 | 增加**按租户单飞**（`loadLocks` + 锁内二次读缓存）：同一租户并发未命中只允许一次打库，其余请求等待后复用结果；锁仅在加载期间存在，加载结束立即移除，不会随租户数无界增长。失效入口、TTL、last-good/fail-closed 语义完全不变 |
| 守卫 | `ApolloSsoSessionPolicyResolverTest#concurrentMissesShareASingleStoreRead`：6 线程并发解析 → 仓储只调用 1 次；探针：把单飞换成线程私有锁 → 断言失败（Wanted 1 time） |

### 18.2 X3：全局 Scope 目录跨请求复用

`GET /oauth/interactions/{id}`、最小 ACR 查询与 scope 校验都读 `sys_oauth_scope` 的同一份全局目录（`WHERE scope_code IN (...)`），每个请求各读一次。

- `OauthScopeRepositoryImpl.listByScopeCodes` 改为读取**整目录缓存**（新键 `authorization:oauth_scope_directory:all`，12h 兜底 TTL）后按编码过滤，返回防御性副本；
- Scope 写路径（`save`/`update`/`removeById`）同时失效三个标志目录 + 整目录；
- 守卫：`OauthScopeRepositoryImplTest#scopeDirectoryIsReadOnceForRepeatedLookups`（两次不同编码集合查询只打库一次）、`#scopeWriteEvictsDirectoryCache`（写后必须重读，探针验证）、`DirectoryCachePayloadTest#scopeDirectoryListRoundTripsThroughRedisObjectSerializer`（`ArrayList<OauthScope>` 真实序列化往返）。

### 18.3 X4：租户认证页品牌配置跨请求复用

登录页每次渲染都会读 `tenant_auth_page_profile`（含一次平台默认回退）。

- `TenantAuthPageProfileRepositoryImpl.findByTenantId` 按租户行缓存（键 `authorization:tenant_auth_page_profile:{tenantId}:detail`，12h 兜底 TTL，与 `tenant_info` 同款），未命中不写空值；
- 写路径（`save`/`update`/`removeById`）写后立即失效，失效失败抛出（与 C1/C3 同策略）；`TenantCacheEvictionService` 增加该前缀的租户注销清理；
- 守卫：`TenantAuthPageProfileRepositoryImplTest`（读一次、save/update/removeById 各失效、空租户短路）、`DirectoryCachePayloadTest#tenantAuthPageProfileRoundTripsThroughRedisObjectSerializer`；探针：移除 `update` 失效 → 断言失败。

### 18.4 框架侧配套：`isFlowInteraction` 支持已加载快照

`AuthorizationInteractionOrchestrator.isFlowInteraction(interactionId, csrf, subject)` 会再读一次交互存储；宿主若已读取快照（例如为了绑定安全上下文），现在可改用新增的 `isFlowInteraction(context, csrf, subject)` 重载，**0 次存储读**且不消费交互。守卫：`AuthorizationInteractionOrchestratorSingleReadTest#flowInteractionProbeCanReuseAlreadyLoadedSnapshot`。

### 18.5 复测

重启后（宿主 `2241efe50`/`14c256a54` + 框架 `7a66edb`，pid `3018`，14:37:29 启动）按 tid 实测：

| 项 | tid / 时刻 | 结果 | 判定 |
| --- | --- | --- | --- |
| X3 全局 Scope 目录 | `09ce3396…` 14:49:00 | `SELECT id, scope_code, … FROM sys_oauth_scope`（**整目录，无 WHERE**）×1 | 首次读入缓存 ✓ |
| X3 命中 | 同一次交互的第 2 个请求、以及 14:58/15:02/15:05 三轮共 12 次交互展示 | `sys_oauth_scope` **0 SQL** | 目录复用生效 ✓ |
| X4 认证页配置 | `97580987…` 14:51:52 | `tenant_auth_page_profile×1` | 首次读入缓存 ✓ |
| X4 命中 | 14:51:52 的第二次调用、以及后续 8 次 `/master/auth/login/policy` | `tenant_auth_page_profile` **0 SQL** | 行复用生效 ✓ |
| X1 回归 | `80f43de1…`（冷）/`656e0e86…`、`e549e6af…`（热） | 冷读 3 条（客户端行+策略行+密钥行）；热读 2 条（**客户端行 0**、密钥行 1） | X1 在重启后仍生效 ✓ |
| X2 单飞 | 并发窗口 15:13:08.0–15:13:08.4（400ms 内 **9 个并发 tid**） | `tenant_sso_policy` 仅 `a884dc4c…` 读 **1** 次，其余 8 个并发请求 **0** 次；15:11:14（TTL 过期后的一次控制台加载）同样只读 1 次 | 单飞生效 ✓ |

**X2 修复前/后对照**：修复前两次控制台并发加载（13:52:24.019、13:56:02）都是 **6 个 tid 在同一毫秒各读 1 次**；修复后两次加载（15:11:14、15:13:08）都是 **每次加载只读 1 次**，且 15:13:08 的窗口内 9 个并发请求只有 1 个打库。单测/探针（6 线程并发只打库 1 次；把单飞换成线程私有锁后断言失败）与此一致。

**取证提示**：`tenant_sso_policy` 只在**带身份的 SSO 会话创建/校验**（`DefaultSsoSessionService`）时解析，curl 无法构造该并发窗口——必须由浏览器控制台一次加载产生的并行 BFF 请求来复现。

> 日志落盘提示：本服务的 `FileAppender` 为缓冲写（约 8KB），低流量时可能数分钟不落盘，且事件在缓冲区中**按序**刷出。取证时应先制造足够的请求量把缓冲冲出去，再按 tid 归并；不要据"查不到日志"直接判定未执行。

### 15.3 未覆盖与限制

- 失效路径（写后立即失效）由单测覆盖（`ApplicationClientRepositoryImplTest`、`ApplicationClientPolicyRepositoryImplTest`，含"移除失效后断言失败"探针）；本轮线上只验证"命中与密钥不缓存"。
- 未验证多实例部署下的失效传播（Redis 共享，理论上一致，但未实测）。
- 未验证"绕过应用直接改库"场景下 ≤60s 的陈旧窗口（属刻意接受的取舍）。
