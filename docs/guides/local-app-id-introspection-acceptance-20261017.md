# 本地应用标识迁移与专用内省客户端验收（2026-10-17）

## 授权与范围

用户授权执行本地数据库和本地 Nacos，并明确登记 `platform-iam / apollo-iam-introspection`，暂不授予跨租户内省范围。仅修改 `127.0.0.1:3306/apollo_dev_iam` 和 `127.0.0.1:8848`，Nacos namespace `998b79c4-8597-47ac-851b-b459f2428ad6`、`DEFAULT_GROUP`。未连接修改开发库或开发 Nacos，未覆盖开发环境，未提交代码。

## 已完成

1. 停止原本地 8701 实例，在无本地应用写入窗口执行 `0011-application-global-app-id-mysql.sql`。5 项预检、2 项后验全部零行；确认 `uk_application_app_id(app_id)` 为完整单列全局唯一索引，并重入执行成功。
2. Java 8 离线 package 成功，新构建已在本地启动。前端已运行包含错误页/自定义标识的新代码。
3. 通过临时本地维护初始化器调用既有 Application/Client/Policy/Secret 应用服务，以系统操作者、显式 `platform-iam` 上下文和事务登记专用客户端；不是直接拼装协议表，也未伪造 HTTP Session 或用户登录。维护初始化器不在源码、发布包或 Nacos 中，不构成新管理端点。
4. 客户端类型 `server`，grant 仅 `client_credentials`，认证方式 `client_secret_post`，无回调、无 PKCE、空 Scope 上限。创建后的默认 client secret 已撤销，独立签发一个 ACTIVE secret；应用旧 app_secret 不可用于客户端认证。
5. 无资源准入绑定、无交互 Flow 绑定。应用总数从 5 增至 6；仅新增真实专用应用，自动生成与同租户范围验证的临时应用均事务回滚。

## 本地 Nacos 变更

- `spark-iam-server.yaml` 新增 `spark.iam.introspection.scope`：

```yaml
iam:
  introspection:
    scope:
      enabled: true
      trusted-callers:
        - apollo-iam-introspection
      client-allow-list: []
      caller-audience-match: false
```

空目标名单沿用同租户限制，不等于允许所有租户。该调用方仅能跨 client 内省同属 `platform-iam` 的已登记且通过准入的客户端，不能内省 `master` 租户令牌。

- `apollo-iam-server-runtime.yaml` 仅替换 `spark.iam.base-url` 为本地直连 `http://127.0.0.1:8701`、`introspection-client-id` 为上述 ID，并写入独立 client secret；其他字段语义完全一致。BFF 原有 client ID/secret 未复用或修改。
- 每次发布使用 CAS MD5、备份和读回比较；scope 配置发布后已重启，并验证实际 Bean 绑定，而非仅验证 YAML 已写入。

## 验证证据

受保护目录：`/private/tmp/spark-local-par-20261017/app-id-local-20261017/`。目录权限 700，含凭据的备份、日志和 secret 文件为 600，不纳入 Git。

| 证据 | 结果 |
| --- | --- |
| `migration-result.json`、`migration-repeat-result.json` | 实际 MySQL 迁移及重入通过 |
| `mysql-constraint-result.json` | 按真实表结构创建一次性验证表：跨租户并发恰好 1 成功、逻辑删除占用、大小写冲突均通过；验证表已删除 |
| `provision-result.json` | 显式 ID 创建成功、跨租户重复拒绝、空白自动生成成功并回滚 |
| `scope-live-result.json` | 本地 Nacos 绑定正确；真实临时同租户客户端允许；master 跨租户拒绝；无目标 allow-list、无受众扩大 |
| `http-introspection-result.json` | 真实 HTTP client_credentials 发 token；自身 token active=true；未知 token active=false；错误 secret 和旧 app_secret 均 401；撤销后 active=false。原始 token 未持久化 |
| `final-local-state.json` | 应用数 6、无测试表/临时应用、无资源准入/交互 Flow 绑定，runtime 无关字段未变 |
| `master-error-after-local-deploy.png` | 真实 Chrome 错误页仍为 master 平台外观；新实例的 BFF/PAR 可正常到达 master 登录表单 |

范围允许/拒绝为运行中的策略 Bean 与真实登记数据验证，不冒充“已有业务 token 的跨 client HTTP 内省”验收。新实例未追加输入凭据后的授权码 callback 测试；之前的 PAR 恢复预算验收记录单独保留。

## 发现的独立问题与后续门禁

- 现有 `platform-iam` 下 `AP20261016101`、`AP20261016102` 仍登记开发集群 HTTP 回调；在本地 browser-origin 契约下不能通过当前客户端准入。未擅自改写这两个应用的回调，因此不能宣称它们的真实跨 client 内省/业务登录已通过。范围验证使用通过完整创建准入的事务内临时客户端，结束即回滚。
- 本轮未启动 Apollo IAM 宿主；其主配置仍有开发环境地址。这里只完成 SparkIAM 专用客户端及本地 runtime 对接配置，不等于 Apollo IAM 全链路已通过。
- 本地启动保护使用正确的 Spring Boot 参数 `--context.initializer.classes`；`--spring.context.initializer.classes` 不是该委派初始化器参数。早期本地启动方式已纠正。维护/验证初始化器仅位于本机临时目录，不应加入开发发布参数。
- OSS effectiveVersion/健康检查的既有问题不在本轮修复范围，不由内省成功推断发布就绪。

## 后续覆盖开发环境

本地数据可作为候选基线，但本轮没有执行开发覆盖。覆盖前单独授权并做开发备份/差异审查，数据库与 Nacos 以同一验收时点配套导出；禁止把本机临时验证程序、日志或测试状态一起导出。

迁移到开发前必须按开发环境替换 localhost/127.0.0.1、Nacos namespace、数据库/Redis、服务发现、issuer、browser-origin、前端端口、回调和文件目录；特别不能把本地 `spark.iam.base-url=http://127.0.0.1:8701` 原样部署到另一容器。配套确认数据加密 key/version、签名密钥及凭据映射；不能只覆盖数据库而遗漏其依赖的受保护配置，也不能把本地维护关闭项当正式发布开关。专用内省凭据通过受保护 Nacos 导出/导入，不写入文档或聊天。

## 追加核对：app_type 与 client 必填约束

用户提醒后重新读取实际行：`sys_application.app_type=server`，不是 public/PC 类型。凭据表存在可用 ACTIVE client secret，客户端为 `client_credentials`、`client_secret_post`、空 scope/回调、关闭 PKCE。真实 token/introspection 成功，说明不是只绕过落库校验。

`redirect_uri/scopes` 列为 NOT NULL，因此存空串而不是 NULL；业务非空规则由 app_type 与 grant 联合决定：server 的机密凭据仍强制要求，只有含 authorization_code 的 server 才强制回调；公开客户端的 PKCE/授权码约束不放松。

另有模型表达上的既有统一归一化：ApplicationClientServiceImpl 仍将 `response_type_code/response_types` 写为 `code`，即使 grant 为纯 client_credentials。本客户端实际保留此兼容值，但没有 authorization_code grant，不能走授权码；未为绕过规则填假回调。追加真实 HTTP 请求验证 authorization_code 与 refresh_token 均返回 400 unauthorized_client，无 token 签发（证据 `nonregistered-grants-result.json`）。如后续收敛机器客户端 response 字段，必须联动管理服务/前端按 grant 区分归一化，而不是仅在数据库清空后被下一次保存重新写回。

## 后续修正：机器客户端 response 类型（2026-10-17）

此前记录的 `client_credentials` 客户端仍显示 `response_types=code` 为管理面无条件归一化导致，现已补充源码修复：

- 保存时按 grant 精确成员判断；仅包含 `authorization_code` 时保留 `code` 校验，否则两个 response 字段保存为空字符串。
- 更新时复用已读取客户端的有效 grant/response，避免省略 grant 的局部更新误清空授权码响应；切换为机器 grant 则清空旧 code。
- 默认客户端创建同样按 grant 设置 response；显式回调触发授权码配置时同步登记 code。
- 管理查询对空值返回空列表，避免空 response 引发空指针；前端非授权码配置显示“不适用”。

本地库已在事务内锁定并校验唯一的 `platform-iam / apollo-iam-introspection`，备份原 response 字段后仅将两个 response 字段改为空；`app_type=server`、`grant_types=client_credentials` 不变，未更改其他应用、secret 或信任范围。

验证：27 项客户端服务、默认创建、应用创建与准入相关单元测试通过；前端 type-check 与受影响 Vue 文件 ESLint 通过。真实本地 HTTP 在清理数据库字段后再次验证机器令牌签发、内省 active、未知令牌 inactive、错误 secret/旧 app secret 拒绝、撤销后 inactive 均通过。

边界：上述数据库清理已生效，但本次尚未重新打包、重启部署新增管理面源码；HTTP 回归由原运行进程读取新数据库配置完成，不能替代新版本保存接口部署验收。本次没有新增真实浏览器 callback 或 recovery 预算验证证据，先前证据保持原有范围；未操作开发环境。

## 后续验收：最新构建与连续恢复登录（2026-10-17）

已在代码提交后重新执行本地 `authorization-server -am -DskipTests package`，BUILD SUCCESS，并使用同样的本地维护防写保护启动最新产物；此结果更新上节“尚未打包、重启”的时间点状态，不代表管理保存接口已增加浏览器验收。

通过 Chrome 专用标签页，从真实 `/api/bff/login?return_path=%2F&prompt=login` 进入 master 交互，等待超过 2 分钟自然超时，然后刷新页面触发恢复。浏览器经已登记的恢复错误 callback 重新 PAR，新交互 ID 与原交互不同。随后在新交互使用用户提供的本地测试账号认证，授权码 callback 成功建会话并返回首页；再次刷新仍保持 master 登录及管理员资料。

本次独立运行日志脱敏计数：PAR 投递 2 次、超时恢复重启 1 次、BFF 会话创建 1 次，无第三次 PAR。没有改 Redis TTL、伪造 state/code/recovery token，也没有修改其他客户端回调或授权范围。凭据未写入脚本、验收记录或仓库。

证据：`/private/tmp/spark-local-par-20261017/bff-continuous-recovery-result.json` 与 `bff-continuous-recovery-success.png`。此前“未追加恢复后凭据认证成功 callback”的限制已由本次连续浏览器验收补齐。结论限于 SparkIAM 自身本地 BFF，不代表 Apollo IAM 宿主或开发环境验收完成。

提交前回归：后端选定测试合计 136 项通过（BFF 19、授权服务 117），无失败/错误/跳过；前端相关 Vitest 23 项通过，type-check、受影响文件 ESLint 与 diff 检查通过。

## Apollo 本地对接状态更新（2026-10-17）

用户随后授权将开发回调改为本地回调。仅本地 `platform-iam` 的 `AP20261016101`、`AP20261016102` 已对齐 `http://localhost:5174/api/bff/callback` 与 `/api/bff/logout-callback`。Apollo 本地 runtime 的 browser-origin、管理 HTTP 地址及传输已对齐本机；专用内省身份、凭据和同租户范围未扩大。此前“仍登记开发回调、Apollo 未启动”仅描述本指南前一验收时点。当前 Apollo 8705 已启动，实际 PAR → authorize → localhost:5174/auth/login 已通过；完整用户 callback、会话及注销仍待验收。详见 Apollo `docs/implementation-plans/local-bff-par-acceptance-20261017.md`。未操作开发环境。
