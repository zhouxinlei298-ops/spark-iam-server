# spark-iam-server 后续请求模型边界（目标态）

- 版本：v1（2026-11-04）
- 依据：run-2 审计 + A-01/A-23/A-24/A-25 裁决
- 说明：这是**目标态**契约；文中标注“当前”的项是现状，未标注的是迁移后应达到的状态。

---

## 1. 总原则

1. **一个前缀只有一个认证模型**：Cookie、Bearer、服务 token 不互相回退。
2. **租户来源必须可信**：身份 > BFF 会话 > 路径租户 > 签名 BFF 头；`tenantId` 请求头本身不是租户来源。
3. **受众/resource 与路径一致**：console 面用 console resource，SDK 面用 sdk resource；resource 由 token 的 `authorized_resource` 证明。
4. **管理面与自服务面分离**：`/admin/**` 只做管理；`/me/**` 只做本人自服务。
5. **浏览器不持有 Access Token**：浏览器只持有 `__Host-` BFF Cookie；`/admin/**`、`/me/**`、`/internal/**` 不接受 Cookie 认证。
6. **网络边界是第二道控制**：`/admin/**`、`/me/**`、`/internal/**` 不对公网暴露；`/bff/**`、`/oauth/**`、公开账号页才是浏览器入口。

---

## 2. 前缀矩阵

| 前缀 | 调用方 | 认证 | 租户来源 | CSRF | Resource / audience | 授权 | 网络 |
|---|---|---|---|---|---|---|---|
| `/oauth/**`、`/.well-known/**` | 浏览器/客户端/资源服务器 | 协议规则（client 认证、PKCE、SSO Cookie） | 客户端/协议上下文；路径 `{tenant}` 仅用于公开页 | 协议内建（state/nonce/交互 CSRF） | 协议签发的 token（`aud` 由 audience policy 决定） | OAuth/OIDC 规则 | 公网/网关 |
| `/bff/**` | `spark-user-web` 等浏览器 SPA | `__Host-` BFF 会话 Cookie；非 GET 校验 `X-CSRF-Token` | BFF 会话（`/bff/session`、`/bff/context-tenant`） | **是**（BFF 统一） | 不适用（BFF 是会话边缘） | 会话 + 角色/菜单（前端体验）；后端仍独立校验 | 公网/网关 |
> **定义（2026-11-04）**：`/admin/**` 是 **console 唯一调用边界**。当前代码里还有两个历史子树要迁出：`/admin/api/v1/**`（HTTP SDK，A-23）和 `/admin/personal/**`（自服务，A-24）。迁移完成前它们是 `/admin/**` 的**临时例外**，不能直接套 console resource + `userType=master`，否则会打断 SDK/自服务；迁移完成后 `/admin/**` 不再有任何非 console 路径。

| `/admin/**` | BFF（console 转发）、运维脚本 | `Authorization: Bearer`（人令牌） | 身份租户；仅 console 面 + `master` 客户端 + 签名 BFF 头可切工作租户 | 不适用（Bearer） | **console resource** + read/write/platform scope | `userType=master`；平台路径 `tenantId=master`；RBAC（A-06） | 内网/loopback；不对公网 |
| `/me/**` | BFF（`/bff/me/**`）、个人中心前端 | `Authorization: Bearer`（人令牌） | **身份租户**；忽略 `tenantId` 头 | 不适用（Bearer） | 默认不卡 resource；如启用则 `self-service`（接受 console 或 self-service） | 本人主体；不检查 `userType` | 内网/loopback；不对公网 |
| `/internal/api/v1/**` | HTTP 管理 SDK 消费方 | `Authorization: Bearer`（调用方用户令牌） | **身份租户**；忽略 `tenantId` 头 | 不适用（Bearer） | **sdk resource** + read/write scope | **不检查 `userType`**；用户级授权由消费方负责 | 内网/同命名空间；不对公网 |
| `/internal/interaction-completions/**` | 部署内服务（网关/BFF） | 服务 token（常量时间、≥32 字节） | 回执内 `tenantId` | 不适用 | 不适用 | 服务身份 | 内网 |
| `/internal/sensitive-operation/context-invalidations` | BFF | 服务 token（同上） | 命令内 `tenantId`（建议） | 不适用 | 不适用 | 服务身份 + 主体归属校验 | 内网 |
| `/internal/security-audit/events` | BFF | 独立服务 token（无默认值） | 事件内 `tenantId` | 不适用 | 不适用 | 服务身份 | 内网 |
| `/{tenant}/registration/**`、`/{tenant}/auth/**` | 浏览器 | 公开；流程票据/ALTCHA/限流 | **路径租户** | 交互 CSRF / 流程票据 | 不适用 | 公开注册/找回密码策略 | 公网/网关 |
| 四个 legacy 前缀 | 无（退役） | 301/404 | - | - | - | - | 不暴露 |
| `/actuator/**` | 运维 | 运维凭据/网络 | 不适用 | 不适用 | 不适用 | 运维 | 内网 |

### `/internal/**` 子路由认证矩阵

`/internal/**` 是“服务间前缀”，但内部有**两种认证模型**，必须按精确路径区分：

| 路径 | 认证 | 说明 |
|---|---|---|
| `/internal/api/v1/**` | 用户 Bearer + sdk resource | HTTP 管理 SDK 契约面（A-23） |
| `/internal/interaction-completions/**` | 服务 token | 交互完成回执查询 |
| `/internal/sensitive-operation/context-invalidations` | 服务 token | 挑战/证据作废 |
| `/internal/security-audit/events` | 服务 token | BFF 安全审计上报 |

禁止把 `/internal/**` 整体交给一个拦截器；每类路径精确匹配、失败关闭。

---

## 3. 租户来源优先级

| 场景 | 可信租户来源 | 禁止 |
|---|---|---|
| `/admin/**` console 面 | token 身份租户；`master` 客户端 + 签名 BFF 头可切工作租户（60s 窗口） | 未签名 `tenantId` 头；普通业务 client |
| `/admin/personal/**`（迁移前过渡） | 身份租户 | 工作租户委托 |
| `/me/**` | 身份租户 | `tenantId` 头、工作租户 |
| `/internal/api/v1/**` | 身份租户 | `tenantId` 头 |
| `/internal/**` 服务面 | 请求体/回执内的租户 + 服务身份 | 用户 Bearer |
| `/{tenant}/registration/**`、`/{tenant}/auth/**` | 路径 `{tenant}` | 请求头 |
| `/oauth/**` | 客户端/协议上下文；公开页路径租户 | 请求头 |

**统一写入点**：`ApolloOauthContextBinder` / 各边界拦截器；`TenantContextTrustInterceptor` 对不可信路由清空 `tenantId` 头（A-03）。任何业务层不得再设置宿主 ThreadLocal。

---

## 4. Cookie / CSRF / CORS

| 项 | 规则 |
|---|---|
| Cookie | 只有 `/bff/**`（`__Host-apollo-bff`）与 `/oauth/**`（SSO 会话）使用 Cookie；`/admin/**`、`/me/**`、`/internal/**` **不得接受 Cookie 认证** |
| CSRF | `/bff/**` 非 GET 必须 `X-CSRF-Token`；`/oauth/**` 交互 POST 使用交互 CSRF；`/admin/**`、`/me/**`、`/internal/**` 是 Bearer/服务 token，不需要 CSRF |
| CORS | `/bff/**` 同源部署，不开放跨源；`/oauth/**` 按客户端/部署需要显式 allowlist；`/admin/**`、`/me/**`、`/internal/**` 不开放浏览器跨源 |
| 响应头 | `/bff/session`、`/admin/**` 敏感响应 `Cache-Control: no-store`；BFF 统一安全头（CSP/frame-ancestors/Referrer-Policy） |

---

## 5. 请求流

### 5.1 管理控制台

```text
浏览器
  → GET /bff/session（__Host- Cookie）
  → /bff/admin/user/page（Cookie + X-CSRF-Token）
  → BFF 取会话 Token，转发 /admin/user/page（Authorization: Bearer + 可选签名 tenantId）
  → IamAdminBearerInterceptor：active + console resource + scope + userType=master + 租户绑定
  → 控制器/应用服务
```

### 5.2 自服务

```text
浏览器（控制台或个人中心）
  → /bff/me/info（Cookie + CSRF）
  → BFF 取会话 Token，转发 /me/info（Authorization: Bearer）
  → IamSelfServiceInterceptor：active + 身份租户；不检查 userType；忽略 tenantId 头
```

### 5.3 HTTP 管理 SDK

```text
消费方服务（apollo-iam-server / apollo-platform）
  → 持有调用方用户 Bearer
  → POST /internal/api/v1/users:page（Authorization: Bearer）
  → IamSdkBearerInterceptor：active + 身份租户 + sdk resource + scope；不检查 userType
  → 消费方负责用户级授权
```

### 5.4 服务间

```text
BFF / 网关
  → POST /internal/sensitive-operation/context-invalidations（Authorization: Bearer <service-token>）
  → 服务 token 常量时间比较；按 command 主体/租户作废
```

### 5.5 协议

```text
浏览器/客户端
  → /oauth/authorize、/oauth/token、/oauth/interactions/**
  → 协议链：PKCE/state/nonce/客户端认证/交互 CSRF
```

---

## 6. 错误与审计

| 前缀 | 错误模型 | 审计 |
|---|---|---|
| `/oauth/**` | OAuth2 `{error, error_description}`；标准状态码 | 协议审计、失败渲染 |
| `/bff/**` | 透传下游；`csrf_forbidden`/`401`/`403` | BFF 关联 ID、会话事件 |
| `/admin/**` | 业务信封 `{code,message,result}`；403/401 | `@HttpRequestLog`、`ADMIN_BOUNDARY_REJECTED`、step-up |
| `/me/**` | 业务信封 | 自服务审计（改密/联系方式/因子） |
| `/internal/api/v1/**` | SDK 契约错误 | `clientId/userType/tenantId/path` |
| `/internal/**` 服务面 | 服务错误（401/400/202/404） | 回执/作废事件 |
| 公开账号页 | 公开错误 + 流程票据 | 注册/找回密码审计 |

---

## 7. 当前状态 vs 目标态

| 项 | 当前 | 目标 |
|---|---|---|
| `/admin/**` | 任意 active 人令牌；无 resource/userType | console resource + scope + `userType=master` |
| `/admin/personal/**` | 自服务，身份租户 | 迁到 `/me/**`（A-24），旧路径删除 |
| `/admin/api/v1/**` | HTTP SDK 契约面 | 迁到 `/internal/api/v1/**`（A-23），旧路径 404 |
| `/bff/admin/**` | 通配代理整个 `/admin/**` | console allowlist（A-25），SDK/自服务路径 404 |
| `/bff/me/**` | 不存在 | 新增自服务代理（A-24） |
| `/internal/api/v1/**` | 不存在 | 新增 SDK 边界（A-23） |
| `tenantId` 头 | `BootContextFilter` 无条件写入 | 仅签名 BFF 头 + console 面可用；其他路由清空（A-03） |
| 四个 legacy 前缀 | 零认证 | 删除/迁移（A-02） |

---

## 7.1 落地顺序依赖（console 边界定义）

“`/admin/**` = console 唯一边界”是**目标态**，落地时有顺序依赖：

1. **先迁 SDK**（A-23）：`/admin/api/v1/**` → `/internal/api/v1/**`，旧路径可留一个版本别名；
2. **再迁自服务**（A-24）：`/admin/personal/**` → `/me/**`，BFF 增加 `/bff/me/**`，前端切 `/me`；
3. **然后收窄 BFF**（A-25）：`/bff/admin/**` 只放行 console 路径，`/admin/api/v1/**`、`/admin/personal/**` 返回 404；
4. **最后执行 console 授权**（A-01）：`/admin/**` 全面 console resource + `userType=master`，不再保留任何非 console 例外。

如果必须先做 A-01，则要显式把 `/admin/api/v1/**`、`/admin/personal/**` 排除在 console 判定之外，并在迁移完成后删除例外；不建议长期保留。

## 7.2 多租户登录与租户管理面（DEFERRED，不实施）

> **2026-11-04 用户裁决**：暂不开放，后续也不开放各自租户的用户列表/角色列表；不引入租户管理员控制台、不扩展 SDK 的租户管理能力。平台管理员仍只通过 master 控制台管理所有租户。以下内容仅作设计存档，不进入实施批次。

### 7.2.1 登录是否涉及 `/admin/**`

登录/会话本身不经过 `/admin/**` 的认证边界：

- 协议：`/oauth/**` + `/{tenant}/auth/**`；
- 浏览器边缘：`/bff/**`（`/bff/login`、`/bff/session`、`/bff/context-tenant`）；
- 当前 BFF 会话组装有两处下游调用：
  - `BffResponseAssembler:195` → `/admin/personal/info`（自服务；A-24 后改 `/me/info`）；
  - `AdminApiProxyApplicationService:49` → `/admin/tenant/getByTenantId`（租户只读；租户管理员需要可用）。

所以“登录”不依赖 `/admin/**` 的管理授权；只有会话资料增强与工作租户读取会碰它。A-24 完成后，登录链只剩 `/admin/tenant/getByTenantId` 一个租户只读调用，应允许租户管理员读取自己的租户。

### 7.2.2 开放租户用户/角色列表的设计

**推荐：一个管理 API（`/admin/**`），按身份租户隔离；不新增 `/tenant-admin/**` 前缀。**

1. **角色分层**
   - `PLATFORM_ADMIN`：master 租户 + `userType=master` + `iam.admin.platform`；可管理所有租户、全局表、平台配置；
   - `TENANT_ADMIN`：非 master 租户 + 租户管理员角色；只能管理本租户用户/角色/组织/应用/策略；
   - `TENANT_OPERATOR`（可选）：只读或有限写；
   - `SELF_SERVICE`：`/me/**`，任意登录用户。
   `userType=master` 只是粗粒度代理；租户管理员的区分应落到 RBAC 角色/权限，不要把 `system` 当管理员（公开注册默认是 `system`）。

2. **控制台入口**
   - 每个租户一个 OIDC 客户端/注册（client tenant = 该租户），BFF 会话租户 = 该租户；
   - `ApolloSsoTenantIsolationFilter` 继续保证“会话租户 = 客户端租户”；
   - `canSwitchTenant=false`；租户管理员不能切到其他租户；
   - `spark-user-web` 可按租户部署/品牌化，但不要用一个全局 client 让任意租户用户登录 master 控制台；
   - 平台管理员仍用 master 客户端，通过签名 BFF 头切换工作租户。

3. **`/admin/**` 授权**
   - console resource + read/write scope；
   - `TENANT_ADMIN` 只放行本租户资源；`/admin/platform/**`、全局表、签名密钥、OSS 平台配置、平台 Flow 等只给 `PLATFORM_ADMIN`；
   - 租户管理员的租户来源 = 身份租户，**不接受 `tenantId` 头**；平台管理员切换租户必须走签名 BFF 头（60s 窗口）；
   - 所有写操作仍按 A-06/A-07 做 RBAC + step-up。

4. **数据隔离**
   - `sys_user`、`sys_roles`、`sys_user_role_relation`、`sys_role_authority` 都有 `tenant_id`，依赖 MyBatis 租户拦截器 + 必要时显式谓词；
   - **逐表核对 `bootstrap-mybatis.yaml` 的 `ignore-table`**：`sys_user_role`、`sys_user_organization`、`sys_user_station`、`sys_user_group_membership`、`sys_user_enterprise_membership` 等关系表被忽略隐式租户条件；如果它们带 `tenant_id`，查询/写入必须显式加租户谓词，否则租户管理员可能看到/改到其他租户的关系数据；
   - 全局表（`sys_oauth_scope`、`sys_scope_claim_mapper`、`sys_oss_storage_config`、`sys_work_order_template`、`sys_platform_flow_*`、`sys_iam_sign_key`）只允许 `PLATFORM_ADMIN`；
   - 双租户测试：A 租户管理员读/写 B 租户用户、角色、关系表 → 403/空；平台管理员 → 允许；租户管理员调 `/admin/platform/**` → 403。

5. **路径选择**
   - **A（推荐）**：保持 `/admin/**`，租户由身份决定；改动最小，复用现有 96 个控制器和租户拦截器；
   - **B（Keycloak 风格）**：`/admin/tenants/{tenant}/**`，目标租户显式；适合“平台管理员要频繁跨租户操作”的场景，但需要改 572 个端点、BFF、前端、测试，成本高；
   - **C**：另开 `/tenant-admin/**`；会复制控制器与授权逻辑，不推荐。
   当前建议 A；只有明确需要“路径显式目标租户”时再评估 B。

6. **登录与工作租户**
   - 租户管理员登录走 `/{tenant}/auth/**` + 该租户的 OIDC client；登录本身不经过 `/admin/**`；
   - `/bff/context-tenant` 的 `/admin/tenant/getByTenantId` 是租户只读，租户管理员应可用；如果它被归到平台面，需要拆一个 `/me/tenant` 或 `tenant:read` 权限；
   - `/bff/session` 的 `/me/info`（A-24 后）是自服务，不检查 userType。

7. **发布顺序**
   - 先做 RBAC 角色/权限（A-06）与租户隔离测试；
   - 再给租户管理员绑定 `TENANT_ADMIN` + console resource；
   - 最后按租户开放控制台入口（feature flag/白名单）；
   - 在双租户隔离测试通过前，不开放租户管理员的用户/角色写操作。

## 8. 强制测试（边界契约）

1. `/admin/user/page`：无 Bearer 401/403；业务 client 403；console resource + `userType=system` 403；master 200。
2. `/admin/api/v1/**`：迁移后 404。
3. `/me/info`：普通用户 200；带 `tenantId: victim` 头仍返回身份租户；`userType` 任意。
4. `/internal/api/v1/users:page`：无 Bearer 401/403；sdk resource + `userType=system` 200；console resource 403。
5. `/bff/admin/api/v1/**`、`/bff/admin/personal/**`：404；`/bff/admin/user/page` 允许。
6. `/internal/sensitive-operation/context-invalidations`：无服务 token 401；默认 token（若存在）401。
7. `/oauth/**`：协议负向矩阵（redirect_uri/PKCE/state/nonce/code 重放）。
8. 路由基线：每个前缀的认证模型由测试锁定；新增 `/admin/**` console 端点必须登记 BFF allowlist。
