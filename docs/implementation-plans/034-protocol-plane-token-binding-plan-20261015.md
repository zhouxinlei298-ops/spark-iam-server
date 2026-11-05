# 协议面能力与 Token 受众绑定设计计划（2026-10-15）

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 状态：已按 2026-10-15 评审结论立计划，细节待实现评审。  
> 权威落点：`spark-iam-server/docs/implementation-plans/`。  
> 关联仓库：`spark-iam-server`、`apollo-iam-server`；如需通用协议模型扩展，先落 `spark-iam`。  
> 结论来源：Keycloak 与 Spring Authorization Server 本地源码复核。两者都不采用“按调用方/clientId 动态隐藏同一 issuer 的 JWKS/Discovery”；JWKS/Discovery 是 issuer/协议能力面，introspection 才是受控查询面。

## 1. 决策修正

旧口径 “第三方不获取 Discovery / JWKS” 不能继续解释为：同一个 issuer 根据请求方返回 404，或按 client ACL 隐藏协议元数据。修正为：

| 决策 | 内容 |
| --- | --- |
| D-P01 | 标准 JWT/OIDC issuer 的 JWKS 是公钥协议面，只发布公钥；Discovery 是 OIDC 能力面。它们按 issuer / 部署 profile 静态启用或关闭，不按调用方动态隐藏。 |
| D-P02 | 第三方默认接入形态仍是 Apollo 准入 + IAM 字段投影 + 受信 introspection；这不依赖“隐藏 JWKS”，而是业务接入契约。SparkIAM 的标准 Discovery/JWKS 仍归 SparkIAM issuer 所有；如需统一外部域名，只能由网关/边缘部署透明路由，不能由 `apollo-iam-server` 改写或复写为第二个 issuer。 |
| D-P03 | JWT access token 必须有显式受众边界。多资源场景使用 RFC 8707 `resource` 映射 `aud`；第一方简单场景可使用 `aud=client_id`，但资源服务器必须显式配置并校验。 |
| D-P04 | introspection 继续要求 confidential client 认证；范围外、未知、过期、撤销、无权自省统一 `200 + active:false`；认证失败才是 401。 |
| D-P05 | Apollo 租户/`tenant_id`、Apollo 准入签名、userinfo 字段投影是宿主/业务侧扩展，不进入 SparkIAM 协议核心。 |

本计划取代旧 PAR 计划 §1.3 中对 “D-07：不向第三方提供 Discovery / JWKS” 的绝对化表述。旧业务结论“第三方 userinfo 走 Apollo 投影 + introspection”继续保留。

## 2. 对照模型

| 关注点 | Spring Authorization Server 模式 | Keycloak 模式 | 本计划采用 |
| --- | --- | --- | --- |
| JWKS | 有 `JWKSource` 时注册 `/oauth2/jwks`；返回 JWK Set 且排除私钥 | realm `/certs` 公开返回 realm keys | JWT profile 静态暴露 JWKS；不按 caller 404 |
| OAuth Metadata | 基础 authorization server configurer 发布 `jwks_uri`、`introspection_endpoint` | realm OIDC WellKnown 发布 `jwks_uri`、`introspection_endpoint` | Metadata 描述当前 issuer 的真实能力 |
| OIDC Discovery | `.oidc(...)` 显式启用；未启用时拒绝 `openid` scope | WellKnown SPI / alias 路由，可 override | OIDC Discovery 作为能力开关；关闭是 profile 级关闭 |
| Introspection | client 认证后返回 active claims，无内置同 client/audience 限制 | confidential client 认证，且默认要求 caller 在 token audience 中 | 保留 SparkIAM 默认同 client；Apollo 受信调用方走显式登记策略 |
| Audience | 默认 `aud=client_id`，可 token customizer 扩展 | resource 可映射 audience，非法 resource 返回 `invalid_target` | 强制 issuer profile 选择 audience 策略；禁止无受众的 JWT 默认放行 |

引用基线：

- SparkIAM access token 当前默认 JWT，且只有 `request.audience()` 非空才写 `aud`：  
  `spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/token/DefaultAccessTokenIssuer.java:72-95`
- `resource` 作为 `TokenRequest.audience()` 传入，但可以为空：  
  `spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/token/issuance/TokenIssuanceSupport.java:206-220`
- SparkIAM 默认 introspection 是同 client：  
  `spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/revocation/SameClientIntrospectionScopePolicy.java:23-26`
- Apollo 宿主范围策略默认关闭，启用后按 trusted caller + allow-list/同租户收敛：  
  `spark-iam-server/authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/introspection/ApolloIntrospectionScopeConfiguration.java:16-20`  
  `spark-iam-server/authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/introspection/ApolloTenantIntrospectionScopePolicy.java:80-119`

## 3. 顶层部署模型

### 3.1 标准 JWT/OIDC 协议面

适用：第一方应用、支持本地验签的 OAuth/OIDC client、需要标准 OIDC 能力的调用方。

```text
外部稳定 issuer
  /.well-known/openid-configuration
  /.well-known/jwks.json
  /oauth/authorize
  /oauth/token
  /oauth/introspect
  /oauth/revoke
```

约束：

1. issuer 必须是部署显式配置的稳定外部地址，Discovery、ID Token、本地验签配置一致。
2. JWKS 只发布公钥；私钥仍由密钥管理面持有。
3. Discovery/JWKS 的开关跟随 issuer capability，而不是 HTTP 请求中的 `client_id`、来源 IP、Header 或网关推断身份。
4. 网络边界可以限制“谁能到达该 issuer”，但不能把同一条 URL 对不同逻辑调用方伪装成不同协议能力。
5. 资源服务器本地验签后仍必须校验 issuer、有效期、aud/resource、scope；高敏操作继续调用 introspect。
6. 部署上可以把同一稳定 issuer 暴露在统一域名后面，但这必须是网关/边缘透明路由；路由层不得按 appId 改写 Discovery/JWKS 内容，也不得把 Apollo 业务门面伪装成 OAuth/OIDC issuer。

### 3.2 受信 introspection 面

适用：Apollo IAM、内部资源网关、不允许本地验签的服务端调用方。

```text
受信资源服务
  -> OAuth client authentication
  -> POST /oauth/introspect
  <- active / inactive + 允许的 claims/扩展字段
```

约束：

1. introspection 客户端必须是独立 confidential client，不能复用 BFF 登录 client。
2. 无权 introspect 的 token 与未知 token 不可区分。
3. introspection 响应不得包含 token 原文；`tenant_id`、`aud` 只能作为已登记扩展字段。
4. 跨 client introspect 必须有 trusted caller、allow-list/audience/resource 规则、限流和审计。
5. introspection 授权策略不得采信请求参数中的 `client_id`、`tenant_id`。

### 3.3 introspection-only profile

以总体实施方案 §10.2 / §10.3 的冻结决策为准：

1. profile 名称固定为 `introspection-only`，禁止本地验签，授权判断必须调用 introspection。
2. token 格式仍为 JWT，本期不实现 opaque token 第二格式，不通过按 caller 隐藏 JWKS/Discovery 实现该访问策略。
3. introspection 仍必须校验已登记的 client、tenant/resource、scope 和 endpoint 绑定。

## 4. `spark-iam-server` 侧设计

### 4.1 职责

`spark-iam-server` 是 OAuth/OIDC issuer 的运行宿主，负责：

- issuer / protocol capability 配置；
- 标准端点语义；
- JWT token 格式与应用接入 profile 的访问策略；
- JWKS/Discovery 静态暴露；
- client 的 resource/audience 登记与签发策略；
- introspection 的 client 认证和宿主范围策略。

不负责 Apollo 准入签名、第三方 appId 策略、userinfo 业务投影。

### 4.2 协议 capability 配置

建议引入部署 profile，而不是 caller-level 开关：

```yaml
spark:
  iam:
    protocol-plane:
      issuer: https://iam.example.com
      oauth-metadata: true
      oidc-enabled: true
      access-token-format: jwt         # 本期仅 JWT，不引入 opaque 第二格式
      jwks-enabled: true               # jwt 时必须 true
      discovery-enabled: true          # oidc-enabled=true 时必须 true
      audience-policy: required-resource # required-resource | default-client
```

启动期校验：

| 条件 | 结果 |
| --- | --- |
| `access-token-format=jwt` 且 `jwks-enabled=false` | 拒绝启动 |
| `oidc-enabled=true` 且 `discovery-enabled=false` | 拒绝启动 |
| `audience-policy=required-resource` 且请求缺 `resource` | `invalid_target` |
| `audience-policy=default-client` | 未携带 `resource` 时签发 `aud=client_id`，资源服务器必须显式接受该值 |
| `resource` 不在 client 登记集合 | `invalid_target` |

注意：这是能力级 profile，不是 per-client HTTP ACL。个别 client 仍可在登记数据中限制可用 resource/scope，但同一 issuer 的 JWKS/Discovery 内容不因调用方变化。

### 4.3 Token 与 audience 绑定

1. client 登记新增/确认字段：
   - `required-resource`：是否强制携带 RFC 8707 `resource`；
   - `resource-indicators`：允许的 resource 集合；
   - `default-audience`：仅 `default-client` profile 下允许的第一方回退受众。

   `resource-indicators` 由宿主侧资源目录和应用绑定组装：资源目录保存可选 resource，应用绑定保存
   `appId ↔ resource/audience` 多对多关系。前端只通过管理 API 读取目录和绑定，不写死 resource 常量；
   运行期请求中的 `resource` 必须命中该 appId 的绑定集合。
2. 授权码、PAR、refresh、client credentials、扩展 grant 必须保持同一 resource/aud 语义：
   - authorization code 必须把初始请求的 `resource` 绑定到 interaction/code；
   - refresh 不得换成一个更宽或不同的 audience；
   - extension grant 不从请求头、租户上下文或业务参数猜测 audience。
3. 授权账本继续保存 `authorized_resource`，introspection 扩展字段 `aud` 从该事实返回。
4. 缺 `aud` 的 JWT 不应被资源服务器默认接受。第一方兼容期可配置显式接受 `client_id`，但不能无配置放行。

### 4.4 JWKS / Discovery

1. `/oauth/discovery` 或 `/.well-known/openid-configuration` 按当前 issuer 发布真实端点，包括 `jwks_uri` 与 `introspection_endpoint`。
2. JWKS endpoint 只输出当前可用于验签的公钥 JWK，不输出私钥、密钥文件路径、凭据或内部主机名。
3. key rollover 时保持 overlap 窗口：新 token 使用新 `kid`，旧 token 在配置窗口内仍可验签。
4. 生产要求 TLS；本地 HTTP 只能是显式开发/测试例外。
5. 不在协议核心增加 `tenant_id` 参与 JWKS/Discovery 路由。租户隔离仍由 issuer/部署域、client 登记和 claim/授权策略处理。

### 4.5 Introspection

保留当前三层模型：

| 层 | 行为 |
| --- | --- |
| 框架默认 | 同 client；跨 client `active:false` |
| Apollo 宿主范围策略 | 默认关闭；开启后仅 trusted caller 可按 allow-list/同租户放宽 |
| Apollo 字段贡献器 | 仅对受信 caller 输出 `tenant_id`、`aud`，失败或缺失省略/fail-closed |

后续增强：

1. 把策略输入从 `callerClientId/tokenClientId` 演进为可读 authorization context：
   - caller client；
   - token client；
   - token `aud` / `authorized_resource`；
   - token scopes。
2. Apollo 宿主可增加 “caller client 命中 token audience/resource” 策略，逐步替代单纯“同租户”作为跨 client 依据。
3. 每次放宽仍必须有登记来源、限流和审计；策略异常与范围外结果都收敛为 `active:false`。

协议面口径收敛后，introspection 的职责更简单：它不再承担“隐藏 JWKS/Discovery”的访问控制目标，只服务真实需求——撤销感知、confidential client 受信查询、字段最小化投影和高敏操作二次确认。`standard-jwt-oidc` 的普通资源访问可以用本地验签；`apollo-projected` 和高敏操作继续 introspect。这样不需要为同一 issuer 实现 caller 级协议元数据 ACL，也不需要让 introspection 决定“谁能看到 JWKS”。

### 4.6 与 Apollo 的边界

`spark-iam-server` 可以提供宿主扩展，但不把 Apollo 产品模型写入协议核心：

- Apollo `tenant_id` 只能作为宿主登记属性/扩展 claim，不是 OIDC Discovery 路由键；
- Apollo signature 只在 Apollo 侧验证，转发到 SparkIAM 前剥离；
- Apollo userinfo 投影不属于 SparkIAM 标准 userinfo；
- Apollo introspection client 只是普通 confidential client，不拥有协议特权，除非宿主策略显式登记。
- SparkIAM Discovery/JWKS 的所有权在 SparkIAM issuer；统一域名可以由网关/边缘透明路由到 SparkIAM，但 `apollo-iam-server` 不拥有、不改写、不复写这些协议元数据。

## 5. `apollo-iam-server` 侧设计

### 5.1 职责

`apollo-iam-server` 是业务侧准入和产品化 IAM 门面，负责：

- 第三方 appId 准入与 AWS SigV4；
- `/api/oauth/**` 显式门面；
- `appId ↔ client_id / tenant / scope / resource-audience / endpoint` 运行时绑定；
- 受信 introspection 调用；
- 第三方 userinfo 字段投影；
- BFF 会话与第一方登录编排。

不重新实现 OAuth/OIDC 协议核心，不拥有、不改写、不复写 SparkIAM 的 JWKS/Discovery，不替 SparkIAM 签发 token。若部署要求统一外部域名，由网关/边缘路由透明转发到 SparkIAM 的稳定 issuer；这不是 `apollo-iam-server` 的应用层 Controller 职责。

### 5.2 三种接入 profile

| Profile | 调用方能看到什么 | Token 状态判定 | Apollo 处理 |
| --- | --- | --- | --- |
| `apollo-projected`（默认第三方） | Apollo `/api/oauth/**`；不要求直连 SparkIAM | Apollo 使用 introspection client | 准入签名 + introspection + client/tenant/scope/aud/resource 绑定 + userinfo 投影 |
| `standard-jwt-oidc` | 部署契约允许直接访问或经网关透明路由访问 SparkIAM Discovery/JWKS | 本地 JWT 验签 + 高敏操作 introspect | 只做 Apollo 业务准入/投影，不在应用内代理、改写或复写协议核心 |
| `introspection-only` | 只能调用受允许的 Apollo/issuer introspection 面 | 必须 introspect | 禁止本地验签；配置缺 introspection client 时 fail-closed |

默认第三方 SDK 和接入文档按 `apollo-projected` 描述。`standard-jwt-oidc` 必须是显式部署契约，不能因为 JWKS 可访问就自动允许业务直接解析 token。

### 5.3 运行时绑定模型

把现有 `allowed-audiences` 扩展为明确的 resource/audience 契约：

```yaml
apollo:
  iam:
    admission:
      bindings:
        demo-third-party:
          allowed-client-ids: [client_third_party]
          allowed-tenants: [tenant_a]
          allowed-scopes: [openid, profile, userinfo]
          allowed-resources: [https://api.example.com/userinfo]
          allowed-audiences: [https://api.example.com/userinfo]
          allowed-endpoints:
            - /oauth/par:POST
            - /oauth/token:POST
            - /oauth/userinfo:GET
            - /oauth/userinfo:POST
```

规则：

1. `allowed-resources` 与 `allowed-audiences` 的关系必须在启动期定义清楚：
   - 推荐一致：resource 即 audience；
   - 如需转换，必须由登记数据显式映射，不允许代码猜测。
2. introspection 返回的 `aud` 为空时，绑定校验 fail-closed。
3. `tenant_id` 只来自 SparkIAM 可信扩展字段或 Apollo 服务端登记映射，不来自第三方请求头。
4. token 的 `client_id`、tenant、scope、resource/audience 任一不匹配都拒绝。
5. 第三方 userinfo 的身份查询只能使用 introspection 返回的 `sub`。

### 5.4 introspection client

1. 登记独立 client，例如 `apollo-iam-server-introspect`：
   - confidential client；
   - 不用于用户登录；
   - 不加入任何第三方 `appId` 的 Bearer token 允许 client 集合；
   - 只允许 `client_credentials` 或宿主策略要求的 introspection 调用形态。
2. Apollo 配置保持：
   - `spark.iam.introspection-client-id`；
   - `spark.iam.introspection-client-secret` 受保护配置注入；
   - 不写入代码、日志、前端配置或示例仓库。
3. BFF 登录继续使用自己的 BFF client；两个凭据、审计主体和失败计数不得混用。
4. SparkIAM 宿主策略中，该 client 必须显式进入 `trusted-callers`；未开启策略时保持框架同 client 行为。

### 5.5 BFF 与 SDK

#### 第一方 BFF

1. BFF 授权请求继续走 PAR-only 目标，使用 SparkIAM 客户端组件生成 `request_uri`。
2. BFF token 的 audience 必须显式登记为 BFF/API audience，不与第三方 resource 混用。
3. BFF 会话只由服务端建立；不把 SparkIAM token、introspection 原始响应或 JWKS URL 暴露给浏览器。
4. BFF 需要调用后端 API 时，按 API 资源要求传递 Bearer，并由资源服务校验 audience/scope；不能用 BFF 会话替代 token 绑定。

#### 第三方 SDK

1. 默认只调用 `/api/oauth/**`，不拼接 SparkIAM 内部地址。
2. SDK 不解析 access token claims 作为授权依据；授权判断以 Apollo userinfo/introspection 投影结果为准。
3. `standard-jwt-oidc` SDK profile 可启用本地验签，但必须：
   - 从稳定 issuer Discovery 获取 `jwks_uri`；
   - 校验签名、`kid`、算法、issuer、时间、aud/resource；
   - 高敏操作仍调用 introspect；
   - 不把 ID Token 当作 access token 使用。
4. SDK 错误不得泄露 introspection 响应原文、token 原文或下游诊断。

### 5.6 错误与降级

| 场景 | 对第三方表现 | 内部处理 |
| --- | --- | --- |
| 签名缺失/失败 | AWS SigV4 标准错误 | 不调用 SparkIAM |
| token inactive / introspection 无权 | `401 invalid_token` 或既有 userinfo 协议错误 | 不区分未知、过期、撤销、范围外 |
| introspection 缺 `aud`/`tenant_id`/`sub` | fail-closed | 记录缺失字段类别的审计，不返回下游诊断 |
| SparkIAM introspection 不可用 | fail-closed | 不使用本地缓存放行 |
| JWKS 不可用且 profile 允许本地验签 | 对非高敏请求可短缓存公钥；高敏 introspect 不可用时 fail-closed | 缓存 TTL 与 key rotation 窗口显式配置 |

## 6. 实施分解

| 阶段 | 归属 | 任务 | 验收 |
| --- | --- | --- | --- |
| P0 | 共同 | 确认 issuer/部署面划分；确认哪些调用方属于 `apollo-projected`、`standard-jwt-oidc`、`introspection-only` | 每个 appId 都有 profile |
| P1 | `spark-iam-server` | 协议 capability 配置与启动期一致性校验设计 | 非法组合拒绝启动；issuer/JWKS/Discovery 一致 |
| P2 | `spark-iam-server` | client 登记 `resource-indicators`、`required-resource`、`default-audience` | 缺/非法 resource 按策略失败；授权码/refresh 不改变 audience |
| P3 | `spark-iam-server` | JWKS/Discovery 契约测试：公钥-only、`jwks_uri`、`introspection_endpoint`、key overlap；如启用统一域名路由，另测边缘透明代理不改变 issuer/JWK Set | Metadata/JWKS 契约测试通过 |
| P4 | `spark-iam-server` | introspection audience/resource 策略增强设计（宿主实现） | 受信 caller 可按 aud/resource 放行；范围外 inactive；审计限流有效 |
| P5 | `apollo-iam-server` | 运行时绑定增加 `allowed-resources`/`allowed-audiences` 一致性校验 | 空 aud 拒绝；resource/audience 不匹配拒绝 |
| P6 | `apollo-iam-server` | introspection client 与 BFF client 分离配置 | 两类凭据互不复用；配置契约测试通过 |
| P7 | `apollo-iam-server` | SDK/接入文档区分三种 profile | 默认 `apollo-projected`；标准 JWT 直连必须显式开启 |
| P8 | 共同 | dev 联调与负向矩阵 | 第 8 章全部通过 |

不要求一次修改 `spark-iam` 协议核心。若 P4 需要通用 authorization context 端口，应先在 `spark-iam` 增加 Boot2/Boot3 共用接口与测试，再由 `spark-iam-server` 实现。

## 7. 文档修正

| 文档 | 修正 |
| --- | --- |
| `apollo-iam-server/docs/implementation-plans/apollo-iam-server-implementation-plan-20261013.md` D-07 | 从“第三方不获取 Discovery / JWKS”修正为“默认第三方不使用本地验签；标准协议面暴露由 issuer capability 决定，不按 caller 隐藏” |
| `apollo-iam-server/docs/adr/0005-third-party-userinfo-projection.md` | 后续评审通过时，把“拒绝本地验签”的理由改为“Apollo 投影与 introspection 更符合字段最小化/撤销感知”，不再表述为 JWKS 必须不可见 |
| `spark-iam/docs/23-token-introspection-runtime-contract.md` | 修正 token 格式与访问策略混述：本期仅 JWT；introspection-only 禁止本地验签，说明 Discovery/JWKS 与 introspection 的职责 |
| PAR 受信内省计划 | 修正 §1.3 中对 Discovery/JWKS 的绝对化否定，并引用本计划 |

## 8. 验收矩阵

| 场景 | 期望 |
| --- | --- |
| `standard-jwt-oidc` issuer 匿名访问 Discovery/JWKS | 按部署契约返回稳定 Metadata/JWK Set；JWKS 无私钥 |
| 统一域名经网关透明路由 Discovery/JWKS | 返回 SparkIAM 配置 issuer 的原始 Metadata/JWK Set；不按 appId/tenant/caller 改写内容 |
| 关闭 OIDC capability | Discovery 不注册；带 `openid` 的授权请求按 OAuth/OIDC 错误拒绝；不是按 caller 404 |
| 关闭 JWT capability | 不发布 JWKS；不签发 JWT access token |
| JWT 缺 `resource` 且 profile 为 `required-resource` | `invalid_target`，不签发 token |
| JWT `resource` 不在 client 登记集合 | `invalid_target` |
| introspection 认证失败 | `401` + 标准认证错误 |
| introspection 未知/过期/撤销/范围外 | `200 + active:false` |
| introspection 响应 | 不含 token 原文，`Cache-Control: no-store` |
| Apollo 收到 active token 但 `aud` 为空 | 绑定失败，不放行 userinfo |
| Apollo 收到 active token 但 tenant/client/scope 不匹配 | 绑定失败，不放行 userinfo |
| BFF token 访问第三方 resource audience | 拒绝 |
| 第三方 SDK 将 ID Token 当 access token | 拒绝 |
| JWKS key rollover 后旧 token 在 overlap 窗口内 | 本地验签成功；窗口外按配置失败 |

## 9. 风险

| 风险 | 控制 |
| --- | --- |
| 把 capability 开关实现成请求级 client ACL | 测试固定：同一 URL 不因 caller 身份返回不同 JWKS/Discovery 内容 |
| 把透明路由实现成 Apollo 应用层协议面，改写 issuer/JWKS 或缓存密钥 | 路由归属部署面；验收要求 Metadata/JWK Set 与 SparkIAM origin 一致，issuer 不变 |
| audience 迁移导致旧 token 短暂全部失败 | 分 issuer/client 灰度；兼容期显式接受 `client_id`，并记录过期时间 |
| introspection 放宽变成 token 扫描 | trusted caller + allow-list/audience + 限流 + 审计 + inactive 不可区分 |
| Apollo 继续持有旧 D-07 假设 | 修改主计划 D-07、PAR 计划和后续 SDK 契约文档 |
| 多 issuer/多租户边界混乱 | tenant 不是 JWKS/Discovery 路由键；需要隔离时使用独立 issuer/部署域 |
| key rollover 导致资源服务大面积失败 | JWKS cache TTL、overlap、`kid` miss 刷新策略纳入 P3 验收 |

## 10. 待确认

> 2026-10-15 建议决议见
> [SparkIAM 双仓库总体实施方案](036-spark-iam-overall-implementation-plan-20261015.md) §10.3。

1. 是否所有现有第三方都在 Apollo 门面后，是否存在必须直连 SparkIAM Discovery/JWKS 的外部 OIDC RP。
2. 现有 client 是否需要保留“未携带 resource 时 `aud=client_id`”的兼容期。
3. Apollo introspection client 认证方式是否第一版继续 `client_secret_post`，后续何时升级 `private_key_jwt`/mTLS。
4. `tenant_id` 是否需要进入 access token/introspection 扩展，还是仅保留在 ID Token 与 Apollo 登记映射；当前 Apollo ClaimMapper 只把它映射到 ID Token。
5. 已冻结：仅保留 JWT token 格式；`introspection-only` 是禁止本地验签的访问策略，本期不实现第二 token 格式。

## 11. 关联

- [`PAR 方案（三）：受信内部内省实施计划`](033-par-trusted-introspection-plan-20261014.md)
- [现行专题：par-trusted-introspection-plan-20261014](033-par-trusted-introspection-plan-20261014.md)
- [`IAM 准入与 PAR 宿主实施计划`](032-iam-admission-par-host-plan-20261013.md)
- [`apollo-iam-server` 主实施计划](../../../../work-apollo/apollo-iam-server/docs/implementation-plans/apollo-iam-server-implementation-plan-20261013.md)
- [`apollo-iam-server` 第三方 userinfo 投影计划](../../../../work-apollo/apollo-iam-server/docs/implementation-plans/third-party-userinfo-profile-plan-20261014.md)
- [`spark-iam` Token Introspection 运行机制契约](../../../spark-iam/docs/23-token-introspection-runtime-contract.md)
