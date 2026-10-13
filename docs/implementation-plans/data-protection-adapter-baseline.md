# data-protection-adapter 阶段 0 基线盘点

- 盘点日期：2026-10-13
- 分支：`feat-2.0`
- 适用项目：`spark-iam-server`（本文最初在拆分前的 `apollo-user-center` 工作区盘点，拆分后继续作为阶段 0 基线）
- 结论：本文记录的是阶段 0 盘点时点；保护运行时当时仍由 `authorization-server` 直接装配和消费，历史迁移仍访问旧 `sys_protected_field_migration_checkpoint`。本文件不代表当前实施进度或运行环境验收。

## 1. Embedded Bean 与配置

`authorization-server/pom.xml` 直接依赖 `org.apollo:apollo-data-protection-embedded:1.0-SNAPSHOT`。Embedded 与 SDK 通过 Spring Boot 自动装配进入主进程：

| 来源 | 关键 Bean / 装配 | 说明 |
|---|---|---|
| `apollo-data-protection-sdk` 的 `DataProtectionAutoConfiguration` | `ProtectedEntityScanner`、`JsonProtectionDescriptorLoader`、`ProtectionOperationGateway`、`ProtectionWritePreparer`、`ProtectionIntegrityPreparer`、`ProtectionSearchTokenPreparer`、`ProtectedReadProjectionHandler`、`ProtectedOperationAspect`、`ProtectionTransactionOperations`、`ProtectedDataOperations` | SDK 的远程/共享管线。Embedded Client 存在时会桥接为 `ProtectionOperationGateway`；`ProtectionTransactionOperations` 需要 `ProtectedFieldValueStore` 和 `ProtectionDescriptorResolver` |
| `apollo-data-protection-embedded` 的 `EmbeddedProtectionAutoConfiguration` | `MeterRegistry`、`ProtectionPolicySource`、Policy Binding/Profile/Validation/Key/Provider/Masking 端口、`LegacyValueDecryptor`、`OperationAuditPort`、可选 `EmbeddedKeyMaterialBootstrap`、`EmbeddedStartupValidator`、`DataProtectionClient`（实际类型 `EmbeddedDataProtectionClient`） | 由 `protection.sdk.mode=embedded` 启用，并在 SDK 自动装配前注册 Embedded Client |
| `authorization-server` 宿主 Bean | `ProtectedEntityRegistration`、`ProtectionDescriptorRegistry`、`ProtectedFieldValueStoreAdapter`、`MybatisProtectedQueryCriteriaApplier`、`TenantContextResolver`、`HistoricalProtectedFieldMigrationProperties`、`DynamicProtectedAttributeCatalogConfiguration` | 当前宿主侧桥接仍然分散在 `authorization-server` 的 protection infrastructure |
| 资源目录 | `authorization-server/src/main/resources/protection/protected-fields.json`、`dynamic-protected-attributes.json`、`protection-policy.json` | 静态目录 10 个字段，动态属性 3 项，Policy 含 2 个 Provider、1 个 keyVersion、4 个 Profile、50 个 Binding |

## 2. `ProtectionTransactionOperations` 注入点

以下均为 `authorization-server` 当前直接注入和调用点：

| 文件 | 注入字段 | 关键写入调用 |
|---|---|---|
| `administration/identity/application/service/UserServiceImpl.java` | `protectionTransactionOperations` | user save/update：573、583、653、699、774 |
| `administration/identity/application/service/PublicSelfRegistrationUserService.java` | 同上 | public user save：137 |
| `administration/organization/application/service/EnterpriseServiceImpl.java` | 同上 | enterprise save/update/saveBatch：438、448、707 |
| `administration/organization/application/service/EnterpriseAuthServiceImpl.java` | 同上 | enterprise auth save/update/delete：285、337、418 |
| `administration/organization/application/service/EnterpriseSubjectServiceImpl.java` | 同上 | enterprise subject save/update/delete：297、346、427 |
| `administration/sociallogin/application/service/SocialUserBindingService.java` | 同上 | social user save/update/delete 组合：134、252、266 |
| `administration/sociallogin/application/service/ThirdLoginServiceImpl.java` | 同上 | third login user/enterprise save/update：131、246、256 |
| `iam/federation/social/login/infrastructure/flow/spi/ApolloSocialPrincipalResolver.java` | 同上 | federation user save：123 |

这些注入点在阶段 4 必须按领域逐批切换为 `UserCenterProtectionOperations`，不能改变原租户来源、owner type/id、clear field、事务、返回值和异常语义。

## 3. `DataProtectionClient` 直接注入点

| 文件 | 使用 | 语义 |
|---|---|---|
| `administration/protection/application/service/ProtectedFieldRevealApplicationService.java` | 注入 `DataProtectionClient`，调用 `batchTransform`，并捕获/抛出 `DataProtectionClientException` | 明文揭示唯一直接解密入口；阶段 4 后应改为通过 adapter 受控揭示能力消费 |
| `bootstrap/support/advice/GlobalExceptionHandler.java` | 只引用 `DataProtectionClientException` 做异常映射，不注入 Client | HTTP 错误语义基线，迁移后保持不变 |
| `administration/protection/infrastructure/adapter/JdbcHistoricalProtectedFieldMigrationAdapter.java` | 引用 `DataProtectionClientException` 做迁移异常结果码分类，不注入 Client | 迁移失败 fail-closed 分类基线 |

阶段 6 的架构守卫应以“authorization-server 生产代码禁止注入 `DataProtectionClient` / `EmbeddedDataProtectionClient`”为准；异常类型映射不属于直接保护调用。

## 4. `@ProtectedOperation` 读路径基线

当前共 26 个注解方法，全部集中在业务 Service：

| 类 | 方法 |
|---|---|
| `UserServiceImpl` | `page`、`list`、`getById`、`getPersonalInfo`、`getByCode`、`getByPhoneNumber`、`getByPhoneNumberAndOrganizationId`、`getByUsername` |
| `EnterpriseServiceImpl` | `page`、`list`、`getById`、`getByCode`、`registerEnterpriseUser`、`enterpriseUserList` |
| `EnterpriseAuthServiceImpl` | `page`、`list`、`getById`、`getByUserId`、`getBySocialCode`、`getEnterpriseAuthListBySocialCode`、`getEnterpriseAuthListByUserId` |
| `EnterpriseSubjectServiceImpl` | `page`、`list`、`getById`、`getByCode` |
| `OrganizationServiceImpl` | `organizationUserList` |

精确条件查询调用点为：

- `UserServiceImpl.page` 中的 `protectedQueryCriteriaApplier.apply`；
- `EnterpriseServiceImpl.list`；
- `EnterpriseAuthServiceImpl.list`；
- `EnterpriseSubjectServiceImpl.list`。

注解切面、读投影回填和 `eq_idx` 生成仍由 SDK/Embedded 提供；阶段 3 只新增模式路由和门面，不重写算法。

## 5. 保护投影与揭示持久化

当前保护专属持久化代码位于 `authorization-server/src/main/java/org/apollo/oauth/administration/protection/`：

| 表 | Entity / Mapper / Repository / Adapter | 语义要点 |
|---|---|---|
| `sys_protected_field_value` | `infrastructure/entity/ProtectedFieldValue`、`infrastructure/mapper/ProtectedFieldValueMapper`、`domain/repository/ProtectedFieldValueRepository`、`infrastructure/repository/ProtectedFieldValueRepositoryImpl`、`infrastructure/adapter/ProtectedFieldValueStoreAdapter` | 租户投影；Mapper 显式 `@InterceptorIgnore(tenantLine="true")`，Repository 继续携带 tenant 条件；实现 SDK `ProtectedFieldValueStore` |
| `sys_protected_field_reveal_audit` | `ProtectedFieldRevealAudit`、`ProtectedFieldRevealAuditMapper`、`ProtectedFieldRevealAuditRepository`、`ProtectedFieldRevealAuditRepositoryImpl` | 明文揭示审计；`ProtectedFieldRevealAuditRecorder.record` 同步记录 |

`ProtectedFieldValueStore` 的业务注入点为 `OrganizationRepositoryImpl`、`OrganizationProtectedAttributeCoordinator`、`SocialUserBindingService`。其中直接方法调用包括：

- `OrganizationRepositoryImpl.delete`：删除组织动态属性投影；
- `OrganizationProtectedAttributeCoordinator.replace/delete`：动态属性写入、清理和组织删除清理；
- `SocialUserBindingService.delete/find`：删除社交用户投影及解绑前查询。

阶段 2 后上述业务侧不得继续注入 SDK `ProtectedFieldValueStore` 或 protection repository 实现。

## 6. 历史迁移辅助表与入口

当前 5 类历史迁移辅助实现仍在 authorization-server：

| 表 / 语义 | 当前运行期代码 |
|---|---|
| 旧 `sys_protected_field_migration_checkpoint` | `HistoricalProtectedFieldMigrationCheckpoint`、`HistoricalProtectedFieldMigrationCheckpointMapper`、`HistoricalProtectedFieldMigrationCheckpointRepository`、`HistoricalProtectedFieldMigrationCheckpointRepositoryImpl` |
| `sys_protected_field_migration_failure` | `HistoricalProtectedFieldMigrationFailure`、Mapper、Repository、RepositoryImpl |
| `sys_protected_field_migration_isolation` | `HistoricalProtectedFieldMigrationIsolation`、Mapper、Repository、RepositoryImpl |
| `sys_protected_field_manual_correction` | `HistoricalProtectedFieldManualCorrection`、Mapper、Repository、RepositoryImpl |
| `sys_protected_field_migration_lock` | 目前没有独立 Entity/Mapper；由 `HistoricalProtectedFieldMigrationLockRepositoryImpl` 以 JDBC 条件更新实现租约语义 |

本表是阶段 0 盘点快照。旧 `sys_protected_field_migration_checkpoint` 位于 `0053` 以前的历史 SQL 范围，不进入后续迁移；最终运行期代码只访问任务化 checkpoint，不再访问该表。

入口：

- HTTP：`HistoricalProtectedFieldMigrationController`，基础路径 `/admin/protection/historical-migration`，方法 `POST /execute` 与 `POST /manual-corrections/download`；
- 应用编排：`HistoricalProtectedFieldMigrationTrigger.executeOnce`、`HistoricalProtectedFieldMigrationCoordinator`、`HistoricalProtectedFieldManualCorrectionExportService`；
- 基础设施：`JdbcHistoricalProtectedFieldMigrationAdapter`、`HistoricalProtectedFieldMigrationWriter`、`LegacyProtectedValueDecryptorRegistry`、`OrganizationAttributeLegacyValueResolver`。

阶段 7 制品必须同时具备 `/admin/data-protection`、新 `sys_protected_field_migration_task_checkpoint` 读写，并删除上述旧 HTTP 入口、旧 checkpoint 访问链和旧页面调用。

## 7. `sys_protected_*` SQL 基线

MySQL：

| 文件 | 内容 |
|---|---|
| `scripts/sql/spark-iam-migration/mysql/0006-iam-binhub-baseline-mysql.sql` | `sys_protected_field_value`、旧 `sys_protected_field_migration_checkpoint`、isolation、manual correction、lock |
| `.../0009-protected-field-reveal-audit-mysql.sql` | reveal audit |
| `.../0011-duplicate-username-retention-mysql.sql` | 保留用户与投影的清理/校验 SQL |
| `.../0019-protected-field-migration-failure-mysql.sql` | failure |
| `.../0040-protected-field-index-key-version-mysql.sql` | `sys_protected_field_value.index_key_version` 与重算校验 |

Kingbase：

| 文件 | 内容 |
|---|---|
| `scripts/sql/spark-iam-migration/kingbase/0006-iam-binhub-baseline-kingbase.sql` | 对应 5 张早期表 |
| `.../0009-protected-field-reveal-audit-kingbase.sql` | reveal audit |
| `.../0019-protected-field-migration-failure-kingbase.sql` | failure |
| `.../0040-protected-field-index-key-version-kingbase.sql` | index key version |

当前迁移目录最大序号为 `0052`。阶段 1 使用 `0053` 创建 `sys_protected_field_mode_state` 和 `sys_protected_field_migration_task_checkpoint`；不执行数据库变更。`0053` 是本改造的迁移基线，只建新结构，`0053` 以前的保护相关 SQL 不修改、不补迁移、不提供兼容分支，旧 checkpoint 表也不在本计划内删除或迁移。阶段 7 另用后续序号创建两张批量任务表。

## 8. `apollo-auth` 实际消费边界

`apollo-auth` 是独立 Git 仓库，只依赖 User Center 的 `administration-client-dubbo`，未依赖（也禁止依赖）`data-protection-adapter`。

保护相关消费边界：

1. `ProtectedFieldRevealManager` 通过 Dubbo 调用 `ProtectedFieldRevealAdministrationOperations.reveal`；失败 fail-closed，明文只存在于短生命周期返回值/Map。
2. 消费服务：
   - `domain/service/admin/UserServiceImpl`：用户详情与列表中的 `PHONE`、`EMAIL`；
   - `domain/service/auth/UserInfoInfoService`：用户信息中的 `PHONE`、`EMAIL`；
   - `infrastructure/manager/ThirdPartyApiPushManager`：第三方推送中的 `LEGAL_PERSON_ID_NUMBER`、`LEGAL_PERSON_PHONE`、`CONTACT_PHONE`、`CONTACT_EMAIL`；
   - `interfaces/controller/rpc/ProtectedFieldRevealRpcController`：透传显式揭示命令，owner type 可为 `USER`、`ENTERPRISE`、`ENTERPRISE_SUBJECT`、`ORGANIZATION`。
3. 常量契约在 `apollo-auth-common` 的 `ProtectedFieldConstant`，包含上述 owner type、field code、`adp:v1:` envelope 前缀和网关调用方 `apollo-auth-server`。
4. 除揭示协议外，`apollo-auth` 还通过 Organization/User/EnterpriseSubject 等 Administration Operations 消费 User Center 已按业务语义脱敏或授权后的返回字段；本改造不得改变这些 DTO 字段、响应结构、Dubbo 协议和异常语义。

## 9. 迁移风险与验收锚点

- `sys_protected_field_value` 和 reveal audit 与业务事务同提交/回滚；改包和 Mapper 扫描时不得改变事务管理器。
- 旧 checkpoint 是全局表；新 checkpoint 唯一键固定为 `task_id + owner_type + field_code`，不添加 `tenant_id` 兼容列，不改成请求态租户过滤。
- failure 无租户语义保持；isolation/manual correction 沿用现有租户语义；lock 保持条件 UPDATE、过期接管、持有者续期和释放。
- `PROTECTED` 保护失败必须阻止业务写入，禁止降级 DIRECT；DIRECT 只能来自持久化治理状态或显式初始化。
- 当前 `@ProtectedOperation` 与写路径分散在业务 Service，阶段 4 必须逐批切换并保留本文件列出的原调用语义。
- 本基线只覆盖当前分支源代码；未执行数据库、Nacos、真实 HTTP/Dubbo、Kingbase 或生产环境验证。
