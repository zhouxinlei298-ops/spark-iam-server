# SparkIAM KT1 Apollo 受管签名密钥运维 Runbook

> 文档有效性（2026-10-19）：有效操作参考；参数和环境前提在执行前逐项核对。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。
>
> **2026-12-09 更新（文件模式当前态）**：用户裁决生产**长期保持文件模式**（`managed.enabled=false`，文件模式为唯一签名源）；本文「文件模式（当前态）」与「一次性迁移为外部挂载文件」两章为当前执行口径。设计权威与触发条件见 [0006 签名密钥引导与收敛计划（pending）](pending/0006-signing-key-bootstrap-and-convergence-plan-20261209.md)，决策记录见 [ADR-0019](../knowledge-base/oauth-server-ddd/adr/0019-signing-key-bootstrap-and-file-mode-retirement.md)；本文与 0006 重复的轮换步骤以本文为唯一执行口径。
>
> **2026-12-10 更新（0006 阶段 0 已实施）**：用户确认触发条件满足并下达启动指令，签名密钥引导代码与部署物料 `bootstrap` 配置段已预置（`managed=false` 下引导器不装配、零行为）。后续切换按下方「存量迁移（0006 阶段 1）」与「新环境部署（0006 阶段 3）」执行；本文受管 Key 各章在 managed 启用后生效。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 状态

Active。本文描述 Apollo User Center 受管签名密钥的最小生产闭环操作流程；真实 MySQL / KingbaseES 迁移、多节点轮换演练和平台 RBAC 端到端证据尚未完成，不能在证据补齐前宣称生产验收通过。

## 适用范围与不变量

本文适用于 Apollo User Center 授权服务器和平台管理前端。SparkIAM 只提供受管 Key SPI 与兼容内核；Apollo 侧持久化使用 `sys_iam_sign_key`，可靠审计使用 `sys_iam_audit_outbox`。

操作必须保持以下不变量：

- `sys_iam_sign_key` 只保存 Key 元数据、绝对路径和 SHA-256 摘要，禁止保存 JWK 私有参数或外部密钥系统凭据。
- 私钥文件只能位于 `apollo.authorization-server.signing-key.managed.private-key-root` 指定的受限绝对路径根目录内，禁止 `classpath:` 和相对路径。
- 管理请求可以短暂携带单个私有 JWK，但响应、列表、日志、工单和审计不得持久化 JWK、私钥参数、文件路径或摘要。
- 状态主路径为 `PUBLISHED -> ACTIVE -> RETIRED -> REVOKED`；`RETIRED -> ACTIVE` 仅允许 `ROLLBACK_` 原因码；`REVOKED` 不可恢复。
- 同一 `issuer + algorithm` 最多一个 `ACTIVE`。常规轮换通过激活新 Key 自动退役旧 Key，不能直接撤销或退役当前 `ACTIVE` Key。
- `ACTIVE` 私钥参与签名；`RETIRED` 仅输出 public JWK；`PUBLISHED` 与 `REVOKED` 不参与签名或 JWKS 输出。
- 生命周期状态和 `SIGNING_KEY_STATE_CHANGED` 审计事件在同一数据库事务内提交；生产开启受管 Key 前必须开启安全审计。
- managed mode 默认关闭。关闭时继续使用 `apollo.authorization-server.signing-key.jwk-set-file` / `jwks.json` 行为。

## 文件模式（当前态）

2026-12-09 用户裁决：生产**长期保持文件模式**——`spark.iam.authorization-server.signing-key.managed.enabled=false`，签名密钥唯一来源是 `jwk-set-file`（当前为 `classpath:json/jwks.json`，或经 `APOLLO_SIGNING_JWK_FILE` 注入的外部挂载文件）。2026-12-10 用户触发 0006 实施后，阶段 0 引导代码与 `bootstrap` 配置段已预置（`managed=false` 下零行为）；后续切换见本文「存量迁移（0006 阶段 1）」与「新环境部署（0006 阶段 3）」。**managed 启用前，本文受管 Key 的 DDL 执行、publish/activate、常规轮换、受控回滚与撤销章节均不适用**，仅作 managed 启用后的执行口径保留。

> **前缀说明**：本文既有正文中的 `apollo.authorization-server.signing-key.*` 是历史写法。按 0006 §1.1，宿主签名密钥配置键实际为 `spark.iam.authorization-server.signing-key.*`（yaml 层级 `spark:` → `iam:` → `authorization-server:`，见 iam-deploy 三环境 `spark-user-iam.yaml`），与 SparkIAM 框架属性 `spark-iam.authorization-server.*` 是两组不同前缀；既有正文的旧前缀待 0006 P0 文档同步阶段统一纠正，执行时以部署物料中的实际键为准。

文件模式长期运维六条（当前生效，逐条强制）：

1. **制品保护**：未迁移前私钥随 jar 分发，构建产物中的 `json/jwks.json` 视为生产敏感物；制品仓库、镜像仓库、构建缓存权限收紧，禁止私钥进入 Git、日志、工单与聊天通道。迁移为外部挂载文件后，从制品删除私钥材料（classpath 文件保留一个发布周期作回滚备份）。
2. **发版指纹校验**：发布检查单必须记录当前生效 `jwks.json`（classpath 或挂载路径）的 SHA-256 与首键 `kid`；每次发版或替换前逐项核对，防止误替换或构建漂移。可直接执行的核对命令见 [docs/deploy 发布检查单](../deploy/README.md#签名密钥文件模式发布检查单2026-12-09-当前态)。
3. **轮换口径**：未迁移时轮换只能发版——重新打包（新私钥放 `keys[0]`、旧公钥追加并存于 `keys[1..]`）→ 全量重建实例；禁止只替换部分实例的文件制造跨实例密钥不一致。迁移为外部挂载后改为原子替换挂载文件热轮换，无需发版（见下节）。旧公钥保留到最大 token TTL（建议 2 倍余量），旧私钥视为废弃并按敏感文件流程销毁。
4. **同环境同镜像**：未迁移时，同一环境所有实例必须使用同一镜像（同一把 key），滚动升级期间禁止更换 key，否则跨实例验签失败。dev / local / prod 三环境各自独立密钥，禁止跨环境复用制品内私钥。
5. **启动失败不兜底**：文件缺失、首键无私钥参数、JSON 损坏时保持现有 fail-closed 直接启动失败；禁止用程序生成密钥（generated）、临时密钥或自动回退兜底——任何兜底都等价于静默换 key，使已签发 token 与依赖方验签集体失效。
6. **开关保持关闭**：`spark.iam.authorization-server.signing-key.managed.enabled=false` 保持不变。2026-12-10 0006 阶段 0 后，`bootstrap` 配置段（`source=auto` + `allow-classpath-source=true` + `jwk-file` 占位）已按存量迁移形态预置到 iam-deploy 三环境（含 prod migrated 与 prod 旧前缀段）——`managed=false` 下引导器不装配、该段零行为；发布单仍必须写明「文件模式，未启用受管密钥」，且在阶段 1 无痕切换前禁止把 `managed.enabled` 改为 `true`。local/dev 挂在代码读取的 `spark.iam.authorization-server.signing-key.*` 前缀下，prod 现行文件仍挂在旧顶层 `apollo:` 下（不被读取的遗留段，bootstrap 与迁移版本同形态），已迁移版本见同目录 `spark-user-iam.migrated.yaml`。

## 一次性迁移为外部挂载文件（文件模式内升级）

目标：把私钥从 jar 内 classpath 移到部署方控制的只读挂载文件，**仍保持 `managed.enabled=false`**，不改任何代码、不引入数据库依赖。收益：私钥不再随制品分发；文件分支每次请求重读挂载文件，替换即可热生效，轮换不再必须发版；不需要 `private-key-root` 可写持久目录（只读挂载即可）。本迁移是文件模式内的形态升级，不改变签名密钥本身：迁移前后 `kid`、公钥、已签发 token 全部不变。

### 前置核对

1. 定位当前生效的制品内文件并采集基线：`json/jwks.json`（构建产物为 `authorization-server/target/*/classes/json/jwks.json`，运行 jar 内为 `BOOT-INF/classes/json/jwks.json`），记录其 SHA-256 与首键 `kid`。
2. 确认目标环境 `jwk-set-file` 当前值为 `classpath:json/jwks.json`（部署配置为 `${APOLLO_SIGNING_JWK_FILE:classpath:json/jwks.json}`，迁移时只注入环境变量，不改配置值）。
3. 变更单、审批与窗口按「角色与变更窗口」要求执行；每节点预留摘流量手段。

### 迁移步骤（一次性、无痕）

1. **直接复制本服务制品内的 `json/jwks.json` 原文件**到宿主受限目录（或 K8s Secret）：保持 JWK Set 结构（`{"keys":[...]}`、首键含私钥参数），**不重新生成、不拆成单键、不重新序列化**——改变文件形态可能丢失 `use`/`alg` 字段或改变 `kid`，等价于换 key。文件权限 `0400`，属主为运行用户。注意与数据库引导的 `bootstrap.jwk-file`（单键 JWK）是两种格式，迁移时不做任何格式转换。
2. **双校验**：宿主文件与 jar 内原文件 SHA-256 完全一致；首键 `kid` 与基线一致。任一不一致立即停止，重新复制后再校验。
3. **目录挂载**：以**目录方式**挂载进容器（K8s Secret/ConfigMap 卷，或 Docker `-v <host-dir>:<container-dir>:ro`）。**禁止单文件 bind mount**：`-v /host/jwks.json:/app/jwks.json` 绑定的是 inode，宿主上替换文件后容器内仍读旧 inode，热替换失效、退化为重启级轮换。挂载只读（`:ro` / `readOnly: true`），并注入环境变量 `APOLLO_SIGNING_JWK_FILE=<容器内目录>/jwks.json`；部署配置已按 `${APOLLO_SIGNING_JWK_FILE:classpath:json/jwks.json}` 支持该覆盖，无需改代码。
4. **逐节点重启**（本迁移唯一一次重启）：逐节点摘流量 → 重启 → 通过检查点 → 放回流量，再进行下一节点；禁止一次全量重启。因文件内容与 jar 内完全一致，`kid` 与公钥不变。
5. **每节点检查点**（全部通过才继续下一节点）：启动正常、日志无密钥加载错误；`/.well-known/jwks.json` 首键 `kid` 与迁移前一致、公钥指纹不变；用迁移前签发的 token 调用一次受保护接口仍通过；完整走一次授权码 + PKCE 登录闭环。
6. **classpath 回滚备份**：jar 内 `json/jwks.json` 保留一个发布周期作回滚，期满后从制品删除私钥材料（见「文件模式（当前态）」第 1 条）。

### 必须避开的坑

- **单文件 bind mount**：一律目录挂载，理由见迁移步骤第 3 条。
- **K8s Secret/ConfigMap 更新延迟**：kubelet 经 symlink 原子切换，应用每次读可见新内容，但更新有分钟级延迟、不是即时；轮换观察以实际读到的文件内容为准。
- **只读与权限**：挂载必须 `:ro`，文件 `0400`；确认容器内运行用户 UID/GID 可读，否则启动即 fail-closed。
- **原子替换**：热替换必须「同目录临时文件 + rename」完成；文件分支每次请求重读，读到半成品会直接 500。
- **多实例窗口**：共享挂载天然一致；独立挂载逐节点替换时窗口内允许不一致——只要新文件保留旧公钥（双键并存）即可兼容。

### 迁移后热轮换（无需发版）

1. 生成新私钥，组装新 JWK Set：**新私钥放 `keys[0]`，旧公钥原样追加在 `keys[1..]`**（不改动旧键任何字段、不重新序列化）。
2. **原子替换**挂载目录内的文件（同目录临时文件 + rename，权限 `0400`）。
3. 逐实例观察下一次签发使用新 `kid`、JWKS 输出新键在前旧键在后；旧 token 在重叠期内仍可验。
4. 旧 token 全部过期后（最大 TTL 加建议 2 倍余量），再次原子替换移除旧公钥；旧私钥按敏感文件流程销毁并记录。

### 回滚

- 去掉 `APOLLO_SIGNING_JWK_FILE` 环境变量或改回 `classpath:json/jwks.json`（classpath 文件保留期内有效），逐节点重启即回到制品内文件；
- 迁移不涉及数据库，回滚无密钥变化：`kid`/公钥不变，旧 token 仍可验；
- 不支持项：单文件 bind mount 形态不支持热替换（退化为重启级轮换），不作为迁移目标形态。

## 存量迁移（0006 阶段 1，无痕切换）

> 执行条件：0006 第 9 节触发条件全部满足（持久 private-key-root、逐实例摘流量能力或业务书面接受停服窗口、`sys_iam_sign_key` 已建且 issuer 未变），且阶段 0 代码已上线并观察一个业务窗口。设计细节见 0006 4.10 与第 9 节阶段 1。

1. 基线采集：JWKS 规范化 JSON 的 SHA-256、首键 kid、一个已签发 token 样本、登录成功率；
2. 按 4.6 拓扑准备 `private-key-root`（单机本地持久目录 / 多机共享存储 / 多机本地盘 + 分发 / 容器持久卷；容器化先确认卷持久，无卷则不做 managed）；
3. 逐节点：摘流量 → `managed.enabled=true` 重启（bootstrap.source=auto + allow-classpath-source=true 预置形态）→ 检查点 → 放回；
4. 每节点检查点（全部通过才继续）：启动日志 `signing-key bootstrap created`（首节点）或 `skipped`（其余）；库内仅一条 ACTIVE；JWKS 规范化 JSON 与基线一致；切换前 token 仍可验、新签发 token kid 与基线一致；完整授权码 + PKCE 登录闭环；
5. 任一检查点失败 → 该节点改回 `managed=false` 重启（同一把 key，无痕回退）并停止推进，记录证据；
6. 全量后观察一个业务窗口：登录成功率、401/403 比例、验签失败告警、JWKS 请求成功率无异常；库内 ACTIVE 仍唯一；
7. **一个发布周期内完成轮换**：管理面 publish 新私钥 → activate（旧键自动 RETIRED，公钥保留）→ JWKS 变为「新 ACTIVE 公钥 + 旧公钥」→ 旧 token 全部过期后 revoke 旧键；
8. 轮换完成且旧 token 过期后，按 0006 4.10 裁决废止文件模式回退：删除制品内 `json/jwks.json` 私钥材料、置空 `jwk-set-file` 默认值，并在本 runbook 与发布清单登记「文件模式回退已废止」。废止前必须确认所有环境已迁移。

## 新环境部署（0006 阶段 3）

> 适用：全新环境（无历史 token）。设计细节见 0006 4.11 与 4.12。

1. 生成环境专属私钥（RSA 2048+ 或 EC P-256），kid 建议 `iam-<env>-rs256-<yyyyMM>`，use sig；单键私有 JWK 文件由密钥管理系统注入（`APOLLO_SIGNING_BOOTSTRAP_JWK_FILE`），权限 0400 只读挂载；**禁止开启 `allow-classpath-source`**（防止复用制品内私钥造成跨环境 token 互验）；
2. 配置：`managed.enabled=true`、`bootstrap.source=jwk-file`、`bootstrap.jwk-file=<绝对路径>`、`allow-classpath-source=false`（默认）；
3. 单副本启动并验证：日志 `bootstrap created`；库内一行 ACTIVE；JWKS 首键 kid 等于该环境 kid；现场签发并验签一次；确认公钥与存量环境不同；
4. 无法预置材料时改用 `bootstrap.source=generated`（程序生成），前提是 private-key-root 为持久卷且多副本共享；合规要求 HSM/KMS 的环境禁用 generated；
5. 滚动其余副本（引导自动 SKIPPED）；引导成功后从部署清单移除引导文件引用（副本留在 KMS）；
6. 进入常规运维：后续轮换全部走管理面 publish → activate → revoke。

## 角色与变更窗口

| 角色 | 职责 |
| --- | --- |
| 变更审批人 | 批准发布、激活、回滚、撤销和紧急回退；确认原因码、窗口、影响与终止条件 |
| Key 保管人 | 在受控环境生成或提供单个私有 JWK，负责传输与保管的双人复核；不把私钥粘贴到聊天、工单或日志 |
| 平台管理员 | 通过平台管理页面执行生命周期操作，身份必须来自有效平台管理会话 |
| 应用运维 | 准备受限目录、配置、节点文件一致性和滚动重启 / 流量封锁 |
| DBA | 执行并验证 MySQL 或 KingbaseES DDL、事务与唯一约束证据 |
| 安全审计员 | 验证 Outbox 事件、字段边界、失败回滚与告警处理 |

首次启用、常规轮换、受控回滚和撤销都必须有变更单、审批记录、窗口计划、验证记录和回退方案。原因码只使用稳定英文标识和工单号，例如 `ROTATE_SCHEDULED_<ticket>`、`ROLLBACK_ACTIVATION_FAILED_<ticket>`、`REVOKE_SECURITY_INCIDENT_<ticket>`；不得包含密钥材料、路径、人员敏感信息或其他秘密。

## 上线前检查

1. 确认部署清单包含 Apollo User Center、Apollo User Web 和 BFF 链路，且 `apollo.authorization-server.issuer` 在窗口内保持稳定。
2. 确认平台管理入口是 `/platform/signing-keys`，浏览器请求经 `/bff/admin/**` 会话与 CSRF 链路进入后端 `/admin/platform/signing-keys`。
3. 确认现有平台管理权限链路已经完成目标环境端到端验证：普通租户管理员、租户用户、无会话请求和 client credentials 请求都不能操作签名密钥。当前代码仅有现有管理边界与前端 `admin` 路由限制，专门 RBAC 证据仍待补齐。
4. 确认 Java 8、Spring Boot 2.7 和 `javax.servlet` 兼容基线没有被本轮部署破坏。
5. 确认回退窗口、旧 `jwks.json` 配置、签名密钥重叠期和既有 Token 生命周期均已评估。

## DDL 执行

按目标数据库只选择一组脚本执行一次；脚本内先执行审计 Outbox（Section 0012），再执行签名密钥元数据表（Section 0013）：

- MySQL：`scripts/sql/spark-iam-migration/mysql/0006-iam-binhub-baseline-mysql.sql`（旧脚本集已废弃）
- KingbaseES：`scripts/sql/spark-iam-migration/kingbase/0006-iam-binhub-baseline-kingbase.sql`（旧脚本集已废弃）

执行后记录脚本 SHA-256、执行时间、数据库版本、执行账号和回滚决策。至少验证：

- 签名密钥表名固定为 `sys_iam_sign_key`，表注释固定为 `IAM签名密钥`。
- 表中不存在 `d`、`p`、`q`、`dp`、`dq`、`qi`、`oth` 等 JWK 私有参数列。
- `(issuer, key_id)` 唯一。
- `(issuer, algorithm, active_key_marker)` 唯一，且只有 `ACTIVE` 行写入 `active_key_marker='ACTIVE'`。
- `state_version` 存在并参与条件更新。
- `sys_iam_audit_outbox` 存在 `event_id` 唯一约束和待投递索引。

同一环境不要混用 MySQL 与 KingbaseES 脚本。若 `CREATE TABLE IF NOT EXISTS` 跳过已存在对象，必须检查既有对象定义与上述约束一致，不能只看执行成功。

## 受限私钥目录准备

1. 为每个环境选择独立绝对路径，例如本文中的 `<managed-key-root>` 仅作占位符；生产记录实际路径时应遵守该环境的秘密管理规范。
2. 目录必须由授权服务进程读写，不能是应用 classpath、代码仓库、下载目录、公共临时目录或共享只读目录。
3. 生产建议目录权限为 `0700`、私钥文件为 `0600`，并确认进程 umask、挂载选项、备份策略和磁盘加密策略满足环境安全基线。
4. 多节点部署分两种情况：
   - 共享受限文件系统：所有节点必须把同一受限卷挂载到完全相同的绝对路径，并保证只暴露给授权服务。
   - 节点本地目录：发布写入只发生在接收请求的节点，必须在激活前用受控复制机制把字节一致的文件放置到每个节点的相同绝对路径。
5. 激活前逐节点确认 `kid` 对应文件存在、路径位于根目录内、SHA-256 与数据库元数据一致；不要用文本编辑器打开、换行或重新序列化私钥文件。
6. 禁止把私钥文件提交到 Git、复制到工单附件、写入应用日志或放入数据库备份明文。

## 配置与首次启用

生产启用前必须显式配置：

```yaml
spark-iam:
  enabled: true
  security-audit:
    enabled: true
  authorization-server:
    key-mode: provided
apollo:
  authorization-server:
    signing-key:
      managed:
        enabled: true
        private-key-root: <managed-key-root>
```

其中 `<managed-key-root>` 必须替换为绝对路径。默认配置保持 `apollo.authorization-server.signing-key.managed.enabled=false`，继续使用旧 `jwks.json`；不要在未准备 DDL、审计和私钥文件时打开开关。

首次启用建议按低风险顺序执行：

1. 执行 DDL，开启安全审计并验证 Outbox 轮询。
2. 保持 managed mode 关闭，部署包含受管 Key 代码的版本，确认旧 Provider 行为不变。
3. 准备受限根目录，由平台管理员在「平台管理 / IAM 签名密钥」页面上传单个私有 JWK，完成 `publish`。
4. 确认文件已在所有节点可见且摘要一致，列表中出现 `PUBLISHED` 元数据。
5. 激活该 Key，确认它变为 `ACTIVE`，同一 issuer + algorithm 没有其他 `ACTIVE`。
6. 逐节点或统一窗口启用 managed mode 并重启，确认启动成功、JWKS 仅输出 `ACTIVE` private JWK 对应的 public JWK 和 `RETIRED` public JWK。
7. 用真实 OIDC 授权 / token 流程验证新 `kid` 签名和 JWKS 验签，再开放流量。

managed mode 启动是 fail-closed：缺少 root、没有 `ACTIVE`、文件缺失、摘要不匹配、路径越界、`classpath:`、JWK 无效或元数据不匹配都会导致启动失败，不会静默回退 `jwks.json`。

## 常规轮换

常规轮换必须先发布并激活新 Key，由激活事务自动退役旧 Key：

1. 变更审批人确认轮换原因、新 `kid`、算法、窗口、重叠期和终止条件。
2. Key 保管人提供新的单个私有 JWK。`kid` 必须从未使用，禁止复用已存在文件或元数据记录。
3. 平台管理员执行发布，得到 `PUBLISHED` 元数据。响应和工单只记录元数据，不记录私钥。
4. 应用运维确认新文件已进入所有节点的受限根目录，且没有孤立的旧临时文件。
5. 在低流量窗口执行激活。事务内旧 `ACTIVE` 被条件更新为 `RETIRED`，新 Key 被条件更新为 `ACTIVE`，并写入两条状态审计事件。
6. 立即执行本节点的多节点刷新编排。管理请求所在节点已由 afterCommit 自动刷新（失败见响应体 runtimeRefresh 字段）；其余节点通过 `POST /admin/platform/signing-keys/runtime-refresh` 逐节点手动收敛，或开启定时收敛器（`refresh.enabled=true`）等待下一个轮询周期自动收敛。收敛器未开启且无法逐节点调用时，仍需封锁授权服务器公网流量或使用维护窗口，完成所有节点刷新后再放行。
7. 验证每个节点 JWKS：新 `ACTIVE` public JWK 排在首位，旧 `RETIRED` Key 仍暴露 public JWK，`PUBLISHED` / `REVOKED` 不暴露。
8. 验证新 token 使用新 `kid` 签发，旧 token 在重叠期内仍可验签。
9. 保留 `RETIRED` 私钥文件直到 Token、ID Token 和业务验签重叠期结束；不要在轮换完成当天删除。

不要对 `ACTIVE` Key 调用 retire 或 revoke。当前会拒绝该操作，这是有意保护：必须先激活替换 Key，避免发行方没有可用签名密钥。

## 多节点一致性要求

当前生命周期提交后的 `refresh()` 只影响接收管理请求的节点。生产多节点必须把以下事实纳入编排：

- 任一节点未刷新时，它可能继续使用最后一次有效快照签名，且 JWKS 快照不包含新 Key。
- 若部分节点新快照、部分节点旧快照，依赖方从旧节点取 JWKS 可能无法验证新 token。不能把这种状态视为轮换完成。
- 在外部刷新通知实现前，推荐低风险流程是：发布新 Key -> 确认全节点文件 -> 封锁授权服务器流量 -> 激活 -> 统一重启或逐节点在维护窗口完成刷新 -> 验证全节点 -> 放行流量。
- 双节点演练必须记录每个节点的激活前后 `kid`、JWKS 输出、签名结果、刷新时间、文件摘要和日志错误类别。

## RETIRED -> ACTIVE 受控回滚

只有新 Key 导致签发、验签或运行时不可用时，才允许回滚到 `RETIRED` Key：

1. 审批人确认故障证据、影响范围、回滚目标和终止条件。
2. 确认旧 Key 的私钥文件在所有节点仍存在且摘要匹配；`RETIRED` Provider 会读取该文件并只输出 public JWK，因此文件不能提前删除。
3. 平台管理员对旧 `RETIRED` Key 执行激活，原因码必须以 `ROLLBACK_` 开头，例如 `ROLLBACK_ACTIVATION_FAILED_<ticket>`。
4. 事务会把当前 `ACTIVE` Key 退役，并把旧 Key 恢复为 `ACTIVE`。
5. 按多节点流程统一刷新或重启，验证 token 使用旧 `kid`、JWKS 中旧 Key 为 `ACTIVE`、新 Key 为 `RETIRED`。
6. 若故障由新私钥文件分发不完整导致，优先修复文件一致性；仅回滚状态不能修复缺失文件。

`ROLLBACK_` 原因码不能用于常规轮换、测试好奇或无审批操作。回滚后再次轮换仍需新变更单。

## 撤销

撤销是显式终止 Key 公开输出，只允许 `PUBLISHED` 和 `RETIRED`：

- `PUBLISHED -> REVOKED`：用于从未激活的 Key 发布错误、输入错误或不再需要的预置 Key，风险最低。
- `RETIRED -> REVOKED`：必须在所有节点刷新、重叠期验证完成且不再需要公开验签后执行。撤销后 JWKS 不再输出该 Key，仍依赖它的旧 token 可能无法验证。
- `ACTIVE -> REVOKED`：当前设计明确禁止。疑似当前 Key 泄露时，先在维护窗口发布并激活替换 Key，使旧 Key 自动进入 `RETIRED`，再按事件响应流程撤销。

撤销疑似泄露 Key 时，同时执行事件响应：吊销相关 token、检查审计日志、轮换依赖凭据、保留证据并通知依赖方。不要仅依赖 `REVOKED` 状态替代完整事件响应。

## 启动与刷新故障处理

| 现象 | 处理 |
| --- | --- |
| managed mode 启动失败：无 root | 配置绝对受限 root 后重启；不能改成 classpath 或相对路径 |
| 启动失败：没有 ACTIVE | 在 managed mode 关闭的维护实例完成发布和激活，或临时回退旧模式修复；确认后再启用 |
| 启动 / 刷新失败：文件缺失 | 从受控备份或分发源恢复字节一致文件；`RETIRED` 文件缺失同样会导致加载失败 |
| 启动 / 刷新失败：digest mismatch | 恢复原文件，不允许修改数据库摘要迁就当前文件 |
| 启动 / 刷新失败：metadata mismatch | 核对 `kid`、`kty`、`alg` 和私有性；必要时在审批后撤销错误 `PUBLISHED` Key 并重新发布新 `kid` |
| 启动 / 刷新失败：classpath / 相对路径 / 越界 | 修正为受限根目录内绝对路径；这可能是数据或配置被误改的安全事件 |
| after-commit refresh failure | 数据库状态已提交，管理请求仍返回 200；响应体 `runtimeRefresh.refreshed=false` 并携带稳定错误类型，运行时保留最后一次有效快照（0006 第 5.4 节收口）。处理：对本节点调用 runtime-refresh 或等定时收敛重试；全节点失败时封锁签发流量，确认 DB 终态与全节点文件后统一重启 / 刷新 |

after-commit 刷新失败不改变业务结果（0006 第 5.4 节裁决 B：管理请求返回 200，失败细节在响应体 `runtimeRefresh` 字段）：激活请求重放会因目标已变为 `ACTIVE` 或版本变化被拒绝。处理目标是让所有节点加载同一已提交状态——对本节点调用 `runtime-refresh`、依赖定时收敛器重试，或统一重启 / 刷新；如需反向状态，必须走受控回滚流程。

2026-12-10 0006 P1 交付后：新增手动收敛端点 `POST /admin/platform/signing-keys/runtime-refresh`（platform:admin，返回 refreshed/activeKid/keyCount/lastRefreshError，managed=false 返回 refreshed=false 而非 500），以及可选的定时收敛器 `spark.iam.authorization-server.signing-key.refresh.enabled=true`（默认关闭；开启后每 interval-millis 比较库内变更令牌，令牌变化时刷新本节点快照，失败保留旧快照并在下一轮重试）。收敛器灰度开启前，节点是否已刷新仍只能通过 runtime-refresh 调用、重启编排、JWKS / 签名验证和运维日志确认；不能假设数据库状态即时生效。

## 孤立私钥文件处理

`publish` 顺序是先写入受限文件，再保存元数据和审计。若数据库插入或 Outbox 写入失败，事务回滚，但文件会保留：

1. 应用不会自动删除该文件，避免删除并发重试或恢复流程仍可能使用的材料。
2. 平台列表没有对应记录时，先按变更单确认发布请求失败时间和 `kid`。
3. DBA 用 issuer 和 key_id 查询 `sys_iam_sign_key`，确认没有元数据；查询结果不得外传 private_key_location。
4. 由 Key 保管人和审批人确认后，按环境敏感文件删除流程处理该孤立文件，并记录删除证据。
5. 重试发布优先使用新的 `kid` 和新的私钥材料。若必须复用同一 `kid`，只有在孤立文件被审批删除且密钥保管人确认材料未泄露时才允许。

数据库中存在元数据但文件缺失时，不属于孤立文件清理场景，必须按文件缺失故障恢复。

## 审计 Outbox 检查

生产必须保持 `spark-iam.security-audit.enabled=true`。关闭该开关时生命周期状态仍会变化，但不会生成可靠 Outbox 事件，不满足本文的生产操作前提。

每次变更后按时间窗口和 correlation 检查 `sys_iam_audit_outbox`：

- `publish`：一条 `SIGNING_KEY_STATE_CHANGED`，`KEY_STATE_PREVIOUS` 为空，`KEY_STATE_CURRENT=PUBLISHED`。
- 新 Key 激活：两条事件，旧 `ACTIVE -> RETIRED` 与新 `PUBLISHED -> ACTIVE`。
- 回滚激活：两条事件，当前 `ACTIVE -> RETIRED` 与目标 `RETIRED -> ACTIVE`，原因码均以 `ROLLBACK_` 开头。
- 撤销：一条目标前置状态到 `REVOKED` 的事件。

事件字段只允许 `KEY_ID`、`KEY_ALGORITHM`、`KEY_STATE_PREVIOUS`、`KEY_STATE_CURRENT`、`REASON_CODE` 以及 opaque actor / correlation。发现文件路径、JWK、私钥参数、KMS / Vault 凭据或其他秘密时，立即按数据泄漏事件处理。

Outbox 写入失败会回滚生命周期状态。若管理页面返回状态失败，先确认数据库状态没有变化，再排查数据库和审计链路；不要绕过后端直接改表。投递失败只影响审计发送，应按既有 Outbox 重试 / 死信流程处理，不能修改签名密钥状态。

## 回退旧 jwks.json 模式

仅当受管 Provider 无法在可接受窗口恢复时，才回退旧模式：

1. 变更审批人确认回退影响，特别是已由 managed `ACTIVE` Key 签发的 token 是否仍需验签。
2. 所有节点设置 `apollo.authorization-server.signing-key.managed.enabled=false`，并保留已验证的 `apollo.authorization-server.signing-key.jwk-set-file` 配置。
3. 重启所有授权服务器节点，确认没有混用 managed Provider 与旧文件 Provider。
4. 验证旧 Key 签发、JWKS 输出和依赖方验签。
5. 若旧 `jwks.json` 不包含 managed Key 公钥，依赖方可能无法验证既有 managed token；需要接受重新登录 / 刷新，或先在受控流程中确保旧模式资源包含所需 public JWK。
6. 修复根因后重新走首次启用检查，不能只改开关。

数据库中的受管 Key 元数据和审计记录必须保留，不能为回退而删除。

## 环境验收证据清单

| 项 | 必须记录 | 状态 |
| --- | --- | --- |
| MySQL DDL | 数据库版本、脚本 SHA-256、表结构、唯一约束、无私有参数列、事务回滚结果 | 待环境执行 |
| KingbaseES DDL | 数据库版本、脚本 SHA-256、表结构、唯一约束、无私有参数列、事务回滚结果 | 待环境执行 |
| 并发竞争 | 两个激活同时执行的最终状态、条件更新行数、`active_key_marker` 唯一冲突与审计事件 | 待环境执行 |
| 双节点轮换 | 每节点文件摘要、激活前后 JWKS `kid`、新 / 旧 token 验签、刷新时间和失败窗口处理 | 待环境执行 |
| after-commit 刷新失败 | 注入方式、数据库终态、各节点快照、错误类型、恢复步骤 | 待环境执行 |
| RBAC / 会话边界 | 平台管理员成功证据；普通租户管理员、租户用户、无会话和 client credentials 拒绝证据 | 待环境执行 |
| 审计投递 | 事件字段、幂等、重试、死信告警和字段泄漏检查 | 待环境执行 |
| 回退演练 | 旧模式开关、全节点重启、旧 Key 验签、managed 元数据保留证据 | 待环境执行 |

以上证据未全部归档前，不将本能力标记为生产验收完成。