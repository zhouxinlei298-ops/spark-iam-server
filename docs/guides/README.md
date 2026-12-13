# 配置与使用指南（WS9 / Step 11）

本目录是 Step 1～Step 10 已交付能力的**运维与使用入口**：每一项配置能力都必须在这里找到
前置条件、配置步骤、示例、预期结果、错误矩阵、fail-closed 行为与回滚步骤；缺少任一项的能力不得标记完成。

配置键的唯一事实来源是**代码**（`@ConfigurationProperties` 与启动校验器）。本目录与
[../implementation-plans/039-spark-iam-release-readiness-20261016.md](../implementation-plans/039-spark-iam-release-readiness-20261016.md)
中的参数表必须与代码一致；出现不一致时以代码为准并立即修文档。

## 怎么用

1. 发布前先读[发布就绪清单](../implementation-plans/039-spark-iam-release-readiness-20261016.md)：里面有全部新增/变更配置键、
   默认值、启动校验、影响评估与发布顺序。
2. 按要开启的能力读对应指南（下表）。每篇指南的“验证命令”都是本地可执行的最小证据。
3. 图示在 [../diagrams/](../diagrams/README.md)，一律提供可编辑 `.drawio` 与同名 SVG/PNG 预览。
4. 出故障时先读[错误矩阵与故障排查](error-matrix-and-troubleshooting.md)，再回到对应能力指南看回滚。

## 能力清单

| 计划项 | 指南 | 机制图 |
| --- | --- | --- |
| SP9-1 应用 profile + resource/audience | [application-profile-and-resource-catalog.md](application-profile-and-resource-catalog.md) | [application-profile-resource-audience.drawio](../diagrams/process/application-management/application-profile-audience/application-profile-resource-audience.svg) |
| SP9-2 PAR 宿主 + BFF 登录/恢复 | [par-and-bff-login-runbook.md](par-and-bff-login-runbook.md) | [par-request-uri-flow.drawio](../diagrams/process/oauth/par-request-uri/par-request-uri-flow.svg) |
| SP9-3 受信 introspection | [trusted-introspection.md](trusted-introspection.md) | [trusted-introspection-decision.drawio](../diagrams/process/oauth/trusted-introspection/trusted-introspection-decision.svg) |
| SP9-4 协议面能力与受众 | [protocol-plane-and-audience.md](protocol-plane-and-audience.md) | [protocol-plane-configuration-sources.drawio](../diagrams/process/oauth/protocol-plane-configuration/protocol-plane-configuration-sources.svg) |
| SP9-5 `oss.register: none` | [oss-register-none.md](oss-register-none.md) | [oss-register-none-startup-order.drawio](../diagrams/process/oss/oss-register-none-startup/oss-register-none-startup-order.svg) |
| SP9-6 通用故障排查与错误码矩阵 | [error-matrix-and-troubleshooting.md](error-matrix-and-troubleshooting.md) | — |
| Administration 用户分页 RBAC SDK | [administration-user-page-rbac-sdk.md](administration-user-page-rbac-sdk.md) | — |
| OAuth 失败契约使用/配置 | [oauth-failure-contract-implementation-guide.md](oauth-failure-contract-implementation-guide.md) | [oauth-host-failure-contract-flow-20261022.drawio](../diagrams/process/oauth/oauth-host-failure-contract/oauth-host-failure-contract-flow-20261022.svg) |
| Redis/数据库故障演练 | [oauth-middleware-failure-drill.md](oauth-middleware-failure-drill.md) | [oauth-host-failure-contract-flow-20261022.drawio](../diagrams/process/oauth/oauth-host-failure-contract/oauth-host-failure-contract-flow-20261022.svg) |
| 三方应用接入标准 OIDC 退出 | [third-party-oidc-logout-integration.md](third-party-oidc-logout-integration.md) | — |
| 标准 OIDC 退出本地真机演练 | [local-logout-rehearsal-20261110.md](local-logout-rehearsal-20261110.md) | — |

## WS9 交付门禁状态（2026-10-16）

| ID | 交付物 | 状态 | 说明 |
| --- | --- | --- | --- |
| SP9-1 | profile + resource/audience 机制图与配置指南 | **已完成** | 指南 + 机制图；**profile 写接口尚未实现**，见指南 §7 |
| SP9-2 | PAR + BFF 流程与 Runbook | **已完成** | Runbook + 签发/消费机制图；目标环境多实例验收未做 |
| SP9-3 | 受信 introspection 机制图与配置指南 | **已完成** | 指南 + 判定顺序图；登记动作属运维，未在 dev 执行 |
| SP9-4 | 协议面能力决策图与配置样例 | **已完成** | 指南 + 事实来源/启动校验图；SP4-3、SP4-6 待目标环境 |
| SP9-5 | `oss.register: none` 部署步骤与回滚 | **已完成（本地）** | 框架侧方案 A 已实现并本地安装；指南含顺序、配置 diff、错误矩阵与回滚；框架提交/发布与 dev Nacos 清理待授权 |
| SP9-6 | 通用故障排查与错误矩阵 | **已完成** | 汇总表含触发条件、对外表现、日志线索、处置与回滚 |

门禁第 2 条（关键配置能力必须有机制图）已满足：SP9-1～SP9-5 各有一张可编辑机制图，全部通过
`anthropic-diagram` 校验器（0 warning）并完成 PNG 目检（压字、容器标题、连线穿字、边标签压标题带四项）。
