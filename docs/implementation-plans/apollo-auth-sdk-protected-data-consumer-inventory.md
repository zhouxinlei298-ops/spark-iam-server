# Apollo Auth SDK 消费方本地敏感字段台账

更新时间：2026-08-17

## 范围与原则

本台账仅记录 `apollo-quota`、`apollo-dataflow`、`apollo-purchase` 中已经接入或即将接入 auth-sdk 的调用链路。
人工填写、未接入 auth-sdk 的本地业务敏感字段和专用保护域均不属于本任务，不据此发起 P5 迁移评审。

`sys_third_login_user` 仍由业务侧通过 auth-sdk 的 BinHub 三方登录查询契约消费，属于独立 BinHub 专项，不进入本台账的通用 Reveal 或数据保护迁移。`sys_social_user` 是新定义的标准社交用户模型，当前不对业务侧提供 SDK 消费，继续按标准社交身份掩码快照治理。

- 普通 auth-sdk 查询只可使用 safe value，禁止把掩码值回写为业务明文。
- 发送通知优先使用 Action API；确需取得用户手机号时，只能显式 Reveal。是否允许持久化快照必须由业务逐项确认；本轮仅 dataflow 预警配置已获准写入业务手机号快照。
- 身份证号、合同要素和账户号是否保留由对应业务的法定留存要求决定；进入迁移前必须确认写入、查询、报表、历史数据和数据交换影响。
- 密码、令牌、私钥、数据源口令及其他凭据不进入本台账的通用 Reveal 范围。

## 优先迁移：消息接收人手机号

| 服务 | 本地模型 | 字段 | 当前用途 | 目标 |
| --- | --- | --- | --- | --- |
| quota | `ProjectMessageConfigUser` | `phone_number` | 项目消息配置接收人 | 提交时按 `userId` 通过 auth-sdk 批量 Reveal 生成真实手机号快照；本轮业务确认可明文存储，普通查询仍只返回掩码值 |
| purchase | `ProjectMessageConfigUser` | `phone_number` | 项目消息配置接收人 | 提交时按 `userId` 通过 auth-sdk 批量 Reveal 生成真实手机号快照；本轮业务确认可明文存储，普通查询仍只返回掩码值 |
| dataflow | `MessageWarningUser` | `phone_number` | 预警消息接收人 | 提交时按 `userId` 通过 auth-sdk 批量 Reveal 生成真实手机号快照；本轮业务确认可明文存储，普通查询仍只返回掩码值 |
| dataflow | `WorkflowApplyRecordTaskUser`、`UserDetail`、`MessageWarningConfigUserDetail` | `phoneNumber` | 工作流/消息展示或投影 | 未接入 auth-sdk，本任务暂不处理 |

## 明确排除：人工填写的业务留存字段

| 服务 | 本地模型 | 代表字段 | 当前风险 | 迁移前必须确认 |
| --- | --- | --- | --- | --- |
| quota | `ProjectEnterprise`、`AgencyInvitation`、`ProjectContract` 等 | 证件号、联系人信息 | 人工填写的业务留存 | 不接入 auth-sdk，本任务不处理 |
| purchase | `ProjectEnterprise`、`AgencyInvitation`、`ProjectContract` 等 | 证件号、联系人信息 | 人工填写的业务留存 | 不接入 auth-sdk，本任务不处理 |
| dataflow | `RespondentEnterprise`、评审/代理人员等 | 证件号、联系人信息 | 人工填写或第三方业务快照 | 不接入 auth-sdk，本任务不处理 |

## 明确排除：专用保护域

| 服务 | 本地模型 | 字段 | 决策 |
| --- | --- | --- | --- |
| quota | `ProjectSectionMarginAccount`、`ProjectContract`、`AgencyContract` | 账户号、开户银行 | 业务侧专用保护域，本任务不处理 |
| purchase | `ProjectSectionMarginAccount`、`ProjectContract`、`AgencyContract` | 账户号、开户银行 | 业务侧专用保护域，本任务不处理 |
| dataflow | `MarginAccount` | 账户号 | 业务侧专用保护域，本任务不处理 |

## 人工确认入口：前端请求还是 RPC 回填

以下结论来自控制器、DTO/VO 与写入服务的静态追踪。表中的“前端”表示浏览器可直接提交该字段；
“RPC”表示当前代码中由服务间调用补充。请在迁移前由业务负责人确认字段的法定留存、导出和第三方交换需要，
尤其不能把 auth SDK 的掩码值重新写入这些本地字段。

| 领域 | 字段与本地模型 | 当前写入来源与接口 | 当前查询/回显接口 | 人工确认事项 |
| --- | --- | --- | --- | --- |
| user-center | 用户 `phoneNumber`、`email` | 前端 `POST /admin/user/save`、`POST /admin/user/update`；个人资料为 `POST /admin/user/basic-info/update`；忘记密码为 `POST /admin/user/forgotPassword`。前端定义在 `apollo-user-web/src/api/user.ts`。 | `POST /admin/user/page`、`POST /admin/user/list`、`GET /admin/user/getById`。 | 前端编辑页只能展示 safe value；手机号检索继续走 user-center 的 exact-search-token，不把掩码值作为查询条件回写。 |
| dataflow 预警 | `MessageWarningUser.phone_number` | **已改造**：`POST /message-warning-config/submit` 不再接收 `phoneNumber`，按 `userId` 调用 auth-sdk 批量 Reveal 后写入服务端手机号快照；`/message-warning-user/save|update` 同样不信任调用方手机号。 | `POST /message-warning-config/page`、`POST /message-warning-config/list`、`GET /message-warning-config/getDetailById`；底层用户管理接口也提供 `/message-warning-config-user/page|list|getById`。 | 本轮业务确认允许明文手机号快照落入业务表、无需额外加密；必须保持普通查询掩码、禁止日志输出，并确认历史快照保留期。 |
| dataflow 代理人员、保证金账户 | 证件号、账户号、联系人信息 | 前端直接传入。 | 对应业务详情、分页和导出接口。 | 未接入 auth-sdk，本任务不处理。 |
| quota / purchase 合同、保证金 | 证件号、账户号、联系人信息 | 前端直接传入或业务回填。 | 对应业务详情、分页和导出接口。 | 未接入 auth-sdk，本任务暂不处理。 |
| quota / purchase 项目消息配置 | `ProjectMessageConfigUser.phone_number` | **已改造**：`projectMessageConfigSubmit` 的提交用户对象不含手机号，服务端按 `userId` 通过 auth-sdk 批量 Reveal 后写入手机号快照。 | 项目消息配置用户普通查询接口。 | 允许明文手机号快照落入业务表、无需额外加密；普通查询必须保持掩码，禁止日志输出。 |

## 已完成与后续检查

- quota 和 purchase 的一次性项目成员历史回填 Job 已删除，不再产生额外的 auth 用户读取。
- auth-server 已提供 `/rpc/organization/batch-snapshot`，quota 与 purchase 的项目上报已改为按 200 条批量快照回填业主单位集团信息，避免逐记录调用单点业主单位详情接口。
- dataflow 场地预约短信已改为显式 Reveal：用途为 `SEND_NOTIFICATION`，字段为 `USER/PHONE`，每批 50 人。Phoenix `ContextTaskDecorator` 已负责异步租户和调用上下文传播；部署时仍需在 auth-server Nacos 调用方 allowlist 中加入 `apollo-dataflow-server`。
- quota、purchase 的项目消息配置提交已改为显式 Reveal：用途为 `SEND_NOTIFICATION`，字段为 `USER/PHONE`，每批 50 人；其项目消息配置 RPC 只返回掩码手机号并采用批量用户查询，dataflow 在实际短信派发前按用户 ID 批量 Reveal；部署前需在 auth-server Nacos 调用方 allowlist 中加入 `apollo-quota-server`、`apollo-purchase-server`、`apollo-dataflow-server`。
- dataflow 工作流审批刷新已将缺少组织类型的逐条 `getOrganizationById` 改为按 200 条批量组织安全快照；批量结果未命中、主体不匹配或不完整时 fail-closed，不请求安全属性投影。
- 仅对已接入 auth-sdk 的字段继续维护调用方、用途、批量上限、租户隔离和测试证据；上述人工业务字段不在本任务中建迁移计划。

## 工作流组织查询改造评估

### 当前调用形态

`apollo-dataflow`、`apollo-quota`、`apollo-purchase` 的 `TaskNodeOrganizationInvoker` 都先按审批岗位调用
`stationList`，随后按岗位组织类型执行下列查询之一：

- 业主管理机构：按业主单位 ID 调用 `getProprietorUnitById`，读取其关联的业主管理机构。
- 监察机构、行业主管单位、交易中心：依次以项目区域、区县、城市调用查询接口，直到命中或失败。
- 业主单位：直接使用流程申请记录已有的 ID 和名称，不需要 RPC。

因此一个工作流节点当前为 1 次岗位 RPC 加 0 至 3 次组织 RPC；区域 fallback 场景在三个服务中重复实现，
并且三处对空结果的断言时机略有差异。

### 推荐契约与职责

新增 `POST /rpc/organization/resolve-workflow`，由 `apollo-auth-server` 转发 user-center 新增的
`WorkflowOrganizationResolutionAdministrationOperations`。请求应包含：

- `stationIdList`；
- `proprietorUnitId`、`proprietorManageUnitId`；
- `competentUnitType`；
- `projectAreaCode`、`countyCode`、`cityCode`；
- `requiredOrganizationTypes`。

响应以组织类型为键返回 `selectedOrganizations`，同时返回按“项目区域、区县、城市”排序的
`candidateOrganizations` 与稳定错误码 `misses`。返回字段限定为组织 ID、名称、类型、区域和必要的安全路由字段。
不得透传动态属性、联系人、账户信息、业务密文或保护技术元数据。

user-center 负责一次读取岗位集合、业主关联和区域候选组织，并执行既有 fallback 优先级；auth-server 只校验
调用方/租户、转换 SDK DTO 和转发，不能直接调用 data-protection。消费方仍根据当前流程节点选择哪个组织类型，
该契约不理解流程定义、节点配置或审批人。

### 迁移顺序与验收

1. 先在 user-center、auth-server、auth-sdk 完成契约及“区域 fallback 结果与旧实现相同”的契约测试。
2. 以三个 `TaskNodeOrganizationInvoker` 的 `APPROVAL_STATION` 分支为首批替换点；固定任务配置分支保持不变。
3. 删除三个 `GovOrganizationProcessor` 的逐级 RPC 调用前，增加“每个任务节点仅调用一次
   `AuthManager.resolveWorkflowOrganizations`”测试。
4. 发布初期记录旧、新结果差异和 `misses`；缺少组织配置时沿用当前稳定业务错误，不自动回退到单点 RPC。

该改造能够把节点外部调用由常见的 2 至 4 次收敛为 1 次 SDK RPC。它需要新的稳定 Administration API，
不应以在 quota、dataflow、purchase 中增加缓存或复制 fallback 逻辑替代。

## dataflow 预警配置手机号专项结论

### 事实与风险

改造前，`MessageWarningUserDTO.phoneNumber` 是必填字段。浏览器正常通过通用 `UserSelect` 调用
`POST /admin/user/page` 选择用户时，user-center 已按 `@ProtectedOperation(USER)` 返回安全掩码值；
因此正常页面操作会把掩码手机号提交给 dataflow。这个“手机号来自用户分页”的约定不构成服务端可信来源：

- `POST /message-warning-config/submit` 直接把请求中的 `phoneNumber` 写入
  `sys_message_warning_user.phone_number`，不回查用户、租户、组织或 auth SDK；
- `/message-warning-config-user/save|update` 也可直接传入同一 DTO，形成第二个绕过入口；
- 预警任务读取该列，以手机号分组，并将其继续写入 `sys_message.receiver` 后直接调用短信网关。

所以改造前会同时出现两种错误结果：正常 UI 把掩码值当作号码发送；绕过 UI 的调用方可把任意真实或伪造号码
写入两个业务表并触发短信。

### 已确认实施口径

业务已确认，预警配置提交可以持久化服务端读取的真实手机号快照，且本轮不要求业务表额外加密。因此实施采用：

1. `MessageWarningUserDTO` 删除 `phoneNumber`，`submit` 与独立保存/更新入口均不会接收或使用前端手机号；
   为前端灰度兼容，旧请求中的同名字段会被反序列化层忽略。
2. 服务端按唯一 `userId` 集合每 50 条调用 `Reveal(USER, userIds, PHONE, SEND_NOTIFICATION, reason, correlationId)`；
   响应空、错误、字段/主体不匹配或结果缺失时 fail closed，整次提交不落库。
3. 得到的真实号码仅用于写入本次 `sys_message_warning_user.phone_number` 快照；禁止记录到应用日志或请求审计。
4. 配置详情和预警用户普通查询始终掩码手机号，不因本轮允许明文存储而向前端返回真实号码。

### 推荐目标模型

1. 后续可评估配置提交只接收和持久化 `userId`；用户名、姓名在服务端通过批量安全快照确认，详情接口仅返回掩码手机号。
2. 预警聚合改为按 `userId`，消息记录保存 `receiverOwnerType=USER`、`receiverOwnerId` 或等价引用，
   不再把手机号写入 `sys_message_warning_user.phone_number`、`sys_message.receiver`。
3. 真实发送的同一任务内，按租户将待发 `userId` 分批调用显式
   `Reveal(USER, userIds, PHONE, SEND_NOTIFICATION, reason, correlationId)`；仅用结果构造短信请求，发送后立即丢弃。
   Reveal 拒绝、投影缺失、租户不符或服务不可用时 fail closed，不发送短信。
4. 长期优先提供用户短信派发 Action API，使 dataflow 只提交用户 ID、模板与关联消息 ID；在该 API 就绪前可先采用
   批量 Reveal，但不得回填或缓存明文。

实施前需由业务确认：待发送/重试消息的法定保留期限、历史 `phone_number` 与 `receiver` 的清空或脱敏策略，
以及是否允许手机号变更后向新号码发送。上述选择决定消息表迁移与重试语义，不能在本计划中静默假设。
