# spark-iam-server AI 对抗式审计（2026-11-04/05）

本目录是主目录 `053-ai-adversarial-code-audit-20261104.md`（原 pending 0010）的执行产物，按计划 §10 的目录约定落位在本仓库。

- 后端基线：`2f6a05e7a4116c2889a16a3e00dfe0ca24c04871`
- 前端基线：`2c39befc10f37d83212223dabeb29b51907d97ba`
- 审计范围：`authorization-server`、`user-web-bff`、`security-crypto`、`integrations`、`shared-kernel`；前端补充 `spark-user-web`
- 执行边界：只读源码 + 仓库现有单元/集成测试（Zulu 8、离线 Maven）；未启动应用、未连数据库、未发网络请求
- 状态：审计完成；修复方案与 Path 改造计划为设计稿，**未修改任何代码**

## 结论概览

- **1 confirmed（high）**：`/admin/**` 的 Bearer 边界接受任意 client 签发的用户令牌（仓库测试观察到 `app-a` → `/admin/probe` 200）
- **7 needs_validation**：四个裸前缀零认证 + `tenantId` 头跨租户、数据源任意 JDBC、工单 preQuery 先于 step-up、无方法级授权、step-up 21/572、内部默认 token
- **3 rejected**：BFF `return_path` 开放重定向、BFF Cookie/CSRF、社交 provider 日志泄露 secret
- **前端补充**：`roles` 恒 admin 已按产品模型撤销；保留 iconfont 第三方脚本、nginx 安全头缺失、`auto_approve` 授权请求注入、CORS、私有 npm HTTP 等
- 覆盖：15 个 coverage units；`findings.json` 与 `coverage-ledger.json` 已通过 security-audit 技能 validator

## 文件索引

| 文件 | 内容 |
|---|---|
| [REPORT.md](REPORT.md) | 人读版执行摘要、结论、验证优先级、修复 backlog |
| [FINDINGS-DETAIL.md](FINDINGS-DETAIL.md) | 每条 finding 的 trace/evidence/blocker/validation plan |
| [NEEDS-VALIDATION.md](NEEDS-VALIDATION.md) | 源码已定位、缺运行期/部署事实的条目 |
| [FRONTEND-REVIEW.md](FRONTEND-REVIEW.md) | `spark-user-web` 攻击者视角复核与跨边界攻击链 |
| [REQUEST-MODEL-BOUNDARIES.md](REQUEST-MODEL-BOUNDARIES.md) | 目标态请求模型边界（console/self-service/SDK/协议/BFF） |
| [058-security-remediation-plan-20261105.md](../../implementation-plans/058-security-remediation-plan-20261105.md)（原 pending 0011） | 全部修复项 A-01–A-25、批次、测试矩阵、待裁决；已实施 |
| [059-path-migration-plan-20261105.md](../../implementation-plans/059-path-migration-plan-20261105.md)（原 pending 0012） | A-23/A-24/A-25 的独立 path 改造实施计划；已实施 |
| [PLAN-STRUCTURE-AND-IMPACT-20261105.md](PLAN-STRUCTURE-AND-IMPACT-20261105.md) | 阶段拆分、项目影响、目录与计划编号建议 |
| [IMPLEMENTATION-TRACKER-20261105.md](IMPLEMENTATION-TRACKER-20261105.md) | **实施跟踪（U0–U9）**：分支、统一约束、单元清单与门禁；分支 `feat-security-remediation` |
| [REMEDIATION-CHECKLIST.csv](REMEDIATION-CHECKLIST.csv) | 修复项清单（便于排期/勾选） |
| [findings.json](findings.json) | 机器可读发现（confirmed/needs_validation/rejected） |
| [coverage-ledger.json](coverage-ledger.json) | 覆盖账本（15 units） |
| [endpoint-stepup-matrix.csv](endpoint-stepup-matrix.csv) | 572 个 `/admin/**` 处理方法 × step-up 覆盖矩阵 |
| [architecture.md](architecture.md) | 信任边界、过滤器链、租户上下文与数据所有权 |
| [evidence/boundary-unit-tests.txt](evidence/boundary-unit-tests.txt) | 已执行测试的命令与观察结果（路径已脱敏） |

## 审阅顺序

1. `REPORT.md` §1–§4（结论与验证优先级）
2. `REQUEST-MODEL-BOUNDARIES.md`（目标态前缀/认证/租户来源）
3. `058-security-remediation-plan-20261105.md` §0–§2（A-01/A-02/A-03）
4. `059-path-migration-plan-20261105.md`（A-23/A-24/A-25）
5. `FRONTEND-REVIEW.md`（F-02/F-03/F-06）
6. `058-security-remediation-plan-20261105.md` §8 待裁决（D1/D2/D5/D8/D9/D12/D13）

## 说明

- 本目录是**脱敏后的仓库副本**；原始 run 记录保留在仓库外的 security-audit 技能默认 run 目录，仅作审计工具链留存，不作为交付物。
- 代码改动边界：后端改动落在 `spark-iam-server`；`spark-user-web` 的前端改动必须在该仓库完成，本目录只保留审计与设计结论。
- `findings.json` 中的路径均为仓库相对路径；`needs_validation` 不带严重性，`confirmed` 只有 1 条。
- **登记范围说明**：`findings.json`/`coverage-ledger.json` 只覆盖后端 scoped run（11 条）；前端与加固项（A-16–A-22，见 `FRONTEND-REVIEW.md`）与设计项（A-23–A-25）**不在 findings.json 内**，其机器可读登记以 `REMEDIATION-CHECKLIST.csv` 为准。两者不要合并解读：前者是审计发现登记册，后者是修复排期清单。
- 审计工具内部元数据（run-metadata、agent scratch）未入库，属工具链私有，不是交付物。
