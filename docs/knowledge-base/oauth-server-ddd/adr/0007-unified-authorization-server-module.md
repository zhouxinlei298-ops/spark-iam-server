# ADR-0007：administration 与 authorization 运行时统一为单个 `authorization-server` Maven 模块

## Status

Accepted

## Context

ADR-0004 和 README 原计划将管理面（`administration`）与授权协议/认证运行时（`authorization-server`）拆为两个独立 Maven 模块，并在阶段 5 由 `oauth-server` 重命名为 `bootstrap` 启动装配模块（ADR-0005）。

阶段 5 实施中发现：`administration` 与 `authorization` 运行时存在紧密的运行时交互——约 19 个管理文件引用授权运行时类型（登录事件 `LoginEvent`、MFA 验证 `MfaVerificationService`/`MfaPolicyService`、三方登录 `ThirdLoginApplicationService`、Token 签发 `ApolloTokenIssuerService`、社交密钥/回调工厂、`ApplicationScopeDecision` 等），以及 `authorization.shared` 的配置与租户上下文。这些交互涉及登录、MFA、Token 等安全/权限模型语义。

若坚持拆分，需要为每一处反向依赖引入 SPI 端口、反向契约或事件解耦，且 `authorization.shared.*` 多为带 `@ConfigurationProperties`/`@Component` 的框架配置 Bean，不符合 `shared-kernel`「禁止 Spring Bean」契约，必须额外重构。收益是更细的 Maven 边界，成本是大量桥接代码与抽象层。

参照业界成熟实践：Keycloak 的 `services` 模块同时承载 OAuth/OIDC 协议端点、Admin REST API、认证交互、联邦运行时和启动类（`KeycloakApplication`），通过 SPI、事件总线和包边界组织，而非把管理与协议拆为两个 Maven 模块。管理与协议的运行时耦合足够紧密，强行物理拆分会制造远超收益的桥接复杂度。

## Decision

1. 改变原计划的一级模块边界：**将 `administration` 与 `authorization` 运行时统一在单个 Maven 模块 `authorization-server` 内**（即原 `oauth-server` 重命名为 `authorization-server`），对齐 Keycloak `services` 模块的组织方式。
2. 该模块同时承载：
   - 管理面全部子域（Application、Identity、Organization、Access、Federation Configuration、Platform）；
   - 授权运行时全部子域（Protocol、Interaction、Authentication、Federation Runtime、SSO）；
   - 启动类 `UserCenterApplication` 与进程级装配配置；
   - 可执行 Jar 制品（`finalName`/`spring.application.name`/服务名/端口/外部路由保持 `apollo-user-center`）。
3. 模块内部边界不再依赖 Maven，改由 **ArchUnit 包级守卫**强制：
   - 授权运行时不读取管理面 Entity/Mapper/Repository（已有 `StageOneArchitectureGuardTest` 锁定）；
   - BFF 包与 `BffController` 不依赖授权服务器/SSO 内部类型（已有 `BffIsolationGuardTest` 锁定）；
   - 管理面与授权运行时之间的反向调用限制在运行时编排与事件通知范围内，不越过持久化与协议契约边界。
4. 本 ADR **修订** ADR-0004（不再保留 `administration` 与 `authorization-server` 两个独立业务模块）和 ADR-0005（暂不拆出独立 `bootstrap` 装配模块；`authorization-server` 同时承担启动与装配职责）。

运行时包原称 `authorization`；其实际 SparkIAM 集成已由 [ADR-0010](../../../architecture/oauth-server-ddd-modularization/adr/0010-single-iam-integration-context.md) 收敛为 `org.apollo.oauth.iam`。本 ADR 中的“authorization 运行时”在职责含义上仍指该 IAM 运行时，不表示保留旧包名。

## Consequences

### Positive

- administration ↔ authorization 的运行时反向依赖在同一 Maven 模块内合法，不再阻塞模块化推进，也不需要为反向调用一次性引入大量 SPI/事件桥接。
- 与 Keycloak 成熟实践一致：运行时耦合紧密的面放在同一部署单元，按包/SPI/事件组织，而非按 Maven 强行物理隔离。
- 阶段 5 可快速收敛：`oauth-server` 重命名为 `authorization-server` 即满足「原 `oauth-server` 不再作为 Maven 模块存在」的核心退出条件。
- `user-web-bff`、`shared-kernel`、`administration-api` 已是独立 Maven 模块，外部契约边界不受影响；未来 `user-web-bff` 物理拆出仍只需调整依赖。

### Negative

- 管理面与授权运行时在同一 Maven 模块，无法用 Maven 编译期依赖检查防止两者间的实现级耦合；只能依赖 ArchUnit 包级守卫与代码评审。
- 启动/装配与业务共处一模块，`bootstrap` 装配模块的「单一 Composition Root」优势暂不可得，依赖方向由包级规则而非 Maven 依赖图保证。
- 若未来出现独立团队、独立发布节奏或独立扩缩容需求，仍需重新评估拆分（见阶段 8 触发条件）。

## Alternatives Considered

- **坚持拆分 `administration` 与 `authorization-server` 为两个 Maven 模块（原 ADR-0004 计划）**：需先为全部反向依赖引入 SPI 端口/反向契约/事件解耦，并将 `authorization.shared` 配置 Bean 重构为非 Spring 端口；工作量大且桥接代码长期维护成本高，收益（更细的编译期边界）不足以覆盖成本。
- **保留 `oauth-server` 名称不改**：名称仍表达遗留的「oauth 服务器」语义，无法体现已收敛为统一授权服务器（含管理面）；且阶段 5 退出条件要求原 `oauth-server` 不再作为模块存在。

## 触发重新评审的条件

当下列任一条件持续满足时，重新评估是否拆分 `authorization-server` 为独立的 `administration` 与 `authorization-server` Maven 模块，并恢复 `bootstrap` 装配模块：

- 管理面与授权运行时分属独立负责团队，且代码所有权与发布节奏长期不同；
- 出现独立扩缩容或强故障隔离需求；
- ArchUnit 包级守卫频繁被绕过或无法有效约束实现级耦合。
