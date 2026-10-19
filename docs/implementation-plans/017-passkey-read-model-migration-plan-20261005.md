# Passkey 管理读模型迁移方案（已确认；本地 MySQL DDL 已执行，local/dev/test 数据已清理）

> 当前执行限制：正文旧 SQL 编号与双方言步骤仅作历史；新操作以 `scripts/sql/README.md` 和 v1 manifest 为准，不重放旧迁移。历史执行报告与当前 schema 后验分开记录，待核实项见 [E-05/E-06](../deploy/current-environment-acceptance-20261019.md)。

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

日期：2026-10-05

## 结论

`sys_passkey_credential` 已有 `alg`、`last_used_at`、`backup_eligible`、`backup_state` 和
`clone_warning`，但 AAGUID、attestation format/type、transport 集合和 clone warning 发生时间缺少
准确落库字段。当前 `clone_warning` 只能表达布尔风险标记，不能回答“何时检测到克隆风险”。

已确认五个新增列和历史行保持空值；MySQL 与 Kingbase 使用同一批迁移。因 `0039` 已被
Flow 摘要对齐迁移占用，实际新增编号为 `0043`。代码读模型已实现；本地 MySQL DDL 已由
使用者于 2026-10-05 报告执行完成。按 2026-10-12 [开发/测试环境待发布清单盘点](../deploy/pending-dev-test-release-inventory-20261012.md)
的口径，dev/test 已执行到 `0045`，因此 `0043` 视为已执行（用户报告，待 schema diff / postcheck 只读后验）；
Kingbase 与生产环境的 `0043` DDL 仍未执行。

由于 Passkey 能力未上生产且明确不做历史兼容，使用者于同日报告已按清理脚本在本地、
开发、测试库删除 `sys_passkey_credential` 与 `sys_webauthn_challenge` 历史数据；
受影响用户需重新绑定 Passkey。清理状态为使用者报告，尚未由本次工作区执行数据库后验复核。

## 拟新增字段

| 字段 | 类型 | 约束 / 默认 | 口径 |
| --- | --- | --- | --- |
| `aaguid` | `CHAR(36)` / Kingbase `VARCHAR(36)` | `NULL` | 注册结果 canonical UUID；旧数据保持空并显示 unavailable |
| `attestation_type` | `VARCHAR(32)` | `NULL` | Yubico `AttestationType.name()` 精确值：`NONE` / `BASIC` / `SELF_ATTESTATION` / `ATTESTATION_CA` / `ANONYMIZATION_CA` / `UNKNOWN` |
| `attestation_format` | `VARCHAR(64)` | `NULL` | attestation statement `fmt`；NONE attestation 可为空 |
| `transports` | `VARCHAR(255)` | 非空，默认空串 | 逗号分隔的 Yubico `AuthenticatorTransport.id()`：`usb` / `nfc` / `ble` / `hybrid` / `internal`，仅作为提示/审计口径 |
| `clone_warning_at` | `DATETIME(3)` / `TIMESTAMP(3)` | `NULL` | 首次 clone warning 服务端时间；后续 warning 不覆盖首次 |

已存在字段继续保留：`alg`、`last_used_at`、`backup_eligible`、`backup_state`、`clone_warning`。
响应层应把 COSE `-7` 显示为 `ES256`、`-257` 显示为 `RS256`，不返回公钥或 credential ID。

`attestation_type` 和 `attestation_format` 进入管理端可见读模型。该口径只暴露来源分类和技术格式，
不携带 attestation statement、证书链或签名材料；历史数据保持 `null`，管理端应显示 unavailable。

## 执行顺序

1. 冻结当前读响应契约，新增字段全部可空，不回填猜测值。
2. 本地 MySQL 已按使用者报告执行 `0043`；仍需导出 schema diff 并确认 postcheck 为空。
3. 生成 `0043-passkey-credential-read-model-mysql.sql` 与 Kingbase 对应脚本；DDL 使用 `IF NOT EXISTS` /
   幂等目录检查，默认值只补齐新插入约束，不做历史数据伪造。
4. 登记 migration manifest、前置校验、后置 schema 检查和回滚/停机窗口。
5. 应用 entity、领域模型、管理读模型和 controller mapping；保留原始 credential ID、public key、
   attestation object、clientDataJSON 禁止进入响应。
6. 服务启动后只读校验新列不报错；不回填 AAGUID/attestation，历史数据清理后由用户重新绑定。
7. 在 dev/test 环境分别执行迁移前后检查；本地执行不证明生产或 Kingbase 生产库已迁移。

## 当前执行状态

| 环境 | `0043` DDL | 历史 Passkey 数据清理 | 证据口径 |
| --- | --- | --- | --- |
| 本地 MySQL | 已执行（使用者报告） | 已清理（使用者报告） | 需补 schema diff、DDL postcheck 和清理后计数结果 |
| dev MySQL | 已按“dev/test 执行到 `0045`”口径视为执行（用户报告） | 已清理（使用者报告） | 需补 schema diff、DDL postcheck 和清理后计数结果 |
| test MySQL | 已按“dev/test 执行到 `0045`”口径视为执行（用户报告） | 已清理（使用者报告） | 需补 schema diff、DDL postcheck 和清理后计数结果 |
| 本地 / dev / test Kingbase | 未报告 | 未报告 | 无执行报告 |
| 生产 MySQL / Kingbase | 未执行 | 未执行 | 无执行报告 |

## 明确不做

- 不实现替换旧凭据能力。
- 不把 transport 从提示/审计口径升级为阻断。
- 不用固定字符串猜测旧凭据的 attestation format 或 transport。
- 不返回 credential ID、public key、attestation object、clientDataJSON。

## 决议

1. 接受以上五个新增列；历史行保持空值，不做猜测性回填。
2. MySQL 与 Kingbase 使用同一批 `0043`；`0039` 已被既有迁移占用，不改写历史。
3. `attestation_format` / `attestation_type` 管理端可见，保留 Yubico / attestation object 的精确原值。
4. Passkey 能力未上生产，不做历史兼容；遇到旧数据时清理 `sys_passkey_credential` /
   `sys_webauthn_challenge` 并由用户重新绑定。
