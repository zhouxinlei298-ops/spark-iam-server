# 0009 实施任务书：图表审计代码问题修复（F-1 / F-2 / F-3)

> 配套登记：[0008-diagram-audit-code-findings-20261213.md](0008-diagram-audit-code-findings-20261213.md)（来源：`docs/diagrams/process/AUDIT-REPORT.md` 52 图逐条核对实现）。
>
> 三项**相互独立、可按章单独执行**；F-1 / F-2 落 `spark-iam-server`（本仓），F-3 落 `spark-user-web`（独立 Git 仓，单独提交）。
> 执行 Java 任务先加载 `java-development-guide` 规范（顶层软链 `../../java-development-guide/`），再结合本仓 AGENTS.md 落地；验证基线：`mvn -pl authorization-server -am clean package`，密钥依赖 E2E 注入 `APOLLO_SECURITY_KEY_DIR=$PWD/security`。
> 提交信息沿用仓库惯例（`fix(oauth): …` / `fix(mfa): …`），每项独立提交并在正文引用登记编号。

## 一、F-1 · extension_password 治理（spark-iam-server）

### 现状（0008 登记）

- `ApolloExtensionGrantConfiguration` 仅挂全局 `@IamFeatureEnabled("authorization-server")`（:30-31），`extensionPasswordLoginGrantFlow` Bean（:43-51）无独立关闭开关；同文件 social 先例（:76）有 `enabledProperty` 二级门控可参照。
- `ApplicationProvisioningPolicy.SERVER_GRANT_TYPES`（:47-50）默认授予含 `extension_password`，`defaultClient`（:99-101）对新建 SERVER 应用写入。与 AGENTS.md「存量 Password Grant 只能作为隔离的、可审计、可关闭的迁移兼容能力……不得用于新客户端」冲突。

### 任务

- **T1.1 开关归类与落地**：按 AGENTS.md「开关治理」四类判据归类并写明理由。默认方案：**装配期层级门控**——`@IamFeatureEnabled(value = "authorization-server", enabledProperty = "extension-password.enabled")` 精确挂 `extensionPasswordLoginGrantFlow` Bean（参照 social 先例；核对框架 `IamFeatureEnabledRule`：特性层 missing=禁用，三环境 YAML 显式登记现网值，存量使用方=true、止血切 false）。若实施时判定需要「不重启紧急止血」，改走运行期热开关端口范式（`SensitiveOperationSwitchPort` 先例）并在 ADR 说明取舍。
- **T1.2 新建客户端默认授予剔除**：`SERVER_GRANT_TYPES` 移除 `EXTENSION_PASSWORD`（保留 refresh_token + extension_ca）；`defaultGrantTypes` 经引用自动联动。单测锁定：新建 SERVER 应用 grantTypes 不含 extension_password；PUBLIC 分支不变；路径锁定测试不受影响。
- **T1.3 存量盘点与白名单（不自动清理）**：SQL 盘点存量 grant_types 含 extension_password 的客户端清单，登记「存量 Password Grant 白名单」（口径：AGENTS.md 要求白名单 + 最小 Scope + 限流 + 退出计划），产出退出计划章节（可并入 018 计划）；清单交用户裁决保留/清理，**不得擅自修改存量数据**。
- **T1.4 文档与回归**：核对 018 计划、0002 迁移口径、knowledge-base 相关描述与新行为一致；回归客户端供给策略用例与 grant 校验失败路径（未登记客户端用 extension_password 应拒绝），`mvn -pl authorization-server -am clean package`。

## 二、F-2 · 宿主交互退出 Advice 二次渲染守卫（spark-iam-server）

### 现状（0008 登记）

- `AuthorizationInteractionExceptionAdvice.handle()`（:67-73）未检查已上报标记与 `response.isCommitted()`，响应已提交或上游已上报时重复渲染（重复日志/事件）；框架侧 `IamMvcFailureAdvice`（:70-82）与 `IamProtocolFailureBoundaryFilter`（:56-67）已实现该守卫；048 计划 §113 有此要求。

### 任务

- **T2.1 守卫对齐**：`handle()` 前置检查请求属性已上报标记（常量以 SparkIAM 权威定义为准，先检索 `IamProtocolFailureRenderer.REPORTED_REQUEST_ATTRIBUTE`，不复制字面量）与 `response.isCommitted()`，任一命中直接返回；末端 `IamResponseWriter` 兜底保留。
- **T2.2 失败路径测试**：首次失败正常渲染；已上报再入不重复渲染；响应已提交不再写出。
- **T2.3 回归**：按 048 计划 §113 回归失败契约（错误响应结构不变、重复日志/事件消除），`mvn -pl authorization-server -am clean package`。

## 三、F-3 · MfaVerifyModal failed 态可达性（spark-user-web，产品确认先行）

### 现状（0008 登记）

- `useMfaAction.ts` 失败分支（:218-224）赋 `flow.phase='failed'` 后立即 `Message.error` + `finishFlow(undefined)` 关闭弹窗，`MfaVerifyModal` 的 failed 状态页与「重新发起需再次验证」提示不可达；:221 注释表明「必须终结流程否则调用方 await 永久挂起」是当前有意取舍。

### 任务

- **T3.0 产品裁决（阻塞项，先做）**：确认失败态交互预期——A=停留弹窗展示 failed 态并可重新发起；B=toast 后关闭（维持现状、清理死代码）。**✅ 已裁决（2026-12-13）：方案 A**。
- **T3.1-A 方案 A（停留可重试）✅ 已实施（2026-12-13，spark-user-web `2c8fe00`）**：失败分支保留弹窗（visible=true、loading=false、phase='failed'）但立即以失败语义释放调用方 promise，避免 await 挂起；将 `finishFlow` 的「关闭弹窗」与「释放 promise」拆分（`releaseFlow`/`finishFlow`）；「重新发起」复用 `openChallenge`（新增 `handleFailedRetry`，Modal failed 主按钮改「重新发起」派发 failedRetry，13 个使用点补绑）；取消/手动关闭路径维持 `finishFlow` 释放 promise；补 failed 态可达性与重试交互测试（spec 新增 4 例，9 例全绿；vue-tsc/vite build 通过）。
- **T3.1-B 方案 B（toast 后关闭）**：删除 `MfaVerifyModal` failed 态死代码与不可达提示，保留 useMfaAction 失败分支注释说明理由，同步 051 前端交互描述。
- **回归**：按 package.json 命令做 typecheck/build；051 敏感操作弹窗手工演练一轮（成功、业务失败、取消、重试）。

## 四、提交与验收

- F-1 / F-2 本仓独立提交（`fix(oauth): …`，正文引用 0008）；F-3 在 spark-user-web 提交（`fix(mfa): …`）。
- 验收引用：本任务书各项「任务」清单 + 0008 登记的修复方向；F-2 另见 048 §113；F-3 以 T3.0 裁决结论为准。
- 全部完成后回写 0008 各 finding 状态与 pending/README.md 清单。