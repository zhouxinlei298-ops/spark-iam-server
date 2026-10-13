# Flow 默认图 seed 摘要演进对照表

平台默认浏览器流程定义 `101`（`browser-default`，version 1）的种子图与 `content_hash`
随迁移脚本的演进对照。对应 SparkIAM Flow 计划 §9.21 P3.3 文档收口（总体任务清单 T-34）。

- 事实来源：`scripts/sql/spark-iam-migration/{mysql,kingbase}/0005、0021、0025、0027` 号脚本、
  `authorization-server` 的 `FlowDefaultGroupSeedTest`、`scripts/sql/spark-iam-migration/execution-manifest.json`。
- `content_hash` 由 `FlowContentHashCalculator` 按规范化图摘要计算；0036（`action` 列退役）前后
  算法不同，因此下表区分「迁移文件固化的历史值」与「当前算法值」。

## 1. 演进对照表

| 阶段（manifest step） | 图结构（101 v1） | `content_hash` | 校验与门禁 |
| --- | --- | --- | --- |
| **0005** 初始种子（step 5） | 执行行：1001 `identity-verification`（REQUIRED）→ 1002 `verification`（CONDITIONAL，任务级评估器 `verification-required-condition`）→ 1003 `consent`（CONDITIONAL，`consent-condition`）。边：每节点 SUCCESS/SKIPPED 继续下一节点（末节点 TERMINATE）、ERROR TERMINATE，均 `system_managed` | `8887918beed176577e794c007aaec6cbb8803828f298aa9507d34a56128facb6`<br>（action 退役前算法） | 脚本结构/数据预检（`MISSING_COLUMN`、`INVALID_CURRENT_PUBLISHED` 等）与严格后验（`SEED_MISSING`、`SEED_HASH_MISMATCH` 等，非空即 ROLLBACK）；manifest step 5 门禁为 step 4 结构预检清零。注意：旧 09 种子补 NULL 用的 `SHA2('spark-iam:':flow_key:':v':version)` 只是占位摘要，不是规范图摘要 |
| **0021** 存量库对齐（step 21） | 与 0005 当前文件形态同目标态：任务名 `mfa` → `verification`（1002，保留任务级条件）；`direct-grant`（102）同步对齐 | 101 收敛到同一 `8887918b…facb6` | 只面向已执行旧版 0005 的环境；新库直接由 0005 当前形态落库，无需 0021 改写 |
| **0025** 条件上组（step 25） | 1002 改为 REQUIRED 且评估器清空；新增组 2001 `secondary-verification`（SUBFLOW / CONDITIONAL / `verification-required-condition` / 成员 `verification` / sort 10）；执行边不变 | `8eca5ea2cdb22adb08b04b6453ad38e42d9ac72451ebcc1235ade2acc33f507d`<br>（历史值，固化在迁移文件中，不随 0036 回改） | 预检：组表已由 0024 创建、1002 处于「任务级条件/已迁移」两态之一；后验：1002 无任务级条件、组行对齐、hash 对齐；`FlowDefaultGroupSeedTest` 双方言断言迁移文件携带该历史 hash 与组键（`bothDialectMigrationsCarryTheSameSeedHashAndGroup`）。回滚：删组行、1002 回 CONDITIONAL、hash 回 `8887918b…` |
| **0027** 认证置首（step 27） | 新增执行行 1000 `authentication`（REQUIRED，`id=1000` 保证 `ORDER BY id ASC` 与规范化摘要顺序一致）+ 3 条边：10001 SUCCESS→`identity-verification`、10002 ERROR→TERMINATE、10003 SKIPPED→`identity-verification`。顺序：authentication → identity-verification → verification（组）→ consent | `f1f3bf9ccf67180667ecb1c466a9d336eee501557a74a7a59883c31e16064aec`<br>（历史值，固化在迁移文件中） | 预检：101 必须已处于 0025 hash、无 authentication 行；后验：1000 位置、3 条边、hash 对齐；**执行后必须失效 Flow 解析缓存**（目标 Redis 容器内的受控维护作业，版本缓存键不含摘要、TTL 30 分钟）；`FlowDefaultGroupSeedTest` 双方言断言（`bothDialectAuthSeedMigrationsCarryTheSameHashAndAuthenticationNode`）。回滚：删 1000 与 3 条边、hash 回 `8eca5ea2…` |
| **0036 后** 摘要算法演进 | 图结构不变；`content_hash` 算法不再包含 `action` 列 | 0025 图 → `5966312509f893434c3f6cef7edab67942f37744162b71f9526a8b2460de6552`；0027 图 → `8ca025fcccaf2c9ffd98ca6fbccda78417f22f061d69bdf33253bb6a5c61c4fd`<br>（当前算法值） | 库中值由 **step 39 纯 SQL 对齐（默认路径）**或 `FlowContentHashRecalculationService` 一次性重算入口（存在租户自定义定义时必须走此路径）收敛，两者都必须在新版本启动前完成；历史迁移文件中的值**不回改**，`legacyMigrationHashesDifferFromRetiredActionAlgorithmHashes` 明确锁定「历史值 ≠ 当前算法值」；`DatabaseVersionedFlowCatalog` 在 stored/calculated 不一致时输出计数日志 |

## 2. 当前生效状态

- 平台默认 101 v1 处于 0027 图（authentication 置首 + secondary-verification 组），
  库中 `content_hash` 应为当前算法值 `8ca025fc…c4fd`。
- `FlowDefaultGroupSeedTest` 用当前算法对 0025/0027 两张图分别断言
  （`defaultBrowserGroupSeedMatchesContentHash` → `59663125…`、
  `browserAuthSeedMatchesContentHash` → `8ca025fc…`），并用 `FlowTopologyValidator`
  校验「单成员条件组」的合法性（CONDITIONAL 组不要求至少两个成员）。
- 0027 图的真机结论：密码 + TOTP 后 ID Token `acr=urn:spark-iam:acr:mfa`
  （Flow 计划 §9.20），依赖宿主认证证据经 `host_authentication_method` 并入执行链。

## 3. 校验链汇总

| 层 | 载体 | 覆盖内容 |
| --- | --- | --- |
| SQL 门禁 | 各迁移脚本内预检/后验，单事务、非空即 ROLLBACK | 结构前置、旧态两可性、目标态 hash/组/边对齐 |
| 执行编排 | `execution-manifest.json` step 5/21/25/27（mysql 与 kingbase 对齐）、step 39（当前仅 MySQL） | 顺序、`executionClass=REQUIRED`、前置 gate 文案；step 39 = 摘要对齐的默认 SQL 路径 |
| SQL 对齐 | `0039-flow-content-hash-alignment-mysql.sql` | 常量表 + 元数据/结构指纹守卫；异常即中止不写入；幂等；演练库实测 5 个定义 ALIGNED，删边/插租户定义两类负例均中止 |
| Java 契约 | `FlowDefaultGroupSeedTest`（7 项） | 当前算法摘要 ×2、authentication 置首顺序、框架组校验、双方言迁移携带历史 hash/组键/节点、历史值与当前算法值必须不同 |
| 运行期可观测 | `DatabaseVersionedFlowCatalog` | stored/calculated 摘要与 execution/edge/group 计数，定位「同版本语义被改动」 |

## 4. 不变量

1. 历史迁移文件（0005/0021/0025/0027）中固化的摘要是写入当时算法的结果，**禁止为了让
   「迁移文件包含当前摘要」而回改历史脚本**；存量库的摘要收敛由 `0039`（默认，纯 SQL，仅覆盖
   平台默认定义）或一次性重算入口（存在租户自定义定义时）承担，两者都在新版本启动前完成。
2. 双数据库（mysql/kingbase）脚本必须携带相同的历史 hash、组键与节点结构，由契约测试锁定。
3. 执行行 ID 顺序即规范化摘要顺序（`ORDER BY id ASC`）：`1000 < 1001 < 1002 < 1003`，
   新增置首节点必须沿用更小的稳定 ID，不得依赖插入时间。
4. 同一 `version` 内改写定义后必须失效 Flow 解析缓存（版本缓存键不含摘要），
   否则运行中实例继续读旧定义，表现为 `flow_definition_hash_mismatch` 或语义漂移。
