# 待进行计划（pending）

本目录收纳**未开工、草案或设计待评审**的实施计划。目录内使用独立编号 **0001 起连续编号**；原计划编号保留在「原编号」列，便于与历史文档、提交记录对照。

## 当前清单（13 份）

| 编号 | 原编号 | 文档 | 当前状态 | 前置 / 触发条件 | 涉及仓库 |
| --- | --- | --- | --- | --- | --- |
| 0001 | 020 | [审计留存周期实施计划](0001-audit-retention-implementation-plan.md) | 设计完成、待实施 | 优先级低于真机演练与开发/测试环境部署 | spark-iam-server |
| 0002 | 023 | [审计归档与历史查询实施计划](0002-audit-archive-history-query-plan-20261006.md) | 后置待启动 | [021 OSS 闭环](../021-oss-storage-file-upload-plan-20261006.md)验收通过 | spark-iam-server |
| 0003 | 041 | [SparkIAM Server 下阶段里程碑计划](0003-next-stage-milestones-20261019.md) | 建议基线、未开工 | 无（0003–0008 总入口） | spark-iam-server / spark-user-web |
| 0004 | 042 | [M0 基线复核与公共契约实施计划](0004-stage-baseline-contract-plan-20261019.md) | 草案待细化 | 0003 启动 | spark-iam-server |
| 0005 | 043 | [M1A 应用接入与诊断实施计划](0005-application-onboarding-diagnostics-plan-20261019.md) | 草案 | 0004 M0 复核 | spark-iam-server / spark-user-web |
| 0006 | 044 | [M1B 用户登录行为分析实施计划](0006-login-behavior-analytics-plan-20261019.md) | 草案 | 0004 M0 复核 | spark-iam-server / spark-user-web |
| 0007 | 045 | [M2 身份与凭证生命周期实施计划](0007-identity-credential-lifecycle-plan-20261019.md) | 草案 | 0004 M0 复核 | spark-iam-server / spark-user-web |
| 0008 | 046 | [M3 风险观察与自适应认证实施计划](0008-risk-adaptive-authentication-plan-20261019.md) | 草案 | 0004 M0 复核 | spark-iam-server / spark-user-web |
| 0009 | 052 | [平台级密钥管理（内部消费）设计方案](0009-platform-managed-key-plan-20261101.md) | 设计定稿待评审、未实施 | 用户裁决暂缓（当前改动过大） | spark-iam-server / spark-user-web |
| 0011 | — | [安全修复总计划](0011-security-remediation-plan-20261105.md) | 设计稿待评审、未实施 | 主目录 053 审计产物；先做 P0 盘点 | spark-iam-server / spark-user-web |
| 0012 | — | [Path 改造实施计划](0012-path-migration-plan-20261105.md) | 设计稿待评审、未实施 | 0011；A-23/A-24/A-25 | spark-iam-server / spark-user-web |
| 0013 | — | [敏感操作 MFA 闭环收敛方案](0013-sensitive-operation-closure-plan-20261111.md) | 设计稿待评审、未实施 | 051 两个闭环缺口：①非密码会话（SSO/社交/Passkey，amr 无 pwd）与会话过旧在挑战链必死（ACR_UNAVAILABLE 无补验路径，开发环境删应用被拦即此）；②`sensitive-operation.enabled=false` 只豁免执行端、挑战链照拦。方案=挑战内密码再验证知识步 + 框架新鲜度锚点（spark-iam 仓最小变更）+ 总开关全链路短路（DISABLED）；新增 3 错误码 + knowledge 端点；DB 零变更 | spark-iam-server / spark-iam / spark-user-web |
| 0014 | — | [登录防滥用、CAPTCHA 与高风险 Step-up 实施方案](0014-login-abuse-captcha-risk-stepup-plan-20261110.md) | 评审稿、未实施 | 阈值命中立即锁定；风险阈值采用规则行配置；单账号锁需补充 IP / 子网 / 全局防滥用；高风险 Step-up 按 Profile 分离，Apollo/G 端排除 TOTP 并优选 SMS OTP；CAPTCHA 评估复用 data-gateway 图形验证码模式；内网 / 隔离部署默认观察不阻断 | spark-iam-server / spark-user-web |

## 规则

1. 本目录独立编号：新增从当前最大编号 +1 追加（当前 0014 → 下一份 0015），不复用主目录编号；0010 已执行并移入主目录 053，编号不再复用。
2. 文档正文保留原编号与历史上下文；与本目录文件对照时以「原编号」列和文件名中的 pending 编号 0001 起为准（0010 已移主目录 053）。
3. 开工时：移回 `docs/implementation-plans/`，按主目录规则重新分配编号（当前最大编号 +1），同步修正文档状态行、主索引与所有跨文档链接。
4. **已实施但仍有环境门禁的计划不放入本目录**：留在主目录，环境验收见 [逐环境验收台账](../../deploy/current-environment-acceptance-20261019.md)。
5. 本目录只收纳"尚未开工"的文档；已取消/废弃的计划应删除或标注作废，不在此长期占位。

## 判断口径（为什么这些没有移进来）

- **已实施/已验收**：029、030、031、048、050、051 等，留主目录。
- **本地方案已落地、剩余目标环境验收**：019、021、022、024、025、035、036、040、047、049 等，属于"在办"而非"待进行"，留主目录。
- **契约 / runbook / 决策记录**：003、005、006、012、013、037、039 等，留主目录。
