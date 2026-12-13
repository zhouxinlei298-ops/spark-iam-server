# ADR-0009：收敛 IAM 运行时持久化与平台 Flow 表名

## 状态

已接受。表名收敛脚本已在存量库执行并从当前 SQL 基线移除；旧授权服务器事件表和读取兼容代码一并退役。

## 背景

`authorization-server` 的 `org.apollo.oauth` 已经采用粗粒度模块化单体：`iam` 承载授权协议与身份运行时，`administration` 承载管理面，`bootstrap` 只做进程装配。这个一级粒度符合 ADR-0004 与 ADR-0007，不应再按每个技术关注点拆 Maven 模块。

当前问题不在一级模块过细，而在持久化命名和部分代码归属泄漏了边界：

- IAM 统一事件表叫 `sys_iam_observability_event`，把“可观测性”这个质量属性混入表名，弱化了它是 IAM 运行时统一事件事实的定位。
- 安全审计表缺少 `iam` 边界，容易被误认为全局安全模块所有。
- `sys_flow_event_outbox` 与 `sys_flow_resolution_audit` 缺少 `platform` 边界，容易被误认为 IAM Flow 运行时所有；实际写入者是平台/租户 Flow 管理发布与本地解析缓存失效。
- `sys_auth_server_event` 是本轮改造前期的专用事件模型，与统一 IAM 事件职责重叠；当前授权服务器事件已经写入 `sys_iam_event` 的 `AUTHORIZATION_SERVER` 维度，旧表没有运行时写入方。
- 生成器菜单显示 `iam.observability`，实际生成路径曾是 `administration/observability`，会继续放大代码归属漂移。

## 决策

1. **保持三个代码边界，不再细分顶层包**：
   - `org.apollo.oauth.iam`：OAuth/OIDC 协议、认证交互、扩展认证、联邦、上下文、审计与统一事件的运行时。
   - `org.apollo.oauth.administration`：面向 `/admin/**` 的管理业务与配置面。
   - `org.apollo.oauth.bootstrap`：仅进程装配，不拥有业务表。

2. **IAM 内部技术目录是内部组件，不是新的限界上下文或 Maven 模块**。`protocol`、`interaction`、`authentication`、`federation`、`context`、`audit`、`observability` 保持在 `iam` 内，由包内分层与调用方向约束，不再向外推导更多顶层领域。

3. **表名以数据所有权为第一前缀，以聚合为第二前缀**：

   | 旧表名 | 新表名 | 归属与理由 |
   | --- | --- | --- |
   | `sys_iam_observability_event` | `sys_iam_event` | IAM 运行时统一事件事实，覆盖授权服务器、Flow 与 IAM Runtime 维度。 |
   | `sys_iam_observability_retention_lease` | `sys_iam_event_retention_lease` | 统一事件保留任务的数据库租约。 |
   | `sys_iam_audit_outbox` | `sys_iam_audit_outbox` | 与 IAM 安全决策同事务写入的可靠 Outbox。 |
   | `sys_security_audit_record` | `sys_iam_audit_record` | IAM 安全审计的最终事实表。 |
   | `sys_flow_event_outbox` | `sys_platform_flow_event_outbox` | 平台/租户 Flow 配置发布事件，消费者是本地解析缓存。 |
   | `sys_flow_resolution_audit` | `sys_platform_flow_resolution_audit` | Flow 解析与降级审计，属于平台 Flow 能力。 |
   | `sys_auth_server_event` | 直接 `DROP TABLE` | 早期专用事件模型；授权服务器事件事实由 `sys_iam_event` 唯一承载，不保留兼容表。 |

4. **两张 `sys_platform_flow_*` 表不迁入 IAM**。原因是它们的聚合根是平台与租户 Flow 定义、发布和绑定，写入发生在管理面；只有 Flow 运行时观测事件才写入 IAM 的 `sys_iam_event`。

5. **`sys_auth_server_event` 直接退役**。删除旧表、旧 Mapper/Repository/Service/Controller、旧保留任务与 `oauth-server.event-audit` 配置；IAM 授权协议事件唯一事实表是 `sys_iam_event`，管理查询只使用统一事件接口。

6. **`sys_iam_sign_key` 归属 `iam.protocol`**。它是授权服务器签名密钥生命周期聚合的持久化元数据，直接服务 Token 签名与 JWKS；表中只允许保存 kid、算法、状态、外部私钥文件位置、内容摘要和版本。私钥材料、KMS/Vault 凭据和 JWK 私有参数禁止入库，状态转换必须与 `sys_iam_audit_outbox` 同事务。

## 非功能约束

- **审计可靠性**：`sys_iam_audit_outbox` 必须与安全决策同事务提交，`event_id` 保持端到端幂等键。
- **脱敏**：统一事件与审计 JSON 只保存 allow-list 字段，禁止保存密码、secret、token、授权码、断言、Cookie 或会话标识。
- **密钥安全**：`sys_iam_sign_key` 是元数据表，不是密钥库；私钥文件路径必须为受限绝对路径，读取前校验内容 SHA-256。
- **保留策略**：事件清理必须通过 `sys_iam_event_retention_lease` 抢占，批次删除按 `(occurred_at, id)` 有界执行。
- **兼容性**：MySQL 与 KingbaseES 使用相同表名映射，应用代码与 DDL 在同一发布内切换。
- **可运维性**：迁移脚本只执行表元数据重命名，不搬移业务数据；执行前确认目标表名不存在。

## 迁移与发布记录

1. 存量库已完成本 ADR 的表名重命名，并删除 `sys_auth_server_event`。
2. 对应的一次性迁移脚本已从当前 SQL 基线移除；如需审计历史 DDL，以版本控制历史为准。
3. 全新安装直接使用更新后的 06、09、10、12 号 DDL。

## 后果

### 正面

- 顶层领域保持粗粒度，代码位置和表名都能表达所有权。
- IAM 审计、观测与协议运行时事实拥有统一 `sys_iam_*` 命名。
- 平台 Flow 的配置发布与解析审计不再伪装成 IAM 聚合。
- 旧授权事件模型、旧接口与旧配置被完整移除，事件模型只有一条事实路径。

### 负面与权衡

- 存量环境需要一次停机元数据重命名和同版本应用发布。
- 迁移脚本不重命名既有索引，短期数据库索引名与全新安装 DDL 可能不同；这不影响应用语义，可在维护窗口补齐。
- 旧 `/admin/platform/auth-server-event` 查询能力被移除；需要历史授权事件时改用 `/admin/observability/iam-observability-event` 查询 `AUTHORIZATION_SERVER` 维度。
- 存量库旧专用事件数据已随退役脚本删除，不再通过原表查询；回滚依赖迁移执行前的数据库备份。

## 备选方案

- **把两张 Flow 表也改成 `sys_iam_flow_*`**：拒绝。会把管理面 Flow 配置聚合误归为 IAM 运行时，导致 `administration.platform` 依赖 IAM 持久化。
- **保留 `observability` 表名**：拒绝。该词描述质量属性而非业务事实，且与事件、审计、追踪的长期演进不匹配。
- **本次直接删除旧授权事件表**：接受。该表是本轮改造计划中的过渡产物，当前没有运行时写入方；统一事件表已经承接授权服务器维度，继续保留会制造第二套事实和查询口径。

## 关联

- [ADR-0004：采用粗粒度一级业务模块](0004-coarse-business-modules.md)
- [ADR-0007：统一 Authorization Server 模块](0007-unified-authorization-server-module.md)
- 边界图：[`docs/implementation-plans/diagrams/iam-persistence-boundaries.drawio`](../../../diagrams/process/platform/iam-persistence-boundaries/iam-persistence-boundaries.svg)
