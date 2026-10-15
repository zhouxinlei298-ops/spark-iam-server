# spark-iam-server 企业（Enterprise）功能面退役计划

- 状态：**执行中（2026-10-15 用户确认执行）**。业务决定：`spark-iam-server` 不再支持 enterprise 功能，
  **保留面收窄为「仅 CA 认证」**——不再向 `apollo-iam-server` 交付企业读取面，§1.7 的最小只读契约随之取消。
  执行顺序按 §5（S0 盘点 → 前端下线 → 后端解耦与删除 → 归属登记 → 文档与守卫收敛）。
- 表范围决定（2026-10-15 最终修订）：**仅保留 `sys_enterprise` 与 `sys_enterprise_ca`**；
  `sys_enterprise_auth`、`sys_enterprise_qualification`、`sys_enterprise_subject` 随功能面退役。
  本计划退役的是**宽功能面**（整组 CRUD Operations / Controller / Service），只保留 CA 认证与企业主体最小读取需求。
- 读取通道决定（2026-10-15）：**方案 A——最小只读契约**。在 `administration-api` 保留/新增认证所需的
  最小只读查询，相应 entity/mapper/repository 最小集保留；不把企业 CRUD 重新开放给所有消费方。
- 范围仓库：`spark-iam-server`（契约 / 服务端 / 数据 / 基线脚本）；跨仓库影响见 §4。
- 关联：[Administration SDK 标准收敛](administration-sdk-standard-convergence-20261014.md)、
  [租户残余清理记录](../verification/tenant-residual-cleanup-20261014.md)。

> **最终覆盖口径（2026-10-15）**：正文中其他位置凡出现“5 张企业表全部保留”“企业读取面保留”
> 或“最小只读契约”的描述，均以本页顶部最终修订为准：只保留 `sys_enterprise` 与 `sys_enterprise_ca`，
> 其余企业表、企业读取面和企业写路径退出。

> 本文只做范围、耦合、门禁与阶段规划。**不执行任何删除**；执行前需先闭合 §6 门禁与 §7 决策。

## 1. 退役范围盘点

### 1.1 契约面（`integrations/administration-api`）

宽功能面整体退役（5 个 Operations 全部下线），5 张企业表全部保留作为数据来源；
`apollo-iam-server` 通过**新的最小只读契约**读取（§1.7），不再暴露当前这组企业 CRUD：

| Operations | 处置 |
| --- | --- |
| `EnterpriseAdministrationOperations` | 退役（`sys_enterprise` 保留为内部数据） |
| `EnterpriseCaAdministrationOperations` | 退役（`sys_enterprise_ca` 保留给 `ca` grant） |
| `EnterpriseAuthAdministrationOperations` | 退役 |
| `EnterpriseQualificationAdministrationOperations` | 退役 |
| `EnterpriseSubjectAdministrationOperations` | 退役 |

契约文件共 28 个（5 个接口 + 上述对应 Command/Query/Result，含 `EnterpriseAndQualificationSaveCommand`、
`EnterpriseUserRegisterCommand`）全部移除。

### 1.2 客户端面

- `administration-client-dubbo`：5 个 `DubboEnterprise*AdministrationOperations`。
- `administration-client-http`：5 个 `HttpEnterprise*AdministrationOperations`。
- `AdministrationPaths`：**33 个** `ENTERPRISES_*` / `ENTERPRISE_AUTHS_*` / `ENTERPRISE_CAS_*` /
  `ENTERPRISE_QUALS_*` / `ENTERPRISE_SUBJECTS_*` 路径常量（当前 `:75-111`）。
- `administration-spring-boot-starter`：HTTP 侧企业 Bean 装配（5 个）需同步移除。
- 以上客户端面全部移除（企业功能不再对外提供）。

### 1.3 服务端（`authorization-server`，共 **82** 个主源码文件）

按包分组：`administration/organization/...` 占绝大多数（application/model 23、application/service 10、
interfaces 5 + interfaces/http 5 + interfaces/operations 5、infrastructure/{entity,mapper,repository} 各 5、
domain/repository 5、application/convert 5、application/event 1、infrastructure/job 1），
另有 `administration/shared/...`（cache 3、domain bo 1、domain 常量 1、application event 1）与
`administration/identity/application/model/UserEnterpriseRelationDTO`。

配套资源：按方案 A，5 个 `Enterprise*Mapper.xml` 与对应 entity / mapper / repository 中**支撑 §1.7 只读契约的最小集保留**，
其余（写路径、转换器、缓存、Controller/Service 编排）退役。
HTTP 入口：5 个 `Enterprise*AdministrationOperationsHttpController`（均 `@RequestMapping("/admin/api/v1")`）全部下线。

**需要保留的内部最小集**：`EnterpriseCa` 的读取链（entity / mapper / Mapper XML /
`domain/repository` / `infrastructure/repository`）——`ca` grant 的身份解析依赖它；
以及 §1.7 只读契约所需的 `Enterprise` / `EnterpriseAuth` / `EnterpriseSubject` 读取链。

### 1.4 保护（protect）耦合

- 保护目录 `authorization-server/src/main/resources/protection/protected-fields.json` 共 **6 条**企业描述符，
  `purpose` 为 `ENTERPRISE_PROFILE_WRITE`(4) / `ENTERPRISE_AUTH_WRITE`(1) / `ENTERPRISE_SUBJECT_WRITE`(1)。
- **数据仍受保护，描述符随表保留**：6 条描述符、3 个 owner type（`ENTERPRISE` / `ENTERPRISE_AUTH` /
  `ENTERPRISE_SUBJECT`）、`ProtectedFieldRevealApplicationService` 的 3 个 Repository 依赖与 `owners()` 分支、
  `purposeAllows()` 的企业字段白名单，原则上一并保留。
- **待定**：3 个 `*_WRITE` 用途（`ENTERPRISE_PROFILE_WRITE` / `ENTERPRISE_AUTH_WRITE` / `ENTERPRISE_SUBJECT_WRITE`）
  原本服务于正在退役的写路径——表保留后这些写入是否转移到 `apollo-iam-server`（以及 spark-iam-server 是否
  仍承担受保护写入）需与 §7-2 一起定；reveal 侧（如通知用途取企业联系人）预期保留。

### 1.5 数据面

按 2026-10-15 二次决策，**5 张企业表全部保留**（读取方为后续 `apollo-iam-server` 的企业认证与 CA 认证）：

| 表 | 处置 | 说明 |
| --- | --- | --- |
| `sys_enterprise` | **保留** | 企业主体数据；后续由 `apollo-iam-server` 读取（通道见 §7-2） |
| `sys_enterprise_ca` | **保留** | CA 认证身份来源：`/oauth/token` 的 `ca` grant（`ExtensionAuthorizationCaGrantHandler`）经 `CaIdentityFacade` → `AdministrationCaIdentityFacade` → `EnterpriseCaRepository` 读该表 |
| `sys_enterprise_auth` | **退役** | 随企业认证功能面退出；不再交付读取面 |
| `sys_enterprise_qualification` | **退役** | 随企业资质功能面退出 |
| `sys_enterprise_subject` | **退役** | 随另一套企业主体功能面退出 |

已核实：`AdministrationCaIdentityFacade` **只依赖 `EnterpriseCaRepository`**（+ `UserIdentityQuery`），
不读 `sys_enterprise`——spark-iam-server 侧的 CA 认证只需要 `sys_enterprise_ca`。

- 租户注册表：`TenantScopedTableRegistry`（`:67-71`）登记的 5 张企业表全部保留（该注册表已允许
  "无 Entity 的存量表"存在，因此即使读取代码收敛也不必移除登记）。
- 架构基线：`PhaseZeroArchitectureBaselineTest`（`:254-258`）5 张企业表全部保留，无需下调。
- 保护投影/审计：`sys_protected_field_value` 的企业投影行保留；`sys_protected_field_reveal_audit`
  属审计流水，按既有留存策略处理，**不在本计划删除范围**。

### 1.6 DDL 与发布制品

- 基线脚本：`init/spark-iam-server-baseline-schema-mysql57.sql`、`init/spark-iam-server-baseline-full-mysql57.sql`
  **不需要因表删除而改动**（5 张表全保留，原 `CREATE TABLE` 位于 `:540 / :593 / :633 / :670 / :697`）；
  若执行阶段发现索引/注释引用了被删除的代码语义，再单独评估。
- `init/SHA256SUMS` 固定两个基线文件的哈希 → **表不动则基线不动、无需重算**；一旦后续修改基线，必须同步重算。
- `scripts/sql/v1/**`（当前 7 个脚本）**不包含**企业表 DDL，本计划也不再新增企业表清理脚本。

### 1.7 最小只读契约（方案 A，2026-10-15 用户决策：**取消**）

> **本小节作废。** 用户 2026-10-15 明确"仅保留 CA 认证"：退役后本服务不再对外提供任何企业读取面——
> 不新增 `EnterpriseAuthenticationAdministrationOperations`，`apollo-iam-server` 不再从本服务读取企业主体 /
> 企业认证 / 用户绑定数据。以下候选方法清单只作历史设计留存，不再实施。

新增一个**收窄的只读接口**（暂名 `EnterpriseAuthenticationAdministrationOperations`，最终命名待评审），
不沿用宽接口、不开放分页/列表/写入。候选方法直接从现有读方法中挑选，查询键与认证场景对齐：

| 认证场景 | 候选方法（源自现有 Operations） | 查询键 |
| --- | --- | --- |
| 企业主体 | `getEnterpriseByCode` | `socialCreditCode` |
| 企业主体（另一套） | `getEnterpriseSubjectByCode` | `socialCreditCode` |
| 企业认证记录 | `getEnterpriseAuthBySocialCode` / `getEnterpriseAuthListBySocialCode` | `socialCode` |
| 用户绑定关系 | `getEnterpriseAuthByUserId` / `getEnterpriseAuthListByUserId` | `userId` |
| CA 证书 | `getEnterpriseCaByParam` | `socialCreditCode` + `caUkeySn`（与 `AdministrationCaIdentityFacade` 的查询键一致） |

设计约束：

- **只读**：不含 `save/update/delete/register/page/list-all`；资质（`sys_enterprise_qualification`）暂不入面，
  除非认证明确需要。
- **返回值保持保护语义**：沿用掩码/保护投影，不因通道收窄而返回明文；租户由服务端上下文派生，不由请求自带。
- **准入**：按能力级准入，允许名单首位 `apollo-iam-server-dubbo`；不向未登记消费方开放。
- **契约版本**：旧 5 个 Operations 退役 + 新只读面新增，属"新增面"而非修改旧面，符合 SDK 版本策略 §5.7。

## 2. 必须先解耦的耦合点（不能直接删）

企业能力被非企业代码引用，删除前必须逐条给出处置口径：

| 耦合点 | 现状 | 处置方向（待定） |
| --- | --- | --- |
| `UserRoleAdministrationOperations.cleanEnterpriseRoleAndReSave` | **已发布的 SDK 操作**（`identity` 面），`UserRoleAdministrationOperationsDubboImpl` → `UserRoleService#cleanEnterpriseRoleAndReSave` | 随企业面一起退役；需按 §5.7 版本策略处置，并确认无消费方 |
| `UserRoleRelationRepository#getEnterpriseByUserId` / `UserRoleRelationMapper` | UserRole 仓储返回 `Enterprise` 实体 | 与上条同批删除 |
| `UserServiceImpl` 工作台统计 `userEnterpriseCountMap` | 用户列表按企业数统计 | 改为组织维度统计或删除该列 |
| `organization/.../WorkspaceVO`、`WorkspaceService(Impl)`、`WorkspaceController` | 工作台展示引用企业 | 重新定义统计口径 |
| `AdministrationCaIdentityFacade` | **CA 认证链路**：`ExtensionAuthorizationCaGrantHandler` → `CaIdentityFacade` → 该门面 → `EnterpriseCaRepository` → `sys_enterprise_ca`（已核实不读 `sys_enterprise`） | `sys_enterprise_ca` 已决定保留（2026-10-15）→ 该门面与 `EnterpriseCa` 最小集**保留**；但仍需盘点 `ca` grant 的消费方 |
| `access/infrastructure/entity/RBAC0Data` | RBAC 视图引用企业 | 去除企业字段 |
| 企业缓存与任务 6 个文件：`EnterpriseListCacheKeyBuilder`、`EnterpriseCacheFlagKeyBuilder`、`EnterpriseCacheKeyBuilder`、`EnterpriseCacheEvent`、`EnterpriseCacheListener`、`EnterpriseCacheJob` | 企业缓存与定时任务 | 一并退役（`@Scheduled` 注册也要清） |
| 保护目录与 owner type（§1.4） | reveal 路径按企业 owner 取数 | 同步收敛目录与枚举 |

## 3. 数据与 DDL（已定：表全保留）

5 张企业表全部保留，**不做 DROP、不清空、不冻结**；`init/` 基线与 `SHA256SUMS` 均不需要因表处置而改动。
保留后唯一要做的是：在执行阶段同步记录"读取方 = `apollo-iam-server`（企业认证 / CA 认证）"这一归属，
避免后续清理任务把这些表当成无主死表再次纳入退役清单。

## 4. 跨仓库影响

| 仓库 | 影响 | 说明 |
| --- | --- | --- |
| `apollo-user-web` | **必须同批下线** | 共 **26** 个文件引用企业；`src/api/enterprise.ts` 调的是**遗留路径** `/admin/enterprise/{page,save,update,delete,enterpriseCache}`（不是 SDK 的 `/admin/api/v1/enterprises:*`），因此后端删除会让这些页面 404，必须同批。清单另含 `src/views/enterprise-manage/**`、`src/views/user/setting/components/enterprise-certification.vue`、`certification.vue`、`src/router/modules/enterprise-management.ts`、`src/pageconfig/enterprise.json`、`OrganizationSelect`、`workspace`/`welcome`/`dashboard` 面板与 locale 引用 |
| `spark-user-web` | 无 | 全仓无企业引用 |
| `apollo-auth-server` | 无直接耦合 | 它用 legacy `apollo-user-center` 的 `EnterpriseDubboService`，按 D1 与本服务无关 |
| `apollo-iam-server` | **不再作为读取方（2026-10-15 用户决策）** | 用户确认保留面收窄为"仅 CA 认证"：本服务不交付企业读取面，§1.7 作废。CA 认证链路留在本服务内（`ca` grant → `CaIdentityFacade` → `sys_enterprise_ca`），`apollo-iam-server` 不需要读企业表 |

## 5. 阶段与验收

| 阶段 | 内容 | 验收证据 |
| --- | --- | --- |
| S0 冻结与盘点 | 确认 5 个 Operations 的在线消费方（含工作区外）、前端页面归属、`apollo-iam-server` 读取通道、`ca` grant 消费方 | 调用方清单 + 业务确认记录 |
| ~~S1 只读契约先行~~ | **取消（2026-10-15 用户决策：仅保留 CA 认证）**；不再落地 §1.7 | — |
| S2 前端与宽契约同批下线 | `apollo-user-web` 移除企业页面/API；`administration-api` 移除 5 个宽 Operations；客户端移除 10 个适配器与 33 个路径常量 | 两仓同批构建通过；`rg` 零引用 |
| S3 服务端解耦与删除 | 先按 §2 解耦 UserRole/Workspace/统计/RBAC；再删退役范围内文件（约 82 个，保留 §1.7 与 CA 所需最小读取链）、其余 Mapper XML/HTTP Controller/Dubbo 实现、缓存与定时任务 | `mvn -pl authorization-server -am test` 通过；守卫基线同步下调 |
| S4 写入职责与归属登记 | 表全保留；**写入职责已定（2026-10-15）：本服务不再承担企业登记 / 认证绑定 / CA 绑定写入**，宽写路径随 S3 一并删除；登记 5 张表归属说明，防止被当作无主死表 | 写入职责结论 + 归属登记记录 |
| S5 文档与守卫收敛 | 更新知识库（模块边界、表与状态所有权）、保护目录说明、ADR 记录；收敛 `AdministrationApiRemoteBoundaryGuardTest` 基线 | 文档与代码一致；架构测试通过 |

## 6. 门禁与风险

1. **契约是已发布 artifact**：删除 5 个企业 Operations 与 `cleanEnterpriseRoleAndReSave` 属破坏性变更，
   必须按[SDK 版本策略](administration-sdk-standard-convergence-20261014.md) §5.7 处置（并行接口或显式 `version`），
   或先证明无外部消费方。
2. **写入职责接替读取通道成为最大开放点（读取已定方案 A）**：只读契约只解决"读"。
   企业数据仍需要写入（企业登记、认证绑定、CA 绑定）；`apollo-iam-server` 通过 A 通道读，
   但**谁写**必须明确——保留最小受保护写入契约、还是数据域整体移交（回到方案 B 的写入半边）。
   在写入职责定案前，5 张表的数据事实上只能冻结，**不能先删写路径再补**。
3. **CA grant 的消费方仍需盘点（表已定保留）**：`sys_enterprise_ca` 按决策保留，`ca` grant 的代码路径不动；
   ADR-0008 当初是为 `apollo-auth-server` 的密码/CA 登录引入该扩展授权，按 D1 它已不接入本服务，
   但 `apollo-iam-server` 将承接 CA 认证——需确认它走 `ca` grant 还是自有认证流程，
   以决定 `ca` grant 与 `CaIdentityFacade` 的最终形态。
4. **发布顺序**：前端必须在后端删除前下线企业入口，否则页面直接 404；建议同批发布窗口。
5. **保护面连带影响**：目录与 reveal 分支原则上随表保留；但若 §7-3 决定写入/揭示职责转移，
   可用 owner/字段集合会变化（`FIELD_NOT_ALLOWED` 增加属预期），需同步更新文档与消费方说明。
6. **统计口径变化**：用户/工作台统计去掉企业维度后，前端展示与报表口径会变，需要业务确认。

## 7. 待确认

1. 5 个企业 Operations 在工作区之外是否仍有消费方（S0 调用量盘点）。
2. ~~只读契约的最终形态~~ **已取消（2026-10-15 用户决策：仅保留 CA 认证）**：不新增企业读取面，§1.7 作废。
3. ~~写入职责~~ **已定（2026-10-15）**：本服务不再承担企业登记 / 认证绑定 / CA 绑定写入，写入面随宽功能面
   一并删除；后续若确需在本服务恢复企业写入，须另立计划（含 `*_WRITE` 保护用途与 reveal 归属）。5 张表保留，
   但本服务不再是其写入方。
4. 用户/工作台统计去掉企业维度后的替代口径（组织维度？还是直接下线该列）。
   **本轮执行口径（可回滚）**：直接下线企业维度统计（用户列表企业数列 / 工作台企业面板），不另建组织维度
   替代口径——企业功能面整体退役后该口径已无数据来源与明确业务方。
5. 前端下线窗口与后端删除窗口是否同批；`apollo-user-web` 的企业页面是否保留只读历史视图。
   **本轮执行口径（可回滚）**：两仓同批（前端先落地，后端在后），企业页面整页下线、不保留只读历史视图。
6. `apollo-iam-server` 的 CA 认证是否继续走 `/oauth/token` 的 `ca` grant（影响 `CaIdentityFacade` 是否长期保留）。
   **本轮口径**：按"仅保留 CA 认证"，`ca` grant 链路原样保留、本次不改动；长期形态待确认。

## 8. 证据索引

| 结论 | 证据 |
| --- | --- |
| 契约面 5 个 Operations / 28 个文件 | `integrations/administration-api/src/main/java/org/apollo/oauth/administration/api/enterprise/` |
| 客户端 10 个适配器 | `administration-client-{dubbo,http}/.../Dubbo\|HttpEnterprise*AdministrationOperations.java` |
| 33 个路径常量 | `integrations/administration-client-http/.../internal/AdministrationPaths.java:75-111` |
| 服务端 82 个文件 | `authorization-server/src/main` 下 `*enterprise*` 统计 |
| 5 个 HTTP Controller | `administration/organization/interfaces/http/Enterprise*AdministrationOperationsHttpController.java` |
| 企业保护描述符 6 条 | `authorization-server/src/main/resources/protection/protected-fields.json` |
| reveal 企业分支 | `administration/protection/application/service/ProtectedFieldRevealApplicationService.java:214-233` |
| 企业表归属（5 张全保留） | `init/spark-iam-server-baseline-schema-mysql57.sql:540,593,633,670,697`；读取方为 `apollo-iam-server`（企业认证 / CA 认证） |
| 租户表注册（5 张全保留，允许无 Entity 存量表） | `administration/platform/application/service/TenantScopedTableRegistry.java:67-71` |
| 架构基线（5 张全保留） | `authorization-server/src/test/java/org/apollo/oauth/architecture/PhaseZeroArchitectureBaselineTest.java:254-258` |
| CA 认证只读 `sys_enterprise_ca` | `administration/organization/infrastructure/adapter/AdministrationCaIdentityFacade.java`（仅注入 `EnterpriseCaRepository` + `UserIdentityQuery`） |
| UserRole 面耦合 | `identity/interfaces/operations/UserRoleAdministrationOperationsDubboImpl.java`、`UserRoleServiceImpl#cleanEnterpriseRoleAndReSave` |
| 前端引用 | `apollo-user-web/src/api/enterprise.ts`、`src/views/enterprise-manage/**` |

### 8.1 S0 盘点证据（2026-10-15，本地可核查部分）

| 盘点项 | 结论 | 证据（本地实测） |
| --- | --- | --- |
| 前端调用的后端路径 | **遗留 `/admin/enterprise/**`**，与 SDK `/admin/api/v1` 面不同 | `apollo-user-web/src/api/enterprise.ts:8-12`（`page/save/update/delete/enterpriseCache`），全仓 `rg "enterprises:"` 零命中 |
| 前端引用规模 | 26 个文件 | `apollo-user-web` 下 `rg -li enterprise src` |
| 契约面规模 | 28 个文件、5 个 Operations | `integrations/administration-api/.../api/enterprise/` |
| 客户端面规模 | 5 个 Dubbo + 5 个 HTTP 适配器、33 个路径常量 | `integrations/administration-client-{dubbo,http}`、`AdministrationPaths` |
| 服务端规模 | 含企业字样主源码 113 个文件（退役范围内约 82 个，其余为耦合点） | `rg -li enterprise authorization-server/src/main/java` |
| `cleanEnterpriseRoleAndReSave` 消费方 | 仓内只有"契约 + 适配器 + Controller + Service 实现"，**无内部调用方**；工作区外消费方待目标环境确认（S0 剩余项） | `rg cleanEnterpriseRoleAndReSave authorization-server/src integrations` |
| `spark-user-web` | 无企业引用（与 §4 一致） | `rg -li enterprise spark-user-web/src` 零命中 |
| `apollo-iam-server` | 只引用 `UserAdministrationOperations`；按新决策**无需**企业读取面 | 其 `iam-business` 依赖面对照 |
| CA 认证保留链 | `ExtensionAuthorizationCaGrantHandler` → `CaIdentityFacade` → `AdministrationCaIdentityFacade` → `EnterpriseCaRepository` → `sys_enterprise_ca`（不读 `sys_enterprise`） | `AdministrationCaIdentityFacade` 注入面 |

> 仍未闭环的 S0 项：目标环境里 5 个 Operations 与遗留 `/admin/enterprise/**` 的真实调用量（含工作区外系统），
> 需在 dev/test 与生产侧确认后再执行 S3 删除。
