# SparkIAM 产品化扩展与治理实施计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 文档状态 | In Progress；实现先于外部门禁推进 |
| 版本 | 1.2 |
| 日期 | 2026-08-16 |
| 规划周期 | 6-12 个月，按阶段独立发布 |
| 适用项目 | `spark-iam`、`apollo-user-center/authorization-server`；涉及管理体验时包含 `spark-user-web` |
| 产品定位 | SparkIAM 是通用协议与流程内核；Apollo User Center 是租户化 IAM 产品和控制面 |
| 参考系统 | Keycloak，仅借鉴产品机制，不引入其运行时或复制其 Provider 容器 |

## 1. 执行摘要

### 当前状态快照（2026-08-16）

| 轨道 | 状态 | 剩余门禁 |
| --- | --- | --- |
| ST0 | Evidence package complete | 本地可处理阻塞清零；正式放行仍需 ADR 签署或替代决策、可追溯 candidate artifact 与真实性能基线。 |
| ST1 | **条件开工（2026-10-15 决策）**；最小闭环 code complete in worktree | SecurityDomainRef、ProtocolPolicy SPI、Apollo 四链路灰度、fail-closed 和兼容测试已实现；发布包 A 未满足。 |
| KT1 | 通用内核与 Apollo 生命周期本地完成 | 目标库、双节点刷新/轮换、平台 RBAC、生产演练和 KMS/Vault/HSM 未完成。 |
| ST2 | 本地基础设施与合同测试完成 | 目标 MySQL/KingbaseES、多节点、真实客户端/IdP、CI 阻断、生产告警路由和审批证据未完成；MySQL 5.7/8.0 本地 E2 通过，KingbaseES 未实测，PostgreSQL 仅语法预检。 |
| M1 / 发布包 A、B | 未完成 | ST0-ST2、KT1 退出条件与可追溯发布、验收记录尚未全部闭环。 |

> 本状态不改变 ADR、不可变 artifact、性能基线、目标环境和多节点演练的门禁性质；本地代码完成不得冒充生产放行。

> **2026-10-15 ST1 门禁增量决策**：ADR-01/02/04 由 admin 记录批准；当前本地 candidate + SHA-256 清单作为
> ST1 开发基线；真实性能先用开发/测试库上的临时合成基线替代。不可变制品、生产性能阈值、目标数据库、
> 多节点和 KMS/HSM 继续作为发布门禁，详见
> [ST1 门禁决策记录](002-spark-iam-productization-st1-gate-decision-20261015.md)。

SparkIAM 已具备 Authorization Code、Refresh Token 轮换、Client Credentials、扩展 Grant、PKCE、OIDC Discovery/JWKS/UserInfo、Introspection、Revocation、MFA、Consent、SSO、Redis 状态和统一事件等核心能力。Apollo User Center 已完成应用注册适配、租户和客户端 Flow 选择、社交/OIDC 联邦、管理型 JWK、跨租户 SSO 约束以及管理端产品能力。

下一阶段的核心目标不再是继续横向堆叠 OAuth2/OIDC 端点，而是建立以下产品闭环：

1. 每次协议请求都具有明确、不可混淆的安全域、客户端、主体和关联上下文。
2. 分散在 Repository、Filter、Flow 和配置类中的安全约束收口为可审计的协议策略流水线。
3. 签名密钥从“可以提供和轮换”升级为“可以发布、激活、退役、回滚、审计和接入 KMS”。
4. 安全审计从 best-effort 数据库写入升级为事务可靠投递和可验证留存。
5. Flow 和身份联邦从运行时能力升级为可发布、可灰度、可回滚、可运营的产品控制面。
6. 建立协议一致性、跨仓库兼容性和生产故障演练门禁。
7. 在不破坏 Java 8/Spring Boot 2 用户的前提下启动 Java 17/Spring Boot 3 兼容线。

本计划采用“模块化单体控制面 + 通用 SparkIAM 内核 + 可靠事件通道”的架构。当前不拆分 IAM 微服务，不实现 Keycloak 式全局 Session/Provider 容器，也不以追齐 Keycloak 功能数量作为验收目标。

## 2. 现状基线与复用计划

### 2.1 已稳定具备的能力

| 层级 | 已有能力 | 本计划处理方式 |
| --- | --- | --- |
| SparkIAM 协议内核 | 核心 Grant、PKCE、OIDC、Token 生命周期、JWK、MFA、Consent、SSO | 保持兼容，只新增通用契约和策略扩展点 |
| SparkIAM Flow | Flow Engine、Task SPI、Challenge/Resume、版本引用 | 不重写引擎，补发布校验与运行版本治理契约 |
| Apollo 运行时适配 | `RegisteredClient` 映射、租户属性、扩展 Grant、管理型 JWK | 将分散规则迁移到统一策略和安全域模型 |
| Apollo 控制面 | 租户、应用、用户、组织、Scope、MFA、Flow、社交登录、审计 | 保持模块化单体，增强发布、灰度和运营能力 |
| Apollo Flow 解析 | 客户端覆盖、租户选择、平台默认、内置基线、版本固定恢复 | 直接复用，不回退到无版本 Flow |
| 可观测性 | 关联 ID、因果 ID、Flow ID、低基数指标、事件表 | 区分运行可观测事件与合规安全审计 |

### 2.2 关联实施方案

本计划是跨主题总路线，不重复展开已有子计划的全部表结构和 API：

| 子计划 | 关系 |
| --- | --- |
| [应用能力管理与授权服务器扩展](009-application-capability-management-execution-plan.md) | 已完成能力作为当前基线；后续策略流水线复用客户端、Scope、Token、MFA 配置 |
| [默认 Flow 与租户自定义 Flow](011-flow-default-and-tenant-custom-management.md) | 作为本计划 WP5 的详细执行输入，补充灰度、影响分析和运行版本占用门禁 |
| [Identity Provider 平台](008-identity-provider-platform-execution-plan.md) | 作为本计划 WP6 的详细执行输入，企业 LDAP/AD 另立增量阶段 |
| [密码/CA 扩展授权生产验收](018-password-ca-extension-grant-production-validation.md) | 作为受信业务 Grant 的独立上线门禁，不扩展为公共 Password Grant |

### 2.3 当前约束

- `spark-iam` 必须继续兼容 Java 8、Spring Boot 2.7.18 和 `javax.servlet`。
- `apollo-user-center` 与 `spark-iam` 是独立 Git 仓库，必须分别发布和验证。
- SparkIAM 核心不得依赖 Apollo 表、Nacos、租户实体、MyBatis、Dubbo 或具体 KMS 产品。
- Apollo 的租户、组织、用户、客户端和业务 Grant 不得下沉为 SparkIAM 通用领域对象。
- 协议和安全边界默认失败关闭；不得为了兼容旧配置而静默降低 PKCE、密钥或租户校验。
- 当前工作树存在未提交变更，实施任务必须按主题拆分，禁止混入无关重构。

## 3. 范围与非目标

### 3.1 本计划范围

- 类型化安全域上下文及跨边界传播。
- 协议策略流水线、策略能力目录和配置绑定。
- 授权服务器签名密钥生命周期和外部密钥系统接入。
- 可靠安全审计、Outbox、告警和 SLO。
- OAuth2/OIDC 一致性、负面用例和跨客户端兼容矩阵。
- Flow 发布治理和企业身份联邦。
- Session/Logout 全链路、风险信号和 Step-up。
- 按业务价值选择 PAR、Device Authorization、Token Exchange 和 DPoP。
- Java 17/Spring Boot 3/Jakarta 的下一代兼容线。

### 3.2 非目标

- 不引入 Keycloak 作为 Apollo 运行时依赖。
- 不复制 `KeycloakSession`、ProviderFactory 容器或 Realm 全量模型。
- 不立即把 `authorization-server` 拆成多个微服务。
- 不在没有客户场景时实现 CIBA、OID4VC、UMA、AuthZEN 或完整 SCIM 平台。
- 不把租户策略硬编码进 SparkIAM，也不让数据库策略直接执行任意 Java 类。
- 不允许管理端上传 Provider、Policy、Flow Task 的类名、脚本或表达式实现。

## 4. 目标边界

| 能力 | SparkIAM 通用内核 | Apollo 产品层 |
| --- | --- | --- |
| 安全域 | `SecurityDomainRef`、解析和传播契约 | tenant 到安全域映射、数据和会话隔离 |
| 协议策略 | 事件、上下文、策略链、执行结果、诊断 | 策略模板、配置、租户/客户端绑定和管理 API |
| 密钥 | Key Provider、状态、签名/发布快照、刷新契约 | KMS/Vault/HSM、轮换计划、审批、回滚和审计 |
| 审计 | 标准事件 schema、脱敏、publisher SPI | Outbox、消息通道、留存、检索、告警和权限 |
| Flow | 版本引用、校验 SPI、运行时兼容契约 | 草稿、发布、灰度、回滚、影响分析和 UI |
| 联邦身份 | Definition/Adapter/Mapper/Linker/Sync 契约 | Provider 实例、Secret、LDAP/AD、冲突队列和组织映射 |
| 风险与 Step-up | 风险信号、决策结果、ACR/MFA 触发契约 | 规则配置、设备/IP 数据、阈值和运营处置 |
| 协议扩展 | 标准实现和互操作测试 | 客户端准入、租户开关、业务发布节奏 |

## 5. 非功能性需求

以下为建议门槛，P0 必须基于当前生产基线补充实际数值并评审冻结。

| 类别 | 目标 |
| --- | --- |
| 安全隔离 | 任一 authorize、token、userinfo、session、Flow Resume 请求均能解析唯一安全域；未知或冲突时失败关闭 |
| 性能 | 本地协议策略链新增开销建议控制在 p95 5 ms 内；整体协议端点 p95 不得比冻结基线回退超过 10% |
| 可用性 | 策略配置缓存、JWK 发布和审计通道故障必须有明确降级矩阵；签发路径不得依赖管理 UI 可用 |
| 审计可靠性 | 已提交的高价值安全事件 RPO 为 0；Outbox 可重放、幂等消费，积压和死信可告警 |
| 密钥安全 | 私钥不得通过管理 API、日志、事件和数据库普通字段暴露；轮换重叠期不短于最大可验证 Token 生命周期 |
| 兼容性 | SparkIAM 次版本新增 SPI 时保持现有实现可编译；破坏性变更只进入下一代主版本 |
| 可维护性 | 跨模块依赖由 ArchUnit/Maven 门禁约束；每项公共 SPI 都有契约测试、示例和启动诊断 |
| 可观测性 | 所有策略拒绝、密钥切换、Flow 发布、账号链接和 Session 撤销具有 correlation、domain、client 和 result |

## 6. 阶段总览

| 阶段 | 周期 | 目标 | 核心工作包 |
| --- | --- | --- | --- |
| P0 基线与决策门禁 | 第 0-2 周 | 冻结边界、指标和发布方式 | WP0 |
| P1 安全治理底座 | 第 3-10 周 | 安全域、策略、密钥、审计、兼容测试形成最小闭环 | WP1-WP4 |
| P2 产品控制面 | 第 3-6 月 | Flow、联邦、Session、Step-up 可运营 | WP5-WP7 |
| P3 协议与平台演进 | 第 6-12 月 | 按场景增加高级协议并建立下一代技术栈 | WP8-WP9 |

P1 中 WP1-WP4 可以在契约冻结后并行开发，但发布顺序必须是 SparkIAM 契约、Apollo 适配、数据迁移、功能开关、灰度启用。

### 6.1 短期可交付里程碑（0-8 周）

以下周期以 1-2 名熟悉 SparkIAM/Apollo 的后端工程师为基准，QA、安全和运维按评审及验收节点参与。若只有 1 名后端，密钥轨道顺延到 ST2 后执行；若有 2 名后端，可在 ST1 契约冻结后并行推进。

| 里程碑 | 周期 | 对应工作包 | 可发布结果 |
| --- | --- | --- | --- |
| ST0 基线与决策门禁 | 第 1 周 | WP0 | ADR、上下文清单、策略清单、版本矩阵和测试基线冻结 |
| ST1 安全域与策略最小闭环 | 第 2-4 周 | WP1、WP2 MVP | SparkIAM 兼容 SPI + Apollo 核心链路接入，可按客户端灰度 |
| KT1 密钥轮换 MVP | 第 3-6 周，可并行 | WP3 MVP | 文件型 Managed Key 生命周期、跨节点刷新和轮换演练 |
| ST2 可靠审计与兼容门禁 | 第 5-8 周 | WP4 MVP | 安全 Outbox、幂等消费、HTTP 合同矩阵和安全负面 CI 门禁 |

#### ST0：基线与决策门禁（第 1 周）

**目标**：用一周时间消除后续实施中的边界和兼容性不确定性，不在此阶段修改协议行为。

**交付内容**：

1. 冻结 ADR-01、ADR-02、ADR-04 的实施范围；其他 ADR 可以保持 Proposed。
2. 完成 authorize、token、SSO、Flow Resume 的 tenant/client/session 上下文来源清单。
3. 完成公共客户端、`private_key_jwt`、扩展 Grant、Token TTL、MFA/ACR、SSO 规则清单。
4. 建立 SparkIAM 与 Apollo 的最小版本兼容矩阵和本地 SNAPSHOT 使用约束。
5. 固化当前核心协议测试数量、执行命令和性能基线。
6. 确认高价值安全事件首批范围：策略拒绝、跨域 Session、Refresh Replay、Key 切换和 Flow 发布。

**退出条件**：

- WP1-WP4 的接口 owner、Apollo adapter owner 和测试 owner 明确。
- 安全域解析优先级、策略拒绝优先级和审计可靠性等级无未决阻塞项。
- 基线测试可以在 Java 8 环境重复执行。

#### ST1：安全域与策略最小闭环（第 2-4 周）

**目标**：形成第一个可发布版本，使安全域和核心客户端策略具有统一运行入口。

**SparkIAM 交付**：

- 新增向后兼容的 `SecurityDomainRef` 和类型化只读访问器。
- 新增最小 `ProtocolPolicy`、`ProtocolPolicyEvent`、有序执行链和诊断结果。
- 默认无自定义策略时保持现有协议行为。
- 提供契约测试，验证旧 `OauthContext.attributes` 调用方仍可运行。

**Apollo 交付**：

- tenant 同时写入类型化安全域和旧 attribute。
- authorize、token、SSO 恢复、Flow Resume 四条链路接入类型化安全域。
- 首批迁移公共客户端 PKCE S256、`private_key_jwt` Key 要求、受信扩展 Grant 准入三类规则。
- 支持影子比较和指定客户端 allowlist，影子模式只记录差异，不参与裁决。

**验收标准**：

- client domain、session domain、request domain 冲突时失败关闭。
- 策略拒绝结果包含 `policyId`、event、domain、clientId 和稳定错误码。
- 核心跨租户、PKCE、扩展 Grant、`private_key_jwt` 负面测试通过。
- SparkIAM 新版本与旧 Apollo 组合可以启动；新 Apollo 在关闭功能开关时行为与基线一致。

**发布包 A（第 4 周）**：发布 SparkIAM 兼容版本和 Apollo 灰度版本。默认仅对内部测试客户端启用新安全域读取和策略裁决，旧读取路径至少保留一个发布周期。

#### KT1：密钥轮换 MVP（第 3-6 周，可并行）

**目标**：先完成密钥生命周期和轮换操作闭环，生产 KMS/Vault/HSM 适配延后。

**交付内容**：

- 定义 `PUBLISHED -> ACTIVE -> RETIRED -> REVOKED` 状态和状态转换校验。
- 在不破坏 `AuthorizationServerJwkSource` 的前提下新增 Managed Key 能力接口。
- 文件型 Provider 支持预发布新 Key、激活、保留旧公钥验证和安全退役。
- 支持跨节点 Key 快照刷新、kid 唯一性检查和启动诊断。
- 记录 Key 操作人、原因、时间、前后状态和 correlationId。

**验收标准**：

- 轮换期间旧 Token 可在重叠窗口内验证，新 Token 使用新 kid。
- 任一节点不得使用 `PUBLISHED/RETIRED/REVOKED` Key 签发。
- 错误 Key 激活可在未泄露前提下回滚；已标记泄露的 Key 不允许恢复。
- 完成双节点轮换、节点重启和 Provider 短暂不可用演练。

#### ST2：可靠审计与兼容门禁（第 5-8 周）

**目标**：形成第二个可发布版本，把短期新增能力纳入可靠审计和 CI 发布门禁。

**交付内容**：

- 定义首版安全审计 schema、字段 allowlist、脱敏规则和版本号。
- Apollo 增加安全事件 Outbox、批量投递、幂等消费、失败重试和死信状态。
- 首批接入策略拒绝、跨域 Session、Refresh Replay、Key 切换和 Flow 发布事件。
- 建立 authorize、token、userinfo、introspection、revocation 的 HTTP 合同测试。
- 建立公共客户端、机密客户端、PKCE、Refresh Replay、`private_key_jwt` 的兼容矩阵。
- 清理可复用的本地明文 Secret，模板改为环境变量或 Secret Store 引用。

**验收标准**：

- 业务事务提交后，首批高价值安全事件不会因应用内消费者异常而静默丢失。
- Outbox 重放和重复消费不产生重复审计记录。
- 积压、重试耗尽和死信具有低基数指标及告警入口。
- 安全负面测试失败、兼容矩阵失败或审计链路不可验证时 CI 阻止发布。

**发布包 B（第 8 周）**：安全域和首批策略扩大到指定租户/客户端；可靠审计、兼容矩阵和文件型 Key 轮换成为生产发布门禁。

### 6.2 短期依赖与取舍

```text
ST0
  -> ST1(SecurityDomainRef + Policy MVP)
       -> ST2(Audit Outbox + Contract Gate)
  -> KT1(Managed Key MVP，可与 ST1/ST2 并行)
```

短期明确不纳入发布范围：策略管理 UI、生产 KMS/Vault/HSM Adapter、LDAP/AD、PAR、Device Authorization、Token Exchange、DPoP、完整 Flow 管理重构、Java 17/Spring Boot 3 迁移和 IAM 微服务拆分。这些能力不得挤占 ST1/ST2 的安全闭环交付。

## 7. 工作包与退出条件

### WP0：架构基线、ADR 与兼容矩阵

**目标**：在修改公共 SPI 或数据模型前冻结决策和测量基线。

**任务**：

1. 记录当前 authorize、token、refresh、userinfo、Flow Resume 的 p50/p95、错误率和数据库/Redis 调用数。
2. 盘点所有 tenant/clientId 的解析来源、写入点和读取点，形成上下文传播清单。
3. 盘点所有协议安全规则，标记为协议不变量、部署基线、租户策略或客户端策略。
4. 建立 `spark-iam -> apollo-user-center -> spark-user-web` 版本兼容矩阵和发布顺序。
5. 冻结本计划第 12 节 ADR，未决项必须有 owner、截止日期和阻塞范围。
6. 定义安全审计事件分级：协议可观测、运营审计、合规安全审计。

**交付物**：基线报告、策略盘点表、上下文传播表、版本矩阵、评审记录。

**退出条件**：

- 架构、产品、安全、运维和 DBA 共同评审通过。
- 所有 P1 工作包具备明确代码落点、测试层级和回滚路径。
- 未测量的性能或可用性指标不得直接写成上线承诺。

### WP1：类型化安全域上下文

**SparkIAM 落点**：`iam-core`、`iam-authorization-server`、`iam-spring-web`、`iam-sso`。

**Apollo 落点**：`authorization-server/org.apollo.oauth.iam.shared.context` 及各协议适配器。

**设计要求**：

- 保留现有 `OauthContext` 的 host-agnostic 定位，新增稳定的类型化访问层，不把 Apollo `TenantId` 放入 SparkIAM。
- 建议引入 `SecurityDomainRef`、`IamActorRef` 和 `IamRequestContextView`；`SecurityDomainRef` 只表达不可变域标识。
- Web Filter、Token、Interaction、Flow Session、SSO 和事件必须使用同一域引用，不允许各自重新猜测租户。
- 从已认证客户端解析出的域优先级高于请求 Header；Header 只能作为管理端或受控入口的候选上下文。
- Session 恢复时必须校验 session domain、client domain 和当前请求 domain 一致。

**迁移步骤**：

1. 在 SparkIAM 新增值对象和只读访问器，旧 attribute API 保持兼容。
2. Apollo Binder 同时写入类型化域和旧 `tenantId` attribute。
3. 协议服务逐个改为读取类型化域，并记录旧 attribute 命中指标。
4. 所有核心路径完成迁移后，旧读取方式进入 deprecated，但至少保留一个发布周期。

**测试**：上下文缺失、类型冲突、客户端与 Session 跨域、Flow Resume 跨域、异步事件上下文丢失、多线程清理。

**退出条件**：核心协议路径不再直接拼接 tenant attribute key；跨域负面测试全绿；上下文线程变量无泄漏。

### WP2：协议策略流水线

**SparkIAM 落点**：优先新增 `iam-authorization-server` 内的通用策略包，不单独创建重量级框架模块。

**建议契约**：

```text
ProtocolPolicyEvent
  AUTHORIZE_REQUEST
  TOKEN_REQUEST
  CLIENT_AUTHENTICATED
  TOKEN_ISSUANCE
  USERINFO_REQUEST
  TOKEN_REVOCATION
  LOGOUT_REQUEST

ProtocolPolicy
  id()
  order()
  supportedEvents()
  evaluate(context)

ProtocolPolicyDecision
  ALLOW | DENY | REQUIRE_STEP_UP | MUTATE_CONSTRAINED
```

**约束**：

- 校验策略与受限变换策略分离；策略不能任意替换主体、clientId 或安全域。
- 策略顺序确定、启动时可诊断；重复 ID、循环依赖或未知配置必须启动失败。
- 默认策略继续保持 PKCE S256、Scope 不升级、受信扩展 Grant、client auth 白名单等安全基线。
- Apollo 数据库只保存已注册策略的配置和绑定，不保存实现类名。
- 平台、租户、客户端策略采用确定的合并规则；拒绝优先于允许。

**首批迁移策略**：公共客户端约束、`private_key_jwt` 要求、扩展 Grant 准入、Token TTL 上限、ACR/MFA、SSO 策略。

**退出条件**：Apollo `RegisteredClientRepository` 主要负责数据映射，不再承载全部协议策略；每次拒绝可定位策略 ID、事件、域和客户端；策略禁用可灰度回滚。

### WP3：签名密钥生命周期

**SparkIAM 落点**：扩展 `AuthorizationServerJwkSource`，新增能力接口而非破坏现有单方法实现。

**目标模型**：

```text
Key state: PUBLISHED -> ACTIVE -> RETIRED -> REVOKED
Signing view: exactly one ACTIVE signing key per issuer/algorithm
Verification view: ACTIVE + overlap-window RETIRED public keys
```

**任务**：

1. 定义 `ManagedSigningKeyProvider`、Key 元数据、能力探测和刷新通知。
2. 支持文件、KMS/Vault 适配器；私钥句柄与可公开 JWK 分离。
3. Apollo 增加轮换命令、审批、预发布、激活、退役、紧急撤销和回滚审计。
4. 启动检查验证 active key、算法、kid 唯一性、证书有效期和最大 Token TTL 重叠窗口。
5. 建立轮换演练：旧 Token 验证、新 Token kid、跨节点同步、KMS 短暂不可用、错误 Key 回滚。

**退出条件**：生产签名不依赖仓库中的私钥文件；轮换无需停机；任一节点不得使用未发布或已撤销 Key 签发；演练报告可追溯。

### WP4：可靠审计与协议一致性

**审计部分**：

- SparkIAM 定义版本化安全事件 schema、字段分级、脱敏规则和 `IamAuditEventPublisher`。
- Apollo 在业务事务内写入 Outbox，异步投递到审计存储或消息总线。
- 消费端按 eventId 幂等；支持重放、积压、死信、完整性摘要和留存策略。
- best-effort 事件继续用于普通指标，不得冒充合规安全审计。

**一致性部分**：

- 建立 authorize/token/userinfo/introspection/revocation/logout 的 HTTP 合同测试。
- 覆盖公共客户端、机密客户端、PKCE、`private_key_jwt`、Refresh Replay、Scope escalation、错误 issuer/audience、JWK 轮换。
- 引入 OIDC Conformance 或等价自动化验证；无法自动覆盖的项目记录人工证据。
- Redis 重启、并发 Refresh、跨节点 Flow Resume、审计通道不可用纳入故障测试。

**退出条件**：高价值审计事件在数据库提交后不会静默丢失；CI 提供标准兼容报告；安全负面用例是发布门禁。

### WP5：Flow 发布治理

详细设计复用[默认 Flow 与租户自定义 Flow 实施计划](011-flow-default-and-tenant-custom-management.md)。本路线额外要求：

- 发布前生成影响清单：命中租户、客户端、当前运行 Session 数、缺失 Task/依赖和版本差异。
- 灰度至少支持按租户、客户端 allowlist；不以随机比例跨安全域混发。
- 已开始 Session 固定原版本，运行版本仍被占用时不得物理删除。
- 回滚是重新激活历史不可变版本，不允许原地修改已发布版本。
- Flow 发布、解析降级、失败关闭和回滚全部进入可靠审计。

**退出条件**：完成草稿、校验、发布、灰度、回滚和版本占用闭环；数据库不可用、Flow 无效时的行为符合 fail-closed 约定。

### WP6：企业身份联邦

社交/OIDC 主线复用[Identity Provider 平台实施计划](008-identity-provider-platform-execution-plan.md)。在其稳定后增加企业目录阶段：

1. SparkIAM 定义通用 `FederatedIdentityMapper`、`FederatedAccountLinker` 和可选 `IdentitySyncProvider` 契约。
2. Apollo 增加 LDAP/AD 连接配置、Secret 引用、连接测试、Base DN、过滤器和属性映射 allowlist。
3. 支持 JIT Provisioning、只读联邦用户、导入用户三种模式，不能隐式混用。
4. 邮箱和手机号默认不作为自动账号合并键；冲突进入人工处置队列。
5. 同步任务记录游标、批次、失败原因和最后成功时间，支持限速、暂停与重试。

**退出条件**：真实企业 OIDC 和至少一种 LDAP/AD 环境验收；账号链接和冲突负面测试通过；外部目录不可用不影响既有本地 Token 验证。

### WP7：Session、Logout、风险与 Step-up

**Session/Logout**：

- 建立按用户、域、客户端查询和撤销 Session 的产品 API。
- 支持 OIDC Back-channel Logout；记录客户端送达、失败和重试状态。
- 全局退出、单客户端退出、管理员强退和密码/风险事件撤销使用统一 Session 事件。
- Token 撤销与 Session 撤销语义分离，文档明确 JWT 已签发后的失效边界。

**风险与 Step-up**：

- SparkIAM 只定义风险信号、决策和 ACR/MFA 触发契约。
- Apollo 负责设备、IP、失败次数、客户端敏感度和业务规则。
- 风险策略不得直接读取任意请求参数；所有信号必须有可信来源和保鲜时间。
- 首期采用规则决策，不引入机器学习风险模型。

**退出条件**：管理员强退和 Back-channel Logout 可观测且可重试；高风险请求能够稳定触发 Step-up；风险服务不可用时按配置失败关闭或采用明确基线。

### WP8：按场景扩展协议

协议实施顺序由真实业务需求和安全收益决定：

| 能力 | 适用场景 | 前置条件 | 默认优先级 |
| --- | --- | --- | --- |
| PAR | 高安全 Web/政企客户端，避免授权参数暴露和篡改 | 策略流水线、请求对象存储、互操作测试 | 高 |
| Device Authorization | CLI、电视、输入受限设备 | 设备码存储、轮询限流、用户确认 UI | 中高 |
| Token Exchange | 服务委托、跨系统 audience 交换 | actor/audience 模型、策略和审计 | 中高 |
| DPoP | Native/公共客户端令牌绑定 | JWK proof、nonce/replay 存储、客户端兼容 | 中 |

每项协议必须独立 ADR、威胁模型、客户端和租户准入开关，不得因 Keycloak 已支持而直接进入开发。

### WP9：Java 17 / Spring Boot 3 兼容线

**策略**：维护当前 Java 8/Spring Boot 2 主线，同时建立下一代主版本，不在现有次版本中直接迁移 `javax.servlet` 到 `jakarta.servlet`。

**建议步骤**：

1. 盘点核心模块对 Java 8、Servlet 和 Spring API 的真实依赖。
2. 保持 `iam-core`、`iam-flow`、协议模型尽量无框架，并用多 JDK CI 验证。
3. 评估分别发布 `iam-spring-web-javax` 与 `iam-spring-web-jakarta`，或采用主版本分支。
4. 在下一代分支升级 Java 17、Spring Boot 3、Jakarta、依赖和安全扫描基线。
5. Apollo 通过兼容适配层和双环境验证迁移，不与协议功能大版本同时切换。

**退出条件**：形成正式兼容矩阵和迁移手册；Java 8 维护线有明确停止新增功能日期；下一代版本通过相同协议合同测试。

## 8. 关键依赖与发布顺序

跨仓库变更统一遵循以下顺序：

1. SparkIAM 新增向后兼容的接口、默认实现、契约测试和文档。
2. 发布可追溯的 SparkIAM 版本，不允许 Apollo 长期依赖未标识的本地 SNAPSHOT。
3. Apollo 引入新版本并实现 Adapter；默认保持功能关闭或仅影子执行。
4. 执行 MySQL/Kingbase 等价迁移和回滚演练。
5. 在测试环境启用，再按平台管理员、内部租户、指定客户端逐级灰度。
6. 观察一个完整 Token/Session 最大生命周期后，才移除旧读取路径或旧 Key。
7. 功能稳定后更新知识库、ADR 和运维手册，再关闭实施计划任务。

版本矩阵至少记录：

| SparkIAM | Apollo User Center | 数据库版本 | 功能开关 | 支持状态 |
| --- | --- | --- | --- | --- |
| 当前稳定版 | 当前稳定版 | 当前 Schema | 关闭新能力 | Baseline |
| 新兼容版 | 旧 Apollo | 当前 Schema | 不启用 | 必须可启动 |
| 新兼容版 | 新 Apollo | 新 Schema | 灰度 | Candidate |
| 下一代主版 | 迁移分支 | 新 Schema | 测试环境 | Preview |

## 9. 测试与质量门禁

| 层级 | 必须覆盖 |
| --- | --- |
| 单元测试 | 值对象、不变量、策略顺序、Key 状态机、事件脱敏、Flow 校验 |
| 契约测试 | SparkIAM SPI 默认兼容、Apollo Adapter、跨版本序列化 |
| HTTP 集成 | OAuth/OIDC 正常与错误响应、Cookie/Header、安全 Header、no-store |
| 存储集成 | Redis 原子消费、Refresh 并发、Outbox、MySQL/Kingbase 等价行为 |
| 安全测试 | 跨域、重放、Scope 提升、SSRF、错误 JWK、密钥泄露、策略绕过 |
| 故障测试 | Redis/DB/KMS/消息通道不可用、节点重启、事件积压、旧 Key 验证 |
| 互操作测试 | 主流 Web、BFF、服务客户端、OIDC Conformance、真实 IdP sandbox |
| 性能测试 | 策略链、Token、JWK 刷新、批量 Session 撤销、Flow 解析 |

发布门禁：任何安全负面测试失败、审计不可追溯、数据库双栈不一致或回滚演练未通过时，不得进入生产灰度。

## 10. 灰度、回滚与运行手册

### 10.1 灰度维度

- 平台内部管理员。
- 指定测试租户。
- 指定客户端 allowlist。
- 指定协议事件或策略 ID。

禁止使用无法解释的全局随机比例对身份安全规则灰度；同一个安全域和客户端在一次完整会话内必须保持一致策略版本。

### 10.2 回滚原则

- SparkIAM 兼容 SPI 回滚：Apollo Adapter 保留旧接口实现一个发布周期。
- 数据库回滚：使用前滚修复优先；涉及不可逆数据变化时先建立快照和校验脚本。
- 策略回滚：重新绑定上一不可变版本，不直接修改已发布版本。
- Flow 回滚：恢复历史发布版本，新会话生效，旧 Session 继续使用固定版本。
- Key 回滚：重新激活仍处于安全重叠窗口的 Key；已确认泄露的 Key 禁止恢复。
- 审计通道故障：协议可继续还是失败关闭必须按事件等级预先定义，不能临时人工决定。

### 10.3 必备运行手册

- 策略误拒绝紧急回滚。
- KMS/Vault 不可用和签名 Key 紧急切换。
- Redis Session/Flow 状态异常。
- Outbox 积压、死信和重放。
- 跨租户会话或审计数据疑似泄露处置。
- Identity Provider 证书、Secret 和上游 endpoint 变更。

## 11. 风险与缓解

| 风险 | 影响 | 缓解措施 |
| --- | --- | --- |
| 把 Apollo 租户模型下沉 SparkIAM | 通用内核被产品数据模型锁定 | 只下沉 opaque `SecurityDomainRef`，映射留在 Apollo |
| 策略流水线过度动态化 | 安全规则不可预测、难以审计 | 代码注册策略和 schema allowlist；拒绝任意脚本/类名 |
| 规则迁移期间双重执行不一致 | 同一请求出现不同判断 | 影子模式只比较不裁决；正式启用时保证唯一权威链 |
| Key 轮换窗口计算错误 | 新旧 Token 验证失败 | 以最大 Token/缓存生命周期计算，轮换前自动校验 |
| Outbox 引入数据库压力 | 协议延迟增加 | 同事务轻量写入、批量异步投递、分区和保留策略 |
| `authorization-server` 模块继续膨胀 | 变更影响面扩大 | 模块化单体、端口契约、ArchUnit、粗粒度 bounded context |
| Java 17 升级与协议功能同时发布 | 故障难以定位 | 独立主版本和独立迁移窗口，共用合同测试 |
| 追逐 Keycloak 功能数量 | 延迟核心治理交付 | 每项高级协议要求业务 owner、场景、威胁模型和 KPI |
| 文档与实现漂移 | 错误接入和运维操作 | 公共 SPI 变更必须同步 README、知识库、ADR 和计划状态 |

## 12. 关键架构决策

### ADR-01：使用通用安全域引用，不引入 Realm 实体

**状态**：Proposed。

**背景**：Keycloak 以 Realm 作为用户、客户端、策略和配置边界；Apollo 已有租户模型，SparkIAM 当前通过通用 `OauthContext.attributes` 携带 host-specific 信息。

**决策**：SparkIAM 增加 opaque `SecurityDomainRef` 和传播契约；Apollo 将 tenant 映射为安全域。SparkIAM 不定义租户生命周期、组织或 Realm 配置实体。

**正面后果**：提高跨协议一致性，避免字符串 attribute 漂移，同时保持通用性。

**负面后果**：迁移期存在新旧上下文双写，需要额外诊断和兼容测试。

**备选方案**：复制 Keycloak RealmModel。拒绝，原因是与 Apollo 现有租户聚合重复，并会污染通用内核。

### ADR-02：保留 Spring Bean + 显式 SPI，不复制 Keycloak Provider 容器

**状态**：Proposed。

**决策**：继续使用 Spring 装配和显式接口；新增 Extension Descriptor、配置 schema、依赖声明、能力发现、健康状态和启动诊断。

**正面后果**：符合现有技术栈，降低第二套依赖注入、生命周期和事务容器的维护成本。

**负面后果**：非 Spring 宿主需要自行提供轻量 Registry；扩展隔离能力弱于独立插件进程。

**备选方案**：完整实现 ProviderFactory/Session 容器。拒绝，当前规模和部署形态不足以抵消复杂度。

### ADR-03：Apollo 保持模块化单体，安全审计采用事件驱动

**状态**：Proposed，与既有“模块化单体优先”ADR 一致。

**决策**：管理、身份、联邦和 IAM runtime 保持同一部署单元，通过应用端口和包依赖隔离；只有审计投递、外部 IdP 调用和批量同步采用异步事件。

**正面后果**：事务边界清晰，部署和调试成本可控。

**负面后果**：单体发布影响面仍较大，需要严格的模块门禁和灰度能力。

**备选方案**：立即拆分认证、联邦、审计微服务。暂不采用，当前缺少独立扩缩容和团队边界证据。

### ADR-04：高价值安全审计使用事务 Outbox

**状态**：Proposed。

**决策**：认证、策略拒绝、密钥、绑定、Flow 发布和 Session 撤销等事件与业务状态在同一事务写入 Outbox，再异步投递。

**正面后果**：避免业务提交成功但审计静默丢失，可重放和可追踪。

**负面后果**：增加表、调度器、消息积压和幂等消费的运营复杂度。

**备选方案**：继续同步 best-effort 保存。拒绝用于合规安全事件，可保留用于普通指标。

### ADR-05：Java 8 维护线与 Java 17 下一代线分离

**状态**：Proposed。

**决策**：当前主线继续 Java 8/Boot 2 安全维护和兼容增强；下一代主版本迁移 Java 17/Boot 3/Jakarta，不在次版本中原地切换。

**正面后果**：降低 Apollo 和现有使用方的迁移风险，可复用同一协议合同测试。

**负面后果**：一段时间内需要双线 CI、依赖维护和文档。

**备选方案**：当前主线直接升级。拒绝，Servlet 命名空间和依赖变化造成的破坏面过大。

## 13. 责任角色

| 角色 | 主要责任 |
| --- | --- |
| SparkIAM 维护者 | 通用 SPI、协议实现、兼容性和契约测试 |
| Apollo IAM Runtime 负责人 | Adapter、安全域传播、策略接入、Session/Flow 运行时 |
| Apollo Administration 负责人 | 策略、Key、Flow、IdP 的管理命令和数据模型 |
| 前端负责人 | 管理控制面、发布/灰度/回滚交互和敏感字段保护 |
| 安全负责人 | 威胁模型、策略基线、Key 和审计门禁 |
| DBA/运维 | 双库迁移、Outbox、KMS、监控、容量和演练 |
| QA | 协议矩阵、故障测试、互操作和发布证据归档 |

每个 WP 开始前必须指定唯一 owner；跨仓库工作由主任务 owner 维护版本矩阵，不能以“等待另一个仓库”作为无期限阻塞状态。

## 14. 里程碑验收

### M1：安全治理底座完成（约第 2 个月）

- ST0、ST1、ST2 和 KT1 的退出条件全部满足，发布包 A、B 均有可追溯版本和验收记录。
- 类型化安全域覆盖核心协议链路。
- 首批协议策略从散点规则迁入策略链。
- Managed Key/文件 Provider 契约和轮换演练完成；生产 KMS/Vault/HSM Adapter 可后续交付。
- 高价值审计进入 Outbox。
- CI 产出协议兼容和安全负面测试报告。

### M2：产品控制面完成（约第 6 个月）

- Flow 具备校验、发布、灰度、回滚和影响分析。
- Identity Provider 平台完成 JustAuth/OIDC 生产闭环。
- Session 管理、Back-channel Logout 和基础 Step-up 上线。
- 策略、Key、Flow、IdP 的操作均可审计和回滚。

### M3：企业和下一代能力完成（约第 12 个月）

- 至少一种 LDAP/AD 企业目录完成真实环境验收。
- 至少一个高级协议按真实业务场景上线，而不是仅完成代码实现。
- Java 17/Boot 3 预览版通过与 Java 8 主线相同的协议合同测试。
- 形成 Java 8 维护周期和下一代迁移时间表。

## 15. 总体完成定义

本计划不能仅以代码合并作为完成，必须同时满足：

1. 公共 SPI 有文档、默认实现、契约测试和兼容说明。
2. Apollo 产品能力有权限、审计、灰度、回滚和运维手册。
3. MySQL 与 Kingbase 迁移和回滚演练通过。
4. 标准协议、负面安全、故障和性能门禁通过。
5. 不再存在可复用的明文 Secret 配置；本地模板使用环境变量或 Secret Store 占位。
6. README、知识库、ADR 和实施计划状态与代码一致。
7. 每个上线能力至少完成一次真实客户端或真实 IdP 验收。

## 16. 评审清单

- [ ] SparkIAM 与 Apollo 的能力边界是否得到双方维护者确认。
- [ ] P0 指标是否以生产或等价压测基线补齐。
- [ ] 安全域解析优先级和跨域失败行为是否冻结。
- [ ] 策略合并、排序、拒绝优先和灰度规则是否冻结。
- [ ] Key 状态机、轮换窗口和紧急撤销流程是否由安全/运维确认。
- [ ] 高价值安全事件清单、RPO、留存和访问权限是否确认。
- [ ] Flow 与 Identity Provider 子计划是否已指定 owner 和里程碑。
- [ ] 高级协议是否有明确业务 owner、客户端和验收场景。
- [ ] Java 8 维护线和 Java 17 下一代线的成本是否被接受。

2026-08-16 起，本文以 `In Progress` 记录用户授权后的实现进度；该状态不表示上述评审清单已通过。正式发布前仍需完成评审签署，并为 WP0-WP9 填写测试证据、发布版本、迁移脚本和回滚结果；长期有效的结论同步到知识库，本文保留执行状态和交付证据。
