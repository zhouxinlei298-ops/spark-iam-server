# 恢复渠道与双数据库契约

日期：2026-10-19。R3 本地实现检查点，当前不具备发布条件。

## 主体与渠道

- reset/start 在策略和预算通过后解析账号，固定内部 subjectId、启动时用户 subjectVersion 及可信渠道摘要；未知账号、未验证渠道或读取能力不可用均创建同形虚拟流程。
- 后续发码和完成按固定 tenant/subjectId 查询启用用户，不按调用者账号重新选择主体。当前用户版本必须等于启动时 subjectVersion；其他改密或资料更新后旧流程失效，不得拿新读取的版本继续执行。
- 恢复地址由 PublicAccountRecoveryContact 返回，仅在请求内存中使用；用户行 email 是持久化快照，可能是投影，不作为明文地址来源。
- 唯一生产恢复渠道适配器当前默认不可用。恢复用途的受控揭示授权、审计及 DIRECT/PROTECTED 模式适配完成前，不回退原始列、不冒用 MFA 的揭示用途。
- 验证码加密明文 v2 包含 tenant/purpose/method/identifierHash/subjectId/subjectVersion/recoveryChannelHash/flowId/code。旧绑定格式不能通过新校验；实际部署前需按 R6 作废旧流程。
- 投递失败或结果未知保留发送预留和硬截止；证明恢复不产生新的邮件或账号变更。

## 数据库写入

updateRecoveryPassword 通过显式租户专用 Mapper 的 BaseMapper.update(null, Wrapper) 执行，逻辑删除由框架生成，不手写 is_delete 条件。必须参与已有可写事务：先以通用快照查询按 tenant、内部 id 读取启用且未删除的用户，Java 用 `String.equals` 严格核对持久化 email 快照，并核对 version 和 email_verified；随后框架生成 UPDATE，检查 tenant、内部 id、version、email_verified、启用状态，并自动追加逻辑删除过滤。成功在同条 SQL 中递增资料乐观锁 `version` 和独立 `credential_generation`；独立世代非正或达到 BIGINT 上限时零行拒绝，不返回成功或执行后续撤销。

持久化 email 的严格比较用于确认读取后的行快照未变化，不能替代受控渠道读取或渠道摘要核验。用户 version 不等同于凭据世代或流程执行 fencing。同库唯一操作记录、executionVersion、固定请求比较值、PROCESSING/COMPLETED 只读恢复及同事务撤销 outbox 已有基础；真实撤销完成恢复与明确时效仍待接入。

## MySQL / PostgreSQL

- 公开账号 SQL 不再使用 MyBatis databaseId 或 DatabaseIdProvider（2026-10-29 起 `PublicAccountDatabaseConfiguration` 已删除）；改密、快照读取、操作记录预留及撤销待办全部为无 databaseId 的通用语句。
- 两库均由 Java `String.equals` 严格比较持久化渠道快照，通用 SQL 用原版本 CAS 保证并发变化拒绝；业务应用层无数据库产品分支。
- 恢复查询和更新的 email_verified/status 使用布尔参数；逻辑删除遵循 bootstrap-mybatis.yaml 的 logic-delete-value=1、logic-not-delete-value=0，由 @TableLogic 自动生成。隔离双库的 is_delete 使用数值 SMALLINT 映射 Boolean，其他状态仍为 BOOLEAN；PostgreSQL 物理 BOOLEAN 删除列不能直接使用框架生成的 =0 条件，不能将此前手写 FALSE 的测试基线当作该配置的兼容证据。
- 改密、快照读取、操作记录预留与撤销待办均采用无 databaseId 的通用 SQL，不依赖列排序规则、数据库转换函数或 `ON DUPLICATE KEY`/`ON CONFLICT` 方言分支；并发首预留由联合主键重复键异常在 `PublicAccountOperationJournalImpl` 事务边界外仲裁。KingbaseES 等其他数据库不因此获得完整宿主支持，仍需按双库验收流程独立验证。
- PostgreSQL JDBC 当前仅作为测试依赖。生产驱动、完整目标结构、迁移、其余 Mapper、数据保护和宿主启动尚未验证；本次测试不能作为全项目 PostgreSQL 接受证据。

## 本地测试方式

PublicAccountRecoveryMysqlTest / PublicAccountRecoveryPostgresTest 继承相同数据库语义矩阵，显式使用 publicAccount.mysqlPort / publicAccount.postgresPort 指向本机隔离容器。无端口时显式跳过，不能视为通过。

测试数据库固定为 public_account_test，测试会重建其中的最小 sys_users 表。只允许专属临时实例，不得传入已有开发、测试或生产实例端口。

覆盖渠道大小写与尾随空格差异、跨租户、旧版本、未验证/禁用、单次版本递增、16 并发一次成功、事务回滚及改密通用语句选择。Mapper 参数日志关闭，未连接业务数据源。


## Redis 执行登记（2026-10-20）

撤销执行采用 `PublicPasswordResetExecutionRegistry` 的单键 Lua 登记，无阻塞等待和续租。登记键按可信 tenant/flow 隔离，值仅包含随机执行标识或固定状态，不保存主体、邮箱、密码或凭据。单键脚本满足 Redis Cluster 同槽要求，但本轮不构成 Cluster 故障切换验收。

- `PROCESSING:<owner>`：首次登记原子创建，TTL 使用配置的执行租约；重复触发不覆盖、不延长 TTL，并在进入数据库前返回未认领。
- `RETRY`：数据库已提交重试结果后，由原持有者原子转换为冷却标记，TTL 使用配置的重试间隔。
- `COMPLETED` / `FAILED`：数据库已提交相应结果后，登记五分钟的重复触发抑制标记；这不是浏览器完成证明，也不重放 FAILED。
- 未获得数据库认领或数据库认领已失效时，只能删除自己的登记。登记过期后，旧执行者不能删除或覆盖后继登记，也不能延长其 TTL。

默认关闭或生产撤销适配器不可用时，不访问 Redis 或数据库。Redis 登记异常时停止，不退化为直接数据库认领；数据库异常时保留临时处理中登记直至过期，不伪造成功。数据库结果提交后 Redis 回写失败可重试，由持久化结果和幂等撤销契约处理未知结果。

数据库继续保存随改密事务提交的可靠待办、累计尝试次数与版本条件，覆盖 Redis 过期、丢失、故障切换可能造成的重新准入。现有数据库版本条件用于保护持久化结果，Redis 承担正常执行协调与冷却；本轮不新增数据库状态、专有函数、锁 SQL 或 DDL。Redis 登记不能消除关键写入对数据库的依赖，也不能替代真实撤销适配器的稳定幂等与固定凭据范围。

已补充系统维护专用跨租户扫描和固定延迟调度（详见下节）；以持久化待办恢复，不依赖 Redis 键充当队列。生产适配器保持不可用，真实投递关闭。


## Spring 注解事务边界（2026-10-20）

`PublicAccountOperationJournalImpl` 与 `PublicPasswordResetRevocationDispatcher` 仅编排调用，不直接创建事务模板或管理事务。所有写入事务使用现有 Spring 事务管理器及 `@Transactional`：

- `PublicAccountOperationTransactions.reserve` 独立预留，`commit` 在另一个独立事务中执行同库业务回调并记录结果。两者均为 `REQUIRES_NEW`、`READ_COMMITTED`，超时从集中配置 `publicAccountOperationProperties` 解析，异常回滚。原编排入口继续拒绝已有事务。
- `PublicPasswordResetRevocationTransactions.claim`、`complete`、`fail` 分别为 `REQUIRES_NEW` 短事务，超时从集中配置 `publicPasswordResetRevocationProperties` 解析。认领失败返回空待办，结果写入直接返回布尔值，没有事务回调的可空拆箱。
- 编排器通过注入的独立 Spring Bean 代理调用事务方法，不使用同类自调用、自注入或手动取代理。Redis 登记和外部撤销均在这些事务之外执行。
- 原有 outbox 的 `MANDATORY` 约束保留，撤销待办必须随改密事务一起提交；注解事务不提供数据库与 Redis 的分布式原子提交。

真实数据库矩阵通过最小 Spring `@EnableTransactionManagement` 上下文加载同一套生产注解，断言实际代理存在；不在测试中重复定义传播、隔离或超时参数。另有生产构造器装配检查验证配置表达式、命名时钟及事务组件注入。


## 用例与基础设施职责（2026-10-20）

- `application/service/PublicPasswordResetCommitService` 实现 `PublicPasswordResetCommit`，只依赖应用端口和应用模型，负责固定用途/参数校验、版本溢出拒绝、条件改密与可靠待办的步骤编排以及最小业务结果构造。
- `application/port/PublicRecoveryPasswordWriter` 使用明确的可信租户、主体、版本、持久化邮箱及编码密码参数，不暴露 Entity 或 Mapper。`infrastructure/repository/PublicRecoveryPasswordWriterImpl` 只映射原有 User 快照并调用现有仓储，以 `MANDATORY` 加入 journal 的可写事务；缺少事务或事务只读时拒绝。
- 操作记录、待办追加及短事务组件继续位于 `infrastructure/repository`；`PublicPasswordResetRevocationDispatcher` 与其测试迁至 `infrastructure/job`，负责可靠待办的技术执行，不属于仓储，也不向浏览器开放。
- 不改变公开接口、结果状态、SQL 或数据库结构。journal 仍在同一业务事务内执行条件改密、待办追加和最小结果记录；原绑定完成重试不再次调用改密或追加待办。

架构守卫固定用例服务不得依赖 `infrastructure`，并固定用例与执行器的包位置。双库矩阵通过真实 Spring 代理调用条件改密适配器，验证参与已有事务、整体回滚及完成后恢复；应用单测只使用端口替身。

## 有界扫描与调度（2026-10-20）

`infrastructure/job/PublicPasswordResetRevocationPoller` 是系统跨租户维护入口，不使用 HTTP 输入或隐式请求租户。仅该内部任务调用 `scanDue`；方法显式忽略租户拦截，只投影持久化的 tenant_id/flow_id，不读取主体或凭据。后续 dispatch 仍校验完整键，并经 Redis 准入与数据库条件认领。

- 候选为到期 PENDING/RETRY、租约过期 PROCESSING，不按次数过滤，因此最后一次执行崩溃后仍可通过原内核转为 FAILED；COMPLETED/FAILED 永不自动扫描或退还次数。
- 按完整 tenant_id/flow_id 排序，使用进程内完整键游标轮转，每批最多 batchSize 条。空批重置游标，下次触发从头扫描；游标先推进再执行单项，单项异常不阻断后续项。实例重启从头扫描，Redis 登记和数据库版本保护仍然有效。此排序保证轮转，不承诺按创建时间或到期时间先后执行。
- `spark.iam.public-account.revocation.batch-size` 默认 20，范围 1–100；`poll-delay-millis` 默认 5000，范围 1000–60000。沿用集中配置校验并更新配置架构清单，不放宽债务阈值。
- 使用宿主已有 SchedulingConfigurer 及固定延迟任务，不新增 EnableScheduling。触发线程只做就绪检查和非阻塞投递；惰性创建单个专用 worker，以 SynchronousQueue 和拒绝策略保证零积压。数据库扫描、单条认领和外部调用均在专用 worker 中执行，每实例最多一个批次在途。
- 默认关闭或适配不可用时不访问数据库/Redis，也不消耗次数；worker 开始扫描前再次检查就绪。忙碌或停止时丢弃本次唤醒，下一触发重试，不退次数。关闭只 shutdown，不 interrupt/cancel 已开始的副作用；有界外部调用仍是实际撤销适配器的责任。
- 扫描/单项异常日志只包含固定分类，不包含租户、主体、流程、凭据或异常正文。扫描失败下次重试，单项失败保留持久化状态；FAILED 告警及人工处置仍待实现。

LIMIT 只约束返回数量和批次工作量，不是数据库执行时间或大表容量证明；目标数据规模下的扫描计划、最长轮转延迟、挂起 worker、Cluster 和故障切换仍需 R5 验证。当前无真实撤销、无 FAILED 自动重放，也不将扫描完成视为浏览器可 LOGIN。


## 独立凭据世代的宿主事务检查点（2026-10-20）

- v2/0004 双方言增量增加用户 `BIGINT NOT NULL DEFAULT 1 credential_generation` 和正数约束；待办使用可空的独立同名列。历史 `credential_version` 仍保存用户行版本，不改写、不当作世代。历史待办不从当前用户回填原始世代。
- 条件改密同时递增两个不同计数器。基础设施 writer 参加已有可写事务；条件更新成功后持有用户行写锁，在同事务显式重读刚递增的世代，用于追加待办。重读具有读取本次更新结果的一致性目的，不是认证后重新取最新世代。任一失败须回滚密码、两个计数器、待办与操作结果。
- 通用 MyBatis-Plus 用户插入/更新不写独立世代，避免资料映射覆盖；新用户使用数据库默认值，世代只由专用凭据更新 SQL 推进。密码编码与独立世代必须在原始认证读取中同时进入快照；此处事务 writer 不能替代该认证约束。
- 撤销适配端口只接收 long 独立世代；dispatcher 拒绝 NULL/非有效的世代，持久化 FAILED/MISSING_GENERATION，绝不读取最新用户来补齐历史目标。FAILED 人工处置仍未提供。
- 本检查点尚未接通宿主认证快照、权威在线读取或资源服务器；入口、真实投递和真实撤销继续关闭。仍不得将数据库事务已提交解释为旧 JWT 已立即拒绝或全量撤销完成。


## 原始认证快照与权威在线读取检查点（2026-10-20）

`AuthenticatedIdentitySnapshot` 使用独立可空 Long 字段保留原始用户读取中的世代；旧构造器保留 NULL，不从属性、资料行版本或第二次用户读取补齐。密码验证、受保护资料投影及协议映射复用同一原始用户；CA assurance 身份复制也保留该字段。旧密码已验证而重置在资料投影前提交时，返回身份仍是旧世代，在线校验必须拒绝。

管理面以 `CredentialGenerationQuery` 稳定契约提供权威查询；principal 的专用 Mapper 显式使用凭据内可信 tenant/subject，排除停用和删除用户。查询关闭 MyBatis 二级缓存并在每次执行前清理本地缓存；Spring `NOT_SUPPORTED` 挂起外层事务与绑定的 SqlSession，避免复用旧的可重复读快照。数据源仍必须在目标环境证明直连权威主库，数据库连接/语句超时也需要独立运行时验收；本地查询测试不证明部署拓扑。

协议面 `AdministrationCredentialGenerationLookup` 仅适配稳定契约，不向协议层暴露用户表。每次查询读取当前已提交值，主体非法/缺失/停用/删除返回 0；持久化异常传播，不缓存、不降级放行。Lookup Bean 本身不会注册 Validator 或打开严格模式。

框架 UserInfo 与宿主 `/admin/**` 在返回资料或绑定上下文前消费可选 Validator；Boot2/Boot3 默认 UserInfo 装配同步接入。用户已确认本次资源服务器范围仅为 spark-iam-server。宿主 `spark.iam.public-account.credential-generation.enabled` 默认关闭；显式开启时注册严格 Validator，缺少权威 Lookup 则启动失败。默认 SSO、令牌、内省、UserInfo 和管理入口消费该校验器；替代 Bean 仍须单独覆盖，不能仅凭开关存在宣称完整就绪。当前未修改运行环境配置，公开入口与撤销执行开关继续关闭。宿主 local-framework-source profile 显式纳入相邻框架源码，不安装、发布 SNAPSHOT 或改变默认依赖解析；单独按旧 Maven 缓存构建不能代替源码联动验证。


## 撤销完成与公开恢复终态（2026-10-20）

在线世代撤销适配是严格模式的确认者，不是旁路清理器。它只有在校验器 Bean 存在时可用，并在独立短事务外在线确认权威世代已达到待办固定目标；当前世代等于或晚于目标均满足拒绝旧证明的边界。数据库认领版本仍只保护待办状态转换，异常保留 RETRY，耗尽进入 FAILED。

匿名恢复查询只读取最小状态。PENDING/RETRY/PROCESSING 返回等待撤销；COMPLETED 返回重置完成并提示重新登录；FAILED、缺失或历史空世代统一服务失败。操作结果存在而待办缺失是一致性异常，不得用“在线校验已启用”补写完成。LOGIN 不表示自动登录，浏览器仍需重新认证。


## Java 严格比较与通用改密 SQL（2026-10-20）

移除 UserMapper 改密语句的 MySQL `CAST(... AS BINARY)` 与 PostgreSQL `convert_to(..., 'UTF8')` 分支。恢复仓储必须处于已有可写事务内，锁行查询关闭一级/二级缓存复用，Java 在锁内以 `String.equals` 比较渠道快照，检查启动 version、已验证状态，再执行公共条件更新。锁持续至外层改密/操作记录/撤销待办事务提交或回滚，不在比较结束后提前释放。

既有 Redis Lua 继续提供流程和票据原子准入，执行登记继续协调撤销与重试；本次不额外叠加新的 Redis 锁。数据库短事务与 version 条件保护不经过同一 Redis 锁但遵守版本递增契约的用户写路径，也覆盖 Redis 租约到期、进程暂停后的重新准入。不会把 Redis 和数据库宣称为一个分布式原子事务。

双库专项将渠道严格比较和 16 并发一次成功测试改为实际仓储的 Spring 管理事务。新增无事务/只读事务拒绝，以及快照读取后并行渠道更新并递增 version 的验证；该渠道写入先提交后，旧快照的改密 CAS 必须为0，密码和凭据世代不变。绕过应用直接修改渠道却不递增 version 不属于支持的写入契约。通用 Mapper 语句可注册不代表支持额外数据库，整体支持范围仍为已验证的 MySQL/PostgreSQL。


## 框架逻辑删除接入（2026-10-20）

恢复主体、在线世代、用户名查找及改密改用 ExplicitTenantUserMapper 的原生 BaseMapper 和 Wrapper。SQL 不再重复维护删除值；User 的 @TableLogic 及 bootstrap-mybatis.yaml 中 0/1 配置是唯一来源。历史租户统计 XML 与包含已删除账号的唯一性计数不属于本轮查询改造。

专用映射 ExplicitTenantUser 继承 User 字段及注解，单独注册实体到 Mapper 的关联，防止显式租户 Mapper 抢占普通 User 的框架注册。专用 Mapper 忽略隐式租户拦截，每个业务方法仍显式绑定可信 tenant；普通 UserMapper 的租户拦截保持。新增注册顺序回归固定该边界。

原生 SQL 注入方法不消费仅有 @Options 的缓存声明。ExplicitTenantUserQueryInterceptor 通过现有 InnerInterceptor 扩展点，仅在专用 selectList 前清理一级缓存；专用 namespace 不启用二级缓存。在线世代查询继续 NOT_SUPPORTED，禁止使用外层事务旧快照。改密仍使用 Wrapper 中显式版本 CAS 和同条凭据世代递增，实体参数为空，避免 @Version 重复递增。


## 通用预留语句与 KingbaseES 目标（2026-10-29）

移除操作记录 `reserve` 的 MySQL `ON DUPLICATE KEY UPDATE` 与 PostgreSQL `ON CONFLICT DO NOTHING` 双方言分支，合并为一条通用插入语句；并发首预留由联合主键重复键异常在 `PublicAccountOperationTransactions` 的 `REQUIRES_NEW` 事务边界外捕获仲裁，先经 `findOperation` 幂等跳过已存在的绑定，败者的失败事务回滚且不覆盖原证明。`PublicAccountDatabaseConfiguration` 与 DatabaseIdProvider 随之删除，公开账号 Mapper 不再按数据库产品选择语句。

同批将 `sys_user_verification_credential`、`sys_recovery_code`、`sys_application_client_scope`、`sys_application_client_secret`、`sys_application_verification_policy` 五个实体的主键由 `IdType.AUTO` 改为 `IdType.ASSIGN_ID`，主键由应用侧生成；目标数据库 DDL 不再需要自增/identity 列，`BIGINT` 主键即可。

该改动为 KingbaseES（PostgreSQL 兼容模式）发布清除 Mapper 层方言分支，但通用语句可执行不等于宿主已兼容：金仓需要独立完成 Nacos `mybatis-plus.data.db-type: kingbase_es` 配置、真实金仓实例上的双库验收矩阵与全量基线迁移，未验证前不宣称支持。
