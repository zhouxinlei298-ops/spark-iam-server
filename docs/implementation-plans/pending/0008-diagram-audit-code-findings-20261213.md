# 0008 · 图表审计顺带发现的代码问题登记（2026-12-13）

> 来源：`docs/diagrams/process/AUDIT-REPORT.md` 审计（52 张图表逐条核对实现）。经裁决：**本轮只登记不修**，逐项另开任务；修复时需按 AGENTS.md 完成回归验证。

## F-1 · extension_password 治理缺口（与 AGENTS.md 约束冲突）

- **现象**：`ApolloExtensionGrantConfiguration` 仅挂 `@IamFeatureEnabled("authorization-server")`，未为 `extension_password` 提供独立关闭开关；`ApplicationProvisioningPolicy#defaultClient` 对新建 SERVER 应用默认写入 `refresh_token extension_password extension_ca`。
- **冲突约束**：AGENTS.md「存量 Password Grant 只能作为隔离的、可审计、可关闭的迁移兼容能力……不得用于新客户端」。
- **证据**：`authorization-server/.../iam/authorization/infrastructure/config/ApolloExtensionGrantConfiguration.java:30-51`；`.../administration/oauth/application/service/ApplicationProvisioningPolicy.java:47-50,99-101`。
- **修复方向**：为 extension_password 增加独立开关（运行期热开关或装配期层级门控，先归类）；新建客户端默认授予清单剔除 extension_password（存量白名单显式登记）。涉及客户端供给策略回归。

## F-2 · 宿主交互退出 Advice 缺「禁止二次渲染」守卫

- **现象**：`AuthorizationInteractionExceptionAdvice.handle()` 未检查/设置 `IamProtocolFailureRenderer.REPORTED_REQUEST_ATTRIBUTE`，调用 `failureRenderer.render(...)` 前也未检查 `response.isCommitted()`（仅末端 IamResponseWriter 兜底）；响应已提交或上游已上报时会重复渲染（重复日志/事件）。
- **对照**：框架侧 `IamMvcFailureAdvice.java:70-82`、`IamProtocolFailureBoundaryFilter.java:56-67` 已实现该守卫；048 计划 §113 有此要求。
- **证据**：`authorization-server/.../bootstrap/support/advice/AuthorizationInteractionExceptionAdvice.java:67-73`；`docs/implementation-plans/048-oauth-host-failure-contract-plan-20261022.md:113`。
- **修复方向**：对齐框架 Advice 的守卫模式（先查已上报标记与 isCommitted），补失败路径测试。

## F-3 · MfaVerifyModal failed 态弹窗不可达（疑似前端 bug）

- **现象**：`useMfaAction.ts:218-224` 在业务失败分支赋 `flow.phase='failed'` 后立即 `Message.error(...)` + `finishFlow(undefined)` 关闭弹窗，导致 `MfaVerifyModal` 的 failed 状态页与「重新发起需再次验证」提示实际不可达。
- **证据**：`spark-user-web/src/composables/useMfaAction.ts:218-224,182-193`；`spark-user-web/src/components/MfaVerifyModal/index.vue:126-135`。
- **修复方向**：产品确认失败态交互预期（停留弹窗展示可重试 vs toast 后关闭）；若按原设计应停留，则移除失败分支的立即 finishFlow，补交互测试。

---
关联审计明细：`.archify/audit/audit-a.md`（051-interaction 节）、`.archify/audit/audit-e.md`（oauth-host 节）。
