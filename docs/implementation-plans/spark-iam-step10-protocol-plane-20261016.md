# Step 10：协议面与 audience 交付（2026-10-16，增量 1：SP4-1）

专项方案：[协议面能力与 Token 受众绑定设计计划](protocol-plane-token-binding-plan-20261015.md)。
状态：**SP4-1 / SP4-2 / SP4-4 完成；SP4-3 / SP4-6 未完成**（见 §1.2～§1.7 与 §4）。

## 1.7 已完成（增量 7：SP4-4 内省 aud/resource 策略）

框架把内省判定输入从"两个 client id"扩展为完整授权上下文，同时保持默认行为零变化：

- 新增 `TokenIntrospectionScopeContext`（只有服务端事实：调用方 client、token client、`authorized_resource`、
  scopes）；请求参数不进入该上下文，策略因此无法被调用方影响。
- `TokenIntrospectionScopePolicy` 新增 `allows(context)` **默认方法**：缺省退化为原有两参方法，
  既有策略与共享 golden 全部不变；`TokenIntrospectionHandler` 改为构建上下文后调用它。

宿主策略新增可选规则 `iam.introspection.scope.caller-audience-match`（缺省 `false`）：
受信调用方**已绑定该 token 的授权资源**时允许跨客户端自省，判定顺序仍是
白名单外回落默认 → 同 client → 限流 → allow-list（更紧）→ 同租户 → 受众匹配。

| 情况 | 结果 |
| --- | --- |
| 缺省关闭，跨租户 | 拒绝（行为与 Step 9 完全一致） |
| 开启且调用方绑定该资源 | 放行，审计 `CALLER_AUDIENCE_MATCH` |
| 开启但调用方未绑定该资源 | 拒绝，审计 `AUDIENCE_MISMATCH` |
| token 未携带 `resource` | 拒绝（没有受众事实可匹配） |
| 配置了 `client-allow-list` | 仍以 allow-list 为准，受众匹配不得放宽更紧的分区 |

## 1.5 已完成（增量 5：管理面写入 API，操作日志而非审计）

按用户口径：写入面**不发 `sys_iam_audit_record` 审计事件**，用 `@OptLogRecord` 记操作日志即可。

| 接口 | 语义 |
| --- | --- |
| `POST /resource/save` | 登记或更新资源目录行；URI 规范化、范围仅 TENANT/PLATFORM、版本 CAS |
| `POST /resource/status` | 启用/停用资源行（停用即运行期失败关闭，不删除共享绑定） |
| `POST /binding/save` | 为应用登记或更新资源绑定；必须命中同租户可见且已启用的资源 |
| `POST /binding/remove` | 删除应用资源绑定（不删除共享目录行） |

写入端与运行期读取共用同一套 fail-closed 规则：绑定要求应用 profile 行存在、资源已登记且启用、
租户私有资源与绑定应用同租户（平台共享资源例外），因此不会产生"写了但运行期看不到"的行；
版本冲突（`expectedVersion` 不匹配）按可修复错误拒绝，更新必须显式带版本，新建必须不带。

操作日志：四个写端点全部声明 `@OptLogRecord`（分类 + 带业务参数占位），并新增契约测试
`ApplicationResourceCatalogControllerOptLogTest` 强制"写端点必须有操作日志、只读端点不得有"。
本增量不写审计事件，也不引入缓存。

## 1.6 已完成（增量 6：写入面两条安全预检——用户 2026-10-16 决策）

1. **停用前预检绑定**：`updateResourceStatus(enabled=false)` 先统计该资源仍处于启用状态的绑定数量，
   大于 0 时拒绝并回报数量，提示先解除绑定；停用一旦生效，那些应用的运行期读取会立刻失败关闭。
   统计**跨租户但只返回数量**：平台共享资源可能被其它租户绑定，返回 appId 会把跨租户应用信息
   泄露给执行停用的管理员，因此刻意不返回标识。
2. **`PLATFORM` 行仅 master 租户可维护**：判定同时覆盖"新建或改为 PLATFORM"与"修改既有 PLATFORM 行"
   两种情况，当前租户缺失时同样拒绝（fail-closed）。否则非 master 租户既能把平台行改成租户私有行，
   也能把租户行提升为平台共享；master 租户标识取 `OauthConstant.APP_ID_MASTER`。

## 1.4 已完成（增量 4：管理面只读 API）

新增 `ApplicationResourceCatalogController`（`/admin/application/resource-catalog`，走既有 `/admin/**` 安全边界）与
只读服务 `ApplicationResourceCatalogService`：

| 接口 | 语义 |
| --- | --- |
| `GET /profile/{appId}` | 该应用的协议 profile、版本与**当前有效资源绑定**；未登记/停用/非法配置时 `data` 为 null（fail-closed，不回落默认） |
| `POST /page` | 资源目录分页（resourceScope / enabled / keyword 过滤） |
| `POST /list` | 启用资源列表，供前端下拉选择 |

关键设计：绑定视图**直接复用运行期同一份 fail-closed 查询**（`ApplicationProtocolProfileQuery`），
因此"前端看到的可选资源"与"运行期允许的 `resource`"永远同源，不会出现前端列表与准入集合分叉。
租户隔离沿用宿主既有租户行策略（三张新表都已登记为租户数据表），本实现不再叠加第二套可见范围规则。

本控制器**只读**：目录与绑定的写入（含审计与版本）+ 基线清单登记属后续管理面议题；新增路由已登记进
`PhaseZeroArchitectureBaselineTest` 的路由清单。

## 1.3 已完成（增量 3：audience-policy 从声明变为生效）

框架新增部署级受众策略端口 `AuthorizationAudiencePolicy`，**只有一个应用点**：令牌签发前
（`TokenIssuanceSupport.issueTokens`）。授权码、刷新、client credentials 与扩展 grant 共用该判定，
因此不存在绕过受众策略的 grant 路径；`resource` 是否属于该 client 的登记集合仍由调用方先校验。

- `PASS_THROUGH`（缺省）：请求带什么签发什么，未带不写 `aud` —— 与历史行为完全一致；
- `REQUIRED_RESOURCE`：未携带 `resource` 时抛 `invalid_target`，不签发没有受众的 JWT；
- `DEFAULT_CLIENT`：未携带 `resource` 时回退 `aud=client_id`（资源服务器必须显式接受）。

宿主 `ApolloAudiencePolicyConfiguration` 把 `spark.iam.protocol-plane.audience-policy` 映射为该端口，
且只在显式配置 `protocol-plane.issuer` 时注册——未启用协议面契约的存量部署仍然落回历史行为。

行为边界（需要对外说清）：`required-resource` 的拒绝发生在**令牌签发**时（`/oauth/token` 返回
`invalid_target`），而不是授权端点入口；授权端点仍按既有语义校验 `resource` 的格式与登记集合。

## 1.2 已完成（增量 2：SP4-2 运行期 resource/audience 读路径贯通）

核实结论：框架侧**已经**强制 `resource` 必须是绝对 URI、不含 fragment 且落在
`RegisteredClient.resourceIndicators()` 内，否则 `invalid_target`（`AuthorizationEndpointRoute.validateResourceIndicator`
与 token 侧 `ScopeResolver.resolveResourceIndicator`）；Step 1 也已交付 fail-closed 的绑定读取契约
（`ApplicationProtocolProfileQuery`，读取时校验租户、启停、版本与资源可见范围）。缺的只是宿主侧接线，
本次补齐：

- `RegisteredClientSnapshot` 新增 `resourceIndicators`（来源必须是服务端目录与绑定，不接受请求参数）；
- `DatabaseRegisteredClientSnapshotQueryAdapter` 注入 `ApplicationProtocolProfileRepository`，把应用绑定映射进
  快照；**profile 行缺失时返回空集合而不是拒绝客户端**——存量部署可能尚未执行种子脚本，此语义等价于
  "该客户端不得指定 resource"，与框架默认一致；
- `RegisteredClientSnapshotAssembler` 把 `resourceIndicators` 映射到框架 `RegisteredClient`；
- 测试：适配器 2 项（绑定进入快照、无 profile 时为空集合且不拒绝）、装配链 2 项（框架客户端携带绑定集合、
  无绑定时为空集合不回落默认受众）。

发布影响：这是 SP4-2 的**兼容性分水岭**。此前宿主从不映射 `resourceIndicators`，因此任何携带 `resource`
的授权请求都会被框架拒绝（fail-closed）；本增量之后，只有"已绑定该 resource"的客户端才能成功携带它。
上线前必须为每个需要资源的应用登记绑定，否则这些应用的 `resource` 请求仍是 `invalid_target`。

## 1. 已完成（SP4-1 issuer / capability 配置与启动校验）

框架（`spark-iam`）：

- `AuthorizationServerWebSettings` 新增 `jwksEnabled` / `discoveryEnabled`（缺省 `true`），版本无关配置
  `spark-iam.authorization-server.jwks-enabled` / `.discovery-enabled`；
- 两条发行线的 MVC 注册器按能力跳过 JWKS / Discovery 路由，Discovery 文档仅在 JWKS 能力开启时发布
  `jwks_uri`——避免"配置说关闭、端点仍在发布"的静默分叉；
- 两线各补 1 项注册器测试（能力关闭时只剩 userinfo 路由）。

宿主（`spark-iam-server`）：

- 新增 `spark.iam.protocol-plane.*` 配置（`issuer` / `oauth-metadata` / `oidc-enabled` /
  `access-token-format` / `audience-policy`），作为**部署级**能力声明；
- 新增 `ApolloProtocolPlaneContractValidator`：强制"JWT 必须发布 JWKS""OIDC 必须发布 Discovery"
  "protocol-plane issuer 必须等于框架生效 issuer""token 格式只支持 jwt"；任一不一致阻断启动；
- 校验器只在 `spark.iam.protocol-plane.issuer` 显式配置时生效，存量部署零影响（新增配置块即启用契约）。

```yaml
spark:
  iam:
    protocol-plane:
      issuer: https://iam.example.com     # 必须等于 spark-iam.authorization-server.issuer
      oauth-metadata: true
      oidc-enabled: true
      access-token-format: jwt            # 本期仅 jwt
      audience-policy: required-resource  # required-resource | default-client
```

## 2. 未完成

- **SP4-2**：resource 目录/应用绑定 → 运行期 `resourceIndicators` 贯通与 `invalid_target` 判定未实现；
  管理面只读 API（前端不写死 resource）未实现。
- **SP4-3**：`kid` overlap 与统一域名透明代理的验收证据属部署阶段；框架侧公钥-only 与 Discovery 契约
  已由既有 golden 覆盖，本增量只补能力开关一致性。
- **SP4-4**：introspection 策略仍以"同租户"为跨客户端依据，未引入 `aud` / `resource` 命中判定。
- **SP4-6**：协议面负向矩阵的真实环境联调未执行。
- 未 commit（本轮增量尚未提交）、未发布、未改 Nacos。

## 3. 风险

- 能力开关是**部署级**的：同一 issuer 不得按调用方（`client_id`、来源 IP、Header）返回不同的 JWKS/Discovery，
  否则会出现"同一 URL 对不同逻辑调用方表现为不同协议面"。网关只能做透明路由，不能改内容。
- 开启 `spark.iam.protocol-plane` 配置块即启用启动校验：若环境的 `spark-iam.authorization-server.issuer`
  与实际对外地址不一致，会直接拒绝启动（这是期望行为，但需要在发布前核对 Nacos 值）。
- `audience-policy` 目前只是声明，尚未参与签发判定（SP4-2 落地后才生效）；在 SP4-2 完成前不要对外承诺
  "缺少 resource 会被拒绝"。

## 4. 下一步（落地已核实的缺口）

1. **SP4-2（运行期贯通）**：
   - `RegisteredClientSnapshotAssembler` 目前只映射 scope/grant/重定向等字段，**未映射 `resourceIndicators`**；
     需要把 `sys_application_resource_binding`（Step 1 已建表）读入快照并映射到框架 `RegisteredClient`；
   - `DatabaseRegisteredClientSnapshotQueryAdapter` 需要补绑定表 join（`ApiResource.defaultAudience` 列已存在）；
   - 框架侧在授权请求校验增加"`resource` 必须落在 `resourceIndicators` 内"的判定，未命中返回
     `invalid_target`（当前只拒绝空 `resource`）；`audience-policy=required-resource` 时缺 `resource`
     同样拒绝；
   - 管理面只读 API 暴露资源目录与绑定，前端不写死 resource。
2. **SP4-4**：给内省策略增加 authorization context 输入（token `aud` / `authorized_resource` / scopes），
   支持"caller 命中 token audience"作为跨客户端放行依据（默认仍关闭、仍 fail-closed）。
3. **SP4-3 / SP4-6**：随发布在目标环境做 `kid` overlap 与统一域名透明代理验收、跑协议面负向矩阵。

## 5. 验证命令与结果

```sh
# 框架两线
cd spark-iam && JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl iam-core,iam-authorization-server,iam-client-configuration,iam-oauth2-client,iam-oidc-client,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am
JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn -o test -pl iam-core,iam-authorization-server,iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am -Dspark.test.redis-server=/private/tmp/redis-7.2.7/src/redis-server
# 宿主
cd spark-iam-server && JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server,user-web-bff -am
```

| 范围 | 结果（增量 1） | 结果（增量 2） |
| --- | --- | --- |
| 框架 Boot2 | BUILD SUCCESS，1952 项，失败/错误/跳过 0（35.643 s） | 本增量未改框架 |
| 框架 Boot3 | BUILD SUCCESS，2037 项，失败/错误/跳过 0（33.989 s） | 本增量未改框架 |
| 宿主 | BUILD SUCCESS，1824 项，失败/错误 0，跳过 7 | BUILD SUCCESS，1828 项（增量 2）/ 1832 项（增量 3），失败/错误 0，跳过 7 |

增量 3：框架 Boot2 1955 项、Boot3 2040 项（各 +3 受众策略测试），宿主 1832 项（+4 策略装配测试）；
日志 `/private/tmp/spark-step10b-*.log`。

新增测试：增量 1 —— 协议面能力校验 8 项（一致组合通过、非 JWT 格式拒绝、JWT 缺 JWKS 拒绝、OIDC 缺
Discovery 拒绝、issuer 不一致拒绝、缺 issuer 拒绝、未装配协议端点时跳过能力交叉校验、非法受众策略取值
拒绝）、两线注册器能力开关各 1 项；增量 2 —— 适配器 2 项、装配链 2 项。

## 6. 变更文件清单

框架：`iam-web-core` 的 `AuthorizationServerWebSettings` / `AuthorizationServerWebConfiguration` /
`AuthorizationServerConfigurationSettings` / `AuthorizationServerWebCoreInfrastructureFactory`，
两条发行线的 `AuthorizationServerMvcEndpointRegistrar` 与 `AuthorizationServerMetadataService` 及其测试。

宿主：`ApolloProtocolPlaneProperties`、`ApolloProtocolPlaneContractValidator`（新增），
`ApolloProtocolCoreConfiguration` 注册属性绑定，`ApolloProtocolPlaneContractValidatorTest`（新增）。

## 7. 未决事项及影响

发布参数新增：`spark.iam.protocol-plane.{issuer,oauth-metadata,oidc-enabled,access-token-format,audience-policy}`
与 `spark-iam.authorization-server.{jwks-enabled,discovery-enabled}`；其中协议面配置块**只在新环境显式配置**，
不配置即维持现状（无启动校验）。`audience-policy` 在 SP4-2 完成前不产生运行期效果，需在发布说明中明确。
