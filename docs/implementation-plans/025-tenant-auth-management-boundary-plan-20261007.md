# 租户认证与管理端边界改造实施计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

日期：2026-10-07
状态：**本地实现与本地演练完成，目标环境发布/验收待做**（2026-10-15 回填；其中“失效交互不得回退管理端 BFF 登录”的前端防护已在 `spark-user-web` 落地）。2026-10-11 与[多部署前端落点与部署级配置契约实施方案](028-multi-frontend-landing-and-deployment-contract-plan-20261010.md)完成对齐，并补入本轮决策与缺口清单，见 §11。2026-10-11 第二轮回填：Phase 4 放开 `prompt=consent`（§6）、边界断言可执行化（§11.4.1）、§5.1 / §5.2 / §5.5 / §11.4 口径收敛。
范围：`apollo-user-center` 授权交互与 `user-web-bff` 边界、`spark-user-web` 管理端与租户认证页请求边界
不含范围：**页面落点（某租户的认证交互页由哪个前端工程承载）与部署级地址/issuer 契约**由 [多部署前端落点与部署级配置契约实施方案](028-multi-frontend-landing-and-deployment-contract-plan-20261010.md) 负责；本计划的请求矩阵、租户一致性规则与多租户多应用验收在该方案下保持不变（两者从"同工程两模块"变为"两个前端工程"时边界更强，规则不变）。
图表：[租户认证与管理端边界图](../diagrams/process/tenant/tenant-auth-boundary/tenant-auth-management-boundary-20261007.svg)、[交互与失效恢复时序图](../diagrams/process/tenant/tenant-auth-recovery-sequence/tenant-auth-interaction-recovery-sequence-20261007.svg)

本次决策更新：保留 `/api/bff/**` 契约，取消 `/api/management/**` 改名方案。本次仅更新计划，不启动后续代码、代理、配置或数据库变更；前文已形成的未提交防护改动保持现状。

**图表状态（2026-10-11 更新，两张图均已按当前契约重绘并重新导出 SVG / PNG）**：

- [租户认证与管理端边界图](../diagrams/process/tenant/tenant-auth-boundary/tenant-auth-management-boundary-20261007.svg)（[SVG](../diagrams/process/tenant/tenant-auth-boundary/tenant-auth-management-boundary-20261007.svg) / [PNG](../diagrams/process/tenant/tenant-auth-boundary/tenant-auth-management-boundary-20261007.svg)）：管理端入口改为 `/api/bff/**`、
  租户页集合改为 `login · register · forgot-password · consent · verification · logout-confirm`，并新增「交互失效受控恢复（Phase 4A，两段式）」面板
  （只读提示端点、出口 A/B、`recovery_token` 重启与预算）。2026-10-11 二次排版：画布加宽到 1900×1340、
  三个面板统一 1800 宽，面板内节点按宽版重排并拉开标签间隙（边界框 1860×1260，内容最右 1829、最下 1199，均在框内）。
- [交互与失效恢复时序图](../diagrams/process/tenant/tenant-auth-recovery-sequence/tenant-auth-interaction-recovery-sequence-20261007.svg)（[SVG](../diagrams/process/tenant/tenant-auth-recovery-sequence/tenant-auth-interaction-recovery-sequence-20261007.svg) / [PNG](../diagrams/process/tenant/tenant-auth-recovery-sequence/tenant-auth-interaction-recovery-sequence-20261007.svg)）：已按 **ADR-0004 两段式** 重绘——
  `GET /oauth/interactions/{id}/recovery` 只读提示 → 出口 A（`temporarily_unavailable` + 一次性 `recovery_token`）/ 出口 B（`/auth/error`）→
  原 Client 校验自身 state 后带 token 重发 → 授权端点原子消费（`GET`+`DEL`）并标记 `recovery_attempt=1` → 策略重评估；
  并标注预算（`attemptBudgetUsed`，每条链最多一次）与管理端链路（回调 `/api/bff/callback`）。原概念稿里的
  `expired_interaction` / `interaction_expired` / `POST /oauth/interactions/{id}/recover` 已全部移除。
  2026-10-11 二次排版：画布加宽到 1900×1630、泳道（参与者列）加宽到 300px 并拉开间距，边界框与两个面板同步加宽，
  所有连线、标签与注释均落在边界框内（此前长标签向右越界）；自调用（`GET`+`DEL` 消费、判定、校验自身 state）标签改为
  贴在循环右侧/右侧对齐显示，避免与相邻行标签重叠。

## 1. 背景与问题

`spark-user-web` 将同时承担两类产品角色：

1. `apollo-user-center` 的管理端，配置租户、应用、认证、注册、授权和平台策略。
2. 统一认证中心的交互前端，向各租户应用提供登录、注册、找回密码、MFA、Consent 等页面。

当前 `user-web-bff` 以 `master` 作为管理端 OIDC Client，负责管理端会话、Token、CSRF 和 `/admin/**` 代理。它不是各租户业务应用的认证 Client，也不应管理业务应用会话。

已发现的具体缺陷是：租户登录页的 `interaction_id` 失效后，“重新认证”复用了管理端恢复函数，跳转到 `/bff/login`，导致租户应用认证被错误降级为 `master` 管理端登录。该问题说明两类前端页面虽然同属一个 Web 工程，但请求模块、恢复路径和安全上下文必须显式隔离。

## 2. 目标

- 明确 `user-web-bff` 只服务管理端，不承载租户业务应用的认证、注册和授权接入。
- 租户认证页的所有操作由授权服务器交互事务解析租户、应用、策略和允许步骤。
- 保留浏览器侧 `/api/bff/**`、后端 `/bff/**` 与模块名 `user-web-bff` 的现有契约，不进行管理入口改名。
- 登录、注册、找回密码、MFA、Consent 均具备服务端事务绑定、租户一致性校验和失效后的安全用户体验。
- 保持 BFF Session、授权服务器 SSO、授权事务和外部 Bearer 四类上下文隔离。

## 3. 非目标

- 不把租户下所有业务应用自动接入 `user-web-bff`。
- 不让 BFF 代替授权服务器保存业务应用授权事务、PKCE verifier、`state` 或 `nonce`。
- 不在交互失效后由前端猜测原应用并自动重建授权请求。
- 不在本任务中实现租户管理员进入管理端的新身份模型；仅预留后续设计入口。
- 不改变 OAuth/OIDC 标准端点语义和响应结构。

## 4. 目标架构与运作机制

### 4.1 租户认证交互链路

1. 业务应用向授权服务器发起标准 OAuth/OIDC 授权请求，携带 `client_id`、`redirect_uri`、Scope、PKCE 等参数。
2. 授权服务器根据 `client_id` 读取已登记 Client，校验回调地址、授权类型、状态、租户归属和登录策略。
3. 授权服务器创建服务端授权交互，保存原授权请求、租户、应用、策略与当前步骤，生成不透明 `interaction_id`。
4. `TenantInteractionPageUrlResolver` 基于可信 Client 与租户登录策略，把浏览器解析到 `/tenant/{tenant}/auth/{page}`。
5. 页面通过 `/oauth/interactions/**` 读取和推进交互；服务端从 `interaction_id` 恢复上下文，并校验 CSRF、有效期、步骤和租户一致性。
6. 认证、注册、恢复或授权同意完成后，授权服务器恢复原授权请求，向业务应用登记回调地址返回授权码或协议错误。

页面路径中的租户只用于页面入口和展示一致性检查；不能作为服务端操作租户的可信来源。同一租户下多个应用可以使用相同页面路径，由不同 `interaction_id` 区分。

### 4.2 管理端链路

1. 管理端前端仅通过管理入口调用会话、退出、租户切换和管理 API 代理。
2. 浏览器外部入口继续使用 `/api/bff/**`，由反向代理或开发代理映射到后端 `/bff/**`。
3. `user-web-bff` 继续以 `master` 机密 Client 发起 OIDC Authorization Code + PKCE，持有管理端 BFF Session和服务端 Token。
4. `/bff/admin/**` 只代理 `/admin/**`，继续注入 BFF 会话、CSRF 和受控工作租户签名。
5. `/admin/**` 的最终权限和租户约束由 Administration Bearer 边界判定，前端入口命名不改变授权结论。

### 4.3 上下文隔离

| 上下文 | 所有者 | 用途 | 禁止事项 |
| --- | --- | --- | --- |
| Authorization Interaction | 授权服务器 | 保存原授权请求、Client、租户、策略和交互步骤 | 不创建管理端会话，不保存 BFF Token |
| Authorization SSO | 授权服务器 | 认证中心用户登录状态 | 不与 BFF Session 复用 Cookie 或 Redis Key |
| Management BFF Session | `user-web-bff` | 管理端会话与管理 API 访问 | 不承载业务应用认证事务 |
| Resource Bearer | 资源服务器 / Administration | 外部 API 访问 | 不读取 Cookie，不依赖 BFF Store |

### 4.4 认证页面拆分决策

租户认证页面与管理端页面必须分开，但拆分对象是**路由、容器、状态和请求编排**，不是复制一份 OAuth 交互协议实现。

目标形态：

| 前端表面 | 路由 / 入口 | 请求与状态 | 定位 |
| --- | --- | --- | --- |
| 租户认证交互运行时 | `/tenant/{tenant}/auth/**` | 只依赖 `/oauth/interactions/**` 与交互返回配置 | 面向所有租户应用，包括普通业务应用 |
| master 管理登录使用的认证页 | `/tenant/master/auth/login` | 同样只依赖 OAuth 交互，不感知 BFF 或管理端 | `master` 只是授权服务器中的一个 Client / 租户，不是特殊前端分支 |
| 管理端恢复与错误页 | 管理端路由，如 `/403`、受保护路由守卫 | 使用 `/api/bff/**` 与 BFF 会话语义 | 管理端产品表面 |
| 统一受控 OAuth 异常页 | `/auth/error`（**无租户段**，租户只作查询参数展示） | 不请求任何接口；只按 `error` 分类渲染文案与处理措施 | 公共 / 匿名页；落点解析失败与恢复出口 B 的落点，租户未知时仍必须可渲染 |
| 认证中心退出确认页 | `/tenant/{tenant}/auth/logout-confirm` | 只用页面 URL 中的一次性确认凭据推进，不读取管理端会话 | 租户认证交互运行时的一部分，与管理端退出（`/bff/logout-oidc`）分开 |

因此，`spark-user-web` 可以复用无安全语义的输入框、按钮、布局和错误展示组件；但登录、注册、找回密码、MFA、Consent 的页面容器、路由入口、状态初始化和错误恢复不能与管理端共用。当前 `LoginForm` 中基于 `masterTenant` 的前端特殊分支需要收敛：

- 协议、请求和恢复逻辑不得出现 `masterTenant` 条件。
- master 的品牌或布局差异应由服务端交互视图 / 租户页面配置提供，或隔离为纯展示 preset；当前 `master-auth-form` 这类前端类名分支不得继续参与安全编排。
- `/tenant/master/auth/login` 不得导入管理端用户 Store、工作租户、BFF 会话工具或管理请求钩子。
- 管理端 BFF 登录失败后的 `/403`、重试和会话恢复不得复用租户认证页的错误容器。

这样既避免把管理端语义污染到所有租户认证页，也避免为每个租户或 master 维护一套重复的 OAuth 交互实现。

## 5. 改造范围

### 5.1 路由与前端请求模块

- 保留管理端请求入口：浏览器侧使用 `/api/bff/**`，代理目标仍为后端 `/bff/**`。
- 租户认证页继续使用 OAuth 交互请求模块，路径为 `/oauth/interactions/**`，不得复用管理端请求钩子的自动 BFF 改写。
- 明确请求矩阵：

| 浏览器侧路径 | 后端目标 | 安全上下文 |
| --- | --- | --- |
| `/api/bff/session` | `/bff/session` | 管理 BFF Cookie |
| `/api/bff/login` | `/bff/login` | 管理 OIDC 登录事务 |
| `/api/bff/callback` | `/bff/callback` | 管理 OIDC 回调 |
| `/api/bff/admin/**` | `/bff/admin/**` | 管理 BFF Cookie + CSRF |
| `/api/oauth/interactions/**` | `/oauth/interactions/**` | Authorization Interaction + CSRF |
| `/api/oauth/interactions/{id}/recovery` | `/oauth/interactions/{id}/recovery` | Authorization Interaction（顶层导航，303，仅只读提示） |
| `/auth/error` | 无（浏览器本地渲染，服务端 303 落点） | 公共 / 匿名，**非管理端**；不得引用 BFF 会话工具与管理端 Store |
| `/tenant/{tenant}/auth/logout-confirm` | 无（浏览器本地渲染，一次性确认凭据来自页面 URL） | 公共 / 匿名，**非管理端**；不得引用 BFF 会话工具与管理端 Store |

> 2026-10-11 回填：`/auth/error`（出口 B 受控异常页）与 `/tenant/{tenant}/auth/logout-confirm`（认证中心退出确认页）
> 是新增的两类公共认证页——它们不是管理端表面，不得走 `/bff/**`。两者的静态与网络断言已可执行化：
> `spark-user-web/scripts/check-oauth-boundary.mjs`（接入 `lint:check`）与 `src/views/oauth/oauth-boundary.spec.ts`。

- 本次不改外部代理前缀、后端 Controller 路由或 Client 回调登记；前端 API 使用 `/bff/**`，由现有请求层叠加 `/api` 前缀。

### 5.2 租户页面与交互事务

- 登录、Consent、附加验证、MFA 注册继续以 `interaction_id` 为主索引。
- 服务端必须从交互恢复原授权请求和 Client 归属，再执行租户策略，不信任请求中的自由租户参数。
- 前端继续执行页面租户与交互 `tenantSlug` 的一致性检查；不一致时按 `invalid_interaction` 处理。
- 交互过期、消费或不存在时，不得跳转 `/bff/login`；提示用户返回发起登录的业务应用重新发起。
- 将 `views/oauth/**` 中认证页面重构为通用租户认证运行时，删除安全编排里的 `masterTenant` 分支；管理端恢复页和租户认证错误页分开。

### 5.3 注册与找回密码

需要先明确入口语义：

| 入口 | 服务端上下文 | 完成后行为 |
| --- | --- | --- |
| 从某个应用授权交互进入 | 继承或关联原 `interaction_id`，应用与租户可信 | 满足策略时继续原授权事务 |
| 直接访问租户公开页 | 建立租户级注册 / 恢复事务，不绑定具体应用 | 不自动恢复某个应用授权，只完成租户账号操作 |

实施要求：

- 注册和找回密码均需要独立服务端事务，具备 TTL、一次性消费、防重放和 CSRF 保护。
- 租户、应用、允许注册 / 恢复、验证方式和字段策略由服务端读取，不由前端配置决定。
- 找回密码不能接受任意 `tenantId + userId` 组合；必须按事务和已验证凭证定位主体。
- 若策略按应用配置，则必须先具备可信应用上下文；不能默认选择 `master` 或租户内第一个应用。

### 5.4 MFA 与注册 enrollment

- 登录中的附加验证和 MFA enrollment 使用授权交互上下文。
- 个人设置中的 MFA 管理使用管理端 BFF 或个人自服务上下文。
- 两类操作分开建模，不能复用同一事务或放宽当前步骤要求。
- 当前实现将 TOTP enrollment 内嵌在 `/tenant/{tenant}/auth/verification` 页面中，并通过 `/oauth/interactions/{interactionId}/totp/enrollment` 获取绑定材料；若产品要求独立 `/tenant/{tenant}/auth/mfa/enroll` 路由，只应拆分页面容器，不得新建旁路交互接口。

### 5.5 失效交互恢复

第一阶段采用安全降级：

- 页面展示“登录请求无法继续”。
- 明确提示返回发起登录的应用重新发起。
- 禁止从 `/tenant/{tenant}/auth/**` 调用管理端 BFF 登录。

目标增强是“由原 Client 自动重新发起一次授权”，不要求用户必然再次输入密码。当前该能力尚未实现；安全降级继续作为不可恢复时的兜底。

#### 5.5.1 实施切入点与职责

| 层 / 位置 | 实施职责 |
| --- | --- |
| SparkIAM 授权交互 Store 与生命周期 | 优先核查过期删除行为；提供通用失效原因分类、短期恢复记录、原子一次性处理和 TTL 能力。通用 IAM 能力由框架拥有，不在 Apollo 另建并行生命周期 |
| Apollo `AuthorizationInteractionServiceImpl` 的交互读取 / 过期判断 | 接入通用生命周期，区分超时、成功消费、不存在、拒绝与取消；核对现有清理是否已经丢失可信原请求 |
| `/oauth/interactions/**` 结果处理与错误映射 | 根据可信原请求恢复已校验 redirect URI、state、response mode 与浏览器绑定，结束旧授权请求；不依赖前端自由传入的 Client、租户或回调地址 |
| `BffAuthenticationApplicationService.callback()` 及 OIDC 回调协作代码 | 在验证原 state 与浏览器登录事务后识别可重试失败，保留安全 return path，原子记录重试次数并创建新登录事务 |
| `LoginForm.vue` 的交互读取失败分支 | 根据后端明确的可恢复结果推进导航；不判断 master、不自行选择 Client、不直接调用 `/bff/login` |

#### 5.5.2 运作机制与 TTL

1. 授权交互超时后，旧交互不能继续认证或签发授权码。若保留了仍有效的短期恢复记录，按其可信信息结束旧授权请求。
2. 恢复记录只保留终止原请求所需的最小信息与绑定证据，包括 Client、租户关联、已校验回调、原 state、响应方式、到期时间和失效原因；限制访问及留存，不向前端暴露完整快照。
3. 浏览器按原授权请求的响应方式返回原 Client。管理端对应现有 `/api/bff/callback`，后端仍为 `/bff/callback`。
4. 原 Client 验证 state 及浏览器事务关联后，生成新的 state、PKCE verifier/challenge；OIDC 请求同时生成新的 nonce，再进入标准授权端点。
5. 新请求重新校验 Client、Scope、SSO、MFA、Consent、prompt、max_age 和认证强度。SSO 有效不代表必然能省略所有交互。
6. 每条恢复链最多自动重试一次；次数必须跨新 state 延续并在服务端原子控制，防止并发、多标签和 callback 重放产生循环。

先核对授权交互 TTL、恢复记录 TTL 和 BFF 登录事务 / state TTL。恢复记录仍有效时，原客户端 state 事务也必须能够验证；若其已过期，停止自动恢复，使用新的可信登录入口或另行设计的恢复凭据。不得为了恢复延长旧授权交互的认证权限。

三者不是单一关系，启动期必须同时满足（实现见 `BffRecoveryTtlContractValidator`，任一不成立即 `fail-closed` 阻断启动）：

| 关系 | 含义 | 不成立的后果 |
| --- | --- | --- |
| `recovery ≤ state` | 恢复记录不得比客户端 state 事务活得更久 | 浏览器会被引导到无法再校验的回调 |
| `state > interaction` | state 事务时钟从 BFF 发起授权时起步，交互时钟从浏览器到达授权端点才起步 | 两者相等时 state 必然先到期，自动恢复永远过不了 state 校验（“配了但没生效”） |
| `interaction + recovery ≤ state` | state 必须覆盖“交互 + 恢复窗口”整段 | 用户走到恢复时 state 已过期，功能静默失效 |

PKCE verifier 始终由原 Client / BFF 保存，授权服务器不保存或复活它；新事务不复用旧 state、nonce 或 PKCE 材料。

#### 5.5.3 协议与恢复准入

自动重新发起标准授权请求可满足 OAuth 安全基线，但 interaction、tombstone 与 recover 端点均是内部或扩展机制，不属于标准 OAuth 端点。本计划不把设计建议认定为已验证的 OAuth 2.1 符合性；实施时锁定项目规范版本，结合 RFC 7636、RFC 9700 与 OIDC Core 验证。

- 仅“超时且可信原请求与客户端事务仍可验证”可以进入自动恢复。
- 成功消费、用户拒绝 / 取消、未知 ID、租户或 Client 不一致、无法验证回调或 state 时不自动重试。
- 不把所有 `access_denied` 当作可重试，也不通过解析 `error_description` 文本决定重试。
- 公开协议面只用标准错误码（**2026-10-11 已由 ADR-0004 D1 定稿**）：可恢复超时 → `temporarily_unavailable`（RFC 6749 §4.1.2.1），不可恢复按实际语义用 `invalid_request` / `access_denied`；不新增 `interaction_expired` 这类公开扩展码。“是否可恢复” 只由内部恢复端点与一次性 `recovery_token` 表达。
  `temporarily_unavailable` 属**语义借用**（字面指服务端过载 / 维护，此处借其“可重试”语义），实现与配置文档须同步该说明，避免被读成容量故障；客户端不得据此做自动重试循环。
- 该段曾出现的 `expired_interaction`、`interaction_expired` 和 `POST /oauth/interactions/{id}/recover` 仅是定稿前的概念示例，**不是当前形态**：错误码与端点已由 ADR-0004 定稿为「公开标准码 + 两段式 `GET /oauth/interactions/{id}/recovery` + `recovery_token`」，时序图已按此重绘（见文首「图表状态」），以本节约束与 ADR 为准。
- 若 recover 通过异步请求调用，HTTP 重定向不会自动成为浏览器顶层导航；必须明确返回受控导航结果还是采用顶层表单提交，并验证目标、CSRF、浏览器绑定与重放控制。

#### 5.5.4 实施顺序

交互存储与失效分类 → 授权服务器安全错误返回 → BFF 回调有限重试 → 前端恢复体验。先完成两端 TTL 和错误契约设计，再实现；不从前端添加 master 条件作为恢复入口。

## 6. 实施阶段

### Phase 0：基线确认与防护收口

- 梳理现有 `/bff/**`、`/oauth/**`、`/admin/**` 路由、Filter、代理和前端调用。
- 保留并验证租户认证页不得回退 BFF 登录的前端防护。
- 将前端 BFF 登录恢复函数命名为 `startManagementAuthorization`，禁止继续暴露貌似通用的 `startAuthorization` 名称；现有存储 Key 保持兼容，不安排入口改名。
- 为公共错误处理、路由守卫和请求层补充租户认证页路径判断测试。
- 验收：失效交互页面不产生 `/bff/login` 跳转，不写入 BFF authorization attempt。

**进度（2026-10-11）：已就位。** `startManagementAuthorization` 已替换通用命名、`toManagementApiUrl` 只改写
`/admin/**`、`isManagementBffRoute` 只认 `/bff/**`；失效交互页面不再跳 `/bff/login`（前端提示 + 服务端 302 到
`/auth/error`），见 §11.1。

### Phase 1：现有 BFF 契约核对

- 保留浏览器 `/api/bff/**`、后端 `/bff/**` 及现有代理规则。
- 核对管理登录、回调、会话、退出、租户切换、管理 API 与现有 Client 登记的一致性。
- 不新增 `/api/management/**` 映射，不修改现有回调地址。
- 验收：管理端继续通过原 BFF 契约工作，认证交互请求保持原路径，符合请求矩阵。

**进度（2026-10-11）：已就位。** 浏览器侧仍是 `/api/bff/**`、后端仍是 `/bff/**`，未新增 `/api/management/**`；
本轮回填把 `/auth/error`、`/tenant/{tenant}/auth/logout-confirm` 补入 §5.1 请求矩阵。

### Phase 2：租户认证请求模块隔离

- 在 `spark-user-web` 中拆分管理端请求模块与认证交互请求模块。
- 认证交互模块不读取管理端 Store、不注入管理租户、不触发 BFF 401 恢复；全局请求钩子中的管理 URL 改写函数使用 `toManagementApiUrl` 命名，只允许改写 `/admin/**`，且 BFF CSRF 只注入 `/bff/**` 管理路由。
- 将租户认证页面容器与管理端恢复页面拆开；仅复用纯展示组件。
- 删除登录、注册、找回密码、MFA、Consent 编排中的 `masterTenant` 安全分支，master 差异改为服务端策略或展示 preset。
- 补充登录、Consent、验证、注册、找回密码页面请求来源测试，并断言认证页面不引用 BFF 会话工具。
- 验收：租户认证页网络请求只指向 OAuth 交互契约；管理端请求不被认证页面引用。

**进度（2026-10-11）：已就位。** 请求模块隔离与命名已落地（§11.1）；本轮把“请求来源测试”升级为可执行门禁：
`scripts/check-oauth-boundary.mjs`（静态 import + 静态请求目标 + 可选真实浏览器网络断言，已接入 `lint:check`）
与 `src/views/oauth/oauth-boundary.spec.ts`（登录 / Consent / 附加验证 + MFA 绑定 / 注册 / 找回密码页面逐个断言）。

### Phase 3：注册与找回密码事务闭环

- 完成租户级 / 应用级入口语义决策。
- 设计并实现注册、找回密码服务端事务、策略读取、验证码消费和状态迁移。
- 与授权交互建立明确关联或隔离规则。
- 验收：无有效事务时不可执行注册或密码变更；跨租户、跨应用、过期和重放请求均失败。

**进度（2026-10-11）：服务端事务已实现。** 匿名入口为 `/{tenant}/registration/{policy,start,verification-code,complete}`
与 `/{tenant}/registration/password-reset/{start,verification-code,complete}`，由 `PublicRegistrationApplicationService`
编排、`PublicRegistrationStateStore` 承载 TTL / 一次性消费 / 防重放；对应单测见 `PublicRegistrationControllerTest`、
`PublicRegistrationStateStoreTest`、`PublicSelfRegistrationUserServiceTest`、`SelfServiceRegistrationSqlContractTest`。
前端注册 / 找回密码页本轮已纳入边界门禁。**真实数据与浏览器端到端验收留到 Phase 5。**

### Phase 4：MFA、Consent 与 SSO 策略回归

- 回归登录中 MFA、MFA enrollment、Consent、SSO 复用和 `prompt=login` 行为。
- 放开 `prompt=consent`（当前 `BffController` / `BffAuthenticationApplicationService` 只允许 `prompt=login`，其它值直接 400），否则 Consent 与"拒绝授权"场景缺少受控触发手段；放开范围只限已核定的取值（`login`、`consent`），其余仍 fail-closed。
- 验证不同租户、不同应用、多应用同租户场景。
- 验收：授权码只返回给原 Client 登记回调；BFF 退出不影响认证中心 SSO 语义。

**进度（2026-10-11，本轮完成其中一半）：**

- `prompt=consent` 已放开：BFF 侧白名单收敛为 `{login, consent}` 的**单值精确匹配**（`BffPromptPolicy`，控制器与
  `BffAuthenticationApplicationService` 双处 fail-closed 校验），其余取值仍 400；`prompt=consent` 复用与
  `prompt=login` 完全相同的受控登录事务（同一 `state` / `nonce` / PKCE 生成与 return path 保存），不新增旁路、
  不改 BFF 契约。测试：`BffPromptPolicyTest`、`BffServiceTest`（放行 consent / 归一化 / 拒绝非法值）、
  `BffControllerTest`（HTTP 边界 400 与放行委派）。
- `prompt=login` 与空白值（静默 SSO）回归通过，见 `BffServiceTest`。
- **仍留到 Phase 5**：登录中 MFA、MFA enrollment、Consent 页面本身、SSO 复用与 `max_age` 的真实浏览器回归，
  以及“不同租户 / 不同应用 / 多应用同租户”的端到端验收。

**运行时证据（2026-10-11，本地 local profile + 真实浏览器）**：重启服务后 `GET /bff/login` 的取值边界为
`''→303`、`login→303`、`consent→303`、`none→400`、`select_account→400`、`login consent→400`（改动前 `consent` 为 400）；
`prompt=consent` 的 303 Location 携带 `prompt=consent`。
真实浏览器中以本地账号完成密码登录并经 BFF 回调回到管理端首页；`prompt=consent` 交互在"该用户已有该租户授权记录"时
仍会跳过 Consent 步骤（Redis `spark_authorization:oauth:consent:<base64 tenant>:<base64 principal>` 是判据），
清掉该记录后同一链路按 `consent_required` 落到 `/tenant/master/auth/consent`（拒绝外出 `access_denied`、
同意后恢复授权记录）。

**为什么只接受单值**：OIDC 允许 `prompt` 是空格分隔列表（如 `login consent`），授权端点也因此按列表解析
（`OidcPrompts.contains/without`，`AuthorizationEndpointRoute`、`AuthorizationInteractionStateMachine` 均按分词判定），
第三方 Client 可以直接对 `/oauth/authorize` 组合多值。但管理端 BFF 入口的唯一调用方是前端的
`startManagementAuthorization`（固定 `prompt=login` 单值），多值组合在管理端入口既没有真实场景也没有被核定过语义；
因此该入口只放行单值 `login` / `consent`，其余（含多值列表）一律 400 fail-closed。若将来管理端确实需要
"强制重新认证 + 强制展示同意页"，应当单独核定后再显式放开，而不是默认接受列表。

**框架侧核查结论（2026-10-11，只记录、未改 spark-iam 代码）**：`prompt` 的两半在 spark-iam 里的支持程度并不一样。
完整口径已收敛到框架文档 `spark-iam/docs/22-prompt-parameter-semantics.md`
（各取值的场景、判定点、场景矩阵与待决策项），下表是宿主视角的快照：

| 判定点 | 实现位置 | 是否读 `prompt` |
| --- | --- | --- |
| 未认证 / 重新认证（`login`）/ `select_account` / `none` | `AuthorizationInteractionStateMachine.evaluateInteractionBeforeAssurance`（在编排**之前**执行，`OidcPrompts.contains` 分词匹配；`AuthorizationInteractionOrchestrator.withoutPromptLogin` 在重入时剔除 `login` 防循环） | 读，且列表里的 `login` 同样生效 |
| Consent（**未启用编排**的路径） | `AuthorizationEndpointRoute.completeAfterFlow` → `evaluatePromptConsent`，但整段在 `if (!orchestratorActive)` 内 | 读，`contains(prompt, CONSENT)` 即强制 Consent |
| Consent（**启用编排**的路径，即 Apollo 运行时实际走的流程） | Flow 的 `ConsentTask.initiate` + `ConsentConditionEvaluator`（`iam-flow-parent` 全模块没有任何 `prompt` 引用，`FlowContext` 也不携带 `prompt`） | **不读**：只按 client `auto_approve` 与 `AuthorizationConsentService.find(clientId, subject)` 里已授权的 scope 决定 challenge / skip |
| 预留但未接线 | `ScopeConsentPolicy.consentRequired(..., boolean forceConsent)`、`AuthorizationEndpointRequestConverter.forceConsent(request)` | 生产代码**无调用方**（仅定义/委托与单测），即"`prompt=consent` 强制重新授权"这条 SPI 语义目前悬空 |

因此本计划里"放开 `prompt=consent` 就获得 Consent / 拒绝授权受控触发手段"只在**未启用编排**时成立；
编排路径下白名单只是必要条件，实际触发 Consent 页还需要该 client `auto_approve=false` 且该用户在该 client
**没有**授权记录（已撤销或将首次授权）。若确实需要"即使用户已授权过也强制展示同意页"，需要在框架侧把
`prompt` 接进 Flow（或把 `ScopeConsentPolicy.consentRequired` 接进编排路径），属 spark-iam 行为变更，
必须与 Apollo 同批发布并在能力清单 / ADR 登记。**2026-10-11 已落地**：框架侧按
`spark-iam/docs/adr/0005-prompt-semantics-in-orchestrated-authorization.md` 定稿并实现——
`ConsentTask` 读取 `prompt`（`consent` 强制重新征求同意并下发请求全集，受信客户端一票否决）、
授权路由对 `prompt=none` 与其它值同现前置返回 `invalid_request`、`prompt=none` 挑战后丢弃挂起 Flow 会话；
取值场景与影响见 `spark-iam/docs/22-prompt-parameter-semantics.md` §22.4 / §22.5。框架行为变更仍需与
Apollo 同批发布（发布节点另行确认），本计划随附的 Phase 5 演练因此不再需要"临时清除授权记录"这一手段。

### Phase 4A：交互超时受控自动恢复

- 按 5.5 的顺序，先完成 SparkIAM 生命周期 / 恢复记录，再接入 Apollo 错误返回、BFF callback 有限重试与前端导航。
- 明确错误契约、TTL、浏览器绑定、原子消费和跨事务重试预算；保持 `/api/bff/**` 契约。
- 验收：可信超时场景最多重启一次；拒绝、成功消费、state 失效与恢复记录缺失均停止；新事务重新生成安全材料并重新评估策略。

**进度（2026-10-11，本地实现 + 本地演练通过；2026-10-15 回填：代码已落盘，未发布 / 未做目标环境验收）**

| 段 | 实现 | 证据 |
| --- | --- | --- |
| SparkIAM 能力 C1–C6 | 已在两线实现（分类、恢复记录、原子一次性消费、终态联动写入、TTL、观测与审计 outbox） | 见 `spark-iam/docs/21-…capabilities.md` §21.8、`spark-iam/docs/adr/0004-…md` §22.6；`iam-web-core` / `iam-redis-spring-web` 新增单测 + Boot2 / Boot3 双线回归 |
| 授权服务器 | `GET /oauth/interactions/{id}/recovery` 只读提示端点（303 出口 A/B、无副作用）；授权端点原子消费 `recovery_token` 并标记 `recovery_attempt` | `AuthorizationInteractionRecoveryController` + `AuthorizationInteractionOrchestratorRecoveryTokenTest`、`AuthorizationInteractionRecoveryControllerTest` |
| BFF | `/bff/callback` 对可恢复失败的有限重试（最多一次、预算跨 attempt 延续）；启动期按**三条关系** fail-closed 校验 TTL；超预算跳受控页面 | `BffAuthenticationApplicationService` + `BffRecoveryRetryTest`、`BffRecoveryTtlContractValidatorTest` |
| 前端 | 交互读取失败（`invalid_interaction` / `not_found`）时顶层导航到恢复端点，由服务端判定可恢复性 | `LoginForm.vue` + `oauth-interaction.spec.ts` |

启动期校验的三条 TTL 关系（实现 `BffRecoveryTtlContractValidator`，任一不成立即阻断启动）：

| 关系 | 说明 |
| --- | --- |
| `recovery ≤ state` | 恢复记录不得比客户端 state 事务活得更久（原表述只有这一条） |
| `state > interaction` | state 时钟从 BFF 发起授权起步，交互时钟从浏览器到达授权端点才起步；相等时 state 必先到期 |
| `interaction + recovery ≤ state` | state 必须覆盖“交互 + 恢复窗口”整段，否则恢复走到回调时 state 已失效 |

**采纳取值（2026-10-11，本地草稿 `apollo-user-center/temp/apollo-user-iam.yaml`）**：
`spark-iam.authorization-server.web.interaction-ttl: 2m`、`...interaction-recovery-ttl: 3m`、
`spark-iam.bff.state-ttl: 10m`（2m + 3m ≤ 10m，且 10m > 2m）。删除 `interaction-recovery-ttl` 即停用恢复能力，
回到“只有安全降级”的现状；该取值与 §5.5.2 的三条关系一致。

本地演练（local profile，Nacos namespace `998b79c4-…`，`APOLLO_SECURITY_KEY_DIR` 注入；演练用 CLI 覆盖
`web.interaction-recovery-ttl=3m`、`web.interaction-ttl=45s`——**`45s` 只是把等待时间缩短的临时覆盖，
不是采纳取值；采纳值为上面的 2m / 3m / 10m**）逐条通过：可信超时出口 A → BFF 重发一次 →
授权端点消费令牌 → 新交互 `recovery_attempt=true` → 重新评估策略（Consent）→ 用真实账号完成登录并回到原应用；
活跃 / 未知 ID / CSRF 失配 / 拒绝 / 重复令牌 / 预算用尽均按契约安全收敛（详见 ADR-0004 §22.6.2）。

**仍未完成（不勾选本阶段）**：框架变更与 Apollo 同批发布、目标环境 Nacos / Client 登记 / 反代与证书验收、多实例 Redis
下的并发演练、`platform-web` 交付后的跨前端维度。

### Phase 5：端到端验收与发布

- 使用至少两个租户、每租户至少两个应用（应用可共享）执行浏览器端到端验收；**单前端即可完成**（`platform-web` 只是渲染前端，租户与应用由 `interaction_id` 在服务端确定），跨前端维度在 `platform-web` 交付后追加。
- 覆盖注册、找回密码、密码登录、Passkey / MFA、第三方登录、Consent、拒绝授权、交互过期和 SSO。
- 分别记录静态、单测、真实浏览器、真实数据库 / Redis 和部署代理证据。
- 上线准备（目标环境 Nacos、Client 登记、反代 / Cookie 域、证书）由每次环境发布前单独确认，不写死在本文档；发布前逐项询问上线准备并留证。

**进度（2026-10-11，SSO 复用缺陷修复；本地实现 + 本地演练，代码已落盘 / 未发布 / 未做目标环境验收）**

Phase 5 的 SSO 项暴露出一个框架缺陷：编排路径下有效的 SSO 会话不满足执行链的 `authentication` 任务，
导致**所有 SSO 复用请求都被要求交互认证**（`prompt=none` 表现为 `interaction_required`，不带 `prompt`
表现为 `authentication` 挑战），与 ADR-0004「SSO 有效时不要求重新输入密码」冲突；此前不可见是因为
管理端 BFF 始终发送 `prompt=login`。修复按 [ADR-0006](../../../spark-iam/docs/adr/0006-sso-reuse-factor-evidence-inheritance.md)
落地为"证据粒度"方案（只补方法会把 `acr=mfa` 会话降级为 `acr=pwd`）：

| 侧 | 改动 | 证据 |
| --- | --- | --- |
| 框架 | SSO 会话保存建立时的可信因子证据；复用入口以可信属性（方法 + 证据）交给执行链；无证据 fail-closed | `FlowResult.Completed#attributes`、`AuthorizationInteractionOutcome.Completed#factorEvidence`、`SsoReuseTrustedEvidence`；`iam-flow` / `iam-authorization-server-flow` / `iam-sso` / `iam-web-core` / `iam-spring-web` / `iam-spring-web-jakarta` 共 470+ 用例通过 |
| 宿主 | 会话建立时把执行链累积证据写入 SSO 会话（认证 / 附加验证 / 同意收尾 / **宿主在交互外完成认证后直接恢复**四条完成路径） | `SsoSessionEffect#applyCreate(..., factorEvidence, ...)`、`FlowCompletionResult`、`AuthorizationInteractionOrchestrator#completeInteraction`、`AuthorizationInteractionResumeResult#factorEvidence`；`mvn -pl authorization-server -am -DskipTests compile` 通过 |
| 本地演练（local profile，新框架实例） | 有效 SSO 会话 + `prompt=none` → 302 携带授权码；无 `prompt` + 已同意 → 302 携带授权码；**历史会话（无证据）+ `prompt=none` 仍为 `interaction_required`** | 探针实测（临时实例已停）；证据由生产序列化格式合成，未改动用户现有会话 |
| **真机闭环（2026-10-11，新构建，8701，real profile=local）** | **真实口令登录 → 会话携带 `PASSWORD/KNOWLEDGE` 证据**（`acr=urn:spark-iam:acr:pwd`、`amr=[pwd]`）；随后 `prompt=none` / 无 `prompt` 均静默签发授权码 | `POST /oauth/interactions/resume`（`authentication.complete`，PASSWORD）+ Redis 会话负载 + 4 条授权探针 |

**真机 Phase 5 矩阵（本轮，新构建实例；代码已落盘，目标环境发布前按本地演练口径理解）**

| 场景 | 期望 | 实测 |
| --- | --- | --- |
| 真实登录（无 SSO → 登录页 → 提交口令） | 签发授权码 + 建立带证据的 SSO 会话 | ✅ 200 `location=…code=`，会话 `factorEvidence=[PASSWORD/KNOWLEDGE]` |
| 有效会话 + `prompt=none` | 静默签发 | ✅ 302 `code=` |
| 有效会话 + 无 `prompt`（已同意） | 静默签发 | ✅ 302 `code=` |
| 有效会话 + `prompt=login` | 强制重新认证（登录页） | ✅ 302 `/tenant/master/auth/login` |
| 有效会话 + `max_age=3600` | 静默签发 | ✅ 302 `code=` |
| 有效会话 + `max_age=1`（已过期） | 重新认证（登录页） | ✅ 302 `/tenant/master/auth/login` |
| `prompt=none` + `max_age=1` | 不展示 UI，返回 `interaction_required` | ✅ `error=interaction_required`（`prompt=none but re-authentication is required`） |
| `prompt=consent`（已有同意记录） | 强制同意页并下发**请求全集** | ✅ `consent_required`，`scopesRequiringConsent=[openid,profile,email,phone]`（ADR-0005 D2） |
| 同意提交 | 签发授权码 | ✅ 200 `location=…code=` |
| 拒绝授权 | `access_denied` 且回传原 state | ✅ `error=access_denied&state=consent-2` |
| 跨租户应用（210500 / master 会话） | **不得复用**跨租户会话；`prompt=none` 返回协议错误 | ✅ `error=login_required` + 框架 `sso-tenant-isolation-revoke`（`tenant_mismatch`），会话被吊销 |
| 跨租户应用（330700 / master 会话，无 `prompt`） | 落到**该租户**登录页 | ✅ 302 `/tenant/330700/auth/login` |
| 未登记 `redirect_uri` / 未知 client | fail-closed，不重定向到请求方地址 | ✅ 400 |

仍未完成（需资源或另行排期）：注册与找回密码端到端、Passkey / MFA 真机（需真机凭据或 TOTP 种子；master 客户端未要求 MFA）、
第三方登录（需外部 provider 凭据）、交互过期与恢复 4A 回归、**同租户多应用复用**（master 租户仅 1 个应用、其他租户无该租户用户凭据 → 数据缺口）、
ACR 下限（`minimum_acr`）在复用路径上的回归、目标环境验收与发布。

**同批发布内容（2026-10-11 确认）**：以下三组属**同一次发布**，不单独发框架：

| 组 | 内容 | 依赖 |
| --- | --- | --- |
| 框架行为 | spark-iam `prompt` 语义一致性（ADR-0005：`consent` 强制、`none` 组合 `invalid_request`、`none` 不留挂起会话） | 无（向后兼容，除 `none` 组合的错误码收敛） |
| 框架能力 | spark-iam 交互超时受控恢复 C1–C6（§6 Phase 4A） | 宿主需配 `interaction-recovery-ttl`，否则能力不启用（行为同现状） |
| 宿主改动 | Apollo BFF 白名单 `prompt=consent`、恢复端点、BFF 恢复重试与启动期 TTL 校验、交互页落点 `error-path` 与路由族 | 需与上两组同批，否则恢复端点/TTL 校验找不到对应框架能力 |
| **SSO 复用证据继承（2026-10-12 追加）** | 框架：ADR-0006（会话保存累积证据 + 复用入口继承 + 无证据 fail-closed）；宿主：会话建立时写入累积证据（含首登/直接恢复路径） | 无配置项新增；历史会话自动 fail-closed；发布单见 [发布单](../deploy/sso-reuse-and-prompt-batch-release-plan-20261012.md) |

两条发行线（Boot2 / Boot3）的 jar 都要随批重出；发布前确认私服快照同步。

**演练准备与分层留证（2026-10-11，本地 local profile + Nacos namespace `998b79c4-…` + MySQL `apollo_admin` + Redis db 4）**

| 层 | 证据 | 边界 |
| --- | --- | --- |
| 静态 | `scripts/check-oauth-boundary.mjs`：认证面 22 个文件，管理端 import 0 处、`/bff/**` 请求目标 0 处；已接入 `lint:check` | 只覆盖认证面清单（目录改名即失败，不会静默失效） |
| 单测 | `mvn -pl user-web-bff -am test`：162 项全绿（含 `BffPromptPolicyTest`、`BffControllerTest`、`BffServiceTest`）；`spark-user-web`：vitest 175 项全绿、`pnpm type-check` 与 `lint:check` 通过（仅 2 处既有 prettier warning，无新增 error） | 未跑 `authorization-server` 全量反应堆（本次改动仅 `user-web-bff`，模块编译与启动已在运行时验证） |
| 真实浏览器 | 管理端登录页 → 本地账号密码登录 → BFF 回调 → 管理端首页；`prompt=consent` 交互落到 `/tenant/master/auth/consent`（同意 / 取消两条路径都已在浏览器点过） | 目标环境浏览器与跨前端（`platform-web`）维度未做 |
| 真实存储 | MySQL 表：`tenant_info`、`sys_application`、`sys_application_client`、`sys_user_consent`、`sys_users`；Redis 键：`spark_authorization:oauth:interaction:<id>`、`spark_authorization:oauth:consent:<base64 tenant>:<base64 principal>`、`spark_authorization:oauth_scope_flag:*` | 只读核对与授权记录重建；**未改目标环境** |
| 部署代理 | **未做**（属目标环境：Nacos、Client 登记、反代 / Cookie 域、证书） | 保持未勾选 |

数据现状（本地已具备"≥2 租户 × ≥2 应用"，无需新建租户即可开跑）：`tenant_info` 15 条（含 `master`）；
每租户 2 个服务端应用（PC + H5），例如 `330700`（`AP20240527101` / `AP20240527102`）、
`330108`（`AP20240527103` / `AP20240527104`）；`sys_application_client` 29 条；`sys_users` 398 条。
核对命令（脱敏输出）：

```bash
docker exec mysql_web sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -B -e "
select tenant_id, name, status from apollo_admin.tenant_info;
select tenant_id, app_id, app_name, app_type, status from apollo_admin.sys_application;
select tenant_id, app_id, protocol, redirect_uri, available, auto_approve, enable_pkce from apollo_admin.sys_application_client;
"'
docker exec redis_web sh -c 'redis-cli -a "$REDIS_PASSWORD" -n 4 --scan --pattern "*oauth*"'   # 只读
```

仍然受阻 / 需先确认的点：

1. **Consent 场景的可见性**：Consent 步骤是否出现取决于"该租户 + 该用户是否已有授权记录"
   （Redis `oauth:consent:<base64 tenant>:<base64 principal>`），而本地租户应用当前 `auto_approve=1`。
   本次为验证链路曾临时清除 `master:admin` 的授权记录并在验证后通过浏览器"同意并授权"重建；
   **Phase 5 若要有计划地覆盖 Consent / 拒绝授权，建议先准备一个 `auto_approve=0` 的测试客户端（或明确约定清除授权记录的操作）**。
2. **Passkey / MFA**：需要真实设备或可用的 TOTP 凭据组合，本轮未演练。
3. **第三方登录**：需要可用外部 provider 凭据，本轮未演练。
4. **交互过期与恢复**：Phase 4A 已演练（见上一节），本轮未重复；Phase 5 的"多实例 Redis 并发"仍未做。

## 7. 验证矩阵

| 场景 | 必验内容 |
| --- | --- |
| 多应用同租户 | 相同租户页面能区分不同 `interaction_id`，完成后回到各自应用回调 |
| 交互失效基础行为 | 页面不直接跳转 BFF；不可恢复时提示返回原应用 |
| 超时自动恢复 | 由可信原请求返回原 Client；验证 state 后最多重启一次，延续 return path 与重试预算 |
| 恢复拒绝与并发 | 已消费、拒绝、取消、未知 ID、绑定不一致、并发 recover / callback 重放不能自动重试或重复签发 |
| 恢复 TTL 与新事务 | 覆盖交互、恢复记录及客户端 state 的不同到期组合；新 state、nonce、PKCE 不复用 |
| SSO 恢复策略 | 分别验证有效 / 无效 SSO、prompt=login、max_age、MFA 和 Consent；不能借恢复绕过策略 |
| 页面拆分 | `/tenant/master/auth/login` 与普通租户认证页共用通用运行时，但不引用管理端状态 / BFF 工具 |
| 租户不一致 | 页面租户与交互租户不一致时 fail-closed |
| 未登记 Client | 不生成交互页，不泄露租户 / 应用存在性 |
| 注册 | 无事务、跨租户、策略关闭、验证码过期或重放均失败 |
| 找回密码 | 只能修改事务绑定的已验证主体 |
| 管理入口 | 仅管理端页面调用；回调、Cookie、CSRF、退出和租户切换正常 |
| 上下文隔离 | BFF Cookie 不影响 OAuth 交互；SSO 退出不依赖 BFF；外部 Bearer 不读 Cookie |

> 2026-10-11 Phase 4A 本地演练对本矩阵的恢复相关四行（超时自动恢复、恢复拒绝与并发、恢复 TTL 与新事务、SSO 恢复策略）
> 给出如下结论：可信超时 → 出口 A → BFF 重发一次 → 重新评估策略 → 完成登录回到原应用（真实浏览器 + 真实 Redis 验证）；
> 拒绝 / 未知 ID / CSRF 失配 / 重复令牌 / 预算用尽 → 出口 B 或按普通新授权继续，不重试；新事务 state / nonce / PKCE
> 与旧事务不同（Redis 中可见新旧 material 差异）；框架侧另有并发（同一令牌 8 并发仅一方成功）与 TTL 组合单测。
> 多实例 Redis 并发与目标环境验收仍未做。

建议命令：

```bash
# apollo-user-center，Java 8
mvn -pl authorization-server -am test
mvn -pl user-web-bff -am test

# spark-user-web
pnpm type-check
pnpm build
```

涉及指定测试时按新增类名使用 `-Dtest`，并确认反应堆和 Surefire 配置。测试命令不能替代真实浏览器和真实存储验收。

## 8. 风险与缓解

| 风险 | 缓解 |
| --- | --- |
| 前端同工程导致请求钩子误用 | 拆分请求模块，用测试锁定租户认证页不调用 `/bff/**` |
| 前端边界调整误改 BFF 契约 | 保留 `/api/bff/**` 与原回调登记，回归登录、回调、退出和管理代理 |
| 交互信息不足导致前端猜测应用 | 失效时只提示回原应用；自动恢复必须先完成服务端设计评审 |
| 注册 / 找回密码缺少事务 | Phase 3 先定义状态机和可信上下文，再开放页面操作 |
| 管理端 Cookie 与认证页面同域干扰 | 保持 Cookie 名称、Path、Domain 和路由认证方式隔离，浏览器验收覆盖共存场景 |
| 请求模块隔离影响管理端调用 | 保持 `/admin/**` 到 `/bff/admin/**` 的现有映射，验证 Cookie 与 CSRF |

## 9. 完成标准

- 管理端与租户认证页的请求边界、路由矩阵和错误恢复行为有测试锁定。
- 租户认证页无法通过公共恢复路径进入 `master` BFF 登录。
- 注册和找回密码具备服务端事务、租户绑定和防重放能力。
- 多租户、多应用端到端验收通过，授权结果始终回到原应用。
- 文档、代理示例、Client 登记和部署清单与实际路径一致。

交互自动恢复完成标准：5.5 的错误与 TTL 契约明确，Phase 4A 的服务端、真实 Redis 并发及浏览器回归通过；自动恢复仍不可用时保持安全降级。

## 10. OIDC 退出专项跟踪

租户初始化应用配置同步纳入退出专项：默认两个服务端 Client（PC、H5），各自填写应用名称、描述、首页、登录回调及注销回调。应用名称由用户填写，默认不自动追加 PC/H5；通过表单分组区分入口，详见专项 3.1 节。

- [ ] [OIDC 客户端退出与管理端退出落点专项](026-oidc-rp-initiated-logout-plan-20261009.md)：已实现、待环境验收（2026-10-09；2026-10-15 回填为代码已落盘）。SparkIAM 双线、BFF `POST /bff/logout-oidc` 与独立 callback、固定中立的公开 `/signed-out` 和用户主动重新进入已实现；简化版取消 start/result/receipt，本地验证见专项记录；保留 `/api/bff/**` 契约。真实 SSO / Token、配置登记和 PC/H5 资源隔离验收未完成，保持未勾选。

专项实现并完成规定验收后，在此勾选完成并回填完成日期、提交与证据；本地实现完成但环境未验收时保留未勾选并注明实际进度，不因此将整个边界计划标记完成。

## 11. 与落点方案的对齐、本轮决策与缺口（2026-10-11）

### 11.1 落点方案落地后已具备的前置条件

| 本计划要求 | 现状（证据） |
| --- | --- |
| §5.2 交互失效不得跳 `/bff/login`，提示返回应用 | 两层：前端 `LoginForm.vue` 的 `interactionUnavailable → 「登录请求无法继续」`；服务端落点失败 302 到 `/auth/error` 受控异常页 |
| §7 未登记 Client 不生成交互页 | 满足，且由裸 500 收敛为受控 `400 invalid_client`（无 `WWW-Authenticate`） |
| §5.2 / §5.4 交互接口面 | `GET /oauth/interactions/{id}`、`GET /{id}/totp/enrollment`、`POST /resume`、`POST /deny`、`POST /social/authorize`、`GET /social/callback` |
| Phase 0 / Phase 2 命名与请求层防护 | `startManagementAuthorization`、`toManagementApiUrl`、`isManagementBffRoute` 已就位；`views/oauth/**` 与 `utils/oauth-interaction.ts` 不引用 BFF 模块 |
| §4.3 四类上下文隔离 | 边界清晰；BFF 退出的配置契约（end-session / post-logout-redirect）已并入落点方案 Nacos 配置 |

### 11.2 需要修订的口径

1. **`/auth/error` 纳入请求矩阵与页面拆分表**：它是公共、匿名、非管理端页面，落点方案要求每个登记前端都实现，且不得引用 BFF 会话工具与管理端 Store。**2026-10-11 已落地**：§5.1 请求矩阵与 §5.2 页面拆分表已补 `/auth/error` 与 `/tenant/{tenant}/auth/logout-confirm`，并由边界门禁断言。
2. **两类「失效」必须区分**：①落点解析失败（绑定未发布 / 前端未登记 / 映射缺失 → `temporarily_unavailable`，配置类，不进入自动恢复）；②交互失效（超时 / 已消费 → `invalid_interaction`，会话类，Phase 4A 的目标场景）。
3. **「同工程两模块」表述已过时**：租户认证页与后续 `platform-web` 是两个前端工程，契约由登记表 + `contract-version` 约束；租户认证运行时必须**前端无关**——管理端恒由 `spark-user-web` 承载，其它租户由 `tenant_interaction_frontend` 绑定决定走哪个前端。
4. **Phase 5 不需要两个前端**：`platform-web` 是纯渲染前端，租户与应用在创建 `interaction_id` 时已由服务端确定，因此"≥2 租户 × ≥2 应用"在单前端上即可验收，阻塞项是**测试数据**（应用可共享）而非第二个前端。
5. **Phase 4 需放开 `prompt=consent`**：原先 `BffController` / `BffAuthenticationApplicationService` 仅允许 `prompt=login`，其余值 400，导致 Consent 与拒绝授权场景无法受控触发。**2026-10-11 已落地**：白名单收敛为 `{login, consent}`，其余取值仍 fail-closed，复用同一条受控登录事务（§6 Phase 4 进度）。

### 11.3 本轮决策（2026-10-11）

| 议题 | 决策 |
| --- | --- |
| 注册 / 找回入口语义 | **租户级事务**：用户在各租户内隔离、应用共享，公开入口只按租户策略校验，不做应用级注册 / 找回策略；应用级差异不进入该链路 |
| `prompt` 白名单 | 放开 `prompt=consent`（与 `prompt=login` 并列），其余取值继续 fail-closed |
| 恢复重试预算的存储与仲裁 | **复用已有机制，不新建预算存储**：预算字段并入恢复记录本身（框架侧，随记录一次性消费与 TTL 到期），因此对 BFF 与第三方 Client 都成立——Client 只负责按返回结果重新发起，不自行计数；仲裁由恢复记录的一次性原子消费承担；多标签竞争失败方走安全降级页 |
| `masterTenant` 分支的替代落点 | 展示差异由**服务端交互视图 + 租户策略 / 品牌配置投影**提供，不以租户身份参与前端安全编排；不新增 JSON 配置文件（避免第二事实来源）；`isMasterTenant` 仅可作为纯展示 preset，并由测试禁止其进入安全编排 |
| 目标环境准备 | 不写死在本文档：每次环境发布前单独确认 Nacos、Client 登记、反代 / Cookie 域与证书 |
| 多前端承载 | 管理端恒用 `spark-user-web`；业务租户经 `tenant_interaction_frontend` 绑定决定承载前端，`platform-web` 只渲染、无管理职责 |

### 11.4 前置条件状态（2026-10-11 重排：已完成 / 仍待补齐）

#### 11.4.1 已完成的前置条件

| 前置条件 | 状态与证据 |
| --- | --- |
| 框架能力清单（`spark-iam/docs/21-interaction-lifecycle-and-recovery-capabilities.md`） | **C1–C6 已实现**（两条发行线）：分类、恢复记录、原子一次性消费、终态联动写入、TTL、观测与审计 outbox；实现落点与 Redis 键见该文 §21.8，配置键 `spark-iam.authorization-server.web.interaction-recovery-ttl`（未配置即不启用恢复） |
| 错误契约 ADR（`spark-iam/docs/adr/0004-interaction-recovery-error-contract.md`） | **Accepted（2026-10-11）且已实现**：公开面只用标准码（可恢复超时 → `temporarily_unavailable`，语义借用并已声明）；**两段式**恢复——`GET /oauth/interactions/{id}/recovery` 只读提示（顶层导航、303、无副作用），消费发生在原 Client 校验 state 后携带一次性 `recovery_token` 的重启请求上；分类不可由宿主替换；BFF 链路最多自动重启一次。实现期澄清与本地验证矩阵见 §22.6 |
| TTL 契约与采纳取值 | 启动期由 `BffRecoveryTtlContractValidator` 按**三条关系** fail-closed 校验（`recovery ≤ state`、`state > interaction`、`interaction + recovery ≤ state`）；本地采纳 `interaction-ttl=2m` / `interaction-recovery-ttl=3m` / `bff.state-ttl=10m`（§6 Phase 4A） |
| 边界断言可执行化 | **2026-10-11 完成**：`spark-user-web/scripts/check-oauth-boundary.mjs`（静态 import 断言 + 静态请求目标断言 + 可选真实浏览器 `/api/bff/**` 网络断言，已接入 `lint:check`）与 `src/views/oauth/oauth-boundary.spec.ts`（登录 / Consent / 附加验证与 MFA 绑定 / 注册 / 找回密码页面 + 租户认证路由模块逐项断言） |
| Phase 4 `prompt=consent` | **2026-10-11 完成**：白名单 `{login, consent}`，其余 fail-closed，复用同一受控登录事务（§6 Phase 4） |

#### 11.4.2 仍待补齐

| 缺口 | 说明 |
| --- | --- |
| `platform-web` 渲染契约 | 只读交互、无 BFF / 管理接口、错误页 `/auth/error`、`contract-version` 一致；交付后补跨前端验收维度 |
| 目标环境发布与验收 | Nacos 配置、Client 登记、反代 / Cookie 域、证书按每次环境发布前单独确认，不写死在本文档 |
| 多实例 Redis 并发演练 | 框架侧已有“同一令牌 8 并发仅一方成功”的单测，真实多实例 Redis 并发仍未演练 |
| Phase 5 端到端与测试数据 | 本地数据已具备 ≥2 租户 × ≥2 应用（2026-10-11 核对，见 §6 Phase 5）；仍待 Consent 可见性口径（`auto_approve` / 授权记录）、Passkey / MFA、第三方登录与全场景浏览器验收 |
| 框架与宿主同批发布 | spark-iam 的框架行为变化（C1–C6、恢复端点消费）必须与 Apollo 同批发布，发布节点另行确认 |
