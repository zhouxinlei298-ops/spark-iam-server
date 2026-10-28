# API 资源契约分发与消费端闭环实施方案

日期：2026-10-28

状态：增量 0/1/2 已实施并验证（2026-10-28，含真实装配 E2E 与 BFF 接入演练，绑定已按检查表撤回）；
接入翻转（BFF 开启契约模式）待运营完成 9.3 检查表第①步后执行；
增量 3 已废弃（2026-10-28 决策：apollo-auth 不再支持该服务，下游 aud 校验讨论终止）。

适用仓库：`spark-iam`（框架 SDK）、`spark-iam-server`（契约端点与止血增量）、`spark-user-web`（管理页预警）；
消费方 `apollo-iam-server`、BFF 按增量 2 排期接入。

不适用范围：`sparkzxl-framework`；下游 aud 校验的分发形态（增量 3）涉及 `apollo-auth` / 网关，形态决策前不改其代码。

---

## 0. 硬约束：默认放开，存量零行为变化（2026-10-28 用户决策）

**任何增量在"什么都不配置"时必须与现状完全一致。** 现有应用全部无绑定、令牌全部无 `aud` 签发
（受众策略 Bean 因 `spark.iam.protocol-plane.issuer` 未配置而不装配，框架 PASS_THROUGH），
任何默认收紧都会让存量调用立即爆炸。逐增量兼容矩阵：

| 增量 | 默认值 | 不配置/不升级时 |
| --- | --- |
| 0 错误诊断化 | 仅改错误描述文案 | 判定逻辑零变化：该拒照拒、该放照放 |
| 0 管理页预警 | 纯展示 | 不影响任何运行期行为 |
| 1 契约端点 | 只读新增端点 | 既有路由/校验链零改动 |
| 2 SDK 契约能力 | **契约模式默认关闭**（opt-in） | 升级依赖的存量消费方行为零变化；显式开启后才 fail-fast |
| 3 下游 aud 校验 | 默认不校验（维持现状） | 显式开启才生效 |
| 策略收紧（`required-resource`） | 永远是显式配置行为 | 不配置 = PASS_THROUGH（现状） |

回滚统一语义：契约模式关闭、策略不配置，即回到本方案之前的全部行为。

---

## 1. 背景与问题

### 1.1 已有基线（034/038 交付）

- 全局 API 资源目录 `sys_api_resource`（全局唯一 URI、TENANT/PLATFORM 范围、登记域名白名单）；
- 应用资源绑定 `sys_application_protocol_profile` + `sys_application_resource_binding`，
  运行期经 `findByAppId`（REPEATABLE_READ、fail-closed）组装 `RegisteredClient.resourceIndicators`；
- 签发侧全链校验：授权端 `AuthorizationRequestValidator` → 授权码绑定 resource →
  令牌端 `ScopeResolver.resolveResourceIndicator`（`resource` 必须 ∈ 绑定集合，否则 `invalid_target`）→
  刷新不可换受众（`RefreshTokenGrantHandler`）；受众策略端口 `AuthorizationAudiencePolicy`
  （PASS_THROUGH / DEFAULT_CLIENT / REQUIRED_RESOURCE，宿主经 `spark.iam.protocol-plane.issuer` 装配）；
- 管理面 API（`/admin/application/resource-catalog/**`）与前端（平台目录页 + 应用详情协议与资源受众页签）。

### 1.2 三个真实缺口（2026-10-28 评审结论）

1. **消费侧不知道要传 / 传哪个 resource**：OIDC Discovery 不宣告受众策略；现有查询端点全部在
   admin 面，接入方（BFF / apollo-iam-server / 第三方）无自服务入口，靠文档口口相传；
2. **漏配置只能运行时爆炸**：应用 0 绑定时带 resource 的请求全部 `invalid_target`，错误信息笼统
   （`Invalid resource indicator`），消费方无法区分"我传错"与"服务端没配"；
3. **无受众令牌静默流通**：PASS_THROUGH 时代签发的 token 无 `aud`，本仓 `/admin/**`
   （`IamAdminBearerInterceptor`）与下游均不校验 aud；无观测手段，收紧等于盲飞。

根因：**契约隐式且双向靠人同步**——服务端配一份，消费方代码里人肉记一份 resource，下游靠约定。

## 2. 目标与非目标

### 目标

- 契约唯一源：目录 + 绑定 + 受众策略是唯一事实，其余全部派生；
- 消费侧闭环：接入方 SDK 从服务端拉取契约自动构造请求，代码零 resource 字面量；
- 故障前移：漏配置在部署期爆炸（fail-fast），不在流量期爆炸；
- 端到端受众闭环：签发准入与下游校验出自同一契约源（增量 3 形态待决策）。

### 非目标

- 不改 RFC 8707 协议语义与既有 grant/校验链路；
- 不在本方案内切换任何环境的受众策略（切换是运营动作，见第 9.3 迁移检查表）；
- 不解决"目录行是否对应真实服务"的语义校验（登记域名白名单已交付，下游认领制不变）。

## 3. 总体方案

```
sys_api_resource + 绑定 + 受众策略（唯一契约源）
        ├──→ 签发侧：准入集合（已有）
        ├──→ 消费侧：SDK 启动期拉取契约 → 请求构造（增量 1 端点 + 增量 2 SDK）
        └──→ 校验侧：下游 aud 校验由同一契约源驱动（增量 3，形态待决策）
```

关键性质：任何一端不再存在"人负责保持同步"的知识点；所有故障模式有确定语义
（启动失败 / 降级续用 / 自愈重试），没有一种需要事后排查。

## 4. 关键设计决策

- **D1 端点认证：客户端凭证直连（RFC 7592 风格），不走 access token。**
  `required-resource` 策略下取 token 本身可能要求 resource，用 token 保护契约端点构成鸡生蛋。
  复用服务端既有 `ClientAuthenticationProvider` SPI（client_secret_basic/post 等）。
- **D2 契约版本：`contract_version` 聚合指纹**（绑定集合 + 版本 + 受众策略的确定性哈希），
  兼作 ETag；版本未变刷新零成本。
- **D3 SDK 失败语义三段**：启动拉取失败/策略-契约矛盾 → fail-fast（仅契约模式开启时）；
  运行刷新失败 → 沿用上次契约 + 告警；收到 `invalid_target` → 强制刷新重试一次，仍败才抛错。
- **D4 契约模式 opt-in（对应第 0 节硬约束）**：SDK 升级后默认关闭契约能力；
  显式配置开启后才会拉取契约、注入 resource、fail-fast。
- **D5 路由边界**：契约端点落 `/oauth/**` 已声明前缀内，不新增前缀；
  客户端认证过滤器与安全 Filter Chain 按 `AGENTS.md` 同步登记，路径由契约测试锁定。
- **D6 展示与真值分离**：管理页预警读取的部署策略来自 `ApolloProtocolPlaneProperties`，
  不在管理面引入第二份策略配置。
- **D7 增量 3 形态留决策点**：配置分发（目录驱动网关 aud 校验规则）vs introspection 统一校验，
  需 `apollo-auth` / 网关现状输入后定（第 8 节）。

## 5. 增量 0：止血（先行，独立交付）

### 5.1 错误信息诊断化（框架 `iam-authorization-server`）

`ScopeResolver.resolveResourceIndicator` 拒绝时错误描述带诊断（只改文案，不改判定）：

- 0 绑定：`client has no registered resources`（提示联系管理员配置绑定）；
- 传错：`resource not in registered set; allowed: [..]`（仅向已认证 client 披露其自身集合，无越权）。

同步更新 `ResourceIndicatorGrantHandlerTest` 断言。

### 5.2 管理页矛盾预警（宿主 + spark-user-web）

- `GET /admin/application/resource-catalog/profile/{appId}` 响应追加 `audiencePolicy`
  （取自 `ApolloProtocolPlaneProperties`，未装配时输出 `pass-through`）；
- 应用详情「协议与资源受众」页签顶部展示当前策略与绑定数；
  `required-resource && 绑定数=0` 标红预警"切换该策略后该应用所有令牌请求将被拒绝"。

## 6. 增量 1：契约端点（宿主协议面）

```
GET /oauth/registered-resources
Authorization: Basic base64(client_id:client_secret)
200 → 契约（见下）；401 invalid_client；协议错误码走既有协议失败渲染链
```

响应体（只含该 client 自身契约）：

```json
{
  "client_id": "AP20261016101",
  "audience_policy": "pass-through | default-client | required-resource",
  "resources": [
    { "resource": "https://api.example.com/orders",
      "audience": "https://orders.example.com",
      "display_name": "订单服务" }
  ],
  "contract_version": "<绑定集合+版本+策略的确定性哈希>"
}
```

- 数据源复用 `findByAppId` 快照（fail-closed 语义继承：配置非法即 404/空契约而非部分下发）；
- 只读、幂等，支持 ETag/If-None-Match；
- 限流与审计按 `/oauth/token` 既有客户端认证端点同级配置；
- 控制器路径由契约测试锁定；`SpringWebConfiguration` 拦截路径同步。

## 7. 增量 2：框架 SDK 契约能力（`iam-oauth2-client`）

新增 `ResourceContractClient`（契约模式 **默认关闭**，对应 D4）：

1. **启动期**：开启契约模式后拉取契约；端点不可达 / 认证失败 /
   `required-resource && resources 空` → 启动失败并给出可操作提示；
2. **请求构造**：授权 URL / token / PAR 的 `resource` 参数由契约注入，业务代码只声明目标意图；
3. **刷新**：按 `contract_version`（ETag）短周期轮询（默认 5 分钟，可配）；
   失败沿用上次契约并告警；
4. **自愈**：运行中收到 `invalid_target` → 强制刷新重试一次，仍败抛错。

### 7.1 SDK 两层分工（2026-10-28 补充）

第三方业务方不直接对接 spark-iam-server（Apollo 准入签名 → apollo-iam-server 防腐层 → 转发授权流，
见 032/034），契约能力分两层落地，与 D-P05（Apollo 扩展不进 SparkIAM 协议核心）同构：

- **第一层（本增量交付）**：`spark-iam` 的 `iam-oauth2-client` 提供通用契约能力，
  供直接 OAuth 客户端使用——BFF（`master`）、apollo-iam-server 自身；
- **第二层（apollo-iam-server 侧，复用而非重造）**：防腐 SDK 在签名包装（SigV4）之下内嵌
  第一层契约客户端——契约拉取、resource 注入对第三方业务方完全透明，业务方只声明意图，
  不感知 RFC 8707 的存在。防腐层不自己实现契约逻辑，只做包装与租户映射。

接入排期：BFF（`master` client）与 apollo-iam-server 集成 SDK 为首批；接入即开启契约模式。

## 8. 增量 3：下游 aud 校验闭环（已废弃，2026-10-28）

> **废弃决议**：apollo-auth 不再支持该服务，本节讨论终止；候选 A/B 不再评估。

- **候选 A 配置分发**：目录行驱动网关/资源服务器 aud 校验规则的同步下发——校验配置与签发准入同源；
- **候选 B introspection 统一校验**：内省响应携带 aud，由统一校验点（网关过滤器或 SDK）执行；
- 两案均默认不校验（第 0 节）；决策输入：`apollo-auth` 与网关的令牌校验现状；
  决策前不改其代码。**本节为留白，不阻塞增量 0-2 交付。**

## 9. 验证策略

### 9.1 分层验证

- 框架：`ScopeResolver` 文案用例、SDK 契约生命周期用例（启动/刷新/自愈三态）；
- 宿主：契约端点契约测试（认证、fail-closed、ETag）+ 既有 2000+ 套件回归；
- E2E：按 `MaskedRoundTripBootstrapE2ETest` 骨架新增——真实装配下
  契约端点返回与绑定一致、SDK 自愈路径生效；
- 前端：预警展示走查（vue-tsc / eslint / vitest）。

### 9.2 兼容性门禁（对应第 0 节）

每个增量合入前跑「零配置基线」：不配置任何新开关时，授权码/client_credentials/扩展/刷新
全流程行为与合入前一致（既有测试即门禁，不删不改断言）。

### 9.3 受众策略切换迁移检查表（运营动作，非本方案交付物）

顺序不可颠倒：① 目录登记真实资源 + 为第一方应用（master 等）配绑定 →
② 接入方升级 SDK 并开启契约模式（请求开始携带 resource）→
③ 观察 invalid_target / 无 aud 签发指标归零 →
④ 最后配置 `spark.iam.protocol-plane.issuer` + `audience-policy: required-resource`。
过渡期可用 `default-client`。顺序颠倒会断 BFF 登录。

## 10. 风险与回滚

| 风险 | 缓解 |
| --- | --- |
| SDK fail-fast 误伤存量消费方 | 契约模式默认关闭（D4）；开启属显式接入动作 |
| 契约端点被刷 | 与 `/oauth/token` 同级限流 + 审计；只读幂等 |
| 契约与运行期读取不一致 | 同源同快照（`findByAppId`），无第二份真值 |
| 回滚 | 关契约模式 / 删端点配置即回现状；增量 0 文案可随版本回退 |

## 11. 变更文件预估（按增量）

- 增量 0：`ScopeResolver` + 框架测试；宿主 profile VO/服务；spark-user-web 协议页签；
- 增量 1：宿主 `interfaces/oauth` 新控制器 + 认证过滤器登记 + 契约测试；
- 增量 2：`iam-oauth2-client` 新模块类 + BFF/apollo-iam-server 接入配置；
- 增量 3：决策后另行立项。

## 12. 记录适用性

本页为设计与排期依据；具体完成状态以合入后的源码与验证记录为准，历史轮次证据不自动代表当前状态。
