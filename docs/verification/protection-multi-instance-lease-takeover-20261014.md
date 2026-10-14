# 数据保护批量任务双实例租约接管验收（2026-10-14）

## 结论

在本地开发环境（MySQL + Nacos + 单机双实例）对数据保护批量治理任务的租约互斥与接管能力做了验收：

1. **互斥协作成立**：两个实例（8701 / 8702）同时轮询同一任务时，`owner_instance` 按轮次在两者之间交替，
   游标窗口单调前进且互不重复；任务完成后业务侧投影行数与输入行数一致，无重复投影。
2. **过期租约接管成立**：人为构造 owner 为已"死亡"实例、租约已过期的任务后，存活实例 A 成功接管并继续推进。
3. **故障续跑成立**：正常运行中停掉实例 B 后，实例 A 独立把任务推进到 `COMPLETED`，
   `total_count = success_count = 82`（EMAIL 41/41、PHONE 41/41），模式随后切回 `PROTECTED`（`mode_version=11`）。

> 范围声明：本记录是**本地开发环境的运行期证据**，不构成目标环境验收，也不等同于发布。

## 环境与运行参数

| 项 | 实例 A | 实例 B |
| --- | --- | --- |
| HTTP 端口 | 8701 | 8702 |
| Dubbo 端口 | 20888 | 20889 |
| 独立 `user.home` / 日志 | `-Duser.home=/tmp/spark-iam-home`，`--logging.file.path=logs/instance-a` | `-Duser.home=/tmp/spark-iam-home-b`，`--logging.file.path=logs/instance-b` |
| 进程 stdout 日志 | `/tmp/spark-iam-instance-a.log`（pid 75266，18:40:32 起） | `/tmp/spark-iam-instance-b.log`（pid 75399，18:42:04 起） |
| 实例标识（`owner_instance`） | `MacBook-Pro-2.local-1fb99d24-724e-4d82-b4b8-1065c22afe4a` | `MacBook-Pro-2.local-411f65ab-7fc5-4cb3-9993-117fae158bb5` |

两个实例均为 `--spring.profiles.active=local`（生效 profile：`mybatis`、`knife4j`、`local`），
并且刻意收紧批次参数以便观察接管：`apollo.data-protection.adapter.bulk-task.batch-size=5`、
`max-batches-per-run=1`、`lease-millis=20000`。验收结束后实例 A/B 均已停止，
并以默认批次配置重启单实例（8701）恢复常规运行。

## 验收步骤与证据

### 1. 造数

先以 `DIRECT` 模式直接写入 40 行明文测试用户（`sys_users.id`
`9100000000000000001` ~ `9100000000000000040`，`email = leaseuserNN@example.test`，含手机号），
作为一次批量加密任务的输入。

### 2. 创建治理任务

管理端创建一键加密任务 `e3c96d14-a207-4d7f-950b-09fe53ae1f28`（`created_at = 2026-10-14 18:42:43`）。

### 3. 双实例互斥协作（同一任务按轮次换手）

同一 `taskId` 在运行期由两个实例交替持有；每一轮由 `claim` 的 CAS 更新（命中
`status in (PENDING, PAUSED, RUNNING, VERIFYING)` 且 `lease_until` 为空或已过期）产生唯一所有者，
轮次结束后 `releaseLease` 把 `lease_until` 置为当前时间让出，于是两个实例按轮次轮流推进：

| 时间 | 实例 | 证据 |
| --- | --- | --- |
| 18:42:44.630 / 18:42:49.743 / 18:42:54.893 | A（`...1fb99d24...`） | `/tmp/spark-iam-instance-a.log:577,658,737` |
| 18:42:58.457 / 18:42:58.571 / 18:43:03.655 | B（`...411f65ab...`） | `/tmp/spark-iam-instance-b.log:237,312,335` |
| 18:43:00.015 / 18:43:00.108 / ... / 18:43:41.369 | A（`...1fb99d24...`） | `/tmp/spark-iam-instance-a.log:818,893,...,1589` |

日志格式：`DataProtectionBulkTaskPoller : 数据保护批量任务本轮结束：taskId=..., status=..., instance=<实例 UUID>`。

判据不是"两个实例的日志时间不重叠"（每轮让出后对方可以立即拿到，时间上本来就允许交错），
而是**游标窗口没有重叠、没有被重复处理**：B 在 18:42:58 以
`id > 9100000000000000019` 取到 5 行（20~24），A 在 18:43:00 从
`id > 9100000000000000029` 取到 30~34、接着从 `id > 9100000000000000034` 取到 35~39，
游标单调前进且窗口互不重复。最终结果 EMAIL/PHONE 各 41/41、投影 40 行无重复，
说明没有同一批数据被两个实例各写一次。

### 4. 停掉实例 B 后的接管与完成

停止实例 B 后，实例 A 继续推进该任务直至完成：任务于 `2026-10-14 18:44:15` 置为 `COMPLETED`
（`total_count=82`、`success_count=82`），字段维度 EMAIL / PHONE 各 41/41，
游标推进到 `9100000000000000040`；`sys_protected_field_value` 落库 40 行投影，无重复。

关于 41 这个数字：任务统计口径覆盖的是 master 租户下的用户行（40 行测试用户 + 1 行既有 admin 用户，
后者当次无可加密明文），字段游标最后停在最后一个测试用户 ID `9100000000000000040`，与按 ID 升序推进一致；
投影去重后与业务行一一对应。该口径为按行数反推，未逐行复核 admin 行的处理结果。

任务字段现状（复核于 2026-10-14 本次记录时）：

| field_code | owner_type | data_state | success/total | completed | cursor |
| --- | --- | --- | ---: | --- | ---: |
| EMAIL | USER | PROTECTED | 41/41 | 1 | 9100000000000000040 |
| PHONE | USER | PROTECTED | 41/41 | 1 | 9100000000000000040 |
| CONTACT_EMAIL / CONTACT_PHONE / LEGAL_PERSON_ID_NUMBER / LEGAL_PERSON_PHONE | ENTERPRISE | PROTECTED | 0/0 | 1 | 0 |
| APPLY_USER_PHONE | ENTERPRISE_AUTH | PROTECTED | 0/0 | 1 | 0 |
| OPEN_BANK_ACCOUNT | ENTERPRISE_SUBJECT | PROTECTED | 0/0 | 1 | 0 |
| EMAIL / MOBILE | SOCIAL_USER | PROTECTED | 0/0 | 1 | 0 |

### 5. 过期租约接管（伪死实例）

构造任务 `lease-dead-20261014`：`owner_instance = dead-instance`、`lock_token = dead-token`、
`lease_until` 已过期（即一个"认为自己还持有租约、但实际已失联"的实例留下的任务）。
存活实例 A 将其接管并持续推进：`/tmp/spark-iam-instance-a.log:1793,1868,1943,2018`
（18:44:26 ~ 18:44:41，`instance=MacBook-Pro-2.local-1fb99d24-...`）。
接管期间 DEBUG 日志可见 A 正在对该任务的目标用户执行真实写入，例如
`UPDATE sys_users SET email = ?, ... WHERE id = ?` 命中 `9100000000000000003/...004`，
说明接管后不是"标记一下"，而是真正恢复了数据推进。

该伪死任务与测试用户已在验收结束后清理。

### 6. 完成态与清理

- 协作任务完成后模式切回 `PROTECTED`，`mode_version` 推进到 11。
- 清理 40 行测试用户、其投影行、伪死任务及其字段行。
- 复核（本次记录时实时查询）：

| 项 | 值 |
| --- | --- |
| `apollo_admin.sys_users` 行数 | 1（仅 admin） |
| `apollo_admin.sys_protected_field_value` 行数 | 0 |
| 模式 | `ENABLED / PROTECTED / PROTECTED`，`mode_version=11` |
| `sys_protected_field_bulk_task` | 无 `active_scope_key` 非空的活动任务 |

## 本轮验收发现并修复的问题

验收过程中发现：管理端取消任务原先只做 `updateStatus`，任务状态虽然变为 `CANCELLED`，
但 `active_scope_key`（活动互斥键，取值常量 `ACTIVE`）没有释放，也没有写 `finished_at`。
该列上有唯一索引 `uk_protected_bulk_active_scope`（约定终态必须为 `NULL`），
因此被取消的任务会长期占住唯一键，之后任何治理任务创建都会被 `createIfAbsent` 拒绝
（对外表现为"当前租户已有活动保护任务"），必须手工改库才能恢复。
对比之下，正常终态路径 `terminate(...)` 与 `completeConfirmedTask(...)` 都会清空该列，
只有取消路径漏了。

修复（已提交 `bb45995 fix(protection): 取消任务时释放活动互斥键`）：

- `ProtectedFieldBulkTaskRepository` 新增 `cancel(taskId, expectedStatus, finishedAt)`。
- 实现中同时置 `CANCELLED`、清空 `owner_instance` / `lock_token` / `active_scope_key`、
  写 `finished_at`、`lease_until`，并做 `version = version + 1`。
- 新增回归测试 `ProtectedFieldBulkTaskRepositoryImplTest#cancelReleasesActiveScopeMutexAndLease`
  （含"取消后同租户可再次创建任务"的断言）。

## 自动化验证

```
mvn -o -pl data-protection-adapter -am test
# Tests run: 55, Failures: 0, Errors: 0, Skipped: 0
# BUILD SUCCESS
```

（本地 JDK 8 运行；`authorization-server` 侧既有失败 `SsoSessionEffectTest` 与
`AuthorizationInteractionControllerContextBindingTest` 与本项无关，本轮未复跑全量。）

## 未覆盖 / 待补

1. **部分批次回滚演练**：第一批成功、第二批失败时，业务列、投影与游标是否回滚到上一成功批次。
2. **`eq_idx` 端到端精确查询**：目前只核对了投影与 `eq_idx` 存在，未做"给定明文反查主体"的端到端验证。
3. **真实 HTTP / Dubbo 受控揭示链路**：管理端揭示（Reveal）在有鉴权与审计前置下的端到端链路。
4. **同一时刻 claim 竞争**：本轮验证的是"交替协作 + 过期租约接管"，
   未做两实例在同一毫秒同时执行 claim 的严格并发竞争压测。
5. **目标环境验收**：本地结论不外推到 dev/test/prod。
