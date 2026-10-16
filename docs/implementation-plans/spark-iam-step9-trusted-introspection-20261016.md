# Step 9：受信内省客户端交付（2026-10-16）

对应 SP3-1～SP3-3；专项方案见 [受信内部内省实施计划](par-trusted-introspection-plan-20261014.md)，
已实施部分的代码与配置记录见 [框架端口与宿主范围策略实施记录](introspection-scope-policy-implementation-20261015.md)。

## 1. 已完成

- **登记交付物**：新增只读校验脚本 `scripts/sql/v1/mysql/0010-introspection-client-verify-mysql.sql`
  并在 `execution-manifest.json` 登记为 `MANUAL`；脚本核对应用类型、协议客户端、认证方式、密钥状态、
  租户一致性与准入绑定为空，**不写入任何数据、不回显密钥 hash**（见 §3 登记说明）。
- **联调与负向矩阵（本地可重复）**：新增宿主级内省端点契约测试
  `ApolloIntrospectionHttpContractTest`（10 项），用**宿主真实的响应策略**（含 `tenant_id` / `aud`
  扩展注册）、真实框架内省端点与真实范围策略覆盖专项方案 §8.2 / §8.3 的矩阵：受信调用方获得
  `tenant_id` / `aud` / `sub`；范围外、未知、过期、已撤销一律 `200 + active:false` 且**逐字节一致**；
  白名单外回落默认同 client；allow-list 收紧；限流超限仍为 inactive；审计不含令牌原文；
  认证失败 401；`no-store` / `no-cache` 恒定；响应不含令牌原文。
- **消费方契约与配置指南**：见 §4 / §5；`sub` 由框架响应自带，`tenant_id` / `aud` 由宿主贡献点按
  受信调用方收敛披露，三者均已在本仓可验证。

## 2. 未完成

- **未在 dev/test 环境登记专用客户端**：无数据库迁移与外部环境操作授权，登记动作（管理面签发密钥）
  与脚本执行留给运维/deploy 流程；`trusted-callers` 白名单未写入 Nacos（不改 Nacos 约束）。
- **未做真实跨仓库联调**：`apollo-iam-server` 侧（`SparkIamIntrospectionClient` 的三处消费点、
  配置契约文档）属外部仓库，本轮只出契约与清单。
- 未 commit、未发布。

## 3. 登记说明（SP3-1）

登记目标是**内省专用 confidential client**，与 BFF 客户端（现 dev 契约中的 `AP20261014103`）解耦。
密钥只能由管理面签发（`sys_application_client_secret.secret_hash` 由服务端计算并只返回一次 hint），
因此登记走管理面、校验走只读脚本：

| 字段 | 取值 | 依据 |
| --- | --- | --- |
| `app_id` | 固定语义名，建议 `apollo-iam-server-introspect` | 便于审计检索；不得复用于任何第三方准入 |
| 租户 | 与待自省 token 的客户端同租户 | 范围策略默认按同租户放行；跨租户一律 inactive |
| `app_type` | `server` | 仅 server 可签发客户端密钥 |
| protocol | `oidc`（或 `oauth`） | 与既有登记惯例一致 |
| `grant_types` | `client_credentials` | 最小机器凭证；不要授权码/刷新/扩展 grant |
| `redirect_uri` / `response_types` / `enable_pkce` | 留空 / 关闭 | 无授权码流程 |
| `token_endpoint_auth_method` | `client_secret_post` | 与 IAM 侧实现一致；也是 PAR 第一版固定方式 |
| `subject_type` | 留空 | `pairwise` 需要 `sector_identifier_uri` |
| 客户端密钥 | 由管理面签发 | 凭据不写入仓库、不进日志 |

登记后用 `0010-introspection-client-verify-mysql.sql` 逐项核对（期望：应用/客户端/策略三行存在、
存在未过期且 active 的密钥、同租户校验为 1、准入绑定为 0 行）。

## 4. 配置指南（宿主）

```yaml
iam:
  introspection:
    scope:
      enabled: false                 # 缺省 false = 现状（同 client）；开启才有范围化内省
      trusted-callers: []            # 只填已验证的调用方 client id，例如 apollo-iam-server-introspect
      client-allow-list: []          # 非空时只认该集合，比"同租户"更紧
      cross-client-rate-limit: 60    # 跨客户端内省单窗口上限；超限按 active=false
      cross-client-rate-window: 1m
```

开启顺序：先登记客户端 → 再把其 client id 加入 `trusted-callers` → 最后打开 `enabled`。
回滚顺序相反：先移除白名单条目（等价现状），必要时再关闭 `enabled`；任一方向都只会更严。

## 5. 消费方契约（IAM 侧需要什么）

受信调用方只应依赖以下字段，且必须按「缺字段即 fail-closed」处理：

| 字段 | 来源 | 消费方语义 |
| --- | --- | --- |
| `active` | CDC framework | `false` 与未知/过期/撤销/范围外不可区分，不得据此区分原因 |
| `client_id` | framework | 与本地绑定的 client 比对 |
| `tenant_id` | 宿主贡献（仅受信调用方） | 与本地租户比对；缺失则拒绝 |
| `aud` | 宿主贡献（仅受信调用方） | 与目标资源比对；令牌未携带 `resource` 时缺失，视为无受众事实 |
| `sub` | framework | 唯一可信主体键，用于管理面按主体查询 |
| `scope` / `exp` / `iat` / `username` / `token_type` | framework | 既有语义不变 |

认证与传输：`POST /oauth/introspect`，`client_secret_post`；错误一律 401 且不透露令牌是否存在；
响应恒带 `Cache-Control: no-store`。

## 6. 变更文件清单

- `scripts/sql/v1/mysql/0010-introspection-client-verify-mysql.sql`（新增，只读）
- `scripts/sql/v1/execution-manifest.json`（新增 step 10，`MANUAL`）
- `authorization-server/src/test/java/org/apollo/oauth/iam/protocol/infrastructure/introspection/ApolloIntrospectionHttpContractTest.java`（新增，10 项）
- 文档：本文件

## 7. 验证命令与结果

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server -am \
  -Dtest=ApolloIntrospectionHttpContractTest -Dsurefire.failIfNoSpecifiedTests=false
```

BUILD SUCCESS，10 项通过（0 失败/错误/跳过），日志 `/private/tmp/spark-step9-introtest.log`；
随后由宿主完整 reactor（`mvn -o test -pl authorization-server,user-web-bff -am`）复核无回归。

排查要点：`invalid_client` 通常是租户不一致或凭据错误；`RegisteredClientRejectedException` 说明登记违反
`ApolloClientSpecification`（空 grant、未配凭据、非法认证方式）；连续认证失败会触发
`ClientAuthenticationSecurityGuard` 临时锁定，勿用错误密钥反复重试。

## 8. 未决事项及影响

1. 登记与白名单属运维动作：未执行前 `enabled=true` 也不会放行任何跨客户端内省（白名单为空即现状）。
2. `apollo-iam-server` 侧凭据独立化与配置契约文档仍待其仓库执行（外部依赖）。
3. 认证方式升级（mTLS / `private_key_jwt`）需同时放开 IAM 侧 `requireClientCredentials` 与表单构造，
   属独立计划；本轮固定 `client_secret_post`。
4. 真实 dev 联调（含第三方完整接入链路）仍需在授权环境执行，本地矩阵只证明端点契约与策略语义。
