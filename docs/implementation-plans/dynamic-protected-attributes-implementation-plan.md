# 动态属性数据保护实施计划

- 日期：2026-08-16
- 状态：**能力已整体移除（2026-10-14）**——组织相关数据保护按业务决策全部下线：`dynamic-protected-attributes.json` 与相关 PolicyBinding 已删除，`DynamicProtectedAttributeCatalog`、`OrganizationProtectedAttributeCoordinator`、`OrganizationProtectedAttributeQueryService`、`OrganizationProtectedAttributeReadMasker` 及组织属性受保护读写/揭示路径已移除，组织属性回落到普通 EAV 读写；本文件仅作为后续重新引入时的设计参考，重新引入必须重新评审目录、策略绑定、投影生命周期与验收口径
- 适用系统：apollo-user-center
- 首批范围：`ORGANIZATION` 动态属性
- 前置约束：SDK 不感知业务动态属性物理编码；`SOCIAL_USER` 不纳入本计划

## 1. 目标

为 apollo-user-center 建立统一的业务动态属性保护目录，使动态属性可以复用 SDK 的通用保护原语完成写入保护、掩码读取、精确查询、删除清理和历史迁移。

本计划要达成：

1. 使用一个业务私有 JSON 统一声明动态受保护字段。
2. JSON 由 apollo-user-center 的业务目录解析，并向 SDK 只暴露通用 `ProtectionDescriptor`。
3. `sys_organization_attribute.field_value` 对受保护字段只保存密文。
4. 默认读取只返回投影表中的 `masked_value`，不解密、不外泄密文。
5. 精确查询通过 `eq_idx` 查询投影，不再用明文匹配业务密文列。
6. 业务属性行、密文和投影在同一本地事务内保持一致。
7. 历史数据完成受控迁移，未知值进入隔离清单。
8. 所有新增入口 fail closed，不允许降级为明文写入。

## 2. 非目标

本计划不做以下事情：

1. 不在 SDK 中恢复或新增 `attributeFieldCode`、动态属性映射、EAV 行定位等业务概念。
2. 不建设全局受保护策略表。
3. 不支持运行时热更新保护字段目录。
4. 不支持模糊查询、范围查询和非等值查询。
5. 不将模板字段是否敏感作为自动保护依据。
6. 不处理 `SOCIAL_USER`。
7. 不引入任意表、任意列的通用反射加密框架。

## 3. 核心决策

### 3.1 配置文件拆分

采用两个配置来源：

```text
authorization-server/src/main/resources/protection/
  protected-fields.json                # 固有属性，SDK 通用格式
  dynamic-protected-attributes.json   # 动态属性，apollo-user-center 私有格式
```

`protected-fields.json` 继续只保存固有属性：

```text
USER
ENTERPRISE
ENTERPRISE_AUTH
ENTERPRISE_SUBJECT
```

`dynamic-protected-attributes.json` 保存动态属性映射，并允许包含业务私有的 `physicalFieldCode`。

### 3.2 SDK 边界

`dynamic-protected-attributes.json` 不交给 SDK 的 `JsonProtectionDescriptorLoader` 解析。

apollo-user-center 新增业务目录类：

```text
DynamicProtectedAttributeCatalog
```

该类实现 SDK 的：

```java
ProtectedFieldDescriptorLoader
```

但它的 `load()` 方法只返回通用 `ProtectionDescriptor`。SDK 和数据保护服务始终只看到：

```text
ownerType + fieldCode + entityName + fieldName + purpose
```

SDK 不感知：

```text
physicalFieldCode
templateCode
sys_organization_attribute
```

### 3.3 授权权威

apollo-user-center 本地 JSON 不是授权权威。是否允许执行保护仍由数据保护服务的 `PolicyBinding` 决定。

本地 JSON 中的以下字段必须与数据保护服务初始化 DML 对齐：

```text
entityName
fieldName
purpose
```

本地 JSON 中的以下字段只用于 apollo-user-center 运行时定位：

```text
ownerType
physicalFieldCode
fieldCode
```

## 4. 动态属性 JSON 契约

建议文件内容：

```json
{
  "catalogVersion": 1,
  "attributes": [
    {
      "templateCode": "organization",
      "ownerType": "ORGANIZATION",
      "physicalFieldCode": "contactPhone",
      "entityName": "organization",
      "fieldName": "contactPhone",
      "fieldCode": "ORGANIZATION_CONTACT_PHONE",
      "purpose": "ORGANIZATION_PROFILE_WRITE",
      "normalizer": "PHONE",
      "maskRule": "PHONE",
      "indexType": "EXACT"
    },
    {
      "templateCode": "organization",
      "ownerType": "ORGANIZATION",
      "physicalFieldCode": "beneficiaryAccountNumber",
      "entityName": "organization",
      "fieldName": "beneficiaryAccountNumber",
      "fieldCode": "ORGANIZATION_BENEFICIARY_ACCOUNT_NUMBER",
      "purpose": "ORGANIZATION_PROFILE_WRITE",
      "normalizer": "TEXT",
      "maskRule": "BANK_CARD",
      "indexType": "EXACT"
    },
    {
      "templateCode": "organization",
      "ownerType": "ORGANIZATION",
      "physicalFieldCode": "beneficiaryOpeningBankNumber",
      "entityName": "organization",
      "fieldName": "beneficiaryOpeningBankNumber",
      "fieldCode": "ORGANIZATION_BENEFICIARY_OPENING_BANK_NUMBER",
      "purpose": "ORGANIZATION_PROFILE_WRITE",
      "normalizer": "TEXT",
      "maskRule": "BANK_CARD",
      "indexType": "EXACT"
    }
  ]
}
```

### 4.1 字段语义

| 字段 | 含义 |
|---|---|
| `catalogVersion` | 业务目录配置版本，仅用于配置治理 |
| `templateCode` | 动态属性模板编码，用于启动校验模板字段存在 |
| `ownerType` | SDK 保护主体类型 |
| `physicalFieldCode` | 动态属性表物理编码，例如 `sys_organization_attribute.field_code` |
| `entityName` | 数据保护服务 `PolicyBinding` 实体名 |
| `fieldName` | 数据保护服务 `PolicyBinding` 字段名 |
| `fieldCode` | apollo-user-center 本地保护字段编码，进入投影表 |
| `purpose` | 数据保护用途 |
| `normalizer` | 规范化规则 |
| `maskRule` | 脱敏规则 |
| `indexType` | 精确索引类型，当前仅允许 `EXACT` |

三个编码不能互相推导：

```text
physicalFieldCode != fieldName != fieldCode
```

即使当前值相同，也必须按语义使用。

### 4.2 禁止字段

JSON 中不得出现：

```text
tableName
columnName
entityClassName
getterName
setterName
providerId
keyId
profileId
allowedOperations
tenantId
enabled
```

原因：

1. 存储定位属于业务模块适配器，不做通用任意字段加密框架。
2. 加密提供者、密钥和授权由数据保护服务管理。
3. 不允许通过本地配置关闭或降级保护。
4. 不允许租户级弱化安全基线。

## 5. 目标架构

目标调用关系：

```text
固有属性：
  protected-fields.json
    -> JsonProtectionDescriptorLoader
    -> ProtectionDescriptorRegistry

动态属性：
  dynamic-protected-attributes.json
    -> DynamicProtectedAttributeCatalog
    -> ProtectionDescriptorRegistry
    -> SDK 通用保护能力

组织动态属性：
  OrganizationAttributeHandler / OrganizationAttributeService
    -> OrganizationProtectedAttributeCoordinator
    -> DynamicProtectedAttributeCatalog
    -> OrganizationAttributeRepository
    -> ProtectedFieldValueRepository
```

SDK 只出现在通用保护能力边界，不出现在动态属性行定位逻辑中。

## 6. 实施阶段

### M0：冻结范围和安全边界

任务：

1. 确认 SDK 版本已经移除 `attributeFieldCode`、`DynamicFieldMapping` 和相关查询 API。
2. 确认首批动态字段只有 3 个：
   - `contactPhone`
   - `beneficiaryAccountNumber`
   - `beneficiaryOpeningBankNumber`

   > `idNumber` **明确排除**：2026-09-23 评审确认不做（延续此前决定），实际配置与数据保护服务 V001 PolicyBinding 均不含该字段；
   > 代码中保留的 `ProtectedFieldCode.ORGANIZATION_ID_NUMBER` 常量需核对引用面后清理或登记为预留。
3. 确认 `protected-fields.json` 不包含 `ORGANIZATION`。
4. 确认 `ProtectionOwnerType` 新增 `ORGANIZATION`。
5. 确认 `ProtectedFieldCode` 新增 3 个组织动态属性常量（`idNumber` 对应常量不计入生效范围）。
6. 核对数据保护服务 V001 中 4 条 `organization` PolicyBinding：
   - `entityName`
   - `fieldName`
   - `purpose`
7. 在实现未完成前，已部署环境不启用 ORGANIZATION PolicyBinding；如已启用，需要先禁用或移除。

出口标准：

```text
SDK 无动态属性物理编码概念
首批字段清单唯一
PolicyBinding 对齐关系确认
```

### M1：实现统一业务目录

新增包：

```text
org.apollo.oauth.administration.protection.dynamic
```

新增类：

```text
DynamicProtectedAttributeMapping
DynamicProtectedAttributeCatalog
DynamicProtectedAttributeCatalogException
```

`DynamicProtectedAttributeMapping` 建议为不可变对象，包含：

```text
templateCode
ownerType
physicalFieldCode
entityName
fieldName
fieldCode
purpose
normalizer
maskRule
indexType
descriptor
```

`DynamicProtectedAttributeCatalog` 职责：

1. 在启动时读取 `dynamic-protected-attributes.json`。
2. 构建不可变索引：
   - `(ownerType, physicalFieldCode) -> mapping`
   - `(ownerType, fieldCode) -> mapping`
3. 实现 `ProtectedFieldDescriptorLoader.load()`。
4. 提供业务侧查询方法：
   - `findByPhysicalCode(ownerType, physicalFieldCode)`
   - `findByProtectionCode(ownerType, fieldCode)`
   - `listByOwnerType(ownerType)`
5. 初始化完成后不再修改内存目录。

启动校验：

1. JSON 文件必须存在且可解析。
2. `catalogVersion` 必须为正整数。
3. `attributes` 不允许为空。
4. `(ownerType, physicalFieldCode)` 不允许重复。
5. `(ownerType, fieldCode)` 不允许重复。
6. `(entityName, fieldName, purpose)` 不允许重复。
7. 必填字段不允许为空。
8. `ownerType` 必须是 apollo-user-center 已定义的动态属性主体。
9. `indexType` 只允许 `EXACT`。
10. `templateCode + physicalFieldCode` 必须能找到模板字段。
11. 动态目录不得与 `protected-fields.json` 重复注册。
12. JSON 中不得出现未知字段，防止拼写错误被静默忽略。

出口标准：

```text
启动时动态 descriptor 进入 ProtectionDescriptorRegistry
SDK 无法看到 physicalFieldCode
配置错误导致应用启动失败
```

### M2：实现组织动态属性写入协调器

新增包：

```text
org.apollo.oauth.administration.organization.protection
```

新增类：

```text
OrganizationProtectedAttributeCoordinator
OrganizationProtectedAttributeWriteResult
OrganizationProtectedAttributeConsistencyException
```

必须覆盖的入口：

1. 组织创建：
   - `OrganizationServiceImpl`
   - `BizAttributeService`
   - `OrganizationAttributeHandler`
2. 组织更新：
   - 同上
3. 批量属性保存：
   - `OrganizationAttributeRepositoryImpl.saveAttributeBatch`
4. 直接属性服务：
   - `OrganizationAttributeServiceImpl.save`
   - `OrganizationAttributeServiceImpl.updateById`

目标调用关系：

```text
OrganizationAttributeHandler
OrganizationAttributeServiceImpl
  -> OrganizationProtectedAttributeCoordinator
  -> OrganizationAttributeRepository
```

#### 请求值语义

| 输入 | 行为 |
|---|---|
| 字段缺失 | 不更新 |
| `null` | 不更新 |
| 空字符串 | 不更新 |
| 等于已存掩码 | 保留原密文 |
| 不同于已存掩码的非空值 | 重新保护 |
| 输入 `adp:v1:` 前缀 | 拒绝请求 |
| 已有非空值但投影缺失 | fail closed |
| 新属性行且值为空 | 按普通空值处理 |

不新增显式清空协议。清空能力后续单独设计和评审。

#### 模板默认值

当前 `BizAttributeServiceImpl` 在值为空时会回退模板默认值。动态受保护字段必须修正该语义。

需要为 `BizAttributeField` 增加非持久化元数据：

```text
requestPresent
defaultValueApplied
```

规则：

1. 更新时，受保护字段 `requestPresent = false` 则跳过。
2. 更新时，受保护字段不允许应用模板默认值。
3. 创建时，只保护请求中明确提交的非空值。
4. 受保护字段原则上不配置模板默认值。
5. 启动或写入校验发现受保护字段配置默认值时，应拒绝或给出治理告警。

#### 写入流程

1. 读取现有属性行。
2. 读取 `(tenantId, ORGANIZATION, organizationId)` 投影。
3. 将属性分为普通属性和受保护属性。
4. 普通属性保持既有逻辑。
5. 受保护字段按掩码回传规则分类。
6. 新明文调用 `ProtectionWritePreparer`。
7. 将密文写入 `sys_organization_attribute.field_value`。
8. 将掩码和 `eq_idx` 写入 `sys_protected_field_value`。
9. 投影 `ownerId` 必须使用 `organizationId`，不得使用属性行 `id`。
10. 业务行和投影必须在同一个本地事务内提交。
11. 任一步失败整体回滚。

出口标准：

```text
受保护明文不再写入 field_value
掩码回传不会二次加密
投影失败会回滚业务行
```

### M3：实现读取掩码

新增：

```text
OrganizationProtectedAttributeReadMasker
```

需要覆盖：

1. 组织详情。
2. 组织列表。
3. Echo 回显。
4. 组织属性直接查询。
5. 缓存出站。

读取规则：

| 场景 | 行为 |
|---|---|
| 普通属性 | 原值返回 |
| 受保护属性且有投影 | 返回 `masked_value` |
| 受保护属性值为空 | 返回空值 |
| 受保护属性有非空值但投影缺失 | fail closed |
| 投影存在但属性行缺失 | 抛一致性异常或进入修复流程 |

处理流程：

1. 批量读取组织属性。
2. 批量读取 ORGANIZATION 投影。
3. 通过 `(ownerType, physicalFieldCode)` 定位映射。
4. 用投影 `masked_value` 替换密文。
5. 不调用解密。
6. 不返回业务密文。
7. 不将未脱敏结果写入响应或缓存。

出口标准：

```text
所有组织动态属性出站路径均不泄露密文
```

### M4：实现精确查询和删除清理

#### 精确查询

新增：

```text
OrganizationProtectedAttributeQueryService
```

`OrganizationAttributeHandler` 重写 `findBizIdList`，不再走通用的 `field_value` 条件查询。

首批只支持：

```text
EQ
```

后续可评估：

```text
IN
IS_NULL
```

明确拒绝：

```text
NEQ
LIKE
LIKE_LEFT
LIKE_RIGHT
GT
GE
LT
LE
```

EQ 查询流程：

1. 使用 `(ORGANIZATION, physicalFieldCode)` 解析映射。
2. 调用 `ProtectionSearchTokenPreparer.prepareExactToken`。
3. 查询投影表：
   - `tenant_id`
   - `owner_type = ORGANIZATION`
   - `field_code`
   - `eq_idx`
4. 得到 `organizationId` 集合。
5. 与普通属性查询结果取交集。
6. 精确条件无结果时直接返回空结果。

#### 删除

删除组织时，同一事务内执行：

```text
DELETE sys_organization_attribute WHERE organization_id = ?

DELETE sys_protected_field_value
WHERE tenant_id = ?
  AND owner_type = 'ORGANIZATION'
  AND owner_id = ?
```

删除单个受保护属性行时：

1. 先读取属性行。
2. 解析 `organization_id` 和 `field_code`。
3. 通过业务目录解析保护字段编码。
4. 删除属性行。
5. 删除对应投影。

必须修正 `ProtectedFieldValueStoreAdapter.delete`：

```java
if (fieldCodes == null) {
    protectedFieldValueRepository.deleteAll(tenantId, ownerType, ownerId);
} else {
    protectedFieldValueRepository.delete(tenantId, ownerType, ownerId, fieldCodes);
}
```

出口标准：

```text
EQ 查询不触碰 field_value
删除组织无投影残留
删除单属性只清理对应投影
```

### M5：历史数据迁移

迁移不使用定时任务。运维人员通过 `POST /admin/protection/historical-migration/execute`
显式触发一个受锁保护的迁移周期，并在 `apollo-user-web` 运维中心页面查看聚合结果。

扩展：

```text
JdbcHistoricalProtectedFieldMigrationAdapter
HistoricalProtectedFieldMigrationWriter
```

动态字段位置：

```text
table = sys_organization_attribute
recordIdColumn = id
ownerIdColumn = organization_id
valueColumn = field_value
physicalFieldCode = 具体动态属性编码
```

读取 SQL 必须使用参数化 `field_code` 条件，并按属性行 `id` 推进。

并发安全更新条件：

```sql
UPDATE sys_organization_attribute
SET field_value = ?
WHERE id = ?
  AND field_code = ?
  AND field_value = ?
```

#### 历史值分类

| 类型 | 处理 |
|---|---|
| 空值 | 保持空，不生成投影 |
| 明文 | 保护后写密文和投影 |
| legacy 密文 | 受控解密后重新保护 |
| ADP envelope 且投影完整 | 跳过 |
| ADP envelope 但投影缺失 | 进入修复流程 |
| 未知格式 | 进入隔离清单 |

隔离记录只保存：

```text
tenantId
ownerType
fieldCode
recordId
ownerId
source
resultCode
```

不得记录明文、密文、掩码或 `eq_idx`。

出口标准：

```text
历史动态属性完成迁移或隔离
迁移后读取全部返回掩码
精确查询恢复正常
```

### M6：测试、架构约束和发布

#### 单元测试

覆盖：

1. JSON 解析成功。
2. JSON 缺失启动失败。
3. JSON 格式错误启动失败。
4. 未知字段启动失败。
5. `physicalFieldCode` 重复启动失败。
6. `fieldCode` 重复启动失败。
7. 动态 JSON 与固有 JSON 重复注册启动失败。
8. 新明文写入密文和投影。
9. 掩码回传保留原密文。
10. 空字符串不更新。
11. 字段缺失不更新。
12. 模板默认值不覆盖受保护字段。
13. 投影缺失 fail closed。
14. 投影写入失败回滚业务行。
15. 读取只返回掩码。
16. EQ 查询使用 `eq_idx`。
17. LIKE 查询拒绝。
18. 删除组织清理全部投影。
19. 删除单属性清理单字段投影。
20. 历史明文迁移。
21. legacy 密文迁移。
22. ADP envelope 且投影缺失进入修复流程。
23. 未知历史值隔离。
24. 并发更新不会造成密文和投影错位。

#### 架构测试

1. SDK 源码不出现 `attributeFieldCode`。
2. `protected-fields.json` 不包含 `ORGANIZATION`。
3. 动态 JSON 只由业务目录解析。
4. `ProtectedEntityRegistration` 不注册 `OrganizationAttribute`。
5. V001 中 ORGANIZATION PolicyBinding 正好 4 条。
6. `SOCIAL_USER` 不出现在固有或动态保护目录。
7. 日志模型不包含明文、密文、掩码和 `eq_idx`。

#### 集成验证

1. 创建组织并提交受保护动态属性。
2. 更新组织并修改受保护动态属性。
3. 原样回传掩码。
4. 组织列表回显。
5. 组织详情回显。
6. Echo 回显。
7. 精确查询。
8. 删除组织。
9. 删除单个属性。
10. 历史迁移抽样验证。

## 7. 发布顺序

采用维护窗口式发布，不使用运行时保护开关。

1. 合入动态 JSON 和业务目录。
2. 合入写入、读取、查询和删除改造。
3. 合入历史迁移。
4. 测试环境执行全量回归。
5. 禁用或停止组织属性写入。
6. 部署新版本。
7. 执行历史迁移。
8. 校验密文、投影、掩码和查询。
9. 恢复组织属性写入。
10. 启用 ORGANIZATION PolicyBinding。

## 8. 回滚预案

这不是普通可回滚发布。历史数据完成加密后，直接回滚旧版本会导致：

1. 旧版本把密文当普通值返回。
2. 旧版本用明文条件查询密文字段。
3. 新写入绕过投影。
4. 掩码回传语义失效。

因此发布前必须完成：

1. 测试环境完整迁移演练。
2. 数据库备份验证。
3. 迁移检查点和隔离清单验证。
4. 投影一致性校验 SQL 准备。
5. 停写和恢复写入操作手册。
6. 紧急回退决策人和审批流程确认。

如上线后出现不可修复故障，应优先停写并保留现场，不应直接回滚应用。

## 9. 验收标准

功能验收：

1. 新写入受保护动态属性保存密文。
2. 读取只返回掩码。
3. 掩码回传不改变原密文。
4. 修改明文后密文和投影同步更新。
5. EQ 查询命中正确组织。
6. 删除后无投影残留。
7. 历史数据完成迁移或隔离。

安全验收：

1. 日志、异常、审计和链路追踪不包含明文、密文、掩码和 `eq_idx`。
2. 保护服务失败时请求失败。
3. 投影缺失时读取或更新失败。
4. 不存在明文 fallback。
5. 不支持模糊和范围查询。
6. SDK 中不存在动态属性物理编码概念。

治理验收：

1. `protected-fields.json` 与动态 JSON 无重复注册。
2. 本地 JSON 与 PolicyBinding 完全对齐。
3. 配置只随代码发布，不支持热更新。
4. `SOCIAL_USER` 不在保护目录中。

## 10. 工作量预估

| 阶段 | 内容 | 预估 |
|---|---|---|
| M0 | 范围冻结和策略对齐 | 0.5 天 |
| M1 | 动态目录和启动校验 | 1 天 |
| M2 | 写入协调器和入口收敛 | 2-3 天 |
| M3 | 读取掩码 | 1-1.5 天 |
| M4 | 精确查询和删除清理 | 1.5-2 天 |
| M5 | 历史迁移 | 2-3 天 |
| M6 | 测试、架构约束和发布 | 2 天 |
| 合计 | - | 8-12 天 |

## 11. 待确认问题

1. `beneficiaryOpeningBankNumber` 的规范化规则是否应继续使用 `TEXT`。
2. `beneficiaryAccountNumber` 和 `beneficiaryOpeningBankNumber` 的脱敏规则是否均应为 `BANK_CARD`。
3. 组织属性模板是否允许受保护字段配置默认值；建议禁止。
4. `IS_NULL` 查询是否有真实业务场景；首批建议不支持。
5. 历史数据是否存在 UCSDB legacy 密文；需迁移前盘点。
6. 维护窗口是否可接受；如需不停机迁移，需要另行设计双写和灰度方案。
