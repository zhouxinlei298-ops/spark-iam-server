# 企业宽功能面退役：当前口径与执行记录

- 状态：**范围已收窄（2026-10-25 二次调整）：仅跨进程 SDK/Dubbo 契约面退役；企业表、HTTP 管理面与前端页面全部保留，不执行数据库删除。**
- 核对日期：2026-10-19，基于本仓 HEAD `4e286ac2089c4babbc55e4236f3c9a0054b0601b` 的源码；§1 为当时的历史盘点存档。
- 口径演变：
  - 2026-10-15 计划：企业宽功能面退出，保留 CA 认证；曾定稿「只退役 `sys_enterprise_auth`、`sys_enterprise_qualification`、`sys_enterprise_subject` 三张表」。
  - 2026-10-25：按定稿实施了全量退役（SDK、HTTP、服务端、前端）后，经二次决定调整为最终口径：**退役对象仅为跨进程 SDK 契约面**（无登记消费方）；企业五张表全部保留（不删表、无 0007 脚本）；`/admin/enterprise` 系列 HTTP 管理面与 `spark-user-web` 前端页面全部恢复。原「两表/五表」「三张表退役」口径一并作废。

## 1. 退役前事实（2026-10-19 盘点存档）

| 边界 | 当前源码证据 | 结论 |
| --- | --- | --- |
| 管理 HTTP | [EnterpriseController](../../authorization-server/src/main/java/org/apollo/oauth/administration/principal/interfaces/EnterpriseController.java) 映射 `/admin/enterprise`，另有 Auth/Qualification/Subject/CA Controller | 管理面保留（2026-10-25 最终口径） |
| 公开 SDK | [EnterpriseAdministrationOperations](../../integrations/administration-api/src/main/java/org/apollo/integration/admin/api/principal/enterprise/EnterpriseAdministrationOperations.java) 包含查询、保存与更新；另有 Auth/Qualification/Subject/CA 与 Onboarding 契约 | **已退役**（见 §3） |
| CA 身份读取 | [AdministrationCaIdentityFacade](../../authorization-server/src/main/java/org/apollo/oauth/administration/principal/infrastructure/adapter/AdministrationCaIdentityFacade.java) 使用 EnterpriseCaRepository 与 UserIdentityQuery，并更新证书有效时间 | CA 链路始终保留 |
| 数据映射 | Enterprise、EnterpriseAuth、EnterpriseQualification、EnterpriseSubject、EnterpriseCa 的实体/仓储 | **全部保留**，不执行数据库删除 |

## 2. 最终口径（2026-10-25）

| 对象 | 处置 |
| --- | --- |
| 五张企业表（`sys_enterprise`、`sys_enterprise_auth`、`sys_enterprise_qualification`、`sys_enterprise_subject`、`sys_enterprise_ca`） | **保留**；不删表、不做数据库退役迁移 |
| `/admin/enterprise*` 系列 HTTP 管理 Controller/Service/实体/仓储 | **保留**，产品功能如常 |
| `spark-user-web` 前端企业管理页面、工作台企业统计、个人设置企业认证 | **保留** |
| `administration-api` 的 `principal/enterprise` 契约（5 个 Operations 及 command/query/result）与 `principal/onboarding` | **退役删除**；仅保留 `ref/EnterpriseRef`（RBAC0 引用契约依赖） |
| Dubbo/HTTP 客户端适配器（6+6）、starter 自动装配企业 Bean、`AdministrationPaths` 企业常量 | **退役删除** |
| 服务端 `*AdministrationOperationsDubboImpl`（6）、`*AdministrationOperationsHttpController`（5）、企业专用 `UserRoleAdministrationOperations` 契约链 | **退役删除** |
| CA 认证链路（`ca` grant → `AdministrationCaIdentityFacade` → `sys_enterprise_ca`）与 RBAC0 只读面 | 保留 |

## 3. 执行与回退记录（2026-10-25）

1. 上午按「三张表退役」定稿实施了宽功能面全量退役（SDK、HTTP、服务端、前端与冻结基线）。
2. 当日按二次决定回退：恢复全部 `/admin/enterprise` Controller/Service/Convert/DTO、三张表的实体/Mapper/仓储、工作台企业统计、数据保护 `enterpriseAuth`/`enterpriseSubject` 主体注册、企业成员查询 SQL 与全部相关测试；`spark-user-web` 前端企业管理页面与类型全部恢复。
3. 维持退役的部分：`administration-api` SDK 契约、Dubbo/HTTP 客户端与 starter 装配、服务端 Dubbo/HTTP SDK 实现、`UserRoleAdministrationOperations` 企业专用链、`AdministrationPaths` 34 个企业路径常量。
4. 防重新暴露断言：`EnterpriseSurfaceRetiredBoundaryTest` 改为 SDK 口径（契约包仅存 `ref`、无企业 Operations/Dubbo 适配器类型、服务端不依赖退役契约包）。
5. 数据库退役计划（原 v2/0007 脚本与 049 运行手册）已撤销删除；`execution-manifest.json` 无企业步骤。
6. 验证证据（本地，zulu-8 / JDK 1.8.0_462）：全量 `mvn -pl authorization-server -am test` 仅余 2 个与本任务无关的既有失败（`RequestContextIsolationTest` 为 049/050 提交遗留、`ApolloOssPropertiesTest` 为工作区 OSS 未提交改动所致）；冻结基线（routes/layer/persistence/PhaseZero/manifest 契约）全部通过并含既有漂移修正。`spark-user-web` `pnpm type-check` 无本任务相关错误。
7. 恢复说明：11 个企业 DTO/Convert 恢复自 HEAD；其中 `EnterpriseConvert`、`EnterpriseAuthConvert` 的 OSS 附件 `map()` 方法已按当日 diff 原样补回，其余 9 个 DTO 上昨日 OSS 附件改造的未提交改动需要从 IDEA Local History 找回或按 `businessLicenseFile` 等附件字段重做。

## 4. 后续事项

- `sys_user_role_relation` 的 `relation_type = 'enterprise'` 历史绑定与动态菜单口径如需清理，另立决定。
- SDK 契约退役的登记说明已同步 `030` §4.4 与 `apollo-iam-server` 任务清单；若未来 `iam-business` 需要 SDK 消费，须按 030 §5 的登记流程重新评估。
