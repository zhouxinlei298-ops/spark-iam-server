# 执行代理任务书：安全修复与 Path 改造（自包含，无需其他上下文）

> 新会话用法（二选一）：
> 1. 斜杠命令：`/sec-impl`（自动执行下一个未完成单元）；`/sec-impl U3`（指定单元）
> 2. 一行话：`读 docs/security/ai-audit-20261104/AGENT-TASK.md 并按其规则执行下一个未完成单元`

## 现状（2026-11-05 起）

- 仓库：`/Users/zhouxinlei/IdeaProjects/apollo-user-project/spark/spark-iam-server`（U4 阶段切到 `../spark-user-web`）
- 分支：`feat-security-remediation`（已建；审计/计划文档已提交 `766221a`）。若当前不在该分支先切换；spark-user-web 在 U4 时新建同名分支。
- 工作区可能残留三个与本任务无关的未提交文档（`docs/deploy/README.md`、`docs/deploy/sensitive-operation-stepup-release-checklist-20261031.md`、`docs/implementation-plans/051-sensitive-operation-stepup-plan-20261031.md`）：**不要动、不要混进提交**。
- 审计与计划已定稿、盘点（U0）已完成、代码零改动。

## 执行规则

1. **选单元**：未指定单元号时，读 `IMPLEMENTATION-TRACKER-20261105.md` 的状态总览，执行依赖已满足的**最小未完成单元**（U1→U3→U4→U5→U6→U8→U9 主线；U2/U7 可并行）。一次会话只做一个单元。
2. **动手前按序读**（冲突以更近的为准）：
   1. `AGENTS.md`（仓库根）
   2. `docs/security/ai-audit-20261104/IMPLEMENTATION-TRACKER-20261105.md` —— 主入口：U0 结论、统一约束、单元清单与门禁、依赖图
   3. `docs/implementation-plans/pending/0012-path-migration-plan-20261105.md`（Path 文件级清单）
   4. `docs/implementation-plans/pending/0011-security-remediation-plan-20261105.md`（A-01–A-25）
   5. `docs/security/ai-audit-20261104/REQUEST-MODEL-BOUNDARIES.md`（目标态边界）
   6. Java 编码按 AGENTS.md 加载 java-development-guide 规范技能
3. **单元内容以 tracker 对应小节为准**（文件清单、勾选项、门禁），本文件不重复。

## 硬性约束（摘要，全文见 tracker「统一实施约束」）

- `JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home`；`mvn -o -Dmaven.repo.local=/Users/zhouxinlei/Documents/maven/repository`；仓库根执行；单模块 `-pl <module> -am`；禁 JDK 21。
- 只做当前单元；相邻问题只登记不改。
- U5 完成前禁止对 `/admin/**` 施加 resource/userType=master 判定。
- `BffResponseAssembler` 的 `/admin/personal/info` → `/me/info` 必须与 `/bff/me` 代理同批提交。
- Dubbo SDK 零改动；HTTP SDK 不检查 userType，只迁路径。
- 改路径同批更新 `ControllerRouteBaselineArchitectureTest`、`BffAdministrationPathContractTest`、AGENTS.md 路由基线。
- SDK 路径**硬切**不留旧别名（U0 结论）；自服务双前缀一个版本；A-25 allowlist 必含 attachments/file_operate/file_chunk/tenant-getByTenantId 四类。
- 每单元独立 commit（`ref(Ux): 摘要`）；新增测试含负向；模块全量不低于基线；完成后勾选 tracker 并写偏差。

## 完成汇报（会话结束前输出）

1. 改动文件清单（按模块分组）
2. 测试数字（新增用例数；模块全量 Tests run/Failures/Errors）
3. 与计划偏差及原因
4. 遗留事项（已登记进 tracker 的内容）
5. 下一个建议单元
