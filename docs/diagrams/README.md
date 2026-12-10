# 图表目录（docs 下唯一图表位置）

本目录是 spark-iam-server 文档中**所有流程图、架构图、时序图、对比图与泳道图**的唯一存放位置。
图表一律提供可编辑的 `.drawio` 源文件；需要直接预览时同目录放同名 `.svg` 或 `.png`（不改文件名前缀）。

约定：

- 新增或调整图表只放本目录，不再散落到 `docs/architecture/`、`docs/knowledge-base/`、`docs/implementation-plans/` 等子目录；
- 图表按“一张图一组同名文件”组织（`<name>.drawio` + 可选 `<name>.svg` / `<name>.png`）；
- 图表内容遵循文档语言，并标识系统边界、模块职责与关键数据/控制流；
- 正文引用使用相对路径，例如从 `docs/implementation-plans/` 引用 `../diagrams/<name>.drawio`。

## 架构与边界

| 图表 | 内容 |
| --- | --- |
| [ddd-and-module-boundaries](ddd-and-module-boundaries.drawio) | `authorization-server` 子域、`user-web-bff`、`integrations/administration-api` 与 `shared-kernel` 的长期边界 |
| [iam-persistence-boundaries](iam-persistence-boundaries.drawio) | IAM 持久化边界（配合 ADR-0009 阅读） |
| [authorization-and-bff-flow](authorization-and-bff-flow.drawio) | 浏览器、BFF、Authorization Server 与 Administration Resource API 的授权码、Bearer 与退出语义 |
| [bff-resource-api-flow](bff-resource-api-flow.drawio) | BFF Cookie/CSRF、下游 Bearer、外部 Bearer 客户端与 BFF Logout 边界 |
| [identity-provider-platform](identity-provider-platform.drawio) · [身份供应商平台目标架构](身份供应商平台目标架构.drawio) · [供应商配置到登录闭环](供应商配置到登录闭环.drawio) | 身份供应商平台的目标架构与配置到登录的闭环 |
| [图1-应用能力管理整体架构](图1-应用能力管理整体架构.drawio) | 应用能力管理整体架构 |
| [oauth-scope-three-tier-model](oauth-scope-three-tier-model.drawio) · [protocol-claim-mapper-two-layer-spi](protocol-claim-mapper-two-layer-spi.drawio) · [registered-client-capability-expansion](registered-client-capability-expansion.drawio) | Scope 三层模型、Claim Mapper 双层 SPI 与客户端能力扩展 |
| [data-protection-architecture](data-protection-architecture.drawio) · [data-protection-service](data-protection-service.drawio) · [data-protection-extensibility](data-protection-extensibility.drawio) | 数据保护适配的架构、服务边界与扩展点 |

## 流程与交互

| 图表 | 内容 |
| --- | --- |
| [self-service-registration-flow](self-service-registration-flow.drawio) | 自助注册流程 |
| [flow-resolution-and-lifecycle](flow-resolution-and-lifecycle.drawio) | Flow 解析与生命周期 |
| [password-ca-extension-grant-flow](password-ca-extension-grant-flow.drawio) | 受信机密客户端、扩展 Grant、凭证验证与 Token/UserInfo 交互 |
| [passkey-2fa-mfa-implementation](passkey-2fa-mfa-implementation.drawio) | Passkey 与附加验证的实现结构 |
| [mfa-strategy-and-scope-acr-model](mfa-strategy-and-scope-acr-model.drawio) | MFA 策略与 Scope/ACR 模型 |
| [social-login-data-model](social-login-data-model.drawio) · [social-login-direct-flow](social-login-direct-flow.svg) | 社交登录数据模型与直连流程 |
| [oauth-context-binding-consolidation](oauth-context-binding-consolidation.drawio) | OAuth 上下文绑定收敛 |
| [administration-invocation-context-binding](administration-invocation-context-binding.drawio) | Administration SDK 的 `InvocationContext` 绑定时序：宿主标准上下文 → 代理派生/绑定 → HTTP 执行器四头 → provider 侧派生准入 → finally 恢复 |
| [oidc-rp-initiated-logout-sequence-20261009](oidc-rp-initiated-logout-sequence-20261009.drawio) | OIDC RP-Initiated Logout 时序 |
| [tenant-auth-management-boundary-20261007](tenant-auth-management-boundary-20261007.drawio) · [tenant-auth-interaction-recovery-sequence-20261007](tenant-auth-interaction-recovery-sequence-20261007.drawio) | 租户认证与管理端边界、失效交互恢复时序 |
| [multi-frontend-deployment-20261010](multi-frontend-deployment-20261010.drawio) · [multi-frontend-interaction-page-routing](multi-frontend-interaction-page-routing.drawio) | 多前端部署视图与交互页路由解析 |
| [oss-storage-audit-archive-20261006](oss-storage-audit-archive-20261006.drawio) | OSS 存储与审计归档 |
| [frontend-application-detail-layout](frontend-application-detail-layout.drawio) | 前端应用详情页布局 |
| [par-request-uri-flow](par-request-uri-flow.drawio) | PAR 签发（恢复预算原子消费）与 `/authorize` 只消费 `request_uri` 的两阶段边界、错误出口 |
| [trusted-introspection-decision](trusted-introspection-decision.drawio) | 受信内省判定顺序（认证 → trusted-callers → 限流 → allow-list → 同租户 → 受众匹配）与 401/inactive 出口 |
| [application-profile-resource-audience](application-profile-resource-audience.drawio) | APP-PROFILE、资源目录、应用绑定到运行期快照与令牌受众的贯通，含停用预检与 `invalid_target` 出口 |
| [protocol-plane-configuration-sources](protocol-plane-configuration-sources.drawio) | 协议面配置事实来源分层（Nacos / 数据库 / 密钥）、启动期一致校验与对外契约出口 |
| [oss-register-none-startup-order](oss-register-none-startup-order.drawio) | `oss.register: none` 的框架改动→测试→本地 install→消费方配置迁移→启动验收顺序，含顺序颠倒与静态加载两类失败出口及回滚 |
| [oauth-host-failure-contract-flow-20261022](oauth-host-failure-contract-flow-20261022.drawio) | OAuth 宿主失败的一次翻译、一次渲染、一次写出边界，区分已知协议失败、未知异常和三种 Servlet 生命周期兜底 |
| [altcha-challenge-sequence-20261023](altcha-challenge-sequence-20261023.drawio) | 047 公开账号 ALTCHA 人机挑战的宿主内签发与本地校验时序：start 内联下发、Widget 求解、验签/KDF/绑定/Redis 一次性消费与 fail-closed 拒绝 |

| [user-plaintext-reveal-flow-20261027](user-plaintext-reveal-flow-20261027.drawio) | 定向明文用户数据查询接口设计：调用方→授权服务器→数据保护/审计三泳道，单次 RPC 复用既有揭示门面（调用方登记、租户派生、purpose 矩阵、ATTEMPT/RESULT 审计、decrypt 端口） |
| [051-sensitive-operation-stepup-plan-20261031](051-sensitive-operation-stepup-plan-20261031.drawio) | 敏感操作 MFA 二次验证闭环时序（创建挑战→验证因子→一次性消费执行，fail-closed 分支与审计位），正文 [051 方案](../implementation-plans/051-sensitive-operation-stepup-plan-20261031.md) |
| [051-sensitive-operation-stepup-interaction-20261031](051-sensitive-operation-stepup-interaction-20261031.drawio) | MfaVerifyModal v2 交互状态机（无因子内嵌绑定、码错/失效/已消费/业务失败分支、取消零副作用），正文同上 §5.6 |
| [050-introspection-scope-registration-plan-20261029](050-introspection-scope-registration-plan-20261029.drawio) | 内省范围登记化数据流三面（协议档案 CAS、a/b/c/d 闭环），正文 [050 方案](../implementation-plans/050-introspection-scope-registration-plan-20261029.md) |
| [public-registration-security-01…05](public-registration-security-01-trust-boundaries.drawio)（02 注册流程 / 03 重置流程 / 04 状态迁移 / 05 防御恢复，同名前缀五张） | 公开注册安全图册：信任边界、注册/重置交互、状态迁移、防御与故障恢复；配套 [047 图册 README](../architecture/public-registration-security/README.md) |
| [otel-standard-access-flow-20261125](otel-standard-access-flow-20261125.drawio) | 两页：**第 1 页** OTel 标准接入四阶段（部署期装 agent → 启动期读 `OTEL_*` 选三态 → 请求期产生 `trace_id` → 导出期 OTLP → Collector → OAP/Zipkin）；**第 2 页** 上下文传播与边界（异步线程、RPC 分工、网关/下游/SLS 边界、落地顺序） |

| [client-secret-rotation-flow](client-secret-rotation-flow.drawio) | 两页：**第 1 页** 应用客户端密钥轮换与认证（管理面改状态与哈希，协议面按有效哈希行认证）；**第 2 页** 密钥状态机 ACTIVE → RETIRING → REVOKED 与轮换回滚。正文 [应用客户端密钥机制](../knowledge-base/application-client-secret-mechanism.md) |

## 设计对比

| 图表 | 内容 |
| --- | --- |
| [error-handling-current-vs-lightweight-20261026](error-handling-current-vs-lightweight-20261026.drawio) | spark-iam 错误处理现状与轻量化对比：token 渲染链 5 次形态转换/7 类 → 3 次转换/单入口（删除纯委托层）、错误码四处登记 → `ProtocolErrorDescriptor` 唯一事实源；标注刻意保留的安全层（契约白名单、双受众脱敏、出口日志、状态策略）与宿主侧同步轻量化项 |
| [multi-dialect-strategy-comparison-20261118](multi-dialect-strategy-comparison-20261118.drawio) | 多方言支撑策略对比：nacos 双 SPI 按库分发插件（`Mapper` + `DatabaseDialect` + TrustedFunctionEnum + env 切换，代价为表数 × 库数实现矩阵）vs spark-iam-server 框架层收敛（方言中立 SQL + `databaseIdProvider` KingbaseES→pg + MP 分页 URL 推断 + v1/v2 execution-manifest）；底部为双方共同借鉴的工程纪律（真机探测、换库三件套、契约锁定） |

## 图表治理与双技能分工（2026-11-14 起）

- **生成**：新图一律用 anthropic-diagram 技能——风格调色板、语义色槽、layout-math 文本度量与 DiagramSpec 规划的唯一权威（顶层 AGENTS.md 图表约束）。
- **交付前校验（双探针）**：anthropic-diagram `validate_drawio.py`（文本度量/容器规范，有 error 不得导出）必跑；drawio-skill `validate.py --score` 作第二道结构探针（穿块/交叉/重叠信号有效）。
- **validate.py 误报白名单**（以下三类告警不计缺陷，以渲染目检定案）：
  1. `E-PAGE-MODEL no <mxGraphModel>` —— 裸 mxGraphModel 格式（draw.io 可正常打开；包裹副本复验即可）；
  2. `W-OVERLAP` 中容器/画布边框对内容盒的合法容纳（`border` 框、swimlane 面板与其子盒）；
  3. 时序图消息标签背景压生命线。
- **渲染是 ground truth**：几何告警只作初筛，最终以 draw.io 导出 PNG 目检为准（压字 / 连线穿块 / 标签压标题带 / 边互不交叉）。
- **间距基线**：盒间纵向 ≥36px；泳道标题带→首块、末块→面板底边 ≥28px。
- **后续可选**：ci-gate（图表门禁）、prdiff（PR 图 diff）、restyle、derasterize 等 drawio-skill 工具按需引入，不改变生成侧技能约定。
