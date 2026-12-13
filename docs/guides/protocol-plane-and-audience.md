# 协议面能力与 Token 受众（SP9-4）

回答两个问题：**能力开关放哪里**（部署级在 Nacos，应用级在数据库，密钥不落配置中心），
以及**一次不一致的配置会让进程怎么死**（启动期拒绝，而不是运行期分叉）。

机制图：[protocol-plane-configuration-sources.drawio](../diagrams/process/oauth/protocol-plane-configuration/protocol-plane-configuration-sources.svg)
（`../diagrams/protocol-plane-configuration-sources.png` 可直接预览）。

## 1. 分层事实来源

| 层 | 位置 | 内容 |
| --- | --- | --- |
| 部署级能力声明 | Nacos / 部署配置 `spark.iam.protocol-plane.*` | `issuer`、`oauth-metadata`、`oidc-enabled`、`access-token-format`、`audience-policy` |
| 框架端点开关 | 同一份部署配置 `spark-iam.authorization-server.*` | `jwks-enabled`、`discovery-enabled`、`issuer` |
| 应用级事实 | 数据库 | profile、资源目录、应用资源绑定（见 [application-profile-and-resource-catalog.md](application-profile-and-resource-catalog.md)） |
| 密钥 | 文件 / secret manager | JWKS 私钥；不写进配置中心，也不进仓库与日志 |

同一 issuer 的 JWKS/Discovery 内容不随 `client_id`、来源 IP 或 Header 变化：能力切换必须改部署配置并重启。

## 2. 配置样例

```yaml
spark.iam:
  protocol-plane:
    issuer: https://iam.example.com                       # 必填才启用校验与受众策略
    oauth-metadata: true
    oidc-enabled: true                                    # true 时要求 discovery-enabled=true
    access-token-format: jwt                              # 仅支持 jwt
    audience-policy: required-resource                     # required-resource | default-client
spark-iam:
  authorization-server:
    issuer: https://iam.example.com                        # 必须与上面的 issuer 完全一致
    jwks-enabled: true
    discovery-enabled: true
```

**`issuer` 与 `audience-policy` 必须成对显式写出**：只设 `issuer` 会启用代码默认值 `required-resource`，
即“缺 `resource` 的客户端立刻换不到令牌”。

## 3. 启动期校验（不通过即拒绝启动）

校验器 `ApolloProtocolPlaneContractValidator` 只在配置了 `spark.iam.protocol-plane.issuer` 时生效，规则：

1. `access-token-format` 只允许 `jwt`；JWT 部署必须保持 `jwks-enabled=true`（否则资源服务器无法验签）；
2. `oidc-enabled=true` 必须同时 `discovery-enabled=true`；
3. `spark.iam.protocol-plane.issuer` 必须等于框架生效的 `spark-iam.authorization-server.issuer`；缺失视为部署错误；
4. `audience-policy` 必须是已登记枚举（构造期即校验，写错值直接失败）。

框架端点未装配时（`AuthorizationServerWebSettings` 为空）不做“声明了却不生效”的分叉判断——此时不存在该分叉。

## 4. 受众策略的生效点与出口

| 策略 | 行为 | 失败表现 |
| --- | --- | --- |
| `required-resource`（默认） | 授权请求必须携带 RFC 8707 `resource`，且落在应用绑定集合内 | 缺失或未绑定：`invalid_target`（400），**不签发无受众 JWT** |
| `default-client` | 允许第一方在缺 `resource` 时回退 `aud=client_id` | 资源服务器必须显式接受该值 |

策略只在**签发期**（`TokenIssuanceSupport.issueTokens`）应用一次；`/authorize` 侧只校验 `resource` 是否在绑定集合内。
refresh 请求改变了受众同样 `invalid_target`（沿用既有“不得改变受众”校验）。

## 5. 对外契约（Discovery / JWKS）

- Discovery（`/.well-known/oauth-authorization-server`、OIDC 变体）与 JWKS 路由只有在对应开关为 `true` 时才注册；
  能力开关为 `false` 时不该出现的字段不会出现。PAR 启用后额外出现
  `pushed_authorization_request_endpoint` 与 `require_pushed_authorization_requests`。
- 契约形状由 golden 向量锁定：`spark-iam/docs/golden/oauth2-protocol-mvc-v1.json` 中的
  `discovery`、`discovery-par-enabled`、`discovery-operational-minimal`、`jwks`、`jwks-rotation-public-only`。
- 前端与资源服务器只消费服务端下发的文档，不写死 resource、不猜 audience。

## 6. 错误矩阵

| 触发条件 | 对外表现 | 处置 |
| --- | --- | --- |
| `access-token-format` 非 `jwt` | 启动失败 | 改回 `jwt`；一期不引入 opaque token |
| `jwks-enabled=false` 但 access token 是 JWT | 启动失败 | 置回 `true`（JWT 部署必须发布 JWKS） |
| `oidc-enabled=true` 且 `discovery-enabled=false` | 启动失败 | 二者一致；只做纯 OAuth 时显式关 `oidc-enabled` |
| `protocol-plane.issuer` 与框架 `issuer` 不一致或缺省 | 启动失败 | 修正为同一对外稳定 issuer |
| `audience-policy` 写错枚举 | 启动失败 | 取值仅 `required-resource` / `default-client` |
| `required-resource` 下缺 `resource` | `/oauth/token` 返回 `invalid_target`（400） | 先绑定资源或显式改 `default-client`（回退动作需评估） |
| `resource` 未绑定 | `/oauth/authorize`、`/oauth/token` 返回 `invalid_target` | 见资源目录指南 |

## 7. 回滚

- 受众策略：显式把 `audience-policy` 改为 `default-client`（比删除 `protocol-plane.issuer` 更可控，
  因为删除会同时关掉启动校验）。
- 协议面能力：把 `jwks-enabled` / `discovery-enabled` 置回 `true`；JWT 与 OIDC 部署不允许长期关闭。
- 启动校验本身没有单独开关：它由 `spark.iam.protocol-plane.issuer` 的存在决定；删除该键即回到历史行为。

## 8. 验证命令

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server -am \
  -Dtest='ApolloProtocolPlaneContractValidatorTest,ApolloAudiencePolicyConfigurationTest'
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server,user-web-bff -am
```

框架侧用 golden 向量与 `OAuth2ProtocolMvcGoldenTest` 复核 Discovery/JWKS 契约形状（Boot2 与 Boot3 两线都要跑）。

## 9. 未完成

1. **SP4-3**：`kid` overlap 轮换与统一域名透明代理下 issuer / JWK Set 不被改写的验收，待目标环境。
2. **SP4-6**：协议面负向矩阵（关闭、缺失、不匹配路径）在 dev/test 的真实联调，待目标环境。
