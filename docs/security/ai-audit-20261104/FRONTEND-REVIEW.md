# spark-user-web 攻击者视角复核（前端 + 跨边界）

- 前端基线：`2c39befc10f37d83212223dabeb29b51907d97ba`（worktree clean）
- 后端基线：`2f6a05e`（沿用 run-2 审计）
- 方式：只读源码/构建配置复核；未启动前端、未运行浏览器、未发网络请求。
- 定位：本文件是 run-2 报告的**前端补充**，不改变后端 findings 的结论；涉及运行期/部署的条目明确标注。

---

## 1. 结论摘要

| ID | 标题 | 状态 | 前端单独级别 | 组合链级别 |
|---|---|---|---|---|
| F-01 | 前端角色固定为 `admin` | **NOT_APPLICABLE（产品模型）** | - | - |
| F-02 | 第三方 iconfont 脚本在登录页/控制台执行 | SOURCE-CONFIRMED | medium | high（供应链/内网 HTTP） |
| F-03 | nginx 模板缺 CSP/防框架/Referrer 等安全头 | SOURCE-CONFIRMED | medium | medium（点击劫持/令牌 referrer 泄露） |
| F-04 | `/api` CORS 通配并放行 `tenantId`/`x-appId` | HARDENING | low | low |
| F-05 | 私有 npm 源使用 HTTP | HARDENING | medium（凭据/供应链） | - |
| F-06 | OAuth 授权请求注入 / `auto_approve` 静默授权 | NEEDS-VALIDATION | - | medium（需 master 管理员或失陷的 master 账号） |
| F-07 | 登录页引导地址允许 `//` 协议相对跳转 | HARDENING | low（钓鱼，非 XSS） | - |
| F-08 | nginx 透传客户端 `X-Forwarded-For` | HARDENING | low（IP 伪造） | - |

**先对齐一个产品模型（2026-11-04 用户澄清）**：控制台只认 BFF 的 `master` 类型用户，`master` 就是管理端用户权限。因此前端把 `roles` 固定为 `['admin']` 是**单一管理员角色的产品简化，不是越权**；F-01 撤销。真正仍未闭环的是后端 A-01：**任意 client 的用户令牌可以直接请求 `/admin/**`，不经过控制台登录策略**。前端角色问题只在“BFF/AS 是否真的只允许 master 用户建立会话”这一前提失效时才重新成立。

---

## 2. 详细发现

### F-01 前端角色固定为 admin（已裁决为产品模型，不是漏洞）

**用户澄清（2026-11-04）**：前端只认 BFF 的 `master` 类型用户；`master` 即管理端用户权限。控制台没有“普通用户/低权限管理员”之分，所有能进入控制台的人都是管理端用户。

**结论**：`src/store/modules/user/index.ts:31/89` 的 `roles: ['admin']` 是上述模型的简化实现，**不作为修复项**（A-16 标记 NOT_APPLICABLE）。前端本来就不是最终授权边界；真正的控制点是：

1. BFF/AS 必须保证只有 `master` 用户能建立控制台会话（当前 `BffProperties.registrationId=master`，需在运行期确认非 master 用户无法完成该注册的登录）；
2. 后端 A-01 必须独立成立——**任意 client 的用户令牌直接请求 `/admin/**` 仍会被接受**，这条不依赖前端，是当前最高优先级。

**若前提 1 失效**（例如 master 注册允许非 master 租户用户登录），则重新评估：前端会把这些用户当管理员展示全部菜单，F-01 重新成为 medium/链 high。

### F-01 前提核查：master-only 到底由哪一层保证

结论：控制台的“master-only”是**租户边界**，不是 `userType` 边界，而且不在 BFF 代码里。

1. **clientId → 租户**：`ApolloClientContextSource.resolveByClientId` 从 `OAuthClientContextSnapshot` 取客户端所属租户并写入 `OauthContext`；种子 SQL 中 `master` 客户端行的租户是 `master`（`init/spark-iam-server-baseline-full-mysql57.sql`：`sys_application_client` 的 master 行）。
2. **authorize 端点租户隔离**：`ApolloSsoTenantIsolationFilter`（order `HIGHEST_PRECEDENCE+22`）在 `/oauth/authorize` 比较 SSO 会话租户与客户端租户；不一致就撤销 SSO 会话并清 Cookie（`revokeRestoredIdentity`）。因此非 master 租户的用户无法用活跃会话直接完成 master 客户端授权，会被强制重新登录。
3. **BFF 不校验 `userType`/租户**：`BffAuthenticationApplicationService.createSession` 只从 OIDC evidence 构造身份并建会话；`ApolloWebBffAuthenticationFilter` 对 `/bff/admin/**` 只校验会话 + CSRF。也就是说，BFF 完全信任 AS 签发的 master 客户端令牌。
4. **没有 `userType=master` 的通用判定**：`userType=master` 只用于 reveal-audit（`ProtectedFieldRevealAuditAdminAccessInterceptor`）和 OSS 平台管理（`ManagementTenantAccessPolicy`），不在 `/admin/**` 通用边界或 BFF 会话创建处。

**由此得到的精确结论**：

- **控制台**：只有 **master 租户** 的用户能完成 master 客户端登录；但 master 租户内的 `system` 用户同样能登录（登录层不检查 `userType`）。如果产品定义 master 租户内所有用户都是管理端用户，这与你的口径一致；如果 master 租户也有低权限 `system` 用户，则需要补 `userType=master` 判定。
- **直接 `/admin/**`**：任意租户、任意 client 的用户令牌都会被 `IamAdminBearerInterceptor` 接受，并按令牌身份租户绑定；**不经过控制台，也不受 master 租户隔离影响**。这是 A-01 仍成立的部分。
- **HTTP 管理 SDK**：`administration-client-http` 转发调用方自己的 Bearer；如果某个服务把普通用户的请求代理到 `/admin/**`，该用户的令牌会被接受（deputy 路径）。

**A-01 最终严重性建议**：

| 路径 | 结论 |
|---|---|
| 控制台跨租户 / 平台级 | **已由 SSO 租户隔离阻断**，不再作为 A-01 的攻击链 |
| 同租户内普通用户直连 `/admin/**` | 仍成立；若 `master` 用户类型=管理员、`system`=普通用户，这是垂直越权 → **high** |
| 经 HTTP SDK 的 deputy 调用 | 仍成立；取决于消费方是否把普通用户请求暴露给管理 SDK |
| 仅内网 loopback + 只用 Dubbo SDK | 实际暴露面显著下降，可降为 **medium** |

因此 A-01 不需要撤销，但修复口径可以更精确：管理面边界至少校验 `userType=master`（或等价 RBAC authority）+ 管理 resource/scope；控制台侧再加一道 `userType=master` 的纵深校验，防止 master 租户内 `system` 用户被当成管理员。

### F-02 第三方 iconfont 脚本

**证据**

- `src/config/setting.config.ts:30` — `iconFontSrc: '//at.alicdn.com/t/c/font_946821_medngzd061b.js'`
- `src/components/index.ts:32` — `configureSpIcon({ iconFontSrc: appSettings.iconFontSrc })`
- `@sparkzxl/ui-components` 在渲染 iconfont 图标时注入该脚本（`node_modules/@sparkzxl/ui-components/dist/index.js`：`Sn = "//at.alicdn.com/..."`，`scriptUrl` 走图标加载器）

**影响**

- 脚本在**控制台与登录页同源**执行，拥有完整 DOM/同源 fetch 能力；可读取 URL 中的 `interaction_id`/`csrf_token`、拦截请求、调用 `/bff/admin/**`（Cookie 会话 + 页面内 CSRF Token）。
- 协议相对 URL：在 HTTPS 下走 HTTPS；但项目支持内网 HTTP 部署（`src/hooks/user.ts:12-14` 注释明确“内网 K8s 可能通过 HTTP 暴露认证中心”），HTTP 下该脚本可被网络中间人替换 → 控制台/登录页 XSS。
- 无 CSP 时没有任何第二道限制。

**修复**

1. 自托管图标脚本（放入 `public/` 或打包进 vendor），删除外部 `at.alicdn.com` 依赖；
2. 或至少固定 HTTPS URL + 若 CDN 支持则加 `integrity`/`crossorigin`；
3. 与 F-03 的 CSP 一起收口：`script-src 'self'`（如仍需外部脚本则显式 allowlist）。

---

### F-03 安全响应头缺失（nginx 模板）

**证据**

- `default.conf.template:1-49` 无 `Content-Security-Policy`、`X-Frame-Options`/`frame-ancestors`、`Referrer-Policy`、`Strict-Transport-Security`、`X-Content-Type-Options`。
- OAuth 登录/授权确认页是同一 SPA 的公开路由（`src/router/modules/tenant-auth.ts`），HTML 由 nginx `try_files ... /index.html` 提供。

**影响**

- **点击劫持**：攻击者可用 iframe 套住 `/tenant/{tenant}/auth/**` 的授权确认页，诱导已登录用户点击“同意”，把授权码发给攻击者客户端。
- **Referrer 泄露**：交互页 URL 含 `interaction_id`/`csrf_token`；页面会加载第三方脚本（F-02）与外部 logo/头像资源。现代浏览器默认 `strict-origin-when-cross-origin` 只发 origin，但旧策略/内嵌 WebView 可能发送完整 URL。
- 无 CSP 使 F-02 的任何脚本注入无缓解。

**修复**

在 nginx（或 ingress）加：

```nginx
add_header X-Content-Type-Options nosniff always;
add_header X-Frame-Options DENY always;                     # 或 CSP frame-ancestors 'none'
add_header Referrer-Policy no-referrer always;              # 认证页尤其重要
add_header Strict-Transport-Security "max-age=31536000; includeSubDomains" always;  # 仅 HTTPS
# 请求体上限：默认 1MiB 会把分片/大文件 413 在代理层，需 ≥ 后端 multipart 限额
client_max_body_size 200m;
```

**CSP 下发方式变更（2026-12-02 定案）**：CSP 不再由 nginx/ingress 下发，改由**前端 `index.html` 的
`<meta http-equiv="Content-Security-Policy">`** 随构建下发——与代码同仓同版，运维覆写 nginx 配置
不会丢失或静默破坏策略（此前 worker-src 丢失曾致分片上传被拦）。要点：

- `script-src` 需固化内联主题脚本哈希 `'sha256-<inline-theme-hash>'`（不能 `'unsafe-inline'`）；
- **`worker-src 'self' blob:` 必须保留**：分片上传组件经 `?worker&inline` 以 blob: URL 创建
  Worker，缺省回落 script-src 被 `'self'` 拦死；
- **nginx/ingress 不得再重复下发 CSP 头**：双源并存时浏览器取交集，等于没修；
- frame-ancestors 在 meta 中被浏览器忽略，点击劫持防护由 `X-Frame-Options: DENY` 承担。

---

### F-04 `/api` CORS 通配

**证据**

- `default.conf.template:21-24`：`Access-Control-Allow-Origin *`；`Access-Control-Allow-Headers` 含 `Authorization, tenantId, x-appId`。

**影响**

- 当前没有 `Access-Control-Allow-Credentials: true`，浏览器不会把 BFF 会话 Cookie 带到跨源请求，因此不是直接的跨源读数据漏洞。
- 但“`*` + 允许 Authorization/tenantId”是不必要的暴露面；一旦后续加 credentials 或引入 Bearer 前端存储，会立刻变成跨源数据泄露。

**修复**：控制台与 API 同源部署时删除 CORS 头；如确需跨源，改为部署 `browser-origin` 精确 allowlist，并移除 `tenantId`/`x-appId`。

---

### F-05 私有 npm 源使用 HTTP

**证据**

- `.npmrc:2`、`.npmrc.docker:2`：`@sparkzxl:registry=http://t.cngongbao.com:10003/repository/local-npm/`
- `.npmrc.example:6`：认证配置 `//t.cngongbao.com:10003/...:_auth=${NPM_AUTH}`
- `Dockerfile` 通过 `--mount=type=secret,id=npmrc` 注入用户级 `.npmrc`
- `pnpm-lock.yaml:804` 对 `@sparkzxl/ui-components` 有 `integrity` 哈希

**影响**

- 完整性哈希能阻止“换包”，但 HTTP 传输会暴露 CI 的 `NPM_AUTH` 凭据（中间人可读），并允许对 registry 响应做可用性/元数据攻击。
- 私有包是管理台/认证页的直接代码来源，供应链价值高。

**修复**：Nexus 启用 HTTPS（内网 CA 则把 CA 配到构建镜像），轮换已通过 HTTP 使用过的 token；短期至少确认 CI 不在 HTTP 上发送长期凭据。

---

### F-06 OAuth 授权请求注入 / `auto_approve` 静默授权

**证据/链条**

- 前端交互 URL 携带 `interaction_id` + `csrf_token`（`src/utils/oauth-interaction.ts:441-443`），并在登录/注册/找回密码之间透传（`src/views/oauth/register/index.vue:150`）。
- 框架 `AuthorizationInteractionContext` 只有 `interactionId/originalRequest/subject/timestamps/step/identity/challengeId/attributes`，**没有浏览器 cookie/session 绑定**（`spark-iam/iam-web-core/.../AuthorizationInteractionContext.java:36-83`）。
- `AuthorizationEndpointRoute:569`：`client.autoApprove() == true` 时跳过同意页。
- 租户管理员可在控制台为 scope 打开“自动授权”（`src/views/tenant-config/application/application-detail/module/ApplicationScopePolicy.vue:47`），前端会把 `autoApprove` 保存到客户端策略。

**攻击路径（待运行期验证）**

1. 攻击者（能创建 client 的管理员；在 A-01 下就是任意用户）注册一个 `authorization_code` client，`redirect_uri` 指向自己控制的 HTTPS 地址，scope 设 `autoApprove=true`。
2. 构造 `/oauth/authorize?...&client_id=attacker&redirect_uri=https://attacker/cb&response_type=code&scope=openid...`，发给已登录目标租户的受害者。
3. 受害者浏览器带着活跃 SSO 会话打开链接；AS 自动完成授权并把 code 重定向到 `https://attacker/cb`。
4. 攻击者用 code 换 token，得到受害者在攻击者 client 下的授权（可访问该 client 绑定的资源）。

**为什么 interaction CSRF 不挡**：`csrf_token` 是攻击者自己发起交互时拿到的，攻击者把它一起交给受害者即可；它防的是“第三方站点伪造提交”，不防“攻击者把完整交互 URL 交给受害者”。

**修复方向**

- 禁止第三方 client 使用 `auto_approve`；只允许平台自有、固定 redirect URI 的一方 client。
- 第三方 client 强制 `prompt=consent`；对跨站顶层导航（`Sec-Fetch-Site: cross-site`）要求用户手势/重新认证。
- 交互/授权请求绑定浏览器：创建交互时设置一个 host-only、HttpOnly 的交互 cookie，resume 时校验；或使用 PAR + 一次性 `request_uri` 并在浏览器侧绑定。
- 同意页明确展示 client 名称 + 完整 redirect URI host，降低钓鱼成功率。

**状态**：NEEDS-VALIDATION。需要确认生产是否存在 `auto_approve=true` 的第三方 client、master 注册是否允许非 master 租户用户登录、以及 AS 是否在别处做了浏览器绑定。

---

### F-07 引导地址允许 `//` 协议相对跳转

- 后端 `ApplicationVerificationPolicyAdministrationService.normalizeGuidanceUrl`：`normalized.startsWith("/")` 直接放行，未拒绝 `//evil.com`。
- 前端 `src/views/oauth/login/module/LoginForm.vue:103` 用 `<a :href="enrollmentGuidanceUrl">` 渲染；用户点击“前往安全设置”会跳到外部站点。
- 因为后端本来就允许任意 HTTPS 外部地址，影响主要是“站内路径”语义被绕过 + 钓鱼；不是 XSS（`javascript:` 已被 scheme 校验拒绝）。
- 修复：后端拒绝 `//` 开头；前端对 `href` 再做一次协议/相对路径校验。

---

### F-08 nginx 透传客户端 `X-Forwarded-For`

- `default.conf.template:18` 使用 `$proxy_add_x_forwarded_for`，会保留客户端自带的 XFF。
- 若后端用 XFF 做登录日志、限流、审计 IP，攻击者可伪造来源 IP。
- 修复：在可信代理边界用 `real_ip` + `set_real_ip_from`，或覆盖为 `$remote_addr`；后端只信任最后一跳。

---

## 3. 攻击链汇总

### 链 A：任意 client 用户令牌 → 直接管理 API（最高优先级）

```text
普通用户从任一业务 client 取得人令牌（不需要控制台会话）
  → 直接请求 /admin/**（A-01：只校验 active 人令牌）
  → 读写本租户 + 全局表（OAuth scope、claim mapper、OSS 配置、工单模板）
```

> 控制台路径本身受“仅 master 用户可登录”的产品模型约束；链 A 不经过控制台，前端 F-01 不参与。

### 链 B：第三方脚本 → 控制台会话接管

```text
内网 HTTP 部署 或 at.alicdn.com 被攻陷/劫持（F-02）
  → 脚本在控制台/登录页同源执行
  → 读取 interaction_id/csrf_token、调用 /bff/admin/**
  → 以受害者身份执行管理操作
  （无 CSP，F-03 不提供缓解）
```

### 链 C：点击劫持授权确认

```text
攻击者 iframe 套住 /tenant/{tenant}/auth/authorize（F-03 无 frame-ancestors）
  → 诱导已登录用户点击“同意”
  → 授权码发往攻击者 client 的 redirect_uri
```

### 链 D：授权请求注入 + auto_approve

```text
攻击者需先是 master 管理员或失陷的 master 账号，创建 auto_approve client（F-06）
  → 把 /oauth/authorize 链接发给已登录受害者
  → 受害者 SSO 会话使 AS 跳过同意
  → code 发往攻击者 redirect_uri
```

### 链 E：匿名短信（后端 A-02）

```text
/openapi/sms/sendVerificationCode 无认证（后端）
  → 前端 sendVerificationCode 是死代码（src/api/login.ts:15-16，未被引用）
  → 可安全删除该后端端点，不影响前端
```

---

## 4. 已核实的前端正面控制（不要误报）

- `src/**` 无 `v-html`、`innerHTML`、`outerHTML`、`insertAdjacentHTML`、`eval`、`new Function`、`postMessage`。
- 前端不保存 OAuth Access Token；`http-client.ts` 设置 `auth.skip: true`、`getAccessToken: () => null`、`getTenantId: () => null`。
- 非幂等 `/bff/**` 请求统一注入 `X-CSRF-Token`（`http-client.ts:97-103`）；请求前删除 `tenantId` 头（`:96`）。
- BFF 会话 Cookie 的 `__Host-`/Secure/HttpOnly/SameSite=Lax 由后端强制（run-2 R-02 已反驳 Cookie 缺失）。
- `/bff/login` 的 `return_path` 由 BFF `normalizeReturnTo` 限制（run-2 R-01 已反驳开放重定向）。
- OAuth 交互跳转 `navigateToAuthorizationLocation` 拒绝非 http(s)、userinfo、hash（`src/utils/oauth-interaction.ts:427-437`）。
- 后端 `ApolloClientSpecification` 对 redirect URI 强制 HTTPS/回环/受控 HTTP，`javascript:` 等 scheme 不能登记。
- 后端的 `enrollmentGuidanceUrl` 已拒绝 `javascript:`（只允许站内路径/http(s)）；F-07 仅是 `//` 协议相对跳转。
- `dist/` 未入库、无 `.map`；`.env.*` 无密钥；`src/mock` 未进入生产入口。
- `window.open` 前有 `isHttpUrl` 校验（`ApplicationConfig.vue:158`）。

---

## 5. 验证计划（运行期/部署）

1. **F-01（前提校验）**：确认非 master 用户无法完成 BFF `master` 注册的登录；若可登录，则 F-01 重新成立。
2. **F-02**：浏览器 DevTools 确认 `at.alicdn.com` 脚本在登录页/控制台加载；内网 HTTP 部署时抓包确认是 HTTP。
3. **F-03**：`curl -I` 检查响应头；用 iframe 页面验证授权确认页是否被拒绝（frame-ancestors）。
4. **F-06**：隔离环境由 master 管理员创建一个 `auto_approve=true` 的测试 client，已登录 master 用户打开 authorize 链接，观察是否无同意页直接回调；确认 AS 是否设置交互 cookie。
5. **F-05**：CI 日志/网络抓包确认 `NPM_AUTH` 是否经 HTTP 发送；确认 Nexus 是否支持 HTTPS。

> 所有验证只在本地/隔离环境；不要对生产做点击劫持、自动授权或短信发送测试。
