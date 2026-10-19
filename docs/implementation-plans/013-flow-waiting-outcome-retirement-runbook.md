# Flow WAITING 结果契约退役执行与回滚手册

> 当前执行限制：正文旧 SQL 编号与双方言步骤仅作历史；新操作以 `scripts/sql/README.md` 和 v1 manifest 为准，不重放旧迁移。历史执行报告与当前 schema 后验分开记录，待核实项见 [E-05/E-06](../deploy/current-environment-acceptance-20261019.md)。

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

适用范围：`FlowOutcome.WAITING` 与 `FlowRouteDirective.WAIT_FOR_RESUME` 的退役。
代码提交：`spark-iam` **98f54a1**、`apollo-user-center` **545cf908e**。

## 0. 退役后的契约边界

| 概念 | 退役后的状态 |
| --- | --- |
| `FlowRouteDirective.WAIT_FOR_RESUME` | **已删除**，`FlowRouteDirective` 只剩 `NEXT` / `TERMINATE` / `PROTOCOL_FAILURE` |
| 任务 descriptor 声明 `WAITING` | 拒绝，报 `WAITING_NOT_SUPPORTED`（`ManagedFlowTopologyCompiler` 与 `FlowTopologyValidator` 两处） |
| 结果边写入 `WAITING` | 拒绝，报 `WAITING_NOT_SUPPORTED` |
| `FlowOutcome.WAITING` 常量 | **保留**，只由 `FlowTaskResult.Challenge.outcome()` 返回；不参与路由，不得出现在定义、边或图中 |
| 交互暂停与恢复 | 行为不变：`Challenge` → 冻结 `FlowSession` → `resume(flowNodeKey)`，在解析边之前就返回 `InteractionRequired` |
| 前端 | 无需匹配：服务端从不下发 WAITING 边，前端 `FlowOutcome` 词表里也没有该取值 |

## 1. 为什么发布前必须做数据预检

运行期目录装配对 `route_directive` 直接调用 `FlowRouteDirective.valueOf(...)`：

- `DatabaseVersionedFlowCatalog.routeDirective(String)`
- `FlowResolutionCache.routeDirective(String)`

因此残余数据的后果分两档：

| 残余形态 | 后果 |
| --- | --- |
| `route_directive = 'WAIT_FOR_RESUME'` | **运行期硬失败**：该 Flow 定义加载即抛 `IllegalArgumentException`，不是被摘要门禁拦成 `definitionHashMismatch`，而是直接异常，登录链路不可用 |
| `outcome = 'WAITING'` | 加载期可解析，但该边永不被路由命中；下一次保存/发布草稿会被 `WAITING_NOT_SUPPORTED` 拒绝 |

## 2. 发布前预检（只读，可重复执行）

脚本：

- MySQL：`scripts/sql/spark-iam-migration/mysql/0037-flow-edge-waiting-directive-precheck-mysql.sql`（旧脚本集已废弃）
- Kingbase：`scripts/sql/spark-iam-migration/kingbase/0037-flow-edge-waiting-directive-precheck-kingbase.sql`（旧脚本集已废弃）

执行方式（在目标库 schema 上整文件执行，并归档输出）：

```bash
# 注意：0037 预检脚本属已废弃的旧脚本集，仓库中已不存在，仅作历史记录。
mysql -u<user> -p -B <schema> \
  < scripts/sql/spark-iam-migration/mysql/0037-flow-edge-waiting-directive-precheck-mysql.sql \
  > /tmp/0037-flow-waiting-precheck.log
```

判定标准：**预检 2、预检 3 与后置校验都必须无行返回**。任一非空即停止发布，按 §3 整改后重跑。

### 2.1 本地实测（2026-09-19，MySQL `mysql_web` / `apollo_admin`，只读）

| 检查项 | 结果 |
| --- | --- |
| `sys_platform_flow_edge` 总数 | 63 |
| `tenant_flow_edge` 总数 | 0 |
| `route_directive = 'WAIT_FOR_RESUME'` | 0 |
| `outcome = 'WAITING'` | 0 |
| 现有 `route_directive` / `outcome` 分布 | `NEXT/SUCCESS` 21、`NEXT/SKIPPED` 21、`TERMINATE/ERROR` 21 |
| 整脚本执行 | 无任何 `PRECHECK_FAILED` / `POSTCHECK_FAILED` 输出 |
| 违规识别能力探针 | 事务内插入一行 `route_directive='WAIT_FOR_RESUME'` → 脚本命中 1 行；`ROLLBACK` 后回到 0 行，边数仍为 63 / 0 |

结论：本地库无需整改，可直接进入 §4 的发布顺序。

## 3. 预检非空时的整改

### 3.1 不要用裸 SQL 直接改

`content_hash` 的摘要输入包含结果边的 `outcome` 与 `route_directive` 分量（`FlowContentHashCalculator` 的
`,outcome=` 与 `,directive=`）。裸改 `route_directive` 或直接删除结果边，会让定义落入 `definitionHashMismatch`，
重启后该 Flow 不可解析——比原来的异常更难定位。

### 3.2 推荐路径：走产品路径重新保存并发布

对每条受影响的定义（平台默认与租户自定义分别处理）：

1. 打开该 Flow 的草稿；没有草稿时基于当前发布版本新建草稿；
2. 保存草稿图——服务端用新编译器重新编译结果边，不再产生 WAITING；
3. 发布；
4. 复核 `content_hash`，并确认运行日志中 `Flow definition content hash mismatch` 为 0。

### 3.3 不可再编辑的历史版本（`RETIRED`）

version-pinned resume 会按精确版本加载已退役定义，因此 `RETIRED` 行同样要清理。可选：

- 用离线摘要重算工具在停服窗口内重算（步骤见 `012-flow-edge-action-retirement-runbook.md` §1.4 / §1.6）；
- 确认没有在途 resume 会话后归档/删除该历史版本；
- 仅当确认无在途会话时，才接受该历史版本恢复失败。

### 3.4 若确实必须裸改，必须紧跟摘要重算

裸改之后必须执行
`POST /admin/platform/auth-flows/content-hashes:recalculate?apply=true`
（租户自定义按各租户上下文分别执行），并确认运行日志 mismatch 为 0，才算收敛。

## 4. 发布顺序与回滚

顺序：

1. 对目标环境执行 0037 预检并归档输出；
2. 预检为空（或已完成 §3 整改）后，发布 `spark-iam` 新版本；
3. 同批发布 `apollo-user-center` 新版本——该契约没有兼容垫片，不允许只发一侧；
4. 重新执行 0037 后置校验，确认仍无行返回。

回滚：

- 本次退役**不含任何 DDL**，回滚等于回退到仍含 WAITING 的代码版本；
- 如果期间执行过 §3 的整改（边集合或 `content_hash` 已变化），回退旧代码时必须同步恢复对应的 `content_hash` 快照，
  否则定义会被判 `definitionHashMismatch`；
- 不要回改历史 `0004` / `0005` / `0027` 及其 Kingbase 版本。

## 5. 未覆盖项

- 0037 只在本地 MySQL 上实际执行过；Kingbase 脚本按 PG 方言编写，尚未在真实 Kingbase 实例上运行。
- 预发与生产环境的预检未执行，等待环境迁移通知。
