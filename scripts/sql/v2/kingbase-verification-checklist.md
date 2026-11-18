# KingbaseES 增量验收清单（v2 增量能力）

本文档为「金仓增量能力须按目标库独立验收」（见 [v2/README.md](README.md)）提供可执行验收物料，
沉淀自 Nacos / Seata 信创适配实战的探测与冒烟流程（参考
`work-localization/middleware-localization-adaptation/信创数据库适配清单.md` 第六、七节）。

**定位边界**：

- 本清单是验收物料，不宣称任何兼容性结论；只有真机执行通过并登记台账后才算数。
- 不改变既有方言维护政策：`v1/` 保持 MySQL 单方言冻结（金仓全量基线一次性重建，见
  `scripts/apollo_iam_prod_kingbase.sql`，2026-10-29 真机验证）；`v2/` 保持 MySQL / PostgreSQL
  双目录同步维护，不新增 `v2/kingbase` 平行目录。
- 金仓部署运行时语义由框架层两条链路承载，并已由契约测试锁定（防基线升级漂移）：
  - `DatabaseProductName → databaseId`：`KingbaseES → pg`（sparkzxl `MybatisDatabaseIdConfig`）；
  - `JDBC URL → 分页 DbType`：`jdbc:kingbase8:// → DbType.KINGBASE_ES → PostgreDialect（LIMIT OFFSET）`。
  - 锁定测试：[FrameworkDialectMappingContractTest](../../authorization-server/src/test/java/com/github/sparkzxl/oauth/architecture/FrameworkDialectMappingContractTest.java)。

## 第 0 步：实例前置判定

| 检查项 | 命令/方法 | 判定 |
| --- | --- | --- |
| 实例版本 | `SELECT version();` | 记录 V8R6 子版本 |
| 兼容模式 | `show database_mode;` | **PG 模式最优；MySQL 模式可用**（金仓双语法超集，`string_agg`/`to_char`/`LIMIT OFFSET` 在两模式实测均原生支持）；**Oracle 模式不可用**（标识符折叠大写导致列不存在，见信创清单踩坑 #6） |
| 连接账号权限 | 试连目标库 | 具备 DDL 与 DML 权限；生产实例须获得操作授权 |

注意：`database_mode` 是实例级属性（initdb 时确定，不可在线切换），验收结论只对同一实例有效。

## 第 1 步：SQL 兼容探测（只读，不动数据）

在目标实例上逐条执行并记录结果，任一失败即停在剩余门槛：

1. `SELECT CURRENT_TIMESTAMP(3);` —— 时间精度函数（应用侧时间列已由显式参数写入，此项仅确认实例行为）；
2. `EXPLAIN SELECT 1 OFFSET 20 LIMIT 10;` —— 分页语法（与 PostgreDialect 输出形态一致）；
3. `SELECT CAST(now() AS DATE) = CAST(now() AS DATE);` —— 日期 CAST 比较写法（增量脚本与应用 SQL 的日期比较形态）；
4. `COMMENT ON TABLE pg_catalog.pg_tables IS '探测';` 后回滚为空串 —— 中文注释语法（v2 脚本强制注释核对依赖）；
5. `SELECT count(*) FROM pg_tables WHERE tablename LIKE 'sys_%';` —— 建表状态基线（执行前留档）；
6. `SELECT 1 WHERE false UNION ALL SELECT 2 WHERE false;` —— 空集 UNION 形态（部分增量脚本的条件 DML 依赖）。

## 第 2 步：v2 增量脚本验收

按 [v2/execution-manifest.json](execution-manifest.json) 门禁执行，逐条登记：

1. 只执行 `REQUIRED` 步骤；`MANUAL` 步骤单独人工执行并留存记录（与 MySQL/PostgreSQL 同规）；
2. 每个文件内预检、变更、后验按顺序完成，任一预检/后验非空立即停止；
3. 目标库特有前提核对：
   - `0004` 起依赖 `sys_users.is_delete` 为数值 `SMALLINT` 列（金仓 PG 模式下物理 BOOLEAN 需先完成改型，同 PostgreSQL 前提）；
   - `0006` 去重保留 id 最大行、`0011` 大小写不敏感重复预检在金仓的排序规则/尾随空格行为需按第 1 步探测结果确认，不得假定与 MySQL 一致；
4. 执行后核对表结构与**全部表/字段中文注释**完整（金仓侧等价 `COMMENT ON` 形态）；
5. 不交叉执行方言目录：金仓按 pg 变体语义验收，不执行 MySQL 目录脚本。

## 第 3 步：应用冒烟（连真实实例）

按仓库最小协议回归集裁剪执行，日志 `grep SQLException|BadSqlGrammar` 应为 0：

1. 启动（local/等价 profile，注入 `APOLLO_SECURITY_KEY_DIR=$PWD/security`）；
2. 登录 + 会话建立；
3. OAuth 授权码 + PKCE 全流程、错误响应、Token 签发与刷新、JWKS 发布；
4. 管理面分页列表查询（触发 PostgreDialect 分页路径）与按 `databaseId="pg"` 变体语句的读写；
5. 撤销/内省各一次。

## 第 4 步：证据登记

验收结论登记到本节台账；未通过项如实列为剩余门槛，不得宣称已兼容：

| 日期 | 实例（版本/兼容模式） | 脚本序号 | 探测/冒烟范围 | 结果 | 操作人 |
| --- | --- | --- | --- | --- | --- |
| （待登记） | | | | | |

## 与 Nacos 数据源插件机制的关系

Nacos 作为自拼 SQL 的中间件产品，多方言靠 `Mapper` + `DatabaseDialect` 双 SPI 按库分包实现；
spark-iam-server 是 MyBatis-Plus 业务应用，方言差异已由「方言中立 SQL + 应用侧显式时间参数 +
databaseIdProvider 变体 + 分页 DbType 推断」收敛，换库 = URL + 驱动 + 凭据三件套，无需按库
Mapper 插件。本清单借鉴的是 nacos 侧的探测清单与冒烟纪律，而非其分发式插件架构。
