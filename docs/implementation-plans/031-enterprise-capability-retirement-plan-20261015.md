# 企业宽功能面退役：当前口径与执行记录

- 状态：**三张表管理面退役已完成（2026-10-26 最终口径）：企业仅保留 `sys_enterprise`（企业管理）与 `sys_enterprise_ca`（CA 认证链路）；`sys_enterprise_auth`、`sys_enterprise_qualification`、`sys_enterprise_subject` 三张表的 SDK 契约面与 HTTP 管理面全部退役，数据库退役脚本为 `scripts/sql/v2/0007`（人工执行）。**
- 核对日期：2026-10-19，基于本仓 HEAD `4e286ac2089c4babbc55e4236f3c9a0054b0601b` 的源码；§1 为当时的历史盘点存档。
- 口径演变：
  - 2026-10-15 计划：企业宽功能面退出，保留 CA 认证；曾定稿「只退役 `sys_enterprise_auth`、`sys_enterprise_qualification`、`sys_enterprise_subject` 三张表」。
  - 2026-10-25：按定稿实施了全量退役（SDK、HTTP、服务端、前端）后，经二次决定调整为过渡口径：**退役对象仅为跨进程 SDK 契约面**（无登记消费方）；企业五张表全部保留（不删表、无 0007 脚本）；`/admin/enterprise` 系列 HTTP 管理面与 `spark-user-web` 前端页面全部恢复。原「两表/五表」「三张表退役」口径暂缓。
  - 2026-10-26：再次明确保留语义——「保留产品功能」**仅指 `sys_enterprise` 与 `sys_enterprise_ca` 两张表的表面**；三张表的 HTTP 管理面按 2026-10-15 原定稿执行退役，数据库退役脚本重新建立为 v2/0007。

## 1. 退役前事实（2026-10-19 盘点存档）

| 边界 | 当前源码证据 | 结论 |
| --- | --- | --- |
| 管理 HTTP | [EnterpriseController](../../authorization-server/src/main/java/org/apollo/oauth/administration/principal/interfaces/EnterpriseController.java) 映射 `/admin/enterprise`，另有 Auth/Qualification/Subject/CA Controller | Enterprise/CA Controller 保留；Auth/Qualification/Subject Controller 已退役（2026-10-26） |
| 公开 SDK | [EnterpriseAdministrationOperations](../../integrations/administration-api/src/main/java/org/apollo/integration/admin/api/principal/enterprise/EnterpriseAdministrationOperations.java) 包含查询、保存与更新；另有 Auth/Qualification/Subject/CA 与 Onboarding 契约 | **已退役**（见 §3） |
| CA 身份读取 | [AdministrationCaIdentityFacade](../../authorization-server/src/main/java/org/apollo/oauth/administration/principal/infrastructure/adapter/AdministrationCaIdentityFacade.java) 使用 EnterpriseCaRepository 与 UserIdentityQuery，并更新证书有效时间 | CA 链路始终保留 |
| 数据映射 | Enterprise、EnterpriseAuth、EnterpriseQualification、EnterpriseSubject、EnterpriseCa 的实体/仓储 | Enterprise/EnterpriseCa 保留；EnterpriseAuth/EnterpriseQualification/EnterpriseSubject 已退役（2026-10-26） |

## 2. 最终口径（2026-10-26）

| 对象 | 处置 |
| --- | --- |
| `sys_enterprise`（企业管理）与 `sys_enterprise_ca`（CA 认证） | **保留**；`/admin/enterprise`、`/admin/enterprise-ca` Controller/Service/实体/仓储与前端企业管理页面如常 |
| `sys_enterprise_auth`、`sys_enterprise_qualification`、`sys_enterprise_subject` 三张表 | **退役**：`/admin/enterprise_auth`、`/admin/enterprise-qualification`、`/admin/enterprise-subject` Controller/Service/Convert/DTO/VO/Entity/Mapper/Repository 全部删除；数据库 DROP 由 `scripts/sql/v2/0007` 人工执行（含 `sys_protected_field_value` 中 `ENTERPRISE_AUTH`/`ENTERPRISE_SUBJECT` 投影清理） |
| 数据保护目录 | `PrincipalProtectedFieldRegistry` 移除 `enterpriseAuth`/`enterpriseSubject` 描述符；`ProtectionOwnerType`/`ProtectedFieldCode` 移除对应枚举与常量；`protected-fields.json`/`protection-policy.json` 移除对应条目；`ProtectedFieldRevealApplicationService` 移除两个主体的装载与揭示分支（未登记主体类型由 `fromCode` fail-closed） |
| 工作台企业统计 | 认证/资质/主体计数随三张表退役删除；`EnterpriseStatsVO` 仅保留 `enterpriseCount`、`enterpriseCaCount`；工作台页面从未渲染企业数据，确认不做替代扩展（`/admin/workspace/enterprise` 端点保留但前端不消费） |
| `administration-api` 的 `principal/enterprise` 契约（5 个 Operations 及 command/query/result）与 `principal/onboarding` | **退役删除**；仅保留 `ref/EnterpriseRef`（RBAC0 引用契约依赖） |
| Dubbo/HTTP 客户端适配器（6+6）、starter 自动装配企业 Bean、`AdministrationPaths` 企业常量 | **退役删除** |
| 服务端 `*AdministrationOperationsDubboImpl`（6）、`*AdministrationOperationsHttpController`（5）、企业专用 `UserRoleAdministrationOperations` 契约链 | **退役删除** |
| `sys_user_role_relation` 的 `relation_type = 'enterprise'` 绑定 | **保留，与退役无关**：这是保留功能「用户—企业绑定关系」的固有数据（企业注册/成员列表/改名同步均在维护），不是三张表遗留物，无需清理（2026-10-26 定论，§4 同步） |

## 3. 执行与回退记录

### 3.1 2026-10-25（SDK 契约面退役 + 当日回退）

1. 上午按「三张表退役」定稿实施了宽功能面全量退役（SDK、HTTP、服务端、前端与冻结基线）。
2. 当日按二次决定回退：恢复全部 `/admin/enterprise` Controller/Service/Convert/DTO、三张表的实体/Mapper/仓储、工作台企业统计、数据保护 `enterpriseAuth`/`enterpriseSubject` 主体注册、企业成员查询 SQL 与全部相关测试；`spark-user-web` 前端企业管理页面与类型全部恢复。
3. 维持退役的部分：`administration-api` SDK 契约、Dubbo/HTTP 客户端与 starter 装配、服务端 Dubbo/HTTP SDK 实现、`UserRoleAdministrationOperations` 企业专用链、`AdministrationPaths` 34 个企业路径常量。
4. 防重新暴露断言：`EnterpriseSurfaceRetiredBoundaryTest` 改为 SDK 口径（契约包仅存 `ref`、无企业 Operations/Dubbo 适配器类型、服务端不依赖退役契约包）。
5. 数据库退役计划（原 v2/0007 脚本与 049 运行手册）已撤销删除；`execution-manifest.json` 无企业步骤。
6. 验证证据（本地，zulu-8 / JDK 1.8.0_462）：全量 `mvn -pl authorization-server -am test` 仅余 2 个与本任务无关的既有失败（`RequestContextIsolationTest` 为 049/050 提交遗留、`ApolloOssPropertiesTest` 为工作区 OSS 未提交改动所致）；冻结基线（routes/layer/persistence/PhaseZero/manifest 契约）全部通过并含既有漂移修正。`spark-user-web` `pnpm type-check` 无本任务相关错误。
7. 恢复说明：11 个企业 DTO/Convert 恢复自 HEAD；其中 `EnterpriseConvert`、`EnterpriseAuthConvert` 的 OSS 附件 `map()` 方法已按当日 diff 原样补回，其余 9 个 DTO 上昨日 OSS 附件改造的未提交改动需要从 IDEA Local History 找回或按 `businessLicenseFile` 等附件字段重做。

### 3.2 2026-10-26（三张表 HTTP 管理面退役）

1. 删除三张表全链 41 个文件：3 Controller（`/admin/enterprise_auth`、`/admin/enterprise-qualification`、`/admin/enterprise-subject`）、6 Service、3 Convert、13 DTO/VO（含孤儿 `EnterpriseAndQualificationSaveDTO`）、3 Entity、3 Mapper + 3 Mapper XML、3 Repository、3 RepositoryImpl、`EnterpriseAuthStateEnum`（无引用死枚举）。
2. 修复保留面引用：`EnterpriseService(Impl)` 删除孤儿方法 `saveEnterpriseAndQualificationBatch`（调用方随 2026-10-25 SDK 适配器退役消失）与 `updateById` 中向 `sys_enterprise_auth` 回写企业名/信用代码的联动块（保留 `sys_user_role_relation` 绑定同步）；`EnterpriseConvert` 删除 `convertEnterpriseAndQualificationDTO`；`WorkspaceService(Impl)`/`WorkspaceVO.EnterpriseStatsVO` 仅保留 `enterpriseCount`/`enterpriseCaCount`；数据保护注册表/揭示服务/枚举/常量/两个 JSON 目录按 §2 收敛；`TenantScopedTableRegistry` 移除三表登记。
3. 冻结基线同步：`routes.tsv` 删 3 条路由、`layer.tsv` 删 17 条遗留边（校准值 594→577）、`persistence.tsv` 删 2 条跨域边（91→89）、`PhaseZeroArchitectureBaselineTest` 表清单与路由清单同步；`SparkIamMigrationExecutionManifestContractTest` 增加 v2/0007 步骤。
4. 边界守卫升级：`EnterpriseSurfaceRetiredBoundaryTest` 新增 `noRetiredEnterpriseTableSurfaceRemains` 规则，按类名锁定三张表管理面类型不得重新引入。
5. 数据库退役脚本重建：`scripts/sql/v2/{mysql,postgresql}/0007-enterprise-three-table-retirement.sql`（先清两个 owner_type 投影，再 DROP 三表，含预检/后验），`execution-manifest.json` 双方言登记 step 7。
6. 前端：`spark-user-web/src/types/api.ts` 的 `EnterpriseStats` 仅保留 `enterpriseCount`/`enterpriseCaCount`；工作台页面本就不渲染企业数据，经确认不做替代扩展（曾实现的企业卡片与派生指标已按决定回退）。前端无任何页面调用三张表接口，无页面删除。
7. 验证证据（本地，zulu-8 / JDK 1.8.0_462）：`mvn -pl authorization-server -am test-compile` 通过；12 个相关测试类 39 用例全绿（含边界守卫、PhaseZero、routes/layer/persistence 基线、manifest 契约、工作台/揭示/注册表/管理列表分支）；`spark-user-web` `pnpm type-check` 通过。

## 4. 后续事项

- ~~`sys_user_role_relation` 的 `relation_type = 'enterprise'` 历史绑定与动态菜单口径如需清理，另立决定。~~ **已定论（2026-10-26）**：该绑定是「用户—企业绑定关系」保留功能的固有数据（`registerEnterpriseUser`、企业成员查询、企业改名同步仍在维护它），与三张表退役无关，不做清理。
- 部署侧待办：先上不含三张表管理面的应用版本，再按 `v2/0007` gate 备份并人工执行数据库退役脚本；在此之前两仓库改动按批次提交。
- SDK 契约退役的登记说明已同步 `030` §4.4 与 `apollo-iam-server` 任务清单；若未来 `iam-business` 需要 SDK 消费，须按 030 §5 的登记流程重新评估。
