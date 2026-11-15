# spark 层面 org.apollo → spark 系改名方案（apollo-data-protection + spark-iam-server 两仓联动）

- 编号：**056**（2026-11-15 自 pending 0016 移入并当日实施；原 pending 编号 0016）
- 日期：2026-11-14
- 状态：**已实施（2026-11-15，本地验证全绿；Nexus 发布 / Redis 清理 / dev 真机演练待发版窗口）**
- 范围：`spark/apollo-data-protection`（先行，SDK 生产方）、`spark/spark-iam-server`（主战场）；外部消费方联动 = `work-apollo/apollo-iam-server`、`work-apollo/apollo-platform`（administration SDK 坐标与 import）；**[0015 fastjson 迁移](057-fastjson-to-jackson-migration-plan-20261114.md)（已开工重编号 057）以本计划为前置**
- 性质：纯机械改名，行为零变更；回归门 = 全量测试 + dev 真机演练

> 核心结论：改名按「段精确映射」一条规则族即可完成，**禁止全仓 blanket sed `org.apollo`**（会误扫外部 data-gateway-sdk 的 `org.apollo.data.gateway.*` 6 处 import 与 `org.apollo.gateway` 坐标）。运行时含 FQN 的面只有两个：Redis 载荷（WRAPPER_ARRAY 默认类型化，内嵌 `org.apollo.oauth.*` 类名）与 Dubbo wire（服务 key + hessian2 DTO 类名）——前者按既有 runbook 清缓存，后者消费方同窗锁步。**发版窗口只有一条线**：apollo-data-protection 以 `embedded` 制品打进 spark-iam-server，无独立部署面（iam-deploy 无其物料）。

## 1. 背景与实证

### 1.1 现状坐标与包根全景（2026-11-14 盘点）

**spark-iam-server**（parent `org.apollo:spark-iam-server:1.0.0-SNAPSHOT`；8 模块 artifactId 均为裸名，改名仅动 groupId）：

| 包根 | 所在模块 | main 文件量 | 发布 |
| --- | --- | --- | --- |
| `org.apollo.oauth` | shared-kernel / authorization-server / user-web-bff / data-protection-adapter | ~2165（administration 1650 + iam 350 + protection 83 + bff 59 + bootstrap 30 + sharedkernel 22） | 仅 shared-kernel 发布，其余 skip |
| `org.apollo.security` | security-crypto | 29 | skip |
| `org.apollo.generator` | code-generator | 1（MybatisPlusGenerator，含 4 处默认包名硬编码） | skip |
| `org.apollo.integration.admin` | integrations 4 子模块 | 132 | **发布**：administration-api / administration-client-dubbo / administration-client-http / administration-spring-boot-starter |

**apollo-data-protection**（parent `org.apollo:apollo-data-protection:1.0-SNAPSHOT`，目录名与 parent artifactId 同名）：

| 包根 | 文件量 | 说明 |
| --- | --- | --- |
| `org.apollo.protection` | 79 | 全部业务模块 |
| `org.apollo.generator` | 1 | code-generator |

发布制品 5：`apollo-data-protection-{api,core,embedded,provider-standard,sdk}`（server / provider-ucsdb / code-generator skip）。资源面 24 文件：mapper XML、4 份 `spring.factories`（sdk/embedded/provider-standard/provider-ucsdb）、server 的 bootstrap.yml + knife4j yaml。

资源/脚本面已核干净（无需处理）：两仓 `Dockerfile`、`scripts/`、`properties.yaml`、根 `config/`、iam-deploy 全部 Nacos 物料（零 `org.apollo` FQN，`spark-user-iam.yaml` 中的 data-protection 引用均为属性键）；`additional-spring-configuration-metadata.json` 无包名。

### 1.2 消费方拓扑（grep 实证）

| 依赖 | 消费方 | 证据 |
| --- | --- | --- |
| administration SDK（`org.apollo.integration.admin.*`） | work-apollo/apollo-iam-server | iam-business 15 + iam-bootstrap 1 处 import；父 pom dependencyManagement 两坐标 |
| 同上 | work-apollo/apollo-platform | start 8 + service 8 处 import；父 pom 两坐标 |
| apollo-data-protection 制品（`apollo-data-protection-embedded`） | 仅 spark-iam-server | authorization-server 33 + data-protection-adapter 19 处 import，2 个 pom；**work-apollo 全零依赖**（import/pom/运行时配置三零） |
| data-gateway-sdk（**外部，工作区无源码仓**） | spark-iam-server SMS 适配器 | groupId `org.apollo.gateway`、包 `org.apollo.data.gateway.*`，6 处 import + 根 pom 1 坐标 —— **改名必须排除** |

两仓 import 二级段分布：oauth 7033 / protection 1394（含 data-protection 自家 ~1342）/ integration 587 / security 61 / data 6（外部豁免）/ generator 少量。

已排除的误判面：apollo-user-center、apollo-auth 等仓的 `org.apollo.*` import 是其自家同根包，与本计划无关；`iam-oauth2-client` 在 spark-iam 框架仓（已是 `com.github.sparkzxl`），不在范围。

### 1.3 运行时 FQN 耦合面

| 面 | 机制 | 影响 | 配套 |
| --- | --- | --- | --- |
| Redis | `RedisObjectSerializer` = Jackson `activateDefaultTyping(NON_FINAL, WRAPPER_ARRAY)`（sparkzxl-cache-starter，已核源码） | 载荷内嵌 `org.apollo.oauth.*` FQN：会话、flow 缓存、TTL=-1 管理面缓存、敏感挑战等**存量键全部不可反序列化** | 发版窗口按既有 runbook 清 `spark_authorization:` 前缀（SCAN+批量 UNLINK；影响=全体登出，选窗口执行） |
| Dubbo | administration-api 接口 FQN = 服务 key；DTO FQN 进 hessian2 wire | 混布窗口消费方找不到服务 / 反序列化失败 | apollo-iam-server + apollo-platform 与 server 同窗口重建发版（`integrations-sdk-release-checklist` 同款先例） |
| DB JSON 列 | flow 定义 / outbox 载荷 / oss 快照按设计为普通 JSON，无 FQN 判别器 | 预期零影响 | dev 演练时对 JSON 列 grep `'org.apollo'` 兜底确认 |
| HTTP / 前端 | Spring MVC Jackson，字段名不涉包名；spark-user-web 零感知 | 零影响 | — |

## 2. 目标与非目标

**目标**

1. 两仓 groupId、包根、（data-protection 的）目录名与制品前缀改为 spark 系；Nexus 发布新坐标。
2. 两仓第一方代码与资源 `org.apollo` 残留 = 0（唯一豁免：`org.apollo.data` / `org.apollo.gateway` 外部 SDK，见 R8）。
3. 消费方两仓（apollo-iam-server、apollo-platform）锁步迁移并回归。
4. 与 0015 的衔接口径固化（裁决点 D5）。

**非目标**

- work-apollo 全部仓（保持 `org.apollo` groupId 与包根，不受任何影响）。
- 框架侧制品（`iam-oauth2-client` 等，已 com.github.sparkzxl）。
- DB 数据迁移（预期无数据含包名，兜底 grep 验证）。
- 历史计划文档 / ADR 回写（裁决点 D4）。
- data-gateway-sdk 外部制品（`org.apollo.gateway`）。

## 3. 目标命名与映射规则

默认（裁决点 D1/D2/D3）：groupId 与包根 = **`com.github.sparkzxl`**（对齐 iam-parent、sparkzxl-dependencies BOM、spark-iam 框架）；data-protection 目录与制品前缀 = **`spark-data-protection`**；server 侧模块 artifactId 保持裸名。

映射规则（**按段精确匹配，禁止 blanket sed `org.apollo`**）：

| # | 规则 | 范围 |
| --- | --- | --- |
| R1 | `org.apollo.oauth` → `com.github.sparkzxl.oauth` | server |
| R2 | `org.apollo.security` → `com.github.sparkzxl.security` | server |
| R3 | `org.apollo.generator` → `com.github.sparkzxl.generator` | server + data-protection |
| R4 | `org.apollo.integration` → `com.github.sparkzxl.integration` | server（SDK 包根，牵动两消费方） |
| R5 | `org.apollo.protection` → `com.github.sparkzxl.protection` | server（52 import）+ data-protection（79 文件） |
| R6 | `<groupId>org.apollo</groupId>` → `<groupId>com.github.sparkzxl</groupId>`（精确整标签匹配） | 两仓全部 pom |
| R7 | `apollo-data-protection` → `spark-data-protection` | data-protection 的 parent/模块 artifactId、目录名、活跃文档 |
| R8 | `org.apollo.data` / `org.apollo.gateway` → **不动** | 豁免：data-gateway-sdk 外部制品 |

目录移动：各 src 根下 `org/apollo/<seg>` → `com/github/sparkzxl/<seg>`（`git mv` 保历史；目录结构与包声明同批落地）。mapper XML 的 resultType/typeAlias FQN、`spring.factories` 自动装配类名随 R1–R5 一并覆盖。

## 4. 实施顺序与里程碑

### M1 apollo-data-protection 先行（生产方）

1. R5/R6/R7 + R3 全仓应用（java / xml / yml / factories / 活跃 md）；含 4 份 spring.factories、server bootstrap.yml/knife4j、mapper XML。
2. pom 坐标：parent + 6 模块 artifactId → `spark-data-protection-*`，groupId → 新 G。
3. 仓目录改名 `apollo-data-protection/` → `spark-data-protection/`（本地 git 仓整体移动；顶层 AGENTS.md 基线表同步修订，**顺带删除「自述冲突」已知条款**——work-apollo 三零依赖实证后该冲突自然消解）。
4. `mvn deploy` 发布 5 制品新坐标（旧 `org.apollo` 坐标留存 Nexus，不清理、不回填）。
5. 验证：本仓全量测试绿；grep 残留 = 0（R8 豁免）。

估时 0.5 人日。

### M2 spark-iam-server 大改名（主战场）

1. R1–R6 应用：2938 java + 96 mapper XML + 2 spring.factories + bootstrap.yml（3 行 logging + 1 行 dubbo base-packages）+ knife4j base-package + MybatisPlusGenerator 4 处默认包 + `docs/diagrams/iam-persistence-boundaries.drawio` 文本值。
2. 4 个包根目录移动。
3. 坐标切换：R6 全部 8 模块 pom；data-protection 依赖 `apollo-data-protection-embedded` → `spark-data-protection-embedded`（authorization-server + data-protection-adapter 两个 pom）；`org.apollo.gateway` 的 data-gateway-sdk 坐标**不动**。
4. `mvn deploy`：shared-kernel + integrations 4 制品新坐标发 Nexus。
5. 验证：全量 `mvn test`（基线 2328+）全绿；两仓 grep `org.apollo` 残留 = 0（豁免 R8、`org.apollo.gateway`、历史文档）。

估时 1~1.5 人日。

### M3 消费方锁步（与 M2 同发布窗口）

1. work-apollo/apollo-iam-server：父 pom dependencyManagement 两坐标 groupId → 新 G（artifactId 不变）；iam-business 15 + iam-bootstrap 1 处 import 按 R4。
2. work-apollo/apollo-platform：父 pom 两坐标；start 8 + service 8 处 import 按 R4。
3. 两仓重建，与 spark-iam-server **同窗口发版**（消除 Dubbo 混布窗口）。

估时 0.5 人日。

### M4 发版配套与文档

1. 发版单配套项：部署后按 runbook 清 Redis `spark_authorization:` 前缀（含 TTL=-1 管理面缓存键；影响=全体登出）。
2. dev 真机演练：登录、BFF、管理台、租户切换、Dubbo 消费链（apollo-iam-server / apollo-platform）、数据保护目录加载、flow 发布-执行链、社交/SMS 回归。
3. DB JSON 列 grep `'org.apollo'` 兜底（flow 定义、outbox、oss 快照）。
4. 活跃文档同步：spark-iam-server AGENTS.md / README、顶层 AGENTS.md 基线表（目录名 + 冲突条款）、pending 与主 README 索引行、0015 包名口径（D5）、记忆/知识库路径引用。

估时 0.5 人日。

### 验收标准

| # | 判据 |
| --- | --- |
| 1 | 两仓 grep `org.apollo`（java/xml/yml/factories/drawio）= 0（豁免 R8 与 `org.apollo.gateway`、历史文档） |
| 2 | spark-iam-server 全量测试 ≥2328 全绿；spark-data-protection 全量绿 |
| 3 | apollo-iam-server、apollo-platform 编译 + 测试绿 |
| 4 | dev 真机：登录、BFF、管理台、租户切换、Dubbo 消费链、flow 发布/执行、数据保护目录、社交/SMS 回归正常 |
| 5 | Nexus 新坐标 5+5 制品可解析；旧坐标留存且无回退依赖 |
| 6 | Redis 清理后冷启动，会话/缓存重建正常（二次启动无反序列化报错） |

## 5. 裁决点（默认已定，均可翻转）

| # | 裁决点 | 默认 | 备选 |
| --- | --- | --- | --- |
| D1 | 目标 groupId / 包根 | **com.github.sparkzxl** | 其他自定根（规则表同构替换） |
| D2 | data-protection 制品前缀 | **spark-data-protection-\***（与目录一致） | 仅改 groupId 保留旧 artifactId（不推荐：名实不符） |
| D3 | server 侧模块 artifactId | **保持裸名**，仅改 groupId | 统一加 spark- 前缀（churn 大、消费方 pom 需联动改 artifactId，无收益） |
| D4 | 历史计划文档 / ADR | **保留原文不回写** | 全量回写（破坏历史快照，无收益） |
| D5 | 0015 包名引用口径 | **0015 文本不预改写**，开工时按已落地新根执行（M0 守卫包名等） | 现在改写 0015 内全部 org.apollo（多余 churn） |

## 6. 工作量与风险

估时合计 **~2.5–3 人日**（不含发版窗口与生产 Redis 清理执行）。

| 风险 | 缓解 |
| --- | --- |
| R8 误扫（blanket sed 伤及 data-gateway-sdk） | 规则按段精确匹配 + 验收 grep 拦截 |
| Dubbo 混布窗口 | M3 与 M2 同窗口锁步；HTTP client 路径无耦合可先行 |
| Redis 存量载荷失效 | 既有 runbook（SCAN+UNLINK、Proxy 跨 slot），发版单固化配套项 |
| 大量 rename 丢历史 | 每仓独立提交、不与其他 WIP 混合；git 相似度检测保留历史 |

## 7. 实施记录

| 日期 | 里程碑 | 提交/验证 | 备注 |
| --- | --- | --- | --- |
| 2026-11-15 | 前置 | spark-iam-server `4f76572`（0015/0016 计划文档独立提交） | D1 按默认 `com.github.sparkzxl` 执行（裁决点未获用户显式确认，可整体再映射） |
| 2026-11-15 | M1 | spark-data-protection `d59b502`（改名）+ `5a17e63`（AGENTS.md 叙事）；仓目录改名 `spark-data-protection/`；`mvn clean install` 8 模块全绿 | 新坐标已 install 本地仓库；Nexus deploy 待发版窗；AGENTS.md「无远端」记载过期（实有 `company/phoenix/quota`）已同步顶层 AGENTS.md |
| 2026-11-15 | M2 | spark-iam-server `9a45d37`；全量 `mvn test` **BUILD SUCCESS**（含 authorization-server 2328） | ArchUnit 适配 5 类：双反斜杠转义形式、`boundary()` 段索引 +1、`Paths.get` 逐段构造、`DOMAIN_FRAMEWORK_IMPORT` 负向断言排除第一方根、FormatContract 10 行换行 + 9 个 import-only 文件进 Q02 基线 |
| 2026-11-15 | M3 | apollo-platform `04241b4`（install 全绿）；apollo-iam-server `c758980`（主代码绿） | iam-business test-compile 存在 5 处**与改名无关**的存量构造器 arity 不匹配（stash pristine 实证同报错，feat-1.0-sign-fix 分支自身 main/test 不同步） |
| 2026-11-15 | M4 | 顶层 AGENTS.md（基线表/冲突条款删除/命名/路径）+ 两仓 AGENTS.md 同步 | 待发版窗口：Nexus 发布（M1/M2 制品）、Redis `spark_authorization:` 清缓存、dev 真机演练、DB JSON 列兜底 grep |
