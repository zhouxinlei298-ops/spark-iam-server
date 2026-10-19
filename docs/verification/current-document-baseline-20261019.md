# 当前文档事实基线与整理结果（2026-10-19）

## 核对范围

主仓 HEAD：`4e286ac2089c4babbc55e4236f3c9a0054b0601b`。本轮未修改业务源码；业务模块相对 HEAD 无差异。依据当前源码、POM、Git 记录和已有文档交叉核对；没有重跑测试、构建或远程环境验收。

## 当前源码事实

| 主题 | 证据 | 结论与限制 |
| --- | --- | --- |
| 资源绑定读入 | [DatabaseRegisteredClientSnapshotQueryAdapter.java](../../authorization-server/src/main/java/org/apollo/oauth/administration/oauth/infrastructure/adapter/DatabaseRegisteredClientSnapshotQueryAdapter.java) | 存在 resourceIndicators(boundResourceIndicators(...))；已实现读路径，不再列为缺失。 |
| 运行时客户端装配 | [RegisteredClientSnapshotAssembler.java](../../authorization-server/src/main/java/org/apollo/oauth/iam/authorization/infrastructure/repository/RegisteredClientSnapshotAssembler.java) | 已向框架 RegisteredClient 映射 snapshot.getResourceIndicators()。 |
| 内省资源匹配 | [ApolloTenantIntrospectionScopePolicy.java](../../authorization-server/src/main/java/org/apollo/oauth/iam/authorization/infrastructure/introspection/ApolloTenantIntrospectionScopePolicy.java) | 已有 allows(TokenIntrospectionScopeContext)，受众匹配不是待新增接口。 |
| 内省默认开关 | [ApolloIntrospectionScopeProperties.java](../../authorization-server/src/main/java/org/apollo/oauth/iam/authorization/infrastructure/introspection/ApolloIntrospectionScopeProperties.java) | callerAudienceMatch 默认 false；未读取当前环境生效配置。 |
| PAR 宿主装配 | [PushedAuthorizationRequestStoreConfiguration.java](../../authorization-server/src/main/java/org/apollo/oauth/iam/authorization/infrastructure/par/PushedAuthorizationRequestStoreConfiguration.java) | 已有存储装配，不代表指定环境已开启。 |
| BFF PAR 投递 | [BffAuthenticationApplicationService.java](../../user-web-bff/src/main/java/org/apollo/oauth/bff/application/service/BffAuthenticationApplicationService.java) | 已有 PAR 授权投递与恢复上下文相关处理；未重新执行浏览器流程。 |
| 揭示审计准入 | [ProtectedFieldRevealAuditAdministrationOperationsDubboImpl.java](../../authorization-server/src/main/java/org/apollo/oauth/administration/platform/interfaces/operations/ProtectedFieldRevealAuditAdministrationOperationsDubboImpl.java) | page 在 queryService 前读取服务端 caller 并验证 registry，不再描述为缺少 provider 登记。 |
| 企业公开契约 | [EnterpriseAdministrationOperations.java](../../integrations/administration-api/src/main/java/org/apollo/integration/admin/api/principal/enterprise/EnterpriseAdministrationOperations.java) | 查询、保存、更新契约仍存在，不能宣布宽功能面已退出。 |
| 企业 Onboarding | [EnterpriseOnboardingAdministrationOperations.java](../../integrations/administration-api/src/main/java/org/apollo/integration/admin/api/principal/onboarding/EnterpriseOnboardingAdministrationOperations.java) | 存在 onboardEnterprise 契约；退役盘点不能只引用旧五接口清单。 |
| 企业 HTTP | [EnterpriseController.java](../../authorization-server/src/main/java/org/apollo/oauth/administration/principal/interfaces/EnterpriseController.java) | 仍有 /admin/enterprise 映射；本次不判断实际外部可达性。 |
| CA 运行链路 | [AdministrationCaIdentityFacade.java](../../authorization-server/src/main/java/org/apollo/oauth/administration/principal/infrastructure/adapter/AdministrationCaIdentityFacade.java) | 依赖 CA 仓储与用户身份查询，且更新证书有效时间；不能按纯只读链路处理。 |
| SDK 版本约束 | [AdministrationSdkVersionArchitectureTest.java](../../authorization-server/src/test/java/org/apollo/oauth/architecture/AdministrationSdkVersionArchitectureTest.java) | 版本守卫源码存在；当前 POM 为 1.0.0-SNAPSHOT；本次不宣称重跑测试通过。 |

相邻框架只读核对：`spark-iam/iam-authorization-server/.../par/PushedAuthorizationRequestStore.java` 与 `iam-redis/.../RedisPushedAuthorizationRequestStore.java` 已有 `bindRecoveryAndIssue`；Sparkzxl OSS core 已有 `OssClientType` 和 `RegisterMode.NONE`。这只证明源码存在，不证明已发布、宿主实际解析了该制品或环境已启用。

按文件名查找，动态属性保护的 DynamicProtectedAttributeCatalog 与 OrganizationProtectedAttributeCoordinator 不在当前主源码；结合原 030 的明确取消记录，停止该旧实施计划。此结论不等于其他数据保护能力一并退役。

## 清理与编号结果

旧的 38 份归档材料、8 份修订前快照、归档索引和初轮候选审查记录已删除。当前保留 46 份有效文档并连续重排为 001–046；本次下一阶段为 041–046，新增从 047 开始。

删除旧记录不等于功能验收通过。未闭环门禁继续在环境台账承接，必要的历史结论保留在下方摘要；OSS 旧目录已在后续合并中删除；迁移防重放约束与 SDK/HTTP 验收结论统一见 [OSS 设计](../architecture/oss-storage.md) 和 [OSS 验证汇总](oss-storage-acceptance.md)。

## 已删除记录的历史证据摘要

以下仅摘录原记录的有限事实，不是当前测试或部署结果，不作为重新运行旧步骤的依据。原始版本测试的全部输出不再保留在本目录，不能据摘要宣称完成新的验收。

| 历史专题 | 原记录要点与限制 |
| --- | --- |
| SparkIAM 产品化 ST0 基线与决策门禁 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / ； 状态 ； ST0 evidence package complete；本地可处理阻塞项已清零。ST1 仅剩外部证据/签署门禁，ADR-01/02/04 保持 Proposed，未冒充 Accepted ； |
| SparkIAM 产品化 ST1 最小闭环实施记录 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / ； 状态 ； Code complete in worktree；发布包 A 条件未满足 ； |
| SparkIAM 产品化 KT1 密钥轮换 MVP 实施记录 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / ； 状态 ； SparkIAM 通用内核 code complete；Apollo 控制面适配未开始 ； |
| SparkIAM KT1 Apollo 受管签名密钥生命周期记录 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / Apollo 后端、平台管理前端与定向验证已完成；目标数据库迁移、多节点轮换演练和平台 RBAC 证据仍待环境完成。 |
| SparkIAM ST2 安全审计证据核对表（2026-08-16） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / Active。本文用于区分本地代码/测试证据、一次性真实数据库语义验证和尚未完成的目标环境发布证据。本文不把本地测试通过解释为 ST2、发布包 B 或 M1 完成。 |
| SparkIAM-only 协议栈 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / `password` grant 已移除。密码/CA 兼容仅可通过受控机密客户端的 |
| SparkIAM 本地联调与历史数据刷新排障参考 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 2. 通过既有发布流程供应 DDL，核验两张表、`event_id` 唯一约束、六个事件索引、`(occurred_at, id)` 留存索引和初始租约行。 |
| OauthContext 绑定收敛实施计划（一次绑定 + 端点范围分发） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / ； 文档状态 ； Implemented（P0 → P2 → P1 → P3 → P4 → P5 已实施，见第 12 节实施记录） ； |
| Passkey 与附加验证实施记录 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 结果：`iam-core` 166 个测试、`iam-authentication` 5 个测试全部通过。 |
| 认证产品线执行计划（2026-09-23 评审落地） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 状态取值：待执行 / 进行中 / 已完成 / 已关闭 / 阻塞。完成一项后更新本文件并回填对应专项文档。 |
| minimum_acr 灰度验证与受保护数据计划收口实施计划 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 状态：执行中（B1 已完成回填，见 §3；D-8、恢复码文件下载与 T-33 已完成，见 §5） |
| 开发测试演练证据（R0–R8 执行记录） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 结论摘要：**R0–R4、R7 的仓库侧已执行并留证；R5 仅在本地环境取得运行期证据，部署/灰度/多节点/Kingbase 未验证；R6 真机无证据，全部标记「未验证」** |
| Center OSS交付与调试范围 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 1. 确认运行版本包含最新OSS改造，使用Java 8，并核对本地依赖版本；源码测试通过不能证明当前进程已经加载最新框架。 |
| 本机RustFS环境验收执行稿 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 2026-10-06；仅准备方案，尚未执行任何桶或对象写操作。 |
| 任务：实施 Phase 4A —— 交互超时受控自动恢复 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 |
| 任务：Phase 4 收口 + 前端边界断言 + 计划文档回填 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 本文件是可直接粘贴到新任务的启动提示词。范围衔接已完成的 Phase 4A，**不含**提交 / 发布与目标环境验收。 |
| data-protection-adapter 阶段 0 基线盘点 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / `authorization-server/pom.xml` 直接依赖 `org.apollo:apollo-data-protection-embedded:1.0-SNAPSHOT`。Embedded 与 SDK 通过 Spring Boot 自动装配进入主进程： |
| 受信内部内省：框架端口与宿主范围策略实施记录（2026-10-15） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / `spark.iam.introspection-client-id=AP20261014103`，但该 client 仍与 BFF 共用，内省专用客户端尚未登记。 |
| SparkIAM Step 0 基线核对（2026-10-16） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 状态：**Step 0 已通过；2026-10-16 用户确认资源 URI 全局唯一后进入 Step 1**。仅本地检查；未提交、发布、执行 SQL、修改 Nacos 或操作外部环境。 |
| APP-PROFILE Step 1：数据基础与管理契约 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 本步不修改 `/authorize`、`/token`、JWKS、Discovery 和 introspection 的现有协议行为；只读新契约尚未接入 `RegisteredClientSnapshot`，不能把本步当作 audience 强制校验已经生效。 |
| Step 2：OAuth2 introspection client 交付记录 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 代码完成、单测通过、Maven test 生命周期成功；未执行独立 package，未进行目标环境执行、发布或真机验收。 |
| Step 3：OAuth2 revocation client 交付记录 | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 两线均执行相同新增 12 项撤销测试，全部通过；reactor 均实际包含 iam-oauth2-client。 |
| Step 5：PAR request_uri 存储交付（2026-10-16） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 后续桥接必须只登记已验证且原预算未用的恢复源，并继承原 lineage、截止时间及预算，不能从浏览器 token 现场新建恢复链。Lua 保证命令隔离，不提供任意错误的事务回滚；Redis 故障切换耐久性需要部署策略与目标验收。内存实现不得作为生产降级。 |
| Step 6：PAR 端点交付（2026-10-16） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / ； `spark-iam.authorization-server.par.require-pushed-authorization-requests` ； false ； 置为 `true` 时启动失败：授权端点尚未消费 `request_uri`，不得声明未执行的强制策略 ； |
| Step 7：`/authorize` 消费 `request_uri` 交付（2026-10-16） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 本请求已验证的授权请求（PAR 请求取快照），避免宿主页面解析器因浏览器不再携带 `scope` 而拿到空上下文。 |
| Step 8：BFF PAR（进行中，增量 1：宿主存储接线） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / ## 1. 已完成（增量 1：宿主 PAR 存储接线） |
| Step 9：受信内省客户端交付（2026-10-16） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / trusted-callers: []            # 只填已验证的调用方 client id，例如 apollo-iam-server-introspect |
| Step 11：WS9 文档与图示交付（2026-10-16） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 本轮对其做的唯一补充是**把“profile 没有写接口”“启动期全量绑定校验未全部落地”两条缺口写进各指南的未完成项**， |
| Step 12：`oss.register: none`（WS8 方案 A，2026-10-16） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / `NONE` 天然通过，因此无需改动构造器；`AbstractOssConfigProvider.loadConfigurationList()` 只做列表校验，空列表合法。 |
| 本地 PAR 与 introspection 联调准备（2026-10-17） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / 本轮仅完成 SparkIAM PAR HTTP 协议验证，尚未完成浏览器凭据登录、BFF callback、用户恢复正向链路和 Apollo IAM 跨服务验收。签发与消费测试在本地 Redis 中生成短期协议状态，不输出令牌/引用。 |
| dev PAR / user-web-bff 联调预检（2026-10-17） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / **阶段 1 未通过：目标库缺少 0008 对应的三张表；停止服务端 PAR 开关和 BFF 切换。** |
| PAR 修复与开发环境发布影响评估（2026-10-17） | 当前任务与未完成验收统一见 有效计划入口 和 环境验收台账。 / apollo-iam-server 使用 1.0.0-SNAPSHOT Administration starter，业务调用 User/Role/Organization Operations，当前采用 Dubbo。Nexus 的 administration-api、shared-kernel、administration-client-dubbo、administration-client-http、admin |

## 当前入口

- [有效实施计划](../implementation-plans/README.md)
- [环境与剩余项台账](../deploy/current-environment-acceptance-20261019.md)

历史消费链路退出本仓、动态属性保护取消以及过期阻塞结论删除，不免除外部业务方原有数据整改责任。源码事实与目标环境状态分开记录，本次没有重跑测试或操作环境。
