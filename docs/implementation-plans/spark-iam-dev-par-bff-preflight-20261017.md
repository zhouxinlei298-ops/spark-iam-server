# dev PAR / user-web-bff 联调预检（2026-10-17）

> 更新：用户随后授权 0008/0009，已执行成功。下列 §1～7 保留首轮预检快照；后续实际执行与新阻塞见 §8。

## 1. 结果与阶段门禁

本轮实际执行了仓库、原始构件、dev Nacos、部署地址、MySQL 和 Redis 只读预检。
**阶段 1 未通过：目标库缺少 0008 对应的三张表；停止服务端 PAR 开关和 BFF 切换。**
没有修改 Nacos，没有启动 JVM，没有执行迁移、数据库登记、commit、push 或 deploy。
本记录不是 PAR 端点或浏览器验收通过证据。

## 2. 基线

| 项目 | 实际检查结果 |
| --- | --- |
| spark-iam | feat-passkey，HEAD `def5efeb8fdbb611a00c12b345a9e44703e98f08`；既有 `AuthorizationServerConfigurationSettings.java` 改动保留 |
| spark-iam-server | master，HEAD `4edf0db95afbc78b3379da527aff72a4cd21ceca`；既有 readiness / Step12 文档改动保留 |
| 原始构件 | `authorization-server/target/spark-iam-server.jar`，本机时间 2026-10-17 08:22；保留 bootstrap marker；未使用临时实验副本 |
| 构件核对 | 客户端快照 adapter、PAR 配置类与 target/classes 字节一致；JAR 的 adapter 确实引用 profile repository。未据此声称全部源码与构件完全一致 |
| 端口 | 预检时 8701 无监听；没有停止其它进程 |

已阅读两仓 AGENTS、java-development-guide、总体方案、PAR 框架/宿主专项、BFF Step8、runbook、readiness 和 Step12。
冻结决策保持不变；本轮没有混入 OSS 发布或其它工作流。

## 3. dev Nacos 与部署地址

- Nacos：`172.16.200.201:8848`，namespace `998b79c4-8597-47ac-851b-b459f2428ad6`，group `DEFAULT_GROUP`。
- 权威 DataId：`spark-user-iam.yaml`，只读备份 `/private/tmp/spark-par-dev-20261017/before.yaml`。
  目录 0700、配置文件 0600，不提交配置正文。
- MD5 `ceb0af7ad0535fe44b27fa3b0aff0be1`；Last-Modified `Thu, 15 Oct 2026 07:49:48 GMT`。
  结束前再次 GET，与备份逐字节一致；未 POST。
- `spark-iam-server.yaml` MD5 仍为 Step12 的 `42b3325285b7e61a8f8b6b3899c04f3b`，没有 `spark-iam` 覆盖节点。
- 服务端没有 PAR 节点，默认关闭。BFF enabled=true、registration-id=master、storage-mode=redis；allow-in-memory 未配置（默认 false）。
- master 使用 client_secret_post；没有 par-endpoint / require-par。
- browser-origin：`http://spark-user-web.apollo-dev.svc.cluster.local`。
- issuer：`${apollo.deployment.browser-origin}/api`。
- internal-base-uri：既有值 `http://127.0.0.1:${server.port}`，不是本轮写入。
- master callback：`${apollo.deployment.issuer}/bff/callback`，与数据库登记的展开值一致。
- 域名解析为 `10.102.212.92`；本机禁用 HTTP 代理后请求该 issuer 的
  `/.well-known/oauth-authorization-server` 返回 HTTP 502。
  尚不能确认是前端代理、上游服务还是路由配置问题；不能以此推断本地 PAR 实现失败。
- `spark.iam.protocol-plane` 未配置；未改变 audience/issuer/JWKS/introspection 策略。

## 4. 数据库和 Redis 实查

MySQL 使用当前 dev datasource 连接；会话执行 `SET TRANSACTION READ ONLY`、`START TRANSACTION`，查询后 ROLLBACK。
不读取或输出 secret/hash；仅核对 master 凭据是否存在（结果 true）。

| 检查 | 结果 |
| --- | --- |
| sys_application_protocol_profile | information_schema 无表/列 |
| sys_api_resource | information_schema 无表/列 |
| sys_application_resource_binding | information_schema 无表/列 |
| 0008 存量 appId 重复预检 | 0 行 |
| 0008 appId/tenantId 空白或超长预检 | 0 行 |
| 0009 潜在种子行数 | 5 条未删除应用；当前有效应用数也是 5 |
| master 应用 | tenant=master，status=1 |
| master 客户端 | oidc，available=1，未删除；authorization_code / refresh_token，response_types=code |
| master PKCE | enabled=1，S256 |
| master scopes | address email openid phone profile；包含 BFF 配置请求的四个 scope |
| master redirect_uri | `http://spark-user-web.apollo-dev.svc.cluster.local/api/bff/callback` |
| master client policy | 无行；当前 ApolloClientSpecification 缺省认证方式为 client_secret_post，无需为此单独新增策略行 |
| resource/audience 绑定 | 三表缺失，无法核对有效绑定；不推定或新增 resource |
| Redis | 当前 redis.yaml 指向 `172.16.200.220:6379` / database 4；AUTH、SELECT 成功，PING=PONG；未写测试键 |

阻塞依据：`DatabaseRegisteredClientSnapshotQueryAdapter.boundResourceIndicators()` 在客户端快照查询中调用
`ApplicationProtocolProfileRepository.findByAppId()`；实现直接查询 profileMapper，数据库异常向上传播。
“缺行返回空资源集合”不代表“缺表也兼容”。原始 JAR 也包含该依赖。
这是源代码/构件与数据库结构预检证据，**尚未启动应用复现 HTTP 错误**。

## 5. 需要额外授权的具体清单

1. 在同一 dev datasource 执行 `scripts/sql/v1/mysql/0008-application-protocol-profile-mysql.sql`：
   先重复只读预检，再创建上述三表，逐段执行结构后验；不修改既有表。
2. 0008 全部后验通过后，执行 `0009-application-protocol-profile-seed-mysql.sql`：
   再做完整预检，为当前预计 5 条未删除应用补 `apollo-projected` 默认 profile，不覆盖显式登记。
   迁移窗口须避免并发应用创建/配置写入；实际行数以执行前回读为准。
3. 本清单不包含资源目录/绑定、标准 profile、introspection client 或客户端强制 PAR 登记。
   如后续联调确需新增资源或其它登记，先给出可信业务值和精确差量，另行确认。

MySQL DDL 会隐式提交，不能把 0008 称为事务可回滚。迁移失败保留现场、停止后续步骤；
不自动 DROP 表或清理数据。0009 在自身事务内写入，但提交后的回退需另行核对精确新增行。

## 6. 下一阶段参数及现有登录影响

数据库门禁通过且地址问题核清后，继续已授权 Nacos 最小变更：

1. 只在 `spark-user-iam.yaml` 既有 authorization-server 节点新增 par：enabled=true、
   request-uri-ttl-seconds=60、require-pushed-authorization-requests=false。
   写前备份、记录 MD5/Last-Modified，再读检查并发变化并使用 casMd5；写后逐字节回读。
2. 用原始构件、JDK8、dev profile 启动，引用现有 APOLLO_SECURITY_KEY_DIR；日志落临时目录。
   关闭本地实例注册、publication、bucket-check、key-material-bootstrap 等无关写入任务，
   必须检查实际属性源和 Bean，不能仅凭命令行参数判定成功。
3. 服务端 Discovery、认证及 PAR 正负向契约通过后，才给 master 配可信可达的 par-endpoint / require-par=true。
   内部地址必须依据部署契约与实际可达性确认，不把本机地址写成共享部署地址。
4. BFF 继续 redis、allow-in-memory=false；浏览器只带 client_id + request_uri。
   callback/state/nonce/PKCE、过期、重放、跨 client/tenant、恢复预算需逐项实测。

仅服务端 PAR 可用且全局强制为 false 时，不要求存量客户端切换；BFF 切换后若 PAR 不可达则登录失败，
不能回落裸授权。回调登记不变。回滚先撤销 BFF require-par/par-endpoint，再关闭服务端 PAR。
OSS 快照缺失仍是独立健康阻塞，不伪造快照、不通过放宽健康检查解决。

## 7. 验证边界和文件清单

- 实际命令/操作：git status/branch/rev-parse/diff、git diff --check；Python urllib GET Nacos 与部署 Discovery；
  pymysql 只读 SELECT；Redis RESP AUTH/SELECT/PING；zipfile 比较关键 class 与 bootstrap marker。
- 两仓 `git diff --check` 通过。没有运行本轮单测或 reactor；没有代码变更，且在前置环境门禁停止。
- 未完成：服务端 PAR 开启、本机启动和实际属性源、PAR HTTP 矩阵、BFF 切换、真实浏览器 callback/恢复链、
  多实例/Cluster/Sentinel 验收。既有单测与 Step12 启动证据不能代替本轮 dev 验收。
- 本轮仓库新增文件仅本记录；原有三处工作区改动保留。
- 敏感只读备份与预检 JSON 留在受保护临时目录，不进入 Git；未输出凭据、token、签名 URL 或敏感日志。

当前未决：数据库迁移授权，以及 issuer 路由 502 的根因。前者阻塞新构件客户端查询；
后者阻塞真实浏览器链路。完成前不能宣称 dev PAR/BFF 联调通过。

## 8. 授权后实际迁移与服务端验证

### 8.1 数据库迁移完成

用户明确授权 §5 两项迁移后，重新 GET 两份 dev Nacos，确认与预检版本逐字节一致。
通过同一 dev datasource 执行仓库 0008/0009：

- 0008 两项预检为 0 行，三张表创建成功，九项结构后验均为 0 行。
- 0009 六项预检为 0 行，INSERT 新增 5 条默认 `apollo-projected`，后验 0 行。
- 种子操作采用 SERIALIZABLE 事务，对应用表和 profile 表进行 `SELECT ... FOR UPDATE`，
  将预检、补种和后验纳入同一事务，后验通过后提交。未改变 INSERT 的业务内容。
- 最终 profile=5 行，resource=0 行，binding=0 行；没有新增 client policy、资源或受众登记。
- 逐语句结果与脚本 SHA-256：受保护临时目录 `migration-result.json`；执行器为 `migrate.py`。
- DDL 已生效，不自动删除表或种子数据。

### 8.2 PAR 最小开启与启动过程

仅修改权威 `spark-user-iam.yaml` 的服务端 par 三项：enabled=true、TTL=60、全局 require=false。
YAML 对象对比确认除此节点外无变化；写前再次 GET 检查并发变化，携带 casMd5，返回 true，回读逐字节一致。

- 开启前 MD5 `ceb0af7ad0535fe44b27fa3b0aff0be1`。
- 开启后 MD5 `583682c5d2fd59d69507ac79ddce2e85`，Last-Modified `Sat, 17 Oct 2026 01:03:44 GMT`。
- 备份：`server-par-before.yaml` / `server-par-after.yaml` / `server-par-metadata.json`，均在本记录的受保护临时目录。

首次原始 JAR 启动因 Nacos 默认日志目录不可写退出；设置 `JM.LOG.PATH` / `JM.SNAPSHOT.PATH` 后启动成功，
但实际 Bean 证明远程 bootstrap 覆盖了本地关闭参数，桶检查和密钥初始化仍被装配。
该 JVM（57390）已停止，未将该次运行当作隔离验证通过。
日志没有对应 worker/bootstrap 执行记录，但不能仅据此证明后台任务绝无副作用；
本轮没有主动调用桶检查、发布或密钥初始化入口。后续启动应直接使用已验证的本地防护方式。

最终验证使用未修改的原始 JAR，通过 Boot 内置 PropertiesLauncher 加载临时 `LocalVerificationInitializer`，
仅将本地写入防护参数放到最高优先级；这是一种本机验证启动方式，不是正式部署构件或发布方案。
原始 JAR、bootstrap marker、Nacos 数据源和协议配置未移除或替换。

本地防护值：publication=false、bucket-check=false、key-material-bootstrap=false、Nacos discovery 注册=false、
Dubbo register=false；日志、Nacos/Sentinel/Dubbo 缓存落临时目录。
通过 `/actuator/env` 确认防护值来源为 `localVerificationWriteGuards`，桶检查及密钥初始化 Bean 均不存在；
PAR enabled/TTL/global require 与 BFF redis 仍来自 `bootstrapProperties-spark-user-iam.yaml,DEFAULT_GROUP`。
使用既有 APOLLO_SECURITY_KEY_DIR，没有生成或输出密钥。

### 8.3 实际 HTTP 证据与新阻塞

| 实查 | 结果 |
| --- | --- |
| OIDC Discovery `/.well-known/openid-configuration` | 200；issuer 为登记的 dev `/api` 地址，发布 `/api/oauth/par`，require=false |
| OAuth metadata `/.well-known/oauth-authorization-server` | 本机 404；当前 mappings 仅有 OIDC Discovery，不能按 runbook 声称该地址通过 |
| 缺凭据 / 错误 secret | 401 / invalid_client |
| 未登记 redirect_uri | 400 / invalid_request |
| PKCE plain | 400 / invalid_request |
| 合法 PAR | 201，expires_in=60，存在 request_uri |
| PAR 响应缓存头 | no-store / no-cache |
| 未登记 resource | **201，未按 runbook 在 PAR 阶段返回 invalid_target** |
| 无效 recovery_token | **201，未按 R-07 在 PAR 阶段校验并消费恢复凭据** |
| 未知 client 消费合法引用 | **500，正文 error=invalid_request**；HTTP 状态不符合预期拒绝契约 |
| 上项之后由合法 client 消费 | 302 到已配置租户登录页，证明错误 caller 未销毁引用；未输出 interaction/CSRF 值 |
| 再次消费同一引用 | 400 / invalid_request |
| 引用过期（签发后 80.4 秒） | 400 / invalid_request |

根因证据：`PushedAuthorizationRequestEndpointService.handle()` 通过共享 validator 后直接 `store.issue()`；
validator 校验 response_type、redirect、scope、PKCE、prompt，但不校验 resource；
当前端点没有调用 `bindRecoveryAndIssue()`。resource 校验另在授权路由签发阶段存在，
因此本轮证据是 **PAR 入口前置校验缺失**，不能夸大为已经成功签发越权 token。
无效 recovery_token 获得 201 证明恢复凭据没有在该入口按冻结契约拒绝，不代表完成真实恢复链。

健康实查：503 / OUT_OF_SERVICE；db、redis、Nacos config/discovery、sentinel 均 UP；
apolloOssRuntimeHealth=OUT_OF_SERVICE，仍是缺首次 OSS 发布快照，未伪造或发布快照。

### 8.4 交付范围与待办

数据库迁移完成；服务端 PAR 验收未通过，BFF par-endpoint / require-par 未写入。
依阶段门禁停止后续 BFF 与浏览器恢复链动作，撤回本轮服务端 PAR 配置；最终回读与进程清理见后续补记。
没有为了通过验收新增资源、放宽认证/受众、改 introspection/JWKS 或修改冻结决策。

下一步修复范围：PAR 与 authorize 共用 resource 校验；把已存在的恢复预算原子绑定接口接入 PAR；
修复未知 client 消费引用的 HTTP 错误映射；明确 OAuth metadata 路由与文档契约。
修复后按 Boot2、Boot3、宿主模块验证，再重做环境负向矩阵，服务端通过后才切 BFF。
dev 前端首页 200，但 `/api` 下 Discovery 和 BFF session 均由 nginx 返回 502；浏览器验收仍另受代理链阻塞。
本轮未修改运行时代码、未运行 reactor、未 commit/push/deploy；不把本机单进程 Redis 检查称为 Cluster/Sentinel 验收。

### 8.5 最终回读与清理

- 服务端门禁失败后，在没有 BFF PAR 配置的前提下，GET 检查共享配置仍等于本轮开启版本，
  通过 casMd5 撤回本轮新增 par 节点。POST=true，回读与开启前原文逐字节一致。
- 最终 MD5 `ceb0af7ad0535fe44b27fa3b0aff0be1`；Last-Modified `Sat, 17 Oct 2026 01:09:20 GMT`。
  未覆盖并发变更，未改 `spark-iam-server.yaml`。
- PID 57696 验证 JVM 已 TERM，8701 无监听；此前本任务 PID 57390、57638 也已定向停止。
- 已删除临时 request_uri 文件；其余证据/日志文件权限统一收紧为 0600，目录 0700。
- 独立连接回读：5 条 enabled=1 / apollo-projected；未删除应用缺 profile 或租户不匹配为 0；
  resource=0、binding=0。没有撤回已授权且成功的数据库迁移。
- 两仓 `git diff --check` 均通过。本轮只更新本联调记录；原有代码/文档改动保留。
- 执行器/HTTP 探针及摘要在 `/private/tmp/spark-par-dev-20261017/`：`migrate.py`、
  `enable_par.py`、`probe.py`、`boundaries.py`、`rollback_par.py`、`migration-result.json`、
  `server-probe.json`、`boundary-probe.json`、`expiry-result.json`、`rollback-metadata.json`。
  探针只输出状态、错误码、参数名和非敏感配置来源，不输出凭据、引用或 token。

最终状态：**0008/0009 完成；服务端 PAR 实际负向矩阵未通过且已回滚开关；BFF 未切换。**
