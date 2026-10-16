# SparkIAM 双仓库总体实施方案（2026-10-15）

> 状态：**执行计划，基于 2026-10-15 当前代码与文档回填状态立稿**。  
> 范围：仅 `spark-iam` 与 `spark-iam-server` 两个仓库。  
> 权威落点：`spark-iam-server/docs/implementation-plans/`；涉及框架变更时先改 `spark-iam`，由
> `spark-iam-server` 消费新版本。  
> **范围例外**：`oss.register: none` 纳入本方案，其框架侧落点是相邻独立仓库
> `sparkzxl-framework/sparkzxl-oss`；本方案同时包含 `spark-iam-server` 消费侧配置、测试与验收。
> 不包含：`apollo-iam-server`、`apollo-user-center`、`spark-user-web` 等宿主或前端仓库的实施任务；
> 仅在本方案中保留必要的接口边界与消费前提。  

**范围守卫**：常规任务只允许出现在 `spark-iam` 与 `spark-iam-server`；`oss.register: none`
额外包含 `sparkzxl-oss` 框架侧落点，作为 `spark-iam-server` 的直接上游依赖。其他仓库的改造仍只列入“外部依赖”。

## 1. 当前基线

### 1.1 `spark-iam`

已完成并提交：

- PAR 客户端能力：`OAuth2ParClient`、`OAuth2ParRequest/Response`、`OAuth2ClientAuthenticator`、
  `OAuth2ClientRegistration.parEndpoint/requirePar`、OIDC Discovery 两字段；
- 内省框架端口 `TokenIntrospectionScopePolicy`、默认同 client 策略、Boot2/Boot3 自动配置注入；
- 内省扩展字段端口 `TokenIntrospectionFieldContributor`、`authorized_resource` 契约收敛；
- 协议客户端 / Web 边界 / Redis 序列化安全收敛阶段 0–7 的代码、测试和指标桥接；
- Prompt 语义、交互恢复、SSO 复用证据继承；
- Flow 终态 B 的框架核心与 Flow 契约收敛 P0–P2；
- Java 21 / Boot3 兼容线的 Phase 0–7 主要代码。

仍待完成：

- Introspection / revocation 客户端；
- PAR 客户端接入 BFF 的最后一公里；
- 响应契约收敛阶段 0–6；
- Flow B2.1 / B3 的剩余项；
- WebAuthn 产品化剩余项；
- 敏感操作确认 / 自适应认证的宿主编排与审计；
- Boot3 Phase 7 的真实环境验收和矩阵脚本。

### 1.2 `spark-iam-server`

已完成并提交：

- Apollo 宿主内省范围策略、限流、审计、扩展字段贡献，默认关闭；
- Administration SDK 标准收敛：死代码清理、令牌面退役、揭示面改服务端派生、
  `InvocationContext` 绑定下沉、Dubbo 错误码集中注册和运行时契约；
- 数据保护 adapter 阶段 1–7 的主要代码能力，含双实例租约接管、一键任务、暂停恢复和回滚演练；
- Passkey 与附加验证的主要实现代码；
- 多前端落点、租户认证边界、OIDC exit 的本地实现与本地演练；
- 开发环境已由用户确认完成发布；`master` 工作区当前仅保留文档回填改动。

仍待完成：

- PAR 宿主 S0–S8；
- 受信内省 T4 / T5 / T7 / T8；
- 协议面能力与 Token 受众绑定 P1–P4；
- `oss.register: none` 的框架侧发布、消费侧配置迁移和 dev Nacos 清理；
- 响应契约、Flow、Boot3、WebAuthn、安全审计留存、企业退役等收尾；
- 目标环境生产验收、多实例、真机、性能和回滚（按生产阶段延后）；
- 新消费方准入：`apollo-platform-server` 准入已确认（2026-10-15），非揭示面无需 provider 登记；
  揭示面登记与审计面收口见 §10.10；
- `platform-web` 尚未交付。

## 2. 目标与完成定义

### 2.1 目标

1. `spark-iam` 提供完整、可复用的 OAuth2 / OIDC 客户端能力，并保持 Boot2 / Boot3 双线一致。
2. `spark-iam-server` 提供标准 PAR 宿主、受信内省、稳定 issuer 协议面和明确的 Token audience 边界。
3. 协议面公开、资源受众绑定、受信内省和 Apollo 投影之间的职责不再混用。
4. 已经实现的本地能力完成目标环境验收，或明确标注为未验收而不再伪装为待实现。
5. 在 `spark-iam` 与 `spark-iam-server` 两仓库内形成可发布、可回滚、可审计的版本序列。

### 2.2 完成定义

- 两个仓库均可独立构建、测试和出包；
- 协议主线的负向矩阵在 SparkIAM 宿主层全部通过；
- 所有默认关闭能力均保留单点回滚路径；
- 已发布到开发环境的能力有对应的发布记录、SQL/Nacos 版本和验证证据；
- 目标环境未完成的项在计划中保留为显式未验收，不混入“已实现”状态。

## 3. 工作流与任务分解

### WS0 接入 profile 设计（P0）

| ID | 任务 | 状态 | 交付物 | 验收 |
| --- | --- | --- | --- | --- |
| SP0-1 | `sys_application.app_id` 扩展表设计 | Step 1 代码/单测完成；MySQL 0008/0009 已准备、未执行 | `sys_application_protocol_profile` 字段、默认值、版本、启停 | 存量应用默认 `apollo-projected`；非法配置 fail-closed |
| SP0-2 | 三种 profile 语义冻结 | 已定；严格类型与失败关闭查询已实现 | `apollo-projected`、`standard-jwt-oidc`、`introspection-only` 契约 | 每个 appId 只能命中一个 profile；`standard-jwt-oidc` 显式登记 |
| SP0-3 | 应用绑定、client policy、resource/audience 职责边界 | 数据基础/只读契约完成；运行期贯通见 SP4-2 | `sys_application_resource_binding`；client policy 只保留 client 级协议策略 | 不复制第二套绑定事实 |
| SP0-4 | 管理面契约、缓存与失效设计 | Step 1 已有契约草案、无缓存读取；CRUD 与启动校验待 Step 10 | 管理 API、版本/失效策略 | 变更可审计、可回滚 |

### WS1 `spark-iam` 协议客户端能力收尾

| ID | 任务 | 状态 | 交付物 | 验收 |
| --- | --- | --- | --- | --- |
| SP1-1 | 实现 `OAuth2IntrospectionClient` | Step 2 代码/双线测试完成，未提交/发布；见 [交付记录](spark-iam-step2-introspection-client-20261016.md) | 接口、请求/响应模型、错误映射、测试 | RFC 7662 契约通过；不依赖服务端类型 |
| SP1-2 | 实现 `OAuth2RevocationClient` | Step 3 代码/双线测试完成，未提交/发布；见 [交付记录](spark-iam-step3-revocation-client-20261016.md) | 接口、请求/响应模型、错误映射、测试 | RFC 7009 契约通过；未知 token 撤销返回成功语义 |
| SP1-3 | 完成 PAR / introspection / revocation 文档与样例 | 部分完成 | 接入文档、示例、错误说明 | 可被 SDK 直接组合；示例可编译 |
| SP1-4 | 第一方 BFF 复用框架客户端 | Step 8 完成：框架只保留一处授权 URL 构造（`OAuth2AuthorizationUrlBuilder`，含 PAR 模式），BFF core 经渲染端口复用；见 [交付记录](spark-iam-step8-bff-par-20261016.md) | `BffLoginCoordinator` 改走 PAR；BFF 接入客户端凭据；Boot2/Boot3 对称 | 两线 BFF 模块测试通过；框架内无第二处 URL 构造 |
| SP1-5 | 对上述能力补跨线契约测试 | 待开始 | Boot2/Boot3 对称测试 | 同源字段、错误模型和超时边界一致 |

### WS2 `spark-iam-server` PAR 宿主

| ID | 任务 | 状态 | 交付物 | 验收 |
| --- | --- | --- | --- | --- |
| SP2-0 | `request_uri` 与 `recovery_token` 共存状态机 | Step 4 逻辑契约已冻结；[状态机与接口草案](par-recovery-r07-contract-step4-20261016.md)；运行期切换待 Step 5～8 | 交互状态机更新、ADR/补充说明 | 按 §10.1 冻结后才进入实现 |
| SP2-1 | `request_uri` 存储与生命周期 | Step 5 本地代码及两线测试完成；未接端点/发布 | Store、TTL、一次性消费、重放控制；见 [交付记录](spark-iam-step5-par-storage-20261016.md) | 真实临时 Redis 并发、过期、重放、跨 client/tenant 测试通过；Cluster/Sentinel 运行验收未执行 |
| SP2-2 | `POST /oauth/par` | Step 6 框架侧完成（端点/认证/校验/错误契约），宿主接线待 Step 7；见 [交付记录](spark-iam-step6-par-endpoint-20261016.md) | Controller、客户端认证、错误契约 | 两线 15+15 项正向/负向矩阵通过；宿主未开端点 |
| SP2-3 | `/oauth/authorize` 消费 `request_uri` | Step 7 框架侧完成（解析/原子消费/参数严格性/恢复 lineage 继承），宿主接线待 Step 8；见 [交付记录](spark-iam-step7-authorize-consumption-20261016.md) | 参数解析、交互衔接 | 两线各 8 项端到端矩阵通过（含重放/过期/跨绑定/存储故障）；宿主未开端点 |
| SP2-4 | Discovery 元数据 | Step 6 完成框架侧字段与条件发布；AS 级强制开启被启动期拒绝；见 [交付记录](spark-iam-step6-par-endpoint-20261016.md) | PAR endpoint 与 require 字段 | 两线共用 golden 向量 `discovery-par-enabled`；未注册时不发布 |
| SP2-5 | interaction / Consent / MFA / Recovery 衔接 | Step 7 完成框架侧衔接：快照作为唯一参数来源、页面解析用已验证请求、PAR lineage 继承 `recovery_attempt`；见 [交付记录](spark-iam-step7-authorize-consumption-20261016.md) | 页面落点与恢复链回归 | 既有 Consent/Flow/编排/golden 测试全部通过，无回归 |
| SP2-6 | 审计、指标、灰度开关 | 待开始 | 事件、计数器、开关 | 可区分签发、消费、过期、拒绝原因 |
| SP2-7 | 客户端级 PAR 强制登记 | 待开始 | `sys_application_client_policy` 新列、CRUD、快照组装 | 缺行回落 `false`；按 client 分级生效 |
| SP2-8 | `spark-iam-server` 自己的 BFF 走 PAR | Step 8 完成：`user-web-bff` 登录与恢复链经 PAR（`client_secret_post`），浏览器只带 `client_id` + `request_uri`；生产强制共享存储；见 [交付记录](spark-iam-step8-bff-par-20261016.md) | `user-web-bff` 走 PAR；其他宿主按契约接入（外部依赖） | 宿主 reactor 1806 项通过；多实例/回调/过期/重放见交付记录 |

#### WS2.BFF 第一方 BFF PAR 专项设计

本专项覆盖 `spark-iam-server/user-web-bff`，与框架侧 SP1-4 一次性交付。

| 约束 | 设计 |
| --- | --- |
| 客户端身份 | BFF 是 confidential client，必须使用独立客户端凭据；不得复用 introspection client 或浏览器可见凭据 |
| 认证方式 | 第一版固定 `client_secret_post`；`private_key_jwt` / mTLS 后续另开升级 |
| 本地事务 | state、nonce、PKCE verifier、return path、CSRF 标记必须先写入服务端事务存储，且一次性消费 |
| 共享存储 | 生产强制使用 Redis；无 Redis 时启动失败，不得回落到 `InMemoryBff*Store` |
| PAR 发起 | 使用 `OAuth2ParClient` + `OAuth2ClientRegistration`，直接调用 issuer 的 PAR 端点；不经过 BFF 自己的 `/oauth/par` HTTP 入口 |
| 浏览器跳转 | `/oauth/authorize` 只携带 `client_id` + `request_uri`；secret、PKCE verifier、nonce 和事务详情不得进入浏览器 |
| 回调 | 校验本地事务、state、code 和 client_id；再兑换 token、建立 BFF 会话、一次性消费事务 |
| `request_uri` TTL | 只要求覆盖到 `/authorize` 接收请求；用户登录、MFA 和 Consent 的耗时由 interaction 状态管理，不受 `request_uri` TTL 影响 |
| 交互恢复 | 带 `recovery_token` 重启时重新走 PAR，生成新的 state / nonce / PKCE，将 `recovery_token` 作为 PAR 扩展参数提交并在 PAR 阶段绑定、消费；浏览器到 `/authorize` 仅携带 `client_id` + 新 `request_uri`，不携带 `recovery_token`（见 §10.1） |
| 多实例 | BFF 事务和恢复记录必须走共享存储；不得依赖单实例内存；重复回调、并发恢复和实例切换要有幂等/CAS 测试 |
| 灰度顺序 | 先按客户端级 `requirePushedAuthorizationRequests=false` 过渡；BFF 完成后逐个打开；两个 BFF 均完成后才评估 AS 级强制 |
| 错误与回退 | PAR 4xx / issuer 不可达时不得静默回落裸 `authorize`；失败保留受控异常页和原生 OAuth 错误 |

BFF 专项验收最低要求：

1. Boot2 / Boot3 两线的 PAR 请求和回调回归；
2. `request_uri` 过期、重放、跨 client 和跨实例场景；
3. 登录、MFA、Consent 和 prompt 组合不回归；
4. `recovery_token` 与 PAR 共存的恢复链通过；
5. 关闭裸 `authorize` 后本仓 BFF 登录链路仍通过。

### WS3 受信内部内省收尾

| ID | 任务 | 状态 | 交付物 | 验收 |
| --- | --- | --- | --- | --- |
| SP3-1 | 登记专用 introspection client | Step 9 交付登记说明与只读校验脚本（`0010-introspection-client-verify-mysql.sql`，manifest 登记为 MANUAL）；**dev 环境实登记待运维执行**；见 [交付记录](spark-iam-step9-trusted-introspection-20261016.md) | 独立 confidential client + 凭据 | 登记清单已冻结；不复用 BFF client；`trusted-callers` 显式登记 |
| SP3-2 | 本仓 `trusted-callers` / 配置契约和 `sub` 解析 | Step 9 完成本仓配置契约、白名单与 `tenant_id` / `aud` 贡献（`sub` 由框架响应提供）并补宿主级契约测试；消费方配置由外部任务完成 | `spark-iam-server` 配置契约、调用方白名单；消费方配置由外部任务完成 | 受信调用方可在本仓配置；`client_id` / `tenant_id` / `scope` / `aud` / `sub` 已在端点契约测试中校验 |
| SP3-3 | 真实内省联调与负向矩阵 | Step 9 完成本地端点级矩阵（10 项，含逐字节一致性断言）；真实跨仓库联调待授权环境 | 证据记录 | 范围外、未知、过期、撤销 `200 + active:false`；认证失败 401；`Cache-Control: no-store` |
| SP3-4 | PAR 强制开关登记 | 与 SP2-7 合并 | 同上 | 与 SP2-7 一次性交付 |
| SP3-5 | BFF PAR 切换 | 与 SP2-8 合并 | 同上 | 与 SP2-8 一次性交付 |

### WS4 协议面能力与 Token 受众绑定

| ID | 任务 | 状态 | 交付物 | 验收 |
| --- | --- | --- | --- | --- |
| SP4-1 | issuer / capability 配置 | Step 10 增量 1 完成：框架 JWKS/Discovery 能力开关 + 宿主 `spark.iam.protocol-plane.*` 与启动校验；见 [交付记录](spark-iam-step10-protocol-plane-20261016.md) | `issuer`、`oauth-metadata`、`oidc-enabled`、`access-token-format`、`jwks-enabled`、`discovery-enabled`、`audience-policy` | 非法组合启动失败；Discovery/JWKS 与配置一致（两线 + 宿主测试通过） |
| SP4-2 | 服务端 resource 目录、app 绑定与 audience 贯通 | Step 10 增量 2–5 完成：绑定 → 快照 → 框架 `resourceIndicators`；`audience-policy` 在签发期生效；管理面读写 API（读：profile/目录分页/列表；写：资源 save/status、绑定 save/remove）已提供，写入用 `@OptLogRecord` 操作日志、不发审计事件；见 [交付记录](spark-iam-step10-protocol-plane-20261016.md) | `sys_api_resource`、`sys_application_resource_binding`、管理 API、`RegisteredClientSnapshot` 映射 `resourceIndicators`；`required-resource`、`default-audience` | 缺失/非法/未绑定 resource 均 `invalid_target`；前端只读服务端 API 不写死 resource；写入版本 CAS 且与运行期 fail-closed 规则同源 |
| SP4-3 | JWKS / Discovery 契约与轮换 | 部分完成 | 公钥-only、`jwks_uri`、`introspection_endpoint`、`kid` overlap | 契约测试通过；统一域名透明代理不改 issuer/JWK Set |
| SP4-4 | introspection aud/resource 策略 | Step 10 增量 7 完成：框架内省判定上下文 + 宿主 `caller-audience-match`（缺省关闭）；见 [交付记录](spark-iam-step10-protocol-plane-20261016.md) | 宿主策略增强或通用 authorization context 端口 | 受信 caller 按 aud/resource 放行（默认关闭）；范围外/未命中一律 inactive |
| SP4-5 | `introspection-only` profile 决策 | 已定：保留 JWT，禁止本地验签 | 不引入 opaque token；禁止本地验签 | 无业务需求时不引入第二 token 格式 |
| SP4-6 | 协议面负向矩阵 | 待开始 | dev 联调证据 | 所有关闭/缺失/不匹配路径符合契约 |

### WS5 既有收敛项闭环

| ID | 任务 | 状态 | 交付物 | 验收 |
| --- | --- | --- | --- | --- |
| SP5-1 | 响应契约收敛阶段 0–6 | 待执行 | 阶段 0 基线、策略装配、包边界、旁路清理、取值域、抽象精简 | 每阶段 golden 不变或按计划更新 |
| SP5-2 | 协议/Web 安全收敛真实环境验证 | 待环境 | Redis round-trip、跨节点、Provider 回调、慢响应/超大 body、压测/GC | 证据文档记录；不回退已收敛入口 |
| SP5-3 | Flow B2.1 / B3 剩余项 | 部分完成 | `mfa-strong` 统一判定、ACR/LoA 字段、组状态剩余接口 | 计划验收矩阵通过 |
| SP5-4 | Flow `action` 列退役 | 部分完成 | 目标库摘要重算、0036 删列、回滚演练 | 生产/预发 mismatch 为 0 |
| SP5-5 | Boot3 Phase 7 | 部分完成 | 浏览器联调、真实 Redis 双节点、JDK 矩阵、BOM/starter 验收 | 发布物可追溯 |

### WS6 能力硬化

| ID | 任务 | 状态 | 交付物 | 验收 |
| --- | --- | --- | --- | --- |
| SP6-1 | WebAuthn A3 / C3 / D1–D3 | 部分完成 | 非 Flow 上下文、attestation/AAGUID 审计、替换凭据、真实审计与指标 | 策略拒绝可解释，真实环境证据留档 |
| SP6-2 | 敏感操作确认宿主编排 | 部分完成 | 证据一次性消费、业务侧复核、审计 | 证据不能进入未验证执行链 |
| SP6-3 | 自适应认证宿主编排 | 部分完成 | 登录/ACR/附加验证组合策略 | allow / stepUp / enrollmentRequired / deny 均 fail-closed |

### WS7 宿主运维与发布收尾

| ID | 任务 | 状态 | 交付物 | 验收 |
| --- | --- | --- | --- | --- |
| SP7-1 | 数据保护 adapter 代码与本地/dev 收尾 | 部分完成 | 模式切换、任务、租约、回滚代码；生产环境验收延后 | 本地/dev 证据完备；生产阶段再验收 |
| SP7-2 | Security keyring 代码与本地/dev 收敛 | 部分完成 | dev/test 清理与 new-only 代码；生产材料发布延后 | BFF signer/verifier 同批；无旧格式读取 |
| SP7-3 | Administration SDK 揭示审计 DDL 语义收敛 | 待设计 | `gateway_caller` / `requester_caller` 迁移方案 | 方案冻结；目标库执行延后 |
| SP7-4 | 审计留存周期实施 | 待实现 | 清理任务、租约、管理端手动触发 | 不误删 `sys_login_log`，边界正确 |
| SP7-5 | Enterprise 功能面退役（本仓范围） | 决策已确认、执行待排期 | S0–S5 中属于 `spark-iam-server` 的宽功能面、写入面与守卫清理；仅保留 CA 认证链路；外部前端下线列为依赖 | 本仓不再承载企业 CRUD/读取/写入；CA 链路保留且有测试 |
| SP7-6 | OSS 运行侧验收（本仓范围） | 部分完成 | `spark-iam-server` 的运行时配置、快照运行时、桶检查、附件链和 fail-closed 验收 | 本仓运行侧证据完整；`register: none` 拆到 WS8 |

### WS8 `oss.register: none` 托管部署零静态配置

目标：在托管模式下允许 `oss.configs` 完全不存在，Nacos 不再出现静态存储位置或凭据字段；
不新增绕过 `requireConfigurationSnapshot()` 的路径。

| ID | 任务 | 状态 | 交付物 | 验收 |
| --- | --- | --- | --- | --- |
| SP8-0 | 方案 A / B / A+B 选型 | **已定稿：采用方案 A（2026-10-15）** | 决策记录、详细设计、执行顺序 | 方案 A 已定稿，待授权执行；B 不再作为主路径 |
| SP8-1 | `sparkzxl-oss` 框架侧 `register: none` | **已完成本地（2026-10-16）**；框架仓库未提交、未 deploy | `RegisterMode.NONE`、拒绝型 provider、starter 装配分支、core/starter 测试 | `register: none` 装配成功、`load()` 拒绝、列表为空；缺失 `register` 与 yaml 空 `configs` 仍 fail-fast；jdbc/file 不回归（oss 五模块 46 项全绿） |
| SP8-2 | `spark-iam-server` 消费侧配置迁移 | **已完成（代码/文档/依赖验证）**；dev Nacos 迁移待授权环境 | 指南含精确配置 diff、失败矩阵与回滚；新增宿主边界测试 | `OssSdkBoundaryTest`、`OssSnapshotRuntimeTest` 与宿主 reactor 全绿；`OssRegisterNoneContractTest` 守住“无第二套 factory” |
| SP8-3 | dev Nacos 清理与运行验收 | 待环境（需授权） | 删除静态存储/凭据占位；健康、beans、桶检查、附件链回归 | 变更前备份并记录 md5/Last-Modified；非授权环境不执行；不触碰生产 namespace |
| SP8-4 | 方案 B 过渡（仅在 A 未发布时） | **不启用** | 消费侧 `OssExecutorFactoryContext` + `@ConditionalOnMissingBean` | 方案 A 已在本地落地；宿主边界测试禁止再出现自建 factory |

### WS9 配置、使用步骤与机制图示交付

涉及配置或运行模式的能力，文档和图示属于交付物，不是可选项。每项至少包含：前置条件、服务端配置步骤、
管理面操作步骤、示例配置/API、预期结果、常见错误、fail-closed 行为和回滚步骤。

图示统一使用 `anthropic-diagram` 技能输出可编辑 `.drawio`；需要预览时同时提供 SVG/PNG。图中必须标明
系统边界、配置事实来源、数据/控制流和失败出口。

| ID | 文档/图示交付物 | 对应工作流 | 验收 |
| --- | --- | --- | --- |
| SP9-1 | 应用 profile + resource/audience 机制图与配置指南 | WS0 / WS4 | 说明资源目录、应用绑定、管理 API、快照、issuer 校验；前端不写死 resource；含新增/修改/停用步骤 |
| SP9-2 | PAR 宿主 + BFF 登录/恢复流程图与 Runbook | WS2 | 包含 BFF → PAR → `request_uri` → authorize → callback；恢复 token 走 PAR；含多实例、过期、重放和错误矩阵 |
| SP9-3 | 受信 introspection 机制图与配置指南 | WS3 | 说明专用 client、trusted-callers、host policy、扩展字段、消费方解析和 401/inactive 区别 |
| SP9-4 | 协议面能力决策图与配置样例 | WS4 | 说明 issuer/capability 放 Nacos、profile/resource 放数据库、密钥来源和启动期校验 |
| SP9-5 | `oss.register: none` 部署步骤、启动顺序图与回滚说明 | WS8 | 包含框架发布、依赖升级、Nacos 清理、health/beans/桶检查和方案 B 回退边界 |
| SP9-6 | 通用故障排查与错误码矩阵 | 全部 | 每个受控失败都有触发条件、对外表现、日志线索、处置和回滚 |

交付门禁：

1. 没有使用步骤、示例、错误说明和回滚说明的配置能力，不得标记完成；
2. 没有机制图/流程图的关键配置能力，不得进入目标环境发布；
3. 图中不得出现未定义配置项、隐式默认值或前端硬编码常量；
4. 文档中的配置键、默认值、数据库字段和实际代码必须保持一致。

WS9 交付状态（2026-10-16，Step 11 + Step 12）：SP9-1～SP9-6 已全部交付，入口在
[../guides/README.md](../guides/README.md)；SP9-5 随 Step 12 补齐。五张新增/修订机制图在
[../diagrams/](../diagrams/README.md)，均通过几何校验器（0 warning）并完成 PNG 目检。
交付记录：`spark-iam-step11-ws9-docs-and-diagrams-20261016.md`。

WS8 交付状态（2026-10-16，Step 12）：SP8-1 框架侧改动（纯加法）已落地并本地安装，SP8-2 的配置迁移、
验证与回滚已写成指南 [../guides/oss-register-none.md](../guides/oss-register-none.md)；SP8-3（dev Nacos 清理与重启验收）
与框架仓库提交/deploy 仍需单独授权，SP8-4 不启用。交付记录：`spark-iam-step12-oss-register-none-20261016.md`。

## 4. 阶段顺序

### 阶段 A：决策与冻结

1. R-07：按 §10.1 的建议方案冻结 `request_uri` 与 `recovery_token` 共存状态机。
2. P0：按 §10.2 完成基于 `sys_application.app_id` 的应用接入 profile 设计。
3. 按 §10.3 完成 Protocol plane 五项决策。
4. 按 §10.8 确认 `oss.register: none` 方案 A 定稿，并授权框架侧执行。
5. 冻结 PAR 宿主接口和错误语义。

### 阶段 B：协议主线实现

1. `spark-iam`：`OAuth2IntrospectionClient`、`OAuth2RevocationClient`、文档样例。
2. `spark-iam`：BFF 复用框架客户端。
3. `spark-iam-server`：PAR 宿主 S1–S8。
4. `spark-iam-server`：专用 introspection client、真实联调。

### 阶段 C：协议面与 audience 绑定

1. issuer / capability 配置。
2. resource-indicators 宿主映射与 audience 策略。
3. JWKS / Discovery 契约和轮换。
4. introspection audience/resource 策略。
5. 负向矩阵和目标环境联调。

### 阶段 D：收敛与硬化

1. 响应契约收敛阶段 0–6。
2. Flow B2.1 / B3 和 `action` 列退役。
3. Boot3 Phase 7。
4. WebAuthn、敏感操作、自适应认证剩余项。
5. WS9 的图示和运行说明随对应工作流完成，不后置到发布前补做。

### 阶段 E：发布与环境收尾

1. 数据保护 adapter、keyring、Admin SDK 契约与代码收尾。
2. 审计留存和企业退役的本仓范围。
3. 推进 WS8：框架 `register: none` 发布、消费侧配置迁移、dev Nacos 清理与本仓运行验收。
4. Kingbase、目标库脚本、真机、多实例和完整生产验收按 §10.6 / §10.7 延后到生产阶段，不作为当前实施门禁。
5. WS9 的部署 Runbook、流程图和排障矩阵在发布前完成最终核对。

## 5. 依赖关系

| 依赖 | 影响 |
| --- | --- |
| R-07 | 阻塞 PAR 宿主 S2–S5 |
| `spark-iam` F2/F3 | 阻塞 Apollo SDK 组合和 introspection 后续使用 |
| `spark-iam` F7 | 阻塞两个 BFF 的 PAR 切换 |
| BFF 客户端凭据 + 共享事务存储 | 阻塞 `user-web-bff` 的 PAR 切换和恢复链 |
| 专用 introspection client | 阻塞 T6 真实联调 |
| issuer capability 配置 | 阻塞 P2/P3 的最终契约冻结 |
| APP-PROFILE 设计（`sys_application.app_id` 扩展） | 阻塞 P0、P2、P5 的最终契约冻结 |
| Enterprise 写入职责 | 退役决策已确认；执行排期待定，不再阻塞方案评审 |
| ST1 门禁决策 | 按 §10.4 条件解锁，不再阻塞 ST1 开工 |
| Kingbase / 目标库脚本 | **当前不作门禁**；生产阶段再评估 |
| `platform-web` | 外部依赖，不阻塞本双仓库方案 |
| 新增消费方（`apollo-platform-server`）的准入 | 准入口径已冻结（§10.10）：非揭示面无需 provider 登记，揭示面需在 Nacos 登记 Dubbo 应用名；**不阻塞**本方案主线，但登记动作要在其接入前落地 |
| `sparkzxl-oss` `register: none` 版本 | 阻塞 SP8-2 / SP8-3；方案 B 可作为短期过渡但不长期保留 |

## 6. 验收与证据规则

1. 代码提交、单测通过、构建成功、目标环境执行、发布完成、真机验收分别记录，不能互相替代。
2. 协议负向矩阵必须包含：未走 PAR、`request_uri` 过期/重放/跨 client、audience 不匹配、
   内省认证失败、范围外 inactive、JWKS key rollover。
3. 默认关闭能力必须有单点回滚：开关关闭或白名单清空回到现状。
4. 进入生产环境时必须记录 SQL 版本、Nacos 配置版本、应用版本和回滚方式；当前阶段不把 Kingbase 或目标库脚本作为门禁。
5. 任何“已发布”结论都要能追溯到构建号、配置摘要或环境核对记录。

## 7. 风险与控制

| 风险 | 控制 |
| --- | --- |
| PAR 与恢复链互斥 | 先定 R-07，不并行硬改 |
| audience 收紧导致旧 token 失败 | 分 issuer/client 灰度，兼容期显式记录 |
| 内省放宽变成 token 扫描 | trusted caller + allow-list + 限流 + 审计 + inactive 不可区分 |
| JWKS/Discovery 按 caller 隐藏 | 固定为 issuer capability；不实现请求级 ACL |
| 密钥轮换导致资源服务失败 | overlap 窗口、`kid` miss 刷新、cache TTL 纳入验收 |
| Flow / Passkey / 审计迁移互相掩盖 | 分批维护窗口，逐项保留回滚 |
| 目标环境发布与本地测试混淆 | 所有环境证据分级，未验收项保持显式未完成 |

## 8. 当前不做

- 不在本方案中实现 `apollo-iam-server`、`apollo-user-center`、`spark-user-web` 的代码。
- 不把本地测试、单测或 Mock 结果写成目标环境验收。
- 不在没有业务需求时引入 opaque token 第二格式。
- 当前不实施 Kingbase 脚本或目标库迁移，不把目标库脚本作为当前实施或验收门禁。
- 当前不安排真机、多实例和生产性能验收；统一延后到生产准备阶段。
- 不扩展 `sparkzxl-oss` 的改造范围到数据面、SDK 或消费端之外的其他模块。

## 9. 标准验证命令

`spark-iam`：

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 1.8)
mvn -o test -pl iam-core,iam-authorization-server,iam-client-configuration,iam-oauth2-client,iam-oidc-client,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am

export JAVA_HOME=$(/usr/libexec/java_home -v 21)
mvn -o test -pl iam-core,iam-authorization-server,iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am
```

`spark-iam-server`：

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 1.8)
mvn -o test -pl authorization-server -am
```

目标环境验证按各专项计划中的真实 Redis、真实 Provider、多实例、浏览器和真机清单执行，不能以本地命令替代。

## 10. 已确认决策、建议决议与范围排除（2026-10-15）

### 10.1 R-07：`request_uri` 与 `recovery_token` 共存

**问题**：`request_uri` 是 PAR 的一次性授权引用；`recovery_token` 是交互超时后由授权服务器签发、
交给原 Client 重新发起授权的一次性恢复凭据。两个参数都可能出现在同一次 `/authorize` 请求上。

**推荐决议（首选）**：`recovery_token` 不放到 `/authorize`，而是在恢复时作为 PAR 扩展参数提交。
PAR 端点负责校验恢复凭据并把恢复 lineage 绑定到新的 `request_uri`；`/authorize` 只消费
`request_uri` 一个一次性凭据。这样避免两个 key 的跨键原子消费问题。

状态机：

1. 原 Client 收到 `recovery_token` 后，重新构造授权请求并调用 PAR；
2. PAR 端点校验客户端认证、请求参数、`recovery_token` 和原交互绑定；
3. 在同一个存储操作中消费 `recovery_token`，创建新的 `request_uri` 记录，并写入恢复 lineage 与预算状态；
4. 浏览器只跳转 `/oauth/authorize?client_id=…&request_uri=…`；
5. `/authorize` 只解析并消费 `request_uri`，创建新 interaction；`state`、`nonce`、PKCE 全部重新生成；
6. 强制 PAR 的客户端如果在 `/authorize` 直接携带 `recovery_token`，返回 `invalid_request`，避免出现第二套恢复路径。

预算与错误定义建议：

| 场景 | 出口 | 语义 |
| --- | --- | --- |
| 强制 PAR 但缺少 `request_uri` | `invalid_request` | 协议请求不合法 |
| `recovery_token` 未知、过期、已消费或在 PAR 上 client/tenant 不匹配 | PAR 返回通用 `invalid_request`；浏览器回受控失败页 | 不泄漏 token 是否存在、是否过期 |
| `request_uri` 过期或重放 | `/authorize` 返回 `invalid_request` | 不创建 interaction |
| 恢复预算已用尽 | PAR 返回通用失败，BFF 显示“重新发起登录” | 每条恢复链只允许一次自动重启 |
| `request_uri` 已签发但未被 `/authorize` 消费 | 恢复链结束，不再复用 | 用户下次从全新授权开始，防止无限循环 |

预算固定为：每条 recovery chain 只有一次自动重启；在 PAR 成功绑定并消费 `recovery_token` 时计数，
不随新 `request_uri` 的后续消费回滚。验收覆盖：正常恢复、token 过期/重放/跨 client/跨 tenant、
预算耗尽、`request_uri` 过期、`prompt=none/login/consent`、MFA 和 Consent 组合。

### 10.2 P0：基于 `sys_application.app_id` 的接入 profile 设计

`appId` 来自 `sys_application.app_id`。三种 profile 作为应用扩展能力设计，不做硬编码分支。

**已定：使用扩展表**，不把 profile 直接加到 `sys_application` 宽表。

| 表 | 字段 | 语义 |
| --- | --- | --- |
| `sys_application_protocol_profile` | `app_id` | `sys_application.app_id`，唯一键，一个 appId 只允许一条 profile |
| `sys_application_protocol_profile` | `protocol_profile` | `apollo-projected` / `standard-jwt-oidc` / `introspection-only` |
| `sys_application_protocol_profile` | `enabled` / `profile_version` | 启停与配置版本 |
| `sys_application_protocol_profile` | `created_at/by`、`updated_at/by` | 审计字段 |
| `sys_application_resource_binding` | `app_id`、`resource_indicator`、`audience`、`enabled`、`version` | 一对多资源受众绑定；`audience` 为空时默认等于 `resource_indicator` |

Profile 语义：

- `apollo-projected`：默认第三方接入；身份走 Apollo 投影，token 状态走受信 introspection；
- `standard-jwt-oidc`：显式开启本地 JWT 验签；必须配置 issuer、resource/audience 和高敏操作 introspect 策略；
- `introspection-only`：禁止本地验签；JWT token 仍可存在，但授权判断必须走 introspection。

默认与迁移 SQL（已准备 MySQL 0008 / 0009，尚未执行；见 [Step 1 交付记录](application-protocol-profile-step1-20261016.md)）：

```sql
INSERT INTO sys_application_protocol_profile
  (id, app_id, tenant_id, protocol_profile, enabled, profile_version, created_at, updated_at)
SELECT a.id, a.app_id, a.tenant_id, 'apollo-projected', 1, 1, NOW(3), NOW(3)
FROM sys_application a
WHERE a.is_delete = 0
  AND NOT EXISTS (
    SELECT 1 FROM sys_application_protocol_profile p WHERE p.app_id = a.app_id
  );
```

- 所有存量应用默认 `apollo-projected`；
- `standard-jwt-oidc` 必须显式登记或由管理面显式切换，不做批量自动开启；
- 后续新增应用时由应用创建流程写入一行 `apollo-projected`；
- `sys_application_client_policy` 继续承载 client 级协议策略（如 PAR 强制、token endpoint 认证方式），
  不重复承载 profile 或资源列表。

设计必须包含：管理面 CRUD、缓存/版本失效、启动期绑定校验、缺失或非法 profile 的 fail-closed 行为、
以及 `app_id` 重复或孤儿绑定的迁移校验。

#### Resource / audience 登记模型（服务端动态）

2026-10-16 用户确认：resource URI 全局唯一，目录项记录所属租户；平台资源可供租户绑定，租户私有资源只允许所属租户应用绑定。

**不是固定单一列表，也不是前端写死。** 设计为服务端维护的资源目录 + 应用绑定：

| 层 | 表 | 作用 |
| --- | --- | --- |
| 资源目录 | `sys_api_resource` | 平台/租户可维护的 resource 目录；保存 `resource_indicator`、默认 `audience`、展示名、类型、状态 |
| 应用绑定 | `sys_application_resource_binding` | `app_id` 与 resource 的多对多绑定；允许每个 appId 绑定多个 resource，并可覆盖 `audience` |

规则：

1. 前端不保存 resource 常量、不拼 resource 选项；管理面通过服务端 API 读取资源目录和已有绑定后渲染。
2. resource URI 由服务端校验后落库：必须是绝对 URI，禁止 fragment、user-info 和相对路径；规范化后去重。
3. 自定义外部 resource 由管理面通过 API 新增目录项后再绑定；不允许为了通过测试而让前端直接提交未登记的 resource。
4. 运行期 `/authorize` / `/token` 请求中的 `resource` 必须命中该 appId 的绑定集合，否则 `invalid_target`。
5. 当前框架一次授权/令牌请求只接受一个 resource，`aud` 从绑定派生；允许一个应用注册多个 resource，但单张 token 仍只有一个受众。
6. 如果未来确实需要一张 token 携带多个 audience，必须单独扩展 `TokenRequest` 和 JWT `aud` 数组语义，不能在本期用前端拼接伪造。
7. `apollo-projected` 可按 profile 允许 `default-client` 兼容；`standard-jwt-oidc` 必须显式绑定 resource 或明确接受 `aud=client_id`。

建议管理 API（具体路径按现有管理面路由规范落位）：

| 能力 | 服务端契约 |
| --- | --- |
| 资源目录查询 | 返回资源目录分页列表、展示名、resource URI、默认 audience、状态和版本；支持按类型/状态筛选 |
| 资源目录维护 | 新增/修改/停用自定义 resource；只接受服务端校验后的绝对 URI |
| 应用绑定查询 | 按 `appId` 返回已绑定的 resource/audience 列表和版本 |
| 应用绑定维护 | 以显式集合或差量方式替换绑定；服务端校验 profile、resource 合法性和唯一性 |

前端只调用上述 API 渲染选项和回显绑定，不保存 resource 常量，也不允许直接提交未经过服务端校验的 URI。

### 10.3 Protocol plane 决策（已按建议冻结）

| 事项 | 建议决议 |
| --- | --- |
| 是否存在必须直连 SparkIAM Discovery/JWKS 的外部 OIDC RP | 先做清单盘点；协议面仍按 issuer capability 公开，不按 caller 隐藏。无清单也不阻塞实现 |
| 是否保留“无 resource 时 `aud=client_id`”兼容期 | 保留为显式兼容期，仅允许第一方或已登记 client；新第三方默认要求 resource |
| introspection client 认证方式 | 第一版继续 `client_secret_post`，使用独立 confidential client；`private_key_jwt` / mTLS 另开升级计划 |
| `tenant_id` 是否进入 access token / introspection | 默认不进 access token；继续通过 ID Token、登记映射和受信 introspection 扩展提供 |
| opaque profile 是否有需求 | 无明确业务需求时不实现 opaque token；仅保留 `introspection-only` 访问策略，token 格式仍为 JWT |
| resource/audience 归属 | 服务端资源目录 `sys_api_resource` + 应用绑定 `sys_application_resource_binding`；多个 resource 由服务端登记，前端只消费 API，不写死；issuer 只按快照校验 |
| issuer capability 来源 | 部署级放 Nacos（issuer、capability、audience policy）；应用级 profile/resource 放数据库；密钥放文件/secret manager |

以上决策作为阶段 A 的冻结输入；如后续出现外部 OIDC RP 或监管要求，再单独立项评估。

### 10.4 ST1 门禁

按“不因外部门禁长期停摆，但生产发布仍保留严格门禁”的原则执行：

完整决议见 [ST1 门禁决策记录](spark-iam-productization-st1-gate-decision-20261015.md)。

1. ADR-01/02/04 由决策人 admin 记录批准时间、范围和限制，视为 ST1 开工门禁已满足；
2. 本地 candidate + commit SHA + SHA-256 清单作为 ST1 开发基线；不可变仓库上传和审批仍保留为
   发布包 A 的发布门禁，不作为 ST1 开发门禁；
3. 真实性能基线先用可重复的合成负载在现有开发/测试数据库上生成临时基线，记录环境、数据量、
   线程数、吞吐、P95/P99 和资源占用；生产绝对阈值仍作为发布门禁；
4. roadmap §16 九项由 admin 逐项记录“批准 / 有条件批准 / 延后”，不再等待五角色外部签署；
5. CI 继续保持不作为 ST1 放行门禁。

### 10.5 Enterprise 功能面退役

业务已明确：`spark-iam-server` 不再支持 enterprise 功能面。

- 退役决策不再重新讨论，按 `enterprise-capability-retirement-plan-20261015.md` 的 S0–S5 执行；
- `spark-iam-server` 保留面收窄为 CA 认证链路，不再交付企业读取面，原 §1.7 最小只读契约取消；
- **表范围最终决定：仅保留 `sys_enterprise` 与 `sys_enterprise_ca`**；`sys_enterprise_auth`、
  `sys_enterprise_qualification`、`sys_enterprise_subject` 随功能面退役；
- 本服务不再承担企业登记、认证绑定、CA 绑定写入，写入面随宽功能面删除；
- `apollo-user-web` 等同批下线属于外部依赖，不纳入本双仓库任务表；
- 当前文件后续只需清理历史只读契约残留描述，不改变“明确退役、仅保留 CA”这一决策。

### 10.6 Kingbase 与目标库脚本

当前作废，不作为本方案的实施、验收或 ST1 开工门禁：

- 不实施 Kingbase 脚本；
- 不要求目标库脚本执行；
- 不把目标库版本、schema diff 或迁移演练作为当前完成条件；
- 生产准备阶段如重新启用，恢复为独立发布门禁。

### 10.7 真机、多实例与生产验收

真机、多实例、真实浏览器、真实 Provider、性能压测和生产回滚统一延后到发生产阶段：

- 当前代码任务仍保留相应的抽象、配置和回滚开关；
- 当前只使用本地/dev 可得的证据；
- 生产阶段再按专项 Runbook 补齐环境和设备验收。

### 10.8 `oss.register: none` 方案

现状问题：托管模式由发布快照驱动，静态配置条目实际不可达但无法移除；删除 `oss:` 节点或关闭
`oss.enabled` 都会导致启动失败。因此需要在框架侧引入“零静态配置、只接受宿主快照”的注册模式。

已定稿：采用方案 A。

1. 方案 A 为目标形态：`sparkzxl-oss` 新增 `RegisterMode.NONE` 和拒绝型 provider，
   `register: none` 时允许 `configs` 为空，`load()` 明确拒绝，`loadConfigurationList()` 返回空列表。
2. `spark-iam-server` 消费侧只改配置：使用 `oss.register: none` 并删除静态 `oss.configs`，
   不新增应用侧 factory；这样可以保持 `requireConfigurationSnapshot()` 唯一入口。
3. 方案 B 不进入主路径；仅在方案 A 因外部授权长期无法发布、且必须立即清理 Nacos 占位时作为临时过渡，
   A 发布后必须回退 B，不保留两条装配路径。
4. `register: none` 与 `oss.enabled: false` 不新增专门校验：starter 关闭后不再装配
   `OssExecutorFactoryContext`；宿主若仍需要该工厂会在启动期缺 bean 失败。文档必须显式说明该组合，
   不允许静默降级。
5. 任何方案都不得读取环境变量、Nacos 或文件作为回退；静态凭据不得写入日志、响应或新配置。

### 10.9 专用 introspection client 的落位与消费

建议分三层：

| 层 | 落位 | 内容 |
| --- | --- | --- |
| 客户端登记 | `sys_application` + `sys_application_client_secret` | 专用 app，例如 `apollo-iam-server-introspect`；不配置登录回调、不参与用户登录；认证方式 `client_secret_post`；建议保留 `client_credentials` grant 以满足注册校验，但实际只调用 introspect |
| 信任策略 | `iam.introspection.scope.*`（Nacos） | `enabled`、`trusted-callers`、allow-list、限流窗口；默认关闭，显式登记后才能跨 client 自省 |
| 消费方配置 | 外部 `apollo-iam-server` | `spark.iam.introspection-client-id/secret` 指向上述专用 client；解析 `client_id` / `tenant_id` / `scope` / `aud` / `sub`，缺失即 fail-closed |

本方案负责登记模型、host policy、扩展字段和本仓验收；消费方 Nacos 配置与 `sub` 解析属于外部依赖，
但接口契约必须在本方案中冻结。

### 10.10 消费方登记与准入（provider 侧口径）

`administration-api` 的消费方是**登记制**，但**强制登记只发生在受保护字段揭示面**——其余管理数据面
不做 provider 侧二次鉴权，身份信任锚收敛到消费方 HTTP 入口的会话闸门。本方案只负责本仓可确定的部分
（`integrations` + `authorization-server` + Nacos 登记项），消费方侧改造仍属外部依赖，但**准入动作
必须在本方案中登记清楚，避免新增消费方时卡在"谁来登记、登记在哪一侧"**。

| 消费方 | 接入面 | 传输 / 应用名 | provider 侧准入 | 状态 |
| --- | --- | --- | --- | --- |
| `apollo-iam-server` | `identity`（已接入）；`organization` / `access` / `platform` / `protection` 按需 | Dubbo / `apollo-iam-server-dubbo` | 非揭示面不做二次鉴权；揭示面按应用名登记（`apollo.administration.reveal.registered-callers` 的缺省值即是它） | 已接入（用户面） |
| `apollo-platform-server` | `identity` / `organization`；**不接入** `platform.*`（字典、区域以平台本地为主数据） | Dubbo / `apollo-platform-server-dubbo`（须按此命名） | 非揭示面无需登记；揭示面需新增登记项 | 准入已确认（2026-10-15），待对接 |
| `apollo-auth-server` | — | — | 已作废：不再接入，本服务也不接收其调用（D1） | 退役 |
| `quota` / `dataflow` / `purchase` | — | — | 不再允许接入（D5） | 排除 |

新增消费方的接入清单（按顺序，缺任一项都会在后续变成卡点）：

1. **先冻结 Dubbo 应用名**并保持稳定：揭示面登记与线上排障都以它为准，改名等于换身份。
2. **明确是否使用保护字段揭示面**：用 → 在本服务 Nacos 增加登记项，且该面必须走 Dubbo
   （`DubboRevealCallerProvider` 从 Dubbo 应用名派生调用方，HTTP 线派生不出标识）；不用 → provider 侧零登记。
3. **明确传输**：走 HTTP 的消费方会撞上 `/admin/**` 的 `IamAdminBearerInterceptor`（只接受
   `Authorization: Bearer`）——那是认证门槛而非登记；且 HTTP 线无法支撑揭示面。
4. **消费方入口自建会话闸门**：认证 + 写操作 CSRF + 服务端派生租户/主体，且 `RequestLocalContextHolder`
   属性键必须与 `IamAdminBearerInterceptor` 一致（`tenantId` / `userid` / `Authorization`），
   否则 Dubbo 传播后 provider 读到空租户。
5. **部署前提**：`auto-trust-serialize-class: true`、`dubbo.provider.filter: -exception`、
   Dubbo 端口与注册中心只对已认证消费方可见；错误码注册（provider）与失败翻译（consumer）双侧对称。
6. **版本策略**：HTTP 面的版本位在 `/admin/api/v1`；Dubbo 面无路径版本位，破坏性变更必须走并行接口或
   显式 `version`，并在此登记迁移窗口。

**已知不对称（provider 侧待收口）**：揭示**审计查询**面
`ProtectedFieldRevealAuditAdministrationOperations.page`（Dubbo）当前没有调用方登记校验，
只有 HTTP 路径 `/admin/protection/reveal-audit/**` 受 `ProtectedFieldRevealAuditAdminAccessInterceptor`
保护——即只要进得了 Dubbo 端口就能查揭示审计记录。在开放第二个消费方之前，建议把审计面纳入同一套
调用方登记，或显式接受该残留风险并写入运行时契约。

## 11. 明确度审计与未决项

| # | 不明确项 | 影响阶段 | 建议关闭方式 | 状态 |
| --- | --- | --- | --- | --- |
| 1 | APP-PROFILE 数据模型 | 阶段 A | 已定：扩展表 `sys_application_protocol_profile`；一 appId 一条 profile | 已定，待迁移 |
| 2 | `standard-jwt-oidc` 开放范围 | 阶段 A | 已定：显式登记；存量应用默认 `apollo-projected`，需补默认 SQL | 已定，待 SQL |
| 3 | R-07 原子消费模型 | 阶段 A/B | 已定：`recovery_token` 在 PAR 阶段绑定并消费，`/authorize` 只消费 `request_uri` | 已定 |
| 4 | R-07 错误与预算 | 阶段 B | 已定：每条恢复链一次自动重启；PAR 端通用失败，`/authorize` 只处理 `request_uri` 失效 | 已定 |
| 5 | BFF 客户端凭据类型 | 阶段 B | 已定：`user-web-bff` 第一版固定 `client_secret_post` | 已定 |
| 6 | BFF 事务与恢复记录存储 | 阶段 B | 已定：生产强制 Redis，无 Redis 启动失败；禁止 `InMemoryBff*Store` | 已定，待实现 |
| 7 | resource/audience 归属与多 resource 交互 | 阶段 C | 已定：`sys_api_resource` 资源目录 + `sys_application_resource_binding` 应用绑定；前端只消费服务端 API，不写死；issuer 只按快照校验 | 已定，待设计管理 API |
| 8 | issuer capability 来源 | 阶段 C | 已定：部署级放 Nacos；应用 profile/resource 放数据库；密钥放文件/secret manager | 已定 |
| 9 | 专用 introspection client 落位 | 阶段 B/C | 已定：`sys_application` + client secret 登记；trusted-callers 在 Nacos；消费方外部配置 | 已定 |
| 10 | `oss.register: none` 框架版本策略 | 阶段 A/E | 已定：保持 `2.0.1-SNAPSHOT` 不升版本；消费方同版本同步 | 已定并执行到本地 install（2026-10-16）；deploy 待授权 |
| 11 | `oss.register: none` 发布、依赖升级与 Nacos 清理顺序 | 阶段 E | 已定：框架测试 → 本地 install → 消费方测试 → dev Nacos 清理 → 重启验收；deploy 需单独授权 | 已定；前 3 步已执行，dev Nacos 清理与重启验收待授权环境 |
| 12 | Enterprise 表范围和文档残留 | 阶段 E | 表范围已定：仅 `sys_enterprise` + `sys_enterprise_ca`；历史读取描述待清理 | 表范围已定，文档待清理 |
| 13 | ST1 临时性能基线使用的工具、数据规模、并发档位和通过阈值 | ST1 开工 | 先记录 `PROVISIONAL` 口径，用于相对回归，不冒充生产阈值 | 待执行 |
| 14 | Kingbase/目标库脚本作废后，既有 manifest、Runbook 和测试中的引用如何标记 | 阶段 E | 统一标为“当前不适用/生产阶段重新评估”，避免残留待办 | 待清理 |
| 15 | 真机/多实例延后后，当前哪些测试证据足以判定“代码完成” | 阶段 E | 明确本地/dev 证据边界，生产阶段另行补验收 | 待明确 |
| 16 | 响应契约收敛阶段 0–6 是否被后续安全收敛部分覆盖 | 阶段 D 阻塞 | 先做一次状态复核，避免重复实现或误判未开始 | 待复核 |
| 17 | Flow B2.1/B3 中哪些属于本双仓库，哪些属于外部宿主/前端 | 阶段 D 阻塞 | 按仓库拆任务，外部项只保留依赖 | 待拆分 |
| 18 | `spark-iam` F2/F3 是否为 P4 的前置，还是可后置的 SDK 能力 | 阶段 B/C | 若 P4 不依赖客户端，F2/F3 可降级为并行项 | 待决策 |
| 19 | 新增消费方（`apollo-platform-server`）的登记动作与责任侧 | 新消费方接入前 | 已定：见 §10.10；非揭示面**无需** provider 登记，仅揭示面按 Dubbo 应用名写入 `apollo.administration.reveal.registered-callers` | 已定，待执行 |
| 20 | 揭示审计查询面（Dubbo）缺少调用方登记 | 新消费方接入前 | 建议纳入 §10.10 同一套登记；不作则需显式接受残留风险并写入运行时契约 | 待决策 |
| 21 | 公开客户端（`client_type=none`）是否允许使用 PAR | 阶段 B/C | 已定（2026-10-16 用户批准）：PAR 必须完成客户端认证，公开客户端不支持；放开属独立议题，需重新冻结口径 | 已定 |
| 22 | 客户端级强制 PAR 的登记面与开启时机 | 阶段 B/C | 已定（2026-10-16 用户批准）：登记面（`sys_application_client_policy` 新列 + 框架服务端 `RegisteredClient` 有类型字段 + `/authorize` 判定）先落地且缺行回落 `false`；强制按 client 逐个开启，时机在两个 BFF 改造完成之后 | 已定，待实现 |
| 23 | 旧 `recovery_token` 直接入口何时退役 | 阶段 B/E | 已定（2026-10-16 用户批准）：先观测非 PAR 客户端使用量，两个 BFF 迁移完成后由用户决定退役版本；PAR 路径已拒绝该参数，共存不违反 R-07 | 已定，待观测 |
| 24 | 宿主侧 PAR 存储接线的落点与顺序 | 阶段 B | 已定（2026-10-16 用户批准）：作为 Step 8 的第一个动作，复用 Step 5 Redis 适配器注册存储 Bean；Redis 不可用 fail-closed，不回落内存实现 | 已定，待实现 |
| 25 | 发布前的部署参数清单与对现有部署的影响评估 | 发布前（Step 11） | 用户 2026-10-16 明确要求：整份计划完成后必须产出"部署参数清单 + 对现在的影响"，否则无法发布；清单需覆盖框架/宿主两侧新增或变更的配置键、默认值、启动校验与回滚方式 | **已产出（2026-10-16）**：`spark-iam-release-readiness-20261016.md`（参数表 + 影响评估 + 发布顺序与回滚 + 错误矩阵 + 待验收项） |

