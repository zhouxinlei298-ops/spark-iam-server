# OIDC 客户端退出与管理端退出落点实施计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
>
> **2026-11-10 补充**：退出确认策略与标准参数已按 [054](054-standard-oidc-logout-plan-20261110.md) 收敛——
> BFF 现在携带服务端保存的 `id_token_hint`，`CONFIRMATION_NOT_REQUIRED` 的 client 可免确认，
> 自定义 `logout_intent`/票据机制已删除。本页关于「不带 hint、必须确认」的描述只适用
> `CONFIRMATION_REQUIRED` 的 client；确认事务、回调与 `/signed-out` 落点契约不变。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

日期：2026-10-09
状态：已实现、待环境验收（2026-10-09；2026-10-15 回填：代码已提交，不再标注为“本地未提交改动”）
关联：[租户认证与管理端边界计划](025-tenant-auth-management-boundary-plan-20261007.md)

## 1. 目标与规范

补齐 SparkIAM OIDC Client 的 RP-Initiated Logout 能力，由 Apollo BFF 管理退出事务。管理端最终进入独立公开页面 `/signed-out`，用户明确点击后通过 `/api/bff/login` 重新进入。保持浏览器 `/api/bff/**`、后端 `/bff/**` 契约。

本任务依据 OpenID Connect RP-Initiated Logout 1.0，不是 OAuth 2.0 / OAuth 2.1 必备端点修复。Token 撤销另遵循 RFC 7009，不能代表认证中心 SSO 已退出。

规范：https://openid.net/specs/openid-connect-rpinitiated-1_0.html

### 1.1 管理端退出范围

管理端“退出登录”定义为：退出当前管理端 BFF 会话、尝试撤销该会话关联的 Token，并请求退出当前浏览器的认证中心 SSO。本地清理与远端调用分别验证，公开页固定展示中立文案，不将操作描述为“所有应用 / 所有设备全部退出”。

| 对象 | 处理范围与结果要求 |
| --- | --- |
| 当前管理端 BFF Session / Cookie | 删除当前会话并清理 Cookie，阻止继续使用该会话访问管理 API |
| 当前会话关联 Token | 通过 revocation endpoint 尝试撤销；实施时确认 Refresh Token、Access Token 及同授权关联 Token 的实际撤销范围，不能仅凭请求成功推断全部失效 |
| 当前浏览器认证中心 SSO | 通过 end-session endpoint 请求退出，独立验证回调；公开页不宣称远端成功 |
| 其他业务应用本地 Session | 本专项不保证清除；需要另行实现或评估 Front/Back-Channel Logout |
| 其他浏览器 / 设备会话 | 本专项不保证撤销；“退出所有设备”属于独立会话治理能力 |

revocation endpoint 和 end-session endpoint 必须分别使用：前者撤销 Token，后者处理浏览器 SSO；post_logout_redirect_uri 仅选择已登记的退出回调，不能替代上述操作。先准备退出事务及必要信息，再清理会话，避免提前丢失发起 OIDC Logout 所需材料。

当前 Token 撤销使用 revokeQuietly，失败不阻止本地会话删除；后续 /oauth/logout 失败时也不能宣称 SSO 已结束。本地退出与 Token 撤销异常通过现有审计 / 告警跟踪；公开页面始终使用中立文案，不呈现 Token 或 Provider 成功状态。远端失败不得恢复已删除的本地会话，也不得自动重新登录。

## 2. 实施前基线与原能力缺口

以下保留实施前盘点；当前简化实现与验证结果见第 8、9 节及实施契约。

- `POST /bff/logout` 删除 BFF Session、尝试撤销 Token、清理 Cookie，返回 204；不负责重定向。
- 前端在本地退出后通过 `startEndSession()` 无参数导航 `/api/oauth/logout`，最终使用认证中心默认退出落点。
- 服务端 `RegisteredClient.postLogoutRedirectUris` 已消费 `sys_application_client.logout_redirect_uri`，支持登记地址精确校验。
- 当前 SparkIAM 基础 `OAuth2ClientRegistration` 已有 `endSessionEndpoint`，`OAuth2ClientSettings` 与 assembler 已有对应字段和装配。实施前复核当前源码、Boot2/Boot3 和 Redis 注册序列化，复用现有定义，不另建重复端点配置。
- 装配入口为 `spark-iam.oauth2.clients.<registrationId>.end-session-endpoint`；当前 assembler 仅调用 `client.getEndSessionEndpoint()`，未像 authorization/token/JWKS 端点一样从 Discovery 提供回退。Apollo 仓库本次搜索未发现该属性的配置，外部 Nacos 生效值尚未核查，因此不能认定运行中的注册对象已具备退出端点。L0/L1 须核对实际注册来源及生效值，补齐显式配置或 Discovery 解析与装配测试；浏览器访问的 end-session 地址必须使用对外可达 URL，不使用服务端回环地址。
- 本次静态检查未找到客户端 `postLogoutRedirectUri` 配置和完整 RP Logout 构造链；BFF Session 未检索到显式 ID Token 字段，需确认 Token Response 是否持有可安全使用的 ID Token，不能假设已有。
- 授权服务器现有客户端识别及 ID Token hint 验证需要按 RP-Initiated Logout 规范核查，不能以已有精确 URI 匹配认定完整符合性。

## 3. 职责和配置

| 所有者 | 职责 |
| --- | --- |
| SparkIAM Client | 通用退出回调配置、端点解析、退出请求值对象及 URL 构造、安全参数验证；复用协议参数定义 |
| SparkIAM Provider | Logout 参数解析、Client 绑定、hint 验证、回调精确匹配、SSO 退出与错误响应 |
| Apollo BFF | 用户退出意图、短期退出事务、浏览器绑定、Cookie/Session 清理、回调验证、产品落点 |
| Apollo Web | 调用受 CSRF 保护的退出入口，执行浏览器顶层导航，展示 `/signed-out`，用户主动重新登录 |

客户端 `post_logout_redirect_uri` 由服务端受管配置定义，并与该 Client 的 `sys_application_client.logout_redirect_uri` 登记一致。Provider endpoint 与 RP callback 分别建模，分别采用现有配置层的 `end-session-endpoint` 与新增 `post-logout-redirect-uri`。BFF 不读取 Provider 内部 RegisteredClient / 数据库获取配置。

受管退出回调为 `${web-issuer}/api/bff/logout-callback`。退出回调与登录 `/api/bff/callback` 分开。认证中心全局默认落点保持中立，不绑定管理端 `/signed-out`。

### 3.1 租户初始化的 PC / H5 应用配置

租户默认创建两个独立的服务端 OAuth Client，分别用于 PC 和 H5，二者菜单与资源授权范围独立。PC/H5 是应用入口和资源范围维度，H5 不按公共 SPA Client 初始化。

向导以“PC 应用”“H5 应用”两组表单区分入口，每组提供以下字段，并透传到预览、应用保存及 Client 登记，后续独立应用创建和编辑沿用相同契约：

| 字段 | 填写规则 |
| --- | --- |
| 应用名称 `appName` | 用户自行填写；默认名称不自动追加 PC/H5，分组标识不写入名称；用户可自行在名称中添加 PC/H5 |
| 应用描述 | 用户自行填写，可自行说明 PC/H5 用途；核对现有 `describe` 字段并沿用对应契约 |
| 应用首页 `appUrl` | 分别填写 PC、H5 的访问入口 |
| 登录回调 `redirect_uri` | 启用 Authorization Code 时必填，登记实际服务端回调地址 |
| 注销回调 `logout_redirect_uri` | 启用 OIDC 退出后返回时必填，登记该 Client 实际退出回调 |

两个应用使用独立 appId/client_id、凭证及资源授权关系，不从名称或描述推断 PC/H5 身份。移除 `appUrl` 隐式复制为登录/注销回调的初始化规则；现有登记值保留，另行核对修正。服务端复用统一 URI 准入校验，认证流程使用 Authorization Code + PKCE S256。apollo-auth 必须根据可信 Token / 服务端会话的应用上下文执行菜单与资源权限校验，不能仅信任前端 appId。

实施与验收需覆盖两个应用名称、描述及三类地址在向导输入、预览、保存和详情中的一致性；验证不同菜单资源范围及跨应用访问拒绝。相关 DTO、模板和默认值在实施前核对，不预先假设新增数据库列。

## 4. 运作机制

简化版退出流程时序图：[可编辑 Draw.io](../diagrams/process/oauth/oidc-rp-initiated-logout/oidc-rp-initiated-logout-sequence-20261009.svg) · [PNG 预览](../diagrams/process/oauth/oidc-rp-initiated-logout/oidc-rp-initiated-logout-sequence-20261009.svg)。该图描述 `logout-oidc` 发起与 `logout-callback` 回跳。当前接口、安全决策与验证边界以[实施契约](027-oidc-rp-initiated-logout-contract-20261009.md)及以下步骤为准。

1. 用户明确点击退出；BFF 在有效会话及 CSRF 验证后，从可信 registration 获取 Client、endpoint 和 callback。
2. 在删除会话前创建短期退出事务：只存储高熵 state、浏览器绑定和 TTL。退出地址从受管 registration 构造，不把身份、Token 或返回地址写入事务。
3. BFF 使用无 hint 请求，Provider 显式确认用户退出意图。Provider 对其他 Client 提交的 hint 验证签名、issuer、audience 和退出专用时间语义，不将其作为当前 SSO 自动退出证明。
4. 清理本地 BFF 会话并撤销适当 Token，浏览器顶层进入 Provider end-session endpoint，携带 client_id、post_logout_redirect_uri、state。
5. Provider 验证 Client 与回调，处理必要的用户确认并执行 SSO 退出，再按规范返回原 Client 登记回调。
6. BFF 回调不依赖登录 Session；验证退出 state、浏览器绑定、TTL，原子消费后只导航固定 `/signed-out`。
7. `/signed-out` 不加载 interaction、不读取用户 Store、不调用 session 初始化、不自动授权。用户点击“登录管理后台”才发起新 BFF 授权事务。

OIDC 允许 ID Token hint 作为专用退出参数，本场景需与项目关于敏感 Token 的一般约束协调：最小化暴露，禁止写日志、业务响应及文档实例，设置适当 Referrer-Policy/no-store，评估顶层 POST 支持。字段不进入前端持久化存储。采用 client_id 且无 hint 时须按规范审查 Provider 识别和确认行为，不能将 client_id 本身视为退出身份凭据。

## 5. HTTP 契约与失败处理

退役原 `POST /bff/logout`。新增受会话和 CSRF 保护的 `POST /bff/logout-oidc`：保存独立回调 state 后复用本地退出，返回 `{logoutUri}` 供前端顶层导航；回调 state 保存失败时也强制本地退出并返回固定 `/signed-out`。`GET /bff/logout-callback` 不依赖登录会话，以独立浏览器绑定验证并原子消费 state，再导航固定公开页。移除旧版 prepare/start/result/receipt，不复用登录 state 或 interaction。

不把异步 HTTP 请求中的 302 当作浏览器顶层导航，不通过任意前端 return URL 选择落点。检查 SameSite Cookie 与 GET/POST 回调兼容性，跨域多节点下验证退出绑定 Cookie 生命周期。

| 情况 | 行为 |
| --- | --- |
| BFF 会话已不存在 | 可执行本地幂等退出，展示中立状态；无法识别原 Client 时不伪造全局退出事务 |
| Provider 不可用 / 用户取消确认 | 本地退出仍生效，提示认证中心退出未确认，不自动登录 |
| state 缺失、过期、重放、浏览器不匹配 | 拒绝关联完成，导航固定中立页，不展示“全局退出成功” |
| 重复点击 / 并发 callback | POST 校验有效会话，独立 state 在 callback 原子消费，不产生循环 |
| Token 撤销失败 | 本地删除仍生效，撤销告警脱敏记录，公开页不报告成功结果 |

公开页面在回调、直接访问和刷新时均使用固定中立文案，例如“当前已离开管理后台”；不提供退出结果查询，不宣称所有业务应用 Session 都已结束。全局退出不等于所有 RP 会话自动清除，其他 RP 通知属于另行评估的 Front/Back-Channel Logout 范围。

## 6. 实施阶段和验收

| 阶段 | 工作 | 完成条件 |
| --- | --- | --- |
| L0 | 规范与现状核查，确定 hint、配置和 HTTP 契约，审查 Provider 识别逻辑 | ADR/契约、失败语义、受管配置与清理顺序明确 |
| L1 | SparkIAM Client 配置、装配、请求构造；核对 Provider 规范缺口 | Boot2/Boot3 配置、模型、注册缓存与协议负例通过 |
| L2 | Apollo BFF 退出发起与独立 callback | CSRF、浏览器绑定、TTL、原子消费、异常清理与多节点行为通过 |
| L3 | Web `/signed-out` 与退出调用，解除 LoginForm 的 BFF logout notice 耦合 | 公开守卫、无自动登录、用户点击重新进入和前端检查通过 |
| L4 | Client 回调登记和部署配置、真实浏览器与 Redis 验收 | 精确回调、多环境、SSO Cookie 清理、并发/重放与失败状态证据齐全 |

测试覆盖：合法/未登记 callback、Client 与 hint 不一致、签名/issuer/audience 错误、规范允许的过期 hint 处理、无 hint 确认行为、SSO 不存在、state 的所有负例、Provider 中断、SameSite、双标签及两节点回调竞争。确认退出后不会自动进入 `/bff/login`，再次登录仍遵循新授权请求及 SSO/MFA/Consent 策略。

退出范围验收：分别验证本地 Session 删除、Token 撤销实际传播范围与 SSO Cookie / 会话清理；注入撤销失败及 Provider 不可用，确认本地仍保持退出且页面不虚报远端成功。验证其他应用本地会话及其他设备的实际行为，避免用当前浏览器退出结果声称全量注销。

执行前加载各仓库最新 AGENTS.md；Java/Spring 任务先加载 java-development-guide。SparkIAM 与 Apollo Boot2 使用 Java 8，Boot3 使用 Java 21；按实际影响模块选择 Maven 测试，不并行写同一 target。Web 执行定向 Vitest、`pnpm type-check` 和 `pnpm build`。单测/构建、真实 Redis、浏览器、目标环境发布分别记录。

数据库已有 logout_redirect_uri，优先复用，不预先新增表或迁移编号。调整 Client 登记前做环境预检与备份，实际数据库变更、发布或推送另需明确授权。先部署 callback 支持再启用退出配置；回退停止新流程并保留有效短期事务处理，恢复旧入口时明确其默认落点限制。

## 7. 状态跟踪与父计划回填

- [x] L0 规范 / 契约完成（本地实现与验证）
- [x] L1 SparkIAM 能力及双线验证完成（本地实现与验证）
- [x] L2 BFF 退出事务与回调完成（本地实现与验证）
- [x] L3 前端退出页面完成（本地实现与验证）
- [ ] L4 目标环境及真实退出验收完成
- [ ] PC/H5 两个服务端 Client 的初始化表单、名称/描述/首页/回调透传与资源隔离验收完成

全部验收通过后，将本专项状态标记“已完成”，填写完成日期、涉及仓库与提交、验证证据和限制；同步在父计划“OIDC 退出专项”条目勾选完成并链接本记录。仅代码或本地测试完成时写“已实现、待环境验收”，不将父计划整体标记完成。当前代码已实现，未完成的是目标环境验收与发布。

## 8. 实施结果与验证证据（2026-10-09）

涉及独立仓库：`spark-iam`、`apollo-user-center`、`spark-user-web`、`apollo-auth`。2026-10-15 回填：代码已落盘，提交状态以各仓库为准；本轮无新增数据库变更。实际契约、配置示例和目标验收清单见[实施契约](027-oidc-rp-initiated-logout-contract-20261009.md)。

- L0：依据 RP-Initiated Logout 1.0 §2 确定无 hint 的 BFF 请求和 Provider 显式确认；Client ID 不作为用户凭据。正常 Token 验证保持拒绝过期，退出 hint 校验仅放宽 exp。
- L1：受管退出回调、Discovery 端点回退、注册缓存和请求构造已实现；Boot2 / Java8 的 126 项与 Boot3 / Java21 的 85 项定向 Maven 测试通过，涵盖确认、重放、浏览器绑定和 Client 不匹配负例。
- L2：简化为 logout-oidc/callback、CSRF 和独立浏览器绑定，原本地退出与 prepare/start/result/receipt 已移除；BFF 模块 146 项测试通过（144 执行、2 既有跳过）。包含隔离 Redis 的真实集成测试，验证两连接原子消费和会话删除后更新不能复活；这不等价于两个完整实例的部署验收。
- L3：公开 `/signed-out`、主退出入口及 LoginForm 解耦完成；简化版 14 项前端测试、定向 ESLint、类型检查与生产构建通过。本地浏览器验证公开页直接访问及中立文案；未执行真实登录退出链路。
- PC/H5：初始化表单和预览透传名称、描述、首页及两类回调；实际生成两个独立 server 应用。Auth 登录记录冻结应用绑定，后续资源请求拒绝 Header 跨应用选择；相关 7 项测试通过。真实独立菜单数据和业务 API 权限仍待环境验收。

L4 保持未完成：需核对 Nacos 生效值、精确回调登记、TLS / Cookie、Provider 集群 Session、真实 SSO 清理、Token 撤销范围及 PC/H5 资源隔离。callback 返回只证明受绑定的流程返回，不替代 SSO Store / Cookie 的实测，也不表示全部应用和设备退出。

## 9. 简化版改造记录（2026-10-09）

- 发起接口收敛为 `POST /bff/logout-oidc`，响应 `{logoutUri}`；原 `POST /bff/logout` 退役，本地清理复用原内部服务，先删除会话及 Cookie，再撤销 Token。
- 保留无登录会话可访问的 callback，取消 start/result/receipt；存储只保留一次性 state、浏览器绑定及 TTL。
- `/signed-out` 固定中立文案，不请求结果、不自动登录；其他应用不需要实现结果凭据机制。
- 按本机 `GoogleStyle.xml` 对显式专项清单中的 61 个 Java 文件格式化，补齐新增类型与方法注释、参数 / 返回值说明和协议链接；未对整个仓库批量格式化。
- 本轮验证：SparkIAM Boot2 126 项、Boot3 85 项、Center BFF 模块 146 项（144 执行、2 既有跳过）+ 27 项 Center、Auth 7 项测试通过；Center 包含两项隔离 Redis 实测，前端 158 项测试、定向 ESLint、类型检查和生产构建通过。旧版本地接口的测试已替换为本轮发起 / callback、存储失败、缺失配置和浏览器绑定 / 重放负例。
- 目标环境验收继续保持未完成；本轮未执行更新后页面的真实登录退出端到端验收。
