# OAuth 中间件故障演练与契约验收

日期：2026-10-22

状态：2026-10-22 已完成本地隔离环境真实连接中断、恢复及凭据状态提示演练；目标环境网络、
连接池和部署链路仍需单独验收。

## 1. 目标

验证中间件不可用时：

- 不返回平台 `R`；
- 错误响应保持 OAuth 契约；
- 存储故障不伪装成 4xx 业务失败；
- 响应只写一次；
- 不泄漏内部异常、地址或堆栈。

## 2. 故障矩阵

| 依赖/阶段 | 注入方式 | 预期协议结果 |
| --- | --- | --- |
| Redis + `/oauth/token` | `RedisConnectionFailureException` | 500 `server_error` |
| Database + `/oauth/token` | `DataAccessResourceFailureException` / JDBC failure | 500 `server_error` |
| Redis + `/oauth/interactions/**` | 容器或 Redis client 异常 | interaction `server_error` |
| Redis + SSO Filter | 会话查询抛异常 | 最外层协议 Boundary 渲染 |
| 非 OAuth `/admin/**` | 数据库异常 | 原平台异常链，不强制 OAuth |
| 响应已提交 | 提交后抛异常 | 不重写，保留原异常 |
| Observer Publisher | 抛运行时异常 | 原协议结果不变 |
| Policy 数据源 | 运行时异常 | deny 并收敛 `server_error` |

## 3. 手工演练步骤

执行真实停机前必须获得目标环境授权，并记录开始时间、实例、依赖、恢复人和回滚人。不得修改 Nacos 或生产配置。

建议顺序：

1. 记录健康检查、当前部署版本、实例数和连接池状态；
2. 对一个非生产实例停止 Redis 或阻断网络；
3. 调用 `/oauth/token`、`/oauth/authorize`、interaction 和 `/admin/**`；
4. 记录 HTTP status、Content-Type、body、Cache-Control、correlationId；
5. 恢复依赖，验证连接和登录恢复；
6. 汇总日志中没有凭据、Token、SQL 或完整请求；
7. 将结果写入验证记录，不只写“服务正常”。

## 4. 自动化证据

2026-10-22 已在本地执行以下自动化验证：

```bash
# SparkIAM：Boot2 + Boot3 完整 64 模块反应堆
mvn test

# spark-iam-server：OAuth 边界、/error、SPI 绑定和中间件故障注入
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  mvn -pl authorization-server -am \
  -Dtest=OAuthMiddlewareFailureContractTest,AuthErrorControllerTest,SparkIamAuthorizationServerAssemblyTest,ApolloSpiBindingContractTest \
  -Dsurefire.failIfNoSpecifiedTests=false test

# 兼容文档中的原有定向命令
mvn -pl authorization-server -am \
  -Dtest=OAuthMiddlewareFailureContractTest,AuthErrorControllerTest,SparkIamAuthorizationServerAssemblyTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

SparkIAM 双运行线也可单独执行：

```bash
mvn -pl iam-core,iam-web-core,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure test
mvn -pl iam-core,iam-web-core,iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure test
```

本次结果：

| 验证 | 结果 |
| --- | --- |
| SparkIAM 全量 surefire 汇总 | 2652 tests，0 failures，0 errors |
| Boot2/Boot3 响应边界 | 均通过 |
| `spark-iam-server` 定向测试 | 19 tests，0 failures，0 errors |
| Redis → `/oauth/token` | 500、`error=server_error`、无 `R` 字段、无内部描述 |
| Database → `/oauth/token` | 500、`error=server_error`、无 `R` 字段、无内部描述 |
| Redis → `/oauth/authorize`（MVC 前） | 500、`error=server_error` |
| Database → interaction boundary | 500、interaction 契约、无平台 `R` |
| `/admin/**` 数据库异常 | 继续传播到宿主平台异常链，不被 OAuth 改写 |
| 响应已提交 | 不重写 body |
| `/error` 使用原始 OAuth path | 渲染协议错误，不进入平台 `R` |

说明：上述自动化用例验证应用内分类、渲染、写出和边界隔离，不能单独证明部署链路。

## 5. 本地真实连接中断演练

### 5.1 隔离与健康基线

- 时间：2026-10-22 14:43 至 14:51（Asia/Shanghai）。
- 实例：`spark-iam-server`，端口 `8701`，JDK `1.8.0_462`，Profile `local`。
- 前端：`spark-user-web`，Vite 端口 `3000`，代理目标 `http://localhost:8701`。
- 配置：本地 Nacos `127.0.0.1:8848` 的新建独立命名空间
  `spark-iam-drill-20261022`；复制所需 DataId 后只在该命名空间把 MySQL/Redis 指向演练端口。
- 依赖隔离：启动仅属于本演练的本机 TCP 转发端口 `13306/16379`，应用连接这两个端口；
  未停止共享的 `work-environment` Redis/MySQL 容器，未修改原本地命名空间，也未访问 dev/test/prod Nacos。
- 启动参数包含
  `APOLLO_SECURITY_KEY_DIR=/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark-iam-server/security`。
- 生效配置经 `/actuator/env` 核验：Redis `16379`，JDBC
  `jdbc:mysql://127.0.0.1:13306/apollo_dev_iam...`；健康检查返回 200，`db=UP`、`redis=UP`。
- 基线：完成一次真实 OAuth 登录、Consent 和 BFF 管理首页加载；随后使用同一会话完成刷新恢复。

### 5.2 Redis 不可达

于 2026-10-22 14:54 停止演练 Redis 转发，形成真实 TCP 不可达；Redis 客户端超时约 28.8 秒。

| 请求时间 | 端点 | 原始结果 |
| --- | --- | --- |
| 14:54:16 | `GET /actuator/health` | 503，`application/vnd.spring-boot.actuator.v3+json`，`status=DOWN`、`redis=DOWN` |
| 14:54:34 | `POST /oauth/token` | 500，`Content-Length: 83`，`{"error":"server_error","error_description":"请求无法处理，请稍后重试"}` |
| 14:54:35 | `GET /oauth/authorize` | 500，同一 83 字节 OAuth 错误体 |
| 14:54:35 | `GET /oauth/interactions/{invalid}` | 500，同一 83 字节 interaction 错误体 |

三个 OAuth 响应均带 `Cache-Control: no-store`、`Pragma: no-cache`，无
`code/success/result/errorCode`，无 SQL、Redis 地址、异常类、请求凭据或堆栈。日志分别记录
`route=/oauth/token|/oauth/authorize`、`errorCode=server_error`、`httpStatus=500` 和 Redis
连接失败原始类型。一次直接访问 `/error` 得到 200 空响应，因为它没有容器错误派发属性，不是有效的
`/error` 故障样本；原始 OAuth path 的 `/error` 渲染由 `AuthErrorControllerTest` 覆盖。

14:55:15 恢复演练 Redis 转发后，健康检查恢复 200；同一请求恢复为：

- `/oauth/token`：400 `invalid_grant`；
- `/oauth/authorize`：302 到受控登录页；
- `/oauth/interactions/{invalid}`：400 `invalid_request` + `iam_error_code=not_found`。

前端在 Redis 故障时保持登录页并最终显示“请求超时，请稍后重试”；这来自前端/HTTP 客户端等待上限，
不能据此判断服务端契约。恢复 Redis 后直接重试同一登录页，成功进入 Consent 并回到管理首页。

### 5.3 数据库不可达与缺陷修复

于 2026-10-22 14:55 停止演练 MySQL 转发，形成真实 TCP 不可达。Druid `max-wait=60000`；
一次请求可能经历两轮 60 秒等待。

| 请求时间 | 端点 | 原始结果 |
| --- | --- | --- |
| 14:56:31 | `GET /actuator/health` | 客户端等待 120 秒仍无响应；连接池等待早于健康响应完成 |
| 15:00:45 | `POST /oauth/token` | 500，`Content-Type: application/json;charset=UTF-8`，83 字节 `server_error` |
| 14:57:37 | `GET /oauth/authorize` | 客户端 50 秒先超时；服务端日志最终记录 `httpStatus=500`、`errorCode=server_error` |
| 修复前 14:59:37 | `POST /oauth/interactions/resume` | 500，但错误码错误地下发为 `invalid_state` |
| 修复后 15:05:33 | `POST /oauth/interactions/resume` | 500，`server_error`，日志 `originalType=org.mybatis.spring.MyBatisSystemException` |
| 15:07:50 | `POST /oauth/interactions/resume`（原始 HTTP 复测） | 500，83 字节 `server_error` |
| 数据库故障期间 | `GET /api/bff/admin/personal/info` | 浏览器最终显示平台 `R`：`code=500`、`success=false`、`result=null`、`errorCode=B0001` |

修复前日志显示 SSO 策略解析失败被包装成 `IamInvalidStateException` 时丢失了 JDBC cause，导致
`/oauth/interactions/resume` 虽为 500，却被分类成参数/状态错误，前端显示“请求缺少必要参数或格式无效”。
修复新增 `SSO_SESSION_POLICY_RESOLVER` SPI 边界与集中 Guard，保留原始 cause，使基础设施异常稳定收敛为
`server_error`。`HostSsoPolicyResolutionTest`、`IamSpiContractCatalogTest`、
`ApolloSpiBindingContractTest` 和 `OAuthMiddlewareFailureContractTest` 均已通过。

数据库故障时前端登录流程显示“请求超时，请稍后重试”；BFF 管理页返回平台 `R`，未被改写成 OAuth
错误。两者都说明客户端请求上限短于本地连接池等待时间，不能把前端超时误判为服务端没有生成协议错误。

15:07:57 恢复演练 MySQL 转发后，健康检查恢复 200；`/oauth/token` 恢复 400
`invalid_grant`，`/oauth/authorize` 恢复 302，invalid interaction 恢复 400 `not_found`，
BFF 管理接口恢复 `code=200/success=true`，管理首页正常加载。

### 5.4 边界与时延结论

- 原配置下 Redis 500 约 28.8 秒返回，数据库故障需要约 120 秒完成连接池等待，前端先超时。
- 2026-10-22 已在本地 Nacos 收敛依赖等待预算：
  - `redis.yaml` 使用 Lettuce，连接超时 `1s`、命令超时 `3s`、连接池借用等待 `200ms`；
  - `spark-iam-server.yaml` 使用 Druid `max-wait=3000`、`connection-error-retry-attempts=0`、
    `break-after-acquire-failure=false`、校验查询超时 `2s`；
  - MySQL JDBC 增加 `connectTimeout=2000&socketTimeout=10000`；
  - PSCache 明确关闭（每连接上限为 `0`），Wall 禁止多语句，慢 SQL 阈值降为 `3000ms`；
  - 前端 HTTP 请求预算保持 `15000ms`。
- 上述 Nacos 内容已逐字回读确认；核心超时值已由运行中实例的 Actuator 确认生效。Druid PSCache/Wall 等
  初始化期属性在下次实例重启时完全生效。
- 2026-10-22 已按同一预算更新 dev Nacos `172.16.200.201:8848`、namespace
  `998b79c4-8597-47ac-851b-b459f2428ad6` 的 `redis.yaml` 和 `spark-iam-server.yaml`；
  使用 MD5/CAS 发布并回读，最终 MD5 分别为 `dae862ab9d4a4218d9f2a384f599f2e9` 和
  `f6a18d6b47ed00756caade4d29597af3`。Redis 连接地址、数据库地址和凭据保持不变。
- 目标环境仍须按同一预算复核 Redis timeout、Druid `max-wait`、JDBC connect/socket timeout、反向代理
  和前端 timeout，确保服务端 `server_error` 能早于网关/浏览器截止时间写出。
- 本次真实停机没有覆盖 DNS、连接池耗尽、TLS、代理断路、请求中途断连或恢复期间连接抖动。
- `/error` 的原始 OAuth path 渲染由自动化测试覆盖；本次没有从真实容器 error-dispatch 属性独立取得样本。

### 5.5 凭据失败、账号停用与锁定提示

2026-10-22 17:08 至 17:10（Asia/Shanghai），使用当前源码在独立端口 `8702` 启动临时实例，
并将临时前端 `3001` 的 `/api` 代理到该实例；数据库和 Redis 仍为本机隔离依赖。没有停止或重启
当前共享的 `8701` 实例。

使用一次性账号完成以下真实浏览器与协议验证：

| 场景 | 协议结果 | 页面结果 |
| --- | --- | --- |
| 活跃账号 + 错误密码 | 400 `invalid_credentials` | `帐号或密码错误，请重试` |
| 停用账号 + 错误密码 | 400 `invalid_credentials` | `帐号或密码错误，请重试` |
| 停用账号 + 正确密码 | 400 `account_disabled` | `当前账号已停用，请联系管理员处理` |
| 达到应用失败阈值 | 400 `account_locked` | `登录尝试次数过多，请稍后再试` |
| 恢复账号并清理该账号锁定键后用正确密码登录 | 成功 | 进入 Consent，授权后返回管理首页 |

首次真实演练暴露出一个仓储边界问题：凭据校验器读取用户时复用了“仅活跃用户”查询，
停用账号会在密码校验前被当作不存在，因此正确密码也只会返回 `invalid_credentials`。本次已增加
仅用于凭据校验的同租户、未删除主体查询，包含停用账号；认证适配器仍先验密，只有密码正确时才返回
`ACCOUNT_DISABLED`。用户不存在、密码错误和租户不匹配继续统一收敛为 `invalid_credentials`，
管理面和授权身份查询仍保持仅活跃用户语义。

日志证据只引用 `route=/oauth/interactions/resume`、`errorCode` 和 `httpStatus`，
未记录密码、交互 proof、CSRF、Token 或完整请求。定向后端测试共 15 个，覆盖凭据校验、
密码协议映射和显式租户查询契约；前端提示由真实页面输出复核。`8701` 当前进程早于本次源码改动，
需要在受控重启后才会加载该修复；目标环境仍需重新部署并执行同类验收。

### 5.6 最终超时预算断网复测

2026-10-22 17:30 至 17:34，使用独立 Nacos 命名空间
`network-contract-drill-20261022-1729` 和独立 `8702` 实例复测最终连接预算。该命名空间只把
Redis/MySQL 指向本机临时转发端口 `16379/13306`；共享 `8701`、Redis `6379` 和 MySQL `3306`
保持运行。生效配置经 Actuator 核验：Redis 连接超时 `1s`、命令超时 `3s`，Druid
`max-wait=3000`、连接错误重试次数 `0`、PSCache `false`。

| 故障/恢复 | 端点 | 结果 | 耗时 |
| --- | --- | --- | --- |
| MySQL 转发停止 | `GET /actuator/health` | 503，DB DOWN | 6070ms |
| MySQL 转发停止 | `POST /oauth/interactions/resume` | 500，83 字节 `server_error` | 6097ms |
| MySQL 转发恢复 | `GET /actuator/health` | 200，全部组件 UP | 47ms |
| MySQL 转发恢复 | `GET /oauth/interactions/{id}` | 200 | 40ms |
| Redis 转发停止 | `GET /actuator/health` | 503，Redis DOWN | 3043ms |
| Redis 转发停止 | `GET /oauth/interactions/{id}` | 500，83 字节 `server_error` | 3008ms |
| Redis 转发停止 | `GET /oauth/authorize` | 500，同一 83 字节 `server_error` | 3016ms |
| Redis 转发恢复 | `GET /actuator/health` | 200，全部组件 UP | 2048ms |
| Redis 转发恢复 | 新的 BFF 登录 → `/oauth/authorize` | 302 到受控登录页，生成新 interaction | 正常 |

数据库和 Redis 故障响应均为：

```json
{"error":"server_error","error_description":"请求无法处理，请稍后重试"}
```

响应头为 `application/json;charset=UTF-8`、`Cache-Control: no-store`、`Pragma: no-cache`，
不含平台 `code/success/result/errorCode`、内部异常、SQL、Redis 地址或请求凭据。应用日志分别保留
`originalType=org.mybatis.spring.MyBatisSystemException` 和 Lettuce
`RedisCommandTimeoutException`。本次 MySQL 请求约 6.1 秒，日志可见两个 3 秒等待窗口，但已明显低于
前端 `15000ms` 预算；Redis 故障稳定约 3 秒返回。

本轮仍属于本机连接级断网，不覆盖 DNS、TLS、网关断路、连接池耗尽、请求中途断连、物理断网或
真实容器 error-dispatch；这些仍需在目标部署链路单独验收。

### 5.7 预算裁决与后续收敛

本机复测只能证明 Redis/数据库连接不可达时的行为，不能证明最坏预算。当前 MySQL
`socketTimeout=10000ms` 叠加 Druid `max-wait=3000ms` 后已等于前端 `15000ms`，未给 DNS、TLS、
代理和线程调度留出余量。目标环境应按以下不等式重新收敛：

```text
Redis/DB 单调用上限 < 应用响应截止时间 < 网关超时 < 前端 15000ms
```

建议目标环境把 MySQL `socketTimeout` 收敛到 `<=6000ms`，使数据库最坏路径不超过 `8000ms`，并单独
演练连接池耗尽；网关/反向代理超时必须晚于应用截止时间、早于前端预算。Nacos 修改必须走备份、离线
diff、CAS/串行发布、回读、Actuator 核验、必要重启和回滚演练，不能把开发环境实测直接认定为目标环境
验收。

## 6. 通过标准

- OAuth 响应无 `code/success/result/errorCode`；
- Redis/DB 故障为 500 `server_error`；
- 非 OAuth 管理面响应不变；
- 无二次响应；
- 无内部细节泄漏；
- 依赖恢复后请求恢复；
- Boot2/Boot3 黄金报文一致。

自动化测试证明代码路径；本地真实中断证明本地配置、网络连接、连接池和恢复行为；目标环境仍以独立验收为准。

## 7. 本地清理

- 演练专用 Nacos 命名空间 `spark-iam-drill-20261022` 已删除，原本地命名空间未改动。
- 演练专用公开客户端及其 scope、policy、secret 已从本地数据库删除；一次性账号已软删除。
- 演练 TCP 转发、演练专用临时凭据文件和演练专用 Maven `user.home` 已停止或删除。
- `bootstrap-local.yml` 已恢复；`8701` 已使用原本地 Nacos、Redis `6379`、MySQL `3306` 重启并通过健康检查。
- 凭据状态演练的临时 `8702` 后端、`3001` 前端、临时前端环境文件及一次性账号锁定键已清理；
  三个一次性账号已软删除，共享 `8701` 与 `3000` 未停止。
- 最终超时预算断网复测的临时 Nacos 命名空间、`8702` 实例、TCP 转发、Cookie 和交互材料已清理。
