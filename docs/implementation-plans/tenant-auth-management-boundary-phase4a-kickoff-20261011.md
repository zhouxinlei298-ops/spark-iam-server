# 任务：实施 Phase 4A —— 交互超时受控自动恢复

> 本文件是可直接粘贴到新任务的启动提示词（范围限定 Phase 4A）。
> 完整阶段的实施顺序仍以 [租户认证与管理端边界改造实施计划](tenant-auth-management-boundary-plan-20261007.md) §6 为准，本任务不覆盖其它阶段。
> 工程通则（Java 规范路由、多仓库边界、JDK、凭据脱敏、文档与图表约束等）沿用顶层与各子仓库 `AGENTS.md`，此处不重复。

工作目录：`/Users/zhouxinlei/IdeaProjects/apollo-user-project`

## 先读（决策都已在文档里定稿，不要重新讨论）

1. `apollo-user-center/docs/implementation-plans/tenant-auth-management-boundary-plan-20261007.md` §5.5 / §6 Phase 4A / §7 / §11
2. `spark-iam/docs/21-interaction-lifecycle-and-recovery-capabilities.md`（能力清单 C1–C6）
3. `spark-iam/docs/adr/0004-interaction-recovery-error-contract.md`（Accepted：两段式、`recovery_token`、零容忍 TTL、分类器不可替换、审计 outbox）
4. `apollo-user-center/docs/implementation-plans/multi-frontend-landing-and-deployment-contract-plan-20261010.md` §13 与 `docs/deploy/README.md`（落点与受控异常页现状）

## 实施顺序（逐段交付证据再进下一步）

1. **spark-iam**：按 C1–C6 实现失效分类、恢复记录（`recoveryToken` 哈希 + 预算字段）、原子一次性消费、终态联动写入、TTL 配置与执行（零容忍，以 Redis 键过期为准）、观测事件与审计 outbox；Boot2 / Boot3 双线同步；补并发、TTL 组合与序列化往返测试。
2. **authorization-server**：实现 `GET /oauth/interactions/{id}/recovery` 只读提示端点（303 出口 A/B、无副作用）；授权端点消费 `recovery_token` 并标记 `recovery_attempt`；公开协议面只用标准码，不可恢复出口复用受控异常页（登记项 `error-path`，2026-10-11 起为 `/auth/error`）。
3. **user-web-bff**：`/bff/callback` 对可恢复失败的有限重试（最多一次、预算跨新 attempt 延续、原子记录）；在 BFF 侧做 `recovery-ttl ≤ state-ttl` 启动校验；超预算跳受控页面，不进入循环。
4. **apollo-user-web**：失败分支区分"可恢复 / 不可恢复"，仅可恢复时顶层导航到恢复端点；不判断 master、不自行选 Client、不直接调 `/bff/login`。
5. **验收**：按边界计划 §7 恢复相关四行与 ADR-0004 §22.5 逐条实测（并发、TTL 组合、提示接口无副作用、`recovery_token` 单次消费、策略重评估）。

## 本次任务的环境与边界

- 本地演练：`authorization-server` 用 local profile + 本机 Nacos namespace `998b79c4-8597-47ac-851b-b459f2428ad6`，只额外设置 `APOLLO_SECURITY_KEY_DIR=/Users/zhouxinlei/IdeaProjects/apollo-user-project/apollo-user-center/security`；服务当前已停，需自行启动。
- 不做：提交 / 推送 / 发布、重跑 0052、变更目标环境 Nacos / 数据库 / Redis。
- 别碰在途改动（先 `git status` 确认）：`apollo-user-center` 的 `.idea/workspace.xml`、`temp/`、`interfaces/http → application/model` 迁移文件、`user-web-bff/.../BffController.java`；`spark-iam` 的 `iam-sso/.../SsoSettings.java`。
- spark-iam 的框架行为变化需与 Apollo 同批发布，交付说明里标注；需要新决策或涉及不可逆操作时停下询问。

## 交付

代码 + 测试；回填边界计划 Phase 4A 进度与能力清单 / ADR-0004 实现状态；附执行命令、脱敏日志、浏览器截图、涉及的表与 Redis 键。
