# 任务：Phase 4 收口 + 前端边界断言 + 计划文档回填

> 本文件是可直接粘贴到新任务的启动提示词。范围衔接已完成的 Phase 4A，**不含**提交 / 发布与目标环境验收。
> 上一阶段：[Phase 4A 启动提示词](tenant-auth-management-boundary-phase4a-kickoff-20261011.md)、[边界计划](tenant-auth-management-boundary-plan-20261007.md) §6 Phase 4A。
> 工程通则（Java 规范路由、多仓库边界、JDK、凭据脱敏、文档与图表约束）沿用顶层与各子仓库 `AGENTS.md`，此处不重复。

工作目录：`/Users/zhouxinlei/IdeaProjects/apollo-user-project`

## 已完成基线（不要重做）

- **Phase 4A（交互超时受控自动恢复）已实现并本地演练通过**：spark-iam C1–C6（分类、恢复记录、原子一次性消费、终态联动、TTL、观测与审计 outbox）、authorization-server 恢复端点与 `recovery_token` 消费、BFF 有限重试与 TTL 启动校验、前端恢复导航。证据：`spark-iam/docs/21-interaction-lifecycle-and-recovery-capabilities.md` §21.8、`spark-iam/docs/adr/0004-interaction-recovery-error-contract.md` §22.6、边界计划 §6 Phase 4A 表。2026-10-15 回填：代码已落盘；**未发布 / 未做目标环境验收。**
- 两张图已按当前契约重绘并导出 SVG / PNG：`tenant-auth-management-boundary-20261007.drawio`、`tenant-auth-interaction-recovery-sequence-20261007.drawio`（画布 1900 宽，内容均在边界框内）。

## 本次范围（按顺序交付，逐段给证据再进下一步）

### 1. Phase 4 收口：放开 `prompt=consent`

- 现状：`user-web-bff/src/main/java/org/apollo/oauth/bff/interfaces/controller/BffController.java` 与 `.../application/service/BffAuthenticationApplicationService.java` 只放行 `prompt=login`，其余取值直接 400，导致 Consent 与「拒绝授权」场景缺少受控触发手段。
- 目标：白名单收敛为 `{login, consent}`，其余取值继续 fail-closed（400）；`prompt=consent` 复用与 `prompt=login` 同一条受控登录事务链路，不新增旁路、不改 BFF 契约。
- 测试：放行 `consent`、拒绝其它取值、回归 `login` 与空值；与既有 `/bff` 契约测试同名风格。
- **授权说明**：`BffController.java` 此前列为「在途改动，别碰」，本次用户已明确允许修改，但只改白名单相关逻辑，不做无关格式化、重排或注释改写。

### 2. §11.4-3 边界断言可执行化

- 新增 `spark-user-web/scripts/check-oauth-boundary.mjs`，与既有 `check:*` 脚本风格一致：
  - 静态断言：租户认证页与认证请求层（`src/views/oauth/**`、`src/utils/oauth-interaction.ts`、租户认证路由模块）不得 `import` `@/api/bff*`、不得引用管理端 Store / `bff-session` 工具；
  - 网络断言：认证页发起的请求不出现 `/api/bff/**`。
- 接入 `package.json` 的 `lint:check` 链。
- 补齐页面请求来源测试：登录、Consent、附加验证、MFA enrollment、注册、找回密码页面不得引用 BFF 会话工具（已有 `src/utils/oauth-interaction.spec.ts`、`src/utils/management-api.spec.ts`、`src/router/guards/index.spec.ts`，按需扩展）。

### 3. 计划文档回填（`tenant-auth-management-boundary-plan-20261007.md`）

- Phase 4A 表：启动期校验由「`recovery-ttl ≤ state-ttl`」改为实际实现的三条关系——`recovery ≤ state`、`state > interaction`、`interaction + recovery ≤ state`（实现见 `BffRecoveryTtlContractValidator`）。
- 演练段落：补上采纳取值 `interaction-ttl: 2m` / `interaction-recovery-ttl: 3m` / `bff.state-ttl: 10m`（本地草稿 `apollo-user-center/temp/apollo-user-iam.yaml`），并说明演练用的 `45s` 只是缩短等待的临时覆盖。
- §5.5.3：`temporarily_unavailable` 的取舍已由 ADR-0004 定稿为公开标准码，收敛该段「是否适用需核定」的旧口径。
- §5.1 请求矩阵补 `/auth/error`、`/auth/logout-confirm`（公共、匿名、非管理端，不得引用 BFF 会话工具与管理端 Store）；§5.2 页面拆分表同步。
- §6 Phase 0–4 补逐阶段进度标注：Phase 0/1/2 已就位（见 §11.1）、Phase 3 注册/找回密码事务已实现并有测试（`PublicRegistrationApplicationService` 等）、Phase 4 的 `prompt=consent` 本次完成，MFA / Consent / SSO 回归仍留到 Phase 5。
- §11.4 重排为「已完成的前置条件 / 仍待补齐」，避免把已实现项继续列为缺口。

### 4. Phase 5 本地演练准备（不含目标环境发布）

- 准备 ≥2 租户 × ≥2 应用（应用可共享）测试数据，覆盖注册、找回密码、密码登录、Passkey / MFA、第三方登录、Consent、拒绝授权、交互过期与 SSO。
- 分层留证：静态、单测、真实浏览器、真实数据库 / Redis、部署代理证据分别记录。
- 若受阻于测试数据或需要目标环境，停在原地报告，不要自行变更目标环境。

## 不做

- 提交 / 推送 / 发布；目标环境 Nacos / 数据库 / Redis 变更；重跑 0052。
- 不单独发布 spark-iam 的框架行为变化（需与 Apollo 同批发布，发布节点另行确认）。

## 别碰的在途改动

- `apollo-user-center/.idea/workspace.xml`、`temp/`（仅 `temp/apollo-user-iam.yaml` 可改）、`interfaces/http → application/model` 迁移文件。
- `spark-iam/iam-sso/.../SsoSettings.java`。
- `user-web-bff/.../BffController.java`：仅按上面第 1 项改动。

## 环境与命令

- JDK：`apollo-user-center` 与 `spark-iam` Boot2 线用 JDK 8；`spark-iam` Boot3 线用 JDK 21。
- 本地服务：`authorization-server` 用 `local` profile + 本机 Nacos namespace `998b79c4-8597-47ac-851b-b459f2428ad6`，额外设置 `APOLLO_SECURITY_KEY_DIR=/Users/zhouxinlei/IdeaProjects/apollo-user-project/apollo-user-center/security`；前端 `pnpm dev`（Vite 3000，`/api` 代理到 8701）。
- `user-web-bff` 是 `authorization-server` 的模块依赖（`authorization-server/pom.xml` 引 `user-web-bff`），`/bff/**` 与 `/oauth/**` 同进程同端口（8701）——改 `BffController` / `BffAuthenticationApplicationService` 后必须重启 8701 才能验证。
- 验证命令：`mvn -pl user-web-bff -am test`、`mvn -pl authorization-server -am test`（选择性反应堆加 `-Dsurefire.failIfNoSpecifiedTests=false`）、`pnpm type-check`、`pnpm build`、`pnpm lint:check`。
- 图表：改动图需重新导出（draw.io CLI `-x -f svg` / `-x -f png -b 20`），并核对内容不越出边界框。

## 交付

- 代码 + 测试；上列文档回填；执行命令、脱敏日志、浏览器截图、涉及的表与 Redis 键。
- Java 改动遵循 `java-development-guide`；图表改动用 `anthropic-diagram`（输出可编辑 `.drawio`）。
