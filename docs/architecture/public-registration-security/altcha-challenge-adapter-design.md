# ALTCHA 人机挑战适配器设计（047 R2 挑战供应商）

- 日期：2026-10-23。
- 状态：**后端已实施并本地验证（2026-10-23，见 §7）**；前端求解器与真实 Redis/浏览器 E2E、目标环境验收未完成。
- 选型决定：用户于 2026-10-23 确认采用 **ALTCHA（自托管 PoW）** 作为公开账号人机挑战接入方案；联网环境的商业行为式供应商（极验/易盾等）不再作为本阶段前置，可在同一端口上以后续适配器并列接入。
- 时序图：[docs/diagrams/altcha-challenge-sequence-20261023.drawio](../../diagrams/process/registration/altcha-challenge/altcha-challenge-sequence-20261023.svg)（同名 PNG/SVG 已导出）。
- 上游计划：[047 公开注册、验证码与密码重置安全实施计划](../../implementation-plans/047-public-registration-security-plan-20261019.md)。

## 1. 选型理由与约束

| 项 | 结论 |
| --- | --- |
| 部署形态 | 现存无互联网/无域名/堡垒机访问环境；ALTCHA 校验全程在本机完成（HMAC 验签 + KDF 重算），无任何第三方调用，适配隔离部署 |
| 供应链 | 官方 Java 库 `org.altcha:altcha` 要求 Java 17+，宿主基线为 Java 8，**不引入该依赖**；在宿主内自实现 ALTCHA v2 wire 协议（算法仅为 HMAC-SHA256 与 PBKDF2WithHmacSHA256/迭代 SHA-256，均为 JDK 内置），协议要点用固定测试向量锁定 |
| 防护定位 | PoW 只能防批量脚本与抬高攻击成本，不承诺识别高级定向流量；匿名入口的多维预算（047 §6）仍是主要防线，挑战是预算之前的第二道门槛 |
| 领域归属 | 不新增子领域或包树；适配器放在 `principal` 现有 `infrastructure/adapter`，端口扩展在现有 `application/port`，遵循 047 §7 与 040 收敛约束 |

## 2. ALTCHA v2 协议要点（自实现范围）

1. **签发**：服务端生成 `salt`（SecureRandom）与 `data`（本设计固定的绑定元数据 JSON），按算法 `SHA-256`（迭代次数=cost）或 `PBKDF2`（迭代次数=cost）约定派生目标：求解者需找到计数器 `number` 使 `KDF(salt, number)` 输出满足难度前缀；挑战 JSON 含 `algorithm、challenge、maxnumber、salt、signature、expiresAt`，`signature = HMAC-SHA256(secret, 规范化挑战字段)`，secret 由服务端持有。
2. **求解**（浏览器 Widget 本地完成）：暴力递增 `number` 直至满足前缀；Widget 静态资源**本地托管**（无 CDN 依赖），隔离环境可用。
3. **校验**（服务端，全部本地）：解析 base64 应答 → 验 HMAC 签名（防篡改）→ 验过期（服务端 Clock）→ 以应答 `number` 重算 KDF 比对 `challenge`（防伪造）→ 比对 `data` 绑定 → Redis SET NX 一次性消费（防重放）。任一步失败返回拒绝，不区分对外原因。
4. 密钥仅存在服务端；应答不含密码、验证码、Token 或原始协议正文，审计不记录应答原文（047 §4 既有约束）。

## 3. 宿主集成设计

### 3.1 端口扩展（`principal/application/port`）

现有 `PublicAccountChallengeVerifier` 只含 `available()/verify(...)`，缺签发侧。扩展同一端口，不新建端口类型：

```java
/** 签发绑定当前流程与动作的挑战；未配置真实供应商时不可用。 */
ChallengeIssue issue(String tenant, String purpose, String flowId, String action);
```

- 返回值 `ChallengeIssue` 为端口级不可变值对象（挑战 JSON 与过期秒数），放在 `application/model`，供 `start` 响应内联下发。
- `verify(...)` 语义不变：`tenant/purpose/flowId/action` 由权威流程提供，浏览器只提交不可信 `response`。

### 3.2 适配器与装配（`principal/infrastructure/adapter`）

- 新增 `AltchaPublicAccountChallengeVerifier`：实现签发与校验；`available()` 仅在配置显式启用且密钥解析成功时为真。
- 装配关系：`spark.iam.public-account.challenge.altcha.enabled=true` 时注册 ALTCHA 适配器并取代 `UnavailablePublicAccountChallengeVerifier`（`@Conditional` 由配置类派生，遵循配置绑定约束）；默认与缺配置、缺密钥、解析异常一律回落默认拒绝适配器，**不提供降级放行**。
- 既有 `start` 响应已暴露 `deliveryAvailable`；挑战启用后响应新增 `challenge` 字段（可为空），**不新增公共路由**，维持 `/{tenant}/registration` 现有入口与 047「start 唯一初始化」约束。

### 3.3 绑定与一次性消费

- `data` 绑定四元组 `tenant/purpose/flowId/action`（规范 JSON，签入 HMAC）。校验时由权威状态逐项比对，浏览器声明不参与判定；注册票据不能过重置门槛，反向同样拒绝。
- 重放防护：Redis `SET NX EX(key=challengeId, TTL=过期+余量)`；键使用流程同一 hash tag（Redis Cluster 单槽），Redis 不可用或脚本结果未知时拒绝执行（沿用 047 R1 fail-closed 语义）。
- 重试换发：挑战校验失败原子消耗该次应答；`start` 可重复调用换发新挑战（幂等读权威状态），失败预算与硬 TTL 不因换发清零或续命（047 §5 既有约束）。

### 3.4 密钥与配置

- 安全密钥用途已冻结为既有七类 `SecurityKeyPurpose`（不新增根密钥、派生子密钥或用途），且无一具备「公开挑战签名」语义，因此 **HMAC secret 经部署配置（Nacos）下发**，与 `NacosSocialLoginSecretStore` 先例一致；配置绑定 `spark.iam.public-account.challenge.altcha.secret`，不进入代码与日志。适配器构造时强制密钥不少于 32 字节，显式启用但缺密钥或参数非法时**启动失败**，不留降级放行。
- 配置类 `PublicAccountChallengeProperties`（`spark.iam.public-account.challenge.altcha.*`：`enabled`、`secret`、`maxnumber`、`expires-in-seconds`），落在 `principal/infrastructure/config`，默认值定义在字段上并补绑定测试；`maxnumber` 默认 200000（R5 实测校准；1e6 为可配置加强档），`expires-in-seconds` 初始 120，实施基准实测后校准（见 §5）。

### 3.5 前端集成（外部仓库联动项）

- **不引入 ALTCHA 官方 widget 静态资产**：注册/重置页自带轻量 PoW 求解器（WebCrypto SHA-256，约数十行脚本），求解格式由本协议定义为 `hex(SHA-256(salt + ":" + number))`，`number ∈ [0, maxnumber]`；这消除了对第三方前端资产的供应链依赖，隔离环境供应链更干净，挑战 JSON 与应答格式完全自主可控。
- 挑战经 `start`/`resetStart` 响应的 `challenge.payload` 字段注入（另含 `challenge.expiresIn` 与 `challengeRequired` 标志位），**不新增公共路由**，维持 `/{tenant}/registration` 现有入口与 047「start 唯一初始化」约束。
- 应答经既有 DTO 的 `challengeResponse` 字段提交（Base64 编码的挑战 JSON 追加 `number`），无 DTO 变更；前端不得自行声明挑战通过状态（047 R4 既有约束）。
- `spark-user-web`/`apollo-user-web` 侧改动单独登记验收，不并入本仓完成度。

## 4. 错误与审计语义

- 对外错误保持 047 既有稳定错误码与 `Retry-After` 语义；挑战失败与供应商未配置对外不可区分，内部区分并告警。
- 审计记录动作、结果分类（签名失败/过期/重放/绑定不符/解题错误/依赖不可用）、流程与租户标识；不记录应答原文与挑战密钥。
- 挑战组件不可用不拖慢登录主链路之外的行为：公开入口依赖挑战的动作为 fail-closed 拒绝，不静默放行。

## 5. 测试与验收计划

| 层 | 覆盖 |
| --- | --- |
| 协议单元 | 官方测试向量（签发/校验往返）、篡改任一字段拒签、过期边界（服务端 Clock 注入）、cost 边界 |
| 端口矩阵 | 租户/用途/flowId/action 交叉绑定：跨用途、跨流程、跨租户均拒绝；重放第二次 NX 失败；并发同答仅一次通过 |
| 装配 | 默认拒绝装配、显式启用装配、缺密钥启动失败或不可用、配置绑定测试（真实配置源） |
| 故障注入 | Redis 停机/超时/脚本未知值：拒绝且不计发送预算、不伪装成功；恢复后正常 |
| 本地 E2E | 门控用例：真浏览器 Widget 求解 → 注册/重置发码闭环；隔离环境（断网）回归可用性 |

性能预算（2026-10-24 R5 实测校准）：服务端 issue/verify 实测均 <100µs（预算 50ms）；浏览器端同引擎持续吞吐约 8 万 digest/s，1e6 全空间最坏 ≈8s、期望 ≈4s（桌面），**据此默认 `maxnumber` 校准为 200000**（桌面最坏 ≈1.6s、期望 ≈0.8s，低端设备期望 ≈3-5s）；1e6/1e7 为可配置加强档，启用需重新评估低端体验。实测数据作为启用门槛证据，不宣称生产容量。

## 6. 实施顺序与边界

1. 端口扩展 + 值对象 + 装配骨架（默认拒绝不变，测试先行）。
2. ALTCHA v2 自实现（签发/校验 + 向量测试），接 Redis 一次性消费。
3. `start` 响应内联挑战 + 错误分类 + 审计。
4. 前端轻量求解器联动（外部仓库）+ 门控 E2E。
5. R2 收尾项并入 047 验证记录；R5/R6 仍按原计划在目标环境验收。

不在本设计范围：真实邮件/短信投递供应商（仍关闭）、Sentinel/ALTCHA Cloud 托管服务（明确不用）、商业行为式供应商适配器（同一端口后续并列评估）。

## 7. 实施记录（2026-10-23，2026-10-24 更新）

- 已交付：`PublicAccountChallengeVerifier` 端口新增 `issue(...)` 与 `PublicAccountChallengeVO`；`AltchaChallengeProtocol`（HMAC 规范化签名、服务端 Clock 过期、绑定比对、`hex(SHA-256(salt+":"+number))` 求解核验、4096 字符报文上限、maxnumber 上限 10^9）；`AltchaPublicAccountChallengeVerifier`（Redis SET NX 一次性消费、重放/依赖故障/校验失败一律拒绝并记分类日志）；`PublicAccountChallengeProperties` + `PublicAccountChallengeConfiguration`（`enabled=true` 才装配为主实现，缺密钥启动失败）；`start`/`resetStart` 响应内联 `challenge`/`challengeRequired`。
- 测试：协议向量 10 项（往返、双实例无状态、篡改、绑定不符、过期、错解、畸形、构造校验、唯一性与绑定回读、issue/verify 耗时预算）、适配器 7 项（首次消费/重放、绑定前置拒绝、Redis 故障与空结果 fail-closed、畸形、签发）、装配 3 项（默认拒绝、缺密钥启动失败、启用后主实现）、service 内联 4 项；另有门控 E2E `PublicAccountAltchaLocalE2ETest`（`SPARK_PUBLIC_ALTCHA_E2E=true`，真实 Redis 全链路七段断言，待本机环境可用后执行）。
- 前端（spark-user-web，2026-10-24）：`public-account-challenge.ts` 轻量求解器（WebCrypto SHA-256 分块并行搜索）+ `public-account-flow.ts` 自动求解接入，页面零改动；挑战提交即视为消费、失败不重放，重试先恢复许可再 start 换发新挑战，服务端未启用时旧路径不变。vitest 19 项与 `vue-tsc` 通过。
- 未完成：真实 Redis/浏览器门控 E2E 执行（环境就绪后跑 `SPARK_PUBLIC_ALTCHA_E2E=true`）、低端机型求解耗时实测（R5）、目标环境验收。真实投递与挑战开关默认保持关闭。
