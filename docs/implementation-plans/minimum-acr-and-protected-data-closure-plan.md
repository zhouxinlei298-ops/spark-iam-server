# minimum_acr 灰度验证与受保护数据计划收口实施计划

- 日期：2026-09-23
- 来源：2026-09-23 评审结论（决策人 admin），对应总体任务清单 §3 的 Q9/Q10/Q11
- 范围：三个独立工作流——A. `minimum_acr` 灰度验证与开启；B. Apollo Auth SDK 数据保护计划收口；C. 动态属性保护收口与启用
- 状态：执行中（B1 已完成回填，见 §3；D-8、恢复码文件下载与 T-33 已完成，见 §5）

## 1. 背景

2026-09-23 评审对三项悬置问题作出结论，本计划把结论转为可执行步骤：

| 编号 | 结论 | 落地工作流 |
| --- | --- | --- |
| Q9 | **master 不配置 `minimum_acr_value`（2026-09-23 决策）**：生产存在经堡垒机、VPN 访问的场景，附加验证可能无法触发/完成，因此不强制最低认证强度；工作流 A 关闭，机制保留备用 | 工作流 A（已关闭） |
| Q10 | Apollo Auth SDK 数据保护适配计划核心已实现，按「部分实施」收口；剩余范围另行排期 | 工作流 B |
| Q11 | 动态属性保护已实现、卡在启用门禁；`idNumber` 已确认不做（口径已统一为 3 个字段）；随后完成完成度与 PolicyBinding 核对 | 工作流 C |

## 2. 工作流 A：`minimum_acr` 灰度验证与开启

> **已关闭（2026-09-23 决策）**：master **不配置** `minimum_acr_value`，生产不强制最低认证强度。
> 原因：生产存在经**堡垒机、VPN** 访问的场景，交互式附加验证可能无法触发或完成，强制会阻断这类访问路径。
>
> 影响：A1–A6 不再执行；存量用户第二因素绑定率评估（A3）不再作为门禁；`minimum_acr` 生产开启阈值不再需要产品输入；
> 灰度 allowlist 保持为空，与它共用开关的 `acr_loa_map` 同样不在运行期生效。
>
> 保留：框架侧的**硬下限机制与灰度开关均已实现且不变**。如未来需对**特定客户端**（访问路径不含堡垒机/VPN）强制，
> 按 A1–A3 步骤执行即可，只需为目标客户端设置 allowlist 与策略值——以下内容作为备查步骤保留。

### A0 现状与开关语义

- **部署级灰度开关**：`ApolloProtocolPolicyProperties.minimumAcrAllowedClients`（`authorization-server/.../iam/protocol/infrastructure/policy/ApolloProtocolPolicyProperties.java:36`，前缀 `spark-iam.protocol-policy`）。空集合 = 暂不强制；`*` = 全部；其余按 clientId 精确匹配。`acr_loa_map` 与 `minimum_acr_value` **共用该开关**。
- **客户端策略值**：`sys_application_client_policy.minimum_acr_value`（`ApplicationClientPolicy`）。master 当前该行 `policy_rows = 0`。
- **强制语义**（框架 `AuthorizationInteractionStateMachine` + `AcrSatisfactionPolicy`）：配置后为**硬下限**，实际达成等级低于下限一律判不满足、不静默降级，返回 `login_required`（`prompt=none` 时 `interaction_required`），进入升级认证。
- **部署落点**：Nacos `apollo-user-iam.yaml`（当前**未配置**该属性；历史演练用启动参数覆盖）。

### A1 开发测试环境开启（仅配置，不改代码）

1. Nacos `apollo-user-iam.yaml` 增加 `spark-iam.protocol-policy.minimum-acr-allowed-clients: master`。
2. 为 master 客户端写入策略行 `minimum_acr_value = urn:spark-iam:acr:mfa`（管理端「应用客户端策略」页或直接 SQL）。
3. 重启或刷新 `apollo-user-center`，确认配置生效（观察启动日志与策略读取）。

### A2 验证矩阵（每条留档：请求、实际 `acr`、HTTP 结果、是否签发令牌）

| 场景 | 预期结果 |
| --- | --- |
| 仅密码认证 | 未达 mfa → `login_required`，不签发令牌，进入第二因素环节 |
| 密码 + TOTP | ID Token `acr = urn:spark-iam:acr:mfa`，`amr` 含 `pwd`/`otp`/`totp` |
| 密码 + Passkey 第二因素（`mfa-strong` 目标） | 达成对应等级，不低于 `mfa` |
| 请求 `acr_values` 低于 `minimum` | 不降级，仍按 `minimum` 强制 |
| 请求未登记的自定义 URN | fail-closed → `login_required` |
| 不在 allowlist 的客户端（对照组） | 不受 `minimum` 约束，行为与开启前一致 |

### A3 存量用户第二因素绑定率评估（决定生产开启时点的关键输入）

统计口径：master 租户活跃用户中，至少持有一种生效第二因素的比例。生效第二因素来源：

- `sys_user_verification_credential`：`status = 'ACTIVE'` 且 `method ∈ (TOTP, SMS_OTP)`
- `sys_passkey_credential`：`status = 'ACTIVE'`
- （可选口径）`sys_recovery_code`：未使用恢复码数 > 0

参考骨架（执行前按实体列名与租户字段核对）：

```sql
-- 分母
SELECT COUNT(*) AS total FROM sys_users WHERE tenant_id = 'master';
-- 分子（三表去重后计数，按 userId 合并）
SELECT COUNT(DISTINCT user_id) AS with_factor FROM (
  SELECT user_id FROM sys_user_verification_credential
   WHERE tenant_id = 'master' AND status = 'ACTIVE' AND method IN ('TOTP','SMS_OTP')
  UNION
  SELECT user_id FROM sys_passkey_credential
   WHERE tenant_id = 'master' AND status = 'ACTIVE'
) t;
```

### A4 生产开启条件与引导

- 开启条件：绑定率达到产品确认的阈值（建议在本计划执行时明确一个数值门槛）。
- 引导方案：登录页/设置页引导绑定 TOTP 或 Passkey；对未绑定用户，开启后会在登录流程中被强制进入绑定。
- **风险**：绑定率不足时开启将阻断存量用户登录（§9.19 历史教训的实质是 `acr` 无法达成，而非本机制本身）；因此绑定率评估是生产开启的**前置门禁**，不是可选项。

### A5 回滚

- 移除 allowlist 中的 `master`（或置空集合）+ 清空/还原客户端策略行的 `minimum_acr_value`，立即恢复为「不强制」。
- 回滚只影响后续授权请求，不影响已签发令牌与既有会话。

### A6 验收证据

配置变更单、A2 验证矩阵逐条留档、A3 绑定率报表、A4 若开启则附引导上线记录。

## 3. 工作流 B：Apollo Auth SDK 数据保护计划收口

### B1 状态回填（已完成，2026-09-23）

计划状态由「待评审」改为「部分实施」，已实现项与代码证据：

| 计划目标 | 实现 |
| --- | --- |
| 目标 2：工作流组织路由一次聚合解析 | `AuthManager.batchOrganizationSnapshot(...)` + `OrganizationBatchSnapshotRequest/Response`（`apollo-auth/apollo-auth-sdk`） |
| 目标 4：显式 Reveal API | `AuthManager.revealProtectedFields(...)` + `ProtectedFieldRevealRequest/Response/ItemResponse` + `ProtectedFieldPurpose`；服务端 `ProtectedFieldRevealApplicationService`、审计表 `ProtectedFieldRevealAudit`、Dubbo 出口 |
| 批量读（部分） | `enterpriseListByCodeList`、`userListByUserIds` |

### B2 剩余范围登记（推进与否另行排期）

1. **通知 Action API**：计划目标 5「消息、联系人等以动作替代明文外流」——SDK 中尚无对应类型，未实现。
2. **消费方本地明文字段治理清单**：计划目标 7——quota、dataflow、purchase 本地表仍存在联系人手机号、证件号等明文字段；跨三个业务团队，需单独立项。
3. **SDK 1.x 兼容与 safe/masked 语义确认**：计划目标 3 的剩余确认项。

### B3 建议

B1 已闭环文档口径；B2 的三项不阻塞任何在办工作，建议作为独立计划单独立项（而非追加本计划范围），避免与三条件的环境类工作混淆排期。

## 4. 工作流 C：动态属性保护收口与启用

**状态更新（2026-10-14）：本工作流终止，不再执行。** 组织相关数据保护按业务决策整体移除：`dynamic-protected-attributes.json`、`ORGANIZATION_*` PolicyBinding、动态属性目录与组织属性受保护读写/精确查询/遮蔽/揭示路径均已删除，组织属性回落普通 EAV 读写，`ProtectedFieldCode` 中的 `ORGANIZATION_*` 常量同步清理。下方 C0–C3 内容仅保留为历史记录；如后续重新引入，需按新的评审与验收口径重做。

### C0 口径澄清（已闭环，2026-09-23）

**结论：`idNumber` 确认不做**（延续此前决定）。实际生效范围 = 3 个字段，与现有配置、数据保护服务 V001 PolicyBinding 一致。已同步更新的口径位置：

- `dynamic-protected-attributes-implementation-plan.md`：M0 冻结范围改为 3 个字段、JSON 示例移除 `idNumber` 块、注明常量残留；
- `apollo-data-protection/docs/user-center-new-write-pilot-checklist.md` 与 `masked-read-write-query-implementation-plan.md`：字段列表同步为 3 个并登记排除说明。

**残留清理结论（2026-09-23）**：`ProtectedFieldCode.ORGANIZATION_ID_NUMBER` 不删除。它仅保留给历史数据迁移的旧值识别与隔离；注释已登记“ORGANIZATION 生效范围为 3 个字段、自然人证件号语义不做、不登记新 PolicyBinding、不作为新增写入入口”。新增运行时写入入口不引用该常量。

### C1 完成度核对（对照计划验收清单逐项）

1. 业务私有 JSON 声明动态受保护字段（`dynamic-protected-attributes.json`）
2. 目录解析并向 SDK 只暴露通用 `ProtectionDescriptor`（`DynamicProtectedAttributeCatalog`）
3. `sys_organization_attribute.field_value` 对受保护字段只保存密文（`OrganizationProtectedAttributeCoordinator`）
4. 默认读取只返回 `masked_value`（`OrganizationProtectedAttributeReadMaskerImpl`）
5. 精确查询走 `eq_idx` 投影，不用明文匹配密文列
6. 业务属性行、密文与投影同一本地事务一致
7. 历史数据受控迁移，未知值进入隔离清单（`JdbcHistoricalProtectedFieldMigrationAdapter`、`OrganizationAttributeLegacyValueResolver`、`sys_protected_field_migration_failure`）
8. 所有新增入口 fail-closed，不降级为明文写入

### C2 PolicyBinding 核对

- 核对 `apollo-data-protection/docs/ddl/V001_initialize_apollo_user_center.sql` 中 `organization` 的 3 个字段绑定（`contactPhone`、`beneficiaryAccountNumber`、`beneficiaryOpeningBankNumber`）。
- 核对目标库当前启用状态：计划要求「实现未完成前已部署环境不启用 ORGANIZATION PolicyBinding；如已启用，需要先禁用或移除」。

### C3 启用（在 C0/C1/C2 全部通过后）

1. 执行历史数据迁移（如有存量明文与未知值隔离）。
2. 启用 ORGANIZATION PolicyBinding。
3. 验证：写入走密文、默认读取返回掩码、精确查询命中投影、未登记值 fail-closed。

## 5. 连带工作项（本次决策产生）

| 项 | 内容 | 前置 | 状态 |
| --- | --- | --- | --- |
| D-8 退役清理 | apollo 侧保留的 scope 级 `min_acr` 下限与「可信设备跳过」契约/适配器**删除**并登记退役 | 无（审批已给） | **已完成（2026-09-23）**：运行时契约、快照、适配器与专用测试清零；可信设备管理/撤销保留 |
| 恢复码文件下载 | Passkey 计划 §17 新增要求：恢复码提供生成文件下载的选项 | 前端设计确认 | **已完成（2026-09-23）**：一次性响应结果支持客户端下载；不新增服务端端点或二次生成明文。4 个前端用例通过 |
| T-33 Jackson 核查 | 核查是否启用多态反序列化、告警路径是否可达；不可达即留档闭环 | 无 | **已完成（2026-09-23）**：结论见 spark-iam `docs/security/jackson-2-13-5-polymorphic-path-review-2026-09-23.md`；外部直达路径未成立，不覆写版本 |
| T-03 Kingbase | 待完整 Kingbase 库脚本提供后，做 `0001`–`0038` 静态可行性分析 | Kingbase 脚本 | 待执行 |

## 6. 依赖与风险

- **工作流 A** 依赖：开发测试环境可用、Nacos 配置写权限、可构造 master 测试账号；风险为绑定率不足导致生产不可开（已在 A4 设为门禁）。
- **工作流 C** 依赖：数据保护服务环境与 PolicyBinding 读权限；`idNumber` 口径未确认会阻塞 C 的收口。
- **通用**：三项均不涉及代码改动（除 D-8 清理与恢复码下载属开发项），主要风险是环境与配置权限。

## 7. 执行顺序

1. **B1**（已完成）
2. **C0** 澄清 `idNumber` 口径 → **C1/C2** 完成度与 PolicyBinding 核对
3. **A 工作流已关闭**（master 不配置 `minimum_acr_value`，见 §2 说明）；A1–A6 作为未来对特定客户端启用时的备查步骤保留
4. **C3** 动态属性启用（视 C1–C2 结果）
5. 连带工作项中 D-8、恢复码文件下载与 T-33 已完成；T-03 继续等待 Kingbase 脚本
