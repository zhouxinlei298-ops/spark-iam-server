# Step 8：BFF PAR（进行中，增量 1：宿主存储接线）

日期：2026-10-16。状态：**Step 8 完成**（SP2-8 完成、SP1-4 完成：框架内授权 URL 构造已收敛为一处）。

## 1. 已完成（增量 1：宿主 PAR 存储接线）

新增 `PushedAuthorizationRequestStoreConfiguration`（`iam.protocol.infrastructure.par`），按部署级开关
`spark-iam.authorization-server.par.enabled` 注册 Redis 存储 Bean：

- 存储实现复用 Step 5 的 `RedisPushedAuthorizationRequestStore`，键前缀复用宿主既有
  `CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX`（`spark_authorization:`），实际键形如
  `spark_authorization:par:v1:{callerHash}:request|token|chain:<hash>`。
- **默认关闭**：不配置该开关时不注册 Bean，框架侧 PAR 端点、Discovery 字段与 `/authorize` 的
  `request_uri` 消费全部不可达（与 Step 6/7 的框架默认一致）。
- **开启必须有 Redis**：开关为 true 但缺少 `RedisOps` Bean 时启动失败，不回落内存实现；多实例下内存存储
  会让同一引用在不同节点互不可见。
- TTL 沿用框架配置 `spark-iam.authorization-server.par.request-uri-ttl-seconds`（默认 60，10～300）。
- 回滚：把开关置回 false 即让端点与 Discovery 字段一起消失；回滚前需确认没有客户端仍在跳转已签发的
  `request_uri`，否则这些用户要重新发起登录。

## 1.1 已完成（增量 2：宿主 BFF 走 PAR + 框架 URL 构造）

框架（`spark-iam`）：

- `OAuth2AuthorizationUrlBuilder` 新增 `buildWithRequestUri(registration, requestUri)`：PAR 模式跳转地址
  只带 `client_id` 与 `request_uri`，与直接模式共用同一个 URL 构造入口；缺少 PAR 端点或引用为空时
  fail-fast。新增 2 项测试（跳转地址精确断言 + 无 PAR 端点拒绝）。

宿主（`user-web-bff`）：

- 新增 `OAuth2ParClient` Bean（`RestTemplateOAuth2ParClient` + 受限出站 RestTemplate，与令牌撤销同一套超时约束）。
- `BffAuthenticationApplicationService` 新增统一的投递方法：注册配置了 PAR 端点且装配了 PAR 客户端时，
  授权参数（含恢复链的 `recovery_token`）经 PAR 提交，浏览器只带 `client_id` + `request_uri`；否则保持
  既有直接参数跳转。登录与"可恢复超时后的有限重启"两条路径都走该方法。
- 日志只记录投递方式与 registrationId，不写 `request_uri` 与 `recovery_token`。
- 新增 `BffStorageModeContractValidator`：`spark-iam.bff.storage-mode=in-memory` 必须由部署显式声明
  `spark-iam.bff.allow-in-memory=true` 才放行，否则启动失败（多实例共享事务与恢复预算）。

框架侧改动后**已再次在本地仓库 install**（计划规定的"框架测试 → 本地 install → 消费方测试"顺序），
宿主因此能编译依赖新增 API。

## 1.2 已完成（增量 3：SP1-4 收敛——框架内只剩一处授权 URL 构造）

- `iam-bff-core` 新增 `BffAuthorizationParameters`（中立参数）与 `BffAuthorizationUrlRenderer`（渲染端口）；
  `BffLoginCoordinator` 删除自带的 URL 拼接，改为产出参数后交给注入端口渲染（构造器签名变更属破坏性调整，
  外部宿主需注入实现）。
- 两条发行线的 BFF 自动配置新增 `OAuth2ClientAuthorizationUrlRenderer`：直接模式委托
  `OAuth2AuthorizationUrlBuilder`，PAR 模式先经 `OAuth2ParClient` 推送再生成
  `client_id + request_uri` 跳转地址；`BffClientRegistration` 不需要新增 PAR 字段（PAR 端点与凭据来自
  客户端注册仓库）。渲染器 Bean 需要 `spark-iam.bff.registration-id`，未配置时不装配。
- `IamBffProperties` 新增 `registration-id`；两条发行线的 BFF 父 POM 补齐 `iam-oauth2-client` 依赖管理。
- 边界测试登记新增的镜像源码，继续强制两线一致；`BffLoginCoordinator` 不再包含任何 URL 拼接。

## 2. 未完成

- 未 commit、未发布、未改 Nacos、未做目标环境验收。
- `BffLoginCoordinator` 构造器签名变更需要外部宿主（如 `apollo-iam-server` 的 BFF）按其计划同步接入，
  本仓不代为修改。

## 3. 风险

- 宿主现在依赖本地 install 的框架 SNAPSHOT；换机器或清空本地仓库后需按同样顺序先安装框架再构建宿主。
- 开关打开后，本部署会立即对外发布 `pushed_authorization_request_endpoint`（`require=false`），即
  "PAR 可用但不强制"。此时若 BFF 尚未切换，行为与现在一致；切换后需保证回滚顺序（先关 BFF 侧 PAR，
  再关服务端开关）。
- 参数严格性（Step 7 冻结）：跳转 URL 只能有 `client_id` 与 `request_uri`，BFF 改造时必须保证不带其它
  查询参数。

## 4. 下一步

1. SP1-4 收尾：按上文方案把 `BffLoginCoordinator` 的 URL 构造收敛到框架客户端（含两线 BFF starter 测试）。
2. 计划收尾时按 §11 第 25 项产出**部署参数清单 + 对现有部署的影响评估**（用户要求，发布前置）。

## 5. 实际检查结果

spark-iam：HEAD `51e0efb74264cfa7d3cef9819170d9402d530a55`；本步只改 `iam-oauth2-client` 的
`OAuth2AuthorizationUrlBuilder` 与其测试。
spark-iam-server：HEAD `81d9be4051b50b87095a095cbe0512cc00e59215`；本步新增 2 个主代码类、1 个校验器、
3 个测试类，并改 `BffRuntimeConfiguration` / `BffAuthenticationApplicationService`。

宿主 BFF 的登录与恢复投递路径由真实框架 `OidcAuthorizationRequestService` + `OAuth2ParRequest.fromAuthorizationRequest`
驱动（PAR 客户端在测试中替换为 mock，便于断言投递参数），不是只断言"方法被调用"。

## 6. 变更文件清单

- `authorization-server/src/main/java/org/apollo/oauth/iam/protocol/infrastructure/par/PushedAuthorizationRequestStoreConfiguration.java`（新增）
- `authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/par/PushedAuthorizationRequestStoreConfigurationTest.java`（新增）
- `user-web-bff/.../application/service/BffAuthenticationApplicationService.java`（PAR 投递）
- `user-web-bff/.../infrastructure/config/BffRuntimeConfiguration.java`（PAR 客户端 Bean、存储模式校验器）
- `user-web-bff/.../infrastructure/config/BffStorageModeContractValidator.java`（新增）
- `user-web-bff/.../infrastructure/config/BffStorageModeContractValidatorTest.java`（新增）
- `user-web-bff/src/test/.../BffServiceTest.java`、`BffRecoveryRetryTest.java`、`BffControllerTest.java`、
  `BffTestSupport.java`（PAR 登录/恢复断言与测试夹具）
- `iam-oauth2-client/.../OAuth2AuthorizationUrlBuilder.java` 及其测试（框架，PAR 模式 URL 构造）
- `docs/implementation-plans/iam-admission-par-host-plan-20261013.md`（批准口径与 S8 前置条件修正）
- `docs/implementation-plans/spark-iam-overall-implementation-plan-20261015.md`（§11 新增第 21–24 项决策）
- `docs/implementation-plans/spark-iam-step8-bff-par-20261016.md`（本文件）

## 7. 验证命令与结果

```sh
# 框架安装（本地仓库，计划规定顺序）
cd spark-iam && JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o install -DskipTests \
  -pl iam-core,iam-authorization-server,iam-web-core,iam-redis,iam-oidc-protocol,iam-oauth2-client,iam-client-configuration,iam-oidc-client -am

# 宿主 reactor
cd spark-iam-server && JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server -am
```

- 框架 install：BUILD SUCCESS，18.954 s；日志 `/private/tmp/spark-step8-framework-install.log`。
- 框架 install（含增量 2）：BUILD SUCCESS，8.416 s；日志 `/private/tmp/spark-step8-framework-install2.log`。
- 宿主 reactor（含 BFF）：BUILD SUCCESS，1806 项，失败/错误 0，跳过 7（既有环境条件跳过），1:08 min；
  日志 `/private/tmp/spark-step8-host-full.log`。
- 框架两线 reactor：Boot2 1951 项、Boot3 2036 项，失败/错误/跳过 0；日志
  `/private/tmp/spark-step8-boot2.log`、`/private/tmp/spark-step8-boot3.log`。
- 框架 BFF 模块：Boot2 线（core/redis/web/autoconfigure）389 项通过；Boot3 线（`-f
  iam-bff-parent/iam-bff-spring-boot3-parent/pom.xml`，JDK 21）4 项通过。注意 `-pl iam-bff-parent` 只构建
  聚合 POM、不会构建子模块，必须显式列模块或用 `-f`；上一版记录里"BFF 模块通过"是聚合器结果，已更正。
- 新增/变更测试：PAR 存储接线 3 项、BFF 存储模式校验 4 项、BFF 登录 PAR 投递 1 项、BFF 恢复链 PAR 投递 1 项、
  URL 构造器 2 项、BFF 授权跳转渲染器 3 项（两线各 3 项）、`BffLoginCoordinator` 2 项，全部通过。

上述结果代表本地编译与单测通过；未做目标环境执行、发布或真机验收。

## 8. 未决事项及影响

- 客户端级强制 PAR 的登记面仍未实现（§11 第 22 项），Step 8 结束前不改行为：开关只让 PAR 可用，不强制。
- 旧 `recovery_token` 直接入口退役（§11 第 23 项）需要 BFF 迁移完成后的使用量观测，本增量未触碰该链路。
- 公开客户端策略（§11 第 21 项）已冻结为不支持，本增量不提供公开客户端路径。
- 部署参数清单与影响评估（§11 第 25 项）合并到计划收尾产出；本文件已列全 Step 8 新增的配置键，
  收尾清单可直接引用：`spark-iam.authorization-server.par.enabled`、`spark-iam.bff.allow-in-memory`，
  以及既有但首次生效的 `spark-iam.oauth2.client.*.par-endpoint` / `require-par`、
  `spark-iam.authorization-server.par.request-uri-ttl-seconds`。
