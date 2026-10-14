# Passkey 与附加验证实施记录

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 2026-09-11

### Phase 0：盘点与决策

- 已盘点 SparkIAM、Apollo 后端和 Apollo Web 中的旧 `MfaTask`、`MfaStrategy`、`MfaChallengeService`、`mfa_code`、`sys_user_mfa`、Social Flow、Extension Grant 与前端 MFA 路由。
- 已确认 `SOCIAL` 只作为主体认证结果；第三方协议、绑定解析、绑定持久化和自动注册保持独立边界。
- 已确认 Browser Password / Passkey / Social 均走 Authorization Code；本期不实现 Passkey Extension Grant。
- 已确认 Yubico 基线为 `com.yubico:webauthn-server-core:2.9.0`。

### Phase 1：`iam-authentication`

已完成：

- 新增 SparkIAM `iam-authentication` 模块，仅依赖 `iam-core`。
- 落地 `AuthenticationMethod` / `VerificationMethod`、typed command、proof、evidence、request、result、handler marker 与两个 Registry。
- Password proof 使用复制后的 `char[]` 并提供清空方法；proof 未实现 `Serializable`。
- `VerificationRequest` 强制已有 `AuthenticatedIdentity`；附加验证结果只携带 `VerificationEvidence`。
- 方法与 proof kind 错配、重复 Handler 注册和非法方法值均 fail-fast。

验证：

```bash
mvn -Dmaven.repo.local=/private/tmp/spark-iam-m2 -pl iam-authentication -am test
```

结果：`iam-core` 166 个测试、`iam-authentication` 5 个测试全部通过。

### Phase 2：`iam-webauthn`

已完成：

- 新增 `iam-webauthn` 模块，引入 Yubico `webauthn-server-core:2.9.0`。
- 定义协议无关的 challenge、credential、RP 配置 Port；公共 API 未暴露 Yubico 类型。
- `WebAuthnChallengeStore` 约定原子 claim / complete / fail；内存实现用原子 `compute` 模拟存储侧条件更新，仅用于测试。
- challenge 记录绑定 tenant、user、client、interaction、flow、RP ID、origin、purpose 与 challenge hash，不保存原始 assertion / attestation。
- `YubicoCredentialRepositoryAdapter` 校验租户、ACTIVE 状态、credentialId 与 userHandle；`YubicoRelyingPartyFactory` 配置精确 origin 与 RP ID。
- 新增 `WebAuthnCeremonyService`，封装 registration / authentication options 与 proof 校验；公共返回值保持协议无关。
- ceremony 发起新 challenge 前先使同一 interaction / purpose 的 pending challenge 失效；注册 challenge 使用 Yubico 生成的 options challenge。
- challenge hash 基于 base64url 文本计算，finish 阶段先解析 clientData，再校验 type、origin、RP 绑定和 hash。

已验证：

- challenge 双线程竞争只能 claim 成功一次。
- tenant / client / interaction / purpose 不匹配均拒绝。
- 过期、已消费、失败后的 challenge 均不能重放。
- origin / RP ID 配置拒绝 HTTP、跨域和带 path 的 origin。
- 错误租户、撤销状态和错误 userHandle 均无法通过 credential adapter 查询。
- registration / authentication options challenge 与服务端持久化 hash 一致；新 challenge 发起后旧 pending challenge 不可再查询。

验证：

```bash
mvn -Dmaven.repo.local=/private/tmp/spark-iam-m2 -pl iam-webauthn -am test
```

结果：`iam-core` 166 个、`iam-authentication` 5 个、`iam-webauthn` 7 个测试全部通过。

未完成 / 风险：

- 尚未加入真实 WebAuthn attestation / assertion 签名测试向量；当前 ceremony 测试覆盖 options 绑定与 challenge 生命周期。
- 生产 Apollo 数据库实现仍需把 claim / complete / fail 下沉为原子 SQL。
- clone warning 目前只具备状态模型，尚未接入 Apollo 审计与凭据更新链路。

### Phase 3：SparkIAM Flow

已完成：

- 新增通用 `AuthenticationTask`，通过 `AuthenticationMethodRegistry` 分派 Password / Passkey / Social Handler，不创建方法专属 FlowTask。
- 新增 `IdentityStatusValidationTask`，只校验已建立主体，不重新建立主体。
- 新增 `VerificationTask`，通过 `VerificationMethodRegistry` 分派附加验证，只产出证据，不改变身份。
- `AssuranceAssessmentTask` 位于 Verification 之后，汇总认证与附加验证证据并输出 assurance ACR / AMR。
- 默认拓扑为 `authentication -> identity-status-validation -> verification -> assurance-assessment -> consent`。
- typed authentication / verification command 由 FlowEngine 注入 transient attachment，不写入可冻结 attributes 或 FlowSession。
- 已删除 Flow adapter 与自动配置中的旧 `MfaTask`、`MfaConditionEvaluator`、`mfa` Task ID 和 `mfa-condition`。
- 已删除 `FlowContext.KEY_MFA_CODE`、`KEY_MFA_CHALLENGE_ID`。

已验证：

- Authentication typed command 分派与 transient 清理。
- Password proof 不进入 FlowSession。
- 宿主身份状态策略失败时拒绝继续。
- Passkey 在保障策略满足时默认跳过附加验证。
- Verification 完成后主体不变，只记录附加验证证据。
- Assurance 汇总 Authentication / Verification AMR。
- 默认拓扑顺序稳定且无方法专属 Task。

验证：

```bash
mvn -Dmaven.repo.local=/private/tmp/spark-iam-m2 \
  -pl iam-flow-parent/iam-authorization-server-flow -am test
```

最终结果：`iam-core` 166 个、`iam-authentication` 5 个、`iam-authorization-server` 422 个、`iam-flow` 157 个、`iam-authorization-server-flow` 36 个测试全部通过。

依赖与敏感数据检查：

- `mvn dependency:tree` 确认 `iam-authentication` 直接依赖仅 `iam-core`（测试 JUnit / Lombok 除外）。
- `iam-webauthn` 直接依赖 `iam-authentication` 与 Yubico `webauthn-server-core:2.9.0`。
- Yubico import 未出现在 `iam-authentication`、`iam-flow`、`iam-authorization-server-flow`、Boot2 / Boot3 自动配置或公共 API。
- `mfa_code`、`mfa_challenge_id`、`MfaTask`、`MfaConditionEvaluator`、`FlowTaskEnum.MFA` 与 `MFA_CONDITION` 在上述改造后的 main 源码中引用为零。
- Authentication / Verification typed command 仅进入 `transientAttachments`，freeze/thaw 测试确认不会进入 FlowSession。

未完成 / 风险：

- SparkIAM `iam-authorization-server` 内部旧 `MfaStrategy` / `MfaChallengeService` 包尚未整体删除，需在 Apollo Handler 全部切换后移除，避免破坏仍引用旧 SPI 的宿主。
- `FlowTaskResult` 尚未扩展计划中的显式 `AuthenticationRequired` / `VerificationCompleted` 子类型，当前使用现有 `Challenge` / `IdentityEstablished` / `Continue` 表达。
- Apollo 数据库 Flow 定义与自动配置迁移尚未开始。

### 下一步

1. 删除 SparkIAM 授权服务器核心中不再被宿主引用的旧 MFA runtime model，或先隔离为 deprecated compatibility package 并在 Apollo Phase 4 后移除。
2. 开始 Apollo Phase 4：`POST /oauth/interactions/resume` typed command、Social adapter、Passkey 存储、验证策略和 DDL。

### Phase 4：Apollo 接入（进行中）

已完成：

- `AuthorizationInteractionResumeRequest` 增加 typed `command` 字段，并落地 `authentication.begin`、`authentication.complete`、`verification.begin`、`verification.complete`、`verification.resend` 请求契约；所有请求 DTO 显式拒绝未知字段。
- 删除 Apollo Browser 交互中的 `/login`、`/mfa/verify`、`/mfa/resend`、TOTP enrollment 路由和对应旧请求 DTO。
- 删除旧 `AuthorizationTotpEnrollmentService` / Impl / 测试链路；认证与附加验证命令以 SparkIAM typed command 进入 transient attachment，不写入 FlowSession。
- `ExtensionAuthorizationPasswordGrantHandler` 仍只接受 PASSWORD proof；恢复参数收敛为 `interaction_reference`、`verification_method`、`verification_code`，不再接受 `mfa_code`，并在构造 typed proof 后擦除请求中的原始验证码。
- 新增 Apollo 附加验证策略 Port、快照和 `sys_application_verification_policy` 数据库适配器；策略只允许 `TOTP`、`SMS_OTP`、`RECOVERY_CODE`，且默认方法必须在允许集合内。
- 新增 `ApolloApplicationVerificationAssurancePolicy`：Passkey 认证结果默认不触发附加验证；PASSWORD 按 ALWAYS / ON_SENSITIVE / ON_HIGH_ACR 触发一个默认附加验证方法。
- 新增 TOTP、SMS OTP 和 Recovery Code 三个 `VerificationMethodHandler`，统一只返回 `VerificationEvidence`；恢复码使用租户、用户、哈希和 ACTIVE 状态的原子一次性 UPDATE 消费。
- 新增 `sys_user_verification_credential` / `sys_recovery_code` 实体与 Mapper；TOTP secret 使用部署托管 AES-GCM 加密，连续失败五次后拒绝使用。
- 0020 MySQL / Kingbase 脚本已创建 Passkey、WebAuthn challenge、附加验证凭据、恢复码、附加验证 challenge 和应用验证策略表；脚本将应用 MFA 策略映射为新的 VerificationMethod 集合，并在维护窗口直接 `DROP TABLE IF EXISTS sys_user_mfa`。
- 0020 MySQL / Kingbase 已补齐表和字段注释；注释采用短名词与枚举元数据，实体 Swagger 元数据保持同一语义，可供代码生成器直接读取。

验证：

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
mvn test -pl authorization-server \
  -Dtest=AuthorizationInteractionServiceImplTest,SparkIamSocialLoginAssemblyTest,ApolloApplicationVerificationAssurancePolicyTest,ApolloRecoveryCodeVerificationMethodHandlerTest,ApplicationVerificationPolicyAdapterTest
```

结果：13 个相关测试全部通过（交互 3、Social 装配 3、验证策略 3、策略适配器 2、恢复码 2）。

静态检查：

- Apollo `git diff --check` 通过。
- Apollo 主源码无 `com.yubico` 引用。
- 新增 Handler / 验证模块无密码、OTP、恢复码、完整 assertion 或 attestationObject 日志输出。

### Phase 4 补充：旧 MFA 管理端退役

已完成：

- 删除 Apollo 旧 `sys_user_mfa` 全链路：Entity / Mapper XML / Repository / Service / Controller / DTO / Convert / `MfaCredentialFacade` / `AdministrationMfaCredentialFacade` 共 15 个文件。
- 删除旧认证 MFA 链路：`ApolloApplicationMfaAssurancePolicy` / `ApolloTotpCredentialStore` / `ApolloSmsMfaStrategy` / `MfaPolicyService` / `MfaChallengeService` / `MfaVerificationService` / `MfaServiceImpl` / `MfaProviderConfiguration` 共 13 个文件。
- 删除旧应用 MFA 策略管理（`ApplicationMfaController` / `ApplicationMfaService`）和旧 TOTP enrollment 管理端（`PersonalController` / `PersonalService`）共 6 个文件。
- 删除对应旧测试 7 个文件；`AuthorizationInteractionServiceImpl` 移除 `withMfaPolicySnapshot` 逻辑（新 `ApolloApplicationVerificationAssurancePolicy` 通过 `ApplicationVerificationPolicyQuery` 注入，不再依赖 context attributes）。
- `TokenAdministrationOperationsDubboImpl` 中旧 MFA 查询 / challenge 接口改为返回"不要求 MFA"兼容 stub；`WorkOrderServiceImpl` 移除旧 `MfaVerificationService` 门禁。
- `WorkspaceServiceImpl` / `WorkspaceVO` / `TenantScopedTableRegistry` / 架构守卫测试中移除 `sys_user_mfa` 相关字段和表名。
- `MfaProvider` 保留，新 `ApolloTotpVerificationMethodHandler` 和 QR 生成器仍复用其 TOTP URL / 验证能力。

验证：

```bash
mvn test -pl authorization-server \
  -Dtest=AuthorizationInteractionServiceImplTest,SparkIamSocialLoginAssemblyTest,ApolloApplicationVerificationAssurancePolicyTest,ApolloRecoveryCodeVerificationMethodHandlerTest,ApplicationVerificationPolicyAdapterTest
```

结果：13 个测试全部通过；编译从 1609 → 1577 源文件，测试从 215 → 208，`git diff --check` 通过。

静态扫描确认 `sys_user_mfa`、`MfaCredentialFacade`、`ApolloApplicationMfaAssurancePolicy`、`MfaChallengeService`、`MfaVerificationService` 在 Apollo 主源码和测试中引用为零。

未完成 / 风险：

- SparkIAM 内部旧 `MfaStrategy` / `MfaChallengeService` 兼容包尚未整体删除。
- `ApolloWebAuthnRpConfigurationResolver` 仍只有接口，缺少租户与客户端绑定的生产实现。
- SMS OTP 现阶段复用宿主短信验证码存储，尚未接入 `sys_verification_challenge` 的租户 / 客户端 / interaction / purpose 绑定与原子生命周期。
- TOTP / SMS enrollment 管理流程尚未迁移到新凭据表和已登录用户管理 API。
- MySQL / Kingbase 只完成 DDL 与 SQL 静态审查，尚未执行真实数据库迁移验证。

### Phase 4 补充：SparkIAM 旧 MFA Runtime 退役

已完成：

- 删除 Boot2 / Boot3 旧 `MfaChallengeService`、`MfaStrategy`、TOTP 旧 runtime、旧 recovery 和旧 Flow completion 链路。
- 删除 `AuthorizationInteractionMfaService` 及旧 `mfaRequired()` 交互入口；Controller 不再处理固定 `mfa_code` / `mfaSubmission` 分支。
- 删除 `InteractionType.MFA`、`MfaTask`、`MfaConditionEvaluator` 和旧方法专属 Flow fixture；通用 Flow 测试改为 verification 语义。
- Flow / Redis / 交互测试同步移除旧 MFA 模型，改用 `CONSENT`、`verification` 和通用 verification command。
- SparkIAM 当前架构、Flow、边界、端点、运维、安全和示例文档已改为 Authentication / Verification 语义。

保留兼容项：

- ~~`MFA_REQUIRED`、`MFA_CODE_INVALID`、`MFA_FAILURE` 等 OAuth 协议 / 事件常量暂保留。~~
  已在 2026-09-12 「SparkIAM 兼容项收敛」中改名为 `VERIFICATION_*`。
- ~~`AuthorizationEndpointResult.MFA_REQUIRED` 及渲染路径暂保留，等待调用方完全切换到 verification 协议。~~
  已改名为 `VERIFICATION_REQUIRED` / `verificationRequired()` / `isVerificationRequired()`。
- `mfaEnabled`、`mfaChallengeTtl`、`mfaPolicy` 等配置命名和 assurance 兼容模型暂保留。
- ~~`AuthorizationInteractionOrchestrator` 的 `completeMfa()` / `resendMfa()` 门面已委托新 verification flow，但 API 名称未重命名。~~
  旧门面已删除，统一使用 `completeVerificationFlow()` / `resendVerificationFlow()`。

验证：

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home
mvn -Dmaven.repo.local=/private/tmp/spark-iam-m2 \
  -pl iam-flow-parent/iam-flow test -o
mvn -Dmaven.repo.local=/Users/zhouxinlei/Documents/maven/repository \
  -pl iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am \
  -Dtest='IamAuthorizationServerAutoConfigurationTest,IamAuthorizationServerWebAutoConfigurationTest,FlowEngineAutoConfigurationTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

结果：Flow 引擎 157 个、Boot3 指定自动装配 23 个测试通过。另验证 Redis autoconfigure 44 个、`iam-web-core` 72 个、`iam-authorization-server` 391 个、Authorization flow 36 个测试全部通过。

静态检查：

- 旧 `MfaChallenge` / `MfaStrategy` / `MfaTask` / `mfa_code` / `mfaSubmission` / TOTP 旧 runtime 引用在 SparkIAM 当前模型中清零。
- `git diff --check` 通过。
- `iam-authentication` 直接依赖仅 `iam-core`；Yubico import 只在 `iam-webauthn`。
- SparkIAM 主源码和新增认证 / Flow 模块未发现密码、OTP、恢复码、完整 assertion 或 attestationObject 日志输出。

未完成 / 风险：

- SparkIAM 配置和 assurance 兼容命名仍含 `mfa`，直接重命名会破坏宿主配置和协议客户端。
- `AuthorizationInteractionContext` 仍保留 `mfaChallengeId` 等 Web 兼容属性，需要随协议 cutover 移除。
- 本轮为静态 / 单元证据，未执行真实 Redis 竞争、浏览器、数据库或跨节点端到端验证。

下一步：

1. 进入 Apollo Web Phase 5：改造登录、Passkey 管理和附加验证页面到 `POST /oauth/interactions/resume` typed command。
2. 在 Phase 6 一并完成兼容门面退役评估、Flow topology 校验、灰度和回滚演练。

### Phase 5：Apollo Web 交互（进行中）

已完成：

- 新增统一 resume typed command 客户端契约，覆盖五个计划内命令的请求形状。
- Password 登录改为一次 `authentication.complete` resume 提交，原始密码不再先提交 `/oauth/interactions/login`，请求返回后从表单模型清空。
- 附加验证页提交和 SMS 重发改用 `verification.complete` / `verification.resend`，不再调用 `/oauth/interactions/mfa/*`。
- Browser 附加验证路由改为 `/tenant/:tenant/auth/verification`，导航契约优先识别 `verification_required`，暂兼容旧 `mfa_required` 结果。
- Apollo User Web `pnpm type-check` 通过，`git diff --check` 通过。

未完成 / 风险：

- `authentication.begin` 后端 resume 分派尚未实现，Passkey 登录的浏览器 options 获取链路未接通。
- Social authenticated resume 仍复用协议 callback 后的服务端交互状态，尚未携带 `social_callback` proof。
- TOTP enrollment 旧接口、页面和 `mfa_required` 兼容结果仍保留；已登录 Passkey 凭据管理、验证方式切换和旧管理入口清理未完成。
- 本切片只有类型检查，未执行浏览器端 WebAuthn ceremony 或真实登录端到端验证。

### Phase 4 收尾：`iam.authentication` 分层结构档改造

背景：审阅发现 `org.apollo.oauth.iam.authentication` 仍存在三类 DDD 违规——application 直接依赖
infrastructure 的 Mapper/Entity/适配器；领域规则散落在应用服务与 `@Update` SQL；领域对象持有框架类型
`AuthenticatedIdentity`。本次按结构档一次性改到位。

已完成（依赖方向）：

- application 不再引用任何 `...authentication.infrastructure.*`：`PasskeyManagementService`、
  `VerificationCredentialManagementService`、`RecoveryCodeManagementService` 改为依赖
  `CurrentSubjectProvider`、`VerificationSecretCipher`、`TotpCodeVerifier`、`WebAuthnRelyingPartyPort`、
  `SmsCodeService`、`TotpEnrollmentQrGenerator`、`RecoveryCodeGenerator` 七个应用端口，以及三个领域仓储端口。
- 新增 `application/port` 包承接出站端口，端口默认实现（`ApolloAuthenticatedSubjectResolver`、
  `VerificationSecretEncryptionService`、`MfaProviderTotpCodeVerifier`、`SmsCodeServiceImpl`、
  `SecureRecoveryCodeGenerator`、`ApolloTotpEnrollmentQrGenerator`、配置驱动的 RP 解析 Bean）全部落在
  infrastructure；`ApolloWebAuthnRpConfigurationResolver` 冗余接口被应用端口取代。
- 新增 `domain/repository` 三个端口与对应 MyBatis 适配器
  `PasskeyCredentialRepositoryImpl`、`UserVerificationCredentialRepositoryImpl`、
  `RecoveryCodeRepositoryImpl`；Entity、Mapper、`LambdaQueryWrapper`、`Instant`→时间列转换全部收敛在适配器内。
- TOTP / 短信 / 恢复码三个 VerificationMethodHandler 与已登录用户管理接口共享同一套仓储端口，持久化入口归一。

已完成（领域规则）：

- `VerificationCredential` 聚合承载「仅 ACTIVE 可用」「连续失败 5 次锁定」「锁定窗口」「待确认绑定」规则，
  Handler 改为调用领域判定而不是自行比较 `failureCount` / `lockedUntil`。
- `PasskeyCredential` + `PasskeyCredentialInventory` 承载「REVOKED 立即失效」「租户/用户归属」「设备名 1..120」
  「不得撤销最后一个生效 Passkey」规则。
- `RecoveryCodeValue` + `RecoveryCode` + `VerificationDigest` 承载「忽略大小写与空白」「固定三段五位 Base32」
  「只存摘要」「一次性消费」规则，`VerificationProofHasher` 静态工具被领域值对象取代。
- `VerificationChallengeBinding.deliveryTargetDigest()` 表达「投递目标只落摘要」，`ChallengeStatus` 枚举统一
  Challenge 生命周期状态命名。

已完成（领域纯净）：

- `AuthenticatedSubject` 不再持有 `AuthenticatedIdentity`，只保留 userId / tenantId / clientId / username /
  displayName 与 `accountName()`、`resolvedDisplayName()`；框架身份到该快照的映射由
  `ApolloAuthenticatedSubjectResolver` 完成。

已完成（守卫与测试）：

- 新增 `AuthenticationLayeringGuardTest`：application 不得引用 infrastructure、domain 不得引用
  application/infrastructure 与框架或第三方库、interfaces 不得引用 infrastructure。
- 新增领域测试 `VerificationCredentialTest`、`PasskeyCredentialInventoryTest`、`RecoveryCodeValueTest`
  与仓储适配器测试 `UserVerificationCredentialRepositoryImplTest`、`RecoveryCodeRepositoryImplTest`、
  `PasskeyCredentialRepositoryImplTest`（含「只落摘要」「覆盖或新建」「条件更新返回 false」断言）。

验证：

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 1.8)
mvn -o test -pl authorization-server
```

结果：905 项测试通过（Failures 0 / Errors 0 / Skipped 1），`BUILD SUCCESS`；架构守卫
（`AuthenticationLayeringGuardTest`、`StageOneArchitectureGuardTest`、
`SharedInfrastructureIsolationTest`——2026-09-14 起已收回为“shared 不得依赖 Web BFF”1 条，
`InternalPackageIsolationTest`、`SpringBeanConstructorConvergenceTest`、`PhaseZero`/`PhaseSix`、
`HttpRequestDtoBoundaryTest`、`TenantScopedTableRegistryArchitectureTest`、
`AuthenticationMapperDialectContractTest`）20 项全绿；`git diff --check` 通过。

未完成 / 风险：

- 本档只覆盖「依赖方向 / 领域规则 / 领域纯净」三项；HTTP 响应 DTO 仍由应用层内嵌视图类充当
  （缺少 `interfaces/http/response`），`infrastructure/mfa/*` 命名仍沿用退役 MFA 术语，端口与值对象的
  包内组织仍有收敛空间。
- `PasskeyManagementService` 仍在该应用服务内用 Jackson 解析 SparkIAM 返回的 options JSON；后续可抽为端口。
- 以上均为静态与单元证据，未执行真实数据库迁移、浏览器 ceremony 或跨节点端到端验证。

### Phase 4 收尾：交互展示契约与三项低风险收敛

已完成（交互展示契约，§7.8 / §11.2 后端侧）：

- `LoginInteractionVO` 移除 `mfaRequired` / `mfaChannel` / `mfaMaskedTarget` / `mfaResendAvailable` /
  `mfaResendAfterSeconds`，改为 `authenticationMethods`、`expectedAction`（AUTHENTICATE/VERIFY/CONSENT）、
  `verificationRequired`、`verificationMethod`、`verificationMethods`、`verificationMaskedTarget`、
  `verificationResendAvailable`、`verificationResendAfterSeconds`。
- `ApplicationLoginInteractionPolicyResolver` 把租户登录方式映射为 SparkIAM 主体认证方法（PASSWORD / PASSKEY /
  SOCIAL），不再透出旧 MFA 布尔值。
- `AuthorizationInteractionServiceImpl#getInteraction` 从 Flow 暂停时保存的公开挑战数据
  （`interaction_challenge_data`）投影附加验证信息；只有公开字段进入展示模型，判定与 fail-closed 语义不变。
- `TenantInteractionPageUrlResolver` 把 `VERIFICATION_REQUIRED` 解析到 `/tenant/{tenant}/auth/verification`。
- 新增 `verification.begin` 分派：Apollo 只提交 `VerificationCommand.begin(method)`，方法合法性与允许集合由
  Flow 与注册表判定；`FlowScenarioGenerator`、装配测试同步对齐新常量。

已完成（SparkIAM 方法选择）：

- `AssuranceDecision` 增加允许方法集合与“方法 -> 脱敏目标”映射，并新增
  `required(defaultMethod, allowedMethods, maskedTargets, publicAttributes)` 工厂。
- `VerificationTask` 在挑战数据中输出 `allowedMethods` / `maskedTargets`；`resume` 与 `initiate` 都接受
  `verification.begin` 在允许集合内切换方法，集合外的方法返回 `verification_method_mismatch`。
- `ApolloApplicationVerificationAssurancePolicy` 依据策略允许集合与当前主体可用目标生成允许方法；SMS 无可用
  手机号时不进入集合，全部不可用时保持“无需附加验证”的既有语义。

已完成（低风险收敛）：

- 新增 `interfaces/http/response` 响应 DTO（Passkey 注册 options / 凭据、附加验证凭据、TOTP 与短信绑定、
  恢复码批次与状态），两个 Controller 不再直接返回应用层内嵌视图对象。
- `infrastructure/mfa/*` 迁移为 `infrastructure/totp/*`：`MfaProvider` → `TotpProvider`、`MfaConfig` →
  `TotpConfig`、`MfaAlgorithm` → `TotpAlgorithm`、`MfaProviderTotpCodeVerifier` → `TotpProviderCodeVerifier`，
  装配 Bean 更名为 `totpProvider()`。
- `PasskeyManagementService` 不再直接使用 Jackson：新增 `application/port/WebAuthnOptionsReader` 端口，由
  `infrastructure/webauthn/JacksonWebAuthnOptionsReader` 适配，解析失败不泄露原始 JSON。
- SparkIAM 重新安装到共享本地仓库；Apollo 同步修正 `com.github.sparkzxl.iam.server.mfa.assurance` →
  `server.assurance`、`AuthorizationInteractionOrchestrator` 构造器与 `VerificationMethodRegistry` 注入。

验证：

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 1.8)
mvn -o test -pl authorization-server            # apollo-user-center
mvn -o -pl iam-web-core,iam-authorization-server,iam-flow-parent/iam-authorization-server-flow,\
iam-flow-parent/iam-flow,iam-spring-boot2-parent/iam-redis-spring-boot-autoconfigure -am test   # spark-iam
```

结果：Apollo 912 项测试通过（Failures 0 / Errors 0 / Skipped 1）；SparkIAM 相关模块
166 / 7 / 2 / 391 / 157 / 38 / 72 项测试通过，仅 `iam-spring-web` 的
`OAuth2ProtocolMvcGoldenTest.introspectionRefreshTokenUsesRefreshLifecycleMatchesSharedVector` 失败——该失败在
干净 HEAD worktree 上同样存在，与本改造无关。两仓 `git diff --check` 通过。

未完成 / 风险：

- 前端仍需按新契约改造：`LoginInteractionVO.verification*`、`verificationMethods`、`verification.begin`、
  `/admin/authentication/verification-credentials` 与 otpauth URI 本地渲染（Phase 5 范围）。
- `user_choice_allowed` 列仍未进入策略快照，当前以“允许集合大小 > 1”作为可选信号。
- `infrastructure/totp/*` 类名已收敛，但 `sharedkernel.mfa.*`、`sys_application_mfa` 策略迁移与
  `mfa-enabled` 等配置键仍保留旧命名（属既有配置契约）。
- 本切片为静态与单元证据，未执行浏览器、真实数据库或跨节点验证。

### Phase 5：Apollo Web 交互与凭据管理（2026-09-12 续）

### Phase 4 收尾：0020 认证切换表的多租户拦截器契约

背景：MyBatis-Plus 租户拦截器（`sparkzxl-mybatis-starter` 的 `GlobalLineHandlerInterceptor`）会对
`mybatis-plus.data.ignore-table` 之外的所有表追加 `tenant_id = RequestLocalContextHolder.getTenantId()`。
0020 新增的六张表都带 `tenant_id`，且会被 Passkey 登录、交互 Flow 恢复、Token 端点直接授权等
**不一定存在 RequestLocal 租户**的上下文访问；此时隐式条件会退化为空租户，使查询/更新静默失效
（例如 TOTP 校验报“凭据不可用”、challenge 无法消费、策略评估被跳过）。

已完成：

- 六个 Mapper（`PasskeyCredentialMapper`、`WebAuthnChallengeMapper`、`VerificationChallengeMapper`、
  `UserVerificationCredentialMapper`、`RecoveryCodeMapper`、`ApplicationVerificationPolicyMapper`）统一加
  类型级 `@InterceptorIgnore(tenantLine = "true")`，并在类注释中写明关闭隐式拼接的原因。
- 租户隔离改为显式契约：查询/认领/覆盖语句一律显式绑定 `tenant_id`（必要时再加 client / interaction /
  method / user）；按不透明主键流转的语句（challenge 的 complete/fail、按已按租户读取的凭据主键更新的
  activate/recordFailure/recordSuccess）由认领或读取阶段完成租户校验。
- 新增 `AuthenticationMapperTenantContractTest`：断言 0020 表 Mapper 必须带类型级忽略注解、自定义 SQL
  必须显式绑定 `tenant_id` 或登记在白名单（含原因），并断言解析必须真实扫描到 ≥15 条方法以防测试空跑。

验证：`mvn -o test -pl authorization-server` → 914 项通过（Failures 0 / Errors 0 / Skipped 1）；`git diff --check` 通过。

未完成 / 风险：

- `WebAuthnCredentialStore.findByCredentialId` 走 BaseMapper 的 credentialId 查询，关闭隐式拼接后由
  `YubicoCredentialRepositoryAdapter` 的 `tenantId.equals(record.tenantId())` 兜底；该兜底必须保留。
- 未执行真实 MySQL / KingbaseES 查询验证 `@InterceptorIgnore` 生效效果，属静态 + 单测证据。

### SparkIAM 租户契约口径：保留显式 `tenantId`（`securityDomain` 改名已评估并回滚）

评估过程：曾按 ADR-0011 第 6/7 条把 `iam-authentication`、`iam-webauthn`、`FlowContext` 的
`tenantId` 改名为 `securityDomain`（并把 `KEY_TENANT_ID` 改为 `KEY_SECURITY_DOMAIN`），改动已在本机验证
（SparkIAM 相关模块 166/7/7/2/391/157/38 全绿）。评估结论与决策：

- 改名会把框架契约从“显式租户标识”降级为只表达“不透明隔离维度”，而本产品需要一个**通用、显式**的
  租户契约（宿主、SSO 隔离、审计、凭据归属都需要按租户定位），因此 `securityDomain` 概念不再采用；
- Apollo 侧另有约 100 处 `RequestLocalContextHolder.getTenantId()`（95% 在 administration 管理面）
  依赖宿主 ThreadLocal 租户语义，改名会把这些调用点与认证上下文绑定点的键一致性风险成倍放大
  （典型缺陷是短信验证码发送/校验缓存键漂移）；
- 因此**保留显式 `tenantId` 契约**：`AuthenticationRequest`、`AuthenticationBeginRequest`、
  `AuthenticationEvidence`、`VerificationRequest`、`VerificationEvidence`、`WebAuthn*` 记录与 Port
  继续使用 `tenantId`；`FlowContext.KEY_TENANT_ID = "tenant_id"` 继续作为宿主属性键；
  `IdentityPrincipal.securityDomain` 仍按 ADR-0011 作为 SSO 会话隔离维度，两者并存但职责不同。

回滚执行：`spark-iam` 工作区已 `git restore` 回到已提交的 `ff1abf4`（`securityDomain` 残留 0，
`KEY_TENANT_ID` 恢复），并把该版本重新安装到共享本地仓库；Apollo `clean test-compile` BUILD SUCCESS，
`mvn -o test -pl authorization-server` → 914 项通过（Failures 0 / Errors 0 / Skipped 1）。

遗留说明（非阻塞）：

- `iam-authentication` / `iam-webauthn` 的 `tenantId` 字段是**宿主租户标识的显式契约**，不再视为违规；
  “框架不得拥有宿主业务数据/表”这一条仍成立（框架内无 `@TableName`、无租户表、无持久化）。
- `FlowContext.KEY_TENANT_ID` 由宿主填入；框架侧缺失该值时 `AuthenticationTask` 直接返回
  `tenant_required` 失败（fail-closed），不得回退读取其他键。
- 若未来要统一为 `securityDomain`，必须同时提供宿主属性键的显式映射与 FlowSession 一次性失效方案，
  并按 ADR-0011 第 7 条禁止兼容读取。

已完成：

- 交互契约对齐：`AuthorizationInteractionView` 增加 `verificationMethods` / `verificationResendAfterSeconds` /
  `authenticationMethods` / `expectedAction`；新增 `normalizeVerificationMethods()` 与 `verificationProofKind()`；
  `navigateToAuthorizationResult` 只识别 `verification_required`，旧的 `mfa_required` 结果被显式拒绝。
- 附加验证页：`src/views/oauth/mfa/index.vue` → `src/views/oauth/verification/index.vue`，支持多验证方式切换
  （`verification.begin`，切换失败回退到原方式）、TOTP/SMS 六位码与恢复码格式校验、SMS 冷却倒计时与重发；
  删除已无后端实现的 `verification/enroll` 路由与 `mfa/enrollment.vue`。
- 登录页：`mfa_enrollment_required` 分支改为 `verification_enrollment_required` 并给出明确提示，不再跳转到已删除的
  交互内绑定页；`navigateToTotpEnrollment` 一并删除。
- 凭据管理对齐 `/admin/authentication/**`：新增 `src/api/verification-credentials.ts`（TOTP 绑定发起/确认、短信绑定
  发起/确认、解绑、恢复码生成/状态/作废），`security-settings` 与新增 `sms-verification-modal.vue`、
  `recovery-codes.vue` 全部改用该 API；删除 `/admin/personal/mfa/*`、`/admin/user-mfa/resetTotp` 等已下线路径与
  用户管理页“重置TOTP”动作（后端已无对应端点）。
- 二维码：新增 `src/utils/qr-code.ts`，用 `qrcode` 在前端本地把 otpauth URI 渲染为 PNG data URL；
  TOTP 绑定弹窗改为展示该二维码并提供手动添加链接，服务端不再返回图片。
- 测试：新增 `verification-credentials.spec.ts`（路径与请求体断言）、`qr-code.spec.ts`（本地渲染、空值拒绝、
  otpauth 识别）、`verification-methods.spec.ts`（方法归一化与 proof kind）；`oauth-interaction.spec.ts` 增加
  `verification_required` 路由、旧 `mfa_required` 拒绝与 fallback 参数用例。

验证：

```bash
pnpm run type-check     # vue-tsc --noEmit --skipLibCheck
pnpm exec vitest run
```

结果：`vue-tsc` 通过；vitest 20 个文件 / 74 项测试全部通过；`git diff --check` 通过。

未完成 / 风险：

- WebAuthn Conditional UI（`mediation: conditional` 自动填充）尚未接入，当前仍是按钮触发；Phase 6 需在真实浏览器
  验证点击登录、取消重试与无 Passkey 回退。
- 交互内绑定页已移除：策略要求附加验证但用户未绑定且无其他可用方式时，登录会以验证失败结束（错误提示引导到
  「安全设置」）；是否需要在授权交互内提供受控绑定入口需产品确认。
- 新增运行时依赖 `qrcode@1.5.4`（+ `@types/qrcode` 开发依赖），`pnpm-lock.yaml` 已同步；依赖来自既有私有 registry。
- `userChoiceAllowed` 仍以“允许集合大小 > 1”近似，前端不再额外判断。
- 以上为类型检查与单元证据，未执行真实浏览器 WebAuthn ceremony 或端到端登录验证。

### 2026-09-14 T-27：标准验证共享内核与 Apollo Flow 宿主边界

已完成：

- SparkIAM 将认证/附加验证证据纯投影下沉为 `FactorEvidenceProjector`，并把
  `KEY_HOST_AUTHENTICATION_METHOD` / `KEY_FACTOR_EVIDENCE` 归位到
  `TrustedInteractionAttributes`；Apollo 非 Flow 认证/验证路径不再引用 Flow adapter 类型。
- SparkIAM 新增 `StandardVerificationOrchestrator`，统一方法调度、method/subject/tenant/client
  绑定校验、证据累积与 ACR/AMR 投影；Flow `VerificationTask` 消费同一内核。该标准路径面向未来
  非 Flow SparkIAM 宿主，不在 Apollo 启用。
- 明确 Apollo User Center 的 Flow 宿主边界：`authentication.begin`、`verification.begin`、
  `verification.resend`、`verification.complete` 在无 `flowSessionReference` 时均 fail-closed。
  Apollo 不创建无 Flow 引用的 Passkey 登录挑战，`sys_webauthn_challenge.flow_session_reference`
  仍保持非空约束。
- 框架层 `AuthenticationBeginRequest#flowSessionReference` 允许为空，供未来非 Flow 宿主把 WebAuthn
  challenge 绑定到服务端 interaction；注册 ceremony 在框架层仍要求 Flow 引用。

验证：

```bash
# SparkIAM（JDK 8，先 install 到 /Users/zhouxinlei/Documents/maven/repository）
mvn -o install -pl :iam-authentication,:iam-authorization-server,:iam-authorization-server-flow,:iam-webauthn -am -DskipTests
mvn -o test -pl :iam-authentication,:iam-authorization-server,:iam-authorization-server-flow,:iam-webauthn -am
mvn -o test -pl :iam-spring-boot-autoconfigure -am

# SparkIAM Boot3（JDK 21）
mvn test -pl :iam-spring-boot3-autoconfigure -am

# Apollo（JDK 8，消费重新安装后的 SparkIAM 快照）
mvn -o clean test -pl authorization-server
```

结果：SparkIAM 核心相关模块 BUILD SUCCESS；Boot2 autoconfigure 141 项通过；Boot3 autoconfigure
111 项通过；Apollo authorization-server 1005 项通过（Failures 0 / Errors 0 / Skipped 1）。
用例口径：框架层覆盖 Passkey 认证 begin 无 Flow 会话、注册仍要求 Flow 会话、共享内核主体不匹配
拒绝；Apollo 层覆盖无 Flow 会话的 Passkey begin 与附加验证 complete 均 fail-closed。

未完成 / 风险：

- 未执行真实浏览器 WebAuthn ceremony、HTTPS 混合设备验证，或 Apollo Flow 版 8701 端到端演练；
  这些仍按总体清单 T-15 / T-17 / T-20 / T-22 口径另行验收。


### 2026-09-15：OauthContext / FlowContext 收敛与原始异常保留

#### 决策

- `OauthContext` 是 Apollo 授权链路的唯一可信租户与客户端来源；协议入口与交互入口仍通过 `OauthContextManager` 一次性绑定。
- `ApolloOauthContextBinder` 仍是 `RequestLocalContextHolder` 与 MDC 的唯一写入者；Flow 层不得再次设置宿主 ThreadLocal。
- SparkIAM 新增 `TrustedFlowContextMaterializer`。`DefaultFlowEngine` 在 execute 与 resume 真正执行任务前调用一次该 SPI；存在该 SPI 时不再调用 `ClientAttributeResolver`，避免 resume 阶段为了 `tenant_id` 重复加载 `RegisteredClient`。
- Apollo 的 `OauthContextTrustedFlowContextMaterializer` 只读当前 `OauthContext`，把保留键 `tenantId` 白名单投影为非持久化的 `FlowContext.clientAttributes["tenant_id"]`，并校验 clientId 与既有投影一致；缺失、为空或冲突均 fail-closed。
- tenantId 不写入 `FlowContext.attributes`，不随 FlowSession 冻结；SparkIAM 已移除 `RequestContextBinder` SPI 与自动配置 Bean，Apollo 删除 `ApolloRequestContextBinder`，不再形成第二套绑定与嵌套作用域。

#### 异常可观测性

- `FlowTaskResult.Failure` 与 `FlowResult.Failed` 均可携带服务端内部 `cause`，该 cause 不映射到对外协议响应。
- `DefaultFlowEngine` 对 task 返回失败、task 抛出异常、受信上下文物化失败与引擎入口异常显式打印原始异常和完整堆栈，语义对齐 `IamProtocolFailureRenderer.logFailure`；引擎内部错误码收拢到 `FlowErrorCode`，主体认证与附加验证任务错误码分别收拢到 `AuthenticationErrorCode` / `VerificationErrorCode`，三层枚举不得混用。
- `AuthenticationTask` / `AssuranceAssessmentTask` / `VerificationTask` 捕获 `RuntimeException` 时保留原始 cause；`IamException` 的既有协议错误码（如 `invalid_credentials`）原样传递，其他基础设施异常映射为 `server_error`。
- 未处理 task 异常与 `VerificationTask` begin 失败对外统一为标准 `server_error`，描述不包含异常类型、tenant 状态或堆栈信息。
- Apollo 保留 `AuthorizationInteractionServiceImpl` 与 `ApolloPasswordAuthenticationMethodHandler` 的显式 try/catch / 原始异常日志：预期密码错误仍返回 `invalid_credentials`，基础设施异常不再伪装成密码错误。
- TOTP / 短信 / 恢复码的预期校验失败统一返回 `verification_code_invalid`；验证服务内部密钥缺失等基础设施失败保留 `server_error`，前端对两类错误分别显示“验证码错误”和“验证服务暂不可用”。
- `apollo-user-web` 对 `verification_code_invalid` 显示“验证码校验失败，请重新输入或更换验证方式”，对 `server_error` / `temporarily_unavailable` 显示“验证服务暂时不可用，请稍后重试”，不再把服务端失败暴露为无法识别的原始错误。
- 本地 8701 必须以 `--spark-iam.verification.encryption-key`（或等效且确实进入进程环境的 `SPARK_IAM_VERIFICATION_ENCRYPTION_KEY`）启动；缺失时 TOTP 解密返回 `server_error`，不会泄露密钥配置细节。

#### 验证

```bash
# SparkIAM Java 8 主线
mvn test -pl :iam-authentication,:iam-flow,:iam-authorization-server-flow -am
mvn test -pl :iam-flow,:iam-authorization-server-flow,:iam-spring-boot-autoconfigure -am

# SparkIAM Boot3 兼容线（JDK 21）
mvn test -pl :iam-spring-boot3-autoconfigure -am

# Apollo 目标回归（JDK 8）
mvn test -pl authorization-server -Dtest='AuthorizationInteractionServiceImplTest,OauthContextTrustedFlowContextMaterializerTest,VersionPinnedFlowResumeTest'

# Apollo 最终包
mvn clean package -pl authorization-server -DskipTests
```

结果：

- SparkIAM `iam-authentication` 16 项、`iam-flow` 187 项、`iam-authorization-server-flow` 61 项测试通过（Failures 0 / Errors 0 / Skipped 0），包含 `AuthenticationErrorCodeTest`、`VerificationErrorCodeTest` 与 `FlowErrorCodeTest`。
- SparkIAM 受影响 Java 8 reactor BUILD SUCCESS；`iam-spring-boot-autoconfigure` 141 项通过。
- SparkIAM Boot3 autoconfigure 111 项通过。
- Apollo 目标回归 32 项通过：`AuthorizationInteractionServiceImplTest` 17 项、`OauthContextTrustedFlowContextMaterializerTest` 4 项、`VersionPinnedFlowResumeTest` 11 项。
- Apollo clean package BUILD SUCCESS。

#### 本地 8701 实测

- 从 clean package 后的 fat jar 抽取 `BOOT-INF/lib/iam-flow` 与 `iam-spring-boot-autoconfigure`：`TrustedFlowContextMaterializer`、`FlowErrorCode`、`DefaultFlowEngine` 新构造器、`FlowResult.Failed.cause()` 均存在；Boot2 autoconfigure 调用的是带 materializer 的最终工厂方法；`iam-flow` 与 Boot2 autoconfigure 中均不存在 `RequestContextBinder` class；Apollo classes 中存在 `OauthContextTrustedFlowContextMaterializer`。
- 本地 8701 启动成功，`/actuator/health` 为 `UP`，DB / Redis / Nacos 组件均为 `UP`。
- 通过本地 3000 前端代理与 8701 后端生成新 interaction：错误密码返回 HTTP 400 / `invalid_credentials`；正确密码返回 HTTP 200 / `verification_required`，包含 `TOTP` challenge data，不再出现 `Unable to begin verification` 或 `tenant required`。
- 为避免猜测既有账号口令，本次在 `master` 租户临时插入一个专用测试用户与 TOTP 凭据完成真实 DB / HTTP 验证；验证完成后用户与凭据均已删除，复查两表残留均为 0。
- `/tmp/apollo-user-center-8701-final3.log` 记录了 `invalid_credentials` 事件与两次 Flow `TASK_CHALLENGE`（密码后进入验证、再次 `verification.begin` 后仍停留在验证挑战）；未出现 `tenant required`、`Unable to begin verification` 或 `resume result and authenticated identity must not be null`。另用损坏 TOTP 密文触发 server_error 时，`IamProtocolFailureRenderer` 输出 `IAM endpoint original failure` 与完整 Java 堆栈，确认原始异常不再被吞。
- 2026-09-15 补充：临时开启 `master/master` 验证策略并插入专用 TOTP 用户后，错误 TOTP `000000` 返回 HTTP 400 / `verification_code_invalid`，前端可渲染“验证码校验失败，请重新输入或更换验证方式”；测试后用户、凭据和策略均已恢复/清理。验证密钥缺失路径仍为 `server_error`，前端显示“验证服务暂时不可用，请稍后重试”。
- 2026-09-15 演练：使用 admin 账号在 Chrome 完成密码登录，后端日志确认 `admin` 查询成功并进入 `verification_required`；使用 admin 已绑定 TOTP 凭据完成 `verification.complete`，接口返回 `consent_required`，随后 Consent 提交成功返回 `bff/callback?code=...`，授权码链路贯通。由于 Chrome 跳转后辅助功能树为空，TOTP 提交通过同一 interaction API 完成，不是浏览器点击提交。

限制与后续风险：

- 本次真实链路用 curl / HTTP 模拟，不是真实浏览器 WebAuthn ceremony。
- TOTP 已完成有效动态码校验，Consent 与授权码交换已通过本地 API 贯通；真实浏览器 UI 仍未完成 TOTP 输入与 Consent 点击。
- 复测发现的 `verification.begin` / `verification.resend` 空身份结果契约问题已修复：它们现在返回 response-only challenge result，不再因 `AuthorizationInteractionResumeResult` 要求身份非空而转成 `server_error`；目标回归覆盖该分支。

### 2026-09-15（续）：附加验证交互内绑定与"验证完成前不建 SSO 会话"

#### 边界决策：附加验证属于认证，不属于授权

- 授权（authorization）是 scope、Consent、授权码 / Token 的签发；认证（authentication）是"当前主体是不是本人、达到什么强度"。
  OAuth 2.0 只把资源所有者认证当作授权的前置步骤，OIDC 才把认证结果作为协议目标（`id_token`、`acr`、`amr`）。
- **附加验证是认证的一部分**（第二因素 / step-up）：它只产出 `FactorEvidence` 与 ACR/AMR 写入身份声明
  （`AssuranceIdentityClaims.stamp`），不产生任何 scope 或权限；Consent 才是授权。
- 因此"是否需要附加验证"由授权服务器基于客户端 `acr_values` 与应用策略判定（`AssuranceAssessmentPolicy`），
  但"具体怎么验证、怎么绑定凭据、凭据存哪里"属于认证：`VerificationTask`（编排）+ `VerificationMethodHandler`
  （`iam-authentication`）+ Apollo `iam/authentication` 的凭据仓储。本次交互内绑定落在同一处，不进入授权端点或 Consent。
- SSO 会话是认证状态、授权码是授权产物；两者时序必须与"链路完整性"一致，见下。

#### 决策

- 未绑定附加验证凭据时，不再把登录以 `verification_enrollment_required` 结束：改为**同一次授权交互内**的绑定挑战
  （`enrollmentRequired=true` + 一次性 `otpAuthUri`），绑定成功后继续原交互（附加验证 → Consent → 授权码）。
  这样避免"要求已登录会话的安全设置页"与"当前无会话"互相矛盾。
- 框架只表达事实与能力：策略声明"需要先绑定"+ 候选方法（`AssuranceDecision.enrollmentRequired(candidates)`），
  方法处理器声明是否支持交互内绑定（`VerificationMethodDescriptor.supportsEnrollment`）。两者缺一时保持原有 fail-closed：
  `verification_enrollment_required` + 宿主引导文案。
- 绑定材料生成、二维码展示与"待确认 → ACTIVE"激活都属于业务侧方法处理器；框架不生成 secret，不承载产品措辞。
- **SSO 会话只在授权交互真正结束时建立**：附加验证 / Consent 未完成时执行链仍会把已认证身份随挑战返回，
  Web 适配层不再据此建会话，否则验证失败或用户放弃会留下已认证会话。
- 不做事后"按主体清理 SSO 会话"：本次交互未创建会话，而既有的 SSO 会话由其它授权产生，按 subject 全局 `revoke`
  会把用户从无关应用登出，属于越权副作用。

#### 实现

- SparkIAM
  - `VerificationMethodDescriptor` 新增 `supportsEnrollment`（默认 `false`，保留既有 2 / 3 / 5 参构造以兼容既有实现）。
  - `AssuranceDecision.enrollmentRequired(Collection<VerificationMethod>)` 声明候选方法，`enrollmentMethods()` 供任务读取；
    无参重载保持"无候选"语义。
  - `VerificationTask`：策略要求绑定时选择默认优先的第一个"可绑定"候选方法，向方法处理器发起绑定，返回
    `Challenge`（INTERACTION 公开字段新增 `enrollmentRequired`）；绑定发起失败时返回 `verification_enrollment_required`
    并保留原始 `cause`，由引擎打印完整堆栈。
- Apollo
  - `ApolloTotpVerificationMethodHandler`：`beginWithPublicData` 在无生效凭据时下发一次性 `otpAuthUri`，
    同一次交互重复发起复用既有待确认材料（刷新页面不轮换 secret）；`verify` 在无生效凭据时按交互级待确认材料校验动态码，
    通过后 `activatePending` 原子激活并消费材料；归属（tenant/client/subject）不一致或材料被覆盖时 fail-closed；
    连续失败达到上限即作废本次绑定。
  - `RedisInteractionTotpEnrollmentStore` 改用既有 `VerificationSecretCipher`（`spark-iam.verification.encryption-key`）
    保护待确认材料，删除 `TotpEnrollmentProperties.encryptionKey`：同一信任域只保留一套密钥与一套 AES-GCM 实现；
    密文不可解时按"不存在"处理，由调用方回落到稳定错误码。
  - `AuthorizationInteractionController.resume` 仅在 `AuthorizationInteractionResumeResult.requiresUserInteraction()` 为假时
    建立 SSO 会话（判定基于服务端 `IamResponseOutcome.INTERACTION_REQUIRED`，不信任请求侧声明）。
  - 交互视图新增 `verificationEnrollmentRequired`，供前端区分"绑定并继续"与"验证并继续"。
- Apollo Web：附加验证页在 `verificationEnrollmentRequired` 为真时用 `qrcode` 在浏览器本地渲染 `otpauth` 二维码
  （不外发任何第三方渲染服务），提交动态码后继续原交互。

#### 验证

```bash
# SparkIAM（JDK 8）
mvn -o install -pl :iam-authentication,:iam-flow,:iam-authorization-server-flow -DskipTests
mvn -o test -pl :iam-authentication,:iam-authorization-server-flow

# Apollo 目标回归（JDK 8）
mvn -o -pl authorization-server test -Dtest='ApolloTotpVerificationMethodHandlerTest,RedisInteractionTotpEnrollmentStoreTest,TotpEnrollmentPropertiesTest,AuthorizationInteractionControllerContextBindingTest,ApolloApplicationVerificationAssurancePolicyTest,SsoSessionEffectTest'

# 前端
pnpm type-check && npx vitest run src/utils/oauth-interaction.spec.ts src/utils/oauth-protocol-error.spec.ts src/utils/qr-code.spec.ts
```

结果：

- SparkIAM：`iam-authentication` 16 项、`iam-authorization-server-flow` 65 项通过；新增 4 项绑定挑战回归
  （可绑定候选 → 挑战、同交互完成、不可绑定候选保持 fail-closed、绑定发起失败保留 cause）。
- Apollo 目标回归 46 项通过：`ApolloTotpVerificationMethodHandlerTest` 8 项（含绑定发起 / 复用 / 跨主体拒绝 / 激活 / 失败保留）、
  `RedisInteractionTotpEnrollmentStoreTest` 4 项、`TotpEnrollmentPropertiesTest` 3 项、
  `AuthorizationInteractionControllerContextBindingTest` 9 项（含"验证未完成不建会话"与"交互完成才建会话"）、
  `ApolloApplicationVerificationAssurancePolicyTest` 10 项、`SsoSessionEffectTest` 12 项。
- Apollo 全量 `authorization-server` 曾出现 1 项失败：`SparkIamMigrationExecutionManifestContractTest` 期望
  `scripts/sql/spark-iam-migration/{mysql,kingbase}` 与 `execution-manifest.json` 一致，而 HEAD 的清单已登记（旧脚本集已废弃）
  `0030-webauthn-challenge-table-comment-{mysql,kingbase}.sql`（并在 `scripts/sql/README.md` 摘要中出现），
  但两个 SQL 文件缺失。已按清单既有意图补齐两个脚本（只统一 `sys_webauthn_challenge` 表注释为
  `WebAuthn挑战记录`，含预检 / 后验 / 可审计查询，可在线执行且重复执行幂等），并在本地 MySQL 实际执行两次验证；
  补齐后该契约测试 3 项通过。
- 前端：`pnpm type-check` 通过；`oauth-interaction` / `oauth-protocol-error` / `qr-code` 共 28 项用例通过。

#### 本地 8701 真实链路演练

- 以 `--spring.profiles.active=local --spark-iam.verification.encryption-key=...` 启动 clean package 后的新构件（PID 43706），
  `/actuator/health` 为 `UP`。
- 未绑定 TOTP 的临时账号（`master` 租户，演练后已删除）：
  - 错误密码 → HTTP 400 `invalid_credentials`，响应无 `Set-Cookie`。
  - 正确密码 → HTTP 200 `verification_required`，`challenge_data.enrollmentRequired=true` 且携带 `otpAuthUri`；
    不再出现 `Unable to begin verification` / `tenant required`，响应无 `Set-Cookie`。
  - 用二维码 secret 生成动态码提交 → HTTP 200 `consent_required`；凭据行由 `DISABLED` 转为 `ACTIVE`（`verified_at=15:02`）。
  - Consent → `{"location":"http://localhost:3000/api/bff/callback?code=..."}`。
- admin（已有 ACTIVE TOTP）：正确密码 → `verification_required`，`method=TOTP` 且**无** `enrollmentRequired`（走已绑定路径）；
  错误动态码 `000000` → HTTP 400 `verification_code_invalid`；失败后不产生会话，也不撤销既有 SSO 会话。
- SSO 时序：密码步骤与附加验证步骤响应均无 `Set-Cookie`；只有交互完成（签发授权码）的响应才出现
  `SPARK_IAM_SSO_TEST=...`。
- 日志 `/tmp/apollo-user-center-8701-enrollment.log`：记录 `invalid_credentials`（`originalType=IamException`）与
  verification / consent 的 `TASK_CHALLENGE`；全程未出现 `tenant required`、`Unable to begin verification`、
  `Unable to begin verification enrollment`。
- 清理：临时用户、其凭据行与相关会话残留已删除，复查用户/凭据残留为 0；admin 的凭据行未被改动。

#### 本地 8701 真实浏览器演练（Chrome，非 curl）

- 前端 dev server 需重启后才生效：`config/vite.config.dev.ts` 的 `server.watch.ignored` 只保留
  `!**/packages/ui-components/src/**` 一条否定规则，等价于不监听应用自身 `src/**`，因此改完
  `apollo-user-web` 页面后必须重启 `pnpm dev`，否则浏览器拿到的是旧编译结果（本次首次演练即命中该问题）。
  重启后的 dev server 会执行 `vite-plugin-eslint`，暴露了首版绑定页代码的两处 lint 错误
  （`no-void`、`no-use-before-define`），已改为先定义 `renderEnrollmentQrCode` 再由 `applyInteraction` await 调用。
- 演练账号为临时账号（`master` 租户、无 TOTP 凭据，演练后已删除），全程在 Chrome 中点击：
  1. `http://localhost:3000/api/bff/login?prompt=login` → 登录页（`/tenant/master/auth/login?interaction_id=...`）。
  2. 输入账号密码 → 点击「登录」→ 进入 `/tenant/master/auth/verification`，页面渲染
     「扫码绑定身份验证器，并输入动态码完成本次登录」+ 绑定二维码 + 「绑定并继续」，执行组状态显示
     `secondary-verification 组开始 当前：verification 尝试 1 次`。
  3. 按二维码 secret 生成动态码（在浏览器内输入）→ 点击「绑定并继续」→ 跳转
     `/tenant/master/auth/consent`（授权确认页，列出 OIDC 基础/用户资料/邮箱/电话、5 分钟内有效）。
  4. 点击「同意并授权」→ 浏览器地址回到 `http://localhost:3000`，后端完成授权码交换并建立 BFF 会话。
  5. 数据库核对：临时账号凭据行由 `DISABLED` 转为 `ACTIVE`（`verified_at` 与本次点击时间一致），
     说明浏览器内的动态码确实走了「交互内绑定 → 原子激活」路径，而不是已绑定路径。
- 演练后 SPA 落到 `/500`：后端日志显示 `RestTemplateBffAdminApiClient: BFF admin API downstream error |
  method=GET path=/admin/personal/info downstreamStatus=404`，随后 `BffResponseAssembler.enrichWithPersonalInfo`
  抛 `IllegalStateException: Unable to load personal identity information`（完整堆栈已打印）。
  **后续定位（更正）**：这不是测试数据问题，而是路由契约缺失——`/admin/personal/info` 由 `PersonalController`
  提供，而该 Controller 在 `2cbe944d0`（Passkey Phase 4）随旧 MFA 自服务一起被删除，`user-web-bff` 的
  `BffResponseAssembler` 仍在调用它，因此在同一进程内必然 404（运行中应用的 `/actuator/mappings` 也确认
  不存在任何 `/admin/personal/**`），**任何账号登录都会落到 `/500`**。真实账号（admin）同样受影响。
- 清理：临时账号与其凭据行已删除，复查残留为 0；admin 凭据行未改动。演练在浏览器留下的 BFF/SSO 会话
  随 TTL 自然过期。

限制与风险：

- 演练经 curl + 本地前端代理完成，未做真实浏览器点击与截图；前端二维码/文案只在类型检查与单测层验证。
- 展示用 `otpAuthUri`（含一次性 secret）曾随挑战公开属性下发并落交互存储，与服务端加密副本并存；该取舍已在同日的
  "绑定材料收敛"一节中消除。
- 短信绑定、恢复码刷新等其它方法的交互内绑定未实现（本期只有 TOTP 声明 `supportsEnrollment`）。

### 2026-09-15（续 2）：绑定材料收敛为独立端点、存储统一过期判定、前端 watch 修复

#### 决策

- 一次性绑定材料（`otpauth` URI）**不再进入挑战公开数据、交互展示模型与交互存储**：挑战只声明
  "需要先绑定"（`enrollmentRequired`）与一个不透明引用（`enrollmentReference`），材料本体只保留在加密的一次性存储中。
- 材料由**独立端点**按需读取，并且必须同时满足：交互存在且未消费、CSRF 令牌一致、绑定的租户/客户端/主体与当前交互一致。
  读取**不消费**材料（刷新页面可取到同一张二维码），响应带 `Cache-Control: no-store`。
- 过期判定**只实现一次**：由存储适配器在读取时统一剔除过期条目，调用方（发起绑定、完成绑定、读取材料）不再各自判定。
- 引用键由 SparkIAM 统一定义（`TrustedInteractionAttributes.KEY_ENROLLMENT_REFERENCE`），宿主与框架不各写一份字面量。

#### 实现

- SparkIAM
  - `TrustedInteractionAttributes` 新增 `KEY_ENROLLMENT_REFERENCE`，说明其为不透明、非 secret、仅在交互 + CSRF 校验后使用。
  - `VerificationTask`：处于"验证前先绑定"模式时，挑战数据补充 `enrollmentReference`（取本次 Flow 执行标识，跨请求恢复保持稳定），
    INTERACTION 公开字段同步登记该键；挑战数据不含任何 secret。
- Apollo
  - `ApolloTotpVerificationMethodHandler.beginWithPublicData`：只返回 `{enrollmentRequired, expiresIn}`，不再返回 `otpAuthUri`；
    材料仍以密文写入 `InteractionTotpEnrollmentStore`，完成绑定时的激活路径不变。
  - `RedisInteractionTotpEnrollmentStore`：读取时统一剔除过期条目（并清理失败计数键），删除各调用方重复的过期判断。
  - `AuthorizationInteractionService#totpEnrollment(interactionId, csrfToken)`：校验 CSRF 与归属后返回
    `AuthorizationTotpEnrollmentVO{otpAuthUri, expiresIn}`；无引用、材料缺失或归属不符统一按 `not_found` fail-closed。
  - `AuthorizationInteractionController`：新增 `GET /oauth/interactions/{interactionId}/totp/enrollment?csrf_token=...`，
    仍经 `InteractionContextRunner` 绑定一次上下文。
- Apollo Web：附加验证页在 `verificationEnrollmentRequired` 为真时携带 CSRF 令牌调用该端点取材料并本地渲染二维码；
  材料读取失败时清空二维码但保留动态码输入，不阻断绑定。
- 前端开发体验：`config/vite.config.dev.ts` 的 `server.watch.ignored` 原先只有否定规则
  （`!**/packages/ui-components/src/**`），等价于"除该目录外全部忽略"，导致应用自身 `src/**` 改动不触发 HMR；
  已改为只忽略 `node_modules/.git/dist/target/*.log`，应用源码恢复监听。

#### 验证

- SparkIAM：`iam-authentication` 16 项、`iam-authorization-server-flow` 65 项通过；新增断言
  "挑战数据带 `enrollmentReference` 且不含 `otpauth://`"。
- Apollo 目标回归 46 项通过：`AuthorizationInteractionServiceImplTest` 20 项（新增材料读取的
  正确 CSRF / 错误 CSRF / 无引用 / 跨主体四种路径，以及"展示模型不带一次性材料"）、
  `ApolloTotpVerificationMethodHandlerTest` 8 项（公开数据不含 `otpAuthUri`）、
  `RedisInteractionTotpEnrollmentStoreTest` 5 项（过期条目读取即剔除）、
  `TotpEnrollmentPropertiesTest` 3 项、`AuthorizationInteractionControllerContextBindingTest` 10 项。
- 本地 8701（新构件）真实 HTTP 链路（临时账号，演练后已删除）：
  1. 密码步骤响应 `challenge_data` 含 `enrollmentRequired=true` 与 `enrollmentReference`，
     `publicAttributes` 只有 `{enrollmentRequired, expiresIn}`，**响应体不含 `otpauth://`**；
  2. `GET /oauth/interactions/{id}` 展示模型 `verificationEnrollmentRequired=true`，**不含 `otpAuthUri`**；
  3. 材料端点带错误 CSRF → HTTP 400 `invalid_interaction`；带正确 CSRF → HTTP 200
     `{"otpAuthUri":"otpauth://...","expiresIn":299}` 且 `Cache-Control: no-store`；
  4. 用该材料的 secret 生成动态码提交 `verification.complete` → HTTP 200 `consent_required`。
- 失败计数与过期：上述账号的凭据行由 `DISABLED` 转为 `ACTIVE`；`apollo_authorization:totp-enrollment:*` 在成功后无残留键。

限制与风险：

- 本轮**未重跑真实浏览器点击**：CUA 的浏览器通道在本机不可用
  （`unsupported Codex auth method: apikey`），native app 控制在本轮中途 AX 树返回空、截图不可用。
  作为替代，已核对 dev server 实际下发给浏览器的模块内容包含新端点调用，并按浏览器的真实请求顺序用 HTTP 复现了
  1–4 步（含 CSRF 校验与 no-store）。前端点击链路的可视化证据仍以上一轮演练为准。
- `enrollmentReference` 是 Flow 执行标识，会随挑战公开数据下发给浏览器（不透明、非 secret）；如需完全不外发，
  需要框架支持"仅服务端持久化的挑战属性"。
- 前端 watch 修复通过"重启 dev server + 校验其下发的模块内容"验证；本轮未捕获显式的 `[vite] hmr update` 日志行。

### 2026-09-15（续 3）：修复登录后 `/500`（P0，`/admin/personal/info` 路由缺失）

#### 根因与结论

- `user-web-bff` 的 `BffResponseAssembler.enrichWithPersonalInfo` 依赖 `GET /admin/personal/info` 装配 `/bff/session`；
  提供该路由的 `PersonalController` 在 `2cbe944d0`（Passkey Phase 4，退役旧 MFA 自服务）被整文件删除，
  调用方未同步迁移 → 同进程内恒 404（运行中应用 `/actuator/mappings` 中 `personal` 为 0）→
  `IllegalStateException: Unable to load personal identity information` → `/bff/session` 500 → SPA 落到 `/500`。
  **影响所有账号**（admin 同样），与附加验证/SSO 时序无关；此前记录中"临时账号缺资料"的结论已更正。
- 保留 `/admin/personal` 前缀而非改到 `/admin/setting`：`SparkIamAdminBearerInterceptor` 已把 `/admin/personal/`
  显式判定为"身份级请求"（始终使用主体自身租户，忽略前端选择的租户上下文），且该语义有测试；
  `/admin/setting/**` 是按所选租户上下文的凭据/授权自服务，两者边界不同，
  BFF 会话初始化阶段（尚无租户选择）依赖的正是身份级语义。

#### 实现

- 新增 `PersonalIdentityService` / `PersonalIdentityServiceImpl`：只以登录态主体为输入读取身份信息；
  由于 `RequestLocalContextHolder.getUserId` 在无登录态时返回默认值 `0`，实现显式排除空值、非数字与 `<= 0`，避免越权或空主体查询。
- 新增 `PersonalIdentityController`（`@RequestMapping("/admin/personal")`，仅 `GET /info`）：
  MFA 与授权自服务保持已迁移的新路径（`/admin/authentication/**`、`/admin/setting/**`），不再恢复。
- 路由基线：`PhaseZeroArchitectureBaselineTest` 的控制器基础路径清单补充 `/admin/personal`（该测试用于锁定路由契约）。

#### 验证

- 新增 `PersonalIdentityControllerTest`（路径契约 + 委派）与 `PersonalIdentityServiceImplTest`
  （只读登录态主体、无登录态与非数字主体 fail-closed）；Apollo 全量 1027 项通过（Failures 0 / Errors 0 / Skipped 1）。
- 本地 8701 真实浏览器端到端复验（临时账号，演练后已删除）：
  登录页 → 密码 → 附加验证页（二维码来自 `GET /oauth/interactions/{id}/totp/enrollment`）→ 动态码 →
  授权确认页 → 「同意并授权」→ **落在 `http://localhost:3000/` 的 Authora 管理中心首页**
  （含来自 `/admin/personal/info` 的个人身份信息、平台状态、功能导航），**不再出现 `/500`**；
  新后端日志中 `/admin/personal/info` 调用成功、`Unable to load personal identity information` 出现 0 次、
  `BFF session created` 1 次；该账号凭据行 `DISABLED → ACTIVE`。

### 2026-09-15（续 4）：用户设置模块演练、路径契约守卫与 Passkey 注册阻断

#### 演练对象与结论

- 真实浏览器（Chrome，本地 3000 前端 + 8701 后端，临时账号，演练后已删除）走完
  登录 → 附加验证（交互内绑定 TOTP）→ 同意 → 管理台首页 → `/user/setting`。
- 用户设置模块**布局与内容渲染完整**：左侧资料卡（账号ID/用户姓名/昵称/手机号/邮箱/用户类型/归属租户/注册时间）、
  基础信息 / 安全设置 两个页签、基本信息表单、登录与验证方式（登录密码 / TOTP 口令 / 安全手机 / Passkey 凭据）、
  恢复与兜底（恢复码 / 安全邮箱）、授权与同意（已授权应用 / 协议与隐私）、右侧账号安全概览（按服务端绑定状态统计）。

#### 演练中发现并修复的缺陷（设置模块 404）

- 现象：设置页底部出现 `请求失败 服务器错误 (404)`；后端日志 `BFF admin API downstream error |
  method=GET path=/admin/personal/authorizations downstreamStatus=404`。
- 根因：Phase 4 把自服务从 `/admin/personal/**` 迁到 `/admin/setting/**` 后，前端自服务 API 常量未同步——
  `updateMyBasicInfo` / `myAuthorizations` / `revokeMyAuthorization` 仍指向已删除的 `/admin/personal/*`
  （这三个入口分别是"保存基本信息""查看已授权应用""撤销授权"，都会 404）。
- 修复：前端 `src/api/user.ts` 三个常量改为 `/admin/setting/**`；改后"已授权应用"正确显示
  （应用、授权范围、最近授权时间），页面不再出现 404。

#### 新增守卫：BFF 与前端自服务路径契约（`BffAdministrationPathContractTest`）

- 目的：把这次的 P0（实现被删、调用方未迁移，只有运行时才暴露）变成可回归约束。
- 内容：
  1. 扫描 `user-web-bff` 主源码里的具体 `/admin/**` 字面量（如 `/admin/personal/info`、
     `/admin/tenant/getByTenantId`），逐个断言授权服务器存在对应路由；
  2. 扫描前端自服务模块（`apollo-user-web/src/api/{user,passkeys,verification-credentials}.ts`）
     的管理面路径字面量，同样断言存在（前端仓库不在同一工作区时按 JUnit assumption 跳过）；
  3. 断言身份级自服务控制器仍位于 `/admin/personal` 前缀下（拦截器的"忽略所选租户"规则与 BFF 会话装配都依赖它）。
- 匹配规则：路由里的 `{id}` 与前端模板 `${id}` 统一按通配段处理；类基础路径与方法路径都会被采集。
- **实现注意（重要）**：不能用 Spring 的 `ClassPathScanningCandidateComponentProvider` 扫描控制器——
  它会跳过带 `@Conditional` 的控制器（IAM 侧多数控制器都带 `@ConditionalOnProperty`），实测只能扫到
  `iam` 包下 2 个控制器；已改为确定性的 classpath 遍历 + `@RestController` 反射判定。
- 负向验证（证明有牙）：删除 `PersonalIdentityController` 时两条断言同时失败（报出缺失的
  `/admin/personal/info` 与身份级控制器不存在）；前端路径回退为 `/admin/personal/*` 时，前端路径断言失败并列出三条缺失路径。

#### Passkey 注册演练：被两处配置/校验阻断（非 UI 问题）

1. **RP 配置的 map key 必须用方括号写法**：`spark-iam.passkey.clients` 以 `tenantId:clientId` 作为键，
   写成 `"master:master":` 会被 Spring 的宽松绑定归一化成 `mastermaster`（实测 `bound-clients=[mastermaster]`），
   表现为前端提示 `Passkey is not enabled for this client`；正确写法是 `"[master:master]":`。
2. **origin 必须是精确 HTTPS origin**：`WebAuthnRpConfiguration`（`spark-iam/iam-webauthn`）在构造时校验
   `https` scheme 且无 path/query/fragment，本地 `http://localhost:3000` 会被拒绝，注册 options 接口返回
   500（日志：`IllegalArgumentException: origin must be an exact HTTPS origin`）。W3C WebAuthn 把
   `http://localhost` 视为安全上下文，因此该校验比规范更严格；本地演练需要本地 HTTPS（可信证书）或放行 localhost。
3. **附带缺陷**：这类配置错误应以 4xx + 明确文案 fail-closed，而不是 500（前端只能显示"请求失败 服务器错误 (500)"）。

因此本轮 **Passkey 注册只在真实浏览器里演练到服务端闸门**（点击「添加 Passkey」→ 服务端拒绝），
未完成真实凭据注册与 Touch ID 验证；本机未做本地 HTTPS，也未改框架校验。

### 2026-09-16：用户设置安全概览改版与"按服务端能力下发推荐项"

#### 问题

概览卡把四种方式都列为"建议完成项"，但其中两项用户根本做不到：
- 短信附加验证：master 的验证策略只允许 TOTP（`allowed_verification_methods='TOTP'`），短信永远不会被触发；
- Passkey 登录：本机未配置 `spark-iam.passkey.clients`（WebAuthn RP），点「添加 Passkey」必然失败。

#### 实现

- **服务端能力接口**：`GET /admin/authentication/verification-credentials/capabilities`
  返回 `{"methods":["TOTP","RECOVERY_CODE"]}` 形式的能力集合，判定口径：
  - TOTP / 恢复码：宿主注册了对应 `VerificationMethodHandler`；
  - 短信：租户内存在允许 `SMS_OTP` 的启用策略，或主体已绑定短信凭据（已绑定必须可管理）；
  - Passkey：当前租户 + 客户端能解析出 WebAuthn RP 配置，或主体已登记 Passkey 凭据。
  查询失败一律按"不额外推荐"处理（本地已注册方式照常返回）。
- **新增租户级策略端口 `EnabledVerificationPolicyQuery`**：`ApplicationVerificationPolicyQuery` 保持单方法语义
  （宿主以 lambda 实现，加方法会破坏其函数式用法），租户级查询拆成独立端口，由同一个适配器实现。
- **前端**：概览卡按 `verificationCapabilities()` 过滤清单项（能力接口失败时保留上一次结论，初始为全部四种，不隐藏任何项）；
  版式改为"进度行 + 分段刻度 + 方式图标 + 状态标签 + 轻量说明"，说明文案在 Passkey 不可用时不再提 Passkey。

#### 验证

- Apollo 全量 1038 项通过（Failures 0 / Errors 0 / Skipped 1），新增 `VerificationCapabilityServiceTest` 7 项
  （短信按策略/按已绑定下发、仅待确认绑定不下发、Passkey 随 RP 配置、已登记 Passkey 在 RP 关闭时仍可管理、
  未注册方法不下发）与控制器能力端点断言。
- 前端 `pnpm lint:check` / `pnpm type-check` 通过，`security-overview.spec.ts` 7 项通过（含能力过滤与空清单）。
- 本地 8701 + 3000 真实链路：能力接口返回 `["TOTP","RECOVERY_CODE"]`；浏览器进入 `/user/setting` 后
  概览显示「建议完成项 1/2」，仅「身份验证器（TOTP）已配置」「恢复码 待配置」两项，
  说明文案为「建议生成恢复码，避免设备丢失后无法验证。」。

#### 追加：安全设置区块同样按能力收敛

「安全设置」区块的"安全手机"与"Passkey 凭据"两行原先固定展示（点进去必然失败），现复用同一能力接口：
未下发 `SMS_OTP` 时隐藏安全手机行，未下发 `WEBAUTHN` 时隐藏 `PasskeySettings` 区块，未下发 `RECOVERY_CODE` 时隐藏恢复码区块。
已绑定但能力关闭的场景不受影响——服务端会把已绑定的方式一并下发，保证凭据仍可解绑/管理。
本地实测：区块只剩"登录密码 / TOTP口令 / 恢复码 / 安全邮箱"四行。

### 2026-09-16（续）：Passkey localhost 安全上下文、配置错误契约与短信部署开关

#### 实现

- SparkIAM `WebAuthnRpConfiguration` 按 W3C 安全上下文口径接受精确 `http://localhost` origin：
  仍要求无 path/query/fragment、host 必须在 RP ID 边界内；**不放行** `http://127.0.0.1` 或其它 HTTP host。
- Apollo Passkey 自服务把 RP 配置缺失/非法包装为 `PasskeyConfigurationException`，
  并由只作用于 `PasskeyManagementController` 的 Advice 返回 HTTP 400 + 用户可理解文案：
  - 未启用：`当前客户端未启用 Passkey，请检查租户客户端配置`；
  - 配置非法：`Passkey RP 配置无效，请检查 RP ID 与 origins`。
  原始 `IllegalArgumentException` 只保留在服务端 cause 中，不透出给浏览器。
- `VerificationCapabilityService` 增加部署级短信开关：未配置 `SmsProperties` 或 `sms.enabled=false` 时，
  即使租户策略允许 `SMS_OTP` 也不再推荐；主体已绑定短信凭据时仍会下发，保证已绑定凭据可管理。
- 本地 Nacos `apollo-user-iam.yaml` 启用：
  `spark-iam.passkey.clients."[master:master]" = { enabled=true, rp-id=localhost, origins=[http://localhost:3000] }`。

#### 验证

- SparkIAM：`mvn -o test -pl :iam-authentication,:iam-authorization-server-flow,:iam-webauthn`
  → `iam-authentication` 16、`iam-webauthn` 17、`iam-authorization-server-flow` 65，全部 0F/0E。
- Apollo：`mvn -o -pl authorization-server test`（JDK 8）→ 1041 项 / 0F / 0E / 1 skip；
  新增覆盖 localhost origin、拒绝 `127.0.0.1`、RP 缺失/非法 400、短信部署关闭不下发、已绑定短信仍可管理。
- 前端基线复跑：`pnpm lint:check`、`pnpm type-check`、`npx vitest run` → 101 项 / 23 文件全绿。
- 本地运行：重新打包并启动 8701，`/actuator/health` 为 `UP`；3000 dev server 返回首页 200。
  `/actuator/configprops` 实际显示 `spark-iam.passkey` 绑定键为 `master:master`，
  `origins[0]=http://localhost:3000`，证明方括号写法已生效。

限制与未完成：

- 未完成真实浏览器 Passkey 注册与 Touch ID 验证。Touch ID 属用户本人操作；同时本机 CUA 浏览器通道仍报
  `unsupported Codex auth method: apikey`，native Chrome 的 AX 树在操作后退化为菜单节点、截图不可用。
  因此本轮只能证明配置绑定与静态/HTTP 契约，不把其冒充为真实浏览器或真机验证。
- 未执行 Boot3 发行线测试；如需发版仍需 JDK 21 跑 `:iam-spring-boot3-autoconfigure` 反应堆。

### 2026-09-16（续 2）：应用详情安全页接入附加验证策略管理面

#### 问题与实现

- Phase 4 已删除后端 `ApplicationMfaController`，但 Apollo Web 应用详情的「安全策略」页签仍渲染旧
  `ApplicationMfaPolicy` 组件，进入 `/application-management/master/detail?tab=security` 即请求
  `GET /admin/application/mfa/listByAppId?appId=master` 并得到 404。
- 按 §10.3 的迁移口径，管理对象改为 `sys_application_verification_policy`，不恢复旧 `sys_application_mfa`
  路由。新增管理 API：
  - `GET /admin/application/verification-policy/getByAppId`
  - `POST /admin/application/verification-policy/update`
- 后端按 IAM 认证域分层实现：application 只依赖租户与策略读写端口，infrastructure adapter 负责
  `ApplicationVerificationPolicyMapper` 的查询/新增/更新；旧 `channel_priority` 在迁移后表达为
  `allowedVerificationMethods` + `defaultVerificationMethod`，`remember_device` 固定 false。
- 前端安全页签改为 `ApplicationVerificationPolicy`：展示/编辑启用状态、触发模式、敏感 Scope、
  允许方式、默认方式、用户选择、目标 ACR 与未绑定引导。旧场景表格与旧 MFA API/类型删除；
  同步删除无后端且无页面引用的 `/admin/platform/auth-server-event/page` 前端死代码。
- `BffAdministrationPathContractTest` 的前端契约从自服务 API 扩展到 `src/api/application.ts`，
  后续管理端点退役或改名而前端常量未同步时会在测试期失败，而不是等页面运行时 404。

#### 验证

- 扩展契约测试先行失败，明确列出 `/admin/application/mfa/listByAppId`、`/admin/application/mfa/update`
  与 `/admin/platform/auth-server-event/page` 三个漂移路径；接入新策略与移除死代码后同测试 3 项通过。
- 新增 `ApplicationVerificationPolicyAdministrationServiceTest` 3 项、Controller 3 项、Adapter 1 项；
  与 `AuthenticationLayeringGuardTest` 共 13 项全部通过。
- 前端 `pnpm lint:check`、`pnpm type-check` 与相关 Vitest 用例通过。
- 本地 DB 已确认 `master/master` 的迁移行存在（`allowed_verification_methods=TOTP`、
  `default_verification_method=TOTP`、`enabled=1`）；本轮未重新登录浏览器做页面截图验证。

### 2026-09-17：同主体多 Passkey、数量上限与命名策略

#### 问题

- 0020 建表时把 `user_handle` 当作"每条凭据一个句柄"，因此加了
  `uk_passkey_tenant_user_handle (tenant_id, user_handle)` 唯一键。
- 现行实现已把 userHandle 收敛为 `tenantId + userId` 的稳定 SHA-256 摘要，且
  `WebAuthnRegistrationContext.validate()` 强制同一主体所有既有凭据共享同一句柄——
  这是 WebAuthn 的正确语义（`user.id` 标识用户，不标识凭据），但意味着第二条 Passkey
  落库必然撞唯一键：`finishRegistration` 把重复键异常吞成 `registration_invalid`，
  同时认证器侧已生成未登记的孤儿凭据。
- `ApolloWebAuthnCredentialStore.findByUserHandle` 使用 `selectOne`；同一句柄出现多行后，
  发现式登录经 Yubico `getUsernameForUserHandle` 会触发 `TooManyResultsException`。

#### 实现

- 迁移 `0032-passkey-multi-credential`（MySQL/Kingbase）：删除 `(tenant_id, user_handle)`
  唯一键，保留 `credential_id` 唯一键与 `idx_passkey_tenant_rp_handle` 普通索引；
  已登记入 `execution-manifest.json` step 32 与 `scripts/sql/README.md`。
- `findByUserHandle` 改为多行读取（按 `id` 升序取第一条）：发现式登录只需把句柄解析回主体，
  同一句柄的多行必然同属一个用户，结果保持确定。
- 新增 `spark-iam.passkey.max-credentials`（默认 10，范围 1–100，启动期校验）：
  `PasskeyManagementService.startRegistration` 在签发 challenge 前检查生效凭据数，
  达到上限抛 `PasskeyCredentialLimitException`，经 `PasskeyManagementExceptionAdvice`
  返回 400 + "Passkey 数量已达上限（N），请先撤销一条后再添加"。
- 前端默认名改为"编号只增不回收"：解析现有 `Passkey-<n>` 名称的最大编号 +1，
  撤销旧凭据后编号不复用，避免新旧凭据重名；上限错误提示优先透出服务端文案。

#### 验证与边界

- `PasskeyManagementServiceTest` 新增上限拒绝/未达上限继续签发两组用例；
  `ApolloWebAuthnCredentialStoreTest` 新增同一句柄多行时确定性解析用例；
  `SparkIamMigrationExecutionManifestContractTest` 校验 0032 已登记且编号对齐。
- 本地库尚未执行 0032 DDL，也未重启后端/做第二条真实浏览器登记；这两步完成后才能声明
  "多 Passkey 端到端可用"。

### 2026-09-19：Passkey 列表暴露已撤销凭据，撤销时被误报为"最后一个 Passkey"

#### 问题

- 页面报错：`撤销 Mac（Touch ID）` 时后端抛
  `java.lang.IllegalStateException: A recovery method is required before removing the last Passkey`
  （`PasskeyManagementService.revoke:145` ← `PasskeyManagementController.revoke:88`），
  但页面上同时存在 `Passkey-1` 与 `Mac（Touch ID）` 两条设备行。
- 本地库证据（`mysql_web / apollo_admin / sys_passkey_credential`，tenant `master`，
  user `1248084109452902400`）：`Mac（Touch ID）`（id `2100127336996315138`）已是 `REVOKED`，
  `Passkey-1`（id `2100831907792056321`）是 `ACTIVE`。即"两条设备"实为"1 条生效 + 1 条历史行"。
- 根因：`GET /admin/authentication/passkeys` 直接返回 `findByUser` 的全量行（含 `REVOKED`/`DISABLED`），
  页面按"行 = 一台设备"渲染并给每行都挂上「重命名 / 撤销」。点已撤销行的「撤销」时，
  领域守卫因目标记录非 `ACTIVE` 判为 `canRevoke=false`，于是抛出"需要恢复方式"的文案；
  实际生效凭据只有 1 条，提示与事实不符。同一行的「重命名」也会静默失败
  （仓储条件更新命中 0 行返回 `false`，前端仍提示成功）。

#### 实现

- 后端 `PasskeyManagementService.list()` 只返回 `ACTIVE` 凭据：`REVOKED`/`DISABLED` 行不再作为
  可管理设备下发，设备计数与「不得撤销最后一个生效凭据」守卫使用同一口径。
- 后端 `PasskeyManagementService.revoke()` 的守卫收敛为只作用于 `ACTIVE` 目标：非 `ACTIVE` 目标
  不再命中"最后一个 Passkey"分支，交由仓储 `status = 'ACTIVE'` 条件更新命中 0 行（幂等，
  不改变数据）。「不得撤销最后一个生效 Passkey」规则本身不变。
- 前端 `security-overview` 概览状态按 `status === 'ACTIVE'` 过滤 Passkey，与附加验证凭据
  已有的过滤口径一致；页面设备计数、默认名编号与后端列表不再可能因历史行产生分歧。
- 取舍：2026-09-17 的"编号只增不回收"依赖列表里能看到历史行，本轮回调为"按生效凭据取最大编号"，
  撤销后编号可被重新使用。因已撤销行不再下发，列表不会出现两个同名设备，历史行名只留库内。

#### 验证与边界

- `PasskeyManagementServiceTest` 新增"列表只含生效凭据"与"撤销已撤销行不误报最后一个 Passkey"
  两组用例，12 项通过；Passkey 相关用例合计 53 项通过（含 Controller、Inventory、RepositoryImpl、
  RP 配置契约）。前端 `security-overview.spec.ts` 新增概览过滤用例共 8 项通过，
  `vue-tsc --noEmit --skipLibCheck` 与 `eslint` 无报错。
- `logs/apollo-user-center.log` 覆盖 22:08:22 应用重启之后，其中不含任何
  `/admin/authentication/passkeys` 请求；异常栈来自更早一次运行，本轮未重放该请求，
  也未在浏览器里复核页面（需重启后端 + 前端后复测）。
- "存在其它恢复方式时允许撤销最后一条 Passkey"已于 2026-09-22 实现，见下一节。

### 2026-09-22：存在其它恢复方式时允许撤销最后一个 Passkey

#### 背景

- 此前规则为"生效凭据数 > 1 才可撤销"，与提示文案（"请先配置恢复方式"）口径不一致：
  用户即便已绑定 TOTP、短信验证或持有未使用恢复码，仍无法撤销最后一个 Passkey。
  本轮把规则收敛到与文案一致，作为独立变更落地。

#### 实现

- 领域规则 `PasskeyCredentialInventory.canRevoke(credential, hasAlternativeRecoveryMethod)`：
  目标凭据生效，且（生效凭据数 > 1 或主体仍持有其它恢复路径）时允许撤销。
- `PasskeyManagementService.revoke()` 注入 `RecoveryCodeRepository` 与
  `UserVerificationCredentialRepository`，新增 `hasAlternativeRecoveryMethod` 判定：
  未使用恢复码（`countActive > 0`），或已生效的 TOTP / `SMS_OTP` 绑定（`findActive` 命中）。
  短路求值：有恢复码即不再查询附加验证凭据。密码属于基线登录方式，不计入恢复路径。
- 拒绝行为与异常消息保持不变（`A recovery method is required before removing the last Passkey`），
  前端按消息含 `recovery method` 的匹配逻辑不受影响，前端无改动。
- 守卫仍只作用于 `ACTIVE` 目标：非 ACTIVE 目标交由仓储条件更新命中 0 行（幂等）。

#### 验证与边界

- `PasskeyManagementServiceTest` 15 项通过（新增"恢复码存在 / TOTP 生效 / 短信生效时允许撤销
  最后一个 Passkey"三组用例，fail-closed 用例显式固定无恢复路径的仓储行为）；
  `PasskeyCredentialInventoryTest` 5 项通过（新增"存在其它恢复路径时允许撤销最后一个"）。
  模块内 Passkey 全部测试类合计 38 项通过（JDK 8）。
- 边界：真实浏览器撤销最后一个 Passkey 的端到端复测仍待重启后端后执行；
  `WEBAUTHN` 第二因素绑定不计入恢复路径（其本身依赖第一因素）。

### 2026-10-06 个人中心租户边界统一（取代此前按所选租户执行的自服务约定）

个人中心接口统一为 `/admin/personal/**`，资料、联系方式、Passkey、验证凭据、授权、登录记录、
SSO 撤销、头像上传与密码变更均使用已认证用户的登录租户，不受 `/bff/change-tenant` 影响。
旧 `/admin/setting/**` 和凭据管理的 `/admin/authentication/**` 路径不再注册；前后端需同批部署。
此前记录中自服务使用所选租户的说明为历史行为，已被本规则取代。
