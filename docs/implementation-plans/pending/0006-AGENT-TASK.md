# 执行代理任务书：pending 0006 签名密钥引导与收敛（2026-12-09）

> **状态：两段式。** 任务 A（文件模式运维补强）**当前可执行**；任务 B（P0 代码实施）**仅在第 9 节触发条件全部满足、且用户明确下达启动指令后执行**。未满足触发条件时只允许做任务 A——擅自执行任务 B 会改变生产密钥来源。
>
> **一行话启动（任务 A）**：读 docs/implementation-plans/pending/0006-AGENT-TASK.md 并执行任务 A。
>
> **一行话启动（任务 B）**：确认 0006 第 9 节触发条件全部满足后，读 docs/implementation-plans/pending/0006-AGENT-TASK.md 并执行任务 B。

## 0. 身份与基线

- **权威文档**：0006（设计权威）、ADR 0019（决策）、003（运维执行权威）、006（环境配置约束）。冲突时按此顺序并互相链接；重复的轮换步骤以 003 为唯一执行口径。
- **当前生产态**（2026-12-09 用户裁决）：<code>managed.enabled=false</code> + <code>classpath:json/jwks.json</code>，**长期保持文件模式**；阶段 0–3、4.10–4.12 全部暂缓。
- **仓库**：spark-iam-server 为主；spark-user-web 在 P2 收尾批次涉及（签名密钥页模式门控与横幅）。
- **分支**：任务 A 在 docs 改动分支；任务 B 单独 feature 分支（<code>feat-signing-key-bootstrap</code>），从当前 master 拉出。
- **红线**：禁 push（任何远端）；禁 DDL；禁改 <code>managed</code>/<code>key-mode</code>/<code>jwk-set-file</code> 默认值；禁删 classpath 的 jwks.json；禁一次全量重启；禁开 <code>sensitive-operation</code>。

## 1. 开工前按序读

1. 仓库根 <code>AGENTS.md</code>（本地环境要点：<code>APOLLO_SECURITY_KEY_DIR=$PWD/security</code>、Nacos/库/端口、构建约束）
2. <code>spark/spark-iam-server/AGENTS.md</code>（分层、落位、验证命令）
3. 本任务书
4. 0006 方案全文（重点：第 4 章 P0 设计、第 8 章测试、第 9 章当前态与触发条件、4.10/4.11/4.12）
5. ADR 0019
6. 003 runbook、006 文档
7. Java 编码按项目 AGENTS 加载 <code>java-development-guide</code> 规范技能

## 2. 任务 A：文件模式运维补强（立即，不改代码）

**目标**：在不动签名逻辑、不改任何配置值的前提下，补齐长期文件模式的运维与文档，降低"制品含私钥、轮换只能发版"的风险；产出**一次性迁移为外部挂载文件**的可执行方案（2026-12-09 用户允许）。

**步骤**：

- A1 003 runbook 增加「文件模式（当前态）」一章，写入六条：制品保护、发版指纹校验、轮换只能发版（新私钥+旧公钥并存）、同环境同镜像、启动失败不兜底、开关保持关闭。
- A2 006 修正 <code>apollo.authorization-server.signing-key.*</code> → <code>spark.iam.authorization-server.signing-key.*</code>，并标注"当前生产未启用 managed，文件模式为唯一签名源"。
- A3 <code>docs/deploy/</code> 发布检查单（无则新建一节）增加四项核对：jwks.json SHA-256、首键 kid、<code>managed.enabled=false</code>、无 <code>bootstrap.*</code> 配置。
- A4 核对 <code>iam-deploy/spark-iam-server/{local,dev,prod}/spark-user-iam.yaml</code>：确认 <code>managed.enabled=false</code>、无 bootstrap 段；只允许加注释，不改变任何值、不发布。
- A5 在 0006 与 003 之间补交叉链接（已存在则只补缺）。
- A6 003 增加「一次性迁移为外部挂载文件」一节：**直接复制本服务制品内的 json/jwks.json 原文件**（保持 JWK Set，不拆单键、不重新序列化，与 jar 内 SHA-256 一致）、**目录挂载**（禁止单文件 bind mount）、只读、权限 0400、注入 APOLLO_SIGNING_JWK_FILE、逐节点重启、验证 kid/公钥不变、classpath 保留一个发布周期作回滚；同时给出迁移后的热轮换步骤（双键并存 → 原子替换 → 观察 kid）。

**禁止**：改任何 Java 代码；改 yaml 的值；删/替换 jwks.json；触发任何部署或发布。

**验收**：<code>git diff</code> 仅文档；三环境 yaml 无行为变化；发布检查单可直接执行；外部挂载迁移方案包含"目录挂载、只读、原子替换、回滚"四项，且明确禁止单文件 bind mount。

**交付**：一处 docs 提交，提交说明写明"未改代码、未改配置值"。

## 3. 任务 B：P0 代码实施（仅触发后）

### 3.1 前置检查（逐条打勾，任一不满足即停手）

- [ ] <code>private-key-root</code> 持久可用（宿主持久目录 / bind mount / named volume / 共享存储），且多实例路径一致或可分发同一文件；
- [ ] 具备逐实例摘流量能力（LB/反代/DNS），或业务书面接受单机停服窗口；
- [ ] <code>sys_iam_sign_key</code> 已建（以库为准），issuer 固定且未变；
- [ ] 用户明确下达启动指令。

### 3.2 阶段 0：上代码，零行为变化

按 0006 第 7 节 P0 清单实施（新增 4 个类、改 3 个类、yaml、测试），<strong>生产配置一字不改</strong>（<code>managed=false</code>、<code>jwk-set-file</code> 不变、不发布 bootstrap 配置）。

验收 5 条（全部满足才可进入阶段 1）：

- [ ] 现有测试全绿（含 <code>ApolloSigningKeyConfigurationTest</code> 的 managed=false 用例）；
- [ ] 启动日志无任何 bootstrap 相关行；
- [ ] JWKS 首键 kid 与改造前一致；
- [ ] 现场签发 token 的 kid 与改造前一致；
- [ ] <code>sys_iam_sign_key</code> 无新增行。

### 3.3 阶段 1：无痕切换

按 0006 第 9 节阶段 1 与 4.10 执行；按部署拓扑选操作（单机/Docker 有卷/Docker 无卷不可做/多机共享/多机本地盘+分发/K8s）。每节点 5 个检查点：启动日志、库唯一 ACTIVE、JWKS 规范化 JSON 与基线一致、旧 token 仍可验、登录闭环。

任一检查点失败 → 该节点改回 <code>managed=false</code> 重启并停止推进，记录证据后报告。

### 3.4 阶段 2：轮换与废止

按 4.10：一个发布周期内 publish 新私钥 → activate → 旧键 RETIRED → 旧 token 过期后 revoke → 废止文件模式并删除私钥材料。废止前确认所有环境已完成迁移。

### 3.5 阶段 3：新环境

按 4.11（环境专属 jwk-file）；无法预置材料时按 4.12（source=generated，仅 managed=true 后可用）。

### 3.6 改动清单与测试

以 0006 第 7 节为准；测试以第 8 节为准。验证命令：

    mvn -pl authorization-server -am test
    mvn -pl :spark-user-web test    # P2 收尾批次动前端时

P2 收尾批次（阶段 2 之后，随本任务书一并实施，不单独提前）：模式门控——只读 <code>runtime-status</code>、前端按 <code>writable</code> 隐藏写操作与横幅、后端 <code>managed=false</code> 写操作 409 守卫；入库强校验复用引导校验器。清单见 0006 第 6/7 节 P2。

### 3.7 停止条件（任一触发即停手报告）

- 任一阶段验收/检查点失败；
- 需要新增 0006 未覆盖的决策；
- 发现生产拓扑与 4.6 判断树不符（例如声称有持久卷但实际容器重建丢文件）；
- 发现有人已手动改动 <code>managed</code>/<code>jwk-set-file</code> 或库表数据。

## 4. 通用规则

1. Java 改动遵守项目 AGENTS 的分层与落位约束；新代码必须有测试。
2. 每个阶段独立提交；提交说明包含阶段、验收结果、回滚方式；不推送。
3. 文档同步：003/006/README/ADR 状态在对应阶段结束时更新，不滞后。
4. 不新增"暂无使用面"的开关；generated 端点、publish 强校验、模式门控等 P2 项随任务 B 的 P2 收尾批次实施，不单独提前上线。
5. 所有密钥材料禁止进入 Git、日志、任务书、提交说明；示例只用占位符。

## 5. 完成定义（DoD）

- **任务 A**：文档 diff 可评审，无代码 diff，发布检查单可直接执行。
- **任务 B**：阶段 0 测试全绿；阶段 1 每节点检查点证据留档（JWKS 指纹、token kid、登录闭环）；阶段 2 轮换与废止记录完整；0006 与 ADR 0019 状态同步为"已实施"。
