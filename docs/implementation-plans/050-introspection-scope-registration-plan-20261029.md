# 内省范围登记化管理实施方案（`iam.introspection.scope` 清单数据库化）

日期：2026-10-29

状态：**已实施（2026-10-30）。** 后端全量用例通过；本地 MySQL（0012 已执行）+ Nacos + 真实浏览器演练通过：管理面 CAS 契约、内省 a/b/c/d 闭环即时生效、审计出 CLIENT_ALLOW_LIST/OUTSIDE_SCOPE（同租户隐式放行已消失）。遗留：金仓双方言增量与基线同步、真实生产验收（见第 7.6 节）。

适用仓库：`spark-iam-server`（宿主：管理端点、运行期策略读源、迁移 SQL）、`spark-user-web`（管理页两处开关）。

不适用范围：`sparkzxl-framework` / `spark-iam` 框架侧零改动（范围策略 SPI、内省端点、渲染契约均不动）；`apollo-iam-server`、网关、三方系统无需任何配合变更。

---

## 0. 关键决策与硬约束（2026-10-29 评审输入）

1. **增长形态决定建模**：三方应用持续接入、不发 JWT 验签能力、走内省（`introspection-only` profile），跨客户端内省目标随接入线性增长；调用方为少数内部网关身份（现网仅 `apollo-iam-introspection`）。因此首选**目标侧 opt-in 标志**，而非 caller↔target 绑定表（绑定表留作升级路径，见第 9 节）。
2. **干净断开不留兼容壳**（沿用既有裁决）：`trusted-callers`、`client-allow-list` 两个 YAML 键从代码中删除，DB 登记为唯一事实来源。回滚不靠兼容壳：即时回滚走 DB 标志，版本回滚靠 Nacos 数据暂留（见 10.2）。
3. **部署闸门与保护参数留 Nacos**：`enabled`（启动期 Bean 装配开关，策略代码运行期不检查它——运行期改 Nacos 该键不生效，须重启，这是现状事实也是保留理由）、`cross-client-rate-limit`、`cross-client-rate-window`、`caller-audience-match` 留在 `iam.introspection.scope.*`。
4. **硬分区语义（显式登记，逐点放开）**：目标未登记 `introspection_exposable=1` 一律拒绝跨客户端内省，不再存在「清单为空时同租户隐式放行」分支。该语义与现状（清单非空）等价，且符合本策略类「默认最严，按登记数据逐点放开」的既有定位。
5. **存量零行为变化**：靠种子迁移保证——现 YAML 清单值逐一落成 DB 标志后，行为矩阵与现状逐行等价（见 5.3 映射表）。

---

## 1. 背景与问题

### 1.1 现状基线

`iam.introspection.scope.*`（Nacos YAML）控制宿主跨客户端内省策略，三个运行期消费方——`ApolloTenantIntrospectionScopePolicy`（判定）、`RedisApolloIntrospectionRateLimiter`（限流）、`ApolloIntrospectionFieldContributor`（受信调用方扩展字段）——均在每次请求时实时读取 `ApolloIntrospectionScopeProperties`，无构造期快照、无跨请求缓存。

当前生产值：`trusted-callers: [apollo-iam-introspection]`；`client-allow-list: [AP20261021101, AP20261016101]`；`caller-audience-match: false`；`enabled: true`。

### 1.2 两个真实缺口

- **运维缺口**：每接入一个三方应用（`introspection-only` profile、不发验签），必须改 Nacos 清单并确认热重绑到达全部实例；`enabled` 运行期改了根本不生效（仅 `@ConditionalOnProperty` 启动期消费），运行时变更通道本就不可靠。三方数量增长时该操作线性增加且无法在管理端闭环。
- **治理缺口**：YAML 清单无操作人、无版本、无审计；「哪个三方应用的令牌可被内省」这一安全敏感授权游离在登记数据体系（`sys_application_*` 家族）之外。

### 1.3 已有同构先例

应用协议档案体系（`sys_application_protocol_profile` + `sys_api_resource` + `sys_application_resource_binding`）已是「管理端维护、运行期无缓存 fail-closed 读取、CAS 版本 + 审计列」的完整模式；`caller-audience-match` 规则已消费该数据（`ApplicationProtocolProfileQuery`）。本方案把剩余两个清单并入同一体系，不新造模式。

---

## 2. 目标与非目标

### 目标

1. `trusted-callers`、`client-allow-list` 数据库化为 `sys_application_protocol_profile` 两列，spark-user-web 应用详情·协议档案页可运维，接入三方全流程（建应用 → 选 `introspection-only` → 开「允许被内省」）单页闭环。
2. 标志变更即时生效（复用协议档案无缓存 fail-closed 读取），多实例一致，全程 CAS + 审计列。
3. 存量行为零变化（种子迁移 + 行为映射表验收）。

### 非目标

1. 不做 caller↔target 绑定表（升级路径，第 9 节）；不改限流模型；不动 `enabled` 装配语义。
2. 不动框架侧 `TokenIntrospectionScopePolicy` SPI 与内省端点契约。
3. 不在本期开启 `caller-audience-match`（维持 `false`，语义见 5.3 注 ③）。

---

## 3. 总体方案

数据流分三面（见图 [050-introspection-scope-registration-plan-20261029.svg](../diagrams/process/oauth/introspection-scope-registration/050-introspection-scope-registration-plan-20261029.svg)）：

- **管理面**：spark-user-web 协议档案模块 → BFF → `ApplicationResourceCatalogController` 新端点 → `sys_application_protocol_profile` 两列（CAS `profile_version` 递增，`updated_by` 审计）。
- **运行面**：内省端点 → `ApolloTenantIntrospectionScopePolicy` / `ApolloIntrospectionFieldContributor` 判定链不变，受信判定与目标放行判定的数据源从 `ApolloIntrospectionScopeProperties` 清单切换为协议档案快照（`ApplicationProtocolProfileQuery.findByAppId`，fail-closed：profile 行缺失/停用/租户非法 → 视为不信任/不可内省）。
- **配置面**：Nacos 仅保留 `enabled`、`cross-client-rate-limit`、`cross-client-rate-window`、`caller-audience-match`。

---

## 4. 关键设计决策

### 4.1 列设计（`sys_application_protocol_profile` 加两列）

| 列 | 类型 | 缺省 | 语义 |
| --- | --- | --- | --- |
| `introspection_caller_trusted` | TINYINT NOT NULL | 0 | 1 = 本应用可作为受信调用方跨客户端内省（原 `trusted-callers` 成员资格） |
| `introspection_exposable` | TINYINT NOT NULL | 0 | 1 = 本应用的令牌允许受信调用方跨客户端内省（原 `client-allow-list` 成员资格） |

选 profile 表而非新表的理由：一 app 一行已由 `createDefault` 保证（应用创建事务内登记）；profile 行 `enabled=0` 停用时运行期读空 → 双标志一并失效关闭，语义自洽；管理 UI、CAS、审计列全部现成。

### 4.2 快照扩展

`ApplicationProtocolProfileSnapshot` 增加两个 `boolean` 字段（`introspectionCallerTrusted`、`introspectionExposable`，构造器参数追加，缺省 false 合法）。运行期沿用 `findByAppId` 单一读取路径：热路径每次内省对 caller 与 target 各一次唯一键点查（audience-match 已有同量级先例），不做跨请求缓存。

### 4.3 属性类收缩

`ApolloIntrospectionScopeProperties` 删除 `trustedCallers`、`clientAllowList` 字段；保留 `enabled`、`crossClientRateLimit`、`crossClientRateWindow`、`callerAudienceMatch`。

### 4.4 判定链调整（`ApolloTenantIntrospectionScopePolicy`）

- 受信判定：`isTrustedCaller(caller)` 改为 profile(caller).`introspectionCallerTrusted`。
- `decide()`：受信 → 同 client 放行 → 限流 → **target `introspectionExposable` ？`CLIENT_ALLOW_LIST` 放行 ： `OUTSIDE_SCOPE`**。原同租户分支（`SAME_TENANT`/`TENANT_MISMATCH`/`UNKNOWN_CLIENT`）删除；`tenantIdOf` 保留仅供审计记录。
- `allows(context)` 受众分支前置条件从「allow-list 为空」改为「target 不可内省（exposable=false）」；allow-list 硬分区对受众匹配的封锁语义由 exposable 标志承接（exposable=true 时直接放行，无需受众匹配）。
- 枚举清理：`ApolloIntrospectionScopeOutcome` 移除不再产生的 `SAME_TENANT`/`TENANT_MISMATCH`/`UNKNOWN_CLIENT`（审计 outcome 为字符串落库、无解析耦合，实施时以引用核查确认；`CLIENT_ALLOW_LIST` 枚举名保留，javadoc 更新为「登记放行」，避免历史审计数据语义断裂）。

### 4.5 字段贡献器

`ApolloIntrospectionFieldContributor.isTrustedCaller` 同步切换数据源；构造器追加可选 `ApplicationProtocolProfileQuery`（缺失时视为不受信、不输出扩展字段，fail-closed）。

---

## 5. 行为映射（验收基准）

### 5.3 现状 → 新模型映射表

| 场景 | 现状（清单非空 + audience-match=false） | 新模型 | 等价性 |
| --- | --- | --- | --- |
| caller 非 `apollo-iam-introspection` | 回落同 client 策略 | caller 标志=0 → 回落同 client 策略 | 等价 |
| 同 client 自省 | 放行 | 放行 | 等价 |
| caller 受信，target 在 allow-list | `CLIENT_ALLOW_LIST` 放行 | target exposable=1 → `CLIENT_ALLOW_LIST` 放行 | 等价（种子保证两 AP exposable=1） |
| caller 受信，target 不在 allow-list | `OUTSIDE_SCOPE` 拒绝（同租户也拒） | exposable=0 → `OUTSIDE_SCOPE` 拒绝（同租户分支已删） | 等价 |
| 受信调用方扩展字段（tenant_id/aud） | 输出 | caller 标志=1 → 输出 | 等价 |
| 受众匹配路径 | 全局关闭，不可达 | 维持全局关闭；开启后仅对 exposable=0 的 target 生效（注 ③） | 等价（关闭态） |
| 限流 | 超限 `active=false` | 不变 | 等价 |

注 ①：被移除的「清单为空时同租户隐式放行」在现网不可达（清单非空），删除不构成行为变化；今后同租户跨客户端内省需求一律走显式 exposable 登记。
注 ②：profile 行被停用（`enabled=0`）时快照读空 → caller 不受信、target 不可内省，双标志一并 fail-closed。
注 ③：`caller-audience-match` 若未来开启，其生效域为「未显式开放内省的目标」——受众绑定本身是显式登记数据，不违反硬分区原则；开启前需单独评审。

---

## 6. 管理面交付

### 6.1 后端（宿主 administration 模块）

- `ApplicationResourceCatalogController` 新增 `POST /admin/application/resource-catalog/profile/introspection-scope`，DTO：`appId`、`introspectionCallerTrusted`、`introspectionExposable`、`expectedVersion`（CAS，冲突拒绝）。
- `ApplicationResourceCatalogService` / `ApplicationProtocolProfileRepository` 新增 `saveIntrospectionScope`：校验应用已登记，CAS 递增 `profile_version`，写 `updated_by`；管理操作沿用既有审计发布链。
- `ApplicationProtocolProfileVO` 增两标志字段；`GET /profile/{appId}` 一并返回。

### 6.2 前端（spark-user-web）

- `application-detail/module/ApplicationProtocolProfile.vue`：profile 卡片增两处 `SpASwitch`（「作为受信内省调用方」「允许受信方内省本应用令牌」），保存走 CAS 确认；新增行不做——两标志是应用级属性。
- `src/api` 增对应调用；`zh-CN`/`en-US` 词条补齐。

---

## 7. 迁移（`0012-application-introspection-scope-mysql.sql`）

遵循 0008 预检/增量/后验分段风格，执行前单独授权：

1. 预检：目标列不存在；种子目标行存在且唯一（`apollo-iam-introspection`、`AP20261021101`、`AP20261016101`）。
2. 增量：`ALTER TABLE` 加两列（缺省 0）。
3. 种子：三行按 5.3 置 1。
4. 后验：列存在、三行标志值正确、其余行均为 0。
5. **切换清单**：种子执行后、新版本发布前，核对 DB 三行与 Nacos 当前清单一致；Nacos 两键暂留一个版本周期后清除（数据回滚锚点，见 10.2）。
6. 金仓按发版基线流程同步（增量脚本双方言 + `apollo_iam_prod_kingbase.sql` 基线更新），与 `integrations-sdk-release-checklist.md` 发版清单联动。

---

## 8. 验证策略

1. 单元：策略测试重写为标志语义（含 profile 缺失/停用 fail-closed、硬分区拒绝、受众分支前置条件、限流交互）；快照构造校验、仓储 CAS 冲突、装配条件测试同步更新。
2. 契约：`ApolloIntrospectionHttpContractTest` 增标志驱动放行/拒绝用例。
3. 回归：两个存量 AP 经网关内省全链路（放行 + 扩展字段 + 审计 outcome 不变）。
4. E2E/手工：新建三方应用全流程（建应用 → `introspection-only` → 开 exposable → 内省通 → 关标志 → 即时拒绝，验证无缓存即时性）。
5. 管理面：CAS 版本冲突提示、审计记录操作人。

---

## 9. 升级路径（本期不实施）

出现「多个调用方身份需要差异化目标集」（典型：三方后端持自身凭证内省其名下其他 client）时，加 `sys_introspection_scope_binding(caller_app_id, target_app_id, enabled, version, 审计列)` 绑定表，复用 `saveBinding` 校验模式；两列标志可作为退化视图（caller 侧=该 caller 绑定行存在性，target 侧=任一 caller 绑定存在）。字段与校验平移，无锁定。

---

## 10. 风险与回滚

### 10.1 风险

| 风险 | 缓解 |
| --- | --- |
| 热路径 +1~2 次唯一键点查 | audience-match 同量级先例；无缓存读本来就是现网 profile 读取形态 |
| 种子与 Nacos 清单错配 | 第 7.5 切换清单强制核对；发布窗口单变更单 |
| 忘记为新接入三方开标志 → 内省拒绝 | 属预期 fail-closed；BFF/内省错误诊断已有，接入 checklist 增加该步骤 |
| 受众匹配未来开启后放宽 exposable=0 目标 | 注 ③ 显式评审门槛 |

### 10.2 回滚

1. **即时（秒级）**：管理端翻转标志，无缓存即时生效。
2. **版本回滚**：回退代码后旧代码读 Nacos 两键——切换清单要求两键暂留一个版本周期且值不变，回滚即恢复。
3. **兜底**：`enabled=false` + 重启，回到框架默认「同 client」。

---

## 11. 变更文件预估

| 仓库 | 文件 | 变更 |
| --- | --- | --- |
| spark-iam-server | `scripts/sql/v1/mysql/0012-application-introspection-scope-mysql.sql` | 新增 |
| spark-iam-server | `ApplicationProtocolProfile`（entity）、`ApplicationProtocolProfileMapper` | 加两字段/查询列 |
| spark-iam-server | `ApplicationProtocolProfileSnapshot`、`ApplicationProtocolProfileQuery` 实现链 | 快照加两标志 |
| spark-iam-server | `ApolloIntrospectionScopeProperties`、`ApolloTenantIntrospectionScopePolicy`、`ApolloIntrospectionFieldContributor`、`ApolloIntrospectionScopeOutcome` | 删清单字段、判定链切换、枚举清理 |
| spark-iam-server | `ApplicationResourceCatalogController/Service`、`ApplicationProtocolProfileRepository(Impl)`、VO/DTO | 管理端点与 CAS 保存 |
| spark-iam-server | 上述对应测试（policy / configuration / http contract / repository） | 重写与新增 |
| spark-user-web | `ApplicationProtocolProfile.vue`、api 模块、i18n 两语言 | 两开关 + 保存 |

---

## 12. 记录适用性

本方案为评审稿：第 0 节决策 4（硬分区、删同租户隐式放行）与 5.3 注 ③（受众匹配生效域）为评审重点。评审通过后按 7 → 6 → 8 顺序实施（先迁移脚本与种子核对，再代码与管理页，最后回归）。
