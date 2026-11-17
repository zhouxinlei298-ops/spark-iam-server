# 公开账号安全实施检查记录

日期：2026-10-19。阶段为 R0 设计修订、R1/R2/R3 部分实现与 R4 前端联动；不代表 R0–R6 全部完成、发布或目标环境验收。

## 分支与范围

- `spark-iam-server`：`feat/public-registration-security`，HEAD `7940abd9903c7d2915f7763e94bf540ce56e6e41`。保留任务开始时已有未提交设计包与导航修改。
- `spark-user-web`：同名分支，HEAD `341f9aee799730e862763c30ef95a1e87908928c`，本阶段修改公开账号流程 API、注册与找回密码页面及专项测试。
- 业务仍在 administration.principal 现有分层；没有新建子领域、业务包树或 Maven 模块。SecurityKeyPurpose 七类不变，通过既有公开 VerificationSecretCipher 调用验证码加密，不访问其他领域 registry/store/mapper。
- 不包含管理 SDK 请求签名、BFF 签名迁移、OAuth/OIDC、Apollo SDK、网关或 spark-signature。

## 已实现与安全不变量

- 状态存储在发码及消费前核对 tenant、purpose、method、identifier，消费脚本在计错/删除前再次复核权威绑定。
- 验证码采用既有 verification AES-GCM API，加密内容包括完整流程绑定。消费先解密比对，再原子 CAS 状态和 envelope 快照；密钥/密文/Redis 故障失败关闭，不降级裸摘要。
- 重发保留累计错误及剩余硬 TTL；同流程键使用一个 Cluster hash tag。发送次数和六十秒冷却写入 CAS 快照，最多三次预留，不退还未知投递的发送预算。
- 旧无流程纯密码注册拒绝；完整受保护纯密码流程尚未实现，当前不能发布为功能完成。
- opaque 凭证的 32 字节熵、43 字符规范编码/摘要基础类已实现；慢速请求比较使用随机盐、600000 次 PBKDF2-HMAC-SHA256 和完整长度前缀字段，最多两个并发计算。opaque 凭证已接入浏览器 Cookie、独立 CSRF 和单次动作票据；慢速请求比较尚未接入数据库操作记录，不能声称已有 DB 幂等。
- 新增公开类/方法写明职责、失败与副作用；状态存储保持唯一生产注入构造器。Java 8 编译及依赖反应堆验证通过。宿主未检索到已配置的 Java formatter，沿用现有四空格风格，仅整理本任务文件，未执行全仓格式化。

## 本地验证证据

使用 Zulu JDK 8 与仓库 Maven `-pl authorization-server -am`：

1. 最终基础与架构合并检查共 53 项通过，0 failure、0 error、0 skip，包含领域包/依赖、跨域持久化、控制器路径、DTO 落位、配置落位与请求上下文隔离。
2. 完成发送预算与故障测试后，定向重跑共 26 项通过，0 failure、0 error、0 skip：状态单测 4、真实 Redis 5、HTTP 控制器 12、opaque 2、慢速请求比较 3。
3. 真实 Redis 为本机临时 `redis:8.6.1`，只绑定 loopback 随机端口，禁用持久化，不连接既有业务 Redis，不执行清库；验证结束后已停止并自动移除该临时容器。覆盖跨租户/用途/方式/账号、64 并发发码一次预留、64 并发一次消费、重发错误预算/TTL、发送总额及跨流程密文替换。测试仅使用公开测试材料，不回显验证码、Cookie 或密钥；关闭 Redis 客户端命令 DEBUG 日志。
4. 慢速请求比较的 3 项测试约 4.4–5.1 秒，覆盖密码 72 字节之后的差异、租户和字段边界、随机盐、未知版本与非法输入。此值仅是本机测试时长，不是生产容量基准。

定向复现示例（端口指向自行创建的隔离本机 Redis）：

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  mvn -pl authorization-server -am \
  -Dtest=PublicAccountOpaqueCredentialTest,PublicAccountRequestVerifierTest,PublicRegistrationStateStoreTest,PublicRegistrationControllerTest,PublicRegistrationRedisTest \
  -DpublicAccount.redisPort=<本机隔离端口> \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

未传 `publicAccount.redisPort` 时，真实 Redis 测试显式跳过；不能将跳过算为通过。当前实测为单节点 Redis；同槽键布局不等于真实 Redis Cluster 验收。

## 本轮补充验证（2026-10-19）

- 供应商尚未选定，按用户明确决定保持真实验证码投递关闭。唯一生产挑战适配器 `UnavailablePublicAccountChallengeVerifier` 始终拒绝；策略返回 `deliveryAvailable=false`，前端不发起投递。没有生产绕过开关。
- 精确 Origin、来源代理 CIDR、严格 JSON/重复字段、正文上限与公开账号路径隔离已实现。预算按 global/tenant/source/identifier 独立建键、按固定顺序保守预留；尚未完成业务邮件成本配额与专项容量验证。
- 绑定匿名 `__Host-public-account` Cookie、独立 CSRF 和短时动作票据；恢复只轮换证明，不发送邮件、不写账号、不延长流程硬截止。完整数据库恢复状态机仍待实现。
- 本轮合并检查 66 项全部通过，0 failure/error/skip，包含真实 Redis、HTTP 输入、来源解析、控制器及架构检查。修复 Controller 对基础设施的新增依赖，改用 HTTP 适配契约；只同步实际新增配置和恢复路由基线，未扩大 layer 依赖债务阈值。
- 随后新增挑战拒绝/异常不投递及安全 Cookie/重复证明适配测试，定向检查 17 项全部通过，0 failure/error/skip。两次检查有重叠，不将其相加作为独立测试总数。
- 最终合并验证 77 项全部通过，0 failure/error/skip，包含上述专项、新增密码重置不投递，以及 opaque/慢速请求比较测试；最终日志 `/tmp/public-account-final-check.log`。此为一次合并执行的计数，不叠加前序重跑。
- 前端页面实例仅内存持有证明，使用独立同源 fetch、同步单飞、显式恢复、卸载清理及租户切换失效；未调用管理 BFF 的自动重试或 401 恢复。
- 前端生产构建（含 vue-tsc）通过；增加租户切换失效后，最终流程专项测试 9 项通过，5 个相关文件定向 ESLint 及 vue-tsc 再次通过。构建仍有仓库既有的大包提示，不代表浏览器端到端验收。
- 本轮 Redis 使用本机隔离 redis:8.6.1 单节点，验证结束后停止并自动移除任务容器；不据此声明 Cluster、MySQL、完整浏览器或目标环境验收。

## R3 固定主体与双数据库检查点（2026-10-19）

- 重置启动固定内部主体、启动时用户版本和受控恢复渠道摘要。发码/完成不按 caller 账号重新选用户；用户版本或渠道变化时旧流程失效。验证码 envelope v2 同时认证主体、用户版本与渠道摘要；旧无绑定流程拒绝。
- 新 PublicAccountRecoveryContact 只允许受控读取恢复邮箱；唯一生产适配器当前默认不可用。禁止以 sys_users.email 投影当明文地址、读取失败回退或冒用 MFA 揭示授权。该边界仍需完整适配，不能称恢复功能已就绪。
- 改密使用显式 tenant/id/version、持久化渠道快照与 verified/enabled/deleted 条件，成功才递增版本并执行后续撤销；零行更新不返回成功。用户 version 不等于流程 executionVersion，尚无 DB 幂等/fencing。
- 数据库专有严格比较已通过 MyBatis databaseId 隔离。元数据映射 MySQL/PostgreSQL，未知产品在 Mapper 装配时拒绝；确认仓库 MyBatis Plus 3.5.7 自动配置会注入 DatabaseIdProvider。
- 隔离 MySQL 8.4.11 与 PostgreSQL 17.6 共用实际 Mapper 语义矩阵，覆盖严格渠道比较、跨租户、验证/启用状态、版本递增、16 并发一次写入、回滚和未知产品拒绝。测试不连接业务数据库；使用最小布尔列结构，不能视为历史全库迁移验证。
- 最终合并检查 98 项全部通过，0 failure/error/skip，包含真实 MySQL/PostgreSQL/Redis、启动用户版本变更拒绝、受控渠道不可用拒绝及架构门禁。日志 `/tmp/public-account-r3-subject-version-final.log`。此前 97 项检查不叠加计数。
- 本轮没有新增或执行业务迁移；PostgreSQL 驱动为 test scope，宿主完整启动、其余 SQL、数据保护和全量结构兼容均未验收。本任务隔离 MySQL、PostgreSQL、Redis 在验证后停止并自动移除，未连接既有业务服务。参见 [恢复渠道与双数据库契约](recovery-database-contract.md)。

## R3 同库操作记录基础（2026-10-19）

- 按项目 MyBatis-Plus 约束移除 `JdbcPublicAccountOperationJournal`，改为 `PublicAccountOperationJournalImpl` + `PublicAccountOperationMapper`；无业务 JdbcTemplate、手写连接或 PreparedStatement。Mapper 用 databaseId 隔离预留冲突语法，所有操作显式绑定可信租户和完整联合键。新增架构检查禁止主体域应用层及 Repository 直接依赖 JDBC 数据访问 API，未扩大分层债务阈值。
- 首次请求证明与固定截止独立预留；随后持有数据库行锁执行同步同库回调，业务与最小结果一起提交。失败时业务、完成标记及锁内版本一起回滚，预留保留供同绑定重试。该版本不授权异步写入，不是释放锁后的租约接管方案；参见 ADR-0015。
- 真实 MySQL 8.4.11 / PostgreSQL 17.6 均通过 8 项共享操作记录矩阵：重复及新实例恢复、业务回滚后重试、绑定篡改拒绝、16 并发一次效果、过期与已有事务拒绝、真实表及全部列注释、未知产品拒绝、有界锁等待后重试。锁等待验证使用 1 秒事务超时，未越过持锁者写入。
- 注册服务不再在事务内吞掉唯一约束异常，入口在事务代理返回异常后映射固定失败，避免事务部分提交；实际注册角色/同意后续异常的完整数据库集成仍待补充。
- 最终合并检查 **81 项，0 failure/error/skip**，包含操作记录双方言矩阵、恢复 Mapper 双方言矩阵、注册/控制器单测及架构检查。日志 `/tmp/public-account-mybatis-final.log`，不与之前检查累计计数。v2 迁移脚本及执行清单独立维护，不改写 v1 历史脚本。
- 当前尚未把 journal 接入真实注册/改密回调及 Redis PROCESSING；不宣称浏览器到数据库端到端幂等完成。受控恢复渠道、可靠撤销 outbox、清理保留策略仍待完成，真实投递关闭。未连接业务数据库，未执行目标环境迁移。

## 注册 PROCESSING 与提交恢复接入（2026-10-19）

- 注册 complete 已接入 `claimProcessing`：验证码通过时 Lua 原子删除验证码并固定 PROCESSING 证明及硬截止；同请求重试只比较固定证明，改变密码/条款等输入拒绝；PROCESSING 禁止再投递或恢复 SEND_CODE。浏览器证明与预算仍是调用前置。
- 注册调用同库 journal 的锁内回调，再通过现有自助注册服务 Spring 事务代理创建账号及关系。已提交记录直接返回最小结果，避免账号查重否定合法重试。角色、关系或条款保存返回 false 一律抛异常回滚。
- 只读恢复在 Cookie/CSRF 和预算校验后查询操作结果；仅返回状态和下一动作，禁止主体 ID、请求证明或写入票据。前端识别 ACTIVE/LOGIN 与 PENDING_APPROVAL/WAIT_FOR_APPROVAL 后清理流程，不再提交密码。
- 最终后端合并检查 **109 项，0 failure/error/skip**，日志 `/tmp/public-account-processing-final-verified.log`。包含真实 Redis、MySQL 8.4.11、PostgreSQL 17.6 组合的回滚重试与提交响应丢失、新实例只读恢复、固定证明及并发竞争，以及 Spring 注册服务代理后续同意失败回滚。服务代理测试的用户 Repository 通过测试 Mapper 写入最小业务效果表，保护适配及其余仓储为替身；不代表完整用户表、数据保护与宿主环境验收。
- 前端流程测试 **11 项通过**，类型检查、定向 ESLint（0 warning/error）和生产构建通过；日志 `/tmp/public-account-processing-{frontend,types,eslint,build}.log`。构建提示不作为运行环境验收。
- v2 表及字段注释已按用户要求缩短，详细状态、安全与保留约束转入详细设计；两种数据库同步维护全部注释。测试最小用户表亦补全表/列注释。缩短后双方言真实元数据检查 2 项通过（0 failure/error/skip），日志 `/tmp/public-account-short-comments.log`。本任务隔离 Redis、MySQL、PostgreSQL 容器验证后停止并自动移除。
- 当前只完成注册链路这一段接入。密码重置仍使用旧消费流程，可靠撤销 outbox、受控恢复渠道、Redis 完整终态投影及清理保留策略尚未完成。真实挑战/投递关闭，未提交、推送、部署或执行目标环境迁移。

## 密码重置撤销待办基础（2026-10-19）

- 现有同步撤销会访问 SSO/授权存储，不能与密码行更新形成单一数据库事务，且尚无持久化重试证明。本轮补充 principal 内 `PublicPasswordResetRevocationOutbox` 端口、MyBatis-Plus Mapper/Repository 与 v2 双方言空表脚本；未改动框架协议或跨领域授权存储。
- 追加必须在已存在可写事务中执行（MANDATORY 与显式守卫），不单独提交；固定 tenant/flow/subject/改密后 version，联合键冲突触发回滚，不覆盖或静默忽略。当前仅写 PENDING；该用户行 version 尚不是认证路径已校验的独立凭据世代号。
- 真实 MySQL 8.4.11、PostgreSQL 17.6 新增 5 项共享矩阵：改密后/待办落库后异常整体回滚及重试；16 并发一次改密/一次待办；待办唯一键冲突回滚改密；缺事务/只读事务/非法主体拒绝；表注释与 6/6 字段注释完整。使用实际恢复 Mapper 写入最小用户投影，密码列为公开测试编码占位值，不连接业务库。
- 最终合并检查 **119 项，0 failure/error/skip**，日志 `/tmp/public-account-revocation-outbox-final.log`，包含注册 PROCESSING/恢复、真实 Redis/双库、注册服务代理及架构回归；不与先前 117/109 项检查累计计数。迁移清单契约另 **4 项通过，0 failure/error/skip**，验证 v1 历史边界与 v2 两库文件/顺序/门禁一致性，日志 `/tmp/public-account-revocation-manifest.log`。本任务隔离 Redis/MySQL/PostgreSQL 在验证后停止并自动移除。
- 尚未接入公开 resetComplete 或外部撤销执行器；可靠落库不等于撤销完成。密码重置的 PROCESSING/结果恢复、执行器崩溃恢复与并发凭据语义、覆盖范围及最长生效延迟仍需补齐。真实投递持续关闭，未提交/推送/部署或执行目标环境迁移。

## 密码重置撤销执行内核（2026-10-19）

- 新增单条待办执行内核：短事务 CAS 认领，事务外调用撤销端口，再以认领版本及有效租约确认；支持失败退避、过期认领恢复及次数耗尽后 FAILED。数据库认领版本只保护待办状态，不能替代外部凭据隔离。
- `spark.iam.public-account.revocation` 集中绑定配置，默认关闭；唯一生产撤销适配仍不可用。关闭或适配不可用时不访问待办数据库、不消耗尝试次数。尚无自动扫描、调度或 FAILED 重放入口，未接入公开 resetComplete。
- 新增 v2 双方言 0003 增量脚本，保留既有 0002；真实 MySQL 8.4.11、PostgreSQL 17.6 验证表注释及 13/13 字段注释完整。共享故障矩阵覆盖退避耗尽、并发竞争、过期执行者隔离、最后一次执行崩溃和迟到返回；撤销端口调用位于数据库事务外。
- 合并检查 **133 项，0 failure/error/skip**，日志 `/tmp/public-account-revocation-dispatch-final.log`，包含真实 Redis、双库事务/并发、注册流程与架构检查。随后补充“撤销成功但数据库确认丢失”的双库检查 **2 项，0 failure/error/skip**，日志 `/tmp/public-account-revocation-ack-loss.log`：过期后重试使用稳定操作键，受控幂等替身仅产生一次效果。两次检查分别报告，不累计为单次测试结果；替身不能证明实际 SSO/Token 撤销已具备幂等或版本隔离。
- 真正版本感知撤销适配、凭据覆盖范围及最长延迟仍未完成；超时约束由后续真实适配兑现，内核不通过取消线程假定外部副作用已停止。真实投递保持关闭，未提交、推送、部署或执行目标环境迁移。

## 密码重置同库提交适配（2026-10-20）

- 新增 `PublicPasswordResetCommit` 应用端口及 `PublicPasswordResetCommitImpl` 基础设施适配器，入口传入固定主体、启动版本、持久化渠道值与编码密码；未向应用层新增 Entity 依赖，未放宽架构债务基线。
- journal 锁内事务执行实际仓储的条件改密、追加撤销待办及最小 PASSWORD_RESET 结果。条件写失败或待办唯一键冲突抛异常并整体回滚；已完成重试由 journal 返回结果，不重复更新密码；版本溢出在写入前拒绝。
- 新增共享双库用例使用实际 `UserRepositoryImpl`、`UserMapper`、journal 及 outbox，通过测试注入 Mapper 并用 spy 仅统计调用次数；没有以仓储替身绕过实际参数校验。覆盖待办冲突回滚、提交重试不重复写、旧版本拒绝且无待办/完成结果、错误用途及版本溢出。业务用户表仍是隔离最小投影，不代表完整用户表和数据保护环境验收。
- 最终本地检查 **69 项，0 failure/error/skip**，日志 `/tmp/public-reset-commit-verified.log`，包含 MySQL 8.4.11 / PostgreSQL 17.6 各 21 项操作矩阵、真实 Redis 恢复组合及相关架构检查。首次构建受 Maven 缓存写权限限制，最终通过离线模式使用已有依赖完成。`git diff --check` 通过；本轮未新增表结构 SQL。
- 公开 resetComplete 仍未接入该端口；须连同 Redis PROCESSING、只读恢复和前端等待语义一起切换。PASSWORD_RESET 不能作为返回 LOGIN 的充分条件；真实版本感知撤销适配、扫描调度及撤销时效仍待完成。真实投递及撤销执行开关保持关闭，未提交、推送、部署或操作目标环境数据库。本任务专属 MySQL/PostgreSQL/Redis 容器验证后停止并自动移除。

## 密码重置 PROCESSING 与待处理恢复接入（2026-10-20）

- resetComplete 已移除外层事务与 consumeVerified 删除流程，改为固定完整请求（密码、REVOKE_REQUIRED_V1、既有主体/版本/渠道摘要）的 PROCESSING。固定证明重试先查已提交结果，未提交时校验可信恢复主体与渠道，再经同库提交端口写密码、待办及结果。失败保留 PROCESSING，不调用旧同步全量撤销。
- 公开重置只支持明确要求撤销旧凭据的租户策略；revokeSessionsAfterReset=false/null 在 start/code/complete 拒绝，不能绕过待办走旧路径。真实投递及撤销执行开关仍关闭。
- 提交和恢复统一返回 PASSWORD_RESET_PENDING / WAIT_FOR_REVOCATION。恢复先核验 Cookie/CSRF/预算，仅返回两个分类字段；finish 不合并新的写入票据。数据库异常返回 503，不能返回 LOGIN 或降级为可写结果。
- 前端停止把任意重置成功响应当作可登录；待处理时清除密码/验证码，保留页面内恢复证明，仅允许显式只读查询。已获待处理结果后，即使后续恢复返回动作许可也拒绝再次提交密码。离开页面清空证明，无自动轮询或自动写重试。
- 最终后端合并检查 **143 项，0 failure/error/skip**，日志 `/tmp/public-reset-processing-final.log`。包含 MySQL 8.4.11 / PostgreSQL 17.6 各 22 项操作矩阵、真实 Redis 12 项、编排/恢复/架构回归。新增 Redis+双库组合使用实际仓储、Mapper、journal、outbox 和浏览器恢复适配，覆盖待办写入后回滚、相同证明重试、提交响应丢失后新实例只读恢复等待状态、改密码拒绝、重复提交不更新版本及错误浏览器拒绝。用户表仍为最小隔离投影，不代表完整数据保护/HTTP/宿主环境验收。
- 前端流程测试 **13 项通过**，类型检查、定向 ESLint（0 warning/error）及生产构建通过；日志 `/tmp/public-reset-processing-{frontend,types,eslint,build}.log`。构建提示不视为运行环境验收。两仓库 diff 空白检查通过。
- 按用户要求，为 PublicAccountOperation 和 PublicPasswordResetRevocation 补充 ApiModel 与各 13 个字段的 ApiModelProperty；敏感比较盐和值 hidden=true，不加入示例或响应。
- 当前只能恢复“等待撤销”，真实版本感知撤销、完成查询、自动扫描、完整终态投影与保留清理尚未完成，不能标记 R3/R5/R6 全部通过。本任务专属三类隔离容器已停止并自动移除。未提交、推送、部署或执行目标环境迁移。

## Mapper 表达整理与租户隔离回归（2026-10-20）

- 撤销待办追加改用 MyBatis-Plus insert，初始状态及更新时间由 outbox 固定；按 tenant/flow 查询和操作记录最小完成投影改用 LambdaQueryWrapper。仍显式绑定完整联合键，不使用单主键 CRUD，不读取隐式请求租户。
- 双方言预留、事务行锁、锁内推进/完成，以及撤销认领/耗尽/成功/失败的原子 SQL 移入两份生产 Mapper XML；复用完整键与有效认领片段，保留原条件及数据库原子性，不引入 LockTemplate。沿用现有 mapper-locations 根目录，无配置扩散或表结构变更。
- 隔离数据库矩阵改为加载生产 XML；启用真实 MyBatis-Plus 租户拦截器并提供不匹配的隐式租户，验证 XML 与框架生成增查均遵循显式可信绑定。未知方言测试从旧注解解析时异常，改为生产 XML 下无预留 statement 且读取该 statement 必须失败；不提供默认方言 SQL。
- 最终合并检查 **143 项，0 failure/error/skip**，日志 `/tmp/public-mapper-refactor-verified.log`。包含 MySQL 8.4.11 / PostgreSQL 17.6 各 22 项操作矩阵、真实 Redis、条件改密及相关架构回归；覆盖并发、回滚、认领过期隔离、重复提交、响应丢失恢复与未知方言拒绝。首次合并的两项失败为旧注解加载时机断言，已按实际 XML 拒绝边界修订并完整重跑。
- diff 空白检查通过，本任务专属 MySQL/PostgreSQL/Redis 容器验证后停止并自动移除。生产挑战/渠道/撤销适配仍不可用，真实投递与撤销执行开关继续关闭。未提交、推送、部署或执行目标环境迁移。

## 方法 Javadoc 规范修正（2026-10-20）

- 依据 java-development-guide 第 4.2 节，排查公开账号相关 48 个生产 Java 文件中的 132 个 public/protected/接口方法及构造器。修正两个操作 Mapper，以及相关端口、仓储适配器、撤销执行器、状态存储、结果模型、配置装配和 HTTP 适配的同类问题，共修改 25 个 Java 文件。
- 补充有实际语义的参数及返回说明，标明时间单位、固定绑定、可空结果和条件更新的 0/1 含义；预留语句的影响行数不作为首次预留依据。实现覆盖方法使用标准 inheritDoc 继承已完整说明的接口契约。同步修正恢复接口支持已提交结果查询、改密提交只表示等待撤销等过时描述。
- 使用 JDK 8 Java/Javadoc 语法树复核，48 文件、132 个声明检查通过，缺失/空参数及返回说明为 0（允许标准继承注释），日志 `/tmp/public-javadoc-ast.log`。排除注释与空白后，本轮修改前后的 Java 内容一致，`NON_COMMENT_CHANGES=0`，日志 `/tmp/public-javadoc-diff-check.log`；diff 空白检查通过。
- 本轮仅修正注释，未改 Java 业务逻辑、Mapper XML、配置或表结构，未重复执行数据库运行测试。此前 143 项双库/Redis 合并通过记录仍是业务行为验证证据，不将本轮语法树检查称为编译或运行测试。未提交、推送、部署或操作远程环境。

## Redis 执行登记与实现命名（2026-10-20）

- 三个持久化适配实现统一为 `PublicAccountOperationJournalImpl`、`PublicPasswordResetCommitImpl`、`PublicPasswordResetRevocationOutboxImpl`，同步构造器、测试和文档引用，移除框架类名前缀。
- 单条撤销执行接入 Redis 单键 Lua 原子登记，包含处理中、重试冷却及五分钟终态抑制；重复触发在数据库前返回，不阻塞等待、不续租。只有原持有者可转换或释放登记，旧执行者不能覆盖后继登记及其 TTL。
- 默认关闭或真实适配不可用时不访问 Redis/数据库；Redis 故障或脚本返回未知值时拒绝执行，不绕过登记。Redis 登记不是浏览器完成凭据，丢失后仍由持久化待办及现有版本条件恢复，不新增 SQL、DDL 或数据库专有函数。
- 第一轮定向 58 项通过；补充未知脚本结果用例后，Java 8 离线 Maven 定向及架构回归 **153 项通过、0 失败、0 错误、0 跳过**。覆盖真实 MySQL 8.4.11、PostgreSQL 17.6 各 23 项操作矩阵、两库恢复渠道、真实 Redis 登记 6 项、既有 Redis 流程 12 项、执行器 4 项及相关入口/架构约束。两库各有真实 Redis 联合测试，确认终态重复触发不访问数据库，登记丢失后不重复撤销或增加尝试次数；其余持久化并发矩阵故意允许重复准入，验证数据库保护不依赖 Redis 完好。
- 新增/修改的登记与执行器 public 方法 JDK 8 AST 注释检查 `CHECKED=5 INVALID=0`，`git diff --check` 通过。日志：`/tmp/public-reset-registry-verified.log`、`/tmp/public-reset-registry-javadoc.log`。
- 该检查点尚未将编程式事务改为注解事务（后续完成情况见下节），尚无扫描/调度或真实版本感知撤销适配；真实投递保持关闭。以上是本机隔离验证，不构成 Redis Cluster、宿主整体 PostgreSQL 兼容或目标环境验收。没有提交、推送或部署。

## Spring 注解事务改造（2026-10-20）

- `PublicAccountOperationJournalImpl` 与 `PublicPasswordResetRevocationDispatcher` 移除 `TransactionTemplate` 和事务管理器直接依赖；编排入口继续拒绝已有事务。
- 新增 `PublicAccountOperationTransactions`，独立预留与业务提交分别使用 `@Transactional(REQUIRES_NEW)`、`READ_COMMITTED`、配置超时及异常回滚；业务回调与最小结果仍同事务提交。新增 `PublicPasswordResetRevocationTransactions`，分别以注解短事务处理认领、完成和失败，Redis 登记与外部撤销仍在事务之外执行，消除事务回调结果可空拆箱。
- 通过注入独立 Bean 调用事务代理，无同类自调用、自注入或自研事务管理器。超时直接引用集中配置 Bean；撤销策略范围校验统一在配置类复用。项目 AGENTS 和恢复契约已同步说明注解事务优先及事务边界。
- 双库矩阵改为最小 Spring 事务上下文，实际创建并断言生产事务组件代理，不在测试中重新定义事务属性。覆盖业务回滚保留独立预留、配置超时、同库改密及待办回滚、认领版本与尝试次数回滚、过期执行者隔离和事务外撤销；生产构造器装配检查覆盖策略表达式、命名时钟及代理注入。
- 首轮 62 项通过；相关入口、Redis、MySQL/PostgreSQL 与架构回归 **156 项通过、0 失败、0 错误、0 跳过**。双库操作矩阵各 24 项。日志 `/tmp/public-account-transaction-verified.log`；方法 Javadoc AST 检查 `CHECKED=13 INVALID=0`（`/tmp/public-account-transaction-javadoc.log`），`git diff --check` 通过。
- 测试配置进一步标记为 `@TestConfiguration`，避免普通组件扫描引入测试事务开关；调整后对生产装配与双库矩阵复验 **49 项通过、无跳过**，日志 `/tmp/public-account-transaction-isolated-config.log`。
- 本轮没有新增或修改 SQL、DDL、数据库状态或对外接口。扫描/调度与真实版本感知撤销适配尚未完成，真实投递保持关闭；未提交、推送、部署或操作远程业务库。

## 密码重置职责分层修复（2026-10-20）

- 原 `infrastructure/repository/PublicPasswordResetCommitImpl` 拆为 `application/service/PublicPasswordResetCommitService` 与 `application/port/PublicRecoveryPasswordWriter`、`infrastructure/repository/PublicRecoveryPasswordWriterImpl`。应用服务仅编排端口和最小结果，不引用基础设施 Entity；适配器只映射可信 User 快照并复用现有条件写入，以 `MANDATORY` 和可写事务守卫加入 journal 业务事务。
- 撤销执行器及单测迁入 `infrastructure/job`，认领、确认事务组件留在 `infrastructure/repository`，Redis 登记仍在 `infrastructure/cache`。同步所有源码引用、生产构造器装配及当前设计说明，没有修改公开接口、SQL、DDL、数据库状态或默认开关。
- 新增应用用例 4 项测试，覆盖固定参数/执行次序、条件拒绝后不追加待办、完成重试不重写、版本溢出先拒绝。双库矩阵通过实际 Spring 代理调用新的改密适配器，验证参与已有事务、整体回滚和结果恢复；新增缺少/只读事务拒绝用例。
- 增加架构守卫，固定应用用例不依赖基础设施，以及用例与执行器的包位置；没有放宽分层债务阈值。生产装配检查覆盖端口唯一实现、改密适配器代理和默认关闭无外部访问。
- Java 8 离线 Maven **163 项通过、0 失败、0 错误、0 跳过**，含真实 MySQL 8.4.11 与 PostgreSQL 17.6 各 25 项操作矩阵、真实 Redis、入口与架构回归。日志 `/tmp/public-layer-fix-verified.log`。新迁移/新增生产方法 Javadoc AST 检查 `CHECKED=7 INVALID=0`（`/tmp/public-layer-fix-javadoc.log`），`git diff --check` 通过。
- 实际投递继续关闭，尚未注册扫描调度或实现真实版本感知撤销适配。仅进行本机隔离验证，未提交、推送、部署或操作远程业务库。

## 撤销有界扫描与调度（2026-10-20）

- 新增 `infrastructure/job/PublicPasswordResetRevocationPoller`，复用宿主 SchedulingConfigurer，不新增全局 EnableScheduling。系统专用跨租户扫描仅返回可信 tenant/flow，完整键游标轮转，默认每批 20、最大 100；固定延迟默认 5000 毫秒，范围 1000–60000。配置集中绑定校验，更新 configuration.tsv，未提高架构债务阈值。
- 触发仅非阻塞投递至惰性单 worker，SynchronousQueue 零积压；关闭/适配不可用时不访问数据库或 Redis。外部撤销不占共享 scheduler；忙碌时丢弃唤醒，不 cancel/interrupt 宣称副作用停止。单项异常继续批次，固定日志无身份或异常正文。
- 生产 XML 新增公共 SQL 候选查询，涵盖到期 PENDING/RETRY、租约过期 PROCESSING，包括已耗尽项；FAILED/COMPLETED 排除。双库测试启用真实租户拦截并使用不匹配隐式租户，验证跨租户最小投影、limit、游标排序、未到期排除和耗尽项保留。无 DDL 或状态机扩张。
- 首轮 **92 项、0 失败、0 错误、6 跳过**（未提供 Redis 端口，日志 `/tmp/public-scan-verify.log`）；补齐专属 Redis 后完成合并回归 **161 项、0 失败、0 错误、0 跳过**（`/tmp/public-scan-final.log`），包含 MySQL 8.4.11/PostgreSQL 17.6 各 26 项操作矩阵、真实 Redis、编排与架构检查。两次独立结果不累计；本轮未包括所有 HTTP/浏览器/容量/Cluster 验收。
- JDK 8 AST 检查新增/受影响生产 public 方法 `CHECKED=16 INVALID=0`（`/tmp/public-scan-javadoc.log`）。扫描容量、最长轮转延迟、真实适配超时及 FAILED 告警/人工处置仍待完成；LIMIT 不等于数据库执行耗时证明。
- 用户已选择独立凭据世代号并联动框架，且要求旧 Access Token 经在线世代校验立即拒绝，联动完成前不启用。真实投递与撤销执行继续关闭，未提交、推送、部署或操作远程业务库。

## 独立凭据世代框架基础（2026-10-20）

- 用户确认采用独立凭据世代号，要求旧 JWT 经在线检查立即拒绝后才启用。新增 ADR-0017，明确事务提交的失效线性化点、原认证世代不可升级、无正向缓存/滞后副本、故障拒绝及实际资源服务器覆盖门禁。
- 联动 `spark-iam`（现有 master，起始 HEAD ba4aac57，未切分支/提交）增加 AuthenticatedIdentity 独立可空 Long 世代字段、权威查询 SPI 与严格在线比对；历史四参数构造器/缺字段 JSON 保持 null，不从自定义声明补值。JWT 同名扩展声明只来自可信独立字段，不能由请求覆盖。
- 接入可选严格校验到 SSO 创建/旋转/恢复、授权码消费前、刷新轮换前、用户令牌签发及内省；内省范围授权后只读一次世代，未知状态返回 inactive。实时身份资料刷新保留原认证时间/世代，并拒绝租户/主体变化；assurance 和授权交互身份复制保留字段。Client Credentials 保持机器身份语义。
- Boot2/Boot3 提供 Validator Bean 后将其装配到默认 SSO、内省和令牌路由；没有接入的历史宿主不自动启用。自定义替代 Bean、实际宿主依赖解析、权威数据库世代与改密同库推进、认证快照物化、UserInfo/管理 API、资源服务器在线检查和启用校验仍需完成，生产 Unavailable 撤销适配保持不变。
- Java 8 / Boot2 相关反应堆 **1977 项、0 失败、0 错误、0 跳过**（`/tmp/public-generation-boot2-final.log`）；Java 21 / Boot3 相关反应堆 **1982 项、0 失败、0 错误、0 跳过**（`/tmp/public-generation-boot3-final.log`），两次包含重叠用例，不累计。随后补充 SSO 旋转租户绑定，Java 8 单独复验共享核心/SSO/AS/Web Core **864 项、0 失败、0 错误、0 跳过**（`/tmp/public-generation-core-final.log`）。新增核心 SPI 方法 JDK 8 AST 检查 `CHECKED=4 INVALID=0`（`/tmp/public-generation-javadoc.log`）。
- 以上是框架内核与装配证据，不是宿主已启用、实际离线 JWT 已立即失效或 R3/R5/R6 通过。框架文档 `spark-iam/docs/25-credential-generation.md` 已说明迁移、消费者和剩余门禁。两仓库 diff 空白检查通过，未提交、推送、部署或操作远程数据库。

## 文档与图表

- 2026-10-19：新增 v2 操作记录建表脚本分别在隔离 MySQL 8.4.11、PostgreSQL 17.6 执行成功；读取数据库元数据确认两库均有表注释，13/13 个字段均有注释。两份脚本的中文说明逐项一致。此项仅证明新增表结构与注释，不代表操作记录运行时集成、并发及事务恢复已验收，也未执行目标环境迁移。表及全部字段注释要求已固化至项目 `AGENTS.md`。

- 详细设计 D4、计划 047 和 ADR-0014/0015/0016 已改为 opaque 凭证、既有验证码加密和带盐慢速请求比较，撤回新增四类 MAC 用途。
- 旧 MAC 向量保留为历史资料，脚本默认拒绝执行；只有显式 `--historical-only` 才校验旧提议，不纳入当前契约或验收。
- 五份 drawio 几何校验均 0 error、0 warning。受影响的图 01/05 已重新导出 SVG/PNG 并打开目检：未见压字、容器标题覆盖、连线穿字、边标签压标题，连接线互不交叉且绕开节点和其他连接线。其余三图沿用既有预览，几何未变。
- Markdown 相对链接、XML 与 diff 空白检查作为本阶段文档检查。

## 未完成与发布边界

- R1 尚缺完整 CREATED/DISPATCHING/CODE_SENT/PROCESSING/COMPLETED 动作状态；注册已接 PROCESSING 固定证明与数据库结果只读恢复，密码重置已接 PROCESSING 固定证明、同库提交和待处理只读恢复，尚缺撤销完成结果与完整终态投影。
- R2 基础入口与浏览器证明已接入；尚缺真实挑战供应商、完整投递成本预算和配置源绑定专项验证。供应商选择前真实投递保持关闭。
- R3 已实现固定内部主体、启动用户版本、渠道摘要与条件改密；已新增 MyBatis-Plus 同库唯一操作记录基础及锁内 executionVersion；仍缺恢复用途受控读取的实际适配、撤销完成查询与完整终态投影，以及实际撤销时效保证。
- R4 前端基础联动已实现，仍待完整 R3 恢复契约与端到端验收；R5 未执行真实 DB、完整 HTTP 安全链、Redis Cluster、浏览器端到端或容量验证；R6 环境配置、迁移、供应商操作与启用未执行。
- 需要目标部署 origin/代理、挑战与无障碍渠道、实际邮件配额、最小角色、纯用户名公网策略、存在性泄露范围和撤销窗口才能完成环境启用，不影响继续本地实现。
- 本阶段不具备发布条件。未提交、推送、发布、部署或执行远程数据库迁移。
## 宿主独立世代迁移与改密事务（2026-10-20）

- 新增 v2/0004 MySQL/PostgreSQL 增量；用户独立 BIGINT credential_generation 默认 1、正数约束；待办新增可空的独立世代列，不重新解释 credential_version，不回填历史任务或修改其历史状态。执行清单及 README 同步更新，v1 未改写。
- 条件改密同条 SQL 递增资料乐观锁和凭据世代；世代耗尽、条件不符均拒绝。writer 在同一可写事务持有行写锁读取本次更新结果，随后追加待办及最小结果。MyBatis-Plus 通用插入/更新不写独立世代，防止资料映射覆盖。测试明确使用行版本 3、世代 51，提交后分别为 4 和 52。
- 撤销端口只接收 long 独立世代；空/无效世代绝不调用外部适配器，认领有效时持久化 FAILED/MISSING_GENERATION。生产适配器仍不可用，入口与真实投递/执行不启用；完成查询尚未实现，后续须拒绝历史空世代完成记录。
- 初始实际迁移验证 **16 项、0 失败、0 错误、0 跳过**（`/tmp/public-generation-host-schema.log`）；最终含真实 Redis、双库、编排和架构回归 **166 项、0 失败、0 错误、0 跳过**（`/tmp/public-generation-host-final.log`）。MySQL 8.4.11/PostgreSQL 17.6 各 27 项操作矩阵及各 6 项恢复矩阵；覆盖实际 DDL、默认值与注释、非法值约束、BIGINT 溢出/耗尽、版本和世代分离、并发只增一次、事务回滚、完成重试不重复改密、历史待办拒绝。独立结果不累计。
- JDK 8 AST public 方法注释检查 **CHECKED=16 INVALID=0**（`/tmp/public-generation-host-javadoc.log`），`git diff --check` 通过。本任务专用 MySQL/PostgreSQL/Redis 容器验证后移除，未操作远程数据库。
- 下一检查点仍为宿主原始密码验证读取的世代快照、所有身份复制路径、权威在线读取及 UserInfo/admin/实际资源服务器接入；宿主解析依赖尚未升级到框架本地新代码。此处不证明旧 JWT 已立即拒绝，不等于 R3/R5/R6 完成或目标环境验收。未提交、推送、发布或部署。

## 原认证快照、在线校验与宿主消费入口（2026-10-20）

- 用户确认本次实际资源服务器覆盖范围仅为 `spark-iam-server`。宿主原始密码验证从同一 `User` 读取密码哈希和独立世代，受保护资料投影晚于重置提交时不能把旧证明升级为新世代；CA assurance 复制和 `AuthenticatedIdentitySnapshotMapper` 保留 typed 世代，旧快照缺失世代保持 NULL，不从自定义属性或资料行版本推导。
- 管理面新增稳定 `CredentialGenerationQuery` 与显式租户/主体、停用/删除排除的专用 Mapper 投影。查询关闭 MyBatis 二级缓存并刷新一级缓存，Spring `NOT_SUPPORTED` 挂起外层事务，隔离双库验证外层 REPEATABLE READ 仍见 51 时能在重置提交后在线读到 52。数据源主库可见性、连接/语句超时和目标部署拓扑仍需运行时验收。
- 框架 `UserInfoService` 在资料转换前执行可选在线校验，Boot2/Boot3 默认装配注入 Validator；宿主 `/admin/**` Bearer 在绑定管理上下文前执行同一校验。宿主 `spark.iam.public-account.credential-generation.enabled` 默认关闭，显式开启才注册严格 Validator，缺少权威 Lookup 或配置非法均启动失败。测试覆盖同一条仍 active 的 Access Token 在世代递增后 403、旧/缺失/未来世代拒绝、存储异常传播且不绑定上下文。
- 源码联动验证 **213 项、0 失败、0 错误、0 跳过**（`/tmp/public-generation-online-verified.log`），其中宿主 165 项、框架 48 项，包含 Boot2 自动装配、双库操作矩阵、CA、快照、架构与迁移清单。随后真实重置提交专项 **113 项、0 失败、0 错误、0 跳过**（`/tmp/public-generation-immediate-final.log`）：提交前世代 51 在线通过，提交后同一身份立即失败；MySQL/PostgreSQL 各 28 项操作矩阵。Boot3 专项 **34 项、0 失败、0 错误、0 跳过**（`/tmp/public-generation-userinfo-boot3-final.log`）。重叠用例不累计作为总覆盖结论。
- 宿主新增默认不激活的 `local-framework-source` Maven profile；`scripts/security/verify-credential-generation-source.sh` 通过该 profile 同时解析两个仓库源码，不安装、发布框架，不改变默认依赖解析。单独旧缓存构建不能替代该源码联动验证，profile 编译已通过（`/tmp/public-generation-profile-verify.log`）。新增宿主配置类进入 configuration 基线，未放宽架构阈值。JDK 8 AST 针对新增宿主生产方法检查 `CHECKED=35 INVALID=0`；框架自动配置类存在既有 Javadoc 债务，本次只补齐触及的 UserInfo 和装配方法说明。
- 本检查点仍未修改目标配置、执行 0004 迁移或启用真实投递/撤销。公开恢复响应仍为 `PASSWORD_RESET_PENDING / WAIT_FOR_REVOCATION`，不能报告全量撤销完成；替代 SSO、令牌服务、UserInfo Bean、资源入口及部署拓扑须逐一确认。未提交、推送、部署或操作远程数据库。

## 在线世代撤销完成与公开终态（2026-10-20）

- 新增 `@Primary` 的在线世代撤销适配：只有严格 Validator Bean 已装配时 `available()` 才为 true。执行时在线读取权威世代，确认其已达到原待办固定目标；存储故障、主体缺失或世代未达到目标均异常重试，不删除下游状态或宣称完成。默认仍为不可用，`spark.iam.public-account.revocation.enabled` 也需单独显式开启。
- 撤销待办新增最小状态投影；浏览器恢复仅在操作结果已提交且待办为 PENDING/RETRY/PROCESSING 时返回 `PASSWORD_RESET_PENDING / WAIT_FOR_REVOCATION`，仅在 COMPLETED 时返回 `PASSWORD_RESET_COMPLETED / LOGIN`。FAILED、历史空世代或记录缺失统一 503，不暴露内部分类；完成响应不发放新的写入许可，LOGIN 仅表示可重新认证。
- 真实双库专项 **81 项、0 失败、0 错误、0 跳过**（`/tmp/public-generation-completion-final.log`）。矩阵覆盖重置提交前世代 51 在线通过、提交后旧身份立即拒绝；在线适配确认世代 52 后待办转 COMPLETED；恢复入口 PENDING、COMPLETED、FAILED 与存储故障语义；MySQL/PostgreSQL 各 28 项操作矩阵。未执行目标迁移或修改运行时开关。控制器、架构与生产装配专项 **57 项、0 失败、0 错误、0 跳过**（`/tmp/public-generation-completion-contracts.log`），未放宽债务阈值。新增终态生产方法 JDK 8 AST 检查 `CHECKED=13 INVALID=0`（`/tmp/public-generation-final-javadoc.log`）。

## 前端最终状态联动（2026-10-20）

- `spark-user-web` 的匿名流程容器接受服务端固定的 `PASSWORD_RESET_COMPLETED / LOGIN` 终态；完成后继续阻止发码和重复提交，不恢复写入票据，也不推断结果。等待页从“等待安全处理”切换为完成提示，用户需使用新密码重新登录。
- `public-account-flow.spec.ts` **13 项通过、0 失败**（`/tmp/public-generation-frontend-flow-final.log`），覆盖 pending 到 completed 的只读恢复、完成后仍不调用 complete 写入口、异常结果不能降级为可写动作。`pnpm type-check` 通过（`/tmp/public-generation-frontend-typecheck-final.log`）。
- 本轮未执行浏览器端到端、真实域名/Cookie/代理或目标环境验收；公开投递与执行开关仍保持关闭。

## 本地现场复验与管理面 MVC 守卫（2026-10-20）

- 在 `feat/public-registration-security@7940abd` 的大未提交工作区上继续验证；开始时 133 个变更/未跟踪项保留，未 reset/clean/stash。local Profile 经本机 Nacos `127.0.0.1:8848` 的 `spark-iam-server.yaml` 解析为 MySQL `127.0.0.1:3306/apollo_dev_iam`；共享 Redis 为 `127.0.0.1:6379` database `4`。三个 local 配置 dataId 均无 `public-account` 键，凭据未回显。
- 该本地库此前未建 `sys_public_account_operation` / `sys_public_password_reset_revocation`，也无 generation 列。已按顺序执行 MySQL `v2/0001–0004`。执行后确认：操作表 InnoDB 且 13/13 列有中文注释；撤销表 InnoDB 且 14/14 列有中文注释；用户列为 `BIGINT NOT NULL DEFAULT 1` 并约束 `> 0`；待办列为 `BIGINT NULL DEFAULT NULL` 并约束 `IS NULL OR > 0`；2 个用户世代均为 1，撤销待办为 0 行，历史空世代未被回填。非法世代 `0` 被 MySQL check 拒绝，探针未保留数据。
- 复用现有隔离双库矩阵：MySQL/PostgreSQL 共 **70 项、0 失败、0 错误、0 跳过**（`/tmp/spark-public-local-current-matrix.log`），覆盖 0001–0004 语义、版本 3→4、世代 51→52、旧身份立即拒绝、`PENDING → COMPLETED`、失败关闭与事务回滚。在线世代/JWT 消费专项框架与宿主共 **48 项、0 失败、0 错误、0 跳过**（`/tmp/spark-public-local-current-online.log`），覆盖默认不装配、显式开启必须有权威 Lookup、权威读取不缓存/不降级和 Token/UserInfo/Introspection/SSO 消费。
- JDK 8 `local-framework-source` 源码联动 package 成功（58.428 秒）；未安装或发布框架 SNAPSHOT。local 进程固定 `APOLLO_SECURITY_KEY_DIR=/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark-iam-server/security`。默认 local 启动约 55 秒，Tomcat 8701 可用并完成本机 Nacos 注册/停止反注册；`/master/registration/policy` HTTP 200 且 `deliveryAvailable=false`。另用命令行临时覆盖 `spark.iam.public-account.credential-generation.enabled=true`、`spark.iam.public-account.revocation.enabled=false` 验证 local 启动，不修改 Nacos 或文件配置。
- 管理面新增 MVC handler 链路回归：同一 active bearer 在权威世代 51 时进入 controller 并返回 200；权威读取变为 52 后，同一 token 立即返回 403，controller 仍只执行一次，OAuth 上下文未绑定。`IamAdminBearerInterceptorTest` 当前 **34 项、0 失败、0 错误、0 跳过**（`/tmp/spark-iam-admin-generation-http.log`）。该测试覆盖 MVC handler/interceptor 顺序，尚不替代真实端口、代理、完整 OAuth 签发或浏览器端到端。
- 本节仅代表本地库、local 进程和本地测试；不是目标环境迁移、启动、配置或安全验收。真实投递、真实撤销执行、公开浏览器端到端、真实端口 JWT 请求复核、容量和下游资源服务器接入仍未验收。

## 真实端口 JWT 世代拒绝探针（2026-10-20）

- 在前节同一 `7940abd` 本地工作区继续，仅新增临时探针并探针后删除。临时探针首次误用框架默认 Redis key prefix，导致真实应用读取不到授权；已确认 local 配置的 `spark-iam.redis.key-prefix` 后改用应用同前缀，并先清理默认前缀探针数据。涉及 `local-framework-source` 的编译与 seed/cleanup 探针均成功；未安装或发布框架 SNAPSHOT。
- 用命令行临时开启 `spark.iam.public-account.credential-generation.enabled=true`、关闭 `spark.iam.public-account.revocation.enabled=false` 启动 local 进程，真实 Tomcat `127.0.0.1:8701` 接受 `/admin/personal/info` 请求。选择一个本地启用用户生成一次性 Redis 授权；世代原始值 1 时首次真实 Bearer 请求返回 HTTP 200。
- 通过本地 MySQL 将该用户权威世代从 1 临时更新为 2，更新行数为 1；同一 bearer 在真实端口立即返回 HTTP 403。随后无条件恢复权威世代为 1，恢复校验为 true，同一 bearer 再次返回 HTTP 200。验证证据不含数据库/Redis 凭据或 bearer token；但一次诊断开启 DEBUG 时终端回显了本地探针内部主体与显示名，应用日志缓冲已清空。未删除用户或业务数据。
- 正确前缀 seed 与 cleanup 临时测试各 **1 项、0 失败、0 错误、0 跳过**（`/tmp/spark-public-realport-http.log`）。探针完成后删除一次性 Redis 授权、token 文件、临时 Nacos/Sentinel/user-home 日志和临时 Java 文件；local 进程已停止，`git status --porcelain | wc -l` 回到 133，`git diff --check` 通过。
- 本节仍是本地现场证据：只复核真实端口上的 MVC 前置 JWT/世代拒绝与恢复，不表示完整 OAuth 签发、浏览器密码重置、真实撤销执行、代理链路或目标环境验收。

## 身份物化覆盖与清单守卫（2026-10-20）

- 源码复核确认 `spark-iam-server` 生产源码只有两个 `AuthenticatedIdentity` 直接物化点：共享快照 `AuthenticatedIdentitySnapshotMapper` 和 CA assurance 复制 `ExtensionAuthorizationCaGrantHandler`。新增源码清单守卫冻结这两个 FQCN；新增第三个直接物化点或移动现有落点会失败，须重新安全评审。
- 行为补测覆盖：`ApolloUserDetailsService.loadBySubject` 保留原认证世代；社交登录票据兑换后重新加载的快照保留世代；旧快照缺失世代保持 NULL，`credential_generation` 自定义属性不会被提升；`OnlineCredentialGenerationValidator` 对映射出的当前/旧/未来/未知世代分别接受、拒绝、拒绝、拒绝。
- JDK 8、`local-framework-source`、离线定向回归 **73 项、0 失败、0 错误、0 跳过**，Maven reactor `BUILD SUCCESS`；其中物化清单 1 项、Mapper 9 项、用户详情 5 项、社交票据 10 项、管理 Bearer 34 项，另含 CA、凭据验证、Lookup 和装配回归。
- 本轮只新增 1 个未跟踪测试并修改 3 个既有测试文件；既有脏工作区保留，未 reset/stash/clean/commit/push。当前 `git status --porcelain | wc -l` 为 136。真实投递与撤销仍默认关闭；此处与真实端口 MVC 探针共同完成宿主身份物化 P0 的本地覆盖证据，但仍不替代完整密码重置 E2E、Redis/代理故障演练、容量验证或目标环境验收。


## P1 显式门控的本地密码重置 HTTP E2E（2026-10-20）

- 在 `feat/public-registration-security`、HEAD `7940abd` 的共享工作区继续，起始状态为 137 项；本检查点修改未跟踪的 `PublicPasswordResetLocalE2ETest` 与本记录、计划，不代表已提交。P0 身份物化证据沿用上一节，不据此标记 R3/R5/R6 整体完成。
- 测试仅在 `SPARK_PUBLIC_RESET_E2E=true` 时执行，默认跳过；JDK 8、`local-framework-source`、离线 Maven reactor。写入 fixture 前断言实际 JDBC metadata 指向本机 MySQL `apollo_dev_iam`，有效配置为本机 Redis 6379/db4、Nacos 8848。随机 Tomcat 端口接受真实 `/master/registration/password-reset/{start,verification-code,complete,recover}` 请求，包含 Origin、Fetch Metadata、独立 Cookie、CSRF 与动作票据。
- 测试临时开启 master 重置策略三字段，完整捕获原值后才允许恢复；测试结束恢复原值并 evict 投影。临时用户、客户端策略及本次 flow 的数据库操作/撤销记录按精确键删除；Redis 流程/执行登记和预算由既有 TTL 到期，不全库清理。测试会短暂影响本机 master 重置策略，不应与其他依赖该策略的本地测试并行运行。
- 生产实现覆盖：凭据验证 `AdministrationCredentialVerificationAuthenticator`、`ApplicationCredentialAttemptProtector`、真实 Redis 流程与浏览器证明、MySQL 同库改密/世代/撤销待办、生产 `PublicPasswordResetRevocationDispatcher` 与在线世代撤销适配、严格 `CredentialGenerationValidator`。挑战验证、限定合成测试主体的恢复渠道读取、邮件捕获使用显式导入的 `@TestConfiguration` adapter；不会调用真实挑战或邮件供应商。生产 `UnavailablePublicAccountRecoveryContact` 仍拒绝读取，不能将此 E2E 宣称为生产恢复渠道已完成。
- 断言：旧密码认证携带世代 1；start 返回流程及浏览器证明；发码按既有契约返回 HTTP 202 并捕获邮件码；complete 返回 `PASSWORD_RESET_PENDING/WAIT_FOR_REVOCATION`，待办为 PENDING；dispatcher 完成并持久化 COMPLETED，重复 dispatch 不认领、不增加尝试数；recover 及重复 recover 返回 `PASSWORD_RESET_COMPLETED/LOGIN`，世代保持 2；旧密码失败、新密码成功，严格校验器接受 2、拒绝旧身份 1。
- 失败定位：交接时缺失 resetId 的包装响应来自 Sentinel 日志目录无权限引发的 `ExceptionInInitializerError -> NullPointerException`，发生在 MVC interceptor，不是成功 result 丢失。仅将测试 Sentinel/Nacos 日志目录指向临时目录。随后修正测试对发码 HTTP 200 的错误预期，显式导入测试 adapter；未修改生产安全判断或全局异常契约。最终成功报告仍有 Nacos snapshot 权限诊断，但已无 Sentinel 初始化失败，HTTP 全链路断言均执行通过；因此本次 snapshot 写入诊断未阻止所测链路，不扩展为所有 Nacos 故障均可忽略的结论。
- 首次完整链路验证 **1 项、0 失败、0 错误、0 跳过，BUILD SUCCESS**；补充清理、重复撤销和只读恢复断言后的最终定向回归 **9 项、0 失败、0 错误、0 跳过，BUILD SUCCESS**（E2E 1、dispatcher 5、严格装配 2、权威 Lookup 1）。日志保存在 `/tmp/spark-public-reset-e2e-final.log`，只从日志提取测试汇总与异常类别，原始日志可能含框架敏感配置，禁止直接分享全文。
- 剩余门槛：生产受控恢复渠道适配、真实挑战/投递供应商及其超时/故障、真实浏览器 HTTPS Cookie/CSP/代理场景、Redis/数据库/世代读取超时与并发故障矩阵、容量预算、目标环境配置/迁移/灰度验收。真实投递与撤销默认关闭，仅测试进程开启撤销；未改 Nacos、未部署、未提交或推送。本地 HTTP E2E 不是目标环境验收。

最终校验：`git diff --check` 通过，未跟踪 Java 测试另作空白校验通过，两份更新文档的本地链接目标均存在；历史 MAC 向量脚本明确不参与当前验收，不计入安全验证通过项。共享工作区仍为 137 项，未提交、推送或清理既有改动。


## R5 本地真实 HTTP 负向边界检查点（2026-10-20）

在 P1 基础上扩展同一显式门控 E2E 类，新增一个组合负向用例。仍使用合成账号与测试挑战/恢复渠道/邮件 adapter，生产保护链、Redis 和 MySQL 均为真实实现，不启用真实供应商或生产开关。

| 输入类别 | 真实 HTTP 结果 | 额外副作用断言 |
| --- | --- | --- |
| 未登记 Origin、缺失 Origin、cross-site Fetch Metadata | 分别 403 | 随后全部拒绝场景累计邮件调用为 0 |
| 错误 CSRF、重复 CSRF、缺失整组浏览器证明 | 分别 403 | 无邮件投递；原有效动作仍可使用 |
| 第二流程的有效 Cookie/CSRF 搭配第一流程的票据 | 403 | 两个真实流程间禁止移用票据 |
| 原流程正确证明和挑战 | 202 | 恰好一次邮件调用，用于证明前述拒绝未错误推进动作 |
| 重放上述已消费票据 | 403 | 邮件调用仍为 1，不再次投递 |
| 第二流程正确浏览器证明但挑战错误 | 202 模糊响应 | 邮件调用仍为 1，不能把 202 当作投递成功 |

所有发码及拒绝请求完成后，用户世代仍为 1，旧密码可认证、新密码不可认证；两个流程的操作记录和撤销待办数量分别为 0。测试清理改为跟踪本用例创建的全部 flow，仍按精确租户/用途/流程键清理，不扫描或清空共享 Redis。

JDK 8、离线 `local-framework-source`，显式开启 E2E 后 **2 项、0 失败、0 错误、0 跳过，BUILD SUCCESS**；包括原完整密码重置正向用例。日志 `/tmp/spark-public-reset-e2e-negative.log`。该记录验证真实服务端 HTTP 边界，仍不覆盖浏览器执行语义、TLS、代理、供应商或目标环境验收。R5 并发、超时、容量和隔离故障矩阵尚未完成，生产受控恢复渠道保持默认不可用。


默认门控及相关回归：移除 `SPARK_PUBLIC_RESET_E2E` 后，两项 E2E 均按预期跳过；HTTP filter 6 项、浏览器证明适配 5 项、注册/重置入口 25 项，共 **36 项执行通过、2 项预期跳过、0 失败、0 错误，BUILD SUCCESS**。日志 `/tmp/spark-public-reset-http-regression.log`。`git diff --check`、未跟踪测试空白检查、两份更新文档的本地链接目标检查通过。分支/HEAD 仍为 `feat/public-registration-security / 7940abd`，工作区仍 137 项；本轮仅扩展该测试和两份记录，未提交、推送、stash/reset/clean、部署或修改 Nacos。


## UserMapper 通用 SQL 收敛检查点（2026-10-20，锁定读取已由后续乐观锁检查点替代）

- 移除改密 UPDATE 的 MySQL `CAST(... AS BINARY)` 和 PostgreSQL `convert_to(..., 'UTF8')` 两套分支，合并为一条通用语句。新增通用锁行读取，禁用缓存复用；UserRepositoryImpl 必须参与已有可写事务，锁内使用 Java `String.equals` 严格比较持久化邮箱快照，并核对启动 version、已验证状态，再条件更新密码/资料版本/凭据世代。锁保持至包含改密、操作记录和撤销待办的外层事务结束。
- 既有 Redis Lua 继续提供浏览器动作原子消费，执行登记继续协调撤销/重试；本轮不新增 Redis 锁。数据库行锁覆盖 Java 比较与写入窗口，也覆盖不使用同一 Redis 锁或不递增 version 的渠道写路径；不依赖 Redis 租约永不失效，不声明 Redis/数据库跨存储原子性。
- 第一轮失败暴露测试迁移问题：通用 MyBatis annotation 的 databaseId 为默认空字符串而非 null，恢复 fixture 缺少仓储要求的 emailVerified 快照，原手动 SqlSession rollback 不适用于新 SpringManagedTransactionFactory 装配。已改为真实 Spring TransactionTemplate 驱动仓储提交/回滚并补齐可信快照；未通过删除生产检查解决失败。
- 真实隔离 MySQL 8.4.11（loopback 23316）、PostgreSQL 17.6（loopback 25442）、Redis 8.6.1（loopback 26391），只使用临时容器和 `public_account_test`，不操作既有业务数据库结构。两库各执行恢复矩阵 9 项、操作/撤销矩阵 28 项；额外真实本地 HTTP E2E 2 项、事务装配 1 项、架构约束 2 项，总计 **79 项、0 失败、0 错误、0 跳过，BUILD SUCCESS**。JDK 8、离线 `local-framework-source`，日志 `/tmp/spark-public-reset-common-sql-final.log`。HTTP E2E 继续使用先前已授权的本机服务和精确清理 fixture，不外发邮件。
- 新增验证包括：Java 严格拒绝邮箱大小写/尾随空格差异；16 并发相同版本只有一次成功；缺少可写事务拒绝；事务回滚恢复密码与计数器；未经过 Redis 且不递增 version 的并行邮箱写入必须等待用户行锁释放，提交后旧渠道快照不能再次改密。完整 HTTP 正负链路保持通过。
- 无新增数据库列、DDL、密钥用途、生产开关或 Redis 配置。其余操作记录/撤销待办的必要方言隔离保持；通用改密语句能注册额外 databaseId 不代表支持额外数据库。生产恢复渠道、供应商、HTTPS/代理及完整故障/容量门禁仍未完成，不标记 R3/R5/R6 整体通过。

本轮临时三容器已停止并自动移除；`git diff --check`、8 个触及文件的空白和文档链接目标检查通过。分支/HEAD 为 `feat/public-registration-security / 7940abd`，状态仍为 137 项，保留共享改动；未提交、推送、stash/reset/clean、部署或修改 Nacos。


## 六处显式锁定读取改为乐观 CAS（2026-10-20）

本检查点替代前节的 SELECT FOR UPDATE 设计及“不递增 version 也受锁保护”的假设，前节测试只保留为历史记录。当前支持的渠道/资料/凭据写路径必须遵守版本递增契约。

- 用户快照普通读取，Java 严格比较后使用原 version 改密；密码、资料版本、凭据世代、操作结果和撤销待办仍在同事务。忘记密码、管理重置、自助改密均补齐可信版本传递。已有全局 @Version 插件保留，自定义 SQL 显式 CAS。
- 公开操作以 execution_version/status CAS 成功为执行业务的前提，竞争失败只读恢复同绑定已完成结果或拒绝；advance 与 mutation/finish 不拆事务。未提交的 CAS 仍持有自然写锁，竞争请求继承事务超时，不接管或写业务；测试 owner 回滚后原请求可重试完成。
- OSS 配置/目标版本 claim 返回原快照，预留下一版本到事务结束；保存复用该版本，删除和关系变更使用同一事务。任务候选去锁，配置 CAS 后重新检查其他有效 RUNNING 任务，start/reject 增加 fencing、状态及租约条件。外部操作在事务外，完成回调保留 owner/fencing/租约保护。
- 上传目录新增 upload_init_version。v2/0005 双库迁移和 manifest 已补齐，仅执行于隔离库；首次会话不存在仍先 CAS，创建与版本共同提交/回滚。保留租户级粒度，未引入更细粒度意图唯一键。目标环境未迁移，全部实例须统一升级协调协议。
- JDK 8、离线 local-framework-source，隔离 MySQL 8.4.11（23316）、PostgreSQL 17.6（25442）、Redis 8.6.1（26391）。主回归 **189 项，0 失败、0 错误、0 跳过，BUILD SUCCESS**；日志 `/tmp/optimistic-final-verified.log`。其中公开操作/撤销两库各28项、改密两库各9项、OSS双库专项10项、本地HTTP正负链路2项，另含管理/上传/发布/租户装配及迁移清单回归。
- OSS专项验证配置 claim/save/delete 的单次版本与回滚、目标并发竞争唯一赢家及保存回滚、同配置不同 task 竞争、租约/fencing 迟到、首次上传意图占位竞争及共同回滚，执行真实0005并检查字段 BIGINT、非空、默认0、中文注释。它是生产 Mapper 与最小关系投影的并发测试，不代表完整OSS远端供应商链路或全库迁移验收。
- 第一轮两项失败来自旧测试仅普通 SELECT 却期待持锁超时，已改成真实未提交版本 CAS 竞争，并在双库重跑通过；未削弱超时/无业务写入断言。HTTP E2E 仍只用已授权本机服务、合成恢复渠道和精确 fixture 清理，不外发邮件。Nacos本地快照目录写权限日志不影响两项成功结果。

公开账号生产恢复渠道、供应商、HTTPS/代理和完整故障/容量门禁仍未全部完成。没有目标结构变更、部署、提交、推送或Nacos修改；保留共享工作区，不标记 R3/R5/R6 整体通过。

追加原版本传递断言：自助改密检查可信 version=7；管理重置及忘记密码检查原版本和仓储返回冲突不被转成成功。两服务共 **11 项、0 失败、0 错误、0 跳过，BUILD SUCCESS**（包含与主回归重复的原用例），日志 `/tmp/optimistic-version-propagation.log`。本轮三个临时容器已停止并移除；生产 Java/XML 显式 FOR UPDATE 检索为0，git diff --check 与本轮文档链接检查通过。


## 使用框架全局逻辑删除配置（2026-10-20）

按用户指定的 bootstrap-mybatis.yaml 保留 logic-delete-value=1 / logic-not-delete-value=0。恢复主体、在线凭据世代、用户名认证查找和恢复改密移至 ExplicitTenantUserMapper，使用原生 BaseMapper/Wrapper；不在业务 SQL 中重复添加逻辑删除条件。版本 CAS、已验证/启用状态及凭据世代范围保持，密码/版本/世代同条更新，操作结果与待办仍同事务。

专用同表映射 ExplicitTenantUser 继承 User 字段和 @TableLogic，独立注册 Mapper，避免显式租户入口影响普通 User 的框架租户边界。每个专用查询和更新保留可信 tenant 条件。新增注册先后顺序测试；原生 selectList 的一级缓存由专用 InnerInterceptor 清理，保留在线校验及恢复快照的即时可见性，不改普通查询缓存。


## 本地 OAuth / 注册页联动验证（2026-10-21）

本检查点只覆盖本机 local 运行与页面回归；不扩展实现范围，不代表生产、HTTPS/反向代理、多实例或目标环境验收。本轮没有修改 Nacos、没有提交、推送、发布或操作开发/生产环境；也不回显密码、token、Cookie 或密钥。

- 环境与启动：`authorization-server` 使用 Zulu JDK 8、`local` profile、本机 Nacos namespace `998b79c4-8597-47ac-851b-b459f2428ad6` / `DEFAULT_GROUP`，启动目录显式注入 `APOLLO_SECURITY_KEY_DIR=/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark-iam-server/security`。进程于 09:05:57 在 8701 就绪；DB、Redis、Nacos discovery/config 健康。
- 配置加载证据：`/master/registration/policy` 返回 HTTP 200 且 `deliveryAvailable=false`；`POST /master/registration/start` 携带 `Origin: http://localhost:3000` 时通过公开 HTTP 过滤器进入业务校验并返回 HTTP 400，改用 `http://localhost:5174` 时在过滤器边界返回 HTTP 403。该差异证明本机配置中的 `spark.iam.public-account.http.allowed-origins` 已被当前进程实际加载并参与精确 Origin 判定。
- 后端定向回归：`PublicAccountBrowserAccessTest`、`PublicAccountHttpFilterTest`、`PublicRegistrationControllerTest`、`PublicRegistrationControllerLayeringTest` 共 42 项，0 失败、0 错误、0 跳过。SparkIAM framework 的页面解析/Flow redirect 新增回归共 5 项通过，修复后的 `iam-web-core` SNAPSHOT 已安装到本机 Maven 仓库供宿主启动使用。
- 前端回归：`oauth-interaction.spec.ts` 20 项通过；`vue-tsc` 通过；生产构建成功并重建本机 Nginx 绑定的 `spark-user-web/dist`。本机 3000 Nginx 继续通过 `/api` 代理到 8701。
- 浏览器页面回归：`http://localhost:3000/tenant/master/auth/register` 正常渲染注册策略、密码满足状态与条款控件；在两次密码不一致时展示“两次输入的密码不一致”，未产生后端注册写入。以 `master` 客户端和 S256 PKCE 发起本机 `/api/oauth/authorize` 后，受控 303 进入 `/tenant/master/auth/login`，登录页账号/密码输入与注册入口均可见。
- 运行限制：本机 OSS 运行快照仍为 `effectiveVersion=0`，`/actuator/health` 因此整体为 `OUT_OF_SERVICE` / HTTP 503；该问题早于本轮公开注册链路，未通过放宽健康语义或修改共享配置掩盖。真实验证码投递仍关闭。完整 HTTPS/代理 Origin、多标签页、多实例 Redis、恢复渠道和目标环境验收仍未完成。
- 工作区边界记录：验证期间 09:07:11，`spark-iam` 的授权页面边界修复和测试由本会话之外的本地操作提交为 `16f0e70f3e78`；本轮未执行任何 Git 提交命令，也未回滚或改写该提交。`spark-iam-server` 的 PhoneNumberUtil 迁移暂存/工作区状态与 `spark-user-web` 的公开注册/OAuth 页面未提交改动均按原样保留。


## 公开注册 → 登录 → OAuth 完整链路（2026-10-21）

本检查点补齐了真实浏览器创建账号、密码登录、OAuth 授权同意、BFF 回调与会话建立的完整链路证据。全程在本机 Chrome 内完成，不涉及开发/生产环境；测试账号已物理删除，不回显密码、token、Cookie 或密钥。

- 注册：在 `http://localhost:3000/tenant/master/auth/register` 创建唯一测试账号，策略为密码注册（`deliveryAvailable=false`），提交后页面展示 `REGISTRATION COMPLETE`、`正常` 状态和返回登录入口。服务端 `UserMapper.insert` 确认写入 `sys_users`（status=1），`sys_public_account_operation` 写入对应操作记录。
- OAuth 入口：以 `master` 客户端 + S256 PKCE 发起 `/api/oauth/authorize`，服务端 303 进入 `/tenant/master/auth/login` 并携带 `interaction_id`。
- 登录：登录页提交新账号密码后，服务端日志记录 `authentication.complete` `PASSWORD` 方法并匹配新用户 ID；前端正确跳转到 `/tenant/master/auth/consent`。
- Consent：授权确认页展示 `Authing cloud server` 及 `OIDC 基础`、`用户资料`、`邮箱`、`电话` 四个 scope；点击「同意并授权」后 BFF callback 完成授权码交换并创建会话，浏览器到达前端页面。首次落点为 `/403`，原因是新用户无角色/菜单权限，属前端 RBAC 预期行为而非 OAuth 失败。
- 会话验证：导航到根路径 `/` 后页面标题为 `首页 - Authora`，页面问候语显示测试账号用户名，仪表板正常渲染，确认 BFF 会话有效且登录状态持久。
- Fail-closed 回归：原始 interaction 被消费后重新导航到登录页，页面显示「登录请求已失效」，验证了单次交互消费和拒绝重放的 fail-closed 行为。
- 清理：物理删除测试账号及其关联的 `sys_users`、`sys_user_role_relation`、`sys_user_consent`、`sys_public_account_operation` 记录，删除后复查均为 0。测试账号 ID 为 `2112715606452256768`，用户名前缀 `browser_full_20261021_`。
- 剩余限制：不覆盖多实例 Redis、目标环境 HTTPS/代理、真实投递渠道或生产 RBAC 初始化流程；新用户首次登录的默认首页路由可能需要根据角色菜单策略调整。

隔离双库的删除列改为数值 SMALLINT，以真实对应框架生成的 is_delete=0；其他验证/启用状态仍为 BOOLEAN。此前 PostgreSQL BOOLEAN 删除列的手写 FALSE 证据已不适用于此框架配置；目标 PostgreSQL 表类型、完整宿主结构及驱动仍须独立核对，不操作业务库结构。原有租户分组统计 XML 和包含已删除账号的用户名唯一性计数不在本轮查询改造范围。

## Mapper 边界、用户 SQL 审计与注销上传互斥（2026-10-20）

新增联合主键 Mapper 守卫后，公开操作和撤销 Mapper 仍不得继承 `BaseMapper`。租户注销在 OSS 收敛前先调用上传目录 CAS，目录缺失立即失败；上传并发占用同一版本时注销零行失败并整体回滚，反之注销先取得版本后上传也必须重试整个初始化事务。

JDK 8、离线 `local-framework-source` 定向回归 **11 项、0 失败、0 错误、0 跳过，BUILD SUCCESS**（公开持久化架构 3、租户 OSS 注销 4、v2 迁移清单契约 4），日志 `/tmp/sparkiam-boundary-deletion-test.log`。本轮未创建数据库或 Redis 容器；之前通过的双库 CAS 证据仍按各自环境边界记录。

验证覆盖已删除用户的三个查询均为空、相同原版本直接改密受框架过滤为0，密码/版本/凭据世代不变；并继续运行两库并发、回滚、渠道严格比较、操作/撤销以及本地 HTTP 正负链路。最终执行结果见下。

JDK 8、离线 local-framework-source，最终 **81 项、0 失败、0 错误、0 跳过，BUILD SUCCESS**（两库恢复各10、操作/撤销各28、HTTP2、Mapper隔离1、世代适配2），日志 `/tmp/tablelogic-final-verified.log`。首次新增注册顺序测试遇到 Java 8 泛型三元 Class 推断编译错误，改为显式分支后编译及全部回归通过。git diff --check、文档链接及本轮新增文件空白检查通过；本轮临时数据库/Redis容器已停止并自动移除。未修改 bootstrap 全局删除值，未提交、推送、部署、修改 Nacos 或业务数据库结构。


## 独立密码重置流程过期隔离检查点（2026-10-20）

`PublicPasswordResetLocalE2ETest` 新增同一账号两个独立流程的显式门控用例。两号各自绑定浏览器证明并获得发码票据；第二个流程先完成改密并生成撤销待办，第一个流程持有效完成票据但 Redis 流程到期后仍被统一 403 拒绝。断言失败流程没有操作记录、撤销待办或凭据世代递增；成功流程世代为 2，旧密码不可用、新密码可认证。首轮失败原因是测试误用 start 阶段的 SEND_CODE 票据调用 complete；发码响应已轮换 COMPLETE 票据，生产状态按票据动作校验属预期行为。用例改为保存两号发码响应中的最新完成票据后通过。

JDK 8、离线 `local-framework-source`，显式开启 E2E 后定向新用例 **1 项、0 失败、0 错误、0 跳过，BUILD SUCCESS**（26.08 秒）；随后同测试类 **3 项、0 失败、0 错误、0 跳过，BUILD SUCCESS**（27.03 秒）。`git diff --check` 通过。该证据仍只覆盖本地 MySQL/Redis/HTTP 和测试挑战、恢复渠道、邮件 adapter；不覆盖浏览器 HTTPS/代理、Redis Cluster、真实供应商、故障容量矩阵、PostgreSQL 或目标环境。未提交、推送、部署、修改 Nacos 或目标数据库。

## 基础密码注册闭环检查（2026-10-20）

按用户确认的简化边界接入 `tenant_login_policy` 中的密码注册：policy 不再隐藏 password；start 仅接受策略内且运行时可用的 password/email；password 流程初始动作固定 COMPLETE。状态存储新增密码专用 PROCESSING CAS，不读取验证码键；发码入口只允许 EMAIL。注册重名返回明确 `USERNAME_EXISTS/用户名已存在`；同流程已提交结果先读操作记录，不因账号已存在改写历史。匿名 Cookie 按 `spark.iam.deployment.browser-origin` 的 HTTPS scheme 派生：HTTPS 继续使用 `__Host-public-account` + Secure，HTTP 内网使用 `public-account` 且不带 Secure。未新增邮件、图形验证码、外部挑战、新中间件或新配置模型；密码重置仍不启用。

第一轮定向回归 57 项通过（13 项显式门控 Redis 跳过）；公开账号相关回归 157 项通过（89 项显式门控 Redis/MySQL/PostgreSQL 跳过）。随后使用本机一次性隔离 Redis 8.6.1（loopback 随机端口、禁用持久化、验证后停止移除）执行真实 Redis 状态矩阵 **17 项、0 失败、0 错误、0 跳过，BUILD SUCCESS**，日志 `/tmp/public-registration-password-redis.log`。真实 Redis 覆盖密码流程初始 COMPLETE、错误标识拒绝、发码方式限定 EMAIL、一次进入 PROCESSING、改请求拒绝和同请求重放保留。该证据不宣称浏览器、HTTPS/NGINX、Redis Cluster、目标数据库、生产部署或目标环境验收。

## 公开注册浏览器交互检查（2026-10-20）

本地 NGINX 继续使用 `http://localhost:3000` 提供构建产物，后端固定 jar 监听 `8701`。真实浏览器注册 `browser_test_20261020` 与 `browser_test_20261020_2` 均进入 ACTIVE 成功页；当时两个账号按用户要求保留在本地 MySQL `apollo_dev_iam.sys_users` 中，不做删除（后续检查点已按最终清理要求删除 `_2`）。重复提交第一个用户名时，页面显示服务端“用户名已存在”，不再退化为泛化流程过期错误。成功面板展示账号、注册方式、状态和返回登录动作。

长账号展示改用完整宽度账号行，并叠加 `white-space: normal`、`word-break: break-word` 和 `overflow-wrap: anywhere`；不再对账号值做 `overflow: hidden` 截断。用本次前端构建产物抽取的静态成功页在 360px 窄屏验证：账号值换行为 3 行，`scrollWidth` 等于 `clientWidth`，页面无横向溢出，注册方式和状态保持在账号下方，返回登录按钮未重叠。`public-account-flow` 专项测试 **15 项、0 失败**，`vue-tsc` 与生产构建均通过。

应用创建表单的图标字段已同步改为可选，空图标请求省略字段；该字段仍缺已登录管理后台的真实浏览器提交验证。以上均为本机 MySQL/Redis/NGINX/Chrome 证据，不覆盖 HTTPS/NGINX 生产组合、Redis Cluster、目标数据库、生产部署或目标环境验收。

## 公开注册、OAuth 授权与测试账号清理检查点（2026-10-20）

继续在 `http://localhost:3000` 使用真实 Chrome 执行注册闭环。`browser_test_20261020_3`、`browser_test_20261020_3_long_overflow_2026`、`browser_test_20261020_3_authz` 三个新账号均通过页面提交并进入成功面板；面板正确展示登录账号、注册方式「账号密码」、状态「正常」和「返回登录」动作。长账号在桌面视口（`clientWidth=1512`）验证 `scrollWidth=1512`，账号、下一步提示和返回登录按钮纵向排布且无重叠。

从受保护路由 `/app-identity/application-management` 发起真实登录时，BFF 正确跳到带 `interaction_id` 和 `csrf_token` 的租户登录页。先提交错误密码，页面返回「帐号或密码错误，请重试」并停留在同一交互流程；随后使用 `browser_test_20261020_3_authz` 登录成功。`master` 客户端按配置进入 OAuth 授权确认页，同意授权后回调完成并进入应用列表页。页面用户菜单确认当前身份为该新建账号；本次证据区分 OAuth/BFF 回调成功与业务应用页面可访问，未单独建立更细粒度 API 权限断言。

验证后按用户要求清理临时账号：物理删除 `_2` 与上述 `_3` 系列账号，并同步删除对应角色关系、用户协议记录、本次登录日志和公开注册操作状态；保留且仅保留 `browser_test_20261020`（id `2112514704105787392`，`master`，启用）。已删除账号的浏览器会话通过真实退出确认页清理，最终落在 `/signed-out`。以上结果仅覆盖本机 MySQL/Redis/NGINX/Chrome 链路，不构成目标环境、HTTPS 生产组合、Redis Cluster 或生产验收。

## OAuth 授权过期恢复页面重定向本地验证（2026-10-20）

- 本项验证限定本机 Chrome、本机 NGINX、本机 MySQL/Redis/Nacos 和本机 SparkIAM Server，不属于目标环境或生产验收。修复涉及 `spark-iam/iam-web-core` 的 Flow 页面解析与 REDIRECT 渲染，以及宿主 `TenantInteractionPageUrlResolver` 将 `authentication` 扩展挑战映射到租户登录页；相关 Java 定向回归和 BFF 回归已在当日完成。
- 本地服务使用 `authorization-server/target/spark-iam-server.jar`（22:44 构建）和 `mybatis,knife4j,local` profile。公开注册入口初始因 `spark.iam.public-account.http.allowed-origins` 为空拒绝 `http://localhost:3000`；本次只在本地启动参数补充 `--spark.iam.public-account.http.allowed-origins=http://localhost:3000`，没有改 Nacos、共享配置或代码绕过安全检查。健康检查仍因本地 OSS runtime 缺快照为 `OUT_OF_SERVICE`，DB/Redis/Nacos 为 `UP`。
- 通过真实 Chrome 从 `/api/bff/login` 进入新的授权请求，在注册页创建一次性本地账号 `browser_fix_recovery_20261020_421a0a`，返回登录后完成密码登录并到达 consent。凭据只保存在 `/tmp` 下 mode 600 文件，未回显密码。
- consent 页等待超过页面提示的 120 秒后提交。后端记录旧 `_HWmuth...` interaction 的 resume 返回 `400/not_found`，BFF callback 识别 `authentication_unavailable` 后重启授权并重新推送 PAR。NGINX 随后在 15:05:28 对顶层 `/api/oauth/authorize` 返回 `302`；浏览器实际到达新 `1B47or...` interaction 的 `登录 - Authora` 页面，没有再收到原始 `type=authentication` Flow JSON。
- 恢复后的新 interaction 完成密码登录并展示 consent；提交授权后 `/api/bff/callback` 返回 `303`，Chrome 最终进入 `首页 - Authora` 并展示该临时账号的工作台，证明恢复后的登录、授权、回调和 BFF 会话链路可用。
- 验证后只清理该一次性账号及其精确关联数据：`sys_users`、`sys_user_role_relation`、`sys_user_consent`、`sys_public_account_operation` 中匹配该用户 ID/注册流程的记录；保留既有 `browser_test_20261020`。删除后复查均为 0。浏览器会话通过退出确认页清理，凭据文件已删除。

## 宿主框架依赖刷新与世代消费路径复核（2026-10-23）

- 本地 `spark-iam` 框架 master 工作区干净（HEAD `ea31af26`），以 JDK 21 `mvn clean install -DskipTests` 全部 64 模块 BUILD SUCCESS，本地仓库 `0.1.0-SNAPSHOT` 刷新到框架 HEAD，关闭此前「宿主解析依赖尚未升级到框架本地新代码」检查点。
- 宿主以 JDK 8 执行 `mvn -pl authorization-server -am clean package`：编译通过，共 **1974 项测试、6 失败、0 错误、108 跳过**。凭据世代相关定向测试全部通过：`AdministrationCredentialGenerationQueryTest`、`OnlineGenerationPublicPasswordResetCredentialRevokerTest`、`PublicCredentialGenerationConfigurationTest`、`PublicPasswordResetCommitServiceTest` 均为 0 失败。
- 同轮复核确认 2026-10-20「下一检查点」所列代码缺口已全部闭环：`selectCredentialVerificationSubject` 投影为 `select("*")`，原始密码验证经 `AuthenticatedIdentitySnapshotFactory`/`AuthenticatedIdentitySnapshotMapper` 携带 `credentialGeneration`；遗留扩展密码 Grant 与 CA Grant 重建身份均透传原世代（`withCaAssurance` 显式传递）；在线权威读取与在线世代撤销适配已有；改密提交按 `generation <= 1` 拒绝历史空世代完成记录。用户表 `credential_generation` 保持 `NEVER` 插入/更新策略。
- 全量测试暴露 **6 项架构基线漂移，均为 2026-10-19 之后已提交功能未回填基线的存量问题，与本次框架刷新无关**（基线上次更新为 2026-10-18 `b0b5196`）：`PhaseZero` 缺 `sys_public_account_operation`、`sys_public_password_reset_revocation` 两表；`ConfigurationBinding` 新增 `spark.iam.data-sms` 配置类、移除 `StartConfig`、`ApolloOssProperties` 字段变化；`ControllerRouteBaseline` 的 `UserController` 新增 `/page/management` 与 `/page/rbac`；`CrossDomainPersistence` 新增 OSS 删除 Provisioner 1 条跨域依赖；`DomainLayerDependency` 净增约 27 条边（端口化与 SMS/RBAC 重排）；`RuntimeAdministrationSnapshot` 新增 9 条 SMS OTP 到 platform 的依赖。基线回填需逐条裁决合法性与待还债属性，不在本次范围内。
- 本轮未修改任何源码，未提交、推送、部署或操作远程环境；本地构建证据不构成目标环境验收。

## ALTCHA 挑战适配器后端实施（2026-10-23）

- 按用户 2026-10-23 选型决定实施 [ALTCHA 适配器设计](altcha-challenge-adapter-design.md) 的后端部分：端口新增 `issue(...)` 签发侧与 `PublicAccountChallengeVO`；`AltchaChallengeProtocol` 在宿主内自实现 ALTCHA v2 语义（HMAC-SHA256 规范化签名覆盖算法/挑战/盐/过期/租户/用途/流程/动作，服务端 Clock 判过期，绑定逐项比对，`hex(SHA-256(salt+":"+number))` 求解核验，报文 4096 字符上限与 maxnumber 10^9 上限）；`AltchaPublicAccountChallengeVerifier` 以 Redis `SET NX EX` 做一次性消费，重放、依赖故障、空结果与任何校验失败一律拒绝并记分类日志；`start`/`resetStart` 响应内联 `challenge` 与 `challengeRequired`，不新增公共路由。
- 装配遵循显式门控：`spark.iam.public-account.challenge.altcha.enabled=true` 且密钥不少于 32 字节才注册主实现；默认保持 `UnavailablePublicAccountChallengeVerifier` 拒绝装配，显式启用但缺密钥或参数非法时启动失败。HMAC 密钥经部署配置下发（既有七类 SecurityKeyPurpose 冻结不新增，无「挑战签名」语义用途可用）。
- 定向测试 **23 项、0 失败**：协议向量 9（往返、双实例无状态、字段篡改、权威绑定不符、过期、错解/缺解、畸形与算法不符、构造非法、盐唯一与绑定回读）、适配器 7（首验通过、重放拒绝、绑定前置拒绝、Redis 故障 fail-closed、Redis 空结果 fail-closed、畸形、签发）、装配 3（默认不可用、缺密钥启动失败、启用后 @Primary 主实现）、service 内联 4（注册/重置内联、未启用仅标注、签发异常不阻塞流程创建）。既有 `PublicPasswordResetLocalE2ETest` 的挑战端口 lambda 随函数式接口移除改为匿名实现，行为不变。
- 未完成：前端轻量 PoW 求解器与页面联动（外部仓库）、真实 Redis/浏览器门控 E2E、成本基准实测、目标环境验收；`spark.iam.public-account.challenge.altcha.enabled` 与真实投递默认保持关闭。本轮改动未提交、未部署、未操作远程环境。

## ALTCHA 前端求解器与门控 E2E 落地（2026-10-24）

- 前端（spark-user-web）：新增 `src/api/public-account-challenge.ts` 轻量求解器——WebCrypto SHA-256 分块并行暴力搜索 `hex(SHA-256(salt+":"+number))` 原像（块 4096，maxnumber 上限 10^9 与服务端一致），字段校验含算法名、64 位十六进制挑战、盐非空与难度上界，JSON 解析失败与格式不符统一抛「人机挑战格式无效」，求解失败抛「人机挑战求解失败」，不降级放行；`public-account-flow.ts` 的 `sendCode` 接入自动求解，页面零改动（页面本就吞掉具体错误只展示模糊提示，与防枚举语义一致）。挑战一次性消费语义：应答提交即视为消费，发码成败都不重放同一应答；既有流程重试先恢复许可（不带旧票据、保留原契约）再 `start` 换发新挑战；服务端未启用挑战（`challengeRequired` 缺省）时保持原有 recover 重试路径完全不变。vitest 19 项（原 15 + 挑战 4：自动求解回传、消费后换发重试、格式无效不发码、求解器独立契约）全绿，`vue-tsc --noEmit` 通过。
- 后端门控 E2E：新增 `PublicAccountAltchaLocalE2ETest`（`SPARK_PUBLIC_ALTCHA_E2E=true` 显式开启），真实生产装配（ALTCHA 适配器 + Redis SET NX + 权威状态），仅邮件投递与恢复渠道用捕获桩，`maxnumber=5000` 加速求解；覆盖 start 内联下发 `challengeRequired/challenge`、正确求解后 202 发码、跨流程绑定不符拒绝、签名篡改拒绝、错解拒绝、同流程二次正确求解放行、跨流程重放拒绝共七段断言。本机 MySQL/Redis/Nacos 当前未启动，E2E 已编译通过、待环境可用后执行；编译纳入常规 `test-compile`，跳过状态由门控变量控制。
- 成本基准：`AltchaChallengeProtocolTest` 新增服务端 issue/verify 各 200 次均值测量，断言各小于 50ms 预算上界（实测个位毫秒级，只拦截异常退化）；浏览器端求解成本由 `maxnumber=1000000` 默认值控制（低端设备秒级），精确机型实测仍属 R5。
- 服务端语义补注：`start` 在密码方式注册也会内联挑战（绑定 SEND_CODE），complete 路径不消费挑战，属预期冗余；后续真实投递开启评审时如需按方式裁剪再收敛。

## ALTCHA 本地环境演练（2026-10-24）

- 环境与配置：本机 Docker `mysql_web`(MySQL 8.4.11:3306/apollo_dev_iam)、`redis_web`(Redis 8.6.1:6379/db4)、`nacos_standalone`(8848) 全部就绪；服务以 `local` profile 启动（bootstrap-local.yml 已确认加载：nacos.url=127.0.0.1:8848、namespace 998b79c4、9 个 dataId 拉取），`APOLLO_SECURITY_KEY_DIR` 指向仓库 `security/`（keyring/protection 就位），命令行显式开启 `spark.iam.public-account.challenge.altcha.enabled=true`（密钥/难度仅演练值）。
- **真实服务 curl 级演练**（python urllib + CookieJar）：start 返回 `challengeRequired=true` 与完整挑战 payload（算法/哈希/maxnumber=10^6/盐/过期/绑定四元组/HMAC 签名）；正确求解后发码 202 且 Redis 消费键 `spark_authorization:public-account:challenge-consume:<challengeHex>` 出现（一次性消费实证）；错解→服务端日志 `WRONG_SOLUTION`；跨流程重放→`BINDING_MISMATCH`；篡改 challenge 字段→`BAD_SIGNATURE`；对外响应统一 202 模糊文案（反枚举），内部分类精确。恢复渠道端口为生产默认拒绝装配，故真实投递与 CODE_REQUESTED 审计按设计不发生（真实投递保持关闭）。
- **演练定位并修复两个 E2E 过期根因**（2026-10-20 后门禁 E2E 全部 403 的原因）：① Nacos `spark-user-iam.yaml` 将 `spark.iam.public-account.http.allowed-origins` 绑定为 `${spark.iam.deployment.browser-origin}`=http://localhost:3000，bootstrap 属性源优先级高于命令行与测试内联属性，测试与演练必须使用该 origin；② 本地 HTTP 部署下浏览器 Cookie 名回退为 `public-account`（非 `__Host-` 前缀），E2E 回发必须沿用签发时的名字（cookiePair 原样回发）。
- **E2E 修复后全绿**：`PublicAccountAltchaLocalE2ETest`（真实生产装配 ALTCHA+Redis，三账号独立流程覆盖：正确求解发码×2、错解拒绝、跨流程重放拒绝、篡改签名拒绝；单次发码语义下负例各用独立流程并分摊账号避免限流短路）；`PublicPasswordResetLocalE2ETest` 3 项恢复绿色。修复含 LOCAL_ORIGIN 对齐 3000、Cookie 名兼容、挑战 payload 直接 JSON 解析（应答才 Base64）、start/send 失败时携带响应体断言。演练期临时插桩（claimBrowser 分支日志、测试内 dump）已全部还原，`authorization-server` 全量回归 1999 项 0 失败。
- 演练操作痕迹已清理：演练用户×2 已删、tenant_login_policy.password_reset_enabled 恢复 0、Redis 测试键已清、策略投影缓存已逐出；演练服务进程已停止。生产挑战开关与真实投递保持默认关闭。

## ALTCHA 真机浏览器演练（2026-10-24）

- 环境与启动：`authorization-server/target/spark-iam-server.jar`（local profile + `APOLLO_SECURITY_KEY_DIR` + `spark.iam.public-account.challenge.altcha.enabled=true`，密钥/难度为演练值）监听 8701；spark-user-web 以 vite dev server 起在 http://localhost:3000（/api 代理 8701，Nacos `browser-origin` 同值）；master 租户临时开启 `password_reset_enabled=1`（用后恢复）并建一次性账号 `realbrowser-2026@example-invalid.test`。
- **忘记密码页（真实 Chrome，ZCode 内置浏览器）**：填写账号点击「发送验证码」→ 页面 `PublicAccountFlow.sendCode` 自动 start → 前端 WebCrypto 求解器对默认难度 `maxnumber=1000000` 的挑战自动求解（秒级完成，无感知）→ 应答随 verification-code 提交 → 202 统一模糊文案 + 60 秒倒计时启动。服务端证据：**0 条挑战拒绝日志**、消费键 `challenge-consume:c21bb311…` 出现（验签/绑定/过期/一次性消费全部通过）、流程状态 `sendCount=1`、`ticketAction=COMPLETE`、`subjectId` 已绑定。投递未发生属预期（生产恢复渠道默认拒绝装配，真实投递保持关闭）。
- **注册页**：真实 Chrome 填写账号 `realbrowser-reg-2026` + 密码 + 勾选条款提交 → `REGISTRATION COMPLETE / 账号创建完成` 成功面板（登录账号/注册方式「账号密码」/状态「正常」），DB 落库 `status=1`。密码注册不走发码门槛，同时验证了 `challengeRequired=true` 内联字段对既有页面零破坏。
- **前端 lint 收敛**：真机联调暴露三处 ESLint 拦截（`class-methods-use-this`、`no-use-before-define`、`no-plusplus`/`no-await-in-loop`），已修正：`stashChallenge` 上提为模块级函数、循环改 `i += 1`、分块串行等待以行内豁免注明「PoW 搜索内在形态」理由；vitest 19 项与 `vue-tsc` 复验通过。
- 现场清理：两个演练账号及角色关系/同意/操作记录/登录日志已删，`password_reset_enabled` 恢复 0，Redis 流程/消费键已清、策略投影缓存已逐出，后端与 vite 进程已停止。浏览器截图留存于会话产物目录。
- 至此 047 挑战线完成：后端协议/装配（定向+全量测试绿）、curl 级四类拒绝判定、真实浏览器端到端（求解器对真实后端生效、页面零改动）三档证据齐备；剩余 R5 容量/机型实测与 R6 目标环境验收按原计划执行。

## R5 挑战链路并发、故障注入与成本校准（2026-10-24）

承接 R5 未完成项「并发、超时、容量和隔离故障矩阵」，本轮覆盖 ALTCHA 挑战链路；发码/改密既有并发矩阵仍按 2026-10-20 检查点边界。

### 并发矩阵（门控 E2E，真实 MySQL/Redis/HTTP）

`PublicAccountAltchaLocalE2ETest` 新增第二用例，两项全绿：

- **同票据 24 路并发发码**：CAS 票据认领 + Redis NX 挑战消费叠加下，恰好 1 路 202 通过并投递、23 路 403 拒绝；消费键存在且只对应本次挑战；投递计数恰 +1。验证「并发请求仅一个获得有效后继状态」（047 §5）。
- **同 IP 24 路并发 start**：来源/标识预算约束下成功数有界（≤6），每个并发请求得到确定性结果（200 或稳定拒绝），Redis 流程状态键增量 == 成功数（状态总量守恒）。

### 隔离故障注入（真实组件，curl 级演练）

| 场景 | 实测结果 | 判定 |
| --- | --- | --- |
| Redis 停机，存量流程正确应答发码 | 403「公开账号流程被拒绝或已过期」，无消费键、无投递、无内部细节 | fail-closed ✓ |
| Redis 停机，新 start | 429 统一限流形态 + 服务端 WARN「fail closed」，无内部异常细节 | fail-closed ✓（本轮修复） |
| Redis 恢复后新流程发码 | 202 正常，消费键 +1 | 恢复正常 ✓ |

**演练发现并修复的缺陷**：start/resetStart 在策略投影/限流/状态存储任一 Redis 依赖不可用时，原实现把异常抛给全局处理器，公开响应为平台 500 信封并携带内部异常链（信息泄漏 + 违反 047 §6 统一模糊响应）。修复：两个 start 方法整体 fail-closed 包裹，任何依赖故障统一返回 429 限流形态并记 WARN（不含异常细节）；限流器本身已有内部 fail-closed（reserve catch → false），无需改动。发现过程中另确认了两次「重启后端口占用导致新进程启动失败、实际服务仍是旧进程」的演练操作事故，已通过彻底清理端口后重验。

### 成本校准（R5 建议阈值，不宣称生产容量）

- 服务端（JDK 8，本机，200 次均值）：**issue ≈ 79µs / verify ≈ 81µs**，远低于 50ms 预算（`AltchaChallengeProtocolTest` 输出 `[ALTCHA-BENCH]`）。
- 浏览器端（同引擎 V8+BoringSSL 持续实测）：吞吐约 8 万 digest/s（持续）/ 18-28 万/s（突发）；**1e6 全空间最坏 ≈ 8.0s、期望 ≈ 4s（桌面）**——违反设计 §5「低端设备 ≤3s」预算；1e7 全空间最坏 ≈ 80s。
- **校准决定：`spark.iam.public-account.challenge.altcha.maxnumber` 默认 1000000 → 200000**（桌面最坏 ≈1.6s、期望 ≈0.8s；低端设备期望 ≈3-5s）。1e6/1e7 保留为高威胁场景可配置的加强档，启用需重新评估低端体验。configuration.tsv 冻结条目同步更新（有意契约变更）。
- 恶意方成本备注：PoW 主要抬高浏览器侧自动化成本（原生哈希攻击者单挑战成本仍低），防护主边界仍是多维预算与限流，挑战为预算之前的第二道门槛（047 §1 既有定位）。

### 未验证项

- Redis Cluster 专项（R5-1）：本机仅单机 Redis，hash tag 单槽设计以单元测试与代码审查为准，真实 Cluster 行为（多键同槽、故障转移）标记为环境受限未验证。
- 真实多实例并发、生产邮件假实现的配额行为、目标环境容量：属 R6/发布批次。


## 预留语句通用化与主键生成统一（2026-10-29）

- `PublicAccountOperationMapper.reserve` 由 MySQL `ON DUPLICATE KEY UPDATE` / PostgreSQL `ON CONFLICT DO NOTHING` 双 databaseId 分支合并为一条通用插入语句；并发首预留由联合主键重复键异常在 `PublicAccountOperationTransactions`（`REQUIRES_NEW`）事务边界外仲裁，`PublicAccountOperationJournalImpl` 先以 `findOperation` 幂等跳过已有绑定。`PublicAccountDatabaseConfiguration` 与 DatabaseIdProvider 删除；公开账号 Mapper 不再按数据库产品选择语句，两套真实数据库矩阵测试的 databaseId 装配同步移除。
- `sys_user_verification_credential`、`sys_recovery_code`、`sys_application_client_scope`、`sys_application_client_secret`、`sys_application_verification_policy` 五实体主键 `IdType.AUTO` → `IdType.ASSIGN_ID`，与全仓其余 98 个实体一致；目标库 DDL 不再依赖自增/identity 列。
- 动机：KingbaseES（PostgreSQL 兼容模式）发布目标。金仓驱动 `getDatabaseProductName()` 返回 `KingbaseES`，原 Provider 映射下 databaseId 为 null，`reserve` 无可绑定语句；通用化后 Mapper 层不再有该类产品分支。宿主级兼容仍需 Nacos `mybatis-plus.data.db-type: kingbase_es`、真实金仓实例双库验收矩阵与全量基线迁移，本轮未在金仓上执行，不构成兼容证据。
