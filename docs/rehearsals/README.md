# 功能演练

本目录用于管理多轮功能演练的完整生命周期，包括演练计划、真机执行记录、问题登记、修复回归和证据索引。演练可以跨仓库覆盖前端、后端、BFF 与数据库，但计划与报告统一在本目录登记，避免散落在 `guides/`、`verification/` 或 `deploy/` 中。

## 目录定位

| 路径 | 用途 |
| --- | --- |
| `001-*-plan-*.md` | 单轮演练的可执行计划 |
| `001-*-report-*.md` | 单轮演练的执行结果、问题与回归结论 |
| `templates/` | 演练计划和报告模板 |
| `evidence/` | 按编号保存可入库的非敏感证据摘要 |

涉及后端接口的演练，计划中必须包含接口健壮性检查项；发现性能或链路问题时，应按“当前链路 → 问题风险 → 优化建议 → 收益 → 影响范围 → 是否本轮实施 → 后续动作”登记。大范围重构和索引迁移默认登记为后续专项，不混入当前演练执行范围。

## 编号与命名

演练编号使用三位递增编号，同一轮演练的计划、报告和证据目录使用相同编号。

```text
<编号>-<功能标识>-plan-<yyyyMMdd>.md
<编号>-<功能标识>-report-<yyyyMMdd>.md
evidence/<编号>-<功能标识>/
```

示例：

```text
001-daily-management-extended-attributes-plan-20261122.md
001-daily-management-extended-attributes-report-20261122.md
evidence/001-daily-management-extended-attributes/
```

新增演练时先分配下一个编号；计划废弃时应保留编号并标记 `Cancelled`，不应删除后复用编号。

## 环境边界

| 环境 | 定位 | 文档要求 |
| --- | --- | --- |
| `local` | 本机演练、联调与修复验证 | 可以执行本地数据写入；必须说明服务、端口、数据库和清理策略 |
| `dev` | 开发环境验证 | 只描述验证边界，不把 local 结果记为 dev 验收 |
| target / production | 目标环境或生产验收 | 单独创建发布与验收材料，不由本目录自动替代 |

任何 local 通过结果都只能标记为 local 演练通过，不能标记为开发环境、发布或生产验收通过。

## 秘密与证据规则

1. 计划和报告中不得写入密码、token、Cookie、session id、CSRF token、数据库凭据或完整连接串。
2. 测试账号只写账号名或用途，密码写为“由执行人本地提供”。
3. 截图、HAR、完整日志默认不入库；确需入库前必须脱敏并确认体积合理。
4. `evidence/` 只保存非敏感摘要，例如脱敏后的接口结果、SQL 查询摘要、命令输出和修复前后对照。
5. 发现敏感数据泄露时立即删除证据、更换相关测试凭据，并在报告中登记处理结果。

## 演练状态

| 状态 | 含义 |
| --- | --- |
| `Planned` | 已有可执行计划，尚未开始 |
| `In Progress` | 已开始执行，可能有未完成项 |
| `Blocked` | 缺少环境、权限、数据或遇到不可继续的阻塞 |
| `Passed` | 本轮范围内全部通过；仍需区分 local / dev / target 边界 |
| `Passed With Issues` | 主流程通过，但存在已登记的遗留问题 |
| `Failed` | 关键验收未通过 |
| `Cancelled` | 演练取消，保留计划与原因 |

## 演练索引

| 编号 | 功能 | 覆盖范围 | 环境 | 状态 | 计划 | 报告 |
| --- | --- | --- | --- | --- | --- | --- |
| 001 | 日常管理 + 扩展属性模板 | `spark-user-web`、`spark-iam-server`、local 数据库 | local | Passed With Issues | [计划](001-daily-management-extended-attributes-plan-20261122.md) | [报告](001-daily-management-extended-attributes-report-20261122.md) |
| 002 | 租户管理 + 应用管理 + 字典管理 | `spark-user-web`、`spark-iam-server`、`sparkzxl-component-library`（源码联调）、local 数据库 | local + dev | Passed With Issues（dev 附录：F-4/F-6/L-20 三项 P1 已 dev 真机 PASS，见报告 §16） | [计划](002-tenant-application-admin-plan-20261129.md) | [报告](002-tenant-application-admin-report-20261129.md) |
| 003 | 租户配置其余菜单 + L-1 历史 template_id 迁移评估（只读盘点+脚本草稿，不执行） | `spark-user-web`、`spark-iam-server`、local 数据库 | local | Planned（预检完成，执行待新任务） | [计划](003-tenant-settings-menus-plan-20261122.md) | — |

## 通用完成标准

1. 计划中的每个菜单或功能均有明确结果。
2. 浏览器真机操作、接口响应、数据库状态三者一致。
3. 失败路径有明确提示，不出现未处理异常或静默失败。
4. 修复项已完成回归，或明确登记为遗留债务。
5. local 演练数据可识别、可清理。
6. 报告明确区分代码修复、配置变更、数据变更和未验证能力。
