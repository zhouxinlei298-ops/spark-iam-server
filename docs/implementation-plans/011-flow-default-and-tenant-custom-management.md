# 默认 Flow 与租户自定义 Flow 独立管理实施计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 文档状态 | In Progress；P1-P5 代码完成，P6-P7 未完成 |
| 版本 | 1.2 |
| 日期 | 2026-08-16 |
| 适用项目 | `spark-iam`、`apollo-user-center`、`spark-user-web`、`apollo-auth/apollo-auth-server` |
| 核心目标 | 平台默认 Flow 独立管理；租户自定义 Flow 独立管理；未自定义时继承平台默认 |
| 关键边界 | 服务端支持动态管理；YAML-only 客户端继续本地配置，不依赖服务端 Flow 管理 |

## 1. 执行摘要

### 当前状态快照（2026-08-16）

| 阶段 | 状态 | 说明 |
| --- | --- | --- |
| P1-P5 | Code complete in worktree | SparkIAM `FlowReference`、`VersionedFlowDefinition`、`VersionedFlowLoader`、按版本 Resume 契约，Apollo V2 平台/租户 Flow 表实体与 Repository、平台/租户管理 API、发布、写时复制、恢复默认、Versioned Catalog、V2 resolver、审计/Outbox、前端页面和本地测试均已存在。 |
| P2 数据库 | 脚本已提供，目标执行未归档 | MySQL/Kingbase 09-13 V2 DDL 和默认数据脚本存在；尚无本计划要求的目标库执行、备份和回滚演练记录。 |
| P6 | 未完成 | 停止或冻结 Flow 管理写入、备份旧表、部署新代码、执行 V2 SQL、验证五类默认、重新初始化租户选择和客户端绑定、核心认证冒烟及回滚演练均未记录完成。 |
| P7 | 未完成 | 尚无一个发布周期观察、旧表/旧 SQL/旧 Resolver/旧页面引用清零、审计与备份记录归档等收尾证据。 |

> 该快照只说明代码与本地测试证据，不把目标库执行、E2E 或发布验收解释为完成。

本方案将当前“每个租户复制一份默认 Flow”的模型调整为“平台默认发布 + 租户显式继承 + 首次修改时写时复制”的模型。

目标行为如下：

1. 平台管理员独立维护默认 Flow，按 `DRAFT -> PUBLISHED -> RETIRED` 发布版本。
2. 新租户只初始化 `INHERIT_DEFAULT` 选择状态，不再复制默认 Flow 定义和 Execution。
3. 租户未创建自定义 Flow 时，运行时读取当前平台已发布默认版本。
4. 租户首次编辑时，从当前平台默认版本创建租户草稿；租户发布后切换为 `CUSTOM`。
5. “恢复默认”是显式业务操作，会切回 `INHERIT_DEFAULT`，但保留历史自定义版本用于审计和回滚。
6. Flow 开始执行时固定 `source + flowKey + version`；Challenge/Resume 必须恢复原版本，不重新解析最新版本。
7. 仅当权威平台默认返回 `NOT_FOUND` 时允许使用代码内置安全基线；数据库不可用、Flow 禁用或配置无效时失败关闭。
8. `apollo-auth-server` 等 YAML-only 客户端继续在本地 YAML 中配置 Flow 和依赖；`apollo-user-center` 的社交登录 Provider/Secret 可由 YAML/Nacos 提供，但 Flow 编排由服务端动态管理。
9. 本次迭代不兼容现有 Flow 表数据：直接清理 `sys_auth_flow_definition`、`sys_auth_flow_execution` 及失效绑定，并以新版初始化 SQL 重建。

![默认 Flow 与租户自定义 Flow：管理、解析与生命周期](../diagrams/process/oauth/flow-resolution-lifecycle/flow-resolution-and-lifecycle.svg)

可编辑源文件见 [draw.io 图表](../diagrams/process/oauth/flow-resolution-lifecycle/flow-resolution-and-lifecycle.svg)。

## 2. 范围与非目标

### 2.1 本期范围

- 平台默认 Flow 的独立数据模型、API、权限和管理页面。
- 租户自定义 Flow 的独立数据模型、API、权限和管理页面。
- `INHERIT_DEFAULT | CUSTOM` 选择语义和显式“恢复默认”。
- 默认与自定义 Flow 的草稿、发布、退役、版本和来源审计。
- 新租户初始化策略调整。
- 客户端级覆盖与租户级选择的解析优先级。
- 运行时错误分类、缓存失效、事件、指标和审计。
- 旧 Flow 表清理、新版 Schema 重建、默认数据初始化和执行回滚预案。
- YAML-only 客户端与服务端动态管理的职责边界。

### 2.2 非目标

- 不重写 Spark IAM Flow Engine、Task SPI 或 Challenge/Resume 主流程。
- 不把 `apollo-auth-server` 的本地依赖、客户端密钥或本地 Flow 搬入用户中心数据库。
- 不允许管理端上传 Java 类名或创建任意未注册 Task。
- 不在本期实现跨环境自动同步；默认 Flow 发布仍遵循各环境独立变更流程。
- 不兼容或迁移现有 `sys_auth_flow_definition`、`sys_auth_flow_execution` 数据。
- 不保留旧 Resolver、旧 Provisioner、旧 Flow CRUD 的双读或回退分支。

## 3. 现有能力盘点

### 3.1 已稳定具备

| 项目 | 已有能力 | 可复用结论 |
| --- | --- | --- |
| `spark-iam` | Flow Engine、Task requirement、ConditionEvaluator、Challenge/Resume | 执行引擎可直接复用 |
| `spark-iam` | YAML `InMemoryFlowDefinitionLoader` | 支持 YAML-only 客户端 |
| `spark-iam` | `FlowDefaultsProvider`、`CompositeFlowDefaultsProvider`、`DefaultFlowResolver` | 已有代码默认基线与组合入口 |
| `spark-iam` | Browser、Social Login、OAuth2 Client Login、OIDC Client Login 内置默认 | 可作为权威数据 `NOT_FOUND` 时的安全基线 |
| `spark-iam` | 启动时校验 Task 引用和默认选择歧义 | 可扩展为发布前验证规则 |
| `apollo-user-center` | `sys_auth_flow_definition`、`sys_auth_flow_execution`、`sys_application_client_flow_binding` | 代码与交互经验可复用；旧表结构和数据不保留 |
| `apollo-user-center` | Flow/Execution CRUD、排序、Task/ConditionEvaluator 元数据 API | 管理服务不需要从零开始 |
| `apollo-user-center` | 数据库 `FlowDefinitionLoader` | 可演进为带来源和错误分类的 Loader/Catalog |
| `spark-user-web` | Flow、Execution、客户端绑定页面雏形 | 可重构为默认与自定义两个管理入口 |
| `apollo-auth-server` | `bootstrap-oauth2-client.yaml` 中本地 OAuth2 Client Login Flow | 已验证 YAML-only 边界可行 |

### 3.2 当前已开发并形成代码基线

以下内容已落盘并进入代码基线；发布前仍应按 P6/P7 执行目标库、维护窗口和端到端验收：

- Direct Grant 内置默认 Provider 和无绑定时默认兜底。
- 新租户初始化 Browser、Direct Grant、Social Login、OAuth2 Client Login、OIDC Client Login 五类 Flow。
- OAuth2/OIDC 默认 Flow 的 MySQL、Kingbase SQL。
- Execution 写入时对 Task、ConditionEvaluator 的校验。

当前新租户行为是复制 5 个 Flow 和 29 个 Execution。该实现与目标“继承默认”模型冲突，本次迭代直接删除，不作为过渡兼容路径保留。

### 3.3 尚未实现的关键能力

| 能力 | 当前缺口 |
| --- | --- |
| 默认 Flow 独立管理 | 无独立表、API、UI 和平台权限边界 |
| 继承语义 | 无 `INHERIT_DEFAULT | CUSTOM` 显式状态 |
| 写时复制 | 首次编辑不能从当前默认版本生成租户草稿 |
| 生命周期 | 无 `DRAFT | PUBLISHED | RETIRED` |
| 版本追踪 | 无 `version`、`derivedFromDefaultVersion`、发布快照 |
| 运行时审计 | 无解析来源、版本、降级原因记录 |
| Resume 稳定性 | Session 未明确固定来源和版本 |
| 错误语义 | 未区分 `NOT_FOUND`、`UNAVAILABLE`、`DISABLED`、`INVALID` |
| 前端一致性 | 仅展示 browser/direct-grant；`alias/flowKey`、`topLevel` 契约不一致 |
| 装配验证 | 多个 `FlowDefaultsProvider` 下 `ObjectProvider#getIfAvailable()` 存在歧义风险 |

### 3.4 已完成的点检验证

本次设计前的只读点检结果：

- Spark IAM：19 个针对性测试通过。
- Apollo User Center：JDK 8 下 15 个 Flow 测试通过。
- Apollo Auth：11 个测试通过。
- Apollo User Web：`pnpm type-check` 通过。

这些结果证明当前基础能力可用，但不能替代新模型的 Schema 重建、Spring Context、并发发布和端到端测试。

## 4. 业务语义与不变量

### 4.1 术语

| 术语 | 定义 |
| --- | --- |
| 平台默认 Flow | 平台管理员维护、所有未自定义租户共同继承的已发布 Flow |
| 租户自定义 Flow | 某租户拥有、独立发布和演进的 Flow |
| 选择状态 | 某租户或客户端对某 `flowType` 采用继承还是自定义 |
| 写时复制 | 首次自定义时才从平台默认已发布版本复制出租户草稿 |
| 代码内置基线 | 随应用发布的不可动态编辑 Flow，只作为权威默认确实不存在时的安全兜底 |
| YAML-only Flow | 客户端进程本地定义、依赖本地 Bean/配置，不接入服务端动态管理的 Flow |

### 4.2 必须保持的不变量

1. 每个 Flow 版本发布后不可原地修改。
2. 一个逻辑 Flow 在同一管理域中只能有一个当前 `PUBLISHED` 版本。
3. `CUSTOM` 必须引用一个存在、已发布、启用且 `flowType` 一致的租户 Flow。
4. `INHERIT_DEFAULT` 不复制 Execution；新默认版本发布后，新会话自动使用新版本。
5. 已开始的 Flow Session 不受后续发布、退役或恢复默认影响。
6. 删除或禁用被选择的自定义 Flow 前，必须先切换选择状态或由事务同时完成切换。
7. 租户管理员不能修改平台默认，平台管理员不能借默认管理接口改写租户数据。
8. 发布时所有 Task、ConditionEvaluator、requirement、priority 和 config 必须通过服务端校验。

## 5. 功能需求

采用 EARS 风格描述核心需求：

- 当平台管理员创建或修改默认 Flow 时，系统应只保存为草稿，直到显式发布。
- 当默认 Flow 发布时，系统应原子切换该 `flowType` 的当前默认版本并广播缓存失效事件。
- 当新租户创建时，系统应为支持的 Flow 类型创建 `INHERIT_DEFAULT` 选择状态，不应复制 Flow/Execution。
- 当租户首次选择编辑默认 Flow 时，系统应从当前已发布默认版本创建租户草稿，并记录来源版本。
- 当租户自定义草稿发布时，系统应原子切换选择状态为 `CUSTOM`。
- 当租户选择恢复默认时，系统应切换为 `INHERIT_DEFAULT`，保留历史自定义版本且不继续执行它们。
- 当客户端存在显式选择时，系统应优先采用客户端选择；否则采用租户级选择。
- 当选择状态为 `CUSTOM` 时，任何缺失、禁用或无效都应失败关闭，不得静默回退默认。
- 当选择状态为 `INHERIT_DEFAULT` 时，系统应读取平台当前已发布版本。
- 当平台默认权威查询结果为 `NOT_FOUND` 时，系统才可尝试代码内置安全基线。
- 当默认数据源为 `UNAVAILABLE`、Flow 为 `DISABLED` 或配置为 `INVALID` 时，系统应失败关闭并产生可告警事件。
- 当 Flow 返回 Challenge 时，系统应保存精确来源、键和版本；Resume 应加载相同版本。
- 当 YAML-only 客户端启动时，系统应校验本地 Flow 引用的 Task，但不调用服务端动态 Flow 管理 API。

## 6. 目标架构与职责

### 6.1 管理面

| 模块 | 职责 |
| --- | --- |
| Platform Flow Administration | 默认 Flow 草稿、校验、发布、退役、版本历史；仅平台权限 |
| Tenant Flow Administration | 租户自定义草稿、写时复制、发布、恢复默认、历史查看；仅租户权限 |
| Flow Capability Catalog | 聚合运行时已注册的 FlowType、Task、ConditionEvaluator 和配置 schema |
| Flow Publish Validator | 校验任务存在性、类型兼容、条件、顺序、配置和至少一个有效执行路径 |
| Flow Selection Service | 管理租户级选择和可选的客户端级覆盖 |
| Flow Audit Service | 记录创建、修改、验证、发布、退役、选择切换和解析降级 |

### 6.2 运行时

| 模块 | 职责 |
| --- | --- |
| Flow Resolver | 按客户端覆盖、租户选择、平台默认顺序解析 |
| Versioned Flow Catalog | 按来源、键和版本精确加载，不以 `null` 混淆各种故障 |
| Built-in Defaults Catalog | 统一组合所有代码内置 Provider，消除 Bean 选择歧义 |
| Flow Session Store | 保存 `source + flowKey + version + execution cursor` |
| Cache/Event Adapter | 缓存已发布不可变版本，接收发布与选择变更事件后失效索引 |

### 6.3 项目边界

| 项目 | 目标职责 |
| --- | --- |
| `spark-iam` | 定义解析结果、错误分类、版本引用和 Session 固定版本等通用契约 |
| `apollo-user-center` | 默认/租户管理、数据库实现、运行时解析、租户初始化、审计与事件 |
| `spark-user-web` | 默认 Flow 与租户 Flow 独立页面、版本发布和恢复默认交互 |
| `apollo-auth-server` | 保持 YAML-only，本地 Flow、本地 Task 和客户端依赖由部署配置提供 |

## 7. 数据模型

### 7.1 推荐方案：默认与自定义物理分离

推荐新建四张版本表，并新增选择表。现有 `sys_auth_flow_definition`、`sys_auth_flow_execution` 直接清理；
`sys_application_client_flow_binding` 因引用旧 FlowKey，应同步清理数据并按目标结构重建或升级为客户端级覆盖。

#### `sys_platform_flow_definition`

| 字段 | 规则 |
| --- | --- |
| `id` | 主键ID |
| `flow_key` | 平台逻辑 Flow 稳定键 |
| `flow_type` | Flow 类型 |
| `version` | 从 1 递增；`flow_key + version` 唯一 |
| `status` | `DRAFT | PUBLISHED | RETIRED` |
| `enabled` | 发布时必须为 true；禁用已发布默认属于高风险操作 |
| `content_hash` | 定义和 Execution 规范化摘要 |
| `created_by/created_at` | 草稿创建审计 |
| `published_by/published_at` | 发布审计 |
| `lock_version` | 草稿乐观锁 |

#### `sys_platform_flow_execution`

使用 `flow_definition_id` 关联精确版本；发布后不可修改。唯一约束建议为
`(flow_definition_id, priority)` 和 `(flow_definition_id, task_id, priority)`。

#### `sys_tenant_flow_definition`

除平台字段外，增加：

| 字段 | 规则 |
| --- | --- |
| `tenant_id` | 数据和权限边界 |
| `derived_from_default_key` | 首次写时复制的默认逻辑键 |
| `derived_from_default_version` | 复制时的默认版本，用于差异与升级提示 |
| `flow_key` | 租户内逻辑键；不可与其他租户混用 |

#### `sys_tenant_flow_execution`

只关联租户 Flow 精确版本；所有查询必须显式带租户边界或通过定义表验证租户。

#### `sys_tenant_flow_selection`

| 字段 | 规则 |
| --- | --- |
| `tenant_id + flow_type` | 唯一 |
| `selection_mode` | `INHERIT_DEFAULT | CUSTOM` |
| `custom_flow_key` | `CUSTOM` 时必填，继承时为空 |
| `changed_by/changed_at` | 选择变更审计 |
| `lock_version` | 防止并发覆盖 |

#### `sys_application_client_flow_binding`

作为可选客户端级覆盖，建议新增：

- `selection_mode`：`INHERIT_TENANT | INHERIT_DEFAULT | CUSTOM`。
- `custom_flow_key`：仅 `CUSTOM` 必填。
- `lock_version`：并发更新保护。

如果短期不需要客户端绕过租户策略，可只支持 `INHERIT_TENANT | CUSTOM`，减少管理复杂度。

### 7.2 为什么不继续共用现有定义表

共表增加字段虽改造较少，但会长期引入以下风险：

- 平台数据必须使用特殊 tenant_id，容易被租户过滤器误处理。
- 平台和租户权限、发布生命周期、唯一约束难以独立表达。
- 默认删除或更新时更容易影响租户数据。
- 查询和审计必须反复判断 scope/origin，维护成本持续存在。

因此本方案接受一次 Schema 重建成本，换取清晰的聚合、权限和生命周期边界。

### 7.3 Schema 重建与 SQL 退役

本次采用无兼容重建策略：

1. 删除 MySQL、Kingbase 目录中现有认证 Flow SQL 09-13：
   - `09-authentication-flow-execution-chain-*`
   - `10-direct-grant-flow-default-*`
   - `11-social-login-flow-default-*`
   - `12-oauth2-client-login-flow-default-*`
   - `13-oidc-client-login-flow-default-*`
2. 使用两阶段新版初始化入口替代：
   - MySQL：`0004-flow-management-mysql.sql`、`0005-flow-management-default-data-mysql.sql`
   - Kingbase：沿用对应的非破坏式迁移脚本，并由应用补齐默认图数据。
3. MySQL 新脚本负责：清理旧表/约束、创建平台与租户版本表、创建选择/绑定表、创建审计与 outbox、发布五类初始平台默认 Flow。
4. 新脚本不导入旧租户 Flow，也不根据旧数据推断 `CUSTOM`；所有租户重新初始化为 `INHERIT_DEFAULT`。
5. 如果客户端绑定需要保留，应从应用客户端主数据重新生成，不读取旧 `flow_definition_key`。

旧 09-13 SQL 与新版模型不能同时存在于初始化目录，避免新环境按顺序执行后重新创建旧表或重复灌入租户快照。

### 7.4 发布原子性

发布事务应执行：

1. 锁定逻辑 Flow 当前发布指针或取得分布式发布锁。
2. 重新执行完整校验。
3. 将旧 `PUBLISHED` 标记为 `RETIRED`。
4. 将目标草稿标记为 `PUBLISHED`。
5. 更新当前版本索引。
6. 写入 outbox 事件和审计记录。

数据库提交后异步广播事件。运行时即使尚未收到事件，也可依赖短 TTL 或版本索引校验最终收敛。

## 8. API 设计草案

### 8.1 平台默认 Flow

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/admin/platform/auth-flows` | 按类型查看当前发布版本和草稿 |
| `POST` | `/admin/platform/auth-flows/{flowType}/drafts` | 基于当前发布版本创建草稿 |
| `PUT` | `/admin/platform/auth-flows/drafts/{id}` | 修改草稿元数据 |
| `PUT` | `/admin/platform/auth-flows/drafts/{id}/executions` | 整体替换草稿步骤，服务端重排 |
| `POST` | `/admin/platform/auth-flows/drafts/{id}/validate` | 返回错误、警告和能力依赖 |
| `POST` | `/admin/platform/auth-flows/drafts/{id}/publish` | 发布并原子切换当前版本 |
| `POST` | `/admin/platform/auth-flows/{flowKey}/versions/{version}/retire` | 退役非当前版本 |

### 8.2 租户 Flow

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/admin/tenant/auth-flows/selections` | 查看每类 Flow 的继承/自定义状态 |
| `POST` | `/admin/tenant/auth-flows/{flowType}/customize` | 从当前默认写时复制租户草稿 |
| `PUT` | `/admin/tenant/auth-flows/drafts/{id}` | 修改租户草稿 |
| `PUT` | `/admin/tenant/auth-flows/drafts/{id}/executions` | 修改租户草稿步骤 |
| `POST` | `/admin/tenant/auth-flows/drafts/{id}/validate` | 租户发布前校验 |
| `POST` | `/admin/tenant/auth-flows/drafts/{id}/publish` | 发布并切换为 `CUSTOM` |
| `POST` | `/admin/tenant/auth-flows/{flowType}/restore-default` | 显式恢复默认 |
| `GET` | `/admin/tenant/auth-flows/{flowType}/diff-default` | 与来源/当前默认版本比较 |

### 8.3 解析与诊断

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/admin/auth-flows/resolve-preview` | 输入 tenant/client/flowType，返回来源、版本和步骤，不执行 |
| `GET` | `/admin/auth-flows/capabilities` | 返回 FlowType、Task、ConditionEvaluator 元数据 |
| `GET` | `/admin/auth-flows/resolution-audits` | 查询解析、降级和失败记录 |

所有写 API 必须要求 `If-Match` 或 `lockVersion`；发布接口应支持幂等键，避免超时重试造成重复版本。

## 9. 运行时解析算法

### 9.1 解析优先级

```text
客户端级选择（如存在）
  -> CUSTOM：加载租户自定义当前已发布版本
  -> INHERIT_DEFAULT：直接加载平台默认
  -> INHERIT_TENANT/不存在：继续

租户级选择
  -> CUSTOM：加载租户自定义当前已发布版本
  -> INHERIT_DEFAULT/不存在：加载平台默认

平台默认
  -> PUBLISHED + enabled + valid：返回精确版本
  -> 权威 NOT_FOUND：尝试代码内置安全基线
  -> UNAVAILABLE / DISABLED / INVALID：失败关闭
```

### 9.2 建议契约

避免 `FlowDefinitionLoader` 继续用 `null` 表达所有失败，建议引入：

```text
FlowResolutionResult
  RESOLVED(source, flowKey, version, definition)
  NOT_FOUND(source, flowType)
  UNAVAILABLE(source, cause)
  DISABLED(source, flowKey, version)
  INVALID(source, flowKey, version, violations)
```

`FlowResolver` 负责策略，`VersionedFlowCatalog` 负责精确加载，二者不要把数据库异常转换成 `NOT_FOUND`。

### 9.3 Session 固定版本

Flow Session 至少保存：

```text
tenantId
clientId
flowType
flowSource          PLATFORM_DEFAULT | TENANT_CUSTOM | BUILT_IN | YAML_LOCAL
flowKey
flowVersion
definitionHash
currentExecution
createdAt/expiresAt
```

Resume 使用 `flowSource + flowKey + flowVersion` 精确读取历史版本。被标记 `RETIRED` 的版本仍可供未过期 Session 恢复；只有草稿不可执行。

## 10. 核心业务流程

### 10.1 新增租户

1. 创建租户主数据。
2. 为服务端支持的 FlowType 批量写入 `sys_tenant_flow_selection(INHERIT_DEFAULT)`。
3. 不写入租户 Flow Definition/Execution。
4. 创建应用客户端时默认 `INHERIT_TENANT`，只有显式需求才创建客户端覆盖。
5. 初始化完成后通过解析预览验证每个 FlowType 都能得到平台默认或内置基线。

结论：新增租户应“设置默认选择”，不应“复制默认 Flow 作为租户 Flow”。

### 10.2 首次自定义

1. 管理员点击“基于默认创建自定义”。
2. 服务端锁定当前平台默认版本并复制到租户草稿。
3. 记录 `derived_from_default_key/version`。
4. 租户修改并验证草稿；此时线上仍继承默认。
5. 发布成功后，事务内切换选择为 `CUSTOM`。
6. 新会话使用租户版本；既有 Session 继续原版本。

### 10.3 恢复默认

1. 展示当前自定义版本与平台当前默认的差异和影响客户端。
2. 管理员确认后将选择切换为 `INHERIT_DEFAULT`。
3. 发布选择变更事件并失效解析缓存。
4. 历史租户版本保留为 `RETIRED` 或历史 `PUBLISHED` 快照，不物理删除。

### 10.4 平台默认发布

1. 平台管理员从当前版本创建草稿。
2. 发布前执行 Task 注册、条件、配置、路径和兼容性校验。
3. 对所有继承租户执行影响预览；高风险变更需双人审批或变更单号。
4. 原子发布新版本并广播事件。
5. 观察解析失败率、Challenge 完成率和认证成功率；必要时将旧版本重新发布为新版本，不原地回滚数据。

## 11. YAML-only 客户端边界

### 11.1 `apollo-auth-server`

保留以下本地职责：

- OAuth2 Client Login Flow 定义在 `bootstrap-oauth2-client.yaml`。
- `apollo-auth-local-principal-map`、`apollo-auth-login-policy`、`apollo-auth-local-session-persist` 等 Task 依赖本地 Bean。
- 注册信息、endpoint、secret 引用等客户端依赖仍由 YAML/环境变量提供。
- 应用启动时校验本地 Flow，不从用户中心加载动态版本。

原因是这些 Task 只存在于客户端进程；服务端即使能保存其 ID，也无法在自己的运行时执行这些依赖。

### 11.2 `apollo-user-center` 社交登录

- Provider 定义、client secret 引用、endpoint 等可继续来自 YAML/Nacos/Secret Store。
- 社交登录的执行编排由服务端 Flow 管理。
- 发布前必须验证所有社交 Task 已在当前服务端部署中注册。
- 秘钥和 Provider 配置不进入 Flow Execution `config`，Flow 仅引用受控能力 ID。

## 12. 缓存、事件、审计与可观测性

### 12.1 缓存

- 已发布 Flow 版本不可变，可按 `source:tenant:flowKey:version` 长 TTL 缓存。
- 当前发布指针和选择状态使用短 TTL，并由事件主动失效。
- 缓存 miss 可以查询数据库；数据库异常不得读取过期选择后静默降级到内置默认。
- 可配置短时 stale-read 仅用于已固定版本的 Resume，且必须有明确时限和指标。

### 12.2 领域事件

- `PlatformFlowPublishedEvent`
- `TenantFlowPublishedEvent`
- `TenantFlowSelectionChangedEvent`
- `ClientFlowSelectionChangedEvent`
- `FlowResolutionFallbackEvent`
- `FlowResolutionFailedEvent`

建议使用事务 outbox，保证发布事务与失效事件不丢失。

### 12.3 审计字段

审计记录至少包含：actor、tenant、client、flowType、source、flowKey、version、旧值、新值、原因、requestId、时间。不得记录密码、MFA code、第三方 token 或 secret。

### 12.4 指标

- `flow_resolution_total{source,flow_type,result}`
- `flow_resolution_latency_ms{source,flow_type}`
- `flow_builtin_fallback_total{flow_type,reason}`
- `flow_publish_total{scope,flow_type,result}`
- `flow_session_resume_total{source,result}`
- `flow_cache_hit_ratio{cache}`
- `flow_validation_failure_total{rule}`

内置基线 fallback 出现即应记录告警候选；连续出现或比例超过环境阈值时告警。

## 13. 安全与非功能要求

### 13.1 安全

- 平台默认管理和租户自定义管理使用独立权限，例如 `flow:platform:*`、`flow:tenant:*`。
- 租户 ID 只从认证上下文取得，不接受请求体指定后直接信任。
- 发布和恢复默认属于高风险操作，必须审计；平台默认发布建议支持双人审批。
- Execution config 必须经过 Task 声明的 schema allowlist 校验并限制大小。
- 管理 API 不返回 secret；Flow config 不保存 secret。
- 自定义 Flow 不能引用未注册、未授权或与 FlowType 不兼容的 Task。

### 13.2 性能与可用性

- 解析热路径不应进行多次列表查询；选择、发布指针、精确版本应最多形成一次缓存命中链。
- 性能目标在 P0 通过现网基线确定，不在缺少测量时预设绝对数字。
- 发布故障不影响已开始 Session；已发布版本必须可按版本读取。
- 管理面不可用不应影响已缓存且数据库可读的运行时 Flow。

### 13.3 兼容性

- MySQL 与 Kingbase DDL/DML 同步交付。
- Java 8 模块不得引入超出当前编译基线的语法或依赖。
- API DTO 明确统一使用 `flowKey`，清理前端 `alias` 和不存在的 `topLevel`。

## 14. 故障模式与处理

| 故障 | 运行时行为 | 运维动作 |
| --- | --- | --- |
| 租户 `CUSTOM` 引用不存在 | 失败关闭 | 阻断发布；告警并修复选择 |
| 自定义版本被禁用/无效 | 失败关闭 | 恢复默认或发布修复版本 |
| 平台默认权威 `NOT_FOUND` | 尝试代码内置基线 | 记录 fallback 指标并补齐默认数据 |
| 平台默认数据库不可用 | 失败关闭；固定版本 Resume 可按受控 stale 策略处理 | 数据库恢复、告警 |
| 默认发布事件丢失 | TTL 后收敛；outbox 重试 | 监控 outbox backlog |
| 发布并发冲突 | 乐观锁失败，一方重新基于新版本创建草稿 | 返回 409 和差异信息 |
| Task 未注册 | 发布校验失败 | 先部署 Task 再发布 Flow |
| Resume 版本已物理删除 | 禁止发生；版本保留门禁失败 | 从备份恢复版本数据 |
| 多个默认 Provider Bean 歧义 | 启动失败而不是随机选择 | 统一注入 composite/catalog 并补 Context 测试 |

## 15. 架构决策记录

### ADR-001：平台默认与租户自定义使用独立聚合和表

**状态：Proposed**

**决策**：默认和自定义定义/Execution 物理分离，共享稳定的领域接口和校验器。

**收益**：权限、生命周期、唯一约束和审计清晰。  
**代价**：需要双库重建脚本和两套 Repository。

**备选**：现有表增加 `scope/origin`；改造较少，但长期隔离成本更高。

### ADR-002：新租户继承默认，不复制默认定义

**状态：Proposed**

**决策**：新租户只创建显式 `INHERIT_DEFAULT` 选择。首次自定义时写时复制。

**收益**：默认升级可传播，数据量显著下降，继承语义可审计。  
**代价**：运行时必须可靠解析平台默认；平台发布影响面更大。  
**备选**：继续复制快照；实现简单，但无法自然获得默认升级。

### ADR-003：已发布 Flow 版本不可变

**状态：Proposed**

**决策**：采用 `DRAFT -> PUBLISHED -> RETIRED`，所有修改形成新版本。

**收益**：Resume、审计、回滚和灰度可复现。  
**代价**：数据保留和发布流程更复杂。  
**备选**：原地更新；无法保证运行中会话一致性，不采用。

### ADR-004：服务端动态管理，客户端本地 YAML 管理

**状态：Proposed**

**决策**：只有拥有服务端 Task 能力目录和数据库 Loader 的服务接入动态管理；本地依赖客户端使用 YAML。

**收益**：避免服务端保存但无法执行客户端 Task 的伪动态配置。  
**代价**：两种配置模式需要清晰文档和测试。  
**备选**：所有 Flow 全部远程管理；跨进程依赖不可执行，不采用。

### ADR-005：只有 `NOT_FOUND` 允许进入代码默认基线

**状态：Proposed**

**决策**：`UNAVAILABLE`、`DISABLED`、`INVALID` 均失败关闭。

**收益**：防止数据库故障或安全策略错误被静默绕过。  
**代价**：故障时认证可用性低于无条件 fallback。  
**权衡**：认证策略正确性和可审计性优先于不受控可用性。

### ADR-006：旧 Flow 数据无兼容重建

**状态：Accepted（项目约束）**

**决策**：直接清理 `sys_auth_flow_definition`、`sys_auth_flow_execution` 和失效绑定；删除旧 09-13 SQL，以新版 V2 初始化脚本重建。

**收益**：无需旧表迁移、双读、shadow compare 和兼容 Resolver；领域模型与数据库从第一天保持一致。

**代价**：执行窗口内旧 Flow 数据不可恢复为业务配置，所有租户按默认继承重新初始化。

**前提**：目标环境允许重新执行初始化 SQL，且执行前已确认不存在必须保留的租户自定义 Flow。

## 16. 分项目实施清单

### 16.1 `spark-iam`

- 定义 `FlowReference`、`FlowSource`、`FlowResolutionResult/ErrorCode`。
- 扩展 Session Snapshot，固定 source/key/version/hash。
- 提供精确版本加载接口；Resume 不调用当前默认解析。
- 将所有代码默认 Provider 收口为唯一 `CompositeFlowDefaultsProvider` 或 `BuiltInFlowCatalog`。
- 补 `NOT_FOUND` 与 `UNAVAILABLE` 不同处理的契约测试。
- 补多个 Provider 的 Spring 自动装配 Context 测试。

### 16.2 `apollo-user-center`

- 新增平台默认、租户自定义、选择状态、发布审计的数据模型和双库脚本。
- 实现平台/租户分离的 Repository、Application Service、Controller 和权限。
- 实现写时复制、发布、恢复默认、差异查看和解析预览。
- 改造数据库 Loader 为 Versioned Catalog，保留精确历史版本读取。
- 实现选择解析器、错误分类、缓存、outbox 和指标。
- 将新租户 Provisioner 改为初始化选择，不复制定义和 Execution。
- 删除旧 Provisioner 的复制逻辑和旧 Flow CRUD/Resolver 兼容路径。
- 删除 MySQL、Kingbase 的旧 09-13 SQL，并提供单一 V2 初始化脚本。
- 对社交登录、OAuth2、OIDC、Browser、Direct Grant 完成端到端验证。

### 16.3 `spark-user-web`

- 增加“平台默认 Flow”页面，仅平台角色可见。
- 将现有页面调整为“租户 Flow”，展示继承、自定义、来源版本和默认更新提示。
- 增加“基于默认自定义”“发布”“恢复默认”“比较默认”操作。
- 客户端绑定改为选择器，不允许自由输入不存在的 FlowKey。
- FlowType 由能力 API 动态返回，不再硬编码 browser/direct-grant。
- DTO 统一 `flowKey`，删除无后端语义的 `topLevel`。
- 对发布冲突、验证错误和 fail-closed 原因提供明确提示。

### 16.4 `apollo-auth-server`

- 保持 `bootstrap-oauth2-client.yaml` 本地 Flow。
- 增加 YAML 本地 Flow 启动校验和最小集成测试。
- 文档明确本地 Flow 不出现在用户中心动态管理页。
- 不引入对平台 Flow 管理 API 的运行时依赖。

## 17. 分阶段计划与退出条件

### P0：决策与契约冻结

**工作**：评审 ADR、FlowType 范围、租户/客户端选择层级、权限、错误码、版本与 Session 契约；建立性能基线。  
**退出条件**：ADR Accepted；OpenAPI/DTO 和 DDL 草案评审通过；所有待决项有负责人。

### P1：Spark IAM 通用契约

**工作**：解析结果、错误分类、版本引用、Session 固定版本、Composite Provider 装配。  
**依赖**：P0。  
**退出条件**：契约测试、Resume 跨发布测试、Spring Context 测试通过；不改变现有 YAML 行为。

### P2：数据模型与重建脚本

**工作**：MySQL/Kingbase 新表、索引、约束、审计/outbox；删除旧 09-13 SQL；提供 V2 清理与初始化脚本。

**依赖**：P0；可与 P1 后半段并行。  
**退出条件**：空库初始化、已有旧表清理后重建、重复执行保护和执行前备份/回滚演练通过。

### P3：管理面后端

**工作**：平台默认、租户自定义、选择、校验、写时复制、发布、恢复默认、差异 API。  
**依赖**：P1、P2。  
**退出条件**：权限隔离、并发发布、幂等、审计和双库集成测试通过。

### P4：运行时解析与观测

**工作**：Versioned Catalog、解析器、错误分类、缓存、事件和指标；不实现旧 Resolver shadow compare。

**依赖**：P1、P2；可与 P3 部分并行。  
**退出条件**：五类 Flow 解析矩阵通过；只有 `NOT_FOUND` 可 fallback；Resume 固定版本通过。

### P5：管理前端

**工作**：默认与租户页面分离、动态 FlowType、版本/差异/发布/恢复默认交互。  
**依赖**：P3 API 稳定；可基于 OpenAPI mock 提前并行。  
**退出条件**：角色可见性、DTO、错误提示、主要操作 E2E 通过；type-check/build 通过。

### P6：停机重建与切换

**工作**：冻结 Flow 管理写入、备份旧表、部署新代码、执行 V2 SQL、验证五类默认、重新初始化租户选择和客户端绑定。

**依赖**：P3-P5。  
**退出条件**：所有租户解析为平台默认或明确自定义；核心认证冒烟通过；fallback/失败指标正常；执行级回滚演练完成。

### P7：稳定与收尾

**工作**：观察一个发布周期，确认无旧表、旧 SQL、旧 Resolver 和旧页面入口引用；归档执行备份和初始化记录。

**依赖**：P6。

**退出条件**：代码与文档检索不到旧表运行时依赖；审计、备份和 V2 初始化记录可查。

## 18. 数据库重建与回滚

### 18.1 执行前门禁

1. 确认环境允许重新初始化 Flow，且现有租户自定义配置无需保留。
2. 停止或冻结 Flow 管理写入，并等待旧 Flow Session 过期；无法等待时应安排认证维护窗口。
3. 导出旧三张表作为执行级备份，仅用于数据库回退或问题取证，不用于 V2 数据导入。
4. 校验即将部署的应用版本不再引用旧 Entity、Mapper、Repository、Controller 和 SQL。
5. 在预发布环境完整执行一次与生产相同的清理、重建和认证冒烟。

### 18.2 重建顺序

1. 部署能够识别 V2 Schema、但尚未接收认证流量的新版本。
2. 清理旧 `sys_application_client_flow_binding` 数据和外键/索引。
3. 删除 `sys_auth_flow_execution`，再删除 `sys_auth_flow_definition`。
4. 创建平台默认、租户自定义、选择、客户端覆盖、审计和 outbox 表。
5. 发布 Browser、Direct Grant、Social Login、OAuth2 Client Login、OIDC Client Login 五类平台初始默认版本。
6. 为所有租户创建 `INHERIT_DEFAULT`；按应用客户端主数据重建需要的客户端选择。
7. 执行解析预览、数据库约束检查和五类认证冒烟后开放流量。

具体 DROP 顺序必须由 MySQL、Kingbase 脚本分别处理依赖关系，并使用明确表名，不使用模糊匹配或动态删除。

### 18.3 回滚

- 应用开放流量前失败：修复 V2 SQL 后重新清理并初始化，无需兼容旧模型。
- 应用开放流量后失败：停止认证流量，恢复执行前数据库快照并回退应用版本；这是数据库级整体回退，不是代码双读。
- 已进入 V2 的环境不通过恢复旧 Resolver 进行在线回退。
- V2 平台默认发布错误仍通过“基于旧 V2 版本创建并发布新版本”恢复，不原地修改历史版本。
- 执行成功并完成验收后，旧表备份按项目约定保留，不能被应用运行时读取。

## 19. 测试矩阵

| 层级 | 必测内容 |
| --- | --- |
| 单元测试 | 选择优先级、错误分类、写时复制、发布状态机、恢复默认、hash 规范化 |
| Repository | 平台/租户隔离、唯一约束、精确版本加载、MySQL/Kingbase 一致性 |
| Spring Context | 多默认 Provider 合成、Bean 唯一性、条件装配、YAML-only 不接远端 |
| 集成测试 | 平台发布、租户发布、客户端覆盖、缓存失效、outbox 重试、权限隔离 |
| Flow Engine | Browser、Direct Grant、Social、OAuth2、OIDC 的成功/失败/Challenge/Resume |
| 故障注入 | DB 不可用、缓存丢失、事件延迟、Task 缺失、错误版本、并发发布 |
| 重建测试 | 空库初始化、旧表清理、外键顺序、默认种子完整性、租户选择重建、重复执行保护 |
| 前端 E2E | 创建草稿、验证、发布、比较、恢复默认、冲突和无权限 |
| 性能测试 | 热缓存、冷缓存、发布后缓存风暴、批量租户选择初始化 |

## 20. 验收标准

- 新租户创建后，租户 Flow Definition/Execution 增量为零，选择记录为 `INHERIT_DEFAULT`。
- 平台默认发布后，继承租户的新会话使用新版本，自定义租户不受影响。
- 租户首次编辑前仍使用默认；发布后才切换 `CUSTOM`。
- 恢复默认后，新会话使用平台默认，历史自定义版本和审计仍可查看。
- `CUSTOM` 引用缺失时认证失败且有明确错误，不进入平台或内置默认。
- 数据库不可用时不伪装成 `NOT_FOUND`；只有真实 `NOT_FOUND` 进入代码基线。
- Challenge 发生后发布新版本，Resume 仍执行原版本。
- 平台管理员和租户管理员权限互不越界。
- FlowType、Task、ConditionEvaluator 均由能力 API 驱动，前端无硬编码缺口。
- `apollo-auth-server` 在服务端 Flow 管理不可用时仍按本地 YAML 正常启动和运行。
- 旧 09-13 SQL 已从 MySQL、Kingbase 目录删除，初始化入口只保留 V2 脚本。
- 代码、Mapper XML 和运行时查询不再引用旧 `sys_auth_flow_definition`、`sys_auth_flow_execution`。
- MySQL、Kingbase、后端测试、前端 type-check/build 和核心 E2E 全部通过。

## 21. 风险与缓解

| 风险 | 影响 | 缓解 |
| --- | --- | --- |
| 平台默认一次发布影响大量租户 | 认证大面积异常 | 影响预览、审批、灰度租户、快速重新发布旧内容 |
| 直接清理导致旧租户自定义 Flow 丢失 | 配置不可恢复 | 执行前业务确认、整表快照、维护窗口、预发布演练 |
| 版本数据增长 | 查询和存储压力 | 当前指针索引、历史归档策略、禁止物理删除未过期 Session 版本 |
| 缓存事件延迟 | 节点短时版本不一致 | 不可变版本、短 TTL、outbox 重试、版本指标 |
| 前后端契约继续漂移 | 管理操作错误 | OpenAPI/DTO 单一来源、契约测试、删除 alias/topLevel 歧义 |
| YAML 与动态模式被混用 | Task 在目标进程不存在 | 明确 deployment mode、启动/发布校验、UI 标注管理范围 |

## 22. 待评审决策

1. 客户端级选择是否需要 `INHERIT_DEFAULT`，还是只允许 `INHERIT_TENANT | CUSTOM`。
2. 平台默认发布是否强制双人审批，还是先以变更单号和权限隔离实现。
3. 内置代码基线缺失时的最终错误码和对外 OAuth 错误映射。
4. 历史版本保留周期；需保证大于最长 Flow Session TTL 和审计要求。
5. 是否允许租户从新平台默认重新创建草稿并三方比较，还是本期只提供只读 diff。
6. 重建窗口是否要求等待全部旧 Flow Session 过期，还是接受认证维护窗口。
7. 运行时 stale-read 是否仅允许 Resume，还是允许在严格时限内支持新会话。

## 23. 推荐评审顺序

1. 架构评审：确认 ADR-001 至 ADR-006。
2. 安全评审：权限、失败关闭、审计、平台默认发布风险。
3. 数据评审：双库 DDL、版本唯一约束、旧表 DROP 顺序、V2 初始化和整体回滚。
4. API/前端评审：默认与租户页面边界、选择层级和 DTO。
5. 运维评审：事件、缓存、指标、告警、灰度和故障演练。
6. 排期评审：按 P0-P7 拆分项目任务，以退出条件而非未经测量的工期数字作为阶段门禁。
