# 受信内部内省（SP9-3）

回答一个问题：**谁可以自省别人的令牌，凭什么**。默认最严：未登记为受信调用方的客户端只能自省自己的令牌；
受信调用方只能自省「显式登记允许被内省」的目标应用令牌，范围按固定顺序逐点放开。

> 判定顺序以本文档 §4 为准。旧的 `trusted-introspection-decision.drawio` 绘制于 050 之前的 YAML 清单模型，
> 与现行 DB 标志模型不一致，属待更新历史图；050 的现行架构图见
> `docs/implementation-plans/050-introspection-scope-registration-plan-20261029.drawio`。

## 1. 前置条件

1. 已决定由哪个内部服务做内省调用方（例如 `apollo-iam-introspection`），并为它准备**独立**的 confidential client，
   不复用 BFF 客户端，也不复用于任何第三方准入。
2. 管理面可以签发客户端密钥（`sys_application_client_secret.secret_hash` 由服务端计算、只返回一次 hint）。
3. 内省范围由 `sys_application_protocol_profile` 的两列登记决定：`introspection_caller_trusted`（受信调用方）与
   `introspection_exposable`（允许被内省）。未登记、登记为 0、或 profile 缺失/停用一律 fail-closed。

## 2. 登记专用客户端（SP3-1）

登记走管理面，核对走只读脚本 `scripts/sql/v1/mysql/0010-introspection-client-verify-mysql.sql`（`MANUAL`，只读、不回显密钥 hash）。

| 字段 | 取值 | 依据 |
| --- | --- | --- |
| `app_id` | 固定语义名，建议 `apollo-iam-introspection` | 便于审计检索 |
| 租户 | 与待自省令牌的客户端同租户 | 客户端仍须与目标同租户管理 |
| `app_type` | `server` | 仅 server 可签发客户端密钥 |
| protocol | `oidc`（或 `oauth`） | 与既有登记惯例一致 |
| `grant_types` | `client_credentials` | 最小机器凭证 |
| `redirect_uri` / `response_types` / `enable_pkce` | 留空 / 关闭 | 无授权码流程 |
| `token_endpoint_auth_method` | `client_secret_post` | 与 IAM 侧实现一致 |
| `subject_type` | 留空 | `pairwise` 需要 `sector_identifier_uri` |

登记后用 `0010` 逐项核对（期望：应用/客户端/策略三行存在、存在未过期且 active 的密钥、同租户校验为 1、准入绑定为 0 行）。
再在应用详情·协议档案页把该应用设为「作为受信内省调用方」（`introspection_caller_trusted=1`），
并把允许被内省的目标应用设为「允许受信方内省本应用令牌」（`introspection_exposable=1`）。

## 3. 配置与开启顺序

```yaml
iam:
  introspection:
    scope:
      enabled: false                 # 默认 false = 现状（同 client）；true 才注册范围化内省策略
      cross-client-rate-limit: 60    # 跨客户端自省单窗口上限；超限按 active=false
      cross-client-rate-window: 1m
      caller-audience-match: false   # 可选放宽：受信调用方绑定该 token 授权资源时允许
```

`trusted-callers` / `client-allow-list` 两个旧键已从代码删除，不再消费；受信与可内省资格全部由
`sys_application_protocol_profile` 的两列登记表达（迁移脚本 `0012-application-introspection-scope-mysql.sql`）。

开启顺序：**先登记客户端 → 在协议档案页置位受信/可内省标志 → 最后打开 `enabled`**。
回滚顺序相反：先清标志（等价现状），必要时再关 `enabled`。任一方向都只会更严。

## 4. 判定顺序（固定，逐点 fail-closed）

1. **客户端认证**：`POST /oauth/introspect` + `client_secret_post`；失败即 `401`，不透露令牌是否存在。
2. **调用方是否受信**：调用方 profile 缺 `introspection_caller_trusted=1`（未登记、为 0、缺失或停用）→
   回落框架默认「同 client」，跨 client 一律 `active=false`（与现状一致）。
3. **与令牌同 client** → 允许（本来就属于默认范围）。
4. **跨客户端限流**：默认 60 次/1 分钟；超限或限流组件不可用 → 拒绝。
5. **目标可内省登记**：目标 profile `introspection_exposable=1` → `CLIENT_ALLOW_LIST` 放行；
   未登记、为 0、缺失或停用 → `OUTSIDE_SCOPE` 拒绝。**不再有同租户隐式放行**，同租户跨客户端也必须显式登记。
6. **`caller-audience-match=true`** 且目标未登记放行 → 额外检查调用方是否绑定该令牌的授权资源
   （`authorized_resource`）；命中放行，否则拒绝。令牌未携带 `resource` 时没有受众事实，一律拒绝。

判定结果只进审计与日志；异常一律收敛为 `active=false`，不允许升级成 500。

## 5. 响应与消费方契约

| 字段 | 来源 | 消费方语义 |
| --- | --- | --- |
| `active` | 框架 | `false` 与未知/过期/撤销/范围外不可区分，不得据此区分原因 |
| `client_id` | 框架 | 与本地绑定的 client 比对 |
| `tenant_id` | 宿主扩展（**仅受信调用方**） | 与本地租户比对；缺失即拒绝 |
| `aud` | 宿主扩展（**仅受信调用方**） | 与目标资源比对；令牌未携带 `resource` 时缺失 |
| `sub` | 框架 | 唯一可信主体键 |
| `scope` / `exp` / `iat` / `username` / `token_type` | 框架 | 语义不变 |

传输契约：响应恒 `200`，恒带 `Cache-Control: no-store`；认证失败一律 `401`。

## 6. 错误矩阵

| 触发条件 | 对外表现 | 处置 |
| --- | --- | --- |
| 调用方凭据错误 / 客户端未知或停用 | `401`（Basic 场景附 `WWW-Authenticate`） | 检查凭据；连续失败会触发客户端认证守卫的临时锁定，勿反复重试 |
| 调用方未登记 `introspection_caller_trusted=1` | `200 + active=false`（跨 client） | 在协议档案页置位受信标志 |
| 超出跨客户端限流 | `200 + active=false` | 调整调用频率或阈值（阈值调整属放宽动作，需评估） |
| 目标未登记 `introspection_exposable=1` | `200 + active=false` | 在协议档案页置位目标可内省标志 |
| 调用方/目标 profile 缺失或停用 | `200 + active=false` | 修登记数据，不要让调用方猜测租户 |
| 令牌无 `resource` 而开了 `caller-audience-match` | `200 + active=false` | 需要跨客户端自省就必须先绑定资源 |
| 令牌未知/过期/撤销/范围外 | `200 + active=false`（逐字节不可区分） | 属预期，不要试图区分原因 |
| 策略内部异常 | `200 + active=false`，日志 `Introspection scope policy failed (fail-closed)` | 查日志堆栈；这是 fail-closed 而非协议错误 |

审计结果枚举（看板/检索用）：`CLIENT_ALLOW_LIST`、`OUTSIDE_SCOPE`、`RATE_LIMITED`、`RATE_LIMITER_UNAVAILABLE`、
`CALLER_AUDIENCE_MATCH`、`AUDIENCE_MISMATCH`。按枚举白名单统计的看板需要同步这些项。

## 7. 回滚

1. 在协议档案页把调用方或目标对应标志置 0（立刻回到「同 client」现状或拒绝该目标内省，不影响其它客户端自省自有令牌）；
2. 需要彻底关闭时再设 `enabled=false`（启动期生效，需重启）；
3. 关闭 `caller-audience-match` 是收紧动作，可单独执行；
4. Nacos 的 `trusted-callers` / `client-allow-list` 旧数据暂留一个版本周期，仅作版本回滚锚点，新代码不消费；
5. 不要为了兼容调用方而放宽标志或协议错误语义。

## 8. 验证命令

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server -am \
  -Dtest='ApolloIntrospectionHttpContractTest,ApolloTenantIntrospectionScopePolicyTest,ApolloIntrospectionFieldContributorTest,ApolloIntrospectionScopeConfigurationTest,ApplicationProtocolProfileRepositoryImplTest'
```

用 `0010-introspection-client-verify-mysql.sql` 核对登记结果；脚本只读，不写库、不回显密钥 hash。

## 9. 未完成

1. **未在 dev/test 真实执行 `0012` 迁移与置位标志**（受“不执行迁移/不改生产”约束），登记数据未落到真实库。
2. **未做真实跨仓库联调**：`apollo-iam-server` 侧消费点与配置契约属外部仓库，本轮只出契约与清单。
3. 认证方式升级（mTLS / `private_key_jwt`）属独立计划，本轮固定 `client_secret_post`。
