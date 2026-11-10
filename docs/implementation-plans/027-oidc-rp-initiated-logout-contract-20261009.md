# RP-Initiated Logout 实施契约与环境验收

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
>
> **2026-11-10 补充**：BFF 退出请求改为标准四参数（`client_id` / `id_token_hint` /
> `post_logout_redirect_uri` / `state`），见 [054](054-standard-oidc-logout-plan-20261110.md)。
> 下文「不传 ID Token hint、Provider 必须显示确认页」只对 `CONFIRMATION_REQUIRED` 的 client 成立；
> 回调端点、事务 Cookie、撤销顺序与网关放行要求不变。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

日期：2026-10-09。状态：已实现并通过本地定向验证，目标环境未验收；2026-10-15 回填：`spark-iam` 侧退出能力已提交，其余仓库提交状态按各仓库核对。

## 规范、角色与安全决策

依据 [OIDC RP-Initiated Logout 1.0](https://openid.net/specs/openid-connect-rpinitiated-1_0.html) §2 和 [RFC 7009](https://www.rfc-editor.org/rfc/rfc7009)。Apollo BFF 是 RP；SparkIAM Provider 拥有 SSO 生命周期。BFF 只通过标准 HTTP 端点请求 Provider，不读取 Provider 注册数据库或 SSO Store。

本次 BFF 使用 `client_id`、受管 `post_logout_redirect_uri` 和独立高熵 `state`，不传 ID Token hint。公开 Client ID 不是用户退出凭据，因此 Provider 必须显示确认页。确认凭据绑定当前 Provider HTTP Session、原请求材料和五分钟有效期，并一次性消费。原有无确认退出行为调整为先确认；确认失败不清理 SSO、不执行未登记回调。外部确认页同时接收一次性 token 和公开 `client_id`，后者仅用于页面解析；已消费、过期或不匹配的确认材料再次通过 `AuthorizationInteractionPageResolver` 解析页面，命中租户页时重定向到不含 token 的租户确认页并展示失效提示，缺少可信 client 或前端未承接时不下发外部页面地址，确认失败保持协议 `invalid_request`。无有效 token 的确认页只提供用户主动返回应用的动作，不自动登录或自动重试。Controller 不再持有 `logoutConfirmationPage`。Provider 的 HTTP Session 必须由部署提供可靠浏览器绑定；集群需要 Session 复制或粘滞路由，尚未在目标环境验证。

Provider 仍接受 hint。JWT 退出校验仅放宽 `exp`，保留签名、issuer、其他配置声明和未来时间校验；与正常 Token 验证分开，正常资源 Token 仍拒绝过期。Client ID 必须匹配 audience/authorized party；未提供 Client ID 时从已验证的单一 audience/authorized party 推导。即使 hint 已验证也要求用户确认，不以未核实的当前/最近 SSO 关联推断自动退出。自定义 TokenVerifier 默认保留原严格验证，必须显式实现退出校验才能接受过期 hint。不得记录 hint、Token、退出凭据或完整带查询参数的协议 URL；反向代理应屏蔽退出协议查询日志。

## HTTP 契约（简化版）

- `POST /bff/logout-oidc`：有效 BFF 会话 + `X-CSRF-Token`。先从服务端受管 registration 构造 Provider 退出地址并保存独立回调 state，再复用本地退出服务删除 BFF Session、Cookie，随后尝试 Token 撤销；返回无业务包装的 `{logoutUri}`，前端执行顶层导航。配置缺失或回调存储失败时，仍删除本地会话并返回固定 `/signed-out` 地址。
- `GET /bff/logout-callback`：允许无登录会话访问，以独立 state、HttpOnly 浏览器绑定、TTL 和原子消费验证回调。所有分支导航固定 `/signed-out`，无有效绑定时不生成成功声明，不接受任意 return URL。
- `/signed-out`：公开页面，固定中立文案，不查询退出结果，不读取登录 Store、不请求 interaction、不初始化 BFF Session、不自动授权；只有用户点击才调用 `/api/bff/login`。

原本地 `POST /bff/logout` 与旧准备 / 启动的两阶段导航一并退役；不提供 `logout-prepare`、`logout-start`、`logout-result` 接口，不创建 result / receipt 记录或结果 Cookie。旧接口只存在于本次未发布实现中，不保留兼容入口。

退出事务只保存随机 state、随机浏览器绑定和五分钟有效期，不保存 Token、用户信息、返回地址或退出结果。Cookie 为 HttpOnly / SameSite=Lax / Path=/，生产 Secure 且使用 `__Host-`。回调状态 Cookie 按事务区分；Redis 单键 Lua 只有在浏览器绑定匹配时才删除，错误浏览器、重放、过期均返回未消费。内存模式仅适合单实例。刷新、租户切换和会话元数据更新只原子更新仍存在的 Session，防止退出后恢复。

OIDC 退出复用 `BffSessionApplicationService.logout`，统一先删除 Session、清 Cookie，再尝试撤销 Token 并保留原审计行为。撤销沿用当前受管 BFF revocation client：优先 Refresh Token，缺失时 Access Token。撤销异常不恢复本地 Session。远端请求被接受不能证明所有关联 Token、其他 RP 本地 Session 或设备已失效；实际范围仍需目标环境验证。

Provider 不可达、用户取消或发起 POST 已成功但浏览器未执行导航时，本地退出仍生效，SSO 可能保留；用户可直接访问 `/signed-out`，该页不会自动登录或宣称 SSO / Token 全部退出成功。callback 返回只证明受绑定的流程返回，不替代 SSO Store / Cookie 实测。

网关或统一鉴权入口必须允许匿名访问 `GET /bff/logout-callback` 和公开 `/signed-out`；`POST /bff/logout-oidc` 必须由 BFF 会话及 CSRF 保护。Center 的 BFF Filter / SecurityFilterChain 已按该边界装配，外部网关生效配置尚未验收。

## 其他应用接入边界

result / receipt 并非 OIDC 标准要求，其他应用无需实现。只退出本应用时清理自身会话即可；需要同时请求认证中心退出时，应用清理本地会话后让浏览器导航到受管 end-session endpoint，并使用精确登记的退出回调。需要关联回调的应用保留独立、短期、浏览器绑定的一次性 state；退出落点应公开且不自动重新授权，不共享管理中心的 BFF 接口或 Cookie。

## 部署配置与登记

在现有 BFF registration 下增加：

```yaml
spark-iam:
  oauth2:
    clients:
      master:
        end-session-endpoint: ${server-issuer}/oauth/logout
        post-logout-redirect-uri: ${web-issuer}/api/bff/logout-callback
```

`end-session-endpoint` 必须浏览器可达，不能使用服务端回环 URL。显式值优先；退出回调已配置但端点缺失时，assembler 可从 Discovery 的 `end_session_endpoint` 回退。当前仓库生效注册由外部 Nacos 管理，本次未读取或修改目标 Nacos，不能确认上述值已生效。先发布 callback 支持，再由环境负责人核对并登记精确退出回调到现有 `sys_application_client.logout_redirect_uri`，再启用 RP 配置。没有新增表、SQL 迁移或执行数据库变更。

PC/H5 初始化仍以 `pc`/`wap` 对应模板分组，但实际保存为两个独立 `server` 应用；预览由 `bootstrapGroup` 保留分组。名称原样采用用户输入，不拼接租户、PC/H5。描述、首页、登录/注销回调分别透传；各自生成 appId 和服务端凭证。新应用回调不再从首页隐式复制，使用现有字段和 Client 准入校验。已有登记值不批量改写。

`apollo-auth` 登录记录冻结受管 Client 的应用、注册、租户和终端上下文；后续菜单资源查询从服务端按 Token 恢复这些绑定，并拒绝跨应用/跨租户 Header。旧登录缓存缺少绑定时需要重新登录，不能回退自由 Header。两个应用的菜单配置仍需环境负责人分别设置并验证；本次不写数据库资源数据。

## 待环境验收

1. Nacos 生效 registration、外部 issuer、Discovery、精确回调登记和 TLS/代理日志脱敏。
2. 实际登录后退出，分别确认 BFF Session/Cookie、撤销传播范围、SSO Store/Cookie；不能用 callback 返回代替 SSO 实测。
3. Provider 确认页在双节点中的 Session 复制/粘滞路由，跨域 GET/POST 和 SameSite 行为。
4. 双标签、重复点击、state 过期/重放、错误浏览器、两个独立 BFF 节点竞争、用户取消、Provider 不可达、撤销失败。
5. PC/H5 新建、预览、保存、详情的一致性，以及独立菜单资源和跨应用 API 拒绝。现有外部业务 Client 的授权码迁移及接入环境配置另行验证。

本地隔离 Redis 的两连接测试不等价于部署两个完整 BFF/Provider 实例；前端公开页浏览器验证不等价于真实登录/退出端到端验收。
