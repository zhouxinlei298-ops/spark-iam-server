# 0006：授权服务器签名密钥首次引导（bootstrap）与运行期收敛实施计划（2026-12-09）

> 状态：**阶段 0 与 P1 已实施（2026-12-10）**：P0 引导代码 + P1 运行期收敛已合入本地提交，生产配置一字未改（`managed=false`）；阶段 1–3 待生产前置条件核验后按第 9 节执行。设计内容保留为设计权威。
> 范围：spark-iam-server 为主；spark-user-web 仅涉及提示文案，属 P2。
> 明确排除：**不改 DDL、不动 sys_iam_sign_key 结构**（2026-12-09 用户裁决：以库为准）。
> 关联文档：[003 受管签名密钥运维 Runbook](../003-spark-iam-productization-kt1-signing-key-runbook-20260815.md)（运维执行权威，含「文件模式（当前态）」与「一次性迁移为外部挂载文件」两章）、[006 生产 Issuer 与受管 JWK 配置](../006-spark-iam-production-key-and-issuer.md)（环境配置约束）、051/055（敏感操作）、058（安全修复总计划）；决策记录见 [ADR-0019](../../knowledge-base/oauth-server-ddd/adr/0019-signing-key-bootstrap-and-file-mode-retirement.md)。

## 1. 背景与源码事实（评审基线）

### 1.1 配置归属：两个前缀，不要混

| 前缀 | 所有者 | 键 | 说明 |
| --- | --- | --- | --- |
| spark.iam.authorization-server.signing-key.* | **宿主 spark-iam-server**（Apollo 私有键） | jwk-set-file、managed.enabled、managed.private-key-root | 不在框架属性模型内，只由宿主 @Value 与 @ConfigurationProperties 读取 |
| spark-iam.authorization-server.* | **spark-iam 框架** | key-mode、issuer、storage-mode、pkce-policy 等 | 由 IamAuthorizationServerProperties 绑定（spark/spark-iam/iam-spring-boot2-parent/iam-spring-boot-autoconfigure/src/main/java/com/github/sparkzxl/iam/spring/boot/autoconfigure/server/IamAuthorizationServerProperties.java:15） |

部署物料：iam-deploy/spark-iam-server/{local,dev,prod}/spark-user-iam.yaml:115-120（位于 spark: → iam: 下，即 spark.iam.*）；框架段见同文件 :297-330（spark-iam:）。当前三环境值一致：

    authorization-server:
      signing-key:
        jwk-set-file: ${APOLLO_SIGNING_JWK_FILE:classpath:json/jwks.json}
        managed:
          enabled: false
          private-key-root: ${APOLLO_SIGNING_KEY_DIR:}

### 1.2 两条互斥装配分支（启动期条件，热改无效）

唯一装配点 spark/spark-iam-server/authorization-server/src/main/java/com/github/sparkzxl/oauth/iam/authorization/infrastructure/config/ApolloSigningKeyConfiguration.java：

| 条件 | 装配 | 行号 |
| --- | --- | --- |
| spark-iam.enabled=true（类级） | 整个配置生效 | :38-40 |
| key-mode 精确等于 provided **且** managed.enabled=false | FileManagedAuthorizationServerJwkProvider + ManagedAuthorizationServerJwkSource | :48-53、:61-66 |
| key-mode 精确等于 provided **且** managed.enabled=true | DatabaseManagedSigningKeyProvider + ManagedAuthorizationServerJwkSource | :76-83、:91-96 |

要点：

- 条件表达式对 key-mode **大小写敏感**（.equals('provided')），而框架兜底条件用 equalsIgnoreCase（spark/spark-iam/iam-spring-boot2-parent/iam-spring-boot-autoconfigure/src/main/java/com/github/sparkzxl/iam/spring/boot/autoconfigure/server/IamAuthorizationServerAutoConfiguration.java:237-241）。写成 PROVIDED 会导致"两侧都不装配、没有任何 JWK source"。
- @ConditionalOnExpression 只在容器启动时求值一次；Nacos 热改 managed.enabled 不会切换 bean，只重绑 ManagedSigningKeyProperties 字段（项目热重绑机制见 SensitiveOperationProperties 类注释）。ManagedSigningKeyProperties.enabled **没有任何运行期读取点**，privateKeyRoot 只被管理面 publish 使用。

### 1.3 密钥读取点：启动期一次 + 请求期多次

| 时机 | 调用点 | 行为 |
| --- | --- | --- |
| **启动期** | IamAuthorizationServerWebAutoConfiguration.authorizationServerMetadataService(...)（spark/spark-iam/iam-spring-boot2-parent/iam-spring-boot-autoconfigure/src/main/java/com/github/sparkzxl/iam/spring/boot/autoconfigure/web/IamAuthorizationServerWebAutoConfiguration.java:455-489）→ AuthorizationServerWebCoreInfrastructureFactory:201 → AuthorizationServerCapabilitiesFactory.algorithmsFrom:71-96 → jwkSource.jwkSet() | **启动期必然读取一次 JWK**；文件分支读 jwk-set-file，DB 分支查库读文件 |
| 请求期：签发 | TokenIssuanceSupport（spark/spark-iam/iam-authorization-server/src/main/java/com/github/sparkzxl/iam/server/token/issuance/TokenIssuanceSupport.java:273-285）→ JwkSetJwtSigner（.../oidc/idtoken/JwkSetJwtSigner.java:43-62）→ jwkSource.jwkSet() | 取 keys[0] 中"含 d 且 alg 兼容"的私钥 |
| 请求期：access token | DefaultAccessTokenIssuer（.../token/DefaultAccessTokenIssuer.java:104）jwtSigner.sign(claims) | 同上 |
| 请求期：验签 | JwtTokenVerifier（.../token/JwtTokenVerifier.java:42-48、:203） | 按 kid 取键 |
| 请求期：JWKS | AuthorizationServerMetadataService.jwks()（spark/spark-iam/iam-spring-boot2-parent/iam-spring-web/src/main/java/com/github/sparkzxl/iam/spring/web/server/configuration/AuthorizationServerMetadataService.java:154-160） | 逐键 publicJwk() 过滤私钥参数 |

两条分支的差异：

- **文件分支**：FileManagedAuthorizationServerJwkProvider 构造只解析 Resource（:40-48），**每次** loadJwkSet() 重新读文件（:54-82）→ 换文件即热生效，但每次签发/验签/JWKS 都有磁盘 IO；
- **DB 分支**：DatabaseManagedSigningKeyProvider 构造即 load()（:45-50），结果存入 AtomicReference 快照，jwkSet() 直接返回（:55-58）→ 请求期零 IO；只有 refresh() 更新快照（:73-82）。

ManagedAuthorizationServerJwkSource 每次读取做不变量校验（spark/spark-iam-server/authorization-server/src/main/java/com/github/sparkzxl/oauth/iam/authorization/infrastructure/security/ManagedAuthorizationServerJwkSource.java:32-44）：keys 非空、keys[0] 有 kid 且有私钥参数 d，否则抛异常。

### 1.4 管理面现状（已闭环部分）

| 项 | 事实 |
| --- | --- |
| 入口 | /admin/platform/signing-keys：publish、{id}/activate、{id}/retire、{id}/revoke、列表（spark/spark-iam-server/authorization-server/src/main/java/com/github/sparkzxl/oauth/iam/authorization/interfaces/IamSignKeyController.java:34、:73、:100、:124、:148） |
| 鉴权 | 四个写操作均 @AdminPermission("platform:admin")；AdminPermissionCoverageArchTest 强制覆盖 |
| 高危守护 | 均带 @SensitiveOperationGuarded；总开关关闭时 SensitiveOperationGuard.requireExecutionPermission 直接放行并打 bypass 标记（.../application/sensitive/SensitiveOperationGuard.java:92-98） |
| 私钥落盘 | ManagedSigningKeyFileStore.store(...)：拒绝相对路径/重复 kid，临时文件 + 原子移动（.../infrastructure/security/ManagedSigningKeyFileStore.java:44-75）；inspect(...) 可读取已预置文件 |
| 元数据 | sys_iam_sign_key，唯一键 uk_iam_sign_key_issuer_kid、uk_iam_sign_key_active(issuer,algorithm,active_key_marker)，state_version 乐观锁（建表见 iam-deploy/spark-iam-server/dev/apollo_dev_iam.sql:864-887；主键 IdType.ASSIGN_ID，无自增） |
| 状态机 | PUBLISHED → ACTIVE → RETIRED → REVOKED；RETIRED → ACTIVE 必须 ROLLBACK_ 原因码；ACTIVE 不可直接 retire/revoke |
| 运行时加载 | 只认 ACTIVE（私钥）与 RETIRED（公钥），跳过 PUBLISHED/REVOKED（DatabaseManagedSigningKeyProvider:84-109）；单个键六重校验（禁 classpath、绝对路径、root 越界、SHA-256、kid/kty/alg、ACTIVE 必须含私钥，:111-139） |
| 审计 | 每次状态变更发 SIGNING_KEY_STATE_CHANGED（IamSignKeyServiceImpl.audit，spark/spark-iam-server/authorization-server/src/main/java/com/github/sparkzxl/oauth/iam/authorization/application/service/IamSignKeyServiceImpl.java:200-215） |
| 前端 | 列表 + 发布（上传单键私有 JWK，校验 kid 与 Key ID 一致，不展示私钥）+ 激活/退役/撤销（spark/spark-user-web/src/views/platform-management/config/signing-key/index.vue:63-95；API 见 spark-user-web/src/api/signing-key.ts） |
| 测试 | 装配、DB provider、文件存储、服务、控制器契约均有测试（authorization-server/src/test/.../ApolloSigningKeyConfigurationTest.java 等 5 个） |

### 1.5 运行期刷新现状

refresh() 唯一调用点是管理面事务提交后的本节点刷新（IamSignKeyServiceImpl.refreshRuntimeAfterCommit，:221-237）：ObjectProvider<RefreshableManagedAuthorizationServerJwkProvider> → 有事务同步则注册 afterCommit。全仓无 @Scheduled 轮询、无 Redis 广播、无手动 refresh 端点 → **多副本下只有处理该请求的节点收敛**。

## 2. 问题陈述（本次分析结论）

| 编号 | 问题 | 证据 | 影响 |
| --- | --- | --- | --- |
| P1 | **首次启动无法自举**：classpath 文件作废、库内无 ACTIVE 时，两条路径都启动失败 | managed=true：DatabaseManagedSigningKeyProvider:45-50、:102-104；managed=false：启动期 metadata bean 必读 JWK（1.3 表），文件缺失抛 Managed JWK Set resource is not readable（FileManagedAuthorizationServerJwkProvider:56-58） | 全新环境/灾备重建必须人工先操作，无法自动化；K8s 首启直接 CrashLoop |
| P2 | **多节点运行期不收敛** | 1.5 | 激活新键后其它节点仍用旧快照，同窗口签出不同 kid；滚动重启期间混合状态 |
| P3 | **入库校验偏弱** | publish 只校验 kid + isPrivate + alg/kty 非空（ManagedSigningKeyFileStore.parsePrivateJwk）；不校验 alg 是否在 OidcJwsAlgorithm 白名单（RS256/384/512、ES256/384/512），不校验 alg 与 kty 组合、use=sig | 可发布永远签不出 token 的 ACTIVE 键，且占住同算法唯一活动位，只能先换键再撤销 |
| P4 | **管理面与运行模式解耦导致误判** | IamSignKeyServiceImpl 不看 managed.enabled；文件分支 provider 不实现 Refreshable，afterCommit 为 no-op；前端"发布签名密钥"按钮无条件渲染（index.vue:15） | managed=false 时发布/激活写库写文件但运行时不生效；前端不展示当前模式（闭环方式见 P2 模式门控） |
| P5 | **高危操作无 step-up** | 三环境 spark-iam.sensitive-operation.enabled=false（local 见 iam-deploy/spark-iam-server/local/spark-user-iam.yaml:224-233） | 换签名密钥只需 platform:admin 会话 |
| P6 | **无自动轮换/到期** | 表无 not_after，无定时轮换任务 | 纯人工，靠 runbook（本期不做；若要落地需 DDL，已被排除） |

> DDL 治理（表脚本未进 scripts/sql、仅 MySQL 方言）按 2026-12-09 用户裁决**不在本计划范围**，以库为准。

## 3. 引导方案选型

| 方案 | 做法 | 优点 | 缺点 | 结论 |
| --- | --- | --- | --- | --- |
| A 离线预置 | 生成 JWK → 放 root → 算摘要 → 手工 INSERT ACTIVE | 无代码改动；最快 | 需人工/脚本复刻 Nimbus 规范化与摘要；易错；雪花 id 需手工给 | 保留为**无代码兜底**，写入 003 runbook |
| B 临时引导文件 + 引导实例 | 保留有效 jwk-set-file → managed=false 起临时实例 → 管理端 publish/activate → 切 true | 复用既有管理面与校验 | 需要一次有效文件与临时实例；临时实例不能接流量；多副本/自动化场景不友好 | 运维兜底路径 |
| **C 代码化 bootstrap** | managed=true 且库内无 ACTIVE 时，从一次性注入的 JWK 文件自动导入并激活，再构造 provider | 部署即可自举；复用文件存储/校验/审计；可幂等 | 新增启动期组件与配置；需处理多副本并发与引导后轮换 | **本期选定** |

选 C 的理由：与"管理面唯一入口"不冲突（引导只做一次，之后所有变更仍走管理面）；错误仍是 fail-closed（没有引导文件就保持现有启动失败，不会静默生成）；不改 DDL、不改表结构、不需要新增权限面。

## 4. P0 设计：首次引导（本期主线）

### 4.1 配置模型（新增，集中绑定）

新增 spark/spark-iam-server/authorization-server/src/main/java/com/github/sparkzxl/oauth/iam/authorization/infrastructure/security/SigningKeyBootstrapProperties.java：

    @ConfigurationProperties(prefix = "spark.iam.authorization-server.signing-key.bootstrap")
    // source                  引导源：auto（默认）| jwk-file | jwk-set-file | generated
    // jwk-file                环境专属的单键私有 JWK 绝对路径（source=auto 时优先使用）
    // allow-classpath-source  是否允许从 classpath 的 jwk-set-file 取源（默认 false；仅存量迁移环境显式开启）
    // generated.algorithm     程序生成算法，默认 RS256（可选 ES256）
    // generated.key-size      程序生成密钥长度，默认 2048（EC 忽略）
    // generated.kid-prefix    程序生成 kid 前缀，默认 iam-<env>
    // reason-code             审计原因码，默认 BOOTSTRAP_INITIAL
    // 说明：不设 actor 配置项——审计 actor 固定由 SecurityAuditReferenceHasher 生成（见 4.7）

部署侧（存量迁移环境示例）：

    spark:
      iam:
        authorization-server:
          signing-key:
            bootstrap:
              source: auto
              allow-classpath-source: true          # 仅存量环境：允许用 jar 内 jwk-set-file 作迁移源
              jwk-file: ${APOLLO_SIGNING_BOOTSTRAP_JWK_FILE:}

新环境示例（环境专属密钥，不复用制品内私钥）：

    spark:
      iam:
        authorization-server:
          signing-key:
            bootstrap:
              source: jwk-file
              jwk-file: ${APOLLO_SIGNING_BOOTSTRAP_JWK_FILE:/run/secrets/iam-signing-jwk.json}

> 规范提醒：AGENTS 要求配置集中绑定、禁止散落 Environment.getProperty；本设计全部走 properties 字段。@ConfigurationProperties 落位在子域 infrastructure，符合 SpringConfigurationPlacementTest。

### 4.1.1 两种初始化路径与环境隔离（存量 vs 新环境）

核心结论：**classpath 的 jwks.json 是制品级材料，不是环境级材料。** 它可以作为存量环境的默认迁移源（2026-12-09 用户确认未泄露），但新环境若沿用它，会把同一把私钥复制到所有环境，导致跨环境 token 可互验、单点泄露影响全部环境。因此初始化分两条路径，终点一致：库内 ACTIVE + root 文件，之后全部走管理面。

| 路径 | 适用 | 引导源 | classpath 文件角色 |
| --- | --- | --- | --- |
| **P0-存量（默认管理端初始化流程）** | 已有 classpath jwks.json 的运行中环境 | jwk-set-file（classpath），需 allow-classpath-source=true | 迁移源 + 回滚材料 |
| **P0-新环境** | 全新部署、无历史 token | 环境专属 jwk-file（绝对路径，KMS/Secret 注入） | 不参与；默认不会复用 |
| **P0-新环境（无法预置材料）** | 运维无法提供任何密钥文件，但可提供持久 root | 程序生成（source=generated，见 4.12） | 不参与 |
| F2 兜底 | 无法确认私钥分发范围 | 环境专属 jwk-file | 不参与 |

> `auto` **永不生成**；`generated` 只能显式选择，避免配置失误变成静默换 key。

source=auto 的判定顺序（安全优先）：

1. bootstrap.jwk-file 非空 → 用该文件（F2 / 新环境）；
2. 否则允许 classpath 源（source=jwk-set-file，或 source=auto 且 allow-classpath-source=true）→ 取 jwk-set-file 的 keys[0]（存量迁移）；
3. 否则 → DISABLED：不引导，保持现有启动失败，错误信息给出两条出路（注入 jwk-file / 显式开启 allow-classpath-source）。

这样默认值对**新环境是安全的**：不显式注入就不复用制品内私钥；存量迁移只需打开一个开关。

存量迁移的零中断依据：同一把私钥、同一 kid、同一公钥导入，旧 token 继续可验；代价与轮换要求见 4.10。

共存注意：

1. 两种模式共享同一个 jwk-set-file 键。managed=true 下它**不参与运行期**（文件分支 bean 不装配），仅在 F3 引导源模式下被引导器读取一次；回退到 managed=false 时才重新作为签名源。所以"文件损坏"只影响 F3 引导与回退——引导前与回退前都必须验证该文件可读且 keys[0] 含私钥。
2. 源允许 classpath、落盘目标不允许：jwk-set-file 源可以是 classpath: 资源（用 ResourceLoader 解析），但 bootstrap.jwk-file 必须是绝对路径——ManagedSigningKeyFileStore 的 classpath 禁令只针对**落盘目标**，不要据此误判源的合法性。
3. source 语义：auto 按上面顺序推导；显式 jwk-file/jwk-set-file 跳过推导；allow-classpath-source=false 时即使是 auto 也不会读 classpath 源。
4. 引导文件与 classpath 文件是两份独立材料，不要互相覆盖。

### 4.2 组件与落位

**推荐**：infrastructure/security/SigningKeyBootstrapper（与 ManagedSigningKeyFileStore 同包）。

理由：

- 它是"外部密钥材料导入 + 启动期装配辅助"，属基础设施适配，不是领域用例；
- 避免新增 application → infrastructure.security 的依赖（现有 IamSignKeyServiceImpl 已直接依赖该包，属既有先例，本期不扩大）；
- @Configuration/@ConfigurationProperties 落位约束不受影响（引导器本身不是配置类）。

**备选**（评审可改）：application/service/SigningKeyBootstrapService + application/port 抽象文件存储，更贴合 DDD，但需要把 ManagedSigningKeyFileStore 提到端口后面，改动面更大。

### 4.3 引导流程

    0. 预检环境：issuer 非空；private-key-root 已配置、归一化后存在且运行用户可写
    1. actives = repository.listByIssuer(issuer) 过滤 state=ACTIVE
       非空 → 返回 SKIPPED（已有可用密钥，绝不覆盖）
    2. 解析引导源（source=auto 时按 4.1.1 顺序）：
       - jwk-file 非空 → 读该文件（必须是绝对路径）
       - 否则允许 classpath 源（source=jwk-set-file 或 auto+allow-classpath-source=true）
         → 读 jwk-set-file（classpath 或挂载），取 keys[0] 对象序列化
       - 否则 → DISABLED（不引导；上层保持现有启动失败，错误信息给出两条出路）
    3. 解析并校验 JWK：
       - isPrivate()、kid 非空且匹配 [A-Za-z0-9._-]{1,128}
       - kty 属于 {RSA, EC}
       - alg 属于 {RS256,RS384,RS512,ES256,ES384,ES512} 且与 kty 匹配（RSA 对 RS*，EC 对 ES*）
       - use 缺省或等于 sig
    4. 预检（与 provider 共用同一校验器，Q4）：root 归一化、目标路径位于 root 之下、
       文件字节可算 SHA-256、写入元数据（kid/kty/alg）与 JWK 一致
       —— 任一失败即中止，不写文件、不写库，避免"脏 ACTIVE"死循环
    5. 落盘：
       - 先 ManagedSigningKeyFileStore.inspect(kid)：成功 → 复用（返回 location/sha256/kty/alg）
       - 抛"文件不存在" → store(kid, jwk.toJSONString())
       - 抛"文件已存在但 kid 不匹配/非私钥" → 启动失败（不允许覆盖）
    6. 插入元数据：state=ACTIVE、active_key_marker=ACTIVE、state_version=0、
       published_at=activated_at=now、private_key_location=location、content_sha256=sha256
       - 先查 ACTIVE 快路径（避免重复插入）
       - 捕获 DataIntegrityViolationException（不依赖驱动文案）→ 用引导键的 algorithm
         重读 findActive，确认存在且 kid 与状态吻合 → 视为并发引导成功；否则抛出
    7. 审计 SIGNING_KEY_STATE_CHANGED（previous=null、current=ACTIVE、reason=reason-code、
       actorRef=referenceHasher.reference("system")，审计关闭时为 null）
       - 审计写入失败 → 启动失败（fail-closed），错误信息明确"是审计写入失败，不是密钥失败"
    8. 返回 CREATED

关键细节：

- **落盘内容的规范化**：store() 内部用 JWK.parse(input).toJSONString() 的字节写文件并以该字节算摘要（ManagedSigningKeyFileStore:44-75）。引导器必须复用 store()（或 inspect()），不能自己写文件+自己算摘要，否则与 provider 的六重校验不一致。
- **不覆盖已有文件**：store() 对已存在文件抛 managed signing key file already exists，引导器据此转 inspect() 复用，避免多副本竞争时互相破坏。
- **不自动轮换**：引导只在"库内无 ACTIVE"时触发；有 ACTIVE 一律 SKIPPED。
- **失败补偿**：文件已写库未写 → 保留孤儿文件并按 kid 记录，由运维清理（沿用 003 runbook 语义）；库已写但 provider 构造失败 → 启动失败并提示"库内已有 ACTIVE，请核验 root/摘要"，不静默删除。
- **环境隔离**：classpath 源默认不可用，必须 allow-classpath-source=true；新环境不开启该开关，只能注入环境专属 jwk-file。

### 4.4 装配顺序

在 ApolloSigningKeyConfiguration.databaseManagedSigningKeyProvider(...)（:76-83）里，构造 provider 之前先调用 SigningKeyBootstrapper.bootstrapIfNeeded()：

    @Bean
    @ConditionalOnExpression("'...key-mode...'.equals('provided') && ${...managed.enabled:false}")
    public DatabaseManagedSigningKeyProvider databaseManagedSigningKeyProvider(
            IamSignKeyRepository repository,
            ManagedSigningKeyProperties properties,
            SigningKeyBootstrapProperties bootstrapProperties,
            IamAuthorizationServerProperties serverProperties,
            ResourceLoader resourceLoader,
            ObjectProvider<IamAuditEventPublisher> auditPublishers,
            ObjectProvider<SecurityAuditReferenceHasher> referenceHashers) {
        SigningKeyBootstrapper bootstrapper = new SigningKeyBootstrapper(
                repository, bootstrapProperties, resourceLoader,
                auditPublishers, referenceHashers, properties);
        bootstrapper.bootstrapIfNeeded(serverProperties.getIssuer());   // 幂等；失败即启动失败
        return new DatabaseManagedSigningKeyProvider(repository, serverProperties.getIssuer(),
                properties.requirePrivateKeyRoot());
    }

装配约束：

- 审计发布器与引用哈希器一律用 `ObjectProvider` 懒取，避免配置类与 telemetry 子域之间的硬依赖与装配顺序问题；取不到时按 4.7 的降级规则处理。
- `ResourceLoader` 用于解析 `classpath:` 源（项目内无先例，属新增注入点）。
- 引导器同时接收 `ManagedSigningKeyProperties`，以便用与 provider 相同的 root 规则做预检（Q4）。
- 引导器不注册为 Spring Bean，保持"启动期一次性装配辅助"语义，避免被其它组件误用。

顺序保证：引导在 provider 的 load() 之前完成，因此"无 ACTIVE"不会再出现；引导失败则整个 bean 创建失败 → 应用启动失败（与现有 fail-closed 一致）。

### 4.5 失败语义（必须逐条覆盖）

| 场景 | 行为 | 日志/异常分类（不含私钥内容） |
| --- | --- | --- |
| 库内已有 ACTIVE | 跳过 | signing-key bootstrap skipped: active key exists |
| 无可用引导源（auto 下无 jwk-file 且未开 allow-classpath） | 启动失败（沿用现状），文案给出两条出路 | no ACTIVE managed signing key; provide bootstrap.jwk-file or set bootstrap.allow-classpath-source=true (existing environments) / follow 003 runbook |
| 引导源不可读/为空 | 启动失败 | bootstrap jwk source is not readable |
| 预检失败（root 越界/摘要不可算/元数据不一致） | 启动失败，且不写文件不写库 | bootstrap precheck failed: <reason> |
| 审计写入失败 | 启动失败（fail-closed） | signing-key bootstrap audit write failed (key created in DB; audit incomplete) |
| 非私钥 / kid 非法 / kty 不支持 | 启动失败 | bootstrap jwk is not a private signing JWK |
| alg 不在白名单或与 kty 不匹配 | 启动失败 | bootstrap jwk algorithm is not supported |
| 目标路径越界（root 之外） | 启动失败 | bootstrap jwk path is outside configured root |
| 已有同 kid 文件但内容不匹配 | 启动失败，不覆盖 | bootstrap jwk conflicts with existing file |
| 并发引导（另一副本已插入） | 视为成功 | signing-key bootstrap converged by another instance |
| 引导成功 | 正常启动 | signing-key bootstrap created kid=... alg=... |

### 4.6 部署拓扑与并发引导（不假设 K8s、不假设共享卷）

生产可能是单机裸进程、Docker（单容器 / Compose / Swarm）、多机多副本（共享存储或各自本地盘）、或 K8s；引导与 root 的要求必须按运行形态区分，不能默认"必须有 PVC"，更不能默认"容器就能挂卷"。

| 运行形态 | private-key-root | 引导方式 | 关键约束 |
| --- | --- | --- | --- |
| 单机裸进程 / 单容器 + 持久目录 | 本机目录或 bind mount | F3 / generated 均可 | 无并发；重启/重建后目录必须保留 |
| **Docker 单容器，无任何持久卷** | **不可用** | **不启用 managed，保持文件模式** | 容器可写层重建即丢：引导写文件后重建 = 库有 ACTIVE、文件没了 → 启动失败 |
| Docker Compose / Swarm（容器挂同一宿主机目录） | bind mount 或 named volume，**容器内路径一致** | 任一容器引导，其余 SKIPPED | 路径必须一致；UID/GID 与 0400 兼容；Swarm 可逐容器滚动替换 |
| 多机多副本 + 共享存储（NFS/CIFS/共享盘） | 所有节点同一挂载点、路径完全一致 | 任一节点引导，其余 SKIPPED 后读同一文件 | 跨节点 rename 原子性需验证（NFS 上 ATOMIC_MOVE 可能回退为非原子移动，仅引导期一次写，风险可接受） |
| 多机多副本 + 各自本地盘 | 每机同一路径 + **预先分发同一份 JWK 文件** | 首节点引导写文件/入库；其余节点 SKIPPED，但必须能读到本地已分发的同一文件（摘要与库一致） | 不分发则其余节点启动失败；分发必须在重启前完成；**禁止各节点独立生成** |
| K8s 多副本 | PVC（RWX）或每 Pod 本地盘 + 分发 | 同上述两类 | 滚动逐 Pod 替换；fsGroup/权限需与 0400 兼容 |

判断树（先定持久性，再定流程）：

    容器化部署？
    ├─ 有持久卷（bind mount / named volume / 共享存储）
    │   ├─ 单容器 → 单机单副本流程（无滚动，用端口切换或反代切换）
    │   └─ 多容器挂同一宿主目录 → 多机共享存储流程（逐容器摘流量→重启）
    └─ 无任何持久卷 → 不做 managed=true，保持文件模式
        └─ 文件模式下私钥在 jar 内，容器重建 key 不变；
           managed 模式下私钥在容器可写层，重建即丢 → 禁止启用

关键区分：**路径可配置 ≠ 持久**。Docker 可以用 `-e APOLLO_SIGNING_KEY_DIR=/app/data/signing` 注入路径，但该目录位于容器可写层，`docker rm` 或镜像升级重建即丢失；持久性只来自卷（bind mount / named volume / 共享存储）。

无卷且保持文件模式时的轮换方式：重新打包 jar（新私钥 + 旧公钥并存）→ 全量重建容器；旧 token 依赖旧公钥保留至过期。代价是无法热轮换、每次轮换都要发版。

并发引导收敛模型（共享存储或首节点已引导时）：

1. 各节点读库发现无 ACTIVE（仅并发首次启动）；
2. 唯一键 `uk_iam_sign_key_active` 收敛：先插入者成功；
3. 其余节点捕获 `DataIntegrityViolationException` → 重读 `findActive` → 若已写过自己的文件则删除孤儿；
4. 本地盘拓扑下，SKIPPED 节点不写文件，只校验本地已分发文件的 kid/摘要与库一致，不一致即启动失败（不静默覆盖）。

验收分级：

- 最低验收（必做）：单机/单副本自举；
- 多机共享存储：并发引导只产生一条 ACTIVE，其余节点加载成功；
- 多机本地盘：分发文件后所有节点加载成功；未分发时明确失败，不静默降级；
- 拓扑未确认前，不得声称"多副本自举已支持"。



### 4.7 审计、观测与文档

- 审计：复用 SIGNING_KEY_STATE_CHANGED，`actorRef = referenceHasher.reference("system")`（与管理面同一不可逆引用口径；审计关闭时为 `null`，不伪造身份）。**审计写入失败按 fail-closed 阻断启动**（Q3 裁决），错误信息明确区分"密钥已建、审计未完成"。
- 日志：只记 kid/alg/kty/来源类别与结果，不记私钥内容；路径可记（非敏感）。
- 指标：`iam.signing.key.bootstrap{result=created|skipped|disabled|failed}`（沿用 telemetry 现有 Micrometer 模式）。
- 文档权威关系（Q8 裁决）：0006 为**设计权威**、003 为**运维执行权威**、006 为**环境配置约束**；三处互相链接，重复的轮换步骤以 003 为唯一执行口径，0006 只保留设计决策与验收标准。
- 文档动作：003 增加"存量迁移"与"新环境部署"两节（分别对应 4.10/4.11）；**废止**"必须在 managed=false 维护实例完成 publish/activate"的兜底——P2 后端守卫会在文件模式拒绝写操作，引导统一走文件路径（bootstrap.jwk-file / F3）；006 修正 `apollo.*` → `spark.iam.*` 命名空间。

### 4.8 P0 明确不做

- 不做运行期密钥来源切换（managed 仍是启动期条件）；
- 不做自动轮换/到期告警（需 DDL 字段，已排除）；
- 不做"仅公钥导入/预置 RETIRED"能力；
- 不做"库空放行、启动后再人工初始化"的半启动模式（破坏 fail-closed）；
- 不提供 `delete-source` 配置项：引导源材料的删除是运维动作，按 4.10 的废止裁决执行，不在启动期自动删除。

### 4.9 classpath jwks.json 重新生成的影响（评审参考）

影响由两个变量决定：当前 managed 状态、文件投放方式。

| 场景 | 是否需要重启 | 对运行中系统的影响 | 对已签发 token 的影响 |
| --- | --- | --- | --- |
| managed=true | 否（文件不参与运行时） | 无 | 无 |
| managed=false + classpath 文件（打进 jar） | 是（重新打包/部署） | 滚动/重启窗口内密钥切换 | 取决于新文件是否保留旧公钥 |
| managed=false + 外部挂载文件（APOLLO_SIGNING_JWK_FILE 绝对路径） | 否（每次请求重读） | 替换后立即生效；必须原子替换，读到半成品会 500 | 同上 |

token 层面的具体后果：

1. 新文件只含新私钥、不含旧公钥 → 旧 access/id token 在资源服务刷新 JWKS 后立即验签失败；refresh token 是 opaque 不受影响，但用 refresh 换新 access token 会成功（新私钥签名）；BFF 会话 Cookie 不失效，但转发的 Bearer 会 401。
2. 新文件 = [新私钥, 旧公钥] → 新 token 用新 kid，旧 token 用旧公钥继续验，旧 token 到期后可移除旧公钥；这是文件模式下唯一的零中断轮换姿势。
3. 滚动部署窗口：新旧实例各持不同 jar（不同文件）→ 各实例 JWKS 不同，资源服务缓存哪份就只认哪份 → 跨实例验签失败。文件模式无法避免，只能低峰 + 双键并存 + 全量部署。
4. 多实例挂载同一外部文件：逐个替换会在窗口内造成实例间不一致；必须全量原子替换，或先做双键并存。
5. 内容校验：ManagedAuthorizationServerJwkSource 每次读取都要求 keys 非空、keys[0] 有 kid 且含私钥参数 d；生成时若顺序错（公钥在前）或字段缺失，启动/签发直接失败。
6. 安全：旧私钥一旦用于生产，重新生成后应视为废弃材料；旧 token 未过期前不要从 JWKS 移除其公钥。classpath 私钥经 2026-12-09 确认未泄露，可作为一次性迁移源（F3），但迁移后应在一个发布周期内轮换，避免长期随制品分发。
7. 与路线 3 配合：一旦 managed=true 并完成引导，classpath 文件重新生成对运行中系统零影响；它只在回退到 managed=false 时才重新成为签名源——因此回退前必须先确认该文件仍是预期密钥，否则回退即换 key。

文件模式零中断再生成步骤（供运维参考，不属本期实施范围）：

1. 生成新私钥（新 kid）；
2. 构造 keys=[新私钥, 旧公钥]（旧公钥从当前文件提取，去掉 d/p/q/dp/dq/qi）；
3. 原子替换（临时文件 + rename）并全量部署，或对外部文件全量替换；
4. 观察新签发 token 的 kid 变为新值、旧 token 仍可验；
5. 等最大 access/id token TTL（建议留 2 倍余量）过后，再发布只含新私钥的版本。

### 4.10 F3 迁移实施顺序（未泄露前提）与后续轮换

1. 发布代码（引导器支持 source=jwk-set-file），jwk-set-file 保持现状、managed 暂不变 → 零行为变化；
2. 准备 private-key-root（按 4.6 拓扑：单机本地持久目录 / 多机共享存储 / 多机本地盘+分发；绝对路径、运行用户可写）；
3. 单副本配置 managed=true + bootstrap.source=jwk-set-file 启动，验证：
   - 启动日志 bootstrap created，kid 与 classpath 文件 keys[0] 相同；
   - 库内一行 ACTIVE，private_key_location 指向 root 下文件；
   - JWKS 首键 kid 不变、公钥与切换前一致；
   - 切换前签发的 token 仍可验，新签发 token kid 不变；
4. 滚动其余副本（引导自动 SKIPPED）；
5. **一个发布周期内完成轮换**：管理面 publish 新私钥 → activate（旧键自动 RETIRED，公钥保留）；JWKS 变为"新 ACTIVE 公钥 + 旧公钥"；
6. 旧 token 全部过期后 revoke 旧键；随后按下方裁决执行"文件模式回退废止 + 私钥材料删除"。

回滚能力与文件删除（2026-12-09 用户裁决，按此执行）：

- **裁决**：classpath 私钥保留到"轮换完成且旧 token 全部过期"为止；此后废止"文件模式回退"，删除私钥材料。
- **依据**：保留期使回滚窗口与 token 生命周期对齐；保留期内 classpath 文件仍是合法回退材料（keys[0] 含私钥）；废止后 `managed=false` 不再是受支持的回退路径，回滚仅支持 `managed=true` 内部的版本/配置回滚。
- **执行顺序**（避免"配置存在但文件已删"的隐性启动失败）：
  1. 确认轮换完成、旧键已 revoke、旧 token 已全部过期；
  2. 删除 jar 内 `json/jwks.json` 的私钥材料（整文件移除，或替换为只含公钥的 JWK Set 并明确该文件不可用于文件模式）；
  3. 同步调整 `jwk-set-file` 的默认值：保留键但置空或改为显式不可用值（`@Value` 无默认值，键不能删；空值会让文件分支构造时抛 `must not be blank`，这正是废止意图）；
  4. 在 003 runbook 与部署清单登记："文件模式回退已废止，回退仅支持 managed=true 内部回滚"。
- **注意**：废止动作本身不可逆；执行前需确认没有任何环境仍依赖 `managed=false`（含本地/开发环境），否则会把这批环境一起打断。

### 4.11 新环境部署流程（环境专属密钥，不复用 classpath）

目标：全新环境不出现"多个环境共用同一把签名私钥"。终点与存量路径一致——库内 ACTIVE + root 文件，之后全部走管理面。

前置条件：

- issuer 为该环境唯一、稳定、HTTPS 地址（不得与其它环境相同，provider 按 issuer 查 ACTIVE）；
- 库已建 `sys_iam_sign_key`（以库为准，本计划不改 DDL）；
- `private-key-root` 按 4.6 拓扑准备（单机本地持久目录 / 多机共享存储 / 多机本地盘+分发 / 容器持久卷），运行用户可写；容器化时先确认卷持久且容器内路径一致，无持久卷则不适用本流程；
- 环境专属私钥文件由密钥管理系统生成并注入（`APOLLO_SIGNING_BOOTSTRAP_JWK_FILE`），权限 0400，只读挂载。

步骤：

> 若运维无法提供任何密钥文件，改用 4.12 的 `source=generated`（程序生成），其余步骤与验证项相同；前提是 private-key-root 为持久卷且多副本共享。

1. **生成环境专属密钥**：RSA 2048+（或 EC P-256），kid 建议 `iam-<env>-rs256-<yyyyMM>`，alg RS256（或 ES256），use sig；私钥 JWK 存为单文件，不入 Git、不入库、不进日志。
2. **注入 + 配置**：`managed.enabled=true`、`bootstrap.source=jwk-file`、`bootstrap.jwk-file=<绝对路径>`、`allow-classpath-source=false`（默认，不要改）。
3. **单副本启动并验证**：日志 `bootstrap created`；库内一行 ACTIVE；JWKS 首键 kid 等于该环境 kid；现场签发并验签一次；对照旧环境确认公钥不同。
4. **滚动其余副本**：引导自动 SKIPPED。
5. **回收**：引导成功后把引导文件引用从部署清单移除（副本留在 KMS）；该环境无历史 token，无需保留旧公钥。
6. **进入常规运维**：后续轮换全部走管理面 `publish`→`activate`→`revoke`，不再动文件。
关键约束与反例：

- **禁止**新环境开启 `allow-classpath-source=true`：那会复用制品内私钥，导致各环境 kid/公钥相同、token 可跨环境互验。issuer 不同只能挡住部分场景（签名仍可验），不能作为隔离手段。
- 误用后的表现与纠正：多个环境 JWKS 首键 kid 相同 → 立即按"发布新键→激活→revoke 旧键"纠正，并评估已签发 token 的影响面。
- dev/local 也应各自独立密钥：避免"本地签出的 token 在测试环境可验"的错觉与排查干扰。
- 与存量路径对照：

| 维度 | 存量环境（4.10） | 新环境（4.11） |
| --- | --- | --- |
| 引导源 | classpath 的 jwk-set-file（需 allow-classpath-source=true） | 环境专属 jwk-file |
| 是否复用制品内私钥 | 是（一次性，迁移后轮换） | 否 |
| 是否有历史 token | 有，需保留旧公钥直到过期 | 无 |
| 切换影响 | 零中断（同 kid/公钥） | 首次启动即新密钥，无影响对象 |
| 轮换时点 | 一个发布周期内 | 无强制，按常规周期 |

### 4.12 程序生成引导（source=generated，2026-12-09 用户确认可行）

适用：运维无法预置任何密钥材料，但部署模板能提供**持久**的 `private-key-root` 的环境。它解决"不需要预置材料"，不解决"持久化"与"多副本共享"。

三个硬前提（缺一不可）：

1. `private-key-root` 是持久目录（PVC 或宿主持久盘）——私钥只在文件里，库里只有路径与摘要，无法从库重建；非持久则重启即换 key、旧 token 全废；
2. 按 4.6 拓扑：多机必须共享存储，或每机同一路径 + 预先分发同一份文件——各节点独立本地盘且不分发时，后插入者冲突后重读库里 ACTIVE 记录的路径，但本地没有该文件 → 加载失败；
3. 库与 root 同生命周期备份——恢复时二者不一致会导致"库有键、文件没有"或相反。

触发与流程：

- **只在显式 `source=generated` 时生成**；`auto` 永不生成（避免配置失误变成静默换 key）；
- 流程复用 4.3：库空 → 生成（KeyPairGenerator，RSA 2048 或 EC P-256）→ 预检 → store → 插库 ACTIVE → 审计 `reason=BOOTSTRAP_GENERATED`；
- 并发：两副本各生成不同 kid，先插入者成功；冲突方重读 `findActive(issuer, 自己算法)`，确认存在后**删除自己刚写的文件**再加载对方的键，判并发成功；重读不存在则抛出；
- kid：`<kid-prefix>-<yyyyMMddHHmmss>`，匹配 `[A-Za-z0-9._-]{1,128}`；`kid-prefix` 默认含环境标识，便于环境隔离审计。

配置示例（仅新环境）：

    spark:
      iam:
        authorization-server:
          signing-key:
            managed:
              enabled: true
              private-key-root: ${APOLLO_SIGNING_KEY_DIR:/var/lib/iam/signing}
            bootstrap:
              source: generated
              generated:
                algorithm: RS256
                key-size: 2048
                kid-prefix: iam-${APOLLO_ENV_NAME:prod}

边界与禁止：

- **前期不启用**：generated 依赖 `managed=true`，属第 9 节阶段 3；存量生产仍用文件模式，不涉及本项；
- 合规要求密钥必须来自 HSM/KMS 的环境**禁用** generated，改走 `jwk-file`；
- 启动日志打印一次 WARN："generated 引导生成的密钥仅在 private-key-root 持久时有效，请确认卷与备份策略"；
- 轮换：本期不提供"管理面生成新键"端点，generated 环境的轮换仍需外部材料；管理面 generate 端点列入 P2 评估（权限更高，需单独评审与更强 step-up）；
- 灾备：库有 ACTIVE 但文件丢失时保持现有 fail-closed，不尝试重新生成（重新生成会换 key，等于静默破坏既有 token）。

## 5. P1 设计：多节点运行期收敛（建议同批或紧随）

### 5.1 变更令牌（廉价短路）

新增仓储方法（不改表）：

    // IamSignKeyRepository / Impl
    Map<String, Object> selectChangeToken(String issuer);
    // SELECT COUNT(*) AS cnt, MAX(updated_at) AS latest FROM sys_iam_sign_key WHERE issuer = ?

用 MyBatis-Plus selectMaps 聚合，MySQL/PostgreSQL 通用；令牌不变则整轮跳过，避免每分钟读私钥文件。

### 5.2 收敛器

新增 iam/authorization/infrastructure/job/SigningKeyRefreshScheduler.java：

    @Scheduled(fixedDelayString = "${spark.iam.authorization-server.signing-key.refresh.interval-millis:60000}",
               initialDelayString = "${spark.iam.authorization-server.signing-key.refresh.initial-delay-millis:30000}")
    converge():
      provider = objectProvider.getIfAvailable()   // managed=false 时为 null → 直接返回
      if !reentry.compareAndSet(false, true) → 返回（防重入）
      token = repository.selectChangeToken(issuer)
      if token equals lastToken → skipped++；返回
      try provider.refresh(); lastToken = token; success++
      catch → failure++、只记 lastRefreshError + WARN（不推进 token，下轮重试）
      finally reentry.set(false)

失败语义：不替换快照（refresh() 先完整校验再原子替换），签名能力继续用旧键。

### 5.3 手动收敛端点

POST /admin/platform/signing-keys/runtime-refresh，@AdminPermission("platform:admin")，返回：

    { "refreshed": true, "activeKid": "...", "keyCount": 2, "lastRefreshError": null }

无状态变更，不写审计，记 INFO 日志（操作人 opaque 引用 + 结果）。managed=false 时返回 refreshed=false 而非 500。

### 5.4 afterCommit 语义（2026-12-09 裁决）

现状：refreshRuntimeAfterCommit 中 provider.refresh() 抛异常会冒到 afterCommit → 管理请求 500，但事务已提交（003 runbook 明确"不是可重试的普通请求错误"）。

**裁决：选 B（收口）。** `IamSignKeyServiceImpl.refreshRuntimeAfterCommit` 包 try/catch：提交后刷新失败不改变业务结果，管理请求返回 200，响应体增加 `runtimeRefresh:{refreshed,lastRefreshError}`；前端提示"本节点运行时刷新未完成，可手动触发 runtime-refresh"；契约测试固定该字段；003 runbook 同步"activate 成功即状态已提交"。

理由：与"事务已提交"的事实一致，避免客户端把已生效的变更当成失败重放；P1 的定时收敛会兜底本节点失败，500 不再提供额外价值。

### 5.5 配置与观测

| 键 | 默认 | 含义 |
| --- | --- | --- |
| ...signing-key.refresh.enabled | false（灰度后再开） | 是否装配收敛器 |
| ...signing-key.refresh.interval-millis | 60000 | 轮询间隔 |
| ...signing-key.refresh.initial-delay-millis | 30000 | 首次延迟 |

观测：refresh.success/failure/skipped 计数器 + lastRefreshError 端点返回。

> **裁决（2026-12-09）：沿用先例。** `fixedDelayString`/`initialDelayString` 占位符指向新配置键，与 `SecurityAuditOutboxPoller` 等存量实现一致；严格合规改造（properties 绑定 + 编程式 `TaskScheduler` 注册）列为后续，不阻塞本期。实现时在 properties 中声明同名字段，保证配置可发现、可文档化。

## 6. P2 设计：防误操作（随计划触发后实施）

1. **入库强校验**：publish 增加 alg 白名单与 alg/kty 组合校验、use=sig 校验；与 P0 引导共用同一个校验器（避免两处规则漂移）。
2. **模式门控（当前页面已知缺陷，随本计划实施）**：
   - 后端新增只读查询 `GET /admin/platform/signing-keys/runtime-status`，返回 `{ keyMode, managedEnabled, runtimeSource: file|database, writable, activeKid }`（不含任何密钥材料）；
   - 前端按 `writable` 门控：`managed=false` 时隐藏"发布签名密钥"与行内激活/退役/撤销（当前是第 15 行无条件渲染），顶部横幅提示"当前为文件模式，管理面密钥操作不影响运行时"；
   - 后端守卫（与前端同批）：`managed=false` 时四个写操作返回 409 `SIGNING_KEY_MANAGEMENT_UNAVAILABLE`，防止绕过 UI 直接调接口；
   - 连带调整：后端守卫会阻断"managed=false 维护实例 publish/activate"的引导兜底，003 的该路径改为"引导文件（bootstrap.jwk-file）/ F3"，不再依赖文件模式下的管理面写操作；
   - 该项**跟随本计划**：只在触发后按 P2 排期实施，不提前独立上线——避免文件模式期间引入未验证的接口与守卫，也避免与 003 兜底路径形成半成品状态。
3. **敏感操作**：对 SIGNING_KEY_PUBLISH/ACTIVATE/RETIRE/REVOKE 强制 step-up（可仅对这些场景开启，不必全量打开 sensitive-operation）；需先解决 055 中标注的缺陷。

## 7. 改动清单

### P0（已实施，2026-12-10）

| 文件（工作区根相对） | 改动 |
| --- | --- |
| .../infrastructure/security/SigningKeyBootstrapProperties.java | 新增配置类：source（auto/jwk-file/jwk-set-file/generated）、jwk-file、allow-classpath-source、generated.*、reason-code |
| .../infrastructure/security/SigningKeyBootstrapper.java | 新增引导器：源解析（含 classpath 与 generated）、JWK 校验、provider 同级预检、落盘、入库、并发幂等、审计 |
| .../infrastructure/security/SigningKeyGenerator.java（新增，命名待评审） | 程序生成 RSA/EC JWK（kid/alg/use/长度），仅被 generated 引导使用；复用 KeyPairGenerator，不引入新依赖 |
| .../infrastructure/security/SigningKeyMaterialValidator.java（新增，命名待评审） | 预检与 provider 共用的唯一校验器（root 归一化/路径前缀/摘要/kid/kty/alg/use）；P2 的 publish 强校验复用同一实现，避免规则漂移 |
| .../infrastructure/config/ApolloSigningKeyConfiguration.java | DB provider 工厂：注入 `ResourceLoader` 与 `ObjectProvider`（审计发布器/引用哈希器），先引导再构造 provider |
| .../infrastructure/security/DatabaseManagedSigningKeyProvider.java | 错误文案增强（指出引导出口）；校验逻辑改为调用共用 validator，行为不变 |
| .../infrastructure/security/ManagedSigningKeyFileStore.java | 区分"文件不存在"与"内容不匹配"的异常类型；落盘后 best-effort 设置 0400 权限（非 POSIX 文件系统记 WARN，F5） |
| spark/spark-iam-server/docs/implementation-plans/003-spark-iam-productization-kt1-signing-key-runbook-20260815.md | 增加"存量迁移（4.10）"与"新环境部署（4.11）"两节，原流程降级为兜底 |
| spark/spark-iam-server/docs/implementation-plans/006-spark-iam-production-key-and-issuer.md | 修正 apollo.* 命名空间 |
| iam-deploy/spark-iam-server/{local,dev,prod}/spark-user-iam.yaml | 增加 bootstrap 段：存量环境 source=auto + allow-classpath-source=true；新环境 source=jwk-file + jwk-file（默认不开启 classpath 源） |
| 测试 | 见第 8 节 |

### P1（已实施，2026-12-10）

| 文件 | 改动 |
| --- | --- |
| .../domain/repository/IamSignKeyRepository.java、.../infrastructure/repository/IamSignKeyRepositoryImpl.java | selectChangeToken |
| .../infrastructure/job/SigningKeyRefreshScheduler.java | 新增收敛器 |
| .../application/service/IamSignKeyServiceImpl.java | afterCommit 语义（按 5.4 裁决） |
| .../interfaces/IamSignKeyController.java | runtime-refresh 端点 |
| .../application/model/* | 响应模型 |
| spark/spark-user-web/src/api/signing-key.ts、views/.../signing-key/index.vue | 刷新状态展示（可选） |
| 测试 | 见第 8 节 |

### P2（随计划触发后实施）

| 文件 | 改动 |
| --- | --- |
| .../interfaces/IamSignKeyController.java | 新增 `GET /admin/platform/signing-keys/runtime-status`（只读）；四个写操作在 `managed=false` 时返回 409 `SIGNING_KEY_MANAGEMENT_UNAVAILABLE` |
| .../application/service/IamSignKeyServiceImpl.java | 文件模式写操作守卫（或独立 ModeGuard 组件，避免散落判断） |
| .../application/model/* | runtime-status 响应模型（keyMode/managedEnabled/runtimeSource/writable/activeKid） |
| spark/spark-user-web/src/api/signing-key.ts | runtimeStatus 查询 |
| spark/spark-user-web/src/views/platform-management/config/signing-key/index.vue | 按 writable 隐藏"发布"与行内写操作，顶部模式横幅 |
| 测试 | 契约：managed=false 四个写操作 409、runtime-status 字段；前端：writable=false 时按钮不渲染 |

## 8. 测试计划

### P0

- 单元（SigningKeyBootstrapperTest）：
  - 库内已有 ACTIVE → SKIPPED，且 verify(repository, never()).save(...)；
  - 无 ACTIVE + 无引导文件 → 返回 DISABLED（上层抛启动异常）；
  - 引导文件不存在/空/非私钥/kid 非法 → 明确异常，且不写库不写文件；
  - alg 不在白名单、alg 与 kty 不匹配 → 拒绝；
  - 正常引导 → 文件落盘（inspect 可读、摘要一致）+ 库内一行 ACTIVE + 审计一条；
  - 已有同 kid 文件且内容一致 → 复用不重写；内容不一致 → 失败不覆盖；
  - 并发：文件已存在 + 库插入唯一键冲突 → 重读确认后判成功；
  - F3：source=jwk-set-file 且 classpath 资源可读 → 取 keys[0] 成功导入，落盘内容与源私钥等价（公钥一致）；
  - F3：keys[0] 为公钥（无 d）或 keys 为空 → 失败且不写库；
  - auto 判定：jwk-file 非空时优先用它（不再读 classpath）；jwk-file 为空且 allow-classpath-source=false → DISABLED（不读 classpath）；allow-classpath-source=true → 读 classpath 源；
  - 预检：root 越界/摘要不可算/元数据不一致 → 不写文件、不写库（断言 store 与 save 均未被调用）；
  - 审计失败：publisher 抛异常 → 启动失败，且库内 ACTIVE 保留（不静默回滚，错误信息含"审计失败"）；
  - 并发：捕获 `DataIntegrityViolationException` 后重读，kid 与状态吻合 → 判成功；重读结果 kid 不吻合 → 抛出（不误判）；
  - 权限：store 落盘后文件权限为 0400（POSIX 环境断言；非 POSIX 跳过）；
  - generated：source=generated 且库空 → 生成、落盘、入库、审计，公钥可用于验签；
  - auto 不生成：库空 + auto + 无 jwk-file + 未开 allow-classpath → DISABLED，且断言生成器从未被调用；
  - generated 并发：两实例各生成不同 kid，冲突方重读后删除自己文件并加载对方键，最终一条 ACTIVE；
  - 阶段 0 回归：managed=false 上下文不含引导器与 DB provider，且生成器/ `store` 调用次数为 0。
- 装配（ApolloSigningKeyConfigurationTest 扩展）：
  - managed=true + 无 ACTIVE + 无引导文件 → 上下文启动失败（断言异常文案含引导指引）；
  - managed=true + 引导文件 → 启动成功，AuthorizationServerJwkSource.jwkSet().keys().get(0).keyId() 等于引导 kid；
  - managed=false → 引导器不生效（不装配 DB provider）。
- 回归：ManagedSigningKeyFileStoreTest、DatabaseManagedSigningKeyProviderTest 不回归。

### P1

- 令牌相同 → 跳过（verify(refresh, never())）；令牌变化 → 一次 refresh；refresh 抛异常 → 令牌不推进、快照仍为旧值；
- 防重入：并发触发只有一次执行；
- 并发压测（关键）：N 线程持续 jwkSet() + 1 线程反复 refresh()，断言无异常、每次返回完整快照、无死锁；
- 契约：runtime-refresh 无权限 403；managed=false 返回 refreshed=false；
- 双实例集成（必做，Q7）：两个进程连同一库与同一 root 同时启动引导，断言只产生一条 ACTIVE、一个文件、无覆盖；A 激活后 B 在不超过 2 个周期内收敛，JWKS 首位 kid 一致。

### 验证命令

    mvn -pl authorization-server -am test
    mvn -pl :spark-user-web test    # 若动前端

## 9. 分阶段启用与回滚（前期不启用管理能力）

### 当前态（2026-12-10 更新：阶段 0 与 P1 已实施，阶段 1–3 待触发条件逐项核验后执行）

生产继续 `managed.enabled=false`；第 9 节的阶段 1–3 在触发条件满足前不执行。

理由：当前容器化部署无法保证 `private-key-root` 持久（可能无挂载、无卷），而 managed 依赖持久目录——此时启用只会把"重启换 key、旧 token 全废"的风险带进生产。

但**允许一次性把 classpath 的 jwks.json 迁移为外部挂载文件**（仍是文件模式，见下节）：它不需要可写持久目录，只需一个只读挂载，收益是私钥离开制品、轮换可热替换。

触发条件（全部满足才进入阶段 1）：

1. 能提供 `private-key-root` 的持久存储：宿主持久目录 / bind mount / named volume / 共享存储，且多实例路径一致，或可分发同一文件；
2. 具备逐实例摘流量能力（LB / 反代 / DNS），或业务接受单机停服窗口；
3. 库表 `sys_iam_sign_key` 已就绪（以库为准；2026-12-10 用户确认生产已建表），issuer 固定且未变；
4. 阶段 0 代码已在目标环境发布并观察一个业务窗口（登录、签发、验签均正常）。

### 文件模式长期运维要求（当前生效）

1. **制品保护**：未迁移前私钥随 jar 分发，制品仓库、镜像仓库、构建缓存权限收紧；构建产物中的 `json/jwks.json` 视为生产敏感物。**迁移为外部挂载后，从制品删除私钥材料**（保留一个发布周期作回滚备份）。
2. **指纹校验**：发布检查单记录当前生效的 `jwks.json`（classpath 或挂载路径）的 SHA-256 与首键 `kid`；每次发版/替换前核对，防止误替换或构建漂移。
3. **轮换**：未迁移时只能重新打包（新私钥 + 旧公钥并存）→ 全量重建实例；**迁移后改为原子替换挂载文件**（见下节），无需发版。旧公钥保留到最大 token TTL（建议 2 倍余量）；旧私钥视为废弃。
4. **同环境同镜像**：未迁移时，滚动升级期间禁止更换 key（所有实例必须一致），否则跨实例验签失败。
5. **启动失败不兜底**：文件缺失、首键无私钥、损坏 → 保持现有 fail-closed，不要用 generated 或临时密钥兜底。
6. **开关保持关闭**：`managed`、`bootstrap.*`、`allow-classpath-source` 均不配置；发布单与部署清单写明"文件模式，未启用受管密钥"。

### 一次性迁移为外部挂载文件（文件模式内升级，2026-12-09 允许）

目标：把私钥从 jar 内 classpath 移到部署方控制的挂载文件，**仍保持 `managed.enabled=false`**，不改代码、不引入 DB 依赖。

收益：私钥不再随制品分发；文件分支每次请求重读，替换挂载文件可热生效，轮换不再必须重新打包；不需要 `private-key-root`（只读挂载即可）。

迁移步骤（一次性、无痕）：

1. **直接复制本服务制品内的 `json/jwks.json` 原文件**（JWK Set 结构、含私钥键），不重新生成、不拆成单键、不重新序列化；放到宿主目录或 Secret，权限 0400。校验：与 jar 内文件 SHA-256 完全一致、首键 `kid` 一致。
2. 以**目录方式**挂载到容器（不要单文件绑定），注入 `APOLLO_SIGNING_JWK_FILE=<容器内绝对路径>`；

> **格式区别（易混）**：外部挂载的 `jwk-set-file` 是 **JWK Set**（`{"keys":[...]}`，与 classpath 格式相同，直接复制即可）；DB 引导的 `bootstrap.jwk-file` 是 **单键 JWK**。迁移时不要做格式转换——改变文件形态可能丢字段（`use`/`alg`）或改变 kid，等价于换 key。
3. 逐节点重启（唯一一次重启）；因文件内容与 jar 内一致，kid/公钥不变，旧 token 继续可验；
4. 验证：启动正常、JWKS 首键 kid 与迁移前一致、新签发 token kid 不变、旧 token 仍可验、登录闭环；
5. classpath 文件保留一个发布周期作回滚备份，之后从制品删除。

必须避开的坑：

- **Docker 单文件 bind mount**：`-v /host/jwks.json:/app/jwks.json` 绑定的是 inode，宿主上替换文件后容器内仍读旧 inode，热替换失效（必须重启容器）。用**目录挂载** `-v /host/secrets:/app/secrets:ro`，替换目录内文件即可生效。
- **K8s Secret/ConfigMap 目录挂载**：kubelet 通过 symlink 原子切换，应用每次读会看到新内容，但更新有分钟级延迟，不是即时。
- **只读挂载**：`:ro` / `readOnly: true`，避免运行期误改；权限 0400。
- **原子替换**：热替换用临时文件 + rename（同一文件系统），避免读到半成品（文件分支每次请求重读，半成品会 500）。
- **多实例**：共享挂载天然一致；独立挂载时逐节点替换，窗口内不一致——新文件保留旧公钥（双键并存）即可兼容。
- **配置形态**：`jwk-set-file: ${APOLLO_SIGNING_JWK_FILE:classpath:json/jwks.json}` 已支持，只注入环境变量，不改代码。

轮换（迁移后，无需发版）：

1. 新私钥放 keys[0]，旧公钥追加在 keys[1..]；
2. 原子替换挂载目录内的文件；
3. 各实例下一次签发/验签即用新内容（共享挂载），观察 kid 变化；
4. 旧 token 过期后移除旧公钥。

回滚：去掉 `APOLLO_SIGNING_JWK_FILE` 或指回 classpath（保留期内）；迁移不涉及 DB，回滚无密钥变化。

不支持：单文件 bind mount 的热替换（会退化为重启级轮换）。

### 阶段 0（已完成，2026-12-10）：只上代码，不启用管理能力（生产零行为变化）

原则：**代码上线与开关开启必须解耦**。生产当前是 `managed.enabled=false` + `classpath:json/jwks.json`，阶段 0 保持一字不改。

三不改：

1. 不改 `managed.enabled`（保持 false）；
2. 不改 `key-mode`（保持 provided）与 `jwk-set-file`（保持 `classpath:json/jwks.json`）；
3. 不删/不替换 classpath 的 jwks.json。

阶段 0 验收（已全部满足，2026-12-10 本地实测）：

- [x] 现有测试全绿，含 ApolloSigningKeyConfigurationTest 的 managed=false 用例；
- [x] 启动日志无任何 bootstrap 相关行；
- [x] `/.well-known/jwks.json` 首键 kid 与改造前一致；
- [x] 现场签发 token 的 kid 与改造前一致；
- [x] `sys_iam_sign_key` 无新增行（若表存在）。

发布单必须写明：**本次不含 `managed.enabled=true`、不含任何 bootstrap 配置生效、不含材料删除**。

### 阶段 1：无痕切换（按拓扑执行）

**无痕的定义**：不换 key、不使已签发 token 失效、用户不重新登录。成立前提是库内 ACTIVE 与当前文件是同一把（F3），且滚动期间新旧节点并存时 JWKS 输出等价。

前置条件（全部满足才可开始）：

1. 阶段 0 已上线并观察一个业务窗口（登录、签发、验签均正常）；
2. 库表存在；`private-key-root` 按 4.6 的拓扑准备好（单机本地持久目录 / 多机共享存储 / 多机本地盘 + 分发 / 容器挂载持久卷）；**容器化时先确认卷是否持久，无卷则不做 managed**；
3. issuer 未变，且与文件模式当前实际签发的 `iss` 一致；
4. 已采集基线：当前 JWKS 规范化 JSON 的 SHA-256、首键 kid、一个已签发 token 样本、登录成功率。

按拓扑执行：

| 拓扑 | 无痕做法 | 注意 |
| --- | --- | --- |
| 单机单副本 | 低峰摘除上游流量（LB/网关下线）→ 改配置重启 → 通过检查点 → 放回 | 无法滚动；不能摘流量时只能接受秒级中断，需业务确认 |
| Docker 单容器（有持久卷） | 新容器先起在备用端口/备用 service → 反代切 upstream → 验证 → 停旧容器 | 无编排滚动；bind mount / named volume 必须持久；容器内路径需一致 |
| Docker 单容器（无持久卷） | **不做 managed=true**，保持文件模式；轮换走重新打包 + 全量重建 | 容器可写层非持久，引导后重建会丢私钥；此形态下无痕=不换 jar 内 key |
| Docker Compose / Swarm（共享宿主目录） | 逐容器：反代摘该容器 → 重启 → 检查点 → 放回；Swarm 用滚动更新 | 容器内路径一致；UID/GID 与 0400 兼容 |
| 多机多副本（共享存储） | 逐节点：摘该节点流量 → 改配置重启 → 检查点 → 放回；首节点完成引导，其余 SKIPPED | 节点间 root 路径必须完全一致 |
| 多机多副本（本地盘） | 先在**每个节点**分发同一份 JWK 文件并校验摘要 → 再逐节点重启 | 未分发前不要改 managed=true，否则其余节点启动失败 |
| K8s 多副本 | 默认滚动（建议 maxUnavailable=0）；首 Pod 引导，其余 SKIPPED | 观察 readiness 与 JWKS 后再继续 |

引导源形态：

- `jwk-set-file` 是 classpath：需 `allow-classpath-source=true`；
- `jwk-set-file` 是外部绝对路径：`allow-classpath-source` 保持 false。

每个节点的检查点（全部通过才放流量/继续）：

1. 启动日志：`bootstrap created`（仅首节点）或 `skipped`（其余）；
2. 库：仅一条 ACTIVE；
3. JWKS 规范化 JSON 与基线一致（kid 与公钥指纹相同；允许字段顺序差异）；
4. 新签发 token 的 kid 与基线一致；用切换前的 token 调用一次受保护接口仍通过；
5. 登录闭环：完整走一次授权码 + PKCE 换取 token。

全量后观察一个业务窗口：登录成功率、401/403 比例、资源服务验签失败告警、JWKS 请求成功率无异常；库内 ACTIVE 仍唯一。

回滚点：任一检查点失败 → 该节点改回 `managed=false` 重启（同一把 key，无痕回退）；若引导失败导致节点起不来，在摘流量状态下业务无感，修复后重试。

边界：本流程只保证"不换 key、不使 token 失效"；单机无法滚动、引导失败导致发版卡住，属于"业务无感但发版暂停"，不视为无痕失败。



### 阶段 2：生产迁移 + 轮换 + 废止

按 4.10 执行。废止动作（删私钥、改默认值）必须等所有环境迁移完成，且绝不在此前仍使用 `managed=false` 的环境执行。

### 阶段 3：新环境

按 4.11；无法预置密钥材料时使用 `generated`（4.12），仅作用于新环境，不影响存量。

### 回滚（按阶段）

- **阶段 0**：回滚=回滚代码，配置未动，密钥不受影响；
- **阶段 1/2（废止前）**：F3 迁移后文件与库是同一把密钥，可退回 `managed=false` 且不换 key、旧 token 仍可验；
- **阶段 2 废止后**：只支持 `managed=true` 内部回滚（版本回退 / 数据库恢复）；
- **阶段 3**：新环境无历史 token，回滚即重新引导。



## 10. 验收清单（触发实施后勾选；当前暂缓）

- [x] P0：managed=true + 库为空 + 无引导文件 → 启动失败且文案含两条出路
- [x] P0：managed=true + 库为空 + 有引导文件 → 启动成功，JWKS/audit/库三方一致
- [x] P0：managed=false 行为完全不变（既有测试全绿；2026-12-10 本地 local 启动实测）
- [x] P0：多副本并发引导只产生一条 ACTIVE、一个文件、不覆盖（2026-12-10 本地双实例真库集成：8702/8703 同时启动，A created / B skipped，root 单文件，JWKS 一致）
- [x] P0：引导失败不写库、不残留半成品文件
- [x] P0：003/006 文档已同步，apollo.* 命名空间已纠正
- [x] P1：令牌短路生效（无变更时不读文件；SigningKeyRefreshSchedulerTest）
- [x] P1：激活后其它节点不超过 2 个周期收敛（同上集成：interval=5s 下两实例 ≤3 个周期 JWKS 首键切换，双键并存，新签发 token 使用新 kid）
- [x] P1：refresh 失败保留旧快照，登录不受影响（失败重试与快照保留单测覆盖）
- [x] P0-F3：切换前后 `kid` 与公钥完全一致，切换前签发的 token 仍可验
- [x] P0-F3：引导落盘文件通过 `inspect` 校验（kid/kty/alg/摘要一致）
- [x] P0-F3：轮换后 JWKS 为"新 ACTIVE 公钥 + 旧公钥"，旧 token 仍可验
- [ ] P0-F3：废止动作执行后 `managed=false` 明确不可用，发布单与 003 runbook 已登记（待阶段 2）
- [x] P0-新环境：默认配置（allow-classpath-source=false）下不读 classpath 源，未注入 jwk-file 时启动失败且文案给出两条出路
- [x] P0-新环境：新环境引导后 JWKS 公钥与存量环境不同（环境隔离断言）
- [x] 阶段 0：生产配置一字不改（managed=false、jwk-set-file 不变、未发布 bootstrap 配置），JWKS kid/启动日志/`sys_iam_sign_key` 与改造前一致
- [x] P0-新环境：部署清单未开启 allow-classpath-source，且已在 003 中登记为禁止项
- [x] P0-generated：`source=generated` 且 root 持久 → 生成并启动；`auto` 不生成；并发只产生一条 ACTIVE
- [x] 阶段 1：切换后 JWKS 规范化 JSON 与基线一致（kid/公钥指纹），新签发 token 的 kid 与基线一致（双实例集成实测）
- [x] 阶段 1：切换前的 token 在切换后仍能通过受保护接口；登录闭环无重新登录（双实例集成实测）
- [ ] 阶段 1：全量后一个业务窗口内无新增验签失败/401 异常（待生产执行）
- [x] 回归：mvn -pl authorization-server -am test 全绿（2475 tests，2026-12-10 P1 批次实测）
- [x] 无 DDL 变更（selectChangeToken 仅聚合查询）

## 11. 风险与开放问题（请评审裁决）

1. **部署拓扑待确认**（2026-12-09 补充：生产不一定是 K8s，不一定多副本同机）：按 4.6 拓扑矩阵验收——单机/单副本必做；多机需确认是"共享存储"还是"本地盘 + 分发"，两者都支持但操作不同；拓扑未确认前不得声称多副本自举已支持。
2. **引导 actor 约定**（已裁决，Q2）：`actorRef=referenceHasher.reference("system")`，审计关闭时 `null`；不引入明文 `SYSTEM` 常量。
3. **引导密钥留存与废止**（已裁决）：classpath 私钥保留到轮换完成且旧 token 过期，随后废止文件模式回退并删除私钥材料，步骤见 4.10；`delete-source` 配置项不再需要，改为由运维裁决动作执行。
4. **轮换时限**（已裁决）：F3 迁移后一个发布周期内完成轮换，取代原先的 24h 口径；不引入自动提醒（本期不做），由发布单跟踪。
5. **afterCommit 语义**（已裁决）：选 B，提交后刷新失败不改变业务结果，见 5.4。
6. **@Scheduled 占位符**（已裁决）：沿用先例（fixedDelayString 占位符），严格合规改造列为后续，见 5.5。
7. **P1 是否同批发布**：P0 与 P1 已同批实施（2026-12-10），多副本收敛能力随代码就绪，灰度开启 `refresh.enabled` 即生效。
8. **issuer 变更**：provider 与引导都用 spark-iam.authorization-server.issuer，issuer 一旦变更，库内历史密钥全部失效（查不到 ACTIVE）→ 需在运维文档写明"改 issuer = 重新引导 + 全量重签 token"。
9. **环境隔离**（新增）：新环境若误开 `allow-classpath-source=true`，会复用制品内私钥，导致跨环境公钥相同、token 可互验；部署检查清单需把该开关列为"新环境禁止项"，并在 003 中登记反例与纠正流程。
10. **候选 ADR**（已落）：ADR 0019 已创建，记录引导期装配副作用、文件模式退役时点、无痕判定基准与拓扑约束。
11. **Docker 无持久卷**（新增）：容器可写层不是持久存储，`docker rm`/镜像升级重建即丢。此形态下禁止 `managed=true`；保持文件模式（私钥在 jar 内，重建 key 不变），轮换只能重新打包 + 全量重建。
12. **容器内路径一致性**（新增）：多容器共享同一宿主机目录时，容器内挂载点必须完全相同（库里的 `private_key_location` 是容器内绝对路径），否则另一容器找不到文件。
13. **generated 依赖持久卷**（新增）：程序生成不解决持久性。若 `private-key-root` 非持久，重启即换 key、旧 token 全废；部署检查必须确认 PVC/持久盘，且库与 root 同备份。不满足时该环境禁用 generated。
14. **阶段 0 误开管理能力**（新增）：代码上线与开关开启解耦；发布单强制写明"不含 managed.enabled=true、不含 bootstrap 配置"。若阶段 0 误开，等价于在生产做密钥迁移，必须按 4.10 全流程验证，不得直接全量。
15. **合规环境**（新增）：要求密钥来自 HSM/KMS 的客户禁用 generated，只能走 `jwk-file`。
16. **单文件 bind mount 热替换失效**（新增，外部挂载迁移的关键坑）：`-v /host/jwks.json:/app/jwks.json` 绑定 inode，宿主替换文件后容器内仍读旧内容；必须挂**目录**。否则"迁移后热轮换"不成立，退化为重启级轮换。
17. **Secret/ConfigMap 更新延迟**（新增）：K8s 目录挂载通过 symlink 原子切换，更新有分钟级延迟；热轮换后各 Pod 生效时间不同，需按"双键并存 + 观察 kid 变化"验收，不能假设即时一致。
18. **启动期写库依赖静态上下文**（2026-12-10 集成新发现，已修复）：装配期引导早于 SpringContextUtils 静态上下文绑定时，sparkzxl-mybatis MetaDataHandler 的 UidGenerator 懒取抛 NPE；已由 ApolloSigningKeyConfiguration 实现 ApplicationContextAware 幂等预绑定解决。
19. **协议面表的租户拦截豁免**（2026-12-10 集成新发现；2026-12-12 修正口径）：sys_iam_sign_key 无 tenant_id 列，租户拦截豁免的权威机制是 bootstrap-mybatis.yaml 的 mybatis-plus.data.ignore-table（该表自仓库初始化提交即在清单中），Mapper 不声明 @InterceptorIgnore(tenantLine)——当初集成时冗余补加的类级注解已于 2026-12-12 移除。新增同类协议面全局表：登记 ignore-table（带管理入口的还需同步 GlobalTableRegistry 与 GlobalTableRegistryArchitectureTest），不用注解豁免。

## 12. 修订记录

- 2026-12-09 首版（pending 0006）：基于当日对 ApolloSigningKeyConfiguration、DatabaseManagedSigningKeyProvider、ManagedSigningKeyFileStore、IamSignKeyServiceImpl、管理面与前端、启动期 metadata 装配链路的源码核对；确定路线 C（代码化 bootstrap）为 P0 主线，P1 收敛、P2 防误操作分期；DDL 按用户裁决不在范围。
- 2026-12-09 二次修订：新增 4.1.1（与 classpath 文件共存策略 F1/F2/F3）与 4.9（classpath jwks.json 再生成影响矩阵与零中断轮换步骤）；4.1 增加 bootstrap.source 引导源配置，4.3 增加 jwk-set-file 引导分支，用于在保留 classpath 文件的前提下启用路线 C。
- 2026-12-09 三次修订：用户确认 classpath 私钥**实际未泄露**，F3 调整为首选迁移路径（F2 降为保守选择）；4.1.1 补充源/落盘目标的 classpath 判定与 source/jwk-file 互斥校验；新增 4.10（F3 实施顺序、后续轮换、回滚能力与私钥删除的裁决点）；4.9 第 6 条同步该前提。
- 2026-12-09 四次修订（用户裁决落地）：固化"一个发布周期内轮换 + 淘汰文件模式回退 + 删除私钥材料"；4.10 由待裁决改为执行步骤；第 9 节发布顺序改为 F3 主路径、回滚章节区分废止前后；第 10 节增加 4 条 F3 专项验收；风险 3/4 更新为已裁决口径。
- 2026-12-09 五次修订（grill 结论 Q1–Q8 落地）：4.1 配置改为 source=auto + allow-classpath-source（默认 false）、删除 delete-source；新增 4.1.1 双路径与环境隔离、4.11 新环境部署流程；4.3 增加 auto 判定、provider 同级预检、并发异常捕获、审计 actor 口径与 fail-closed；4.4 装配改为 ObjectProvider + ResourceLoader；4.6 多副本改两级验收；4.7 审计与文档权威关系收口；新增共用校验器与权限 0400 处置；第 8/9/10 节补测试、新环境部署与验收；风险 1/2 改为已裁决，新增 9/10。
- 2026-12-09 六次修订（用户裁决）：①新增 4.12 程序生成引导（source=generated，仅新环境、仅 managed=true 后可用，auto 不生成）；②第 9 节改为四阶段启用，明确"阶段 0 只上代码、生产配置一字不改"，并给出 managed=false 下的零影响分支证据；③补 generated 配置、测试、验收与三条风险（持久卷、阶段 0 误开、合规环境）。
- 2026-12-09 七次修订（用户补充部署拓扑）：4.6 由"必须共享卷"改写为拓扑矩阵（单机 / 多机共享存储 / 多机本地盘+分发 / K8s）；阶段 1 改为按拓扑的无痕切换流程（基线、检查点、回滚点、无痕边界）；4.10/4.11/4.12 的共享卷表述同步；5.4 定案 B、5.5 定案沿用先例；新增 ADR 0019（引导期装配副作用、文件模式退役、无痕判定基准）。
- 2026-12-09 八次修订（用户补充容器部署）：4.6 增加 Docker 单容器/Compose/Swarm 行与"先定持久性"判断树，明确"无持久卷则不做 managed、保持文件模式"；阶段 1 增加 Docker 无卷/有卷/Compose 的无痕做法；4.11 前置增加卷持久性与容器内路径一致性检查；风险新增 Docker 无卷与路径一致性两条。
- 2026-12-09 九次修订（用户裁决）：生产长期保持文件模式、不排期切换；第 9 节新增"当前态"与触发条件，阶段 0–3、4.10–4.12 暂缓；新增"文件模式长期运维要求"（制品保护、发版指纹、轮换只能发版、同镜像、不兜底、开关关闭）；P0 与验收标题标注暂缓。
- 2026-12-09 十次修订（用户裁决）：允许生产**一次性把 classpath jwks.json 迁移为外部挂载文件**（仍 managed=false）；第 9 节新增迁移方案（目录挂载、原子替换、热轮换、回滚）与两个坑（单文件 bind mount inode、Secret 更新延迟）；文件模式运维要求按"未迁移/已迁移"分口径；风险编号去重并新增 16/17。
- 2026-12-09 十一次修订：明确迁移材料**就是本服务制品内的 json/jwks.json 原文件**，保持 JWK Set 结构、不拆单键、不重新序列化；校验口径为与 jar 内文件 SHA-256 一致 + 首键 kid 一致；补充与 DB 引导单键 jwk-file 的格式区别，防止迁移时误转换。
- 2026-12-09 十二次修订（用户提问）：确认 managed=false 时签名密钥页面"发布签名密钥"按钮不应出现/可用，当前前端无条件渲染属已知缺陷；P2 细化为"模式门控三件套"（只读 runtime-status、前端按 writable 隐藏写操作、后端 409 守卫），并连带废止 003 的 managed=false 维护实例发布兜底。
- 2026-12-09 十三次修订（用户裁决）：模式门控**跟随计划实施**，不作为独立小改动提前上线；P2 标题改"随计划触发后实施"，第 7 节新增 P2 改动清单与测试项，任务书同步 P2 收尾批次。
- 2026-12-10 阶段 0 实施（用户启动指令触发）：任务 B 落地——新增 SigningKeyBootstrapProperties/SigningKeyBootstrapper/SigningKeyGenerator/SigningKeyMaterialValidator，改造 ApolloSigningKeyConfiguration（先引导后构造）、DatabaseManagedSigningKeyProvider（共用校验器 + 文案）、ManagedSigningKeyFileStore（缺失/冲突异常区分 + 落盘 0400）；iam-deploy 三环境（含 prod migrated）预置 bootstrap 段（managed=false 不变）；并发收敛语义收紧为"非 generated 源重读 kid 不吻合即失败"；003/006/deploy README/ADR-0019 同步。
- 2026-12-10 P1 实施（同批）：新增 IamSignKeyRepository.selectChangeToken（COUNT/MAX 聚合，MySQL/PostgreSQL 通用）、SigningKeyRefreshScheduler（infrastructure/job；refresh.enabled 默认 false，令牌短路 + 防重入 + 失败不推进令牌 + success/failure/skipped 指标）、SigningKeyRefreshProperties、IamSignKeyServiceImpl 提交后刷新收口（5.4 裁决 B：失败写响应体 runtimeRefresh，不再 500）与 runtimeRefresh 方法、POST /admin/platform/signing-keys/runtime-refresh（platform:admin）。测试：令牌短路/失败重试/防重入并发、afterCommit 收口契约、runtime-refresh 契约、N 读 + 1 刷新并发压测。
- 2026-12-10 双实例真库集成（第 8 节 Q7 必做项完成，本地环境）：8702/8703 两实例连同一库与同一 root 并发冷启动——引导 A created / B skipped、sys_iam_sign_key 仅一条 ACTIVE、root 单文件、双实例 JWKS 首键一致；随后模拟激活第二把键，两实例在 ≤3 个收敛周期（interval=5s）内 JWKS 首键切换且双键并存，新签发 token 使用新 kid。演练数据（2 行库记录 / root 文件 / Nacos 临时配置）已全部回收。集成暴露并修复两个真库缺陷：① IamSignKeyMapper 未声明租户拦截豁免——sys_iam_sign_key 无 tenant_id 列且启动期无请求上下文，insert 被 TenantLine 插件干扰（按项目惯例补类级 @InterceptorIgnore(tenantLine)）；② ApolloSigningKeyConfiguration 装配期引导早于 SpringContextUtils 静态上下文绑定，sparkzxl-mybatis MetaDataHandler 的 UidGenerator 懒取抛 NPE（配置类实现 ApplicationContextAware 幂等预绑定）。
- 2026-12-10 文档版本修复：工作区的本文件曾被并行任务覆盖为旧版截断稿（缺第 9–13 节与修订记录尾部）并随 8cf6874/4711f8b 误入提交；本版依设计原文与各轮修订完整重建，并以 2f81fa3 及本提交修复历史。
- 2026-12-12 口径修正（用户裁决）：sys_iam_sign_key 的租户拦截豁免权威机制是 bootstrap-mybatis.yaml 的 mybatis-plus.data.ignore-table，该登记自仓库初始化提交即存在；2026-12-10 冗余补加的 IamSignKeyMapper 类级 @InterceptorIgnore(tenantLine) 已移除，第 11 节第 19 条同步改为表级豁免口径；AGENTS.md「多租户与隐式租户条件」与 engineering-baseline.md「多租户实现机制」补充两级豁免机制。