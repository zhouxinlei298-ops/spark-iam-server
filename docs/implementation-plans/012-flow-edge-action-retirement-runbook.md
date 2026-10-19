# Flow 结果边 `action` 列退役执行与回滚手册（阶段 1 / 阶段 2）

> 当前执行限制：正文旧 SQL 编号与双方言步骤仅作历史；新操作以 `scripts/sql/README.md` 和 v1 manifest 为准，不重放旧迁移。历史执行报告与当前 schema 后验分开记录，待核实项见 [E-05/E-06](../deploy/current-environment-acceptance-20261019.md)。

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

适用范围：`sys_platform_flow_edge.action`、`tenant_flow_edge.action` 的退役。计划与证据链见
`spark-iam/docs/plans/2026-09-19-flow-edge-action-column-retirement-plan.md`。

## 0. 为什么代码与摘要重算必须同批

`content_hash` 是**运行期门禁**：`DatabaseVersionedFlowCatalog` 解析 Flow 时用库中行重算摘要并与存储值比对，
不一致即返回 `definitionHashMismatch`，该 Flow 不可解析。结果边镜像列 `action` 退役后摘要输入串发生变化，
因此「代码不再把 `action` 计入摘要」与「按新算法重算并落库所有已加载版本的摘要」必须同批完成。

摘要输入包含 `normalizeConfig(config)`（fastjson 序列化），**无法用纯 SQL 重算**，只能走应用侧一次性入口。

## 1. 阶段 1：代码切换 + 摘要重算（同一发布内）

### 1.1 一次性入口

```
POST /admin/platform/auth-flows/content-hashes:recalculate
  ?apply=false|true        # 默认 false：只预演，不写库
  &tenantId=<可选>          # 传入时一并重算该租户的自定义定义
  &flowKey=<可选>           # 只重算指定 Flow 键
```

- 默认 `apply=false`，即接口被调用也不会自动改数据；只有显式传 `apply=true` 才落库。
- 入口复用 `DatabaseVersionedFlowCatalog` 的摘要装配路径，保证「重算算法」与「门禁算法」是同一实现。
- 覆盖 `PUBLISHED` **与** `RETIRED`：version-pinned Resume 会按精确版本加载已退役定义，同样经过摘要门禁。
- 租户自定义定义按租户执行：`tenantId` 必须等于调用方的有效租户上下文（复用 `FlowGraphQueryService.assertTenantContext`，
  跨租户调用在触达任何仓储前失败关闭）。需要切换租户时走既有 BFF 签名租户上下文（`TenantContextSignature`）或租户域令牌，
  不要扩大该入口的租户权限。平台默认定义与租户无关，一次调用即可覆盖。
- 写入使用「仅当存储值仍等于本次读到的值」的条件更新；命中并发发布时整批失败关闭并回滚事务，排障后重跑。

### 1.2 启动期硬约束（2026-09-19 本机实测发现，必须先解决）

**新代码无法在未重算的库上启动。** SparkIAM 的 `flowConfigurationValidator`（`FlowEngineAutoConfiguration`）
在 Bean 创建阶段就会按 FlowType 逐个 `loadPlatformDefault`；任何一条已发布定义摘要不匹配都会抛
`IllegalStateException: Invalid default Flow resolution for type 'browser': flow_definition_hash_mismatch`，
上下文刷新失败、进程直接退出。因此：

- **不能**按「先发新版本 → 再调重算入口」的顺序执行：新版本起不来，重算入口也不可达（鸡生蛋问题）。
- **不能**用纯 SQL 预先把摘要改好：摘要含 fastjson 规范化配置，SQL 无法计算。
- 本机实测证据（新构建 + 未重算的本地库，启动约 20s 后退出）：

  | flowKey | stored（旧算法） | calculated（新算法） |
  | --- | --- | --- |
  | `browser-default` v1 | `f1f3bf9ccf67180667ecb1c466a9d336eee501557a74a7a59883c31e16064aec` | `8ca025fcccaf2c9ffd98ca6fbccda78417f22f061d69bdf33253bb6a5c61c4fd` |
  | `direct-grant-default` v1 | `c7c2b2569965d450872f5c88e2125d4e67ba17b2cf13dce96ad1827c7c372ca2` | `28df33ffd0c4dd2fc917a125151d0f71e14a177048417bc1b29f8b14474f9b38` |
  | `oauth2-client-login-default` v1 | `9be518244e06a2ace62ae0b4f4a6408abafb1a9d363b030afa8e24a1bf1ee71e` | `e80edb6fe27ee74dc977791c2a43fae5b267a6e8c8d71aeec1cf3080a37db8f4` |
  | `oidc-client-login-default` v1 | `29542a2f06c39182f8ddf1236544938851ac7c46e9a04e97d2f9cb5a39b6db45` | `33c5d0fec684a01a4a5954fdc54e7b78e3b5f1ea3ea80c2af4f8a0efc52ee538` |
  | `social-login-default` v1 | `e2a8adf0edbc1c050be702001af7eec64eddee523f8d691bb9f80f2296fb23f8` | `7d3a0ebbd0764310e7df7549e469b3b5ca4a8f2d79dd8f56556698e307331125` |

  上述 `calculated` 值与仓库内 `FlowDefaultSeedHashTest` / `FlowDefaultGroupSeedTest` 的离线期望值逐一相等，
  说明重算算法与运行期门禁在真实数据（含显式组）上一致。

**落地路径（已选定并实现：方案 B - 离线重算工具）：** 维护窗口内 **停服 → 运行工具重算 → 启动新版本**。
工具复用 `FlowContentHashRecalculationService`（与运行期门禁同一装配路径），并在启动期唯一缺失的环节
（`flowConfigurationValidator` 的 `validateAll()`）上做定点跳过；正常运行路径完全不注册工具相关 Bean。

工具命令（在 `authorization-server` 目录执行，`local`/`dev` 按目标环境替换）：

```bash
# 1) 停服（graceful）
kill <authorization-server pid>

# 2) 预演（只读，不写库；应为 0 退出码）
APOLLO_UCENTER_PROTECTION_SIGNING_KEY_FILE=~/Desktop/apollo-protection-signing.key \
java -jar authorization-server/target/apollo-user-center.jar \
  --spring.profiles.active=local \
  --server.port=0 \
  --apollo.flow.content-hash.tool=report

# 3) 落库（写入新算法摘要；退出码 0 表示已收敛）
APOLLO_UCENTER_PROTECTION_SIGNING_KEY_FILE=~/Desktop/apollo-protection-signing.key \
java -jar authorization-server/target/apollo-user-center.jar \
  --spring.profiles.active=local \
  --server.port=0 \
  --apollo.flow.content-hash.tool=apply

# 4) 以正常方式启动新版本（此时启动期校验会真正执行并通过）
```

要点与实测口径：

- `--apollo.flow.content-hash.tool` 缺省不存在 → 工具 Bean 不注册，生产启动路径行为不变；该属性只接受
  `report`（默认）与 `apply`，未知值直接以退出码 2 结束且不触达任何仓储。
- 必须保留 Web 上下文：`--server.port=0`（随机端口）可用；**不要**用
  `--spring.main.web-application-type=none`——应用缺少 Web 相关 Bean（实测 `AuthorizationServerWebSettings`
  缺失导致启动失败）。
- 覆盖范围：平台默认定义一次调用；租户自定义定义由工具枚举 `tenant_info` 后逐租户在各自上下文中处理
  （可用 `--apollo.flow.content-hash.tenants=a,b` 指定白名单）。工具报告 `scanned/mismatched/updated/remaining`
  与不一致明细，`apply` 后 `remaining>0` 时退出码为 1。
- 2026-09-19 本机实测（report 模式，未写库）：平台 `scanned=5, mismatched=5`，15 个租户各
  `scanned=0`（本地库无租户自定义定义），合计 `remaining=5`，退出码 0。

### 1.3 执行顺序

1. **发布阶段 1 代码**（同一发布内含本次摘要算法切换）。
2. **快照摘要**：导出所有会被门禁加载的定义摘要，作为回滚资产。

   ```sql
   CREATE TABLE backup_flow_hash_20260919 AS
   SELECT 'PLATFORM_DEFAULT' AS source, CAST(NULL AS CHAR(32)) AS tenant_id, flow_key, version, status, content_hash
   FROM sys_platform_flow_definition WHERE status IN ('PUBLISHED','RETIRED')
   UNION ALL
   SELECT 'TENANT_CUSTOM', tenant_id, flow_key, version, status, content_hash
   FROM tenant_flow_definition WHERE status IN ('PUBLISHED','RETIRED');
   ```

3. **列出需要逐租户重算的租户**（只读）：

   ```sql
   SELECT DISTINCT tenant_id FROM tenant_flow_definition WHERE status IN ('PUBLISHED','RETIRED');
   ```

4. **预演**：先 `apply=false` 调用一次平台范围，再对第 3 步的每个租户切换到该租户上下文后带 `tenantId` 调用一次。
   核对返回的 `mismatched` 数等于该范围内「摘要需要变更」的定义数，并检查明细中的 `flowKey/version/status`。
5. **落库**：同样的调用改用 `apply=true`。检查每个响应的 `updated == mismatched` 且 `remainingMismatched == 0`。
6. **清理解析缓存**（必做，否则运行实例在 TTL 内继续命中旧摘要/旧解析结果）：

   在目标 Redis 容器或受控维护作业中使用 SCAN 清理 `spark-iam:flow:*`，凭据通过容器环境注入；复核剩余键为 0，保留认证会话键。

7. **验证门禁**（全部通过才视为阶段 1 完成）：
   - `authorization-server` 全量测试通过；
   - 四个图入口（平台/租户 × 草稿/版本，`graphContract=2`）仍返回 200；
   - 运行日志中 `Flow definition content hash mismatch` 计数为 0；
   - 只读抽查：随机取 N 个定义，用入口 `apply=false` 复算，`mismatched == 0`；
   - 已登记租户全部执行过（无遗漏租户）。

### 1.4 阶段 1 回滚

阶段 1 只改代码与摘要、不动列结构，可单独回滚：

1. 回退到阶段 1 之前的发布（该版本会把 `action` 计入摘要）。
2. **用 1.3 第 2 步的快照恢复摘要**（旧算法摘要包含 `action`，无法由新版本反算）：

   ```sql
   -- MySQL 多表 UPDATE 语法；KingbaseES 改写为
   -- UPDATE sys_platform_flow_definition d SET content_hash = b.content_hash
   --   FROM backup_flow_hash_20260919 b WHERE b.source = 'PLATFORM_DEFAULT' AND ...;
   UPDATE sys_platform_flow_definition d JOIN backup_flow_hash_20260919 b
     ON b.source = 'PLATFORM_DEFAULT' AND b.flow_key = d.flow_key AND b.version = d.version
   SET d.content_hash = b.content_hash;

   UPDATE tenant_flow_definition d JOIN backup_flow_hash_20260919 b
     ON b.source = 'TENANT_CUSTOM' AND b.tenant_id = d.tenant_id
        AND b.flow_key = d.flow_key AND b.version = d.version
   SET d.content_hash = b.content_hash;
   ```

3. 再次清理解析缓存，并确认 mismatch 日志为 0。

没有快照时只能依赖发布前可恢复备份：**只回滚代码而不恢复摘要必然导致已发布 Flow 不可解析。**
另外，阶段 1 切换后 in-flight 会话里 pin 的 `definitionHash` 也会与新摘要不一致，因此重算应在活跃交互排空后执行。

本机/本环境启动 authorization-server 还需要 `APOLLO_UCENTER_PROTECTION_SIGNING_KEY_FILE` 指向 SM2 请求签名
密钥（本机为 `~/Desktop/apollo-protection-signing.key`）；缺失时启动会在 data-protection SDK 处报
`NoSuchFileException: ${APOLLO_UCENTER_PROTECTION_SIGNING_KEY_FILE}`。

### 1.5 本机执行记录（2026-09-19，仅 local 环境）

按 §1.2 完成 停服 → report → apply → 正常启动新版本：

| 环节 | 结果 |
| --- | --- |
| report（落库前基线） | `platform scanned=5, mismatched=5, remaining=5`；15 个租户各 `scanned=0`；退出码 0，未写库 |
| apply | `platform scanned=5, mismatched=5, updated=5, remaining=0`；租户各 0；退出码 0；写入语句为 `UPDATE sys_platform_flow_definition SET content_hash = ? WHERE id = ? AND content_hash = ?`（5 条） |
| 新版本正常启动 | `Started UserCenterApplication`；启动期校验通过；日志 `content hash mismatch` 计数 0；`/admin/platform/auth-flows/content-hashes:recalculate` 已注册（`actuator/mappings`） |
| 上线后只读后置校验 | report 模式：`platform scanned=5, mismatched=0, remaining=0`，退出码 0 |
| 四个图入口（BFF 会话，`graphContract=2`） | 平台版本图 `PLATFORM_VERSION`、平台草稿图 `PLATFORM_DRAFT`、租户生效图 `PLATFORM_INHERITED`、租户草稿图 `TENANT_DRAFT` 全部 **200**，各 12 节点 / 14 条边、`diagnostics` 为空；边投影仅含 `id/sourceId/targetId/outcome/label/defaultEdge`，**不含已退役的 `action`** |
| 新端点（BFF 路径，只读预演） | `POST /bff/admin/platform/auth-flows/content-hashes:recalculate` → 200，`applied=false, scanned=5, mismatched=0, remaining=0` |
| 鉴权口径 | 四个图入口与 `content-hashes:recalculate` 在无令牌时 POST/GET 均为 403（GET 命中 POST-only 路由时返回业务错误体，属既有框架行为，`retire` 等旧路由表现一致）；BFF 写操作需要 `X-CSRF-Token` |
| 验证用临时草稿 | 草稿类图入口需要真实草稿：平台 `POST /drafts`（browser）与租户 `POST /{flowType}/customize`（master/browser）各创建一个草稿，验证后立即 `DELETE`，并复核平台 `draft=None`、租户 drafts 为空、租户选择态保持 `INHERIT_DEFAULT`（5 条，`changedAt` 未变） |
| 回滚基准（落库前的 5 条摘要） | `browser-default=f1f3bf9c…`、`direct-grant-default=c7c2b256…`、`social-login-default=e2a8adf0…`、`oauth2-client-login-default=9be51824…`、`oidc-client-login-default=29542a2f…`（完整值见 apply 日志明细） |

证据文件（本机临时目录，非仓库资产）：`/tmp/flowhash-apply-baseline.log`、`/tmp/flowhash-apply.log`、
`/tmp/apollo-8701-newbuild-after-apply.log`、`/tmp/flowhash-postcheck.log`。
其他环境（预发/生产）未执行任何重算动作。

### 1.6 阶段 2（0036）本机执行记录（2026-09-19，仅 local MySQL）

阶段 2 不只是删列：实体仍映射 `action`，只删列会让运行期 SQL 引用不存在的列。因此同批包含
实体字段删除与 `FlowContentHashCalculator.canonicalEdgeKey` 的 action 排序分量删除，
再按「停服 → DDL → 清缓存 → 启动阶段 2 版本」执行。

| 环节 | 结果 |
| --- | --- |
| 本次代码清理 | 删除 `PlatformFlowEdge.action` / `TenantFlowEdge.action` 字段；`canonicalEdgeKey` 不再保留 action 分量；新增架构守卫断言实体不再声明该字段；全量测试 1160 通过 |
| 预检（只读） | 两张边表存在；`action` 列存在（`varchar(16) NULL`，注释「结果处理动作」）；无视图/触发器/生成列引用；取值分布 `sys_platform_flow_edge`：`CONTINUE=32`、`TERMINATE=31`，`tenant_flow_edge` 无行；无未登记取值 |
| 行级快照 | 63 行 `sys_platform_flow_edge`（id/源/目标/route_directive/outcome/action/sort_no）导出留档后执行 |
| 执行 0036 | 以仓库脚本原样执行：`mysql` 预检 → 动态 DDL 删列 → 后验；两表列清单已无 `action`，行数保持 63 / 0 |
| 缓存清理 | `*spark-iam:flow:*` 键清理前后均为 0（仍按门禁执行） |
| 阶段 2 版本启动 | `Started UserCenterApplication`；启动期校验通过；`content hash mismatch` 0；无 `Unknown column 'action'`；边查询投影已不含 action |
| 摘要未受影响 | 只读后置校验：`platform scanned=5, mismatched=0, remaining=0`（排序键清理未改变任何摘要，无需二次重算） |
| 四个图入口 | 阶段 2 + 已删列状态复测：平台版本图 / 平台草稿图 / 租户生效图 / 租户草稿图全部 **200**（各 12 节点 / 14 边，诊断为空）；验证用临时草稿已删除，平台 drafts 为 None、租户 drafts 为空、租户选择态保持 `INHERIT_DEFAULT` 且 `changedAt` 未变 |

未执行：Kingbase 版本 `0036-flow-edge-drop-action-kingbase.sql`（本机无 Kingbase 实例），
以及任何非 local 环境。0036 专用回滚脚本已移除，恢复只能依赖执行前可恢复备份。

## 2. 阶段 2：删除列（下一个发布）

脚本：

- `scripts/sql/spark-iam-migration/mysql/0036-flow-edge-drop-action-mysql.sql`（旧脚本集已废弃）
- `scripts/sql/spark-iam-migration/kingbase/0036-flow-edge-drop-action-kingbase.sql`（旧脚本集已废弃）
- 回滚：已移除专用回滚脚本，正式环境只能使用执行前可恢复备份。

门禁：阶段 1 已全量发布、摘要已收敛且 mismatch 为 0、解析缓存已清理、预检中的引用检查与
`action` 取值评审项已归档、备份可恢复。脚本只删列，不做数据搬迁；历史 `0004/0005/0027`（含 Kingbase）
保持原样，新环境按顺序执行后同样会由 0036 删除该列。

回滚到阶段 1 版本时不需要回填列（该版本不读 `action`）；回滚到阶段 1 之前的版本则必须同时回填列
（按 `route_directive` 派生 NEXT/TERMINATE/WAIT）并恢复 1.2 第 2 步的摘要快照。

## 3. 明确不做的操作

- 不改 `route_directive`、`outcome` 词表、`FlowRoutingPolicy` 与任务 `outcomes` 声明。
- 不改图接口契约（`graphContract=2`）与已交付行为。
- 不改历史迁移脚本 `0004/0005/0027` 及其 Kingbase 版本。
- 不合并任何分支、不推送远端。

## 4. 阶段 1 遗留项（阶段 2 必须一并处理）

- 删除实体字段 `PlatformFlowEdge.action` / `TenantFlowEdge.action`。
- 删除 `FlowContentHashCalculator.canonicalEdgeKey` 中已无输入的 `action` 排序分量。
