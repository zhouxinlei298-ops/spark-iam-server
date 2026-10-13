# spark-iam-server 数据保护适配模块完整实施计划

- 日期：2026-10-12
- 状态：实施中（阶段 2 完成，阶段 3 进行中）
- 所属项目：`spark-iam-server`
- 关联项目：`apollo-data-protection`
- 目标模块：`data-protection-adapter`
- 实施范围：`spark-iam-server` 内部 Maven 模块、业务保护调用收敛、保护专属持久化代码迁移、显式运行模式适配
- 管理端能力：`apollo-user-web` 平台管理菜单支持一键加密、一键解密、任务状态查询、审计查看和受控保护开关

## 1. 方案结论

`spark-iam-server` 当前已经使用 `EmbeddedDataProtectionClient`，本计划不重新实现 Embedded，也不改变 `apollo-auth` 的业务调用协议。

本次新增一个 `spark-iam-server` 内部 Maven 模块 `data-protection-adapter`，作为本项目业务数据与 `apollo-data-protection-embedded` 之间的适配层：

```text
apollo-auth
    → spark-iam-server 既有业务接口
    → authorization-server
    → data-protection-adapter
    → EmbeddedDataProtectionClient
    → apollo-data-protection-core / Provider
    → spark-iam-server 业务数据库
```

`authorization-server` 暂时继续拥有用户、企业、组织等业务实体、业务 Repository、业务校验和本地事务；本轮不迁移整个业务数据域，不在本项目内拆分授权服务或用户数据服务。

`data-protection-adapter` 负责：

- 统一保护函数式入口；
- Embedded 保护装配桥接；
- 保护字段目录和实体注册的技术适配；
- `sys_protected_field_value`、`sys_protected_field_reveal_audit` 和 5 张历史迁移辅助域表的逻辑所有权；旧 checkpoint 由任务化 checkpoint 替代；
- 上述 7 张保护专属表的 Entity、Mapper、Repository、Store Adapter 和运行期持久化适配；
- `PROTECTED`、`DIRECT`、`MIGRATION` 模式；
- 保护模式下的 fail-closed；
- Direct 模式下的明确明文直写兼容。
- 后续管理端治理所需的批量转换、模式状态、执行任务端口；专用操作审计表延后，先用现有操作日志兜底。

这里的数据表“独立出 `authorization-server`”指 Java 运行期访问代码和表所有权从 `authorization-server` 移到 `data-protection-adapter`，不是把表迁到另一个数据库或另一个进程。`data-protection-adapter` 继续加入 `spark-iam-server` 根 Maven reactor，由 `authorization-server` 依赖后聚合到最终 Spring Boot Jar 中统一打包、统一启动。

### 1.1 服务边界与非 master 租户数据

`spark-iam-server` 是从 `apollo-user-center` 拆分后独立部署的统一认证服务，不与 `apollo-user-center` 共享应用进程或运行期内部类型。`data-protection-adapter` 只作为 `spark-iam-server` 的内部模块随其制品部署；`apollo-auth` 仍只通过已登记的 `administration-client-dubbo` 契约访问，不新增对 adapter 的依赖。

非 `master` 租户数据将在后续受控操作中清空。该清空动作不属于本实施计划，不由 adapter、启动初始化或数据保护任务自动执行，必须单独授权、单独冻结业务写入并留存执行证据。本计划据此调整以下边界：

- 保护投影、历史迁移和模式初始化只以清空后仍需保留的数据范围为准，不为将被清空的非 `master` 历史数据设计兼容读取或双写迁移；
- 本计划不因非 `master` 数据待清空而放宽 fail-closed、投影完整性或 `modeVersion` 一致性校验；
- 一次任务仍只处理任务所属租户范围，不扩展为跨租户全库扫描；清空完成后，普通任务的实际数据范围由管理端当前租户上下文决定；
- 清空操作若影响 `sys_protected_*` 辅助表，必须另行给出删除范围、备份与不可恢复性说明，不在普通 SQL 发布中混入。

## 2. 当前实现与目标实现

### 2.1 当前实现

```text
authorization-server
    ├── 直接装配 EmbeddedDataProtectionClient 相关 Bean
    ├── 直接注入 ProtectionTransactionOperations
    ├── 直接维护 ProtectedFieldValueStoreAdapter
    ├── 直接维护保护字段注册
    ├── 直接访问保护投影 Repository
    ├── 直接维护明文揭示和迁移适配
    └── 业务 Service 调用保护事务操作
```

当前 SDK 已提供以下通用能力，必须复用：

- `DataProtectionClient`；
- `EmbeddedDataProtectionClient`；
- `ProtectionOrchestrator`；
- `ProtectionTransactionOperations`；
- `ProtectedBusinessMutation`；
- `ProtectedWriteOutcome`；
- `ProtectedBatchWriteOutcome`；
- `ProtectedUpdatePlan`；
- `@ProtectedOperation`；
- `ProtectedFieldValueStore`。

### 2.2 目标实现

```text
authorization-server
    ├── 只依赖 UserCenterProtectionOperations
    ├── 保留业务实体、业务 Repository 和业务事务
    ├── 保留业务查询、权限、明文揭示授权和迁移范围判断
    └── 不直接装配 DataProtectionClient 或保护投影持久化实现

 data-protection-adapter
    ├── UserCenterProtectionOperations
    ├── ProtectedModeOperations
    ├── DirectModeOperations
    ├── Embedded 装配桥接
    ├── 保护字段目录 SPI
    ├── 保护投影 Entity / Mapper / Repository / Store Adapter
    ├── 审计和迁移辅助表持久化适配
    ├── Tenant / Subject 适配
    └── MyBatis 保护查询适配

 后续 data-protection-adapter 治理扩展
    ├── ProtectionModeGovernancePort
    ├── BulkEncryptPort / BulkDecryptPort
    ├── ProtectionOperationAuditStore（延后，第一阶段不交付）
    ├── ProtectionModeStateStore
    └── 受控任务执行、暂停、校验和回滚提示端口

 apollo-data-protection-embedded
    ├── EmbeddedDataProtectionClient
    ├── ProtectionOrchestrator
    ├── 策略加载
    ├── Provider / Key
    └── 通用密码学、索引、脱敏和校验
```

最终制品关系如下：

```text
spark-iam-server 根 POM
    ├── 聚合 data-protection-adapter
    └── 聚合 authorization-server
              ├── Maven 依赖 data-protection-adapter
              └── Spring Boot repackage
                    └── authorization-server 可执行 Jar 内包含 data-protection-adapter
```

### 2.3 明确不做的事情

本计划不包含：

- 重新实现加密、脱敏、`eq_idx` 或密文 Envelope；
- 将 `apollo-data-protection-embedded` 再实现一遍；
- 把 `authorization-server` 拆成独立授权服务和用户数据服务；
- 把用户、企业、组织业务实体迁出 User Center；
- 改变 `apollo-auth` 的 HTTP/Dubbo 业务协议；
- 让 `apollo-auth` 直接依赖 `spark-iam-server` 内部 adapter；
- 通过保护异常自动降级为明文；
- 在 adapter 抽取完成前，用本地配置或进程内存状态直接切换保护模式；受控切换必须由持久化的 `modeVersion` 发布，并按第 9 节阶段 7 与第 12 节执行；
- 加密算法或密钥轮换治理；本轮不扩展该能力，避免把数据保护适配边界扩大为密钥管理项目；
- 改变数据库名称、表名和现有保护数据格式。

## 3. Maven 模块设计

### 3.1 新增模块

在 `spark-iam-server/pom.xml` 增加：

```xml
<module>data-protection-adapter</module>
```

建议模块名：

```text
data-protection-adapter
```

建议 Maven 坐标：

```text
groupId:    org.apollo
artifactId: data-protection-adapter
version:    与 spark-iam-server 保持一致
```

### 3.2 依赖方向

允许：

```text
data-protection-adapter
    → apollo-data-protection-embedded
    → apollo-data-protection-sdk
    → shared-kernel
    → User Center 数据库 / MyBatis 基座
```

`authorization-server` 允许：

```text
authorization-server
    → data-protection-adapter
```

禁止：

```text
data-protection-adapter → authorization-server
```

新模块不得直接引用：

- `User`、`Enterprise`、`Organization` 等 `authorization-server` Entity；
- 业务 Repository 实现；
- OAuth、MFA、登录、Consent 和 Token 类型；
- Controller、Dubbo 对外接口。

### 3.3 模块内部包结构

```text
data-protection-adapter/src/main/java/org/apollo/oauth/protection/
├── adapter/
│   ├── UserCenterProtectionOperations
│   ├── ProtectedModeOperations
│   ├── DirectModeOperations
│   └── ProtectionModeRouter
├── catalog/
│   ├── ProtectedEntityCatalog
│   ├── ProtectedEntityDescriptor
│   └── ProtectedFieldCatalog
├── context/
│   ├── ProtectedSubject
│   ├── TenantResolverAdapter
│   └── SubjectResolverAdapter
├── projection/
│   ├── entity/ProtectedFieldValue
│   ├── mapper/ProtectedFieldValueMapper
│   ├── repository/ProtectedFieldValueRepository
│   └── ProtectedFieldValueStoreAdapter
├── audit/
│   ├── entity/ProtectedFieldRevealAudit
│   ├── mapper/ProtectedFieldRevealAuditMapper
│   └── repository/ProtectedFieldRevealAuditRepository
├── migration/
│   ├── port/
│   │   └── HistoricalProtectedFieldMigrationTableStore
│   ├── checkpoint/
│   │   ├── entity/HistoricalProtectedFieldMigrationTaskCheckpoint
│   │   ├── mapper/HistoricalProtectedFieldMigrationTaskCheckpointMapper
│   │   └── repository/HistoricalProtectedFieldMigrationTaskCheckpointRepository
│   ├── failure/
│   │   ├── entity/HistoricalProtectedFieldMigrationFailure
│   │   ├── mapper/HistoricalProtectedFieldMigrationFailureMapper
│   │   └── repository/HistoricalProtectedFieldMigrationFailureRepository
│   ├── isolation/
│   │   ├── entity/HistoricalProtectedFieldMigrationIsolation
│   │   ├── mapper/HistoricalProtectedFieldMigrationIsolationMapper
│   │   └── repository/HistoricalProtectedFieldMigrationIsolationRepository
│   ├── lock/
│   │   ├── entity/HistoricalProtectedFieldMigrationLock
│   │   ├── mapper/HistoricalProtectedFieldMigrationLockMapper
│   │   └── repository/HistoricalProtectedFieldMigrationLockRepository
│   └── manualcorrection/
│       ├── entity/HistoricalProtectedFieldManualCorrection
│       ├── mapper/HistoricalProtectedFieldManualCorrectionMapper
│       └── repository/HistoricalProtectedFieldManualCorrectionRepository
├── query/
│   └── MybatisProtectedQueryCriteriaApplier
├── governance/
│   ├── entity/ProtectionModeState
│   ├── mapper/ProtectionModeStateMapper
│   ├── repository/ProtectionModeStateStore
│   ├── ProtectionModeGovernancePort
│   ├── ProtectionModeSnapshot
│   └── ProtectionFeatureStatus
├── config/
│   ├── DataProtectionAdapterProperties
│   ├── DataProtectionAdapterConfiguration
│   └── DataProtectionMode
└── validation/
    └── DataProtectionAdapterStartupValidator
```

`authorization-server` 提供宿主侧实现：

```text
authorization-server
└── administration/protection/
    ├── application/service/ProtectedFieldRevealApplicationService
    ├── application/service/HistoricalProtectedFieldMigrationCoordinator
    ├── catalog/BusinessProtectedEntityRegistry
    ├── business/业务实体字段映射
    └── interfaces/HTTP、Dubbo 和管理权限入口
```

宿主侧最终追加：

```text
administration/protection/application/service/DataProtectionAdminApplicationService
administration/protection/interfaces/DataProtectionAdminController
```

`HistoricalProtectedFieldMigrationCoordinator` 继续留在 `authorization-server`，负责扫描业务表、组织迁移范围、调用旧值解密策略和控制任务入口。它只能通过 `HistoricalProtectedFieldMigrationTableStore`、保护转换端口和 `UserCenterProtectionOperations` 使用 adapter 能力；adapter 不得反向引用 Coordinator 或其业务模型。

### 3.4 保护目录 JSON 契约

数据保护消费范围继续以 `authorization-server/src/main/resources/protection` 的三个 JSON 为准，不另建数据库目录，也不把 JSON 复制到 adapter：

| 文件 | 作用 |
|---|---|
| `protected-fields.json` | 静态业务实体的 ownerType、entityName、fieldName、fieldCode、purpose、normalizer、maskRule 和 indexType |
| `dynamic-protected-attributes.json` | Organization 动态属性的 templateCode、物理字段编码、保护字段编码和策略映射 |
| `protection-policy.json` | Provider、Key、Profile、校验规则和 Binding；Binding 是一个 entity/field/purpose 是否允许保护、批量转换、索引和解密的事实来源 |

adapter 提供 `ClassPathProtectionCatalogLoader`，从 `classpath:protection/*.json` 加载并解析这三个文件。`entityName` 只能通过 authorization-server 提供的 `BusinessProtectedEntityRegistry` 解析为业务记录扫描、字段映射和读写入口；adapter 不引用业务 Entity。

启动和任务预检必须校验：

- JSON 可解析、schemaVersion / catalogVersion 受支持；
- `protected-fields.json`、`dynamic-protected-attributes.json` 与 policy Binding 的 `entityName + fieldName + purpose` 能互相对齐；
- `fieldCode`、ownerType、profile、maskRule、indexType 没有重复或冲突；
- 允许批量转换的字段必须声明 `BATCH_TRANSFORM`；
- 允许一键解密的字段必须声明 `DECRYPT`；
- 没有 Binding 的字段不能进入保护写入、查询、揭示或批量任务。

### 3.5 Spring 装配契约

`UserCenterApplication` 扫描 `org.apollo.oauth`，adapter 使用同根包 `org.apollo.oauth.protection`，普通 `@Component`、`@Service` 和 `@Configuration` 会被主应用扫描发现。虽然不依赖自动配置入口，adapter 仍必须显式声明自己的 Mapper 和 XML：

```text
data-protection-adapter/src/main/java/org/apollo/oauth/protection/config/
└── DataProtectionAdapterConfiguration
```

Mapper 和 XML 装配契约固定为：

```text
@MapperScan("org.apollo.oauth.protection.**.mapper")
mapper-locations:
  - classpath*:mapper/*.xml
  - classpath*:mapper/protection/**/*.xml
```

`authorization-server` 不在业务包里放置 adapter Mapper。无 `tenant_id` 的 checkpoint、failure、lock 和其他全局表继续使用既有 `@InterceptorIgnore(tenantLine = "true")` 或等价 Mapper 级配置；不得为了让租户拦截器通过而给全局表临时补 `tenant_id`。

管理端操作一定会携带租户上下文；`@OptLogRecord` 和 `DataProtectionAdminApplicationService` 直接使用该租户上下文，不构造平台占位租户。adapter 中全局锁、checkpoint 等数据行的无租户过滤语义，与管理端请求必须有租户上下文是两个层面，不能混用。

### 3.6 保护表所有权与聚合打包

保护相关表按逻辑域归 adapter 所有，而不是按物理数据库拆分：

```text
User Center 数据库
    ├── 业务表：authorization-server 持有 Entity / Repository
    └── sys_protected_* 表：data-protection-adapter 持有 Entity / Mapper / Repository

User Center 最终制品
    └── authorization-server.jar
        ├── authorization-server 业务组件
        └── data-protection-adapter 保护组件
```

约束：

- 7 张 `sys_protected_*` 表和业务表继续使用同一个 DataSource 和事务管理器；
- 保护投影必须和业务写入同事务提交或回滚；
- adapter 不内嵌独立的数据库初始化流程；
- authorization-server 最终制品包含 adapter 的类和 Mapper 资源；
- adapter 不单独发布服务，也不单独部署进程；
- 对外部署单元仍然是 User Center authorization-server。

## 4. 统一函数式适配接口

### 4.1 保护主体

adapter 内部定义稳定值对象：

```java
public final class ProtectedSubject {

    private final String tenantId;
    private final String ownerType;
    private final Long ownerId;
}
```

强制规则：

- `tenantId` 不为空；
- `ownerType` 必须来自已注册目录；
- `ownerId` 不为空；
- 租户必须与实体或当前记录一致；
- 不允许使用默认租户；
- 不允许从字段名、调用栈或请求参数猜测 owner type。

### 4.2 统一门面

对 `authorization-server` 暴露：

```java
public interface UserCenterProtectionOperations {

    <T> ProtectedWriteOutcome<T> save(
            ProtectedSubject subject,
            Object entity,
            ProtectedBusinessMutation<ProtectedSaveCommand, T> mutation);

    <T> ProtectedWriteOutcome<T> update(
            ProtectedSubject subject,
            Object entity,
            Collection<String> clearFieldCodes,
            ProtectedBusinessMutation<ProtectedUpdateCommand, T> mutation);

    <T> T delete(
            ProtectedSubject subject,
            ProtectedBusinessMutation<ProtectedDeleteCommand, T> mutation);

    <T> ProtectedBatchWriteOutcome<T> saveBatch(
            String tenantId,
            List<?> entities,
            ProtectedBusinessMutation<ProtectedBatchSaveCommand, T> mutation);
}
```

实现约束：

- 门面只负责模式选择、主体校验和调用委托；
- `PROTECTED` 委托现有 `ProtectionTransactionOperations`；
- `DIRECT` 执行业务回调但跳过保护原语；
- 不复制 `ProtectionOrchestrator`；
- 不复制 `ProtectedUpdatePlan` 的解析逻辑；
- 不隐藏业务回调的失败语义；
- 不能把所有操作合并成没有类型约束的 `execute(Function)`。

写入门面之上还必须提供读路径门面，否则业务 Service 会继续直接依赖保护投影 Repository 或 Embedded Client。第一阶段至少覆盖：

| 能力 | 语义 |
|---|---|
| 列表 / 分页掩码回填 | 按 `modeVersion` 对应模式批量回填 `masked_value`；`DIRECT` 返回业务明文列 |
| 精确条件查询 | `PROTECTED` 生成 `eq_idx` 后查询；`DIRECT` 使用原始条件查询 |
| 明文揭示 | 由 authorization-server 完成授权和用途校验后，adapter 委托解密并同步写 `sys_protected_field_reveal_audit` |
| 批量投影 / 导入 / 导出适配 | 批量读取时保持逐条字段目录校验，不允许绕过掩码和揭示边界 |

读路径门面仍然不允许把密文、`eq_idx`、密钥或 Envelope 暴露给 `apollo-auth`。

### 4.3 业务调用示例

保存：

```java
return protectionOperations.save(
        ProtectedSubject.of(tenantId, ProtectionOwnerType.ENTERPRISE, enterprise.getId()),
        enterprise,
        command -> {
            if (!enterpriseRepository.save(enterprise)) {
                throw new IllegalStateException("企业保存失败");
            }
            return Boolean.TRUE;
        });
```

更新：

```java
return protectionOperations.update(
        ProtectedSubject.of(tenantId, ProtectionOwnerType.ENTERPRISE, enterprise.getId()),
        enterprise,
        clearFieldCodes,
        command -> updateEnterprise(enterprise, command.getWritePlan()));
```

业务 Service 不再注入：

- `DataProtectionClient`；
- `EmbeddedDataProtectionClient`；
- `ProtectionOrchestrator`；
- `ProtectionTransactionOperations`；
- `ProtectedFieldValueStore`。

## 5. 数据保护表迁移范围与所有权

数据库仍然属于 `spark-iam-server`，不在 adapter 内新建数据库或独立进程；只迁移 Java 运行期访问代码。旧 checkpoint 属于 `0053` 以前的历史 SQL，不进入本改造的迁移或兼容范围；运行期改用任务化 checkpoint 表。

### 5.1 保护专属表清单

以下 7 张保护专属表从 `authorization-server` 的保护持久化实现中独立到 `data-protection-adapter`。旧 checkpoint 直接废弃，由新的任务化 checkpoint 替代，因此最终仍是 7 张表：

| 表 | adapter 内运行期访问代码 | 说明 |
|---|---|---|
| `sys_protected_field_value` | `ProtectedFieldValue`、`ProtectedFieldValueMapper`、`ProtectedFieldValueRepository`、`ProtectedFieldValueStoreAdapter` | 保护投影、密文 Envelope 元数据、`eq_idx`、掩码和版本 |
| `sys_protected_field_reveal_audit` | `ProtectedFieldRevealAudit`、`ProtectedFieldRevealAuditMapper`、`ProtectedFieldRevealAuditRepository` | 明文揭示审计存储 |
| `sys_protected_field_migration_task_checkpoint` | `HistoricalProtectedFieldMigrationTaskCheckpoint`、`HistoricalProtectedFieldMigrationTaskCheckpointMapper`、`HistoricalProtectedFieldMigrationTaskCheckpointRepository` | 按任务、主体类型和字段隔离的历史迁移断点；替代旧 `sys_protected_field_migration_checkpoint` |
| `sys_protected_field_migration_failure` | `HistoricalProtectedFieldMigrationFailure`、`HistoricalProtectedFieldMigrationFailureMapper`、`HistoricalProtectedFieldMigrationFailureRepository` | 历史迁移字段级失败清单 |
| `sys_protected_field_migration_isolation` | `HistoricalProtectedFieldMigrationIsolation`、`HistoricalProtectedFieldMigrationIsolationMapper`、`HistoricalProtectedFieldMigrationIsolationRepository` | 历史迁移隔离记录 |
| `sys_protected_field_migration_lock` | `HistoricalProtectedFieldMigrationLock`、`HistoricalProtectedFieldMigrationLockMapper`、`HistoricalProtectedFieldMigrationLockRepository` | 历史迁移并发租约锁；接入 MyBatis Plus 后，`tryAcquire` 仍必须使用条件更新 + 插入兜底 |
| `sys_protected_field_manual_correction` | `HistoricalProtectedFieldManualCorrection`、`HistoricalProtectedFieldManualCorrectionMapper`、`HistoricalProtectedFieldManualCorrectionRepository` | 历史迁移人工修正清单 |

旧表 `sys_protected_field_migration_checkpoint` 属于 `0053` 以前的 SQL 范围，不修改、不补迁移、不做数据或读写兼容；`0053` 只创建新表。替代表是 `sys_protected_field_migration_task_checkpoint`，至少包含 `task_id`、`owner_type`、`field_code`、`last_record_id`、`last_batch_token`、`completed` 和 `version`；唯一键为 `task_id + owner_type + field_code`。`tenant_id` 由 `sys_protected_field_bulk_task.task_id` 所属任务表达，checkpoint 不依赖请求态租户拦截器。failure / isolation / manual correction / lock 仍保持既有表名和语义。

`sys_protected_field_migration_lock` 可以使用 MyBatis Plus 统一 Entity 和 Mapper 定义，但并发语义必须保持：

1. 先执行条件 `UPDATE`，条件保留 `lock_owner = 当前持有者 OR locked_until 已过期`；
2. 更新成功即获取或续期成功；
3. 更新失败时执行 `INSERT`；
4. `INSERT` 命中唯一键冲突时返回获取失败；
5. 不允许先查询再判断，也不允许用 `saveOrUpdate` 代替锁竞争控制。

### 5.2 留在 authorization-server 的部分

- User、Enterprise、Organization 等业务表；
- 业务 Entity、Mapper 和 Repository；
- 明文揭示时的业务记录查找；
- 管理员权限和用途授权；
- 历史迁移扫描哪些业务表；
- 动态属性的物理字段映射；
- 对外 HTTP/Dubbo 管理接口；
- 管理页面使用的业务响应模型。

### 5.3 SQL 迁移脚本

SQL 脚本继续保留在 `spark-iam-server` 的统一迁移目录和执行清单中：

```text
spark-iam-server/scripts/sql/
```

理由：

- 表仍属于 `spark-iam-server` 业务数据库；
- 迁移顺序必须与 `spark-iam-server` 版本一致；
- Maven 模块不应创建另一套数据库初始化流程；
- adapter 拥有运行期访问代码和表的逻辑所有权，但不拥有独立数据库；
- `authorization-server` 源码中不再保留这些表的 Entity、Mapper 和 Repository 实现。

`0053-protection-mode-task-checkpoint-{mysql|kingbase}.sql` 是本改造的迁移基线。`0053` 以前的保护相关 SQL 只作为历史记录保留，不修改、不补写迁移，也不为旧脚本提供兼容分支；新环境和后续改造从 `0053` 的最终结构继续推进。已有环境若已执行 `0053`，只做重复执行安全性校验，不重放更早脚本。

SQL 目录中的保护表 DDL 增加归属标注，便于审计时区分代码所有权：

```text
表所有权：data-protection-adapter
统一执行：spark-iam-server/scripts/sql/spark-iam-migration/{mysql,kingbase}
最终部署：authorization-server Spring Boot Jar
```

### 5.4 第一步新增治理状态表和任务化 checkpoint 表

`sys_protected_field_mode_state` 和 `sys_protected_field_migration_task_checkpoint` 都是全新表，没有历史数据迁移，因此提前到阶段 1 建表。它们仍在统一 SQL 迁移目录中维护 MySQL 与 Kingbase 双方言。`0053` 不负责删除旧 checkpoint 或读取旧结构；`0053` 以前的 SQL 不再纳入迁移范围：

| 表 | 作用 | 关键约束 |
|---|---|---|
| `sys_protected_field_mode_state` | 持久化能力状态、运行模式、数据状态摘要、模式版本、旧模式、最近一次原因、切换人和审批人 | 运行范围唯一；模式版本单调递增；全局和租户 / 字段粒度不得重叠生效；`data_state` 只作切换前摘要，不能替代按 owner type + field code 的批量任务明细 |

`sys_protected_field_operation_audit` 暂不新增。它只作为后续治理操作审计的演进项，不在第一阶段实施。

专用操作审计表延后期间，管理端动作必须满足最低审计要求：

- `authorization-server` 的管理入口使用 `@OptLogRecord` 记录 `sys_operate_log`，不绕过现有操作日志切面直接拼 `OperateLogService.record()`；
- 日志记录操作类型、范围、旧模式、目标模式、模式版本、操作者、审批人、原因码、结果码和失败原因码；
- 不得记录明文、密钥、Envelope 或完整密文；
- `mode_state` 是切换结果的同步事务事实；它必须保存最新一次操作类型、范围、旧模式、目标模式、`modeVersion`、操作者、审批人、原因码和结果码，用于操作日志监听器失败后的最低可追溯；
- 不要求 `@OptLogRecord` 生成的 `sys_operate_log` 和 `mode_state` CAS 在同一个数据库事务。现有 `OptLogListener` 消费注解事件后使用 `REQUIRES_NEW` 写入，且审计失败不能改变已完成业务；若改写成同事务直写，会破坏现有审计边界；
- 切换确认方法不做额外的多表事务提交；预检在 CAS 前完成，CAS 单条更新包含完整切换元数据并提交。`@OptLogRecord` 记录该结果后，操作日志持久化失败必须产生治理告警。

### 5.5 一键任务功能表

一键加密 / 解密采用持久化任务，不用 HTTP 请求承载整个批处理，也不用 `mode_state` 假装表达任务状态。这些表是功能状态，不是延后的 `sys_protected_field_operation_audit`：

| 表 | 作用 |
|---|---|
| `sys_protected_field_bulk_task` | 任务 ID、操作类型、租户范围、活动互斥键、状态、执行实例、锁令牌、操作者、原因、总数、成功数、失败数、隔离数、开始 / 结束时间和乐观锁版本 |
| `sys_protected_field_bulk_task_field` | 任务内每个 `owner_type + field_code` 的数据状态、总数、处理数、成功数、失败数和隔离数 |

两张表都在阶段 7 随一键能力交付，仍在统一 SQL 迁移目录维护 MySQL 与 Kingbase 双方言。5 张历史迁移辅助域表继续保留，其中旧 `sys_protected_field_migration_checkpoint` 废弃，由 `sys_protected_field_migration_task_checkpoint` 替代；failure / isolation / manual correction 仍是异常处理事实，lock 仍是全局租约锁。任务表和任务字段表保存本次治理任务的汇总状态，不替换这些历史辅助域表。

## 6. 运行模式设计

### 6.1 管理端运行状态模型

运行模式不由启动配置固定，最终由 `apollo-user-web` 管理端统一管理。启动配置只承担三个作用：

1. 状态表为空时初始化首个安全状态；
2. 校验当前持久化状态所需的 Bean、Provider、Key 和表结构；
3. 提供数据库不可用时的进程兜底策略，不允许绕过治理状态写入新配置。

首次初始化示例：

```yaml
apollo:
  data-protection:
    bootstrap:
      initial-mode: PROTECTED
      initial-scope: GLOBAL
      allow-initial-direct: false
```

`initial-mode` 只在 `sys_protected_field_mode_state` 没有对应记录时写入一次。初始化完成后，运行模式以数据库治理状态为准；修改 Nacos、环境变量或 Jar 内配置不会直接切换已初始化环境的运行模式。

初始化不能只执行 `initial-mode` 写入。首次建表时必须先推导当前 `tenant_id + owner_type + field_code` 的数据状态：全新空范围可以按配置初始化；存量数据全部为 `PROTECTED` 且投影完整时初始化 `PROTECTED`；存量数据全部为 `PLAIN` 且没有活跃投影时，只有在部署清单显式授权后才能初始化 `DIRECT`；出现 `MIXED / CONVERTING / INVALID` 或投影不完整时不做隐式初始化，启动门禁必须失败并要求先执行修复或迁移预案。这样既能保证未开启保护的部署继续直写，也不会把半量保护数据误判成可安全直读。

状态层取值必须满足固定矩阵：`DISABLED` 只允许对应运行范围为 `DIRECT`；`ENABLED` 允许 `PROTECTED / DIRECT`，治理任务运行期间允许 `MIGRATION`。`DISABLED + PROTECTED`、`DISABLED + MIGRATION` 都是非法状态，启动和管理端 CAS 都要拒绝。

治理状态分三层，三层都可以被管理流程驱动，但更新方式不同：

| 状态层 | 取值 | 管理方式 | 作用 |
|---|---|---|---|
| 能力状态 | `ENABLED` / `DISABLED` | 管理端受控切换 | 决定是否加载和允许保护治理能力；`DISABLED` 时业务直写，不因缺少 Provider 或 Key 报错 |
| 运行模式 | `PROTECTED` / `DIRECT` / `MIGRATION` | 管理端任务确认后切换 | 决定普通业务读写路径；`MIGRATION` 只允许治理任务进入 |
| 数据状态 | `PLAIN` / `PROTECTED` / `CONVERTING` / `MIXED` / `INVALID` | 批量任务按 owner type + field code 推进 | 决定该范围历史数据能否按目标模式安全读取 |

运行时读取状态的方式：

```text
业务请求开始
    → 读取本地模式快照
    → 快照带 modeVersion
    → 选择 ProtectedModeOperations / DirectModeOperations / 拒绝普通请求
    → 完成本次业务操作

治理任务确认切换
    → 全局锁
    → 校验数据状态
    → 数据库 CAS 更新 modeVersion
    → 发布状态版本
    → 各实例刷新本地快照
```

`modeVersion` 用于避免多实例使用不一致状态。切换期间必须先停止普通写入、进入维护窗口，或实现按记录版本的双写协议；不允许同一记录同时被旧模式请求、新模式请求和批量转换修改。

持久化状态表至少包含：

```text
sys_protected_field_mode_state
    scope_type / scope_id
    feature_status
    runtime_mode
    mode_version
    previous_mode
    reason_code
    operator_id
    approved_by
    switched_at
    last_result_code
```

第一阶段 `mode_state` 先按全局 scope 实现，但批量任务按当前租户执行。全局运行模式与租户任务数据状态可能短期不一致：某个租户转换中时，全局摘要应是 `CONVERTING` 或 `MIXED`，只有所有相关 `tenant_id + owner_type + field_code` 达到目标状态并校验通过，才允许全局 `mode_state` 切换。表结构必须预留租户、owner type 和 field code 粒度，避免后续从全局开关改成字段级开关时破坏业务调用契约。

### 6.2 模式定义

支持：

| 模式 | 写入 | 读取 | 失败语义 |
|---|---|---|---|
| `PROTECTED` | 加密、索引、脱敏、版本和投影 | 掩码、索引或受控解密 | fail-closed |
| `DIRECT` | 原始明文直写，不生成保护投影 | 直接读取业务明文列 | 业务数据库失败仍报错 |
| `MIGRATION` | 由迁移任务按范围转换 | 只允许任务化读取 | 任务失败隔离或回滚 |

状态表为空时的初始化规则：

```text
非生产：可显式初始化 DIRECT，保证业务继续运行
生产：默认初始化 PROTECTED；如必须初始化 DIRECT，需要环境允许项、原因和审批记录
```

### 6.3 PROTECTED 模式

调用链：

```text
UserCenterProtectionOperations
    → ProtectedModeOperations
    → ProtectionTransactionOperations
    → EmbeddedDataProtectionClient
    → ProtectionOrchestrator
    → 业务回调 + 保护投影
```

要求：

- Embedded Client 必须存在；
- 策略、Provider、Key、Binding 必须通过启动门禁；
- 保护失败不执行业务回调；
- 业务回调失败时整体回滚；
- 投影写入失败时整体回滚；
- 禁止自动切换到 DIRECT。

### 6.4 DIRECT 模式

DIRECT 是显式关闭保护模式，不是故障回退。

写入：

```text
业务明文列：写入原始值
密文 Envelope：不写
 eq_idx：不生成
masked_value：不写
keyVersion：不写
sys_protected_field_value：不新增或更新
```

更新：

- 不调用 `ProtectionTransactionOperations`；
- 不把掩码值识别为“保留旧值”；
- 调用方必须提交真实业务值；
- 保护投影由明确迁移/清理任务处理，不在普通更新中隐式删除。

读取：

- 不调用 decrypt；
- 不生成检索 token；
- 不执行保护字段掩码投影；
- 外部接口仍然必须遵守业务权限和展示规则。

安全边界：

```yaml
apollo:
  data-protection:
    bootstrap:
      initial-mode: DIRECT
      allow-initial-direct: true
      direct:
      allowed: true
      reason: local-development
```

生产默认禁止初始化 DIRECT；运行期从 `PROTECTED` 切换到 `DIRECT` 必须走管理端治理任务、解密/数据一致性校验、管理员确认。第一阶段通过 `mode_state` 保存最新结果，管理入口通过 `@OptLogRecord` 写入现有 `sys_operate_log`；专用治理操作审计表延后。

### 6.5 保护异常与关闭模式的区别

以下情况属于保护失败，必须拒绝写入：

- `PROTECTED` 模式下 Provider 不存在；
- Key 不可解析；
- Policy 加载失败；
- Binding 缺失；
- 加密、索引或脱敏失败；
- Embedded Client 运行时异常；
- 保护投影写入失败。

以下情况才允许继续运行：

- 持久化治理状态明确为 `DIRECT` 或能力状态为 `DISABLED`；
- 当前环境允许该状态；
- 业务数据库和业务 Repository 正常；
- 业务回调本身成功。

禁止：

```text
PROTECTED + 保护异常 → 自动 DIRECT
```

### 6.6 Bean 装配与运行时路由

不得再用 `@ConditionalOnProperty` 根据启动配置二选一创建运行策略。`ProtectedModeOperations` 和 `DirectModeOperations` 应同时可装配，由 `ProtectionModeRouter` 根据持久化状态快照选择。Embedded 相关 Bean 使用 `ObjectProvider` 延迟解析：

```java
@Bean
public UserCenterProtectionOperations userCenterProtectionOperations(
        ProtectionModeStateStore stateStore,
        ObjectProvider<ProtectedModeOperations> protectedOperations,
        ObjectProvider<DirectModeOperations> directOperations) {
    return new ProtectionModeRouter(stateStore, protectedOperations, directOperations);
}
```

装配约束：

- `DISABLED` / `DIRECT` 状态下没有 Embedded Client、Provider 或 Key 也能启动；
- 持久化状态是 `PROTECTED` 但 Embedded 依赖缺失时启动失败，避免实例对外表现为可服务但实际无法执行保护；
- 管理端切换到 `PROTECTED` 前必须先通过依赖和数据状态预检；预检失败时保持旧模式；
- 禁止缺少依赖时把 `PROTECTED` 自动解释为 `DIRECT`；
- `ProtectionModeStateStore` 必须提供带版本的原子读取和刷新接口。

多实例切换不能只靠“稍后刷新”。受控切换必须持有全局锁并发布 `SWITCHING + 新 modeVersion`；普通业务写入读到切换窗口时必须返回明确的治理冲突，不能继续按旧模式提交。业务写入事务开始前读取快照，提交前校验快照版本仍有效；校验失败时回滚并提示重试。读请求允许短窗口快照，但必须设置最大陈旧阈值、刷新失败指标和版本滞后告警。


## 7. 字段目录与实体注册

### 7.1 目录接口

新模块定义：

```java
public interface ProtectedEntityCatalog {

    Collection<ProtectedEntityDescriptor> descriptors();
}
```

描述符至少包含：

```text
ownerType
fieldCode
entityClassName 或宿主注册标识
physicalField
ciphertextColumn
projectionField
maskRule
purpose
```

`data-protection-adapter` 不直接引用 User Center 业务 Entity；由 `authorization-server` 提供宿主注册实现。

### 7.2 启动门禁

启动时校验：

- 每个受保护字段都有 PolicyBinding；
- 每个 Binding 都能解析描述符；
- Profile、Provider 和 KeyVersion 可用；
- 业务列与投影列映射完整；
- 不存在重复 owner/field；
- DIRECT 模式只跳过保护运行时校验，不跳过业务目录的结构校验；
- 目录变更不能静默扩大保护范围。

## 8. 查询、明文揭示与历史迁移

### 8.1 查询

第一阶段保留现有 `@ProtectedOperation`，不重新设计注解。

`PROTECTED`：

```text
明文精确条件
    → eq_idx
    → 清理查询 DTO 明文
    → 查询
    → 批量回填 masked_value
```

`DIRECT`：

```text
原始查询条件
    → 不生成 eq_idx
    → 不清空明文查询字段
    → 不执行保护投影
```

DIRECT 兼容行为必须由 adapter 提供，不能因为保护 Bean 不存在导致查询入口启动失败。

### 8.2 明文揭示

明文揭示业务仍留在 `authorization-server`，因为它需要：

- 业务记录查找；
- 管理员身份和权限；
- purpose/reason 校验；
- 业务审计语义；
- HTTP/Dubbo 响应模型。

adapter 只提供：

- 通用 decrypt 委托；
- 审计存储适配；
- 受控结果模型；
- 限流和失败边界。

DIRECT 模式下不需要 decrypt，但权限和审计仍然不能自动关闭。

### 8.3 历史迁移

历史迁移编排留在 `authorization-server`，adapter 提供：

- `sys_protected_field_migration_task_checkpoint` 存储；
- `sys_protected_field_migration_lock` 租约存储；
- `sys_protected_field_migration_failure` 与 `sys_protected_field_migration_isolation` 存储；
- `sys_protected_field_manual_correction` 查询、导出数据和状态数据存储；
- 保护转换调用；
- 投影写入适配。

`MIGRATION` 不作为普通请求写入模式使用，只能由受控迁移任务进入。

职责边界如下：

| 职责 | 归属 | 说明 |
|---|---|---|
| 选择扫描的 owner type、field code、租户和批次 | `authorization-server` | 业务字段目录和动态属性映射留在宿主 |
| 记录 checkpoint、推进 cursor、乐观锁 | `data-protection-adapter` | 保持 `last_record_id`、`version`、`completed` 语义，并增加任务和批次维度 |
| 获取和释放迁移 lock | `data-protection-adapter` | 保持 lock name、owner、lease 到期语义 |
| 判定失败、隔离和人工修正结果 | `authorization-server` | 使用 adapter 的通用结果码，不做业务猜测 |
| 写 failure、isolation、manual correction | `data-protection-adapter` | 只按宿主给定的原因码和状态持久化 |
| 读取旧明文 / 旧密文 | `authorization-server` + adapter 端口 | 业务记录查找在宿主，解密能力通过受控端口适配 |
| 明文转密文、生成 `eq_idx` 和掩码 | `data-protection-adapter` | 复用 Embedded，不复制算法 |
| 写入保护投影 | `data-protection-adapter` | 与迁移业务更新保持同一事务语义 |
| HTTP/Dubbo 触发、导出和权限控制 | `authorization-server` | adapter 不暴露 Controller 或 Dubbo 接口 |

禁止把 `HistoricalProtectedFieldMigrationCoordinator`、业务 Entity 查询、旧数据解密策略或迁移 Controller 移入 adapter。adapter 的历史迁移边界是“存储、转换、投影持久化端口”，不是迁移业务编排。

## 9. 实施阶段

### 阶段 0：基线盘点

目标：不改变代码行为，完成依赖和调用清单。

盘点：

- Embedded Bean 和配置；
- `ProtectionTransactionOperations` 所有注入点；
- `DataProtectionClient` 直接注入点；
- `@ProtectedOperation` 使用点；
- 保护 Entity、Mapper、Repository；
- 明文揭示和历史迁移入口；
- 所有 `sys_protected_*` 相关 SQL；
- `apollo-auth` 对 User Center 的实际调用边界。

交付：

```text
docs/implementation-plans/data-protection-adapter-baseline.md
```

### 阶段 1：创建 Maven 模块

- 根 POM 增加模块；
- 创建 adapter POM；
- 接入 `apollo-data-protection-embedded`；
- 配置资源、Mapper 扫描和主应用同根包装配；
- 新增 `sys_protected_field_mode_state` MySQL 与 Kingbase 双方言迁移，占用统一迁移目录的下一个可用序号；该表是全新表，没有历史数据迁移；
- 按第 5.4 节新增 `sys_protected_field_migration_task_checkpoint` 双方言 DDL；不处理旧 `sys_protected_field_migration_checkpoint`，新表只建结构，任务化读写在后续阶段接入；
- 添加模块边界测试；
- 不迁移业务代码。

验收：

- adapter 单独编译通过；
- `authorization-server` 仍可启动；
- `sys_protected_field_mode_state` 和 `sys_protected_field_migration_task_checkpoint` 在 MySQL 和 Kingbase 均可重复执行受控迁移，唯一键和模式版本约束生效；
- 无 `adapter → authorization-server` 依赖。

### 阶段 2：迁移保护投影持久化

迁移：

- `sys_protected_field_value` 运行期访问代码；
- 审计表访问代码；
- `sys_protected_field_migration_task_checkpoint` 访问代码；
- `sys_protected_field_migration_failure` 访问代码；
- `sys_protected_field_migration_isolation` 访问代码；
- `sys_protected_field_migration_lock` 访问代码；
- `sys_protected_field_migration_lock` Entity、Mapper 和 Repository，`tryAcquire` 保留条件更新语义；
- `sys_protected_field_manual_correction` 访问代码；
- Mapper XML 和资源；
- Store Adapter。

保持：

- `sys_protected_field_value`、`sys_protected_field_reveal_audit`、failure、isolation、manual correction 和 lock 的表名、列名、唯一键、索引和租户处理语义不变；
- 新任务化 checkpoint 使用 `sys_protected_field_migration_task_checkpoint`，唯一键为 `task_id + owner_type + field_code`；
- checkpoint 按任务表中的租户范围显式过滤，不依赖请求态租户上下文；
- failure 的无租户过滤语义不变；
- isolation / manual correction 的既有租户处理语义不变；
- lock 的全局租约语义不变；
- 除旧 checkpoint 替换为新表外，其余 SQL 语义不变；
- 事务管理器不变；
- 数据库迁移脚本位置不变。

验收：

- 投影读写测试通过；
- 新 checkpoint 按任务隔离推进、旧 checkpoint 不再被代码访问、failure 状态、isolation 登记、manual correction 状态和 lock 租约测试通过；
- lock 使用 MyBatis Plus 后，条件更新、唯一键冲突、租约过期接管和持有者续期行为与 JdbcTemplate 版本一致；
- Mapper XML 在最终 Jar 可加载；
- `authorization-server` 编译产物不再包含旧包下的保护表持久化实现；
- 事务回滚测试通过。

### 阶段 3：加入统一函数式门面

- 实现 `ProtectedSubject`；
- 实现 `UserCenterProtectionOperations`；
- 委托现有 `ProtectionTransactionOperations`；
- 实现 `ProtectedModeOperations`；
- 实现 `DirectModeOperations`；
- 实现 `ProtectionModeStateStore` 和 `ProtectionModeRouter`；
- 初始化 `sys_protected_field_mode_state`；
- 加入启动门禁和模式日志。

验收：

- PROTECTED 结果与迁移前逐字段一致；
- DIRECT 不调用 Embedded Client；
- 保护异常不降级明文。
- 初始化只写入空表，已有环境不覆盖 `modeVersion` 和运行模式。

### 阶段 4：切换业务 Service

按领域逐批替换：

1. User；
2. Enterprise；
3. EnterpriseAuth；
4. EnterpriseSubject；
5. SocialUser；
6. Organization 动态保护属性；
7. 批量写入和特殊更新入口。

每批必须保持：

- 原 tenant 来源；
- 原 owner type；
- 原 owner ID；
- 原 clear field 行为；
- 原业务事务；
- 原返回值和异常语义。

验收：

- 业务 Service 不再直接注入底层保护类；
- 保护写入和业务写入仍在同一事务；
- 保护失败时业务 Repository 回调不执行。

### 阶段 5：字段目录 SPI 化

- 将直接引用业务 Entity 的注册改为 `ClassPathProtectionCatalogLoader + ProtectedEntityCatalog`；
- adapter 加载 `protection/protected-fields.json`、`protection/dynamic-protected-attributes.json` 和 `protection/protection-policy.json`；
- 由 `authorization-server` 提供 `BusinessProtectedEntityRegistry`，把 JSON 中的 `entityName` 映射为业务扫描和字段读写入口；
- adapter 只消费 JSON 描述符和宿主注册接口，不复制或另存 JSON 目录；
- 启动期执行双向 Binding 校验；
- 动态属性显式区分物理字段编码和保护字段编码。

验收：

- adapter 不依赖 authorization-server Entity；
- 字段映射缺失启动失败；
- 未登记字段不能被保护或查询。

### 阶段 6：收紧依赖和回归

- 删除业务 Service 对 `ProtectionTransactionOperations` 的直接依赖；
- 删除 authorization-server 对保护投影 Entity/Mapper/Repository 的直接依赖；
- 删除 authorization-server 对历史迁移辅助表 Entity/Mapper/Repository 实现的直接依赖；
- 增加 ArchUnit 依赖守卫；
- 增加 `DISABLED`、`DIRECT`、`PROTECTED` 和迁移中间态的状态矩阵测试；
- 回归明文揭示、迁移、掩码、精确查询和批量写入；
- 删除或改写旧保护持久化代码的宿主测试，避免旧类残留造成双实现。

### 阶段 7：管理端运行切换治理

- adapter 提供模式状态、预检、全局锁和版本发布端口；
- 新增 `sys_protected_field_bulk_task` 和 `sys_protected_field_bulk_task_field` MySQL 与 Kingbase 双方言迁移；任务表包含活动互斥键、租户范围、执行实例和锁令牌；
- 使用阶段 1 已创建的 `sys_protected_field_migration_task_checkpoint`，唯一键为 `task_id + owner_type + field_code`；同步更新第 10.3 节的断点测试；
- 同一发布内删除 `/admin/protection/historical-migration` 旧入口和旧 checkpoint 表访问代码，避免与 `/admin/data-protection` 形成两个任务事实来源；
- `authorization-server` 提供管理端 HTTP API、权限校验、二次确认和任务编排；
- 一键加密 / 解密采用“HTTP 创建任务 → 后台调度执行 → HTTP 查询任务状态”的异步模型；
- 调度沿用现有 Spring `@Scheduled` 轮询，authorization-server 定义 `DataProtectionBulkTaskPoller`；不新增调度模块；该定时任务只使用数据库租约锁，不叠加 `LockTemplate`；
- `authorization-server` 管理入口使用 `@OptLogRecord` 记录治理动作；`apollo-user-web` 暂时基于现有操作日志页面查询，不新增专用审计页面；
- `apollo-user-web` 提供一键加密、一键解密和开关管理页面；
- 实现 `ENABLED/DISABLED`、`PROTECTED/DIRECT/MIGRATION` 和数据状态三层模型；
- 管理端确认切换后通过数据库 CAS 递增 `modeVersion`，多实例刷新本地快照；
- 迁移任务使用新 checkpoint 表，并继续使用 lock、failure、isolation 和 manual correction 表。
- 生产一键任务前完成备份 / 可恢复快照、维护窗口、审批和部分批次回滚演练。

验收：

- 管理端可以从 `DIRECT` 受控切换到 `PROTECTED`，也可以从 `PROTECTED` 受控切换到 `DIRECT`；
- 同一时刻只能有一个活动批量任务；实例崩溃后，另一个实例只能等锁租约过期并从 checkpoint 恢复；
- 任务进度接口能返回任务状态和每个 owner type + field code 的处理数、成功数、失败数和隔离数；
- 运行模式变更不要求重启进程；
- 缺少 Embedded 依赖时不能切换到 `PROTECTED`；
- 保护异常不能自动切换到 `DIRECT`；
- 切换窗口内业务写入被显式拒绝或串行化，多实例不能继续用旧 `modeVersion` 写入受影响记录；
- 所有模式变更入口都有 `@OptLogRecord` 留痕，`mode_state` 保留最新结果；操作日志写入失败产生告警，但不会回滚已经提交的切换 CAS；
- 专用 `sys_protected_field_operation_audit` 不在本阶段交付。

## 10. 测试与验收标准

### 10.1 模块构建

```bash
cd /Users/zhouxinlei/IdeaProjects/apollo-user-project/spark-iam-server
mvn -pl data-protection-adapter -am test
mvn -pl authorization-server -am test
```

### 10.2 PROTECTED 模式

必须通过：

- 保存生成密文、索引、掩码和版本；
- 更新能够区分新明文、保留掩码和清空字段；
- 批量保存不产生部分保护结果；
- 保护失败时业务回调不执行；
- 业务回调失败时业务表和投影全部回滚；
- Provider、Key、Policy 缺失时启动失败；
- 精确查询和列表掩码保持现有结果；
- 明文揭示审计保持同步 fail-closed。

### 10.3 历史迁移表

必须通过：

- 新任务化 checkpoint 按任务首次创建、重复读取、cursor 推进、乐观锁冲突和完成标记与设计一致；同一字段只能存在当前任务的一条断点；
- lock 的首次获取、重复获取、租约到期接管、持有者续期和释放与当前行为一致；
- failure 只记录字段级失败、原因码和状态，不写入异常堆栈或敏感明文；
- isolation 的唯一键防止同一 `owner_type + field_code + record_id` 重复登记；
- manual correction 的唯一键、状态、清空时间和导出行保持现有语义；
- `MIGRATION` 不能被普通业务请求激活；
- 迁移投影写入与业务数据更新在同一事务下回滚；
- `/admin/protection/historical-migration` 旧入口在同一发布内删除；`/admin/data-protection` 新入口的权限、审计和响应结构通过验收；

### 10.4 管理端模式治理

必须通过：

- 状态表为空时按环境初始化，重复启动不会覆盖治理状态；
- 初始化前完成存量数据状态推导；`MIXED / CONVERTING / INVALID` 或投影不完整时不会隐式初始化，`DISABLED + PROTECTED / MIGRATION` 等非法矩阵被拒绝；
- `DISABLED` / `DIRECT` 下没有 Embedded Client、Provider 或 Key 也能启动和保存业务数据；
- 持久化状态为 `PROTECTED` 但 Embedded 依赖缺失时启动失败或拒绝切换；
- `modeVersion` 采用数据库 CAS 递增，并发确认切换只有一个成功；
- 多实例能在有限时间内刷新到同一模式版本；
- 版本不一致期间的新写入能被识别、拒绝或进入补偿队列；
- `PROTECTED → DIRECT` 前数据状态必须校验为可安全直读；
- `DIRECT → PROTECTED` 前保护投影和数据状态必须校验完整；
- 管理端权限、原因、二次确认和审批记录不能被绕过；
- 每次创建、预检失败、暂停、恢复、确认、完成、失败和回滚决策都通过 `@OptLogRecord` 写入现有 `sys_operate_log`；
- `sys_protected_field_mode_state` 只保存最新一次结果，且并发 CAS 只有一个成功；
- `sys_operate_log` 与 `mode_state` CAS 不做同事务耦合；确认切换后的操作日志监听器失败必须触发治理告警；
- 专用 `sys_protected_field_operation_audit` 延后不阻塞运行切换。
- 一键任务创建接口只写任务并返回 `taskId`，不在 HTTP 线程内处理全量数据；
- 同一时刻第二个活动任务创建或调度会被拒绝；
- 并发调度实例只竞争数据库租约；认领失败的一方立即返回，不等待分布式锁，批处理期间不持有长事务或行锁；
- `/admin/protection/historical-migration` 旧入口与 `/admin/data-protection` 不在同一发布内共存；
- 调度器崩溃后，锁过期恢复只能从 checkpoint 继续，不重复处理已成功批次；
- 批次业务数据、投影、checkpoint 和明细进度在同一事务回滚；任务汇总落后时可由明细事实重算；
- 锁续期失败后旧实例不能开启下一批次，锁过期后新实例只能通过带实例和令牌的条件更新接管；
- 暂停请求只在批次边界生效，恢复前重新校验模式、数据和依赖；
- 任务状态接口能返回每个 owner type + field code 的处理数、成功数、失败数和隔离数；
- 明细数据状态推导能识别 `PLAIN`、`PROTECTED`、`CONVERTING`、`MIXED` 和 `INVALID`。

### 10.5 DIRECT 模式

必须通过：

- 没有 Embedded Client 也能启动；
- 业务保存、更新、删除继续运行；
- 不调用 Provider 和 Key；
- 不写密文、`eq_idx`、`masked_value` 和版本；
- 不执行保护查询投影；
- 不把保护异常伪装成 DIRECT；
- 生产环境未显式允许时启动失败或拒绝 DIRECT 配置；
- 业务数据库失败仍正常返回业务错误。

### 10.6 `apollo-auth` 兼容性

必须确认：

- Maven 依赖不增加 `spark-iam-server` 内部 adapter；
- 业务请求和响应结构不变；
- `apollo-auth` 不收到密文、索引和密钥信息；
- User Center 返回掩码值时 `apollo-auth` 不重复解密；
- `spark-iam-server` 内部保护模式切换不改变 `apollo-auth` 的业务接口；
- User Center 停止保护时，`apollo-auth` 仍可以按原业务协议运行。
- 明文暴露边界以 `authorization-server` 的受保护字段目录为准：目录内字段在 `PROTECTED` 下按掩码或显式揭示返回，在 `DIRECT` 下只按既有业务接口语义、调用方权限和业务授权返回已存储的业务明文；
- `apollo-auth` 不因为关闭保护获得绕过 User Center 授权的批量明文能力；密文、`eq_idx`、密钥和 Envelope 仍然禁止返回。

### 10.7 架构守卫

增加静态规则：

```text
authorization-server 禁止直接依赖 DataProtectionClient
authorization-server 禁止直接依赖 EmbeddedDataProtectionClient
authorization-server 禁止直接依赖 ProtectedFieldValueRepository
authorization-server 禁止直接依赖 sys_protected_field_migration_* 表的 Entity、Mapper 或 Repository 实现
authorization-server 禁止注册 /admin/protection/historical-migration
data-protection-adapter 禁止依赖 authorization-server
data-protection-adapter 禁止依赖 HistoricalProtectedFieldMigrationCoordinator
data-protection-adapter 禁止定义 Controller 或 Dubbo 接口
DataProtectionAdminController 的模式切换和任务生命周期写方法必须存在 @OptLogRecord
apollo-auth 禁止依赖 data-protection-adapter
authorization-server 禁止通过配置中心直接覆盖数据库中的运行模式
```

补充文件级检查：

```text
authorization-server/src/main/java/**/protection/infrastructure/entity/
    不允许存在 ProtectedFieldValue、ProtectedFieldRevealAudit
    不允许存在 HistoricalProtectedFieldMigrationCheckpoint、HistoricalProtectedFieldMigrationTaskCheckpoint、HistoricalProtectedFieldMigrationFailure、HistoricalProtectedFieldMigrationIsolation
    不允许存在 HistoricalProtectedFieldManualCorrection

authorization-server/src/main/java/**/protection/infrastructure/mapper/
    不允许存在上表对应的 Mapper

authorization-server/src/main/java/**/protection/infrastructure/repository/
    不允许存在上表对应的 RepositoryImpl
```

## 11. 发布与回滚

### 发布顺序

1. 发布或确认现有 `apollo-data-protection-embedded`；
2. 执行 `sys_protected_field_mode_state` 双方言迁移；
3. 发布 User Center adapter 模块；
4. 构建包含 adapter 的 authorization-server Spring Boot Jar；
5. 首次部署时按环境初始化治理状态；已初始化环境必须保留当前 `modeVersion` 和运行模式；
6. 执行保护投影、揭示审计、模式路由和历史迁移辅助表读写回归；
7. 一键能力发布前，再执行 `sys_protected_field_bulk_task` 与 `sys_protected_field_bulk_task_field` 双方言迁移；
8. 同一发布内删除 `/admin/protection/historical-migration` 旧 Controller、旧页面调用和旧 checkpoint 访问代码；
9. 再按环境验证管理端 `DIRECT` 切换，但不作为默认状态。

发布前额外确认：

- 根 POM 已聚合 adapter；
- authorization-server POM 已依赖 adapter；
- 最终可执行 Jar 中包含 adapter 类和 Mapper 资源；
- 运行环境数据库已具备 7 张保护专属表的既有表结构；
- `/admin/data-protection` 发布包内不存在 `/admin/protection/historical-migration` 路由、旧 Controller 和旧 checkpoint Entity / Mapper / Repository；
- 管理端上线前已具备 `sys_protected_field_mode_state` 并完成初始化；`sys_protected_field_operation_audit` 不建表；
- 一键上线前已具备两张任务表；任务表是功能状态表，不是操作审计表；
- `data-protection-adapter` 不新增独立部署进程或数据源，随 `spark-iam-server` 打包启动；与 `apollo-user-center` 的服务隔离由部署边界保证，不在 adapter 内引入跨服务调用。

### 回滚

回滚只允许回到上一个已经验证的 User Center 制品，不允许通过运行时开关把 PROTECTED 故障隐式切换为 DIRECT。

如果已经执行了 PROTECTED → DIRECT 的数据切换：

- 必须先记录切换范围和数据版本；
- 评估明文数据是否已产生；
- 回到 PROTECTED 前执行明文 → 密文迁移；
- 保护投影补建完成后再恢复 PROTECTED 写入；
- 不得直接切换配置后假设历史明文自动受保护。

## 12. 管理端治理与一键任务

`apollo-user-web` 的“平台管理”下新增独立左侧菜单“数据保护”。前端路由建议为 `/platform/data-protection`，后端 Controller 统一挂在 `/admin/data-protection`。菜单和按钮权限继续走现有平台菜单 / 资源模型，不新增前端鉴权机制。

- 一键加密：原始明文 / 历史明文批量转换为受保护数据；
- 一键解密：受保护数据按授权范围批量还原为业务明文，并进入不脱敏、不索引、不走保护写入的 `DIRECT` 形态；
- 审计：查看明文揭示、管理操作、模式变更、批量任务和失败处理记录；
- 一键开关：在满足数据一致性校验后，受控切换 `PROTECTED` 与 `DIRECT`。

### 12.1 调用边界

不允许前端直连 adapter，也不允许 adapter 变成管理服务：

```text
apollo-user-web
    → authorization-server 管理端 HTTP API
    → DataProtectionAdminApplicationService
    → data-protection-adapter 治理端口
    → EmbeddedDataProtectionClient / 保护表
```

职责：

| 层 | 职责 |
|---|---|
| `apollo-user-web` | 管理页面、二次确认、任务进度展示、审计列表展示；不判断保护模式，不接触密钥或明文结果 |
| `authorization-server` | 管理员权限、租户范围、用途和原因校验、二次确认、HTTP/Dubbo 接口、业务扫描范围和结果响应 |
| `data-protection-adapter` | 模式状态、批量加密/解密、任务锁、checkpoint、失败隔离、投影写入和治理审计存储 |
| `apollo-data-protection-embedded` | 真正的加密、解密、索引、掩码、Provider 和 Key 能力 |

adapter 继续不定义 Controller 或 Dubbo 接口；管理端协议仍由 `authorization-server` 拥有。

### 12.2 管理端 API 与异步任务

一键加密 / 解密不做成一个同步处理全部数据的接口。HTTP 只负责创建持久化任务和查询状态，真正批处理由 authorization-server 内的后台调度器执行：

| 方法 | 路径 | 用途 |
|---|---|---|
| `GET` | `/admin/data-protection/mode-state` | 查询能力状态、运行模式、数据状态摘要和 `modeVersion` |
| `POST` | `/admin/data-protection/mode/switch` | 预检通过且二次确认后，受控切换 `PROTECTED` / `DIRECT` |
| `POST` | `/admin/data-protection/tasks` | 创建一键加密或一键解密任务，立即返回 `taskId` |
| `GET` | `/admin/data-protection/tasks/{taskId}` | 轮询任务状态、进度、字段状态和失败 / 隔离计数 |
| `POST` | `/admin/data-protection/tasks/{taskId}/pause` | 批次边界暂停 |
| `POST` | `/admin/data-protection/tasks/{taskId}/resume` | 校验后从 checkpoint 恢复 |
| `POST` | `/admin/data-protection/tasks/{taskId}/cancel` | 批次边界取消；已完成任务不可取消 |

调度模型：

```text
管理端 POST 创建任务
    → 权限、租户、原因、二次确认和 JSON Binding 预检
    → sys_protected_field_bulk_task 写入 PENDING
    → 立即返回 taskId

@Scheduled(fixedDelay) DataProtectionBulkTaskPoller
    → 用数据库租约非阻塞认领可恢复任务和 sys_protected_field_migration_lock
    → 认领失败立即返回，不等待、不重试占用调度线程
    → 按任务范围分批转换
    → 每批更新业务表、投影、checkpoint、failure/isolation 和任务进度
    → 全部批次完成后进入 VERIFYING

管理端 GET 查询状态
    → 读取 bulk task + bulk task field
    → 返回 PENDING / RUNNING / PAUSED / VERIFYING / READY_TO_SWITCH / COMPLETED / FAILED / CANCELLED
```

调度沿用现有 Spring `@EnableScheduling` 和 `@Scheduled`。authorization-server 的 `administration/protection` 包内定义 `DataProtectionBulkTaskPoller`，使用短间隔 `fixedDelay` 轮询持久化任务；任务不是 cron 周期业务，cron 只负责触发轮询。适配模块只提供任务存储、批量转换和状态推进端口；轮询入口和业务扫描编排留在 authorization-server。

调度器运行在 authorization-server 进程内，不新增 `data-protection-scheduler` 或通用 `data-scheduler` Maven 模块，也不引入 Quartz / XXL-Job 依赖或独立调度进程。原因是 Spring 调度上下文属于最终启动的 authorization-server；独立 Maven 模块只会把“谁触发任务”和“谁扫描业务数据”拆到两个宿主里，增加依赖反向和装配成本，却没有解决可靠性问题。

一种定时任务只允许一种所有权锁。数据保护批量任务是必须跨实例、跨重启恢复的状态任务，唯一所有权锁是 `sys_protected_field_migration_lock` 数据库租约；不再叠加 `LockTemplate` 调度门禁，也不引入其他分布式锁。数据库租约不是长事务行锁：认领和续期使用条件 `UPDATE`，SQL 返回后连接即可释放；批处理期间只保留租约记录和 `owner_instance / lock_token` 事实，不占用数据库事务或连接等待。认领超时固定为 0，锁已被持有或数据库不可用时直接跳过本轮，不阻塞调度线程或业务进程。

如果后续出现跨服务任务分发、管理端动态配置 cron、高频并行批处理或独立弹性伸缩需求，再单独评估统一调度平台；当前数据保护治理任务不满足引入成本。

前端查询状态使用轮询。首次可每 2 秒查询一次，运行中退避到 3–5 秒；进入终态后停止轮询。第一阶段不引入 WebSocket / SSE。

### 12.3 一键不是直接改配置

“一键”是创建受控治理任务，不是立刻修改运行模式。

开启保护：

```text
创建任务
    → 启动前校验字段目录、Provider、Key、租户范围和数据量
    → 获取迁移锁
    → 分批明文转密文并补建保护投影
    → 逐批记录 checkpoint / failure / isolation
    → 完成一致性校验
    → 管理员确认切换
    → 持久化目标模式 PROTECTED
```

关闭保护：

```text
创建任务
    → 启动前校验授权、原因、租户范围、可解密数据和不兼容状态
    → 获取迁移锁
    → 分批解密并回写业务明文列
    → 成功批次在同一事务清理对应保护投影；失败记录进入 isolation，不静默保留活跃投影
    → 逐批记录 checkpoint / failure / isolation
    → 完成一致性校验
    → 管理员确认切换
    → 持久化目标模式 DIRECT
```

切换期间必须停止或隔离普通写入，或实现带版本的双写协议。不允许业务写入、批量解密和模式切换同时修改同一记录。批量任务不能使用一个巨型事务；每个批次内的业务列、保护投影和 checkpoint 必须同事务提交或回滚。

### 12.4 任务与切换状态机

`sys_protected_field_bulk_task.status` 是任务状态，`sys_protected_field_mode_state` 是全局运行模式，两者不能混存。任务状态使用：

任务治理使用显式状态：

```text
PENDING
    → PRECHECK_FAILED
    → RUNNING
    → PAUSED
    → VERIFYING
    → READY_TO_SWITCH
    → SWITCHING
    → COMPLETED

任意执行阶段可进入：
FAILED
ROLLBACK_REQUIRED
CANCELLED
```

`READY_TO_SWITCH → SWITCHING` 完成后，才对 `sys_protected_field_mode_state` 执行带旧 `modeVersion` 的 CAS 更新。只有 CAS 成功的任务才能进入 `COMPLETED`。

约束：

- `PROTECTED → DIRECT` 只能由显式管理员任务触发；
- 保护运行时异常不允许自动触发开关；
- 生产环境需要独立的管理权限、环境允许项、原因和二次确认；
- 模式状态必须持久化并带版本号，不允许多个实例各自使用本地内存状态决定全局行为；
- 切换动作必须复用 `sys_protected_field_migration_lock` 或等价全局锁；
- 状态切换前必须保存旧模式、目标模式、范围、批次、操作者、时间和结果摘要；
- 切换失败必须停止后续批次，并提示需要补偿、重试或回滚，不能静默保留半量数据。
- `modeVersion` 快照过期或实例未完成刷新时，业务写入返回治理冲突；不允许静默按旧模式继续写入。

运行中受控切换必须使用 `sys_protected_field_mode_state`。该表归 `data-protection-adapter` 逻辑所有，仍由统一 SQL 迁移目录管理。`sys_protected_field_operation_audit` 延后；延后期间由 `authorization-server` 管理入口通过 `@OptLogRecord` 写入现有 `sys_operate_log`。Nacos 可以作为刷新通知通道，但不能作为运行模式的事实来源。

### 12.5 任务执行可靠性与并发边界

#### 12.5.1 任务唯一抢占与终态

阶段 7 的管理端操作只按当前租户创建任务，不做跨租户全库扫描。`sys_protected_field_bulk_task.scope_type` 固定为 `TENANT`，`scope_id` 来自管理端必有的租户上下文；后续如需要平台级任务，必须单独设计跨租户批次、进度隔离和租户拦截器绕行规则，不能复用当前实现默默扩大范围。

因此“一键加密 / 解密”的第一阶段语义是：一次任务覆盖当前租户内所有通过 JSON Binding 和批量转换授权的 `owner_type + field_code`，不是一次性扫描全库所有租户。接口不接收任意租户 ID；平台管理端切换租户后创建的任务，只处理切换后租户的数据。全局 `mode_state` 是运行路由治理范围，不是任务扫描范围；只有所有相关租户和字段的数据状态达到目标，才允许全局模式切换。

任务表增加 `active_scope_key` 这类活动互斥列：任务处于 `PENDING / RUNNING / PAUSED / VERIFYING / READY_TO_SWITCH / SWITCHING` 时统一写入 `ACTIVE`，进入 `COMPLETED / FAILED / CANCELLED / PRECHECK_FAILED / ROLLBACK_REQUIRED` 等终态时置为 `NULL`。该列建立唯一索引，创建接口用“插入 ACTIVE 任务”的数据库约束兜底；调度器再执行带 `status + owner_instance + lock_token` 的条件更新，把可恢复任务声明到当前实例。两个条件都失败时返回治理冲突，不能覆盖已有任务。

实例崩溃后的恢复条件是：任务仍处于可恢复状态、数据库迁移锁租约已过期、新实例通过条件更新成为 `owner_instance` 并生成新的 `lock_token`。不允许只凭“很久没有心跳”或进程内存判断接管。

#### 12.5.2 旧接口与旧 checkpoint 的收敛

当前没有生产环境需要保留旧数据，因此不采用扩展旧表或双读兼容方案。旧 `/admin/protection/historical-migration` 在发布内删除；页面和内部调用迁到 `/admin/data-protection`，运行期代码只访问新表 `sys_protected_field_migration_task_checkpoint`。旧表 `sys_protected_field_migration_checkpoint` 属于 `0053` 以前的 SQL，不由本计划的迁移脚本删除或迁移。

新 checkpoint 至少包含 `task_id`、`owner_type`、`field_code`、`last_record_id`、`last_batch_token`、`completed` 和 `version`，唯一键为 `task_id + owner_type + field_code`。`tenant_id` 不重复保存在 checkpoint 中；所有查询通过任务表的租户范围和 `task_id` 过滤，后台执行也不依赖请求态租户上下文。每个任务和字段只有一条断点；重跑或补偿只能推进同一个断点，不允许创建并行断点。

`0053` 是新的迁移基线，只创建新结构，不包含旧表删除或兼容检查。`0053` 以前的 SQL 不再进入本改造的迁移、重放或补丁范围；MySQL 和 Kingbase 只验证 `0053` 的重复执行安全性和最终结构。发布门禁仍要求运行期代码不再访问旧 checkpoint。

发布门禁按“同一发布内收敛”执行：同一个 authorization-server 制品必须同时包含 `/admin/data-protection`、新 checkpoint 访问代码，并已移除 `/admin/protection/historical-migration` 和旧 checkpoint 访问代码。不允许先发布新入口保留旧入口，也不允许先删旧入口但新入口仍在下一发布。

#### 12.5.3 批次幂等、事务边界和恢复

一个批次的业务列更新、保护投影写入 / 清理、checkpoint 推进和 `sys_protected_field_bulk_task_field` 进度必须在同一本地事务提交或回滚。任务汇总 `sys_protected_field_bulk_task` 可以独立事务更新，但重启或接管后必须先根据明细进度、checkpoint 和数据状态推导修正汇总；不允许把可能落后的汇总数当作继续处理的唯一事实。

`batch_token` 随任务和批次范围生成，失败重试沿用同一 token。正常路径靠“checkpoint 与数据写入同事务”保证不重复；补偿或人工修复必须携带 token 和旧结果码，由 adapter 拒绝同一 token 的重复成功提交。明文转密文和密文转明文可以按记录当前形态做幂等判断，但幂等判断不能替代事务边界，也不能把 `INVALID` 记录当成可转换明文。

暂停和取消只在批次边界生效。批次开始前读取任务状态并校验锁；批次执行中不响应暂停 / 取消。若管理端已把状态改为 `PAUSED / CANCELLED`，当前批次正常提交或回滚后，下一次条件更新会失败，任务实例释放锁并停止。恢复必须重新执行字段目录、Provider、Key、模式版本、数据状态和依赖预检。

#### 12.5.4 锁租约与时间语义

每种定时任务只使用一种所有权锁。数据保护批量任务只使用 `sys_protected_field_migration_lock`，不再叠加 `LockTemplate` 或其他分布式锁；暂停、恢复、取消和状态查询使用任务状态 CAS，不引入第二把任务锁。该租约必须用条件 `UPDATE` 非阻塞认领，获取超时为 0；认领失败立即结束本轮调度。批处理期间不得持有数据库事务或 `SELECT ... FOR UPDATE` 行锁，只依据未过期租约记录和 owner / token 继续执行。

该规则不要求本轮改造项目中已经只用 `LockTemplate` 的普通缓存任务。后续为数据保护域新增定时任务时，先按恢复语义二选一：无状态、可重复执行的短任务可用一把分布式锁；有状态、必须断点恢复的任务用一把数据库租约。禁止为同一任务类型组合两种锁。

调度器每个批次前执行条件续期：只有 `lock_owner = 当前 owner_instance` 且租约未过期才延长 `locked_until`。租期必须大于最大批次执行预算加心跳间隔；预计剩余租约不足以覆盖下一批次时先续期，续期失败立即停止并保持批次事务未开始。持有者释放锁同样必须携带 owner 和 token 条件。

如果实例在批次提交后、状态汇总前失去租约，数据批次已完整提交，新实例可以从 checkpoint 安全恢复；如果实例在批次事务中失去租约，数据库事务仍会原子提交或回滚。不允许旧持有者在续期失败后开启新批次。时间比较统一使用数据库时间或明确的时钟偏移阈值，避免多实例本机时钟直接竞争。

#### 12.5.5 范围、写入阻断和异常数据

`MIGRATION` 的第一阶段语义是阻断受影响业务写入，而不是实现双写协议。租户任务运行时，当前租户对应 owner 的受保护字段普通写入返回治理冲突；无关业务写入继续运行。全局 `MIGRATION` 时，所有命中受保护目录的普通写入拒绝。等字段粒度 `mode_state` 后续落地，才允许进一步缩小阻断范围。

`INVALID`、未处理 failure 和活跃 isolation 是切换预检的阻塞项。一键加密 / 解密必须先隔离、修复或人工确认这些记录；`INVALID` 不能按明文转换，也不能按有效密文解密。DIRECT 任务只在成功批次清理对应活跃投影；切换前仍要校验没有业务明文与活跃投影不一致的记录，避免后续恢复 `PROTECTED` 时把陈旧投影当作事实。

#### 12.5.6 可观测性和发布保护

阶段 7 至少提供以下指标或结构化告警：活动任务数量、批次耗时、失败和隔离增量、锁续期失败、锁租约被接管、暂停 / 取消等待批次数、`modeVersion` 刷新失败、实例版本滞后、明细数据状态与摘要不一致、`INVALID` 增量和操作日志写入失败。

生产执行一键加密 / 解密前必须有业务表和保护投影的备份或可恢复快照、维护窗口、审批留痕和明确回滚责任人。回滚演练必须覆盖“批次已部分提交、任务失败、锁被接管”的场景；只验证全量成功路径不满足上线条件。

### 12.6 数据状态口径

`PLAIN / PROTECTED / CONVERTING / MIXED / INVALID` 有两层含义：

1. **明细数据状态**按 `tenant_id + owner_type + field_code` 推导，来源是业务表、`sys_protected_field_value`、任务字段表、checkpoint、failure 和 isolation，不是靠某一个字段手工维护。
2. **`mode_state.data_state`** 是本次准备切换范围的推导结果摘要，用于路由和切换预检；它不是明细状态的存储点。

判定口径：

| 状态 | 判定 |
|---|---|
| `PLAIN` | 业务列保存可继续直写的业务明文，且没有有效保护投影；一键解密完成后的目标状态 |
| `PROTECTED` | 业务列保存受保护形态，且投影、`eq_idx`、masked_value、profile 和 keyVersion 完整；一键加密完成后的目标状态 |
| `CONVERTING` | 活动任务尚未完成，checkpoint 或任务字段进度未到完成点 |
| `MIXED` | 同一范围内同时存在两种形态、投影缺失、业务值与投影记录数不一致，或存在未处理失败 |
| `INVALID` | Envelope 无法解析 / 解密、投影成为孤儿、profile 或 keyVersion 不可用、投影数据与 Binding 不一致 |

推导方式优先使用 SQL 聚合判断存在性和数量；对“业务列当前是明文还是密文”这种 SQL 无法可靠区分的值，只在批次写入时由 adapter 标记，完成后按 envelope 版本、投影完整性和小样本受控解密校验。不允许为了推导全量数据状态把所有业务明文加载到内存。

### 12.7 审计边界

当前阶段审计分三类：

| 审计类型 | 覆盖内容 | 存储归属 |
|---|---|---|
| 明文揭示审计 | 谁在什么目的和原因下查看明文 | 现有 `sys_protected_field_reveal_audit` |
| 管理操作审计 | 一键加密、一键解密、开关确认、暂停、恢复、重试和回滚决策 | `@OptLogRecord` 写入现有 `sys_operate_log`；专用 `sys_protected_field_operation_audit` 延后 |
| 批量任务审计 | 批次、checkpoint、失败、隔离、人工修正和完成状态 | 现有 5 张历史迁移辅助表 |

审计内容不得保存明文业务值、密钥、Envelope、完整密文或可还原的敏感数据。失败记录只能保存 owner、field、原因码、批次和状态。

### 12.8 验收

- 管理端看不到密钥和批量导出的明文结果；
- 无授权用户不能创建、确认、暂停、恢复或切换任务；
- 一键加密后，`PROTECTED` 读写、精确查询和掩码结果通过；
- 一键解密后，`DIRECT` 保存、更新、查询继续运行，且不产生新的保护投影；
- 一键关闭后，业务列中不再因普通读写出现密文；
- 每次模式变更都有操作审计和状态版本；
- 操作审计只能查看元数据和结果码，不能查看明文或密钥；
- 任务中断后能从 checkpoint 继续，失败记录能进入隔离或人工修正；
- 保护异常不能触发开关；
- 运行模式切换不要求重启；
- `apollo-auth` 业务协议不受管理端治理能力影响。

## 13. 完成定义

只有同时满足以下条件，才认为本计划完成：

- `data-protection-adapter` 已加入 `spark-iam-server` 根 Maven reactor；
- Embedded 仍由 `apollo-data-protection-embedded` 提供，没有复制保护编排；
- 7 张保护专属表的运行期访问代码已迁入 adapter；
- `sys_protected_field_mode_state` 的双方言 DDL 已随阶段 1 完成，阶段 3 及以后只消费该表；
- 存量数据状态推导和模式状态初始化矩阵已验证；
- `sys_protected_field_value`、`sys_protected_field_reveal_audit` 和 5 张历史迁移辅助表的逻辑所有权归 adapter；
- authorization-server 最终制品统一包含 adapter，adapter 不单独部署；
- User Center 业务 Service 统一通过 `UserCenterProtectionOperations` 写入；
- 掩码回填、精确查询、明文揭示和批量读适配也统一通过 `UserCenterProtectionOperations`；
- `authorization-server` 不再直接依赖底层保护 Client 和保护投影 Repository；
- `authorization-server` 不再直接依赖历史迁移辅助表持久化实现；
- PROTECTED、DIRECT、MIGRATION 模式语义和测试已固定；
- 管理端运行模式状态、模式版本、`@OptLogRecord` 留痕和受控切换链路已实现；
- 一键加密 / 解密的任务创建、后台调度、状态轮询、暂停恢复和断点恢复已实现；
- 一键任务的活动互斥、实例接管、锁续期、批次幂等、批次边界暂停 / 取消和部分提交回滚演练已实现；定时执行只依赖数据库租约锁，不叠加第二把分布式锁；
- 历史 `/admin/protection/historical-migration` 入口与新 `/admin/data-protection` 已在同一发布内收敛，新入口是唯一任务入口；
- 明细数据状态按 `tenant_id + owner_type + field_code` 推导，`mode_state.data_state` 只作为切换范围摘要；
- `sys_protected_field_operation_audit` 明确延后，不属于本计划完成阻塞项；
- PROTECTED 故障仍 fail-closed；
- DIRECT 是持久化治理状态或显式初始化结果，不是异常回退；
- `apollo-auth` 的调用协议、依赖和响应语义未改变；
- 保护投影、审计、批量写入、明文揭示、历史迁移辅助表和历史迁移任务回归通过；
- Maven 模块边界由依赖检查或 ArchUnit 测试固定；
- 没有将生产环境验证、发布和目标环境验收混同为本地构建结果。

第 12 节的 `apollo-user-web` 管理端能力可以按环境分批上线，但持久化模式状态和运行时路由必须先在阶段 3 稳定。管理端一键能力上线前必须单独完成目标环境验收。

## 14. 决策收敛与实施验证

以下口径已经收敛：

1. **一键采用异步任务。** HTTP 创建任务并返回 `taskId`，authorization-server 使用现有 Spring `@Scheduled` 轮询持久化任务并分批执行，前端轮询 `GET /admin/data-protection/tasks/{taskId}`。任务进度保存在 `sys_protected_field_bulk_task` 和 `sys_protected_field_bulk_task_field`。不新增 `data-protection-scheduler`、通用 `data-scheduler` Maven 模块或外部调度中间件。该定时任务只使用数据库租约锁；不叠加 `LockTemplate`，锁认领不等待，批处理期间不持有长事务或行锁。
2. **审计不要求强一致。** `@OptLogRecord` 沿用现有 `REQUIRES_NEW` 审计边界；业务切换提交后，日志写入失败只告警补偿，不回滚业务。第一阶段不建专用操作审计表。
3. **`mode_state` 在阶段 1 建表。** 它是全新表，没有历史迁移数据；阶段 3 只初始化空表，不覆盖已有治理状态。
4. **保护目录以现有 JSON 为准。** adapter 加载 `protection/protected-fields.json`、`protection/dynamic-protected-attributes.json` 和 `protection/protection-policy.json`；authorization-server 只提供 `entityName` 到业务访问入口的注册。
5. **管理端入口已固定。** 后端统一 `/admin/data-protection`；前端放在平台管理菜单下，新增独立左侧菜单“数据保护”，建议路由 `/platform/data-protection`。
6. **数据状态口径已明确。** 明细状态按 `tenant_id + owner_type + field_code` 从业务表、投影表、任务字段表和迁移辅助表推导；`mode_state.data_state` 只保存切换范围摘要。
7. **adapter 使用同根包。** 代码包为 `org.apollo.oauth.protection`，能被 `UserCenterApplication` 主包扫描发现；Mapper 和 XML 仍在 adapter 配置中显式声明。
8. **旧历史迁移入口同一发布收敛。** `/admin/data-protection` 上线制品同时删除 `/admin/protection/historical-migration`、旧 Controller 调用链和旧 checkpoint 访问代码；不保留双入口、双断点或跨发布过渡态。

实施前仍必须用真实构建和运行证据关闭：

1. **调用基线。** 阶段 0 必须列全写入口、`@ProtectedOperation` 读入口、批量入口、Dubbo/HTTP 对外响应和 `apollo-auth` 实际消费字段；否则无法证明“掩码、查询、揭示和失败语义不变”。
2. **DDL 差异。** `mode_state` 与两张任务表要确定迁移序号、字段长度、默认值、唯一键、索引和 MySQL / Kingbase 语法差异。
3. **权限和菜单数据。** `admin:data-protection:*` 权限码、按钮权限、左侧菜单 ID / 排序和角色初始化必须按现有菜单资源机制落地。
4. **运行装配。** adapter Mapper 扫描、XML 加载、MyBatis Plus 租户拦截器、事务管理器、JSON 目录加载和最终 Jar 资源加载必须用 authorization-server 启动测试验证，不能以模块编译通过代替。
5. **多实例切换窗口。** `modeVersion` 校验只能发现已接入路由和版本校验的写入；入口外绕过 adapter 的写路径会破坏一致性。上线前必须用静态守卫和基线清单确认没有绕行路径。
6. **初始化与存量数据。** 首次部署、已启用保护存量、未启用保护存量和半量数据必须分别用真实数据状态演练；不能用空库启动测试代表生产初始化。
