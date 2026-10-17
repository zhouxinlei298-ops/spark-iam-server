# 本地 PAR 与 introspection 联调准备（2026-10-17）

## 已验证

以 local profile、环境变量 APOLLO_SECURITY_KEY_DIR=/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark-iam-server/security 启动已构建宿主。为本次探测使用临时 initializer 开启服务端 PAR、关闭 OSS bucket-check/publication、密钥 bootstrap 和实例注册；没有修改 Nacos PAR/BFF 配置。该进程只用于协议探测，结束后停止。

本地 MySQL 为 127.0.0.1:3306/apollo_dev_iam，Redis 主机为 127.0.0.1，Nacos 为 127.0.0.1:8848；namespace 998b79c4-8597-47ac-851b-b459f2428ad6，DEFAULT_GROUP。

- OIDC Discovery 200，issuer=http://localhost:3000/api，PAR metadata 正常。
- 无凭据 401 invalid_client；未登记资源 400 invalid_target；无效恢复令牌 400 invalid_request。
- 正常 PAR 201，TTL 60，no-store；未知 client 消费 400，随后合法消费 302，重放 400。
- DB/Redis 健康 UP；OSS runtime OUT_OF_SERVICE，effectiveVersion=0，总健康 503。当前无生效版本，仍需核对 Nacos 发布快照、环境及签名/解密链路；不据此断言密钥错误或 MinIO 连通。
- MinIO 配置存在，但 endpoint 仍为 http://172.16.200.202:9000，属于开发资源；本轮没有执行 OSS 写入。
- 复制的 apollo-iam-server.yaml 数据库地址仍为开发库，完整跨仓库联调前必须本地化。

本轮仅完成 SparkIAM PAR HTTP 协议验证，尚未完成浏览器凭据登录、BFF callback、用户恢复正向链路和 Apollo IAM 跨服务验收。签发与消费测试在本地 Redis 中生成短期协议状态，不输出令牌/引用。

## 内省环境需要准备什么

1. 通过管理面创建独立 server/confidential 应用与协议客户端，app_id 为最终 introspection client_id。不要复用 master/BFF 或第三方业务客户端。
2. 授权方式 client_credentials；认证策略 client_secret_post；不需要授权码回调/response_types/PKCE。专用应用归属 platform-iam 租户（Apollo IAM 的专用租户），应用/客户端启用；跨租户目标必须显式登记 client-allow-list。
3. 通过管理面签发 active 且未过期的 client secret。使用 sys_application_client_secret 的凭据，不是 sys_application.app_secret；不手写 hash 或把明文放入仓库。
4. 用 scripts/sql/v1/mysql/0010-introspection-client-verify-mysql.sql 只读核对（将 @app_id 换成实际值）。专用调用方不得成为业务准入绑定。
5. SparkIAM 的 spark-user-iam.yaml 配置 iam.introspection.scope：先登记 trusted-callers，再 enabled=true；首轮保持 caller-audience-match=false，client-allow-list 明确填写本轮目标 token client IDs，限流保持 60/1m。关闭该能力时跨 client 的 active=false 是正常结果，不应为此放宽认证。
6. Apollo IAM 的实际 runtime Data ID 配 spark.iam.base-url=http://127.0.0.1:8701（本机直连，不带 /api）；introspection-client-id/secret 指向专用客户端。BFF 的 client-id/secret 继续使用自己的登记，二者不能因旧模板写着同值而复用。
7. 若验收业务准入，先登记实际资源 URI 和目标业务应用绑定，PAR 请求携带相同 resource，使 token 含预期 aud；Apollo admission 的 allowed-client-ids/tenants/scopes/audiences 与服务端事实一致。基础同租户内省不要求开启资源受众策略；业务准入所需 aud 不得省略或猜测。
8. 所有数据库、Redis、Nacos、Dubbo discovery 和 metadata namespace 均需本地化；localhost:3000 的两个前端若同时启动，必须分配不同端口并同步回调登记。OAuth issuer 以本地 SparkIAM Discovery 为准。

### SparkIAM 最小配置模板

以下为准备模板，尚未写入 Nacos；占位符必须换成管理面真实登记值。

```yaml
iam:
  introspection:
    scope:
      enabled: true
      trusted-callers: [<专用内省client_id>]
      client-allow-list: [<本轮目标token_client_id>]
      caller-audience-match: false
      cross-client-rate-limit: 60
      cross-client-rate-window: 1m
```

### Apollo IAM 最小配置模板

```yaml
spark:
  iam:
    base-url: http://127.0.0.1:8701
    introspection-client-id: <专用内省client_id>
    introspection-client-secret: <受保护凭据>
```

### 验收矩阵

- 专用调用方对允许的有效 token：200 active=true；核对 client_id/tenant_id/sub/scope，以及业务准入需要的 aud。
- 错误凭据：401；不要连续重试触发认证锁定。
- 非受信调用方跨 client、名单外、过期/撤销/未知 token：200 active=false。
- caller-audience-match=false 且不在显式 allow-list 的跨租户：active=false。
- 跨 client 限流/Redis 故障：fail-closed；范围外结果不得泄露 token 信息。

当前库已核对：五个启用的 server 应用均为 authorization_code refresh_token，未找到专用 client_credentials 调用方；上述应用没有 client_policy 行。资源目录/应用资源绑定各零行；仅有五条 profile 不能替代资源绑定。

## 增量：spark-user-web 真实浏览器 BFF 验收

用户明确指定前端 spark-user-web 并提供本地测试账号后，完成真实浏览器链路；不使用 mock、不手工伪造 session/code/token。

- 前端使用 spark-user-web 原有 pnpm dev，端口3000，/api 代理到 localhost:8701；没有修改前端源码或环境文件。
- 本地 Nacos spark-user-iam.yaml（同 namespace/group）已备份并 CAS 更新：服务端 par.enabled=true，TTL60，AS强制开关false；master registration 增加 par-endpoint=${apollo.deployment.internal-base-uri}/oauth/par、require-par=true。其他配置结构未变。
- 修改前MD5：543c07fd308ab5226493e86ad1e3e269；修改后MD5：3f9986448c82dc6096f5defae6501331。备份位于 /private/tmp/spark-local-par-20261017/bff-par.before.yaml（含受保护配置，不提交仓库）。本地开关为后续联调保留，开发Nacos未改。
- 真实操作：首页未登录跳转 → BFF服务端PAR → master租户交互登录页 → 用户凭据认证 → BFF callback → 首页与管理数据加载。
- 刷新页面仍保留登录，用户管理页面成功显示admin用户记录。
- 使用前端退出菜单 → 授权服务器退出确认 → 确认退出 → 回到登录页；随后再次凭据登录成功并加载管理数据。
- 服务端日志两次命中 BFF authorization request pushed via PAR | registrationId=master；callback failed/rejected/restarted 均0。浏览器最终error日志为空。
- 截图：/private/tmp/spark-local-par-20261017/bff-login-success.png、bff-user-list-success.png。截图不含用户密码、协议令牌或回调code。

本轮首次页面打开时后端仍在启动，出现一次前端500页；服务就绪后重新从首页进入即正常，未作为已确认产品缺陷。实际启动使用local profile及用户给定密钥目录；临时验证initializer仍关闭OSS后台写任务、密钥bootstrap和实例注册，不改变登录/协议认证与会话校验。前后端进程保留供继续联调。

结论：当前配置下，SparkIAM自身BFF的真实PAR登录、回调建会话、刷新保持、管理查询、注销与重新登录通过。尚未真实演练交互超时恢复正向链路、多实例和故障切换，也未验证Apollo IAM BFF/专用内省。OSS runtime effectiveVersion=0与503健康问题仍独立待处理，不能据登录通过推断发布就绪。

## 增量：prompt 保留修复与恢复探测

### 代码与测试

`user-web-bff` 新增受信任 `BffLoginContext`（return path + normalized prompt）。登录时持久化 prompt；可恢复超时重启消费一次后重新生成 state、nonce、PKCE，并再次推送原 prompt 和 `recovery_token`。Redis 新载荷用空字符串表示“明确无 prompt”；旧载荷缺字段收紧为 `login`。

本地通过：`mvn -o test -pl user-web-bff -am`，174 tests、0 failures、0 errors、2 skipped；宿主 `mvn -o package -pl authorization-server -am -DskipTests` BUILD SUCCESS。`git diff --check` 无问题。未提交。

### 运行中确认

- 8701 后端、3000 前端运行；DB/Redis UP，OSS runtime 仍因 effectiveVersion=0 独立 503。
- 只删除本地 Redis 中 admin 的 BFF session 后，保留授权服务器 SSO cookie，前端刷新直接完成无 prompt SSO 复用并重建一个 BFF session。脱敏观测记录：`/private/tmp/spark-local-par-20261017/prompt-recovery-browser-observations.json`。
- 发起 `prompt=login` 后，浏览器到达 master 登录交互页而未静默复用 SSO；Redis 中的登录意图只暴露检查到 `returnTo="/"、prompt="login"`。该项为现场观测；本轮持久化截图见恢复预算验收记录。
- `prompt=login` 完整回调、恢复后重新认证回调，本轮没有完成：延续会话未提供可用的本地管理凭据，不能伪造登录。该条描述上一轮的限制。本轮已完成真实浏览器的恢复错误 callback 与预算验收，详见下文；尚未追加凭据登录后的授权码 callback。

### 恢复 record 未生成：根因更正（本轮现场核实）

上一轮探针从登录页 URL 的路径末段提取 interaction ID，得到的是 `login`。真实标识在查询参数 `interaction_id` 中。因此过期观测调用了 `/oauth/interactions/login`，恢复提示同样使用了错误 ID，均按预期 fail-closed。另有早期键计数使用了旧前缀 `apollo_authorization:oauth:`，而本环境实际为 `spark_authorization:oauth:`，该计数也不能支撑“未生成”的结论。

已将临时 recovery_budget_probe.py 的两处提取改为 parse_qs(query)['interaction_id'][0]，并检查脚本语法和提取回归断言。PAR 引用在首次 authorize 消费后即一次性失效，重放同一 request_uri 得到 400 属预期；它与交互 2m TTL 和 3m 恢复窗口不是同一生命周期。

真实浏览器第一次超时恢复已通过：刷新原登录交互页 → 前端读取真实交互并观测过期 → EXPIRED recovery record → recovery hint → 登记的 BFF callback（temporarily_unavailable）→ 重新 PAR → 新登录交互。Redis 确认新交互 pushed_authorization=true、recovery_attempt=true、prompt=login，BFF 的新 state 也有一次恢复预算标记。无需修改运行时代码。

### 专用内省客户端登记口径（用户确认）

- Apollo IAM 专用租户为 `platform-iam`，专用内省应用放在该租户下。
- 推荐应用名称：`Apollo IAM 专用内省（platform-iam）`；本轮已实现可选自定义 `appId/client_id`，推荐 `apollo-iam-introspection`。需先执行并验收 `0011-application-global-app-id-mysql.sql`，再部署新后端与前端；当前已运行的旧后端仍自动生成 `AP…`。配置必须填写实际登记值，不能把显示名当 client ID。
- `spark.iam.introspection-client-id` 和 SparkIAM `iam.introspection.scope.trusted-callers` 填相同的真实专用 client ID。凭据使用 active client-secret 记录，独立于 BFF。
- 采用 server/confidential、client_secret_post，按当前登记方案使用 client_credentials，不填写浏览器回调或 OIDC 用户 Scope。
- 当前策略在 client-allow-list 非空时只允许其中的目标 token client；该分支覆盖同租户默认范围，可用于显式授权跨租户内省。platform-iam 调用方内省 master/业务租户 token 时，名单填写目标 token client ID，而非租户 ID；caller-audience-match 首轮保持 false。
- client-allow-list 是该策略的共享目标集合，适用于所有 trusted callers；目前不是 caller→targets 的独立映射。多调用方隔离需求需另行评估，不能默认每个 caller 拥有独立名单。
- 这些为登记建议，本轮没有创建客户端或调整内省 Nacos 权限。

### 真实浏览器恢复预算验收结果（2026-10-17 14:14～14:19）

使用 Chrome 原有本地页，经真实 BFF login/PAR 建立交互；未手工构造 state、code 或 recovery token。

| 阶段 | 结果 |
| --- | --- |
| 首次交互 | prompt=login、pushed_authorization=true，交互逻辑 TTL 2m |
| 第一次超时 | 浏览器刷新 → 前端读取交互观测过期 → EXPIRED record → recovery hint → 已登记 BFF callback |
| BFF callback | 接收 temporarily_unavailable 并成功重启，重新 PAR；新交互与新 BFF state 都带已用预算标记 |
| prompt 保留 | 新交互 prompt=login，浏览器仍显示登录表单 |
| 第二次超时 | 新 EXPIRED record 的 attemptBudgetUsed=true；hint 直接出口 B |
| 最终页面 | /auth/error?error=invalid_interaction&tenant=master，显示“登录请求已失效” |
| 事件计数 | PAR 投递 2 次，BFF 恢复重启 1 次，hint REISSUED 1 次、EXIT_B 1 次，无第三次 PAR |

第二次超时在授权服务器 hint 入口终止，不会再发送携 recovery_token 的 BFF callback；正常终止页是登记的 /auth/error，不是探针原先假定的 /403。恢复预算的真实浏览器 callback 链路已验收；本轮没有追加输入凭据后的授权码 callback 测试。

脱敏证据位于 /private/tmp/spark-local-par-20261017/：recovery-budget-result.json、recovery-budget-events.log、browser-budget-before.json、browser-budget-after-first.json、browser-budget-after-second.json、browser-budget-first-recovery.png、browser-budget-second-timeout.png。记录中不保存原始 state、interaction ID、CSRF 或恢复令牌。

本次根因修正与验证不需要修改 Java/Vue 运行时代码。模块 174 tests、宿主 package 是上轮已有证据，本轮未重复构建；本轮完成探针语法/ID 提取校验、Redis 脱敏断言、真实浏览器与日志计数、diff --check。专用内省客户端尚待登记，OSS effectiveVersion=0 独立问题仍未解决；不据本地恢复通过推导发布就绪。

## 后续授权：本地显式应用 ID 与内省登记已执行

用户随后授权本地库和本地 Nacos，选择登记 `platform-iam / apollo-iam-introspection` 且不授予跨租户目标范围。唯一索引迁移、新后端启动、应用服务登记、独立凭据写入本地 runtime 和真实 HTTP 协议验证已完成。详细范围、证据、现有 platform-iam 回调准入问题与开发覆盖门禁见 [本地执行验收记录](../guides/local-app-id-introspection-acceptance-20261017.md)。此记录更新此前“尚未登记/仅自动生成”的时间点描述，不改变此前 PAR 恢复预算验收边界，也不表示开发环境已覆盖。

### 增量：恢复后重新认证成功的连续浏览器回归

2026-10-17 已部署本地最新构建，并完成此前待补组合场景：真实 BFF/PAR → 自然超时 → 恢复错误 callback → 重新 PAR → 新交互凭据认证 → 授权码 callback 建会话 → 首页 → 刷新保持。独立日志计数 PAR=2、恢复重启=1、建会话=1，无第三次 PAR。详细证据与边界见[本地验收记录](../guides/local-app-id-introspection-acceptance-20261017.md#后续验收最新构建与连续恢复登录2026-10-17)。不将该结果扩大为 Apollo IAM 或开发环境验收。
