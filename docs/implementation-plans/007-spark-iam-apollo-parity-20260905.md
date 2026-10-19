# SparkIAM 与 Apollo Parity 执行清单

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 状态

Active。本文用于推进 SparkIAM 与 Apollo 集成 parity 证据。本文不把本地测试或 MockMvc 结果解释为目标环境发布完成。

## 基线

| 项 | 当前基线 |
| --- | --- |
| SparkIAM | `8e7cf3a7baba2afdb56949bc73b547d85b55aa3c` |
| Apollo User Center | `a6e74737aee72195eefcef7ceb5d9b8bb28d41f6`，本地 `spark-iam-migration` 领先远端 4 个提交 |
| Apollo Web | 待目标环境执行时记录精确 commit 与构建号 |
| Java / Boot | Apollo 与 SparkIAM Boot2 线使用 Java 8 |

## 证据等级

| 等级 | 含义 | 能证明 | 不能证明 |
| --- | --- | --- | --- |
| E1 | 本地单元、架构、MockMvc / MockMvc 合同测试 | 类边界、协议字段、过滤器行为和装配语义 | 真实浏览器、目标网络和目标存储 |
| E3 | Apollo 集成环境 parity | Apollo Web、BFF、authorization-server、数据库、Redis、Nacos 与受控账号的端到端行为 | 生产灰度与回滚完成 |
| E4 | 目标环境发布证据 | 性能、观测、告警、回滚、审批和可追溯 artifact | 不适用；发布关闭层 |

## P1：Apollo 本地基线复核

2026-09-05 已在当前清单提交 `796f762884694a3820020d276f1412fae4a34588` 上使用 Zulu JDK `1.8.0_462` 扩展本地 E1 预检：

- `mvn test -pl user-web-bff`：`BUILD SUCCESS`，88 个测试，0 failures / 0 errors / 0 skipped；包含 BFF-01 对合法 return path 保留、外部绝对地址降级为 `/` 且实际保存净化值的回归测试。
- `authorization-server` P3 定向套件：`BUILD SUCCESS`，84 个测试，0 failures / 0 errors / 0 skipped；覆盖 assembly、受管 JWK / signing key、authorize 合同、client repository、client authentication、refresh replay audit、UserInfo、交互、TOTP、SSO effect 与社交登录装配 / provider gateway。
- 上述结果只提升本地预检信心；PAR / BFF 项仍必须等待 E3 真实环境证据。

2026-09-05 已在当前清单提交 `796f762884694a3820020d276f1412fae4a34588` 上使用 Zulu JDK `1.8.0_462` 复跑定向命令。结果：`BUILD SUCCESS`；`user-web-bff` 21 个测试、`authorization-server` 7 个测试，0 failures / 0 errors / 0 skipped。该结果仍为 E1 证据。

2026-09-05 已在 SparkIAM `8e7cf3a7baba2afdb56949bc73b547d85b55aa3c` 上使用 Zulu JDK `1.8.0_462` 执行 Boot2 协议定向反应堆测试（`iam-spring-boot2-parent/iam-spring-web -am`）。结果：`BUILD SUCCESS`，67 个测试，0 failures / 0 errors / 0 skipped；覆盖 shared golden 48、OIDC flow 4、introspection / revocation 6、token contract 9。该结果为 SparkIAM 本地 E1 证据，不关闭 Apollo E3 Pending。

2026-09-05 已在 Apollo `796f762884694a3820020d276f1412fae4a34588` 工作区使用 Zulu JDK `1.8.0_462` 补充 P3 / P4 定向 E1：

- `AuthorizationInteractionServiceImplTest`：`BUILD SUCCESS`，14 个测试，0 failures / 0 errors / 0 skipped；新增 Consent deny 断言，覆盖标准 `error=access_denied`、保留原始 `state`、无授权码且交互被消费。
- `BffServiceTest`：`BUILD SUCCESS`，11 个测试，0 failures / 0 errors / 0 skipped；新增两个 BFF 服务实例共享分布式状态的本地合同测试，login 实例写入 state / return path，callback 实例完成会话创建并一次性消费状态。
- 复核 `mvn test -pl authorization-server,user-web-bff`：`BUILD SUCCESS`，833 个测试，0 failures / 0 errors / 1 skipped。

以下为首次记录，执行时代码为 `b936a7a2c2858487d12c5372d1b4bd6e0d9f0857`：

2026-09-05 已使用 Zulu JDK `1.8.0_462` 执行以下定向测试：

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
PATH="/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home/bin:$PATH" \
mvn test -pl authorization-server,user-web-bff \
  -Dtest='PhaseSixIntegrationBoundaryTest,BffFlowIsolationTest,BffControllerTest,ApolloAuthorizeHttpContractIntegrationTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

结果：`BUILD SUCCESS`；`user-web-bff` 21 个测试、`authorization-server` 7 个测试，0 failures / 0 errors / 0 skipped。

覆盖结论：

1. Registered client 装配只保留兼容入口，SQL、Token 裁决和产品响应转换已分离。
2. Authorization Interaction Controller 保持 HTTP adapter，少于 300 行且不直接构造 `IamResponse`。
3. BFF 不依赖授权服务器、Administration internals、Flow infrastructure 或 `OAuth2ClientFlow`。
4. `/bff/**` 基础行为与 Apollo authorize HTTP 合同保持稳定。

限制：这是 E1 证据，依赖本地 Maven repository 中的 SparkIAM `0.1.0-SNAPSHOT`，不能替代 E3，也不能作为发布 artifact 证据。

## P2：测试环境发布与迁移前置确认

2026-09-05 用户确认：P2-01 至 P2-07 已在开发环境验证通过，不再作为测试环境发布的重复处理项或阻塞项。本页只记录该决策，不虚构开发环境 artifact 链接。测试环境发布时仍应按变更单记录实际部署 commit、构建号和执行人。

P2-08 / P2-09 不在发布前重复补材料，但必须在测试环境 `0001-0018` 迁移与 P3-P5 演练期间完成取证；涉及 `0004` 破坏式重建和其他破坏性步骤前，回滚资源必须已经可用并由负责人确认。

| 项 | 要求 |
| --- | --- |
| 版本 | SparkIAM、Apollo User Center、Apollo Web、前端构建号、数据库迁移版本、Nacos 配置版本 |
| 网络 | Apollo Web -> BFF -> authorization-server 的外部 HTTPS 地址、代理和证书链 |
| 数据 | 受控脱敏账号、`master` BFF client、精确 redirect / logout URI、Scope、PKCE、MFA 测试策略 |
| 密钥 | 生产 issuer、受管 JWK 快照、JWKS 缓存配置；不得在证据中记录私钥或 token |
| Redis | Standalone / Sentinel 拓扑、namespace、版本、持久化与恢复策略；授权存储不得启用 Cluster |
| 数据库 | MySQL / KingbaseES 精确版本、迁移脚本 SHA、执行人和回滚备份编号 |
| 观测 | correlation id、协议错误指标、Redis 指标、BFF session 指标、审计事件和告警路由 |
| 回滚 | 前一 artifact、配置快照、Redis key prefix、签名 key 快照和明确回滚负责人 |

当前已知环境信息如下；未知项由对应环境责任人补齐前保持阻塞：

取证任务拆解。填写时只记录版本、构建号、指纹、脱敏地址、拓扑、责任人和证据链接；凭据、Cookie、token、验证码和私钥一律不入文档。

| 任务 | 需要提交的最小证据 | 状态 |
| --- | --- | --- |
| P2-01 Apollo Web / 前端构建 | Apollo Web commit、前端构建号、artifact 引用 | Done（用户确认开发环境已验证，2026-09-05） |
| P2-02 数据库迁移 | 迁移版本、脚本 SHA、执行人、回滚备份编号 | Done（用户确认开发环境已验证，2026-09-05） |
| P2-03 Nacos 配置 | 配置版本或快照引用、执行人 | Done（用户确认开发环境已验证，2026-09-05） |
| P2-04 外部网络与证书 | Apollo Web / BFF / authorization-server 外部地址、代理摘要、证书链指纹 | Done（用户确认开发环境已验证，2026-09-05） |
| P2-05 受控账号与 BFF client | 受控账号引用、BFF client 引用、redirect / logout URI、Scope、PKCE 与 MFA 策略 | Done（用户确认开发环境已验证，2026-09-05） |
| P2-06 Redis | 拓扑、namespace、版本、持久化与恢复策略 | Done（用户确认开发环境已验证，2026-09-05） |
| P2-07 数据库运行版本 | MySQL / KingbaseES 精确版本与执行人 | Done（用户确认开发环境已验证，2026-09-05） |
| P2-08 观测与告警 | correlation 规则、指标 / trace / 告警路由引用 | Pending（测试环境演练期间归档） |
| P2-09 回滚资源 | 前一 artifact、配置快照、Redis key prefix、签名 key 快照与负责人 | Pending（破坏性步骤前确认可用，演练结束归档） |

| 项 | 当前值 / 证据 | 负责人 |
| --- | --- | --- |
| SparkIAM | `8e7cf3a7baba2afdb56949bc73b547d85b55aa3c` | 已确认 |
| Apollo User Center | 本地 `spark-iam-migration` `a6e74737aee72195eefcef7ceb5d9b8bb28d41f6`，领先远端 4 个提交 | 已确认 |
| Apollo Web / 前端构建号 | 开发环境已验证；测试发布时记录实际 commit 与构建号 | 用户已确认 |
| 数据库迁移版本 / 脚本 SHA / 回滚备份编号 | 开发环境已验证；测试演练按目标库执行台账记录 | 用户已确认 |
| Nacos 配置版本 / 快照引用 | 开发环境已验证；测试发布时记录实际版本或快照引用 | 用户已确认 |
| 外部地址、代理与证书链 | 开发环境已验证；测试发布时记录脱敏拓扑摘要 | 用户已确认 |
| 受控账号与 BFF client 登记 | 开发环境已验证；只记录引用，不记录 secret | 用户已确认 |
| Redis 拓扑与配置版本 | 开发环境已验证；测试发布时确认拓扑未启用授权 Cluster | 用户已确认 |
| 数据库版本与执行人 | 开发环境已验证；测试演练时记录精确版本与执行人 | 用户已确认 |
| 观测与告警路由 | Pending / 测试环境演练期间归档 | 待定 |
| 回滚 artifact / 签名 key 快照 / 负责人 | Pending / 破坏性步骤前确认可用 | 待定 |

## 测试环境 0001-0018 迁移演练

权威执行入口为 [`scripts/sql/README.md`](../../scripts/sql/README.md) 与 `execution-manifest.json`（旧脚本集已废弃）。执行顺序以 manifest 的 `step` 为准，不能只按文件名排序或重放历史脚本。

| 数据库 | 演练范围 | 说明 |
| --- | --- | --- |
| MySQL | `0001-0018` | `0011` 为条件数据治理；`0015` 为稳定期 deferred cleanup，未满足全部门禁时登记 Deferred，不得强跑 |
| KingbaseES | `0001-0010`、`0012-0018` | `0011` 为 MySQL 专属步骤，KingbaseES 故意缺号；`0015` 同样必须满足稳定期门禁 |

执行与停止规则：

1. 发布前记录 Apollo User Center、Apollo Web、SparkIAM artifact、数据库脚本 SHA、Nacos 配置版本和执行人；破坏性步骤前确认回滚资源可用。
2. 依据目标库已执行脚本台账断点续跑；已执行历史脚本不得为了推进清单而重放。
3. 每个 SQL 文件内的 precheck、mutation、postcheck 均按文件顺序执行；任一门禁失败或预检 / 后验非空时立即停止，不得从文件中间继续。
4. `0004` 是 Flow 破坏式重建边界，必须具备可恢复备份和停机窗口；`0005`、`0006` 依次依赖其完成。
5. `0007` 完成后清理用户缓存或重启 `apollo-user-center`；`0012` 全部预检清零并提交后同样清理用户缓存或重启服务。
6. `0008` 需要 BinHub 新链路验收、无流量证据、备份和归档审批；`0010` 需确认旧表已备份且无有效历史数据。
7. MySQL 只有在 `0012` 预检存在重复时执行 `0011`，且先完成外部可恢复备份与保留行人工确认；执行后重跑 `0012` 全部预检。
8. `0013` / `0014` 补建并初始化存量租户登录策略；`0016` / `0017` 创建租户认证页品牌与受控资产表；`0018` 依赖 `0014` 与 `0017` 后验，并确认唯一活跃 master 租户。
9. 迁移完成后无需再执行环境专属 `environment/master-bff-client-uri-mysql.sql`；`authorization-server` 启动时按 `spark-user-web` 登记项自动对账 master BFF 的登录与退出回调。

关闭标准：MySQL / KingbaseES 各自 manifest 中可执行步骤全部通过；条件或 deferred 步骤有明确 Passed、Not-applicable 或 Deferred 结论；脚本 SHA、执行台账、备份编号、后验结果、缓存清理 / 重启记录和环境 SQL 变更单已归档，且证据不含任何敏感凭据。

## P3-P5 一次性执行包

当前处理决定：先发布测试环境并完成 `0001-0018` 迁移演练，然后 P3 / P4 / P5 在同一测试环境窗口内顺序执行，不再拆成多轮排期。P2-01 至 P2-07 已由用户确认在开发环境验证通过，不再阻塞；下列 E3 项不能通过本地 E1 或 Mock 结果关闭，统一按 `Pending (test migration / E3 drill)` 理解。

| 批次 | 范围 | 执行顺序 | 停止条件 | 关闭证据 |
| --- | --- | --- | --- | --- |
| G0 测试发布与迁移 | P2-01 至 P2-09、`0001-0018` | 记录测试环境实际部署版本；按 MySQL / KingbaseES manifest 断点续跑迁移；完成环境专属 SQL 与缓存清理 / 重启 | 部署版本不一致、manifest 门禁失败、破坏性步骤回滚资源不可用或凭据管理不合规 | 迁移执行台账、脚本 SHA、备份编号、后验结果、P2-08 / P2-09 脱敏证据与负责人结论 |
| G1 基础协议批 | PAR-01 至 PAR-08、PAR-12 至 PAR-16 | Discovery / JWKS -> authorize / 错误矩阵 -> 登录与 Consent allow / deny -> token / introspection / revocation / UserInfo / logout | issuer、JWKS、redirect、客户端认证或 fail closed 失败时停止后续授权流 | 每项有 E3 结果、脱敏 HAR / 日志摘要与 correlation id |
| G2 身份交互批 | PAR-09 至 PAR-11 | MFA 成败 -> TOTP enrollment -> 已登记社交 IdP callback | MFA 或 TOTP 关键路径失败时停止社交登录；无社交 fixture 时登记 Conditional 阻塞与替代审批 | 每项有 E3 结果；社交登录必须记录 IdP 引用与 state 一次性消费证据 |
| G3 BFF 批 | BFF-01 至 BFF-12 | login / callback -> Cookie / CSRF / session -> refresh / logout -> 租户切换 / Admin proxy -> BFF / SSO 与 Bearer 隔离 -> 双实例 | Cookie、CSRF、state 一次性消费或双节点状态不一致时停止性能与回滚演练 | 每项有 E3 结果；BFF-06 / BFF-12 必须记录双实例或等价目标拓扑证据 |
| G4 运维回滚批 | OPS-01 至 OPS-09 | correlation / 指标 / 审计 / trace 告警 -> Flow lease 与 Redis 回滚演练 -> 签名 key 轮换 / 回滚 -> 可追溯发布物与整组回滚冒烟 | P3 / P4 任一项未通过，或回滚 artifact、签名 key 快照、负责人缺失 | 每项有目标环境演练记录、指标对照与发布负责人结论；风险豁免必须写明范围和截止时间 |

一次性关闭规则：G0 迁移完成且应用就绪后进入 G1；G1 / G2 / G3 全部通过后才执行 G4 的破坏性演练；所有失败记录保留，不得删除或改写。PAR / BFF / OPS 不使用截图，也不得共用无 correlation id 的孤立日志片段。

| 批次 | 执行人 | 结果 | 证据 / 阻塞原因 | 发布负责人签署 |
| --- | --- | --- | --- | --- |
| G0 | 待定 | Pending | 等待测试环境发布与 `0001-0018` 迁移演练 | 待定 |
| G1 | 待定 | Pending | 等待 G0 迁移完成且应用就绪 | 待定 |
| G2 | 待定 | Pending | 等待 G0 / G1 | 待定 |
| G3 | 待定 | Pending | 等待 G0 / G1 | 待定 |
| G4 | 待定 | Pending | 等待 G0 / G1 / G2 / G3 | 待定 |

## P3：协议与交互 Parity

| ID | 场景 | 必验行为 | 状态 |
| --- | --- | --- | --- |
| PAR-01 | Discovery | issuer 稳定；只输出启用 endpoint；无 Apollo envelope | Pending (test migration / E3 drill) |
| PAR-02 | JWKS | 返回公钥参数；响应和日志无 `d/p/q/dp/dq/qi/k` | Pending (test migration / E3 drill) |
| PAR-03 | authorize 发起 | Authorization Code + PKCE `S256`；无 client secret；state 保留 | Pending (test migration / E3 drill) |
| PAR-04 | 外部登录页 | 只传递服务端交互引用与 CSRF；URL 无 token / secret | Pending (test migration / E3 drill) |
| PAR-05 | 登录成功 | resume 后签发授权码并回到登记 callback | Pending (test migration / E3 drill) |
| PAR-06 | 登录失败 | 标准协议错误或交互错误；无内部堆栈与敏感上下文 | Pending (test migration / E3 drill) |
| PAR-07 | Consent allow | 授权码回调成功，token 字段符合 SparkIAM golden contract | Pending (test migration / E3 drill) |
| PAR-08 | Consent deny | callback 为标准 `access_denied`，不换 token | Pending (test migration / E3 drill) |
| PAR-09 | MFA 成功 / 失败 | 正确验证码继续流程；错误验证码不消费最终授权；不泄露 challenge | Pending (test migration / E3 drill) |
| PAR-10 | TOTP enrollment | 受控账号可完成注册、确认和恢复授权；重复提交被拒绝 | Pending (test migration / E3 drill) |
| PAR-11 | 社交登录 | 至少一个已登记真实或准生产 IdP callback 通过；state 一次性消费 | Conditional / Pending (test migration / E3 drill) |
| PAR-12 | token | 字段、Header、TTL 和 scope 与 SparkIAM contract 一致；无显式 null | Pending (test migration / E3 drill) |
| PAR-13 | introspection / revocation | active / inactive、跨客户端拒绝、重复撤销和客户端认证失败语义正确 | Pending (test migration / E3 drill) |
| PAR-14 | UserInfo | Bearer 校验、scope 最小 claims、失败为标准 OIDC / OAuth 错误 | Pending (test migration / E3 drill) |
| PAR-15 | logout | 已登记 post-logout URI 精确匹配；未登记 URI 拒绝或按合同 fallback；无 token 泄露 | Pending (test migration / E3 drill) |
| PAR-16 | 错误矩阵 | invalid client、invalid redirect、invalid scope、PKCE 失败、state 重放均 fail closed | Pending (test migration / E3 drill) |

## P4：BFF 与租户 Parity

| ID | 场景 | 必验行为 | 状态 |
| --- | --- | --- | --- |
| BFF-01 | login / callback | return path 经 allowlist 校验；callback 一次性消费 state 与 code | Pending (test migration / E3 drill) |
| BFF-02 | Cookie | `__Host-apollo-bff`、Secure、HttpOnly、正确 SameSite / Path / Max-Age；无 Domain 跨应用共享 | Pending (test migration / E3 drill) |
| BFF-03 | CSRF | 写请求必须携带 session 绑定 CSRF；缺失 / 错误请求拒绝且 session 状态不变 | Pending (test migration / E3 drill) |
| BFF-04 | session 读取 | 未登录、有效、过期、撤销和损坏 payload 均为确定行为；损坏 payload fail closed | Pending (test migration / E3 drill) |
| BFF-05 | lazy refresh | token 过期前后的 session 读取与下游管理调用行为一致 | Pending (test migration / E3 drill) |
| BFF-06 | 并发 refresh | 多请求 / 多节点并发刷新只轮换一次；失败不覆盖有效 session | Pending (test migration / E3 drill) |
| BFF-07 | logout | 撤销 token、删除 session、清理 Cookie；下游撤销失败时行为与文档一致 | Pending (test migration / E3 drill) |
| BFF-08 | 租户切换 | 只允许策略内租户；审计 ingress 成功或 fail closed；拒绝时 session 不变 | Pending (test migration / E3 drill) |
| BFF-09 | Admin proxy | 仅 Cookie + CSRF；清洗外部不可信 header；下游使用服务端身份与授权 | Pending (test migration / E3 drill) |
| BFF-10 | BFF / SSO 隔离 | Apollo SSO 会话与应用 BFF session 独立；撤销互不产生共享 Cookie 语义 | Pending (test migration / E3 drill) |
| BFF-11 | Bearer 隔离 | `/admin/**` 或外部 API 继续只使用 Bearer；无 Cookie / Bearer fallback | Pending (test migration / E3 drill) |
| BFF-12 | 多节点 | 两个 BFF 实例分别承接 login 与 callback / session 读取，状态一致 | Pending (test migration / E3 drill) |

## P5：观测、性能与回滚门禁

Parity 通过只表示行为等价；发布前还必须归档以下证据。

| ID | 门禁 | 要求 | 状态 |
| --- | --- | --- | --- |
| OPS-01 | correlation | 登录、token、logout、BFF 和审计事件可通过 correlation id 关联 | Pending (test deployment / drills) |
| OPS-02 | 指标 | authorize、token、Redis command、BFF proxy 的 p95 和 command count 不劣化基线 | Pending (test deployment / drills) |
| OPS-03 | 安全审计 | 租户切换、策略拒绝、refresh replay、signing key 事件进入目标审计链路 | Pending (test deployment / drills) |
| OPS-04 | trace / 告警 | 目标环境 trace 采样、错误率告警、Redis 和 BFF session 告警可用 | Pending (test deployment / drills) |
| OPS-05 | Flow lease | 旧 owner fencing、restart、recoverable failure 演练通过 | Pending (test deployment / drills) |
| OPS-06 | Redis 回滚 | 当前 key 读取与同 schema artifact 回滚演练通过 | Pending (test deployment / drills) |
| OPS-07 | 签名 key | 轮换、JWKS 缓存重叠窗口和回滚演练通过 | Pending (test deployment / drills) |
| OPS-08 | 发布物 | Apollo 消费可追溯 SparkIAM artifact，不依赖开发者本地 SNAPSHOT | Pending (test deployment / drills) |
| OPS-09 | 回滚 | 恢复前一 Apollo / SparkIAM / Web 部署单元并完成核心协议冒烟 | Pending (test deployment / drills) |

## 证据记录格式

每个 Pending 项关闭时追加一行，不删除失败记录：

| 日期 | 执行人 | 环境 | 代码 / artifact | 结果 | 证据链接 | 备注 |
| --- | --- | --- | --- | --- | --- | --- |
| 2026-09-05 | Codex | 本地 Apollo | SparkIAM local snapshot + Apollo `b936a7a2c` | E1 PASS | 本页 P1 | 28 tests，0 failed |
| 2026-09-05 | Codex | 本地 Apollo | SparkIAM local snapshot + Apollo `796f76288` | E1 PASS | 本页 P1 | 28 tests，0 failed；JDK `1.8.0_462` |
| 2026-09-05 | Codex | 本地 Apollo | SparkIAM local snapshot + Apollo `796f76288` + BFF-01 working tree | E1 PASS | 本页 P1 | `user-web-bff` 88 tests，0 failed；JDK `1.8.0_462` |
| 2026-09-05 | Codex | 本地 SparkIAM | SparkIAM `8e7cf3a7b` Boot2 reactor | E1 PASS | 本页 P1 | 协议定向 67 tests，0 failed；JDK `1.8.0_462` |
| 2026-09-05 | Codex | 本地 Apollo | SparkIAM local snapshot + Apollo `796f76288` + PAR-07 / PAR-08 working tree | E1 PASS | 本页 P1 | `AuthorizationInteractionServiceImplTest` 14 tests，0 failed；JDK `1.8.0_462` |
| 2026-09-05 | Codex | 本地 Apollo | SparkIAM local snapshot + Apollo `796f76288` + BFF-12 working tree | E1 PASS | 本页 P1 | `BffServiceTest` 11 tests，0 failed；JDK `1.8.0_462` |
| 2026-09-05 | Codex | 本地 Apollo | SparkIAM local snapshot + Apollo `796f76288` + P2 / P3 / P4 working tree | E1 PASS | 本页 P1 | `authorization-server,user-web-bff` 833 tests，0 failed / 0 errors / 1 skipped；JDK `1.8.0_462` |

证据可以是测试平台用例、变更单、录屏、脱敏 HAR 摘要或日志归档链接。禁止记录密码、client secret、授权码、access token、refresh token、ID token、Cookie、session id、MFA 验证码或私钥。

## 退出条件

1. P2 前置检查无未知项，敏感凭据未进入文档。
2. PAR-01 至 PAR-16 中非 Conditional 项全部通过；Conditional 项若无社交 IdP fixture，必须登记阻塞和替代审批。
3. BFF-01 至 BFF-12 全部通过，尤其并发 refresh、多节点和 fail closed 行为。
4. OPS-01 至 OPS-09 全部关闭，或由发布负责人形成明确的风险豁免和截止时间。
5. Apollo parity 记录指向可追溯 artifact 与真实环境；不得引用本地 `0.1.0-SNAPSHOT` 作为最终发布证据。
