# Apollo Auth SDK 数据保护与高频组织查询适配实施计划

- 日期：2026-08-16
- 状态：**部分实施（2026-09-23 核实回填）**——批量组织快照（`AuthManager.batchOrganizationSnapshot`）与显式 Reveal（`AuthManager.revealProtectedFields` + 服务端 `ProtectedFieldRevealApplicationService`/`ProtectedFieldRevealAudit`）已实现；剩余通知 Action API、消费方本地明文治理清单、SDK 1.x 兼容确认，另行排期。收口安排见 [minimum-acr-and-protected-data-closure-plan.md](minimum-acr-and-protected-data-closure-plan.md) §3
- 适用系统：apollo-user-center、apollo-auth-server、apollo-data-protection、apollo-auth-sdk
- 首批消费方：apollo-quota、apollo-dataflow、apollo-purchase
- 前置约束：受保护字段继续密文持久化；通用查询默认掩码；明文读取必须显式授权、显式用途和可审计

## 1. 背景

apollo-user-center 的固有用户字段、企业字段和组织动态属性已进入数据保护模型：业务表保存密文，`sys_protected_field_value` 保存精确索引与掩码投影，普通读取通过投影返回掩码。该方向不能回退为明文持久化，否则会破坏数据保护平台的最小权限边界。

与此同时，apollo-auth-sdk 是 quota、dataflow 和 purchase 的身份与组织数据主入口。当前调用存在两个叠加问题：

1. **RPC 放大**：SDK 以单对象、单类型接口为主，消费方在项目、报表和工作流中循环调用；组织路由还会按街道、区县、市逐级串行 fallback。
2. **明文语义不清**：历史响应对象中的 `phoneNumber`、`idNumber`、`contactPhone` 等字段被调用方默认视为明文。数据保护切换后，这些字段必须明确定义为安全值，否则会出现功能退化或不受控解密。

如果仅在现有 SDK 查询后逐字段调用数据保护解密，会形成：

```text
业务服务
  -> apollo-auth-server
  -> apollo-user-center
  -> apollo-data-protection
```

并且在字段数和记录数两个维度同时放大。本计划要求先按调用形态收敛为批量契约，再为少数真实需要明文的场景提供受控出口。

## 2. 消费方影响面

本轮对三个消费方的源码扫描结论：

- 直接 `AuthManager` 调用约 107 处。
- `getProprietorUnitById` 21 处，是最集中的组织单点查询。
- 监察机构、行业主管单位、交易中心查找在三个项目中各有 9 处调用；单个查找运行时最多按街道、区县、市串行发起 3 次 RPC。
- 工作流路由集中在 `TaskNodeOrganizationInvoker` 与 `GovOrganizationProcessor`，三个项目存在相似实现。
- 用户手机号定位主要来自项目登记回调，当前调用 `getUserByPhoneNumberAndOrganizationId`。
- 企业读取集中在 `getEnterpriseByCode`、`enterpriseList`、`enterprisePage`、`enterpriseListByCodeList`。
- quota、dataflow、purchase 的本地业务表仍存在联系人手机号、证件号、账号等明文字段；仅改造 auth-sdk 无法关闭全部数据保护风险。

purchase 项目已有本地约束：同一请求对同一外部服务或类的 RPC 不应超过 3 次。数据保护适配后的 SDK 契约应帮助消费方满足该约束，而不是要求每个消费方自行缓存拼接。

## 3. 目标

1. 通用组织、用户、企业读取不再逐字段、逐记录解密。
2. 工作流组织路由由多次串行 RPC 收敛为一次聚合解析。
3. SDK 1.x 保持二进制兼容，但历史敏感字段明确为 safe/masked 语义。
4. 新增显式 Reveal API，明文按租户、调用方、字段、用途和审计原因放行。
5. 消息、联系人等以“动作”替代明文外流，消费方尽量不复制手机号和证件号。
6. 认证与登录上下文只在服务端可信路径内短生命周期使用明文，不把明文放入通用登录用户快照。
7. 建立消费方本地明文字段治理清单，形成后续迁移边界。

## 4. 非目标

1. 不将用户和组织数据整体从 apollo-user-center 迁移到 apollo-auth-server。
2. 不恢复敏感字段明文持久化。
3. 不提供任意表、任意列、任意字段的通用解密代理。
4. 不做跨请求明文缓存；默认只在当前请求或受信动作执行期间短暂持有明文。
5. 不在本计划内完成 quota、dataflow、purchase 全部本地表加密迁移，仅建立清单和首批改造入口。
6. 不改变 OAuth/OIDC 协议端点语义；涉及 claim 时另行按 OIDC claim release 策略实施。

## 5. 核心决策

### 5.1 数据权威与门面分离

apollo-user-center 继续作为身份、组织和企业管理数据权威，负责：

- 业务密文与保护投影的一致性
- 掩码读取
- 精确索引查询
- 受控明文读取的内部适配
- 数据保护策略调用与审计上下文

apollo-auth-server 只作为消费方稳定门面，负责：

- 聚合多个组织类型的批量读取
- 将工作流路由输入转换为通用组织解析查询
- 维持 apollo-auth-sdk 1.x 兼容
- 对 Reveal 与 Action API 做调用方准入

该分层避免业务系统直接依赖 user-center Administration Client，也避免 auth-server 复制身份数据。

### 5.1.1 批量受控明文契约归属

批量 Reveal 契约按三层拆分，禁止把数据保护服务做成任意业务表的明文查询代理：

| 层级 | 归属 | 职责 | 禁止事项 |
| --- | --- | --- | --- |
| 解密原语 | apollo-data-protection | 提供批量受控解密，例如扩展 batch transform 的 `DECRYPT` 输出或新增 `batchDecrypt` | 不理解 userId、组织、租户、企业等业务语义 |
| 领域契约 | apollo-user-center | 新增 Protected Field Reveal Administration API，负责字段目录、owner 定位、密文读取、投影一致性、purpose 准入和审计 | 不把 provider、key、业务密文等技术细节透出给调用方 |
| SDK 门面 | apollo-auth-server | 暴露 `/rpc/protected-field/reveal`，校验调用方与租户上下文后委托 user-center | 不直接调用数据保护服务、不复制字段目录、不自行解密 |

因此，面向 quota、dataflow、purchase 的公开契约放在 apollo-auth-server；业务语义上的批量受控明文契约权威实现放在 apollo-user-center；apollo-data-protection 仅补齐批量解密原语。auth-sdk 只新增显式 `revealProtectedFields` 方法，不得在既有 getter、DTO 序列化或普通详情查询中隐式触发。

### 5.2 Safe Read 默认语义

所有既有查询响应中的敏感字段统一定义为 safe value：

| 字段类别 | 1.x 兼容字段 | 新增显式字段 |
| --- | --- | --- |
| 用户手机号 | `phoneNumber` 返回掩码 | `phoneNumberMasked` |
| 用户邮箱 | `email` 返回掩码 | `emailMasked` |
| 企业法人证件号 | `legalPersonIdNumber` 返回掩码 | `legalPersonIdNumberMasked` |
| 企业法人手机号 | `legalPersonPhone` 返回掩码 | `legalPersonPhoneMasked` |
| 企业联系人手机号 | `contactPhone` 返回掩码 | `contactPhoneMasked` |
| 自然人证件号 | `idNumber` 返回掩码 | `idNumberMasked` |
| 自然人手机号 | `contactPhone` 返回掩码 | `contactPhoneMasked` |
| 组织动态属性 | `fieldValue` 返回掩码 | `maskedValue`、`protectionFieldCode` |

兼容字段不得返回密文。若投影缺失，服务端 fail closed 并返回稳定错误，不允许把业务密文误当安全值下发。

### 5.3 Reveal Read 显式明文语义

新增批量受控明文契约，仅面向确实需要明文的业务动作：

```text
POST /rpc/protected-field/reveal
```

请求核心字段：

| 字段 | 约束 |
| --- | --- |
| `ownerType` | 仅允许登记过的 USER、ENTERPRISE、ORGANIZATION 等 owner |
| `ownerIds` | 批量 ID，单批上限建议 200 |
| `fieldCodes` | 仅允许字段 allowlist |
| `purpose` | 固定枚举，例如 `SEND_NOTIFICATION`、`IDENTITY_VERIFICATION`、`CONTRACT_RENDERING` |
| `reason` | 必填业务原因，禁止只填通用描述 |
| `correlationId` | 必填，串联业务请求、审计与日志 |

响应只包含被允许的字段，不返回密文、provider/key 元数据或掩码以外的其他投影内容。拒绝结果必须逐项说明稳定原因码。

Reveal API 不得作为普通对象详情接口的一部分自动触发，也不得由 SDK 内部在序列化阶段隐式调用。

### 5.4 Action API 优先于明文返回

消息、短信、邮件、联系人转交等场景优先提供动作契约，例如：

```text
notifyUsers(userIds, scene, templateParams, correlationId)
notifyContacts(ownerType, ownerIds, fieldCode, scene, correlationId)
```

动作 API 由 user-center 或授权的通知服务在受信路径内解析联系人并执行发送，消费方只提交主体 ID 和业务参数。首批目标是从项目登记回调、消息配置和预警发送链路中移除手机号复制。

### 5.5 明文短生命周期

受控明文只允许存在于当前请求调用栈。禁止以下行为：

1. 写入业务表、缓存、日志、异常消息或响应外的审计载荷。
2. 放入通用 `LoginUserInfo` 或长期 Redis session。
3. 作为 Map、JSON 或 thread-local 参数跨层传递。
4. 在客户端进行二次缓存。

认证链路中验证码、找回密码、登录通知等需要明文的步骤，应在服务端动作内部完成解析和使用；对外仍只返回掩码或动作结果。

### 5.6 apollo-user-center 保护字段盘点

本盘点只定义候选边界，不表示全部进入首批 Reveal allowlist。字段是否进入目录必须同时确认写入链路、查询链路、历史迁移、掩码投影和 SDK 消费语义。

#### 已在保护目录

| 表 / 模型 | 字段 | ownerType |
| --- | --- | --- |
| `sys_users` | `email`、`phone_number` | `USER` |
| `sys_enterprise` | `legal_person_id_number`、`legal_person_phone`、`contact_phone`、`contact_email` | `ENTERPRISE` |
| `sys_enterprise_auth` | `apply_user_phone` | `ENTERPRISE_AUTH` |
| `sys_enterprise_subject` | `open_bank_account` | `ENTERPRISE_SUBJECT` |
| 组织动态属性 | `contactPhone`、`idNumber`、`beneficiaryAccountNumber`、`beneficiaryOpeningBankNumber` | `ORGANIZATION` |

其中 `ENTERPRISE_AUTH` 与 `ENTERPRISE_SUBJECT` 需要补充确认历史迁移适配器的物理定位；若没有独立迁移路径，应作为一致性缺口优先处理。

#### 建议纳入保护的候选

| 表 / 模型 | 候选字段 | 处理建议 |
| --- | --- | --- |
| `sys_users` | `birthdate`、`address` | 个人生日和住址属于自然人敏感属性；与 email、phone 一样使用密文、掩码和 Reveal 目录 |
| `sys_enterprise` | `legal_person_name`、`contact_name`、`contact_address` | 姓名按展示授权与掩码治理；联系人地址若可能包含自然人住址，应纳入保护 |
| `sys_enterprise_subject` | `open_bank_account_name` | 若可能为自然人户名，应与账号一起保护；纯企业户名可降级为掩码展示 |
| `sys_user_attribute` | 按模板字段选择 | 不能整列加密；应仿照组织动态属性建立字段目录，仅纳入手机号、证件号、住址等明确敏感字段 |
| `sys_station_attribute` | 按模板字段选择 | 与用户动态属性相同，先建立模板字段分类，再保护确定包含自然人 PII 的字段 |

用户姓名、昵称、头像、组织名称和父子关系不建议默认加密。姓名和头像优先做展示授权、访问控制与审计；组织路由字段保持明文，否则高频组织查询和缓存会被破坏。

#### 只做脱敏或动作化治理

| 表 / 模型 | 字段 | 处理建议 |
| --- | --- | --- |
| `sys_sms_record` | `receiver`、`context`、`template_param`、`sms_result` | 接收人保存掩码或通知任务引用；模板与回执先做 PII allowlist、脱敏和保留期治理，不提供长期可逆明文 |
| `sys_work_order_execute_trace` | `executor_phone` | 首选保存 executor userId 并展示掩码；确需历史兼容时再补密文迁移 |
| 登录日志、操作日志 | `account`、`user_name`、自由文本 | 保存前脱敏并治理保留期，不纳入通用 Reveal |
| `tenant_info` | `phone_number`、`email`、`contact` | 当前业务不使用这些联系人字段，不新增 `TENANT` ownerType、不纳入保护目录；确认无读写依赖后从管理契约移除并做置空/删列清理 |

消息类场景优先走 Action API：调用方提交 userId、ownerId、fieldCode、场景和 correlationId，由服务端受信路径完成联系人解析与发送，避免为发送短信而把明文返回给业务系统。

#### 专用密钥治理，不进入通用 Reveal

| 表 | 字段 | 处理建议 |
| --- | --- | --- |
| `sys_user_mfa` | `secret_key`、`scratch_codes` | 高价值认证凭据，应使用专用 secret envelope、KMS 引用或可验证密文方案；不得通过业务 Reveal API 下发 |
| `sys_datasource_config` | `password` | 改为密钥服务引用或 envelope encryption，并收紧管理面权限 |
| `tenant_email_config` | `password_encrypted` | 继续按 SMTP secret 专用模型治理，不复用业务 PII 字段目录 |
| OAuth client / token / code / 密码哈希 | 凭据类字段 | 使用专用凭据存储和协议生命周期管理，不作为业务字段 Reveal |

#### 本计划明确排除

`sys_third_login_user` 仍是业务侧 BinHub 三方登录 SDK 查询的底层数据来源，但不纳入本数据保护适配和通用批量 Reveal 清单；其 `mobile`、`email`、`id_num`、`user_data` 等字段继续由 BinHub 三方登录专项治理。标准社交链路的 `sys_social_user` 是新定义的社交用户模型，当前没有业务侧 SDK 消费，不纳入本任务的通用 Reveal，继续按标准社交身份掩码快照处理。`tenant_info` 的联系人字段业务上不使用，也不进入保护目录；按字段退役流程清理，不为了保护而保留无效数据面。

## 6. 契约设计

### 6.1 组织批量快照

SDK 新增：

```text
POST /rpc/organization/batch-snapshot
```

请求按 `OrganizationRef` 批量传入：

| 字段 | 说明 |
| --- | --- |
| `organizationType` | 业主单位、业主管理机构、监察、主管、交易中心等 |
| `organizationId` | 已知 ID |
| `query` | 可选通用查询条件，例如区域、单位类型 |
| `includeAttributes` | 是否返回安全属性投影 |

响应统一为 `OrganizationSnapshot`：

| 字段 | 说明 |
| --- |
| `organizationType` / `organizationTypeName` | 组织类型 |
| `organizationId` / `organizationName` | 安全路由字段 |
| `parentOrganizationId` / `parentOrganizationName` | 上级信息 |
| `attributes` | 掩码后的动态属性 |
| `protection` | 字段是否受保护、掩码规则版本 |

apollo-auth-server 内部通过 user-center 批量 Administration API 获取，不允许按返回记录数循环调用。

### 6.2 工作流组织聚合解析

SDK 新增：

```text
POST /rpc/organization/resolve-workflow
```

请求一次携带：

| 字段 | 说明 |
| --- |
| `stationIdList` | 岗位 ID 集合 |
| `proprietorUnitId` | 业主单位 ID |
| `proprietorManageUnitId` | 业主管理机构 ID |
| `competentUnitType` | 行业主管类型 |
| `cityCode` / `countyCode` / `projectAreaCode` | 区域层级 |
| `requiredOrganizationTypes` | 本次确实需要的组织类型 |

响应返回候选和选择结果：

```text
selectedOrganizations: 按优先级选择后的组织
candidateOrganizations: 街道、区县、市级候选
misses: 未配置组织的稳定错误
```

该接口不得理解具体流程定义和业务节点，只提供组织类型、区域和优先级解析。工作流仍由消费方决定使用哪个 selected organization。

目标调用次数：

| 场景 | 现状 | 目标 |
| --- | --- | --- |
| 工作流任务节点组织选择 | 岗位 + 业主 + 逐级 fallback，常见 2-7 次 | 1 次 |
| 项目详情补组织名称 | 每项目 1-2 次 | 每页 1 次批量 |
| 报表补组织名称 | 循环单点查询 | 1 次批量 |

### 6.3 用户与企业批量安全快照

保留并规范化既有批量接口：

```text
POST /rpc/user/listByUserIds
GET  /rpc/enterprise/listByCodeList
POST /rpc/enterprise/list
POST /rpc/enterprise/page
```

新增或收敛：

```text
POST /rpc/enterprise/batch-snapshot
```

要求：

1. 响应字段全部为 safe value。
2. 服务端补掩码必须批量查询投影，不允许逐记录、逐字段访问数据库或数据保护服务。
3. 分页与列表接口返回的掩码投影必须在同一事务或一致性快照中读取。
4. 批量上限建议 200；更大集合由调用方分批。

### 6.4 受保护字段搜索

继续使用精确搜索令牌，不使用明文 SQL 匹配：

```text
getUserByPhoneNumber(phoneNumber, tenantId)
getUserByPhoneNumberAndOrganizationId(phoneNumber, organizationId)
```

这些接口的输入可以是调用方业务表单中获得的明文，但服务端必须：

1. 将明文转换为 exact search token。
2. 通过 `eq_idx` 定位用户。
3. 响应只返回掩码手机号。

调用方不得依赖响应中的 `phoneNumber` 反向保存联系人手机号。

## 7. 分阶段实施

### P0：基线与契约评审

工作项：

1. 冻结首批字段 allowlist 和 purpose 枚举。
2. 按“已在目录、首批新增、后续批次、仅脱敏、专用密钥、排除项”确认字段盘点。
3. 为现有 SDK 方法标注 safe/reveal/action 分类。
4. 采集 quota、dataflow、purchase 的 AuthManager 调用与 RPC 次数基线。
5. 确认消费方本地明文字段清单及保留原因。
6. 定义响应错误码：投影缺失、字段未授权、批量超限、purpose 无效、调用方未准入。

完成标准：

- 契约评审通过。
- 字段与 purpose 映射有唯一负责人。
- 候选字段的写入、查询、历史迁移和 SDK 影响均有批次结论。
- 三个消费方各输出至少一条高频链路的 RPC 基线。

### P1：批量 Safe Read

工作项：

1. user-center 增加 `OrganizationSnapshotQuery` 与批量组织快照 Administration API。
2. auth-server 新增组织批量快照与工作流组织聚合解析 RPC。
3. auth-sdk 增加对应 Feign/AuthManager 方法。
4. 用户与企业列表补齐显式 masked 字段。
5. 将组织动态属性掩码读取保持为批量投影查询。

完成标准：

- 工作流组织解析在标准场景下只需 1 次 SDK RPC。
- 批量接口无逐记录数据库查询；单次 auth-server 到 user-center 的调用次数有单元测试约束。
- safe 响应不出现密文和明文敏感值。

### P2：受控 Reveal 与批量解密

工作项：

1. 数据保护服务提供批量受控解密能力：优先扩展 batch transform 的 `DECRYPT` 输出，或新增 `batchDecrypt`。
2. user-center 增加内部 Protected Field Reveal 应用服务。
3. auth-server 暴露 Reveal RPC，并接入调用方、字段、purpose 准入。
4. 审计事件记录 caller、tenant、owner、field、purpose、reason、correlationId 与结果；不记录明文和密文。
5. SDK 暴露显式 `revealProtectedFields`，禁止在 getter 或转换器中隐式调用。

完成标准：

- 单次业务动作只需一次批量 Reveal RPC。
- 批量解密在数据保护服务端完成，auth-server/user-center 不循环调用单字段 decrypt。
- 全部允许和拒绝路径可审计。

### P3：Action API 与消息链路

工作项：

1. 定义 `notifyUsers` / `notifyContacts` 场景与模板参数契约。
2. 首批接入 quota、purchase 项目登记回调中的联系人定位和消息配置。
3. 接入 dataflow 消息分组与发送链路。
4. 消费方新增数据只保存 userId、ownerId、fieldCode 或通知任务 ID，不再复制手机号。

完成标准：

- 首批消息链路调用方不接触手机号明文。
- 发送失败返回稳定任务级错误，可由 correlationId 排查。
- 本地新增表和字段不再出现联系人手机号明文。

### P4：SDK 兼容迁移

工作项：

1. 发布 auth-sdk 1.x 兼容版本，旧字段返回 safe value，新字段显式命名 masked。
2. 在 Javadoc 与接口注释中标明旧字段语义和 2.x 退出计划。
3. 提供静态扫描规则，识别消费方对旧敏感字段的读取和持久化。
4. 迁移 quota、dataflow、purchase 的高频组织调用。
5. 迁移完成后评估 2.x 是否删除隐式敏感字段。

完成标准：

- 三个消费方主要链路对同一 AuthManager 类别的单请求 RPC 不超过 3 次。
- 不再循环调用组织详情接口。
- 旧敏感字段的剩余使用均有迁移或豁免记录。

### P5：本地明文数据治理

工作项：

1. 建立 quota、dataflow、purchase 本地敏感字段清单。
2. 将字段分为：仅展示、业务匹配、外部发送、法定留痕、可删除五类。
3. 仅展示字段改为引用 auth snapshot 或保存掩码。
4. 业务匹配字段改为 exact token 或 auth 解析接口。
5. 外部发送字段改为 Action API。
6. 法定留痕或确需保存的字段纳入各自服务的数据保护改造计划。

完成标准：

- 新业务不再新增敏感明文列。
- 首批联系人手机号链路完成去明文化。
- 每个存量明文字段有保留、迁移或退役决策。

## 8. 故障模式与安全边界

| 故障模式 | 要求 |
| --- | --- |
| 掩码投影缺失 | fail closed，返回稳定错误，不得返回密文 |
| 数据保护服务不可用 | Safe Read 不受影响；Reveal/Action API 拒绝并快速失败 |
| 批量请求过大 | 服务端限制单批上限，超限直接拒绝 |
| 字段未授权 | 逐项返回稳定拒绝原因，并审计 |
| 审计写入失败 | Reveal/Action 不放行；普通 Safe Read 不因此触发审计写失败 |
| 调用方伪造 purpose/reason | 服务端按 caller + field + purpose allowlist 校验 |
| 明文进入日志或异常 | 使用类型封装和序列化脱敏测试固定禁止 |
| 重复 Reveal | 以 correlationId 与业务动作为审计关联，不做跨请求明文缓存 |

## 9. 可观测性

必须为聚合边界增加低基数指标：

| 指标 | 类型 | 说明 |
| --- | --- | --- |
| `auth_organization_resolve_requests_total` | counter | 聚合解析调用次数 |
| `auth_organization_resolve_downstream_calls` | histogram | 每次聚合解析的 user-center 调用次数 |
| `auth_batch_snapshot_size` | histogram | 批量大小 |
| `protected_reveal_requests_total` | counter | 按 result、purpose 聚合的 Reveal 次数 |
| `protected_reveal_field_count` | histogram | 单次请求放行字段数 |
| `protected_reveal_rejected_total` | counter | 按稳定原因码聚合的拒绝次数 |

标签不得包含明文、密文、ownerId、fieldCode 或自由文本 reason。日志只允许记录 correlationId、稳定错误码和计数。

## 10. 测试与验收

### 10.1 user-center

1. 组织批量快照一次读取所有请求组织。
2. 动态属性掩码批量投影查询，无逐行解密。
3. 投影缺失、孤儿投影、重复投影均 fail closed。
4. Reveal 只允许登记字段和 purpose。
5. 审计事件不包含明文、密文和敏感投影。

### 10.2 auth-server

1. 工作流组织聚合接口一次返回 selected/candidate/misses。
2. 标准街道、区县、市 fallback 不产生多次下游 RPC。
3. safe 响应序列化后不出现明文手机号、证件号和联系人字段。
4. Reveal 调用方、字段和 purpose 准入测试。
5. 与 user-center 的转换映射使用合同测试固定。

### 10.3 auth-sdk

1. 1.x 旧字段二进制兼容。
2. 新增 masked 字段可反序列化。
3. fallback 不把失败转换为密文或空敏感值。
4. Javadoc 标注 safe/reveal/action 语义。

### 10.4 消费方回归

1. quota、dataflow、purchase 的工作流节点选择结果与旧逐级 fallback 一致。
2. 项目分页、报表、企业完整性等页面数据不变。
3. 项目登记回调仍能通过手机号和组织定位用户，但不保存明文手机号。
4. 首批消息发送任务可送达或返回可排查失败。
5. 单请求 RPC 预算满足各项目约束。

### 10.5 实施完成测试范围与交付物

本计划实施完成的定义不是代码合并或服务发布，而是完成以下测试范围并形成可审计的测试交付物。每个 P0-P5 阶段都必须执行与本阶段变更相关的测试；全部实施完成后，必须补齐跨服务和消费方回归，不得只提交单元测试结果。

#### 10.5.1 契约与参数校验

1. Reveal 请求校验：`ownerType`、`ownerIds`、`fieldCodes`、`purpose`、`reason`、`correlationId` 缺失、格式错误、空集合和重复值。
2. 验证 `ownerType`、字段目录和 purpose allowlist 的组合约束；未登记字段、未登记用途和不允许的 owner 类型必须拒绝。
3. 验证单批数量、单请求字段数量和请求体大小边界；边界值可成功，超限请求稳定拒绝。
4. 验证 auth-server 与 user-center 的请求、响应、错误码、字段语义和版本兼容；不得把内部 provider、key、密文或数据库结构透出。
5. 验证批量组织快照、工作流组织解析、用户和企业批量快照的空结果、部分结果、重复引用和未找到项语义。

#### 10.5.2 Safe Read 与敏感数据响应

至少覆盖以下接口及其分页、列表、详情和批量变体：

1. 用户：`/user/page`、`/user/list`、`/user/getById`、`/user/listByUserIds`。
2. 企业：`/enterprise/page`、`/enterprise/list`、`/enterprise/getById`、`/enterprise/getByCode`。
3. 企业申请和企业主体：`/enterprise_apply/page`、`/enterprise_apply/getById`、`/enterprise-subject/getById`。
4. 组织动态属性的分页、列表和详情接口，以及 `/organization/current` 的各组织类型分支。

每个接口必须验证：

1. 受保护字段只返回掩码或 safe value，不返回明文、业务密文、`provider`、`key`、`eq_idx`、保护元数据或内部异常堆栈。
2. 保护投影缺失、孤儿投影、重复投影、字段类型不匹配和保护服务异常时 fail closed；不得将密文当作安全值返回。
3. 空值、未保护字段、历史未迁移数据和部分字段成功时的响应语义稳定，且不会因为异常 fallback 泄露原始值。
4. DTO 映射、JSON 序列化、分页包装、缓存读写和日志拦截器均不会重新引入明文。

#### 10.5.3 写入、历史迁移与数据一致性

1. 用户 `email`、`phone_number` 的新增、修改、清空和重复提交。
2. 企业法人证件号、法人手机号、联系人手机号/邮箱的新增、修改、清空和历史数据回填。
3. 企业认证申请手机号、企业基本户账号及其关联主体的写入和迁移。
4. 组织动态属性 `contactPhone`、`idNumber`、`beneficiaryAccountNumber`、`beneficiaryOpeningBankNumber` 的新增、修改、清空和模板字段变更。
5. 每次写入都验证业务密文、`eq_idx`、掩码投影和字段目录的一致性；密文写入失败、索引写入失败或投影写入失败时不得产生半成功数据。
6. 重试、并发更新、事务回滚、重复迁移和断点续跑保持幂等；历史数据迁移后普通查询仍只返回 safe value，精确查询仍可工作。
7. `sys_third_login_user` 仍由业务侧经 auth-sdk 消费，但属于 BinHub 三方登录专项，不纳入本任务的通用保护迁移或 Reveal；`sys_social_user` 是新定义的标准社交用户模型，当前不被业务侧消费，也不纳入本任务；`tenant_info` 联系人字段同样不纳入。相关历史清理必须有独立脚本、校验结果和回滚边界。

#### 10.5.4 Reveal 安全与审计

1. 未准入 caller、未授权字段、purpose 不匹配、tenant 不匹配、owner 不属于当前租户、批量超限和非法 reason 均必须拒绝。
2. 审计写入失败时不得放行明文；数据保护服务不可用时 Reveal 快速失败且不降级返回密文或明文。
3. 同一请求只允许取得 allowlist 中的字段；请求中混入未授权字段时验证整体拒绝或逐项拒绝策略，不能静默扩大返回范围。
4. 审计事件可按 `caller`、`tenant`、`owner`、`field`、`purpose`、`reason`、`correlationId` 和结果追溯，但不得记录明文、密文、完整 ownerId、自由文本敏感信息或响应原文。
5. 验证 Reveal 只在显式 API 或受控 Action 内发生，getter、DTO 转换、JSON 序列化、缓存回源和普通详情查询不得隐式触发。
6. 验证跨租户、越权 owner、重放 correlationId、并发请求和超时重试不会绕过准入或产生不可追踪的明文读取。

#### 10.5.5 精确查询与批量性能

1. 用户手机号查询只使用保护索引或 exact search token，不执行明文 SQL、模糊匹配或全表扫描；无匹配、重复匹配和跨租户匹配结果正确。
2. 自然人、工程人员等 `identity` 查询使用 `fieldCode + eq_idx`，结果只返回掩码，不回显查询明文。
3. 批量 Reveal、批量快照和工作流组织解析在记录数为 1、边界值、最大批量和超大批量时均验证结果、超时、限流和错误码。
4. 单次批量 Reveal 只产生一次下游批量调用；组织快照、分页和列表场景无逐条查询、逐字段 decrypt 或 N+1 RPC。
5. quota、dataflow、purchase 的典型请求满足 RPC 次数预算；记录 auth-server、user-center、data-protection 的调用次数、P95/P99 延迟、吞吐、失败率和批量大小基线。
6. 验证缓存命中、缓存失效、批量拆分、下游超时、重试和熔断行为不会扩大调用次数或缓存明文。

#### 10.5.6 auth-server 管理接口回归

1. `/organization/current` 覆盖业主单位、业主管理单位、自然人、工程人员及其他组织类型，验证返回值、权限和字段投影一致。
2. `UserController`、`EnterpriseController`、`EnterpriseAuthController`、`EnterpriseSubjectController` 及组织动态属性相关管理接口不得直接泄露敏感字段。
3. 管理接口的分页、列表、详情、导出和错误响应不得包含明文、密文或敏感 DTO 原文；`@HttpRequestLog` 等请求日志不得记录敏感请求体和响应体。
4. 普通管理查询不得产生单字段 decrypt 或 N+1 Reveal；只有显式受控动作才可调用 Reveal/Action 契约。
5. 多租户、管理员角色、资源范围、组织类型和数据为空等权限矩阵均需回归，并验证拒绝响应不会暴露资源是否存在的敏感信息。

#### 10.5.7 auth-sdk 与消费方兼容回归

1. auth-sdk 1.x 二进制和 JSON 兼容：旧字段可反序列化，但其敏感值只能是 safe/masked value；新增 masked 字段可被旧客户端安全忽略或由兼容适配读取。
2. SDK 不会把密文当作 safe value，不会因 getter、Bean 映射、序列化或重试隐式发起 Reveal；Reveal 必须由调用方显式调用并传递 purpose、reason、correlationId。
3. quota、dataflow、purchase 均覆盖工作流组织选择、项目分页、报表、企业完整性、手机号定位用户、消息发送和失败重试。
4. 验证工作流组织选择结果与旧逐级 fallback 一致，普通业务页面数据不因掩码改造出现字段错位、空值误判或排序/过滤异常。
5. 消费方不得新增或继续复制不必要的手机号、邮箱、证件号明文；本地必须改为 userId/ownerId、掩码、exact token 或 Action 任务引用。

#### 10.5.8 必须提交的测试交付物

实施完成时必须随发布评审提交以下材料：

1. 测试范围清单，以及“接口-字段-调用方-场景-预期结果-测试用例/证据”的矩阵。
2. 脱敏、密文、投影缺失、跨租户和历史迁移等测试数据说明；测试数据不得使用真实生产明文。
3. user-center、apollo-auth-server、apollo-auth-sdk 的单元测试、契约测试、集成测试结果和失败用例处置记录。
4. quota、dataflow、purchase 的消费方回归结果、调用链路覆盖情况和旧行为对比结果。
5. RPC 次数、批量大小、P95/P99 延迟、吞吐、失败率和资源消耗的性能基线及实施前后对比。
6. 越权、跨租户、日志泄露、审计缺失、重放和故障降级的安全测试结果。
7. 未覆盖项、已知风险、临时措施、责任人、截止时间和发布豁免记录。
8. 发布前验收结论，明确测试负责人、业务负责人和安全负责人是否签字通过。

### 10.6 完成判定与阻断条件

1. P0/P1/P2 的全部测试通过后才允许进入灰度；P3-P5 相关链路未完成时，不得宣称本计划整体实施完成。
2. 以下任一问题都是发布阻断项：明文或业务密文出现在普通响应、日志、缓存或审计载荷；跨租户或越权 Reveal 成功；审计缺失仍放行明文；保护投影缺失时返回密文；精确查询使用明文 SQL；批量场景出现未评估的 N+1；auth-sdk 将密文误识别为 safe value。
3. 性能测试必须证明批量契约满足既定 RPC 预算和延迟目标；仅功能正确但调用次数或延迟未达标，不视为通过。
4. 所有未通过项必须有严重级别、影响范围、责任人、临时缓解措施和关闭期限；没有这些信息的遗留项不得作为“已知风险”直接放行。
5. 测试范围清单、测试矩阵、测试结果和未覆盖风险清单是实施完成的必要交付物，而不是可选附件。

## 11. 发布顺序

1. 发布 user-center 批量 Safe Read 与内部 Reveal 能力。
2. 发布数据保护服务批量受控解密。
3. 发布 auth-server 聚合 RPC 与 safe 响应语义。
4. 发布 auth-sdk 1.x 兼容版本。
5. 灰度迁移 quota、dataflow、purchase 的工作流和项目列表链路。
6. 灰度 Action API 与消息链路。
7. 清理消费方本地明文新增入口。
8. 评审 2.x 契约和旧字段退出。

每一步都保持旧单点接口可用，但新代码必须优先使用批量契约。回滚时可以切回旧接口；已产生的 Reveal 和 Action 审计不可删除。

## 12. 待确认问题

1. Reveal 首批 purpose 枚举是否只保留通知发送、实名核验和合同渲染。
2. 消息发送是由 user-center 内嵌通知服务完成，还是转发到独立通知平台。
3. 消费方本地法定留痕字段的合规保留期限与脱敏要求。
4. 组织批量接口单批上限取 200 还是与现有 enterprise 批量上限统一为 500。
5. auth-sdk 2.x 的发布窗口，以及旧敏感字段的最低兼容周期。
