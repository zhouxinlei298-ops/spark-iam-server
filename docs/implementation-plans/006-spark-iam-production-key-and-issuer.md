# SparkIAM 生产 Issuer 与受管 JWK 配置

> 文档有效性（2026-10-19）：有效操作参考；参数和环境前提在执行前逐项核对。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

本说明对应迁移分支 `codex/spark-iam-migration`。它不是启用指令：只有完成调用方契约、Redis、客户端数据和灰度验收后，才可以将 `spark-iam.enabled` 切为 `true`。

## 1. 固定 Issuer

由运行团队选择一个公开、稳定且仅属于该授权服务器的 HTTPS 地址，例如 `https://iam.example.com`。该值不能根据 Pod 地址、主机名、端口或请求 Host 推导；预发和生产必须使用不同 issuer。

将以下配置放入受控部署配置（Nacos 或等价配置中心），不要提交真实地址到源码：

```yaml
spark-iam:
  enabled: true
  authorization-server:
    production-mode: true
    issuer: ${OAUTH_SERVER_ISSUER}
    dynamic-issuer: false
    storage-mode: redis
    key-mode: provided
    allow-legacy-secret: false
    pkce-policy: s256-only
    token-transports: [header]
    client-authentication-methods: [none, client-secret-post]
  flow:
    enabled: true
    session:
      ttl: 5m
      storage-mode: redis
spark:
  iam:
    authorization-server:
      signing-key:
        jwk-set-file: ${OAUTH_SERVER_JWK_SET_FILE}
```

`OAUTH_SERVER_ISSUER` 与 `OAUTH_SERVER_JWK_SET_FILE` 必须由部署环境注入。前者是非敏感的固定地址；后者仅是只读 secret volume 的绝对路径，不是 JWK 内容。宿主签名密钥配置使用 `spark.iam.authorization-server.signing-key.*` 命名空间（yaml 层级 `spark:` → `iam:` → `authorization-server:`，为宿主 spark-iam-server 私有键，不在 SparkIAM 框架属性模型内）；SparkIAM 框架属性仍使用 `spark-iam.authorization-server.*`（见上方 yaml）。发布前必须把旧 `oauth-server.*` 与旧 `apollo.authorization-server.signing-key.*` 键一次性迁移到新命名空间并删除旧键，应用不提供旧键兼容读取。**当前生产未启用 managed（`spark.iam.authorization-server.signing-key.managed.enabled=false`），文件模式为唯一签名源；2026-12-10 用户裁决触发 [pending/0006](pending/0006-signing-key-bootstrap-and-convergence-plan-20261209.md) 实施，阶段 0 已预置签名密钥引导代码与部署物料的 `bootstrap` 配置段（`managed=false` 下引导器不装配、该段零行为），生产切换按其第 9 节阶段 1 逐节点执行**；文件模式运维口径见 [003 runbook](003-spark-iam-productization-kt1-signing-key-runbook-20260815.md)「文件模式（当前态）」与「存量迁移」，设计依据与外部挂载迁移见 pending/0006 第 9 节。

`spark-iam.flow.session.storage-mode=redis` 显式启用 SparkIAM 共享 `FlowSessionStore`。会话按部署键前缀写入 Redis 并使用短 TTL；resume 使用 Lua GET+DEL 原子消费，Redis 异常直接向调用方传播，禁止回退进程内存。

## 1.1 前后端分离交互页

静态页面配置（`spark-iam.authorization-server.pages.*`）已移除，环境中不再需要 `OAUTH_SERVER_LOGIN_PAGE`、`OAUTH_SERVER_CONSENT_PAGE`、`OAUTH_SERVER_MFA_PAGE` 与 `OAUTH_SERVER_LOGOUT_REDIRECT`。交互页落点由 `authorization-server` 的宿主扩展点 `TenantInteractionPageUrlResolver` 按前端登记表（`apollo.interaction-frontends`）与租户绑定（`tenant_interaction_frontend`）解析；前端未登记该页面或缺少可信 `client_id` 时解析器返回 `null`，框架保留内置交互响应行为（不下发外部 location，退出确认页同样由宿主提供）。

交互参数只能通过服务端保存的 interaction 继续，不得拼接进页面 URL。`post_logout_redirect_uri` 不是对任意 RP 回调的放行：携带该参数时 SparkIAM 仍会与 `sys_application_client.logout_redirect_uri` 做精确匹配，不匹配或未提供时使用内置 `/` 默认跳转。

## 2. 受管 JWK Set

> **当前态标注（2026-12-10 更新）**：当前生产**未启用 managed**（`spark.iam.authorization-server.signing-key.managed.enabled=false`），本节所述 `jwk-set-file` JWK Set 文件模式是唯一签名源；2026-12-10 用户裁决触发 [pending/0006](pending/0006-signing-key-bootstrap-and-convergence-plan-20261209.md) 实施，阶段 0（引导代码 + bootstrap 配置预置）已完成，阶段 1–3 在前置条件核验后按第 9 节执行。本节内容描述文件模式的材料与轮换要求，不构成启用 managed 的指令。

1. 在企业密钥管理系统生成新的 RSA 签名 key，并分配新的 `kid`。当前仓库内的 JAP classpath 私钥应视为已泄露，不能复用。
2. 将**含私钥参数**的 JWK Set 写入 secret manager，并以只读文件挂载到应用容器；文件所有者应为运行用户、权限应限制为 `0400` 或更严格。不得写入 Git、Nacos、环境变量、日志或 ConfigMap。
3. JWK Set 的第一个 key 是活动签名私钥；随后的轮换 key 仅保留公钥参数，用于验证尚未过期的 token。`ManagedAuthorizationServerJwkSource` 会在缺少活动私钥时 fail-fast。
4. 正常轮换时，先发布“新私钥 + 旧公钥”，再让资源服务刷新 JWKS 缓存；旧 token 最大 TTL 到期后移除旧公钥。若当前私钥已经泄露，则不要保留旧公钥，必须撤销旧 token family 并强制重新认证。

SparkIAM 的 `/.well-known/jwks.json` 响应会过滤 RSA 私钥参数，因此对外只包含公钥元数据；仍应以 HTTP 回归测试验证响应没有 `d`、`p`、`q`、`dp`、`dq`、`qi` 或 `k`。

## 3. 启用前数据检查

- 标准 `password` grant 已移除，不得恢复。确需兼容密码或 CA 登录时，只能按[密码/CA 扩展授权生产验收计划](018-password-ca-extension-grant-production-validation.md)使用受控机密客户端的 `extension_password` 或 `ca` 扩展 grant；不得向 PC/WAP 公共客户端发放这两个 grant。
- 已迁移的 PC、APP、WAP 必须使用 `standard_pkce`：`app_secret` 为空，`grant_types` 不含
  `password`，启用 PKCE `S256`，且 authorization response type 为 `code`。
- `SERVER` 的 CA/mTLS 或其他机密客户端认证必须使用独立 app_id；不得复用前端客户端的
  secret 或证书。
- 使用 `client_secret_post` 的 `SERVER` 必须具有受管或已迁移为 `{sha256}` 的 secret，且只保留明确批准的 grant；使用 CA/mTLS 的 `SERVER` 必须完成证书校验与撤销策略配置。
- `client-authentication-methods` 必须同时包含 `none` 与 `client-secret-post`：前者只允许已登记的 PKCE 公共客户端以 `client_id` 换取授权码，后者只允许已登记的 `SERVER` 机密客户端；不得向公共客户端配置 secret。
- `Application.status` 与 `ApplicationClient.available` 都必须为 true；任一停用时新认证、授权和刷新必须失败。

当前适配器不会回退到 `master`。密码模式兼容必须由显式开关和客户端策略控制，不能以
`app_type` 自动降级安全策略。

## 4. 发布验证

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  mvn test -pl authorization-server -am \
  -Dtest=ApolloRegisteredClientRepositoryTest,ManagedAuthorizationServerJwkSourceTest,FileManagedAuthorizationServerJwkProviderTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DforkCount=0
```

生产部署还必须验证：固定 issuer 出现在 Discovery、ID Token 和内省响应；启动缺 issuer、JWK 文件或 Redis 时失败；JWKS 不含私钥；并按路线图完成 Authorization Code + PKCE、刷新轮换、OIDC、撤销、内省与 logout 的 HTTP 回归。

## 5. 切换与回滚门禁

SparkIAM 与已下线的 JAP 协议栈不能在同一 issuer、同一 `/oauth/*` 路径或同一 Redis
授权状态空间内并行提供服务。切换和回滚都必须以完整部署单元原子完成，不能通过单节点
回退或临时路由转发混用两个实现。

切换前，运行团队必须保存以下受控证据：

1. 已审批的 Nacos/环境配置版本、部署制品版本和固定 issuer；记录配置键名与校验结果，绝不导出 JWK、client secret、密码、授权码或 token。
2. Redis authorization、interaction、MFA 与撤销相关 keyspace 的可恢复备份，并完成一次隔离环境恢复演练；同时保存 `07` 数据脚本运行前的数据库备份或事务回滚证明。
3. 所有 `SERVER` Password/CA 兼容客户端的 `tenant_id + app_id + grant` 白名单，以及公共客户端不含这些 grant 的查询输出。
4. 新版本的 Discovery、JWKS、`/oauth/authorize`、POST `/oauth/token`、UserInfo、内省、撤销、logout 和外部 interaction 页面回归记录。

发生回滚条件（issuer/JWKS 异常、Redis 不可用、授权码或刷新轮换错误、客户端认证异常）时：

1. 停止新版本实例接收授权和 token 请求，撤出负载均衡后等待在途请求结束；不得让旧 JAP 与 SparkIAM 同时处理协议路径。
2. 恢复经审批的上一完整部署单元及其匹配的配置和 Redis/数据库状态。若已向外签发 SparkIAM token、授权码或刷新令牌，回滚版本不得尝试解析或续发它们。
3. 撤销或删除新版本签发的授权状态后，强制受影响客户端重新认证；用恢复后的 JWKS、Discovery 和 token 校验回归确认旧版本边界完整。
4. 保留故障时间窗、issuer、`kid`、部署版本和已执行撤销范围的审计记录，不记录任何凭据或 token 原文。

无法提供上述备份、恢复演练和原子回退能力时，不得将 `spark-iam.enabled` 切换到生产流量。