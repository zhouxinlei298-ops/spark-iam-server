# Step 6：PAR 端点交付（2026-10-16）

## 1. 已完成

SP2-2 与 SP2-4 的框架侧能力落地：RFC 9126 `POST /oauth/par` 端点、客户端认证、请求校验与归一化、
引用签发、Discovery 元数据与 RFC 6749 原生错误契约。

- 新增 `AuthorizationRequestValidator`，把授权端点的客户端/回调/response_type/scope/PKCE/prompt 校验抽成
  唯一实现，`AuthorizationEndpointRoute` 改为委托调用；PAR 与 `/authorize` 不再各有一份判定。
- 新增 `PushedAuthorizationRequestEndpointService`（Web 无关编排）与 `PushedAuthorizationEndpointRenderer`
  （成功 201 + no-store；错误按 PAR 契约渲染并把内部错误码收敛为 `server_error`）。
- 新增 `OAuth2PushedAuthorizationEndpointController`（Boot2 `javax` / Boot3 `jakarta` 薄适配）+
  `AuthorizationServerMvcEndpointRegistrar` 的 `POST` 注册；控制器只在 PAR 存储装配后存在。
- 端点路径纳入 `AuthorizationServerEndpointSettings`（默认 `/oauth/par`）、安全链放行集合与协议端点范围，
  因此客户端标识与租户由既有协议边界解析器绑定。
- Discovery 发布 `pushed_authorization_request_endpoint` 与 `require_pushed_authorization_requests`，
  端点字段只在 PAR 实际注册时出现。
- 新增共享 golden 向量 `discovery-par-enabled`（两线共用同一 fixture）。

配置（默认值 + 启动校验 + 回滚）：

| 键 | 默认 | 约束 |
| --- | --- | --- |
| `spark-iam.authorization-server.endpoints.par` | `/oauth/par` | 空白回落默认值；纳入协议端点范围 |
| `spark-iam.authorization-server.par.request-uri-ttl-seconds` | 60 | 10～300，非整数由 Binder 拒绝，越界启动失败（Step 5 已冻结） |
| `spark-iam.authorization-server.par.require-pushed-authorization-requests` | false | 置为 `true` 时启动失败：授权端点尚未消费 `request_uri`，不得声明未执行的强制策略 |

框架使用、错误矩阵与回滚见 [PAR 端点指南](../../../spark-iam/docs/10-par-endpoint.md)。

## 2. 未完成

- **宿主未接线**：`spark-iam-server` 未注册 `PushedAuthorizationRequestStore` Bean，因此本仓当前没有
  `POST /oauth/par` 路由、Discovery 也不发布 PAR 字段。这是刻意的：`/authorize` 消费 `request_uri`
  属于 Step 7，先开端点会让客户端拿到无法消费的引用。接线内容 = 一个 Redis 存储 Bean（+ Step 7 的消费）。
- **`/authorize` 消费 `request_uri`**（SP2-3）未实现，浏览器仍走裸参数链路。
- **AS 级强制 PAR**未启用（配置为 `true` 会被拒绝）；客户端级 `require_pushed_authorization_requests`
  登记（SP2-7）未实现。
- 未执行真实 Cluster/Sentinel 故障切换验收、目标环境联调、制品打包与发布；未 commit。

## 3. 风险

- 公开客户端是否允许使用 PAR 属计划未明确项（计划只写"按 OAuth 2.1 与项目基线确定"）。本步按
  fail-closed 实现为"必须完成客户端认证"，公开客户端暂时无法使用 PAR；放开需要单独确认。
- 端点注册与 Discovery 字段都由 `PushedAuthorizationRequestStore` Bean 是否存在决定，若宿主在多个环境
  装配不一致，会出现"某环境有 PAR、某环境没有"的协议面差异；部署前需按环境核对。
- PAR 在签发阶段完成全部请求侧校验，但资源/受众绑定（SP4）与主体相关判定（Consent/MFA）仍在后续链路；
  引用被消费前客户端参数没有任何效力，这一点必须在联调文档里说清。
- 内省/撤销/登出等端点沿用"未配置已启用集合即发布全部字段"的兼容语义；PAR 刻意不适用该语义，
  两类端点行为不同属有意设计，评审时需要留意。

## 4. 下一步

停止于 Step 6。用户回复"继续"后进入 Step 7：`/authorize` 解析并消费 `request_uri`，同时保持
interaction / Consent / MFA / Recovery 不回归；Step 7 之后才评估宿主接线与灰度。

## 5. 实际检查结果

spark-iam：分支 `feat-passkey`，HEAD `51e0efb74264cfa7d3cef9819170d9402d530a55`（与本轮开始一致）。
spark-iam-server：分支 `master`，交付前 HEAD `81d9be4051b50b87095a095cbe0512cc00e59215`，本轮只改文档，
未运行宿主 Java reactor（读操作确认宿主 `authorization-server/src` 无 `pushed_authorization` / `oauth/par`
引用，框架签名仅有新增重载与默认方法，不构成对宿主的破坏性变更）。

框架侧改动为 `iam-core` 契约、`iam-authorization-server` 校验器、`iam-web-core` 端点设置/渲染器/服务、
两条发行线的 MVC 控制器与自动配置、共享 golden fixture。

## 6. 变更文件清单

spark-iam（全部为本步改动）：

- `iam-core/.../response/contract/OAuth2ResponseContracts.java`（PAR 成功/错误契约）
- `iam-core/.../response/contract/OidcResponseContracts.java`（Discovery 两个字段）
- `iam-core/src/test/.../response/contract/ProtocolResponseContractTest.java`（字段顺序冻结更新）
- `iam-authorization-server/.../authorization/AuthorizationRequestValidator.java`（新增，抽取共享校验）
- `iam-authorization-server/.../routing/AuthorizationEndpointRoute.java`（改为委托共享校验器）
- `iam-web-core/.../configuration/AuthorizationServerEndpointSettings.java`（`par` 路径 + 构造重载）
- `iam-web-core/.../configuration/AuthorizationServerSecurityEndpoints.java`（放行 PAR 路径）
- `iam-web-core/.../configuration/AuthorizationServerWebSettings.java`（强制 PAR 标志）
- `iam-web-core/.../configuration/AuthorizationServerWebConfiguration.java`（`getPar()` / 强制标志默认方法）
- `iam-web-core/.../configuration/AuthorizationServerConfigurationSettings.java`（`endpoints.par`、`par.require-*`）
- `iam-web-core/.../AuthorizationServerWebCoreInfrastructureFactory.java`（PAR 元数据校验、发布集合、装配）
- `iam-web-core/.../server/par/PushedAuthorizationEndpointRenderer.java`（新增）
- `iam-web-core/.../server/par/PushedAuthorizationRequestEndpointService.java`（新增）
- `iam-spring-boot2-parent/iam-spring-web/.../mvc/OAuth2PushedAuthorizationEndpointController.java`（新增）
- `iam-spring-boot2-parent/iam-spring-web/.../mvc/AuthorizationServerMvcEndpointRegistrar.java`
- `iam-spring-boot2-parent/iam-spring-web/.../context/ProtocolEndpointOauthContextResolver.java`
- `iam-spring-boot2-parent/iam-spring-web/.../configuration/AuthorizationServerMetadataService.java`
- `iam-spring-boot3-parent/iam-spring-web-jakarta/...`（上述四类文件的 jakarta 对应实现）
- `iam-spring-boot2-parent/iam-spring-boot-autoconfigure/.../web/IamAuthorizationServerWebAutoConfiguration.java`
- `iam-spring-boot3-parent/iam-spring-boot3-autoconfigure/.../web/IamAuthorizationServerWebAutoConfiguration.java`
- 测试：两线 `PushedAuthorizationHttpContractTest`（各 15 项）、`AuthorizationServerMvcEndpointRegistrarTest`、
  `AuthorizationServerMetadataServiceTest`、`ProtocolEndpointOauthContextResolverTest`、
  `AuthorizationServerSecurityEndpointsTest`、`OAuth2ProtocolMvcGoldenTest`、两线 `ParPropertiesBindingTest`、
  两线 `IamAuthorizationServerWebAutoConfigurationTest`、`iam-web-core` 的
  `AuthorizationServerWebCoreInfrastructureFactoryTest` 与 `AuthorizationServerConfigurationSettingsTest`
- 文档：`docs/10-par-endpoint.md`（新增）、`README.md`、`docs/golden/oauth2-protocol-mvc-v1.json`

spark-iam-server（仅文档）：

- `docs/implementation-plans/spark-iam-step6-par-endpoint-20261016.md`（本文件）
- `docs/implementation-plans/spark-iam-overall-implementation-plan-20261015.md`
- `docs/implementation-plans/iam-admission-par-host-plan-20261013.md`
- `docs/implementation-plans/par-recovery-r07-contract-step4-20261016.md`

## 7. 验证命令与结果

工作目录 `spark-iam`，两条发行线串行执行，全部离线：

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test \
  -pl iam-core,iam-authorization-server,iam-client-configuration,iam-oauth2-client,iam-oidc-client,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am

JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn -o test \
  -pl iam-core,iam-authorization-server,iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am \
  -Dspark.test.redis-server=/private/tmp/redis-7.2.7/src/redis-server
```

Boot2：BUILD SUCCESS，1941 项，失败/错误/跳过均为 0，34.090 s；日志 `/private/tmp/spark-step6-boot2.log`。
Boot3：BUILD SUCCESS，2026 项（含 Step 5 的 12 项真实 Redis 测试，本轮用 `-Dspark.test.redis-server` 重跑以
避免跳过），失败/错误/跳过均为 0，30.095 s；日志 `/private/tmp/spark-step6-boot3.log`。

PAR 正向/负向矩阵（两线各 15 项，`PushedAuthorizationHttpContractTest`）：

| # | 场景 | 期望 |
| --- | --- | --- |
| 1 | `client_secret_post` 合法请求 | 201；`request_uri` 带 RFC 前缀、`expires_in=60`；no-store/no-cache；body 仅两个字段 |
| 2 | 消费引用 | 快照保留 client/回调/scope/state/nonce/PKCE/resource，租户来自绑定上下文 |
| 3 | 重复消费 | `invalid_request` |
| 4 | 省略回调（单登记） | 归一化补全为登记回调 |
| 5 | 缺少 secret | 401 `invalid_client` |
| 6 | secret 错误 | 401 `invalid_client`，不回显凭据 |
| 7 | Basic + 表单凭据（两种方式） | 400 `invalid_request`，附 `WWW-Authenticate: Basic` |
| 8 | 客户端停用 / 客户端未知 | 401 `invalid_client` |
| 9 | `response_type` 缺失 / 非 code | 400 `invalid_request` / 400 `unsupported_response_type` |
| 10 | 未登记回调 | 400 `invalid_request`，不回显入参 |
| 11 | PKCE 缺失 / 方法非 S256 / challenge 过短 | 400 `invalid_request` |
| 12 | scope 超范围 | 400 `invalid_scope` |
| 13 | 重复 `client_id` / `resource` 为空 | 400 `invalid_request` / 400 `invalid_target` |
| 14 | `prompt=none` 组合非法 | 400 `invalid_request` |
| 15 | 存储不可用 | 500 `server_error`，不含内部码与内部描述、无 `iam_error_code` |
| 16 | 无绑定上下文 / 绑定客户端不一致 / 无租户 | 500 `server_error`（fail-closed） |
| 17 | 请求携带 `tenant`/`tenant_id` 参数 | 201 且落库租户为绑定租户，响应不含参数值 |
| 18 | 已认证客户端与请求 `client_id` 不一致 | 401 `invalid_client`（服务层防御） |

装配与契约证据：`IamAuthorizationServerWebAutoConfigurationTest` 证明无存储时无 PAR 服务/控制器/路由与
Discovery 字段、有存储时三者同时出现且路由为 `POST /iam/par`；`AuthorizationServerMvcEndpointRegistrarTest`
覆盖注册/不注册；`OAuth2ProtocolMvcGoldenTest` 在两条发行线断言同一 `discovery-par-enabled` 向量；
`AuthorizationServerMetadataServiceTest` 覆盖未激活集合时不发布 PAR 字段；
`AuthorizationServerWebCoreInfrastructureFactoryTest` 覆盖强制 PAR 配置被启动期拒绝；
`ProtocolResponseContractTest` 冻结 Discovery 字段顺序。

上述结果代表本地编译与单测通过，不代表打包、发布或目标环境验收；本步未 commit、未安装制品、未改 Nacos。

## 8. 未决事项及影响

1. 公开客户端（`client_type=none`）是否允许 PAR：计划未定口径，当前 fail-closed 拒绝；影响后续是否需要
   兼容公开客户端的引用签发路径。
2. 强制 PAR 的开启时机：AS 级强制需等 Step 7 消费落地（配置为 `true` 目前启动失败）；客户端级
   强制登记属 SP2-7，两者顺序不能颠倒。
3. 宿主接线点：PAR 存储 Bean 的装配位置（宿主 `authorization-server` 配置类）与是否复用 Step 5 的
   Redis 适配器，需要在 Step 7 一并确认，避免出现"框架支持、宿主静默未开"的落差。
4. Step 4 契约中"存储不可用的最终 HTTP 映射"已在本步确定：`server_error` / 500，且不泄漏内部原因；
   Step 7 消费路径遇到存储故障时须沿用同一语义。
5. 客户端级强制 PAR 依赖框架服务端 `RegisteredClient` 的**有类型字段**（客户端能力计划 D-05）。该字段目前
   仍不存在，Step 7 做 `/authorize` 判定与 SP2-7 做登记/管理面时都必须先补齐它；在补齐之前，任何"客户端
   必须走 PAR"的判定都没有可信事实源，不得用 `attributes()` 字符串键代替。
