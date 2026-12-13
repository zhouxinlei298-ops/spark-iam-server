# Passkey 与附加验证接入实施计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 文档状态 | **已实施（本地；详细证据见 [现行专题：passkey-2fa-mfa-implementation-plan](014-passkey-2fa-mfa-implementation-plan.md)）**；发布演练、真机 / 多节点 / 目标环境验收待完成。原文档作为设计与决策依据保留 |
| 版本 | 2.0 |
| 日期 | 2026-09-10 |
| 适用项目 | `spark-iam`、`apollo-user-center`、`spark-user-web` |
| 核心目标 | 以协议无关的认证方法子系统统一 Password、Passkey、Social；已建立主体后的 2FA/MFA 使用独立附加验证模型 |
| WebAuthn 选型 | Yubico `java-webauthn-server`，隔离在 SparkIAM `iam-webauthn` |
| 关键边界 | `AuthenticationMethod` 仅表示能建立或重新确认主体的 `PASSWORD` / `PASSKEY` / `SOCIAL`；TOTP、SMS OTP、恢复码属于 `VerificationMethod` |
| 迁移策略 | `sys_user_mfa` 是无实际作用的历史废表，不迁移、不兼容、直接退役；旧 `MfaTask` 与应用 MFA 策略在维护窗口一次性切换 |

## 1. 执行摘要

认证与授权能力拆成五层：

1. **OAuth / OIDC 协议层**：Authorization Endpoint、Token Endpoint 和 `ExtensionAuthorizationGrantHandler` 只处理 Grant、Client、Scope、Consent 与 Token 语义。
2. **主体认证**：`PASSWORD`、`PASSKEY`、`SOCIAL` 由统一 `AuthenticationMethodHandler` 建立或重新确认 `AuthenticatedIdentity`。
3. **附加验证**：`TOTP`、`SMS_OTP`、`RECOVERY_CODE` 及业务扩展方法只在已有主体上产生 `VerificationEvidence`。
4. **Flow 编排**：只表达通用 `AuthenticationTask`、`VerificationTask`、Assurance 和 Consent，不按 Password / Passkey / Social 拆分 Task。
5. **Assurance 策略**：基于认证与附加验证证据决定 ACR、AMR、后续 Flow 与令牌签发。

目标行为：

- Passkey 是 `AuthenticationMethod.PASSKEY`，由 `PasskeyAuthenticationMethodHandler` 完成 WebAuthn ceremony，由通用 `AuthenticationTask` 编排。
- Passkey 可用于后续高风险重新认证，但不注册为 `VerificationMethod`。
- 密码登录默认只要求一个第二因素：TOTP 或 SMS 二选一。
- TOTP、SMS OTP、恢复码是附加验证方法，不负责建立或替换主体。
- Face ID、Touch ID、指纹、虹膜是设备本地解锁 Passkey 的方式；服务端只验证 WebAuthn assertion，不接收生物数据。
- 远程人脸、虹膜活体核验若由服务端验证，可作为业务扩展 `VerificationMethod`。
- `ExtensionAuthorizationPasswordGrantHandler` 是存量 Token Endpoint 协议适配器，不是 Password 认证方法本身；Passkey 不因此默认新增扩展 Grant。

![认证方法、附加验证与授权协议边界](../diagrams/process/authn-mfa/passkey-mfa-implementation/passkey-2fa-mfa-implementation.svg)

可编辑源文件：[draw.io 图表](../diagrams/process/authn-mfa/passkey-mfa-implementation/passkey-2fa-mfa-implementation.svg)。

架构决策见 [ADR-0012：认证方法、附加验证与 Yubico WebAuthn 边界](../knowledge-base/oauth-server-ddd/adr/0012-passkey-authenticator-yubico-boundary.md)。

## 2. 已确认决策与审阅修订

| 决策 | 结论 | 实施约束 |
| --- | --- | --- |
| 契约模块命名 | `iam-authentication` | 承载协议无关的主体认证与附加验证契约，避免与 WebAuthn authenticator 术语冲突 |
| WebAuthn 实现 | Yubico `java-webauthn-server` | 依赖只出现在 `iam-webauthn`，公共 API 不暴露 Yubico 类型 |
| 认证方法 | `AuthenticationMethod` = `PASSWORD` / `PASSKEY` / `SOCIAL` | 只表示能建立或重新确认主体的方法，不使用 Primary 分类 |
| Flow 拓扑 | 通用 `AuthenticationTask` + `VerificationTask` | 方法选择和具体协议由 Registry / Handler 分派，Flow 不按方法拆 Task |
| OAuth Grant 边界 | Grant Handler 仅做协议适配 | Browser 与存量 Extension Grant 复用同一认证方法层；本期不新增 Passkey Grant |
| 旧 MFA 模型 | 一次性退役 | 不提供 `MfaTask`、`MfaStrategy`、`MfaChallengeService`、`mfa_code` 运行时兼容 |
| 旧用户 MFA 表 | `sys_user_mfa` 直接退役 | 该表无实际作用，不迁移、不备份为业务表、不保留兼容期 |
| Challenge 消费 | 原子 claim / complete / fail | 禁止 `find()` 后单独 `consume()` 的多节点竞态窗口 |
| Flow 证据 | 新增 evidence result | 附加验证不得复用 `IdentityEstablished` |
| 可信设备 | 第一版禁用 `rememberDevice` | 旧 `sys_mfa_trusted_device` 全量失效，只留审计 |
| Step-up | 第一版仅保留模型，不启用业务入口 | 不预留未定义的 `STEP_UP` challenge 用途 |

## 3. 现状与约束

### 3.1 当前代码能力

| 能力 | 当前实现 | 对本计划的影响 |
| --- | --- | --- |
| 授权交互入口 | `AuthorizationInteractionController` 提供 `/login`、`/resume`、`/mfa/*` | 收敛为一个 typed command `POST /oauth/interactions/resume`，不新增方法专属交互端点 |
| Browser 登录链路 | Apollo 直接验证密码并保存 subject | 改为 Controller 提交瞬时 `AuthenticationCommand`，由 Flow 内通用 `AuthenticationTask` 建立身份 |
| Extension Password Grant | Grant Handler 直接调用 `CredentialVerificationAuthenticator` 后以初始身份启动 Flow | Grant Handler 只校验 Grant / Client / 参数白名单，把 PASSWORD command 作为 transient attachment 交给同一 `AuthenticationTask` |
| Flow 身份检查 | 旧身份检查 Task 要求上下文预先已有 `AuthenticatedIdentity` | 改为认证完成后的统一主体/账号状态门禁 |
| MFA Flow | `MfaTask` 固定读取 `mfa_code` | 整体替换为方法无关的 `VerificationTask` |
| MFA SPI | `MfaStrategy` / `MfaChallengeService` 以验证码字符串为中心 | 退役，不作为兼容层 |
| Apollo MFA 策略 | `ApplicationMfaPolicySnapshot` 使用 `channelPriority` | 迁移为 allowed verification methods + default method，不表示多因素串联 |
| 用户 MFA 表 | `sys_user_mfa` 是先前改造产生且无实际作用的废表 | 从代码、DDL、当前文档和运行时中直接退役，不执行 TOTP 数据迁移 |
| 类型扩展 | `OAuth2Grant` 是不可变字符串值对象 | `AuthenticationMethod` / `VerificationMethod` 复用该值对象模式，但与 OAuth Grant 类型分开注册 |

### 3.2 架构红线

- SparkIAM 拥有通用认证协议、类型值对象、SPI 与 Flow 契约；Apollo 不复制通用协议常量。
- SparkIAM 核心模块保持 Web、Servlet、Redis、Apollo 数据库无关。
- `iam-authentication` 不得依赖 OAuth Grant、FlowEngine、Spring Web、Yubico 或 Apollo 类型。
- Yubico 类型不得泄漏到 `iam-authentication`、Flow Task、HTTP contract 或 Apollo 代码。
- Apollo 拥有租户、应用、用户、凭据、短信、TOTP 加密存储、审计与业务策略。
- `spark-user-web` 只做受控交互渲染与 WebAuthn API 调用，不做协议校验或认证决策。
- 安全依赖失败、未知认证器类型、重复注册、无效 RP 配置必须 fail-closed。

## 4. 概念模型

### 4.1 主体认证与附加验证

| 概念 | 定义 | 示例 | 是否建立身份 |
| --- | --- | --- | --- |
| `AuthenticationMethod` | 建立或重新确认主体的认证方法 | `PASSWORD`、`PASSKEY`、`SOCIAL` | 是 |
| `VerificationMethod` | 已知主体后的附加验证方法 | `TOTP`、`SMS_OTP`、`RECOVERY_CODE`、业务扩展远程生物核验 | 否 |
| `Reauthentication` | 高风险操作中重新确认当前主体 | 再次 Passkey、再次密码 | 否（必须匹配已知主体） |
| `Assurance` | 认证强度与证据决策 | ACR、AMR、高敏 scope | 否 |

### 4.2 `AuthenticationMethod`

`AuthenticationMethod` 使用不可变字符串值对象，本期只定义：

```java
AuthenticationMethod.PASSWORD
AuthenticationMethod.PASSKEY
AuthenticationMethod.SOCIAL
```

`AuthenticationMethodDescriptor` 声明唯一 method、交互模式（直接证明 / challenge-response / redirect-callback）、proof 类型、是否支持重新认证和 assurance 能力。`AuthenticationMethodHandler` 验证成功必须返回 `AuthenticatedIdentity` 与 `AuthenticationEvidence`。

`SOCIAL` 表示产品明确的社交登录方式，具体平台由 `providerId` 表示；不在本计划中扩大为 `FEDERATED`。

`SOCIAL` 只表示统一认证结果层面的主体认证方法，不吸收第三方协议和本地账户生命周期职责。第三方 OAuth/OIDC/JustAuth 授权、state、callback、code/token/profile 交换由 `SocialProviderProtocolAdapter` 负责；外部主体到本地主体的绑定查询由 `SocialPrincipalResolver` 负责；绑定写入、资料刷新和自动注册由 `SocialBindingPersister` 与显式的 `AccountProvisioningPolicy` 负责。未绑定且不允许自动注册时，认证流程返回 `ACCOUNT_BINDING_REQUIRED`，不能视为认证完成或签发令牌。

### 4.3 `VerificationMethod`

`VerificationMethod` 同样使用不可变字符串值对象，内置：

```java
VerificationMethod.TOTP
VerificationMethod.SMS_OTP
VerificationMethod.RECOVERY_CODE

VerificationMethod custom =
        VerificationMethod.of("com.company.remote_biometric", "远程生物核验");
```

`VerificationMethodDescriptor` 声明唯一 method、proof 类型、instance cardinality、resend 能力、assurance 限制和失败锁定策略。所有 `VerificationMethodHandler` 强制依赖已建立主体，不得创建、替换或切换主体。

启动期校验：

1. 重复 method、重复实现、描述冲突直接失败。
2. 未知 method 或无可用实现直接失败。
3. 业务扩展不得把附加验证伪装成能建立主体的认证方法。
4. 依赖不可用时 fail-closed。

### 4.4 Typed command、proof 与 evidence

`AuthenticationCommand` 和 `VerificationCommand` 是封闭 discriminated union，不允许任意 JSON / Map：

```text
authentication.begin
authentication.complete
verification.begin
verification.complete
verification.resend
```

`AuthenticationProof` 第一版支持 `password`、`webauthn_assertion`、`social_callback`；`VerificationProof` 支持 `otp`、`recovery_code`、`remote_verification`。

示例：

```json
{
  "kind": "otp",
  "value": "123456"
}
```

所有 proof 必须限制 JSON 深度、字符串长度、总 payload 大小、字符集、base64url 规范，并校验 kind 与 descriptor 声明一致。

附加验证成功后产生 `VerificationEvidence`：

```text
verificationMethod
verifiedAt
subject
tenantId
clientId
factorCategory
assurance
amrClaims
```

Passkey 产生 `AuthenticationEvidence`，不进入 `VerificationEvidence` 体系。所有原始 proof 只作为 transient attachment 存活于当次执行，不得写入可持久化 FlowSession、日志或审计正文。

## 5. 目标架构

### 5.1 模块边界

| 模块 | 职责 |
| --- | --- |
| SparkIAM `iam-authentication` | 协议无关的 `AuthenticationMethod` / `VerificationMethod`、typed command / proof / evidence、descriptor registry 与 Handler SPI |
| SparkIAM `iam-webauthn` | 封装 Yubico `java-webauthn-server`，实现 WebAuthn ceremony 与安全校验 |
| SparkIAM `iam-authorization-server-flow` | 通用 `AuthenticationTask`、`VerificationTask`、主体状态门禁与 Assurance 汇合点 |
| SparkIAM `iam-authorization-server` | OAuth / OIDC Grant 处理、Authorization / Token Endpoint 路由与 Token 签发；不拥有认证方法实现 |
| Apollo `authorization-server` | 租户 RP 配置、交互与 Grant 协议适配、用户映射、凭据仓储、短信/TOTP/审计 Port 实现 |
| Apollo Web | 登录、Passkey、附加验证、Passkey 管理页面 |
| Apollo 数据库 | Passkey 凭据、challenge、附加验证凭据/绑定、策略与审计数据 |

依赖方向：

```text
iam-authentication
  -> iam-core

iam-authorization-server-flow
  -> iam-authentication

iam-webauthn
  -> iam-authentication
  -> com.yubico:webauthn-server-core

iam-authorization-server
  -> iam-authentication
  -> iam-core

apollo authorization-server
  -> SparkIAM public contracts
  -> Apollo storage / SMS / audit implementations
```

`iam-authentication` 只依赖 `iam-core`，不依赖 `iam-webauthn`、OAuth Grant 或 FlowEngine。Flow 自动配置通过 `AuthenticationMethodHandler` / `VerificationMethodHandler` Registry 注入实现。Apollo 仅实现用户、凭据、渠道、策略和存储 Port。

### 5.2 Yubico `java-webauthn-server` 选型

采用：

```text
com.yubico:webauthn-server-core
```

实施要求：

1. 在 SparkIAM 仓库锁定版本，并记录 SHA-256 与 dependency tree。
2. 完成 Java 8、Boot2、Boot3 Jakarta、许可证、安全公告和传递依赖评审。
3. 只在 `iam-webauthn` 出现 Yubico import。
4. SparkIAM 公共 API 使用自有 `byte[]` / base64url 契约。
5. Yubico 异常统一映射为 SparkIAM 安全错误，不透出内部异常细节。
6. 不使用 Yubico 内置内存存储作为生产存储。
7. 通过 Port 接入 Apollo 数据库实现。
8. 使用官方测试向量与真实设备回归。

内部适配：

```text
YubicoWebAuthnClient
YubicoCredentialRepositoryAdapter
YubicoRegistrationAdapter
YubicoAssertionAdapter
WebAuthnExceptionTranslator
```

`RelyingParty` 按租户 / 应用 RP 配置构建并缓存；配置变更必须原子替换缓存，不在请求中修改既有对象。

### 5.3 Browser Flow 目标拓扑

```text
AuthenticationTask
  -> AuthenticationMethodRegistry
       PASSWORD | PASSKEY | SOCIAL
  -> IdentityStatusValidationTask
  -> VerificationTask [conditional]
       TOTP | SMS_OTP | RECOVERY_CODE
  -> AssuranceAssessmentTask
  -> ConsentTask [conditional]
  -> authorization code
```

实施说明：

1. 授权端点创建 login interaction 时同步创建 Browser Flow session。
2. `AuthenticationTask` 在尚无 command 时返回 `AUTHENTICATION_REQUIRED` 与服务端策略计算的 `authenticationMethods`。方法选择不建模为独立 FlowTask。
3. 密码、Passkey、社交登录由 Registry 选择具体 `AuthenticationMethodHandler`，Flow 拓扑不包含具体方法分支。
4. Apollo `POST /oauth/interactions/resume` 只把严格 HTTP command 转成 Flow resume input，不直接调用密码或 WebAuthn 核心构造身份。
5. `IdentityStatusValidationTask` 统一校验认证后的主体、租户、账号状态和应用准入。
6. `VerificationTask` 强制上下文已有 `AuthenticatedIdentity`，只记录 verification evidence，不得创建或替换主体。
7. `AssuranceAssessmentTask` 统一评估 `AuthenticationEvidence` 与 `VerificationEvidence`。
8. Passkey 默认不触发 TOTP / SMS；确有高保障策略时由 assurance 策略显式要求。
9. 社交平台 callback 保留专用 HTTP adapter，adapter 校验 state 并将结果转为内部 `authentication.complete(SOCIAL)` 恢复同一 Task。
10. `SocialAuthenticationMethodHandler` 只负责把已验证的外部身份和本地主体解析结果转换为 `AuthenticatedIdentity` / `AuthenticationEvidence`；它委托现有 `SocialLoginCoordinator`，不直接承担第三方协议或本地账户注册。

需要新增 / 修改 Flow 契约：

```text
FlowTaskEnum:
  authentication
  identity-status-validation
  verification
  assurance-assessment

InteractionType:
  AUTHENTICATION_REQUIRED
  ACCOUNT_BINDING_REQUIRED
  VERIFICATION_REQUIRED
  CONSENT_REQUIRED
```

新增 FlowContext keys：

```text
authentication.command
authentication.challenge_id
authentication.evidence
verification.command
verification.challenge_id
verification.evidence
```

删除旧 keys：`mfa_code`、`mfa_challenge_id`。

### 5.4 FlowTaskResult 扩展

新增：

```java
FlowTaskResult.AuthenticationRequired
FlowTaskResult.AuthenticationCompleted
FlowTaskResult.VerificationRequired
FlowTaskResult.VerificationCompleted
FlowTaskResult.AssuranceAccepted
```

只有 `AuthenticationCompleted` 可以携带新建立的 `AuthenticatedIdentity`。`VerificationCompleted` 只携带 `VerificationEvidence`，并必须与 Flow 内已有 subject 一致。

### 5.5 OAuth Grant 与认证方法边界

`ExtensionAuthorizationGrantHandler` 按 OAuth `grant_type` 分派，负责 Client、Grant 白名单、Scope、resource、Flow 启动/恢复和 Token 签发语义；它不是 `AuthenticationMethodHandler`。

| 协议入口 | 认证方法 | 授权 Grant |
| --- | --- | --- |
| Browser 登录 | `PASSWORD` / `PASSKEY` / `SOCIAL` | `authorization_code` |
| 存量直接密码登录 | `PASSWORD` | `extension_password` |
| 社交 ticket 兑换 | 已完成的 `SOCIAL` 认证证据 | `social_login_ticket` |

`ExtensionAuthorizationPasswordGrantHandler` 调整为协议适配器：完成参数白名单、机密客户端和租户边界校验后，将密码 proof 放入 `AuthorizationGrantFlowStart` 的 transient attachment，由 direct-grant Flow 中同一 `AuthenticationTask` 执行 PASSWORD Handler。密码绝不得进入持久化 attributes。

本期没有“客户端不经 Authorization Code + PKCE，直接使用 Passkey 换取 Token”的已确认需求，因此不实现 `ExtensionAuthorizationPasskeyGrantHandler`。未来如出现该需求，必须以独立 Grant、ADR 和威胁模型评审，并仍复用 `PasskeyAuthenticationMethodHandler`。

### 5.6 WebAuthn Port

```java
public interface WebAuthnCredentialStore {
    Optional<WebAuthnCredentialRecord> findByCredentialId(String credentialId);
    List<WebAuthnCredentialRecord> findActiveByUser(String tenantId, String userId);
    void insert(WebAuthnCredentialRecord credential);
    boolean updateAuthenticationState(WebAuthnAuthenticationState state);
}

public interface WebAuthnChallengeStore {
    WebAuthnChallengeRecord create(WebAuthnChallengeRecord record);
    Optional<WebAuthnChallengeRecord> findPending(String challengeId);
    WebAuthnChallengeRecord claimForVerification(WebAuthnChallengeClaim claim);
    void complete(String challengeId, String reason);
    void fail(String challengeId, String errorCode);
}

public interface WebAuthnRpConfigurationResolver {
    WebAuthnRpConfiguration resolve(String tenantId, String clientId);
}

public interface WebAuthnUserAccountResolver {
    WebAuthnAccount resolve(WebAuthnCredentialReference credential);
}
```

`claimForVerification` 必须是原子操作：

```sql
UPDATE sys_webauthn_challenge
SET status = 'VERIFYING'
WHERE id = :id
  AND interaction_id = :interactionId
  AND tenant_id = :tenantId
  AND client_id = :clientId
  AND purpose = :purpose
  AND status = 'PENDING'
  AND expires_at > NOW()
```

只有更新行数为 1 才继续验签。验签成功更新为 `CONSUMED`，失败更新为 `FAILED`。任何验证尝试都消费原 challenge；用户重试必须重新请求 options。

### 5.7 用户与租户映射

Passkey usernameless 登录按以下顺序解析：

1. Yubico 验证 credentialId 签名。
2. 使用 credentialId 读取 `sys_passkey_credential`。
3. 校验 credential 状态为 `ACTIVE`。
4. 校验 `tenant_id`、`rp_id` 与当前 interaction / client 配置一致。
5. 校验 assertion `userHandle` 等于存储的 `user_handle`。
6. 调用 Apollo `WebAuthnUserAccountResolver` 读取用户快照。
7. 构造 `AuthenticatedIdentity` 与 `AuthenticationEvidence`；主体、账号、租户和应用准入由后续 `IdentityStatusValidationTask` 统一校验。

失败统一返回安全错误，不区分“用户不存在”“credential 不存在”“userHandle 不匹配”。

`user_handle` 要求：

- 最大 64 bytes；
- 随机或不透明；
- 租户内稳定唯一；
- 不使用 username、手机号、邮箱或可直接枚举的自增 ID 明文；
- 建议存储 base64url 编码后的 128-bit / 256-bit 随机值。

## 6. SparkIAM 实施范围

### 6.1 `iam-authentication`

新增公共契约：

- `AuthenticationMethod`
- `AuthenticationMethodDescriptor`
- `AuthenticationMethodRegistry`
- `AuthenticationMethodHandler`
- `AuthenticationCommand`
- `AuthenticationChallenge`
- `AuthenticationProof`
- `AuthenticationEvidence`
- `VerificationMethod`
- `VerificationMethodDescriptor`
- `VerificationMethodRegistry`
- `VerificationMethodHandler`
- `VerificationCommand`
- `VerificationProof`
- `VerificationChallenge`
- `VerificationEvidence`
- `AuthenticationAssuranceResult`

依赖限制：

- 只依赖 `iam-core`；
- 不依赖 `iam-authorization-server`、`iam-flow`、Spring Web、Servlet、Yubico 或 Apollo；
- 现有 `CredentialVerificationAuthenticator` 迁移或收敛为 PASSWORD Handler 使用的协议无关 Port，暂存调用方可通过兼容 facade 过渡；
- Registry 只接受启动时已注册且 descriptor 一致的 Handler，未知 method fail-closed。

退役以下类型，不进入新模块：

- `MfaStrategy`
- `MfaChallengeService`
- 固定 `mfa_code` 输入模型

### 6.2 `iam-webauthn`

实现：

- Yubico `RelyingParty` 配置与缓存；
- 注册 options 生成；
- 登录 assertion options 生成；
- challenge 生命周期；
- `clientDataJSON` type / challenge / origin 校验；
- RP ID hash 校验；
- credentialId 查找；
- COSE 公钥解析；
- ES256 / RS256 签名验证；
- User Verification、Backup Eligible、Backup State；
- sign count 更新与 clone warning 审计；
- 注册凭据与用户绑定校验；
- attestationObject credentialId 与外层 rawId 一致性校验；
- allowed algorithms 校验。

安全默认：

- `residentKey = required`；
- `userVerification = preferred`，高保障策略可要求 `required`；
- attestation 默认 `none`；
- 登录默认不传 `allowCredentials`；
- challenge 至少 16 bytes；
- challenge 一次性消费；
- 支持 ES256 与 RS256；
- iCloud Keychain 同步凭据 sign count 不作为唯一拒绝条件；
- counter 回退仅记录 clone warning，不单独拒绝，除非策略显式要求硬件绑定。

### 6.3 Flow 与自动配置

- 新增唯一通用 `AuthenticationTask`，通过 Registry 分派 PASSWORD / PASSKEY / SOCIAL Handler。
- 新增 `IdentityStatusValidationTask`，作为认证后的主体、租户、账号状态与应用准入门禁。
- 新增唯一通用 `VerificationTask`，通过 Registry 分派 TOTP / SMS_OTP / RECOVERY_CODE Handler。
- 新增 `AssuranceAssessmentTask`。
- 从默认 Flow 与自动配置移除 `MfaTask`。
- 禁止按 PASSWORD、PASSKEY、SOCIAL 创建方法专属 FlowTask。
- Browser Authorization Flow 与 direct-grant Flow 复用同一 `AuthenticationTask`，但各自保留协议绑定、Scope 冻结与完成语义。
- Boot2 / Boot3 自动配置分别装配。
- 用户自定义 Bean 优先。

## 7. Apollo User Center 实施范围

### 7.1 交互状态机

```text
GET /oauth/interactions/{id}
  -> AUTHENTICATION_REQUIRED / VERIFICATION_REQUIRED / CONSENT_REQUIRED

POST /oauth/interactions/resume
  -> Flow resume(typed command)
  -> 下一交互状态或授权结果

GET /oauth/interactions/social/callback
  -> 校验外部 provider state / code
  -> Flow resume(authentication.complete, method=SOCIAL)
```

社交 callback 仍由独立协议适配器接收；统一 Flow 只消费其验证后的内部结果。`SOCIAL` 认证完成与本地账户完成是两个状态：已有绑定时解析为 `AuthenticatedIdentity`；无绑定时根据供应商/租户 `bindingPolicy` 进入 `ACCOUNT_BINDING_REQUIRED`，由绑定或受控自动注册流程处理。

所有 Browser command 绑定 `interactionId + csrfToken`。Controller 只负责解析 HTTP、校验 interaction / CSRF / tenant、组装 typed resume input、调用 Flow orchestrator、渲染下一个状态，并应用 SSO session effect。Controller 不得根据 method 直接获取 Bean，不得直接调用密码、Social 或 WebAuthn 核心构造身份。

`resume` 请求使用严格封闭 command：

```json
{
  "interactionId": "...",
  "csrfToken": "...",
  "command": {
    "type": "authentication.begin",
    "authenticationMethod": "PASSKEY"
  }
}
```

```json
{
  "interactionId": "...",
  "csrfToken": "...",
  "command": {
    "type": "verification.complete",
    "verificationMethod": "TOTP",
    "challengeId": "...",
    "proof": {
      "kind": "otp",
      "value": "123456"
    }
  }
}
```

不允许客户端提交 authentication purpose、ACR 结论或任意 Flow key；当前 Task、可用 method 和安全要求均由服务端已冻结的 Flow / 策略决定。

### 7.2 Passkey options 响应

```json
{
  "challengeId": "opaque-server-challenge-id",
  "publicKey": {
    "challenge": "base64url-challenge",
    "rpId": "example.com",
    "userVerification": "preferred",
    "timeout": 60000
  }
}
```

`challengeId` 只用于服务端定位，前端提交 assertion 时原样返回。服务端仍必须校验其与 interaction / tenant / client / purpose 绑定。

### 7.3 Passkey assertion proof

```json
{
  "challengeId": "...",
  "id": "...",
  "rawId": "...",
  "type": "public-key",
  "response": {
    "clientDataJSON": "...",
    "authenticatorData": "...",
    "signature": "...",
    "userHandle": "..."
  }
}
```

该对象只能作为 `authentication.complete` command 的 `proof`，不提供独立的 Passkey 验证端点。

验证成功后：

1. SparkIAM Task 完成 WebAuthn ceremony。
2. Apollo 用户解析 Port 返回不可变用户快照。
3. Flow 设置 `AuthenticatedIdentity`。
4. `AssuranceAssessmentTask` 记录主认证证据。
5. 按策略进入附加验证、Consent 或授权结果。
6. Apollo Web adapter 应用 SSO session effect。
7. 记录登录审计。

### 7.4 附加验证 command

`verification.begin` 提交 `verificationMethod`；服务端必须校验该方法在当前 `VERIFICATION_REQUIRED` 交互的 allowed methods 中。

`verification.complete` 的 proof：

```json
{
  "challengeId": "...",
  "verificationMethod": "TOTP",
  "proof": {
    "kind": "otp",
    "value": "123456"
  }
}
```

状态规则：

- 一次只允许一个 active verification challenge；
- begin 新验证方法时旧 challenge 原子失效；
- verify 失败后 challenge 进入 `FAILED`；
- TOTP 可按策略允许有限重试并重新下发 challenge；
- SMS resend 具备冷却和每日上限；
- 服务端返回 `VERIFICATION_REQUIRED`。
- 选择、验证与重发都通过统一 `/resume` 端点执行，不新增附加验证方法专属 URL。

### 7.5 已登录 Passkey 管理

```text
POST   /admin/authentication/passkeys/registration/options
POST   /admin/authentication/passkeys/registration
GET    /admin/authentication/passkeys
PATCH  /admin/authentication/passkeys/{id}
DELETE /admin/authentication/passkeys/{id}
```

注册 options 必须包含 `challenge`、`rp.id`、`rp.name`、`user.id`、`user.name`、`user.displayName`、`pubKeyCredParams`、`authenticatorSelection`、`timeout`、`attestation`、`excludeCredentials`。

注册完成校验：

- challenge 原子 claim；
- origin / RP ID；
- credentialId 唯一；
- attestation credentialId 与 rawId 一致；
- alg 在允许列表；
- userHandle 与当前用户一致；
- resident key / discoverable credential 标志；
- UV / backup flags；
- 已有 Passkey 通过 `excludeCredentials` 降低重复注册概率。

### 7.6 租户 RP 配置

| 配置 | 规则 |
| --- | --- |
| `rpId` | 登录域名可注册父域；不是 OAuth client_id |
| `allowedOrigins` | 精确 HTTPS origin，含协议与端口 |
| `attestationPolicy` | 默认 `none` |
| `userVerification` | 默认 `preferred` |
| `residentKey` | 必须支持 `required` |
| `enabled` | 租户 / 应用级启用 |
| `algorithms` | 至少 ES256，建议包含 RS256 |

启动期校验 RP ID 与 origin host 父子关系、origin 唯一性、同域名应用配置冲突、生产 / 测试 / 预发隔离。

### 7.7 附加验证策略

新增 `ApplicationVerificationPolicySnapshot`：

```text
enabled
policyKind = TWO_FACTOR
trigger
targetAcr
allowedVerificationMethods
defaultVerificationMethod
userChoiceAllowed
authenticationMethodRules
```

规则：

1. 密码登录后只选择一个可用附加验证方法。
2. TOTP / SMS OTP / Recovery Code 是备选，不串行执行。
3. 多个验证方法可用时可允许用户选择。
4. Passkey 登录默认不触发 2FA。
5. 高敏 scope 触发独立 Step-up 策略，第一期不启用。
6. 未来 MFA 必须显式声明独立因素类别。

从旧 `sys_application_mfa` 映射到 `sys_application_verification_policy`：

| 旧字段 | 新语义 |
| --- | --- |
| `trigger_mode` | `trigger.mode` |
| `trigger_scopes` | `trigger.scopes` |
| `channel_priority` | allowed types 顺序 + default type，不表示串联 |
| `target_acr` | 新 ACR 目标 |
| `remember_device` | 第一版固定 false |
| `remember_ttl` | 不迁移 |
| `enabled` | `enabled` |

### 7.8 Apollo Web / 路由 / SSO 集成

必须修改：

- `AuthorizationInteractionContextFilter` 仅需支持现有 `/{id}`、`/resume` 和社交 callback，不新增 `passkey` / `authenticators` 方法白名单。
- `TenantInteractionPageUrlResolver` 支持 `AUTHENTICATION_REQUIRED` 与 `VERIFICATION_REQUIRED`。
- `LoginInteractionVO` 增加 `authenticationMethods`、`activeAuthenticationMethod`、`expectedAction`、`verificationMethods`、method-specific payload。
- 移除 `mfaRequired / mfaChannel / mfaMaskedTarget` 展示字段。
- `navigateToAuthorizationResult` 支持 `authentication_required` 与 `verification_required`。
- Password / Passkey / Social 使用同一登录页面容器，通过 method-specific 视图和 Conditional UI 切换，不新增 Passkey 专属路由。
- 旧 `/tenant/:tenant/auth/mfa` 切换为 `/tenant/:tenant/auth/verification`。
- 认证完成后由同一 resume result 应用 `SsoSessionEffect`。
- `prompt=login`、`max_age`、`acr_values` 必须强制重新进入 `AuthenticationTask`。

## 8. 数据模型

### 8.1 `sys_passkey_credential`

| 字段 | 说明 |
| --- | --- |
| `id` | 主键 |
| `tenant_id` | 租户 |
| `user_id` | 用户 |
| `user_handle` | base64url WebAuthn user handle，最大 64 bytes |
| `credential_id` | base64url credentialId，全局唯一 |
| `credential_id_bytes` | 可选 BLOB / VARBINARY 形式 |
| `public_key` | COSE 公钥或解析后公钥 |
| `public_key_format` | `COSE` / `JWK` |
| `alg` | 签名算法 |
| `rp_id` | RP ID |
| `sign_count` | 签名计数 |
| `backup_eligible` | 是否允许云备份 |
| `backup_state` | 当前备份状态 |
| `uv_initialized` | 注册时是否完成用户验证 |
| `aaguid` | authenticator AAGUID |
| `attestation_mode` | `NONE` / `DIRECT` / `ENTERPRISE` |
| `transports` | internal / hybrid / usb / nfc / ble |
| `device_name` | 用户可见名称 |
| `clone_warning` | clone 风险标记 |
| `created_origin` | 注册 origin |
| `last_used_origin` | 最近使用 origin |
| `last_used_at` | 最近使用时间 |
| `status` | `ACTIVE` / `REVOKED` |
| `version` | 乐观锁版本 |
| `created_at` / `updated_at` | 审计时间 |

约束：

- `credential_id` 唯一；
- `(tenant_id, user_id, status)` 索引；
- `(tenant_id, rp_id, user_handle)` 索引；
- `user_handle` 租户内唯一；
- credentialId 按 1023 bytes 上限设计。

### 8.2 `sys_webauthn_challenge`

| 字段 | 说明 |
| --- | --- |
| `id` | challenge ID |
| `tenant_id` | 租户 |
| `user_id` | 注册时必填；登录时可为空 |
| `interaction_id` | 授权交互 |
| `flow_session_reference` | Flow session |
| `client_id` | 客户端 |
| `challenge_hash` | challenge base64url 的 SHA-256 |
| `rp_id` | RP ID |
| `allowed_origins_snapshot` | 创建时允许 origin 快照 |
| `purpose` | `REGISTRATION` / `AUTHENTICATION` |
| `status` | `PENDING` / `VERIFYING` / `CONSUMED` / `EXPIRED` / `FAILED` |
| `attempt_count` | 尝试次数 |
| `expires_at` | 过期时间 |
| `claimed_at` | 原子 claim 时间 |
| `consumed_at` | 消费时间 |
| `failed_at` | 失败时间 |
| `failure_code` | 安全错误分类 |
| `created_ip` | 创建 IP |

规则：

- 同一 interaction / purpose 最多一个 PENDING challenge；
- 过期 challenge 惰性转换或定时清理；
- `VERIFYING` 只允许短暂存在，崩溃后由超时任务转 `FAILED`；
- 原始 challenge 不落日志。

### 8.3 `sys_user_verification_credential`

| 字段 | 说明 |
| --- | --- |
| `id` | 主键 |
| `tenant_id` | 租户 |
| `user_id` | 用户 |
| `instance_id` | 同类型多实例标识 |
| `verification_method` | 附加验证方法 |
| `status` | `ACTIVE` / `DISABLED` / `RETIRING` |
| `display_name` | 用户可见名称 |
| `secret_ciphertext` | TOTP secret 等加密敏感材料 |
| `secret_key_version` | 加密 key 版本 |
| `target_ciphertext` | 手机号 / 邮箱等加密投递目标 |
| `target_masked` | 展示用脱敏目标 |
| `configuration_json` | 类型专属配置，不保存敏感明文 |
| `verified_at` | 最近验证时间 |
| `last_used_at` | 最近使用时间 |
| `failure_count` | 连续失败次数 |
| `locked_until` | 锁定截止时间 |
| `created_at` / `updated_at` | 审计时间 |

唯一约束：

```text
tenant_id + user_id + verification_method + instance_id
```

`SINGLE_PER_USER` 类型由应用层结合 descriptor 校验；`MULTI_INSTANCE` 类型允许同类型多行。

### 8.4 `sys_recovery_code`

恢复码独立建表，字段包括 `id`、`tenant_id`、`user_id`、`code_hash`、`status`、`used_at`、`created_at`。

规则：

- 只存哈希；
- 一次性使用；
- 支持批量生成和撤销；
- 不作为常规第二因素优先展示。

### 8.5 `sys_verification_challenge`

| 字段 | 说明 |
| --- | --- |
| `id` | challenge ID |
| `tenant_id` / `user_id` | 归属 |
| `client_id` | 客户端 |
| `interaction_id` | 授权交互 |
| `flow_session_reference` | Flow session |
| `verification_method` | 附加验证方法 |
| `proof_kind` | proof 形态 |
| `expected_proof_hash` | SMS 等服务端生成证明的哈希 |
| `delivery_target_hash` | 投递目标摘要 |
| `status` | `PENDING` / `VERIFYING` / `CONSUMED` / `EXPIRED` / `FAILED` / `LOCKED` |
| `attempts` | 已尝试次数 |
| `resend_count` | 重发次数 |
| `last_sent_at` | 最近发送时间 |
| `expires_at` | 过期时间 |
| `consumed_at` | 消费时间 |

同样必须使用原子 claim，不允许 find 后消费。

### 8.6 敏感数据要求

- TOTP secret 加密存储，明文只在验证服务内存中短暂存在。
- 加密 key 由独立密钥管理流程提供，并支持版本轮换。
- 恢复码只存哈希。
- Passkey 公钥可明文，但必须防篡改和未授权更新。
- Challenge 到期即失效。
- 日志不得输出私钥、secret、验证码、恢复码、完整 assertion、attestationObject。

## 9. AMR / ACR 模型

### 9.1 AMR

| 场景 | AMR |
| --- | --- |
| 密码 | `pwd` |
| 密码 + TOTP | `pwd`, `otp`, `mfa` |
| 密码 + SMS | `pwd`, `sms`, `mfa` |
| Passkey | `webauthn`, `phr` |
| Passkey + UV | `webauthn`, `phr`, `user` |

`phr` 仅在确认 phishing-resistant 时输出。Passkey 默认不输出 `mfa`，避免把主认证误表达为 2FA/MFA 渠道。

### 9.2 ACR

```text
urn:spark-iam:acr:pwd
urn:spark-iam:acr:pwd-otp
urn:spark-iam:acr:passkey
urn:spark-iam:acr:passkey-user-verified
```

规则：

- TOTP 不宣称为 phishing-resistant。
- SMS 不满足 high assurance。
- UV required 且验证成功才满足 `passkey-user-verified`。
- `acr_values` essential 请求无法满足时返回协议错误，不静默降级。

## 10. 数据库迁移与一次性切换

### 10.1 迁移脚本

```text
# 已废弃的旧脚本集路径（仓库中已不存在），仅保留历史记录
scripts/sql/spark-iam-migration/mysql/0020-authentication-passkey-cutover-mysql.sql
scripts/sql/spark-iam-migration/kingbase/0020-authentication-passkey-cutover-kingbase.sql
```

脚本负责新建 Passkey / verification 表、迁移应用验证策略、直接删除废表 `sys_user_mfa`、记录切换状态并提供回滚说明。新建 TOTP 绑定由上线后 enrollment 流程产生，不转换旧表中的任何数据。

### 10.2 `sys_user_mfa` 直接退役

已确认 `sys_user_mfa` 是先前改造产生且无任何实际作用的废表。本计划不将它视为待迁移认证资产，不进行数据治理或兼容。

退役范围：

- DDL 使用 `DROP TABLE IF EXISTS sys_user_mfa`；
- 删除 Entity、Mapper、Repository、Service、Controller、前端管理入口与运行时读写；
- 删除 TOTP secret / scratch codes 旧数据转换、异常分流、数量对账与专项备份表逻辑；
- 当前 SQL README、当前建表基线与验收项不再将该表表达为有效模型；历史 migration 作为历史证据保留；
- 标准数据库发布备份仍按通用运维制度执行，但不为该废表设置专项迁移、恢复或兼容门禁。

### 10.3 `sys_application_mfa` 迁移

迁移到新 `sys_application_verification_policy`：

- `channel_priority` 映射为 allowed types 顺序；
- 首个可用且满足策略的类型映射为 default；
- `remember_device` 固定 false；
- `target_acr` 映射到新 ACR；
- 不允许多个 OTP 串行执行。

旧表不再被运行时读取。

### 10.4 可信设备处理

第一版：

- `rememberDevice` 固定 false；
- 现有 `sys_mfa_trusted_device` 全量撤销；
- 旧表保留审计，不参与运行时；
- 用户下一次需要 2FA 时重新验证；
- 后续如恢复该能力，必须改为服务端随机凭证 + 哈希存储模型。

### 10.5 Flow 定义迁移

迁移工具必须解析所有已发布 BROWSER Flow：

1. 将建立主体之前的方法专属节点收敛为 `authentication`。
2. 将 `mfa` task 替换为 `verification`。
3. 插入或复用 `identity-status-validation` 与 `assurance-assessment` 节点。
4. 更新依赖边和 condition evaluator，并确保 Flow 不包含 PASSWORD / PASSKEY / SOCIAL 方法分支。
5. 重新执行 Flow topology validator 并输出差异报告。

任何默认 Flow 或租户自定义 Flow 无法安全转换时，迁移预检失败；不允许静默回退默认 Flow。

### 10.6 活跃交互与会话

维护窗口内：

1. 停止新的授权交互或进入只读提示页。
2. 等待或强制过期活跃 authorization interaction。
3. 失效旧 MFA challenge。
4. 失效引用旧 MFA 模型的 Flow session。
5. 执行数据库和 Flow 定义迁移。
6. 发布同批前后端。
7. 验证通过后恢复新交互。

不提供旧 interaction / 旧 Flow session 的运行时反序列化兼容。

## 11. Apollo User Web 实施范围

### 11.1 登录页

- 展示服务端返回的 `authenticationMethods`。
- “使用 Passkey 登录”按钮。
- 用户名输入框 `autocomplete="username webauthn"`。
- Conditional UI 可用性探测。
- `navigator.credentials.get()`。
- base64url 编解码。
- 用户取消、超时、无凭据、浏览器不支持的回退提示。
- 回退密码登录。

流程：

```text
点击 Passkey
  -> POST /oauth/interactions/resume
       command = authentication.begin(PASSKEY)
  -> navigator.credentials.get()
  -> POST /oauth/interactions/resume
       command = authentication.complete(PASSKEY, challengeId, proof)
  -> 服务端 Flow 返回下一个状态
```

### 11.2 附加验证页面

服务端返回 `interaction.verificationMethods`、`interaction.activeVerificationMethod`、`interaction.proofKind`、`interaction.maskedTarget`、`interaction.resendAvailable`。

行为：

- TOTP / SMS 均可用时显示选择器；
- 一次只执行一个附加验证方法；
- 通过 `/oauth/interactions/resume` 提交 `verification.begin`、`verification.complete` 或 `verification.resend` command；
- 完成请求提交 `challengeId + verificationMethod + proof`；
- 前端路由与结果类型使用 `VERIFICATION_REQUIRED`；
- 不保留旧 `mfa_code` 请求。

### 11.3 Passkey 管理页

- 添加 Passkey；
- 多凭据列表；
- 重命名；
- 撤销；
- 最近使用时间；
- 删除最后一个 Passkey 前的备用恢复方式校验。

### 11.4 前端边界

前端不得：

- 自行判断登录强度或 ACR；
- 自行拼接 RP 配置；
- 把设备指纹当作 Passkey；
- 将 assertion 或敏感 proof 写入持久日志；
- 把 WebAuthn 结果提交给业务 BFF 后再转发给授权服务器。

## 12. 关键流程

### 12.1 Passkey 登录

```text
浏览器
  -> 授权端点创建 interaction + Browser Flow
  -> AuthenticationTask 返回 AUTHENTICATION_REQUIRED
  -> 用户选择 PASSKEY
  -> Controller resume(authentication.begin, PASSKEY)
  -> AuthenticationTask 通过 Registry 调用 PasskeyAuthenticationMethodHandler
  -> Handler 创建 WebAuthn challenge
  -> 浏览器 navigator.credentials.get()
  -> 用户 Face ID / Touch ID / 安全密钥确认
  -> Controller resume(authentication.complete, PASSKEY, assertion)
  -> Handler 原子 claim challenge
  -> Yubico 验证 challenge / origin / RP ID / 签名 / credential
  -> Apollo UserAccountResolver 返回用户快照
  -> AuthenticationTask 设置 AuthenticatedIdentity + AuthenticationEvidence
  -> IdentityStatusValidationTask
  -> AssuranceAssessmentTask
  -> Consent / authorization result
  -> Apollo Web adapter 创建 SSO session
```

### 12.2 密码 + 2FA

```text
AuthenticationTask
  -> AuthenticationMethodRegistry
  -> PasswordAuthenticationMethodHandler
  -> IdentityStatusValidationTask
  -> VerificationTask [conditional]
  -> 用户完成 TOTP 或 SMS 二选一
  -> VerificationCompleted + VerificationEvidence
  -> AssuranceAssessmentTask
  -> Consent / authorization result
```

### 12.3 社交登录

```text
用户选择 SOCIAL
  -> SocialProviderProtocolAdapter 创建 state 并重定向第三方
  -> provider callback 校验 state / code / profile
  -> SocialAuthenticationMethodHandler 委托 SocialLoginCoordinator
  -> SocialPrincipalResolver 查找本地绑定
  -> 已绑定：生成 AuthenticatedIdentity + AuthenticationEvidence
  -> 未绑定：ACCOUNT_BINDING_REQUIRED
       -> 受控绑定，或显式允许的 AccountProvisioningPolicy 自动注册
  -> SocialBindingPersister 幂等保存绑定并刷新资料
  -> IdentityStatusValidationTask
  -> AssuranceAssessmentTask
  -> Consent / authorization code，或门户 login ticket
```

社交的自动注册、绑定和资料刷新属于本地账户生命周期，不得由通用 `AuthenticationTask` 直接写用户表；其结果必须回到统一主体状态和审计链路。

### 12.3 高风险 Step-up

第一期只保留模型，不启用业务入口。后续设计必须绑定 `operationId`、`subject`、`session id`、`client id`、`required acr`、`expires at` 和 replay policy。Step-up 不配置在 2FA/MFA 渠道列表中。

## 13. 分阶段实施计划

实施过程中的完成状态、验证命令、遗留风险和下一步记录在 [现行专题：passkey-2fa-mfa-implementation-plan](014-passkey-2fa-mfa-implementation-plan.md)。

### Phase 0：决策与门禁

| 任务 | 项目 | 完成标准 |
| --- | --- | --- |
| ADR-0012 签署 | Apollo / SparkIAM | 架构边界确认 |
| Yubico 版本评审 | SparkIAM | Java 8 / Boot2 / Boot3 / 许可证 / dependency tree / SHA-256 记录 |
| RP ID 与 origin 决策 | Apollo | 环境、origin、HTTPS 域名清单冻结 |
| Flow 拓扑评审 | SparkIAM | 主体认证 / 附加验证 / Assurance 拓扑冻结 |
| 数据库模型评审 | Apollo | MySQL / KingbaseES DDL、废表退役与策略迁移通过评审 |

### Phase 1：SparkIAM 契约

| 任务 | 项目 | 完成标准 |
| --- | --- | --- |
| `AuthenticationMethod` | SparkIAM | PASSWORD / PASSKEY / SOCIAL 值对象、descriptor 与 Registry 测试完成 |
| `VerificationMethod` | SparkIAM | TOTP / SMS_OTP / RECOVERY_CODE 值对象、descriptor 与 Registry 测试完成 |
| typed command / proof | SparkIAM | 封闭 union、方法与 proof 匹配、长度限制和校验完成 |
| evidence 契约 | SparkIAM | AuthenticationEvidence / VerificationEvidence 生命周期与持久化边界完成 |
| 注册冲突校验 | SparkIAM | 重复、未知、非法用途启动失败 |

### Phase 2：SparkIAM WebAuthn

| 任务 | 项目 | 完成标准 |
| --- | --- | --- |
| Yubico adapter | SparkIAM | 公共 API 不暴露 Yubico 类型 |
| 注册 / 登录 ceremony | SparkIAM | Yubico 测试向量通过 |
| atomic challenge Port | SparkIAM | 多节点并发 claim 测试通过 |
| credential Port | SparkIAM | 查找、保存、状态更新完成 |
| 签名验证测试 | SparkIAM | origin、RP ID、challenge、签名、重放失败路径覆盖 |

### Phase 3：SparkIAM Flow

| 任务 | 项目 | 完成标准 |
| --- | --- | --- |
| AuthenticationTask | SparkIAM | Registry 分派 PASSWORD / PASSKEY / SOCIAL，建立身份并记录认证证据 |
| IdentityStatusValidationTask | SparkIAM | 统一校验主体、账号、租户与应用准入 |
| VerificationTask | SparkIAM | Registry 分派附加验证方法，只记录 VerificationEvidence |
| AssuranceAssessmentTask | SparkIAM | AMR / ACR 统一输出 |
| 旧 MfaTask 与方法专属 Task 禁用 | SparkIAM | 默认 Flow、自动配置和拓扑中无旧 Task 或方法分支 |

### Phase 4：Apollo 适配与数据库

| 任务 | 项目 | 完成标准 |
| --- | --- | --- |
| RP 配置 | Apollo | 租户 / 应用配置与启动校验完成 |
| 交互 Controller | Apollo | 只做 HTTP / Flow resume 适配 |
| 凭据与 challenge 存储 | Apollo | 原子 SQL / Repository 完成 |
| 用户解析 | Apollo | credential + userHandle + tenant 绑定完成 |
| 策略模型 | Apollo | 新附加验证策略完成 |
| 路由 / SSO 集成 | Apollo | interaction filter、URL resolver、SSO effect 完成 |
| `sys_user_mfa` 退役 | Apollo | DROP DDL、后端和前端引用清零，不实施数据迁移 |
| Extension Password Grant 适配 | Apollo / SparkIAM | Grant 校验后以 transient PASSWORD command 进入通用 AuthenticationTask |
| Flow 定义迁移 | Apollo | 默认 / 租户 Flow 全部通过 validator |

### Phase 5：Apollo Web

| 任务 | 项目 | 完成标准 |
| --- | --- | --- |
| Passkey 登录 | Apollo Web | 按钮、Conditional UI、assertion 提交与回退完成 |
| 附加验证交互 | Apollo Web | typed proof 渲染与多种 VerificationMethod 选择完成 |
| Passkey 管理 | Apollo Web | 添加、重命名、撤销、多凭据管理完成 |
| 单元与 E2E | Apollo Web | 编解码、异常、回退、交互路由覆盖 |

### Phase 6：发布验收

| 任务 | 项目 | 完成标准 |
| --- | --- | --- |
| 维护窗口演练 | Apollo | 备份、迁移、回滚、恢复 rehearsal 完成 |
| 核心认证回归 | Apollo | 密码 / Passkey / 社交 / 2FA / Consent / Token 完成 |
| 真实设备验收 | Apollo | iCloud、Chrome、安全密钥、跨设备完成 |
| 灰度 | Apollo | 按租户 / 应用启用 Passkey |

## 14. 测试与验收门禁

### 14.1 SparkIAM 单元测试

- `OAuth2Grant` 风格值对象等价与非法输入。
- `AuthenticationMethod` 仅接受 PASSWORD / PASSKEY / SOCIAL，未知值 fail-closed。
- `VerificationMethod` 标准值、扩展值、空白值。
- descriptor 注册成功、重复失败、未知失败。
- typed proof kind 与 descriptor 不匹配拒绝。
- payload 超限拒绝。
- 原始 password、assertion、OTP 与恢复码 proof 不进入可持久化 FlowSession、日志或审计正文。
- OAuth Grant 名称与 `AuthenticationMethod` 分属不同 Registry，不允许互相注册或直接比较。
- Yubico 异常映射不泄露内部细节。
- WebAuthn challenge TTL。
- challenge 原子 claim。
- challenge 重放拒绝。
- origin 不匹配拒绝。
- RP ID hash 不匹配拒绝。
- credential 不存在拒绝。
- userHandle 不匹配拒绝。
- 签名错误拒绝。
- 注册与登录类型混用拒绝。
- 默认 Flow 不再注册或路由到旧 `MfaTask`。

### 14.2 SparkIAM Flow 测试

- `AuthenticationTask` 无 command 时产生 `AUTHENTICATION_REQUIRED` 和服务端允许的方法集合。
- PASSWORD / PASSKEY / SOCIAL 均由同一 `AuthenticationTask` 通过 Registry 分派并建立身份。
- Flow 拓扑不包含按 PASSWORD / PASSKEY / SOCIAL 分支的方法专属 Task。
- `authentication.begin(PASSKEY)` 后 Flow session 保持暂停状态，但只保存 challenge 引用，不保存敏感 proof。
- `authentication.complete(PASSKEY)` 后进入 `IdentityStatusValidationTask`。
- `VerificationTask` 返回 `VerificationCompleted`，不返回或替换 `AuthenticatedIdentity`。
- AssuranceAssessment 正确聚合 AMR / ACR。
- `prompt=login` / `max_age` / essential ACR 强制重新认证。
- 旧 `mfa_code` resume input 拒绝。
- Browser Authorization Code Flow 与 Extension Password Grant Flow 复用 AuthenticationMethod Handler，但保留各自 Grant 完成语义。

### 14.3 Apollo 集成测试

- Passkey 登录成功建立身份。
- Passkey 登录失败不泄露用户存在性。
- 跨租户 credential 拒绝。
- 跨应用 RP 配置冲突拒绝。
- 已撤销 credential 拒绝。
- 已禁用应用或租户拒绝。
- CSRF / interactionId 不匹配拒绝。
- Passkey 默认不触发 TOTP / SMS。
- 密码 + TOTP 成功。
- 密码 + SMS 成功。
- TOTP 与 SMS 不串行执行。
- essential ACR 无法满足时返回协议错误。
- 双库 DDL 执行与回滚。
- `sys_user_mfa` 可直接 DROP，Entity、Mapper、Service、Controller、前端和当前 SQL / 文档引用清零。
- 新 TOTP 绑定仅由上线后的 enrollment 流程产生，不从旧表推导。
- 旧 `sys_application_mfa` 策略映射正确。
- 旧 trusted device 全量失效。
- 默认与租户自定义 Flow 迁移后通过 topology validator。
- 迁移后运行时代码、Mapper 和 SQL 对旧表引用清零。
- `extension_password` 参数与 Client 校验后只传递 transient PASSWORD command，由通用 AuthenticationTask 完成认证。
- 未定义 `ExtensionAuthorizationPasskeyGrantHandler`，Passkey Browser 登录最终只签发 authorization code。

### 14.4 Web 测试

- WebAuthn 支持检测。
- base64url 编解码。
- 用户取消后可重试。
- 无 Passkey 时回退密码。
- Conditional UI 不可用时仍可点击按钮登录。
- 多种附加验证方法选择。
- challenge 切换时旧 challenge 失效。
- Passkey 管理增删改。
- 不记录敏感 payload。

### 14.5 并发与多节点测试

- 两个节点同时 claim 同一 WebAuthn challenge，只有一个成功。
- 两个节点同时 claim 同一 verification challenge，只有一个成功。
- challenge claim 后服务崩溃，超时后状态可恢复。
- credential sign count 并发更新使用乐观锁。
- Flow session resume 重放只有一个成功。
- 多节点 RP 配置缓存刷新一致。

### 14.6 真实设备验收

本期范围（2026-09-14 收敛）：只用平台认证器；**USB / FIDO2 安全密钥 DEFERRED（后续实现）**。
设备与浏览器矩阵见 `spark-iam/docs/plans/2026-09-13-flow-end-state-b-implementation-plan.md` §9.21
「验收设备来源（D9）」。

- macOS Safari + iCloud Keychain。
- iOS Safari + iCloud Keychain。
- Chrome / Edge 桌面平台认证器。
- 跨设备扫码 / hybrid transport。
- ~~USB 安全密钥~~（DEFERRED：本期不验收；注册参数未固定 `authenticatorAttachment`，USB/roaming 协议上未被拒绝，但未验证）。
- Passkey 删除与恢复路径。

## 15. 安全与运维要求

1. 所有 WebAuthn 入口必须 HTTPS。
2. origin 必须精确匹配，不允许通配符。
3. RP ID 必须是登录域名可注册父域。
4. challenge 至少 16 bytes 随机数，TTL 不超过 5 分钟。
5. challenge 验证前原子 claim。
6. assertion 验证失败统一返回安全错误。
7. credentialId、userHandle、tenant、RP ID 四方一致才允许登录。
8. 撤销 Passkey 后立即不可用于新认证。
9. Yubico 依赖版本、SHA-256、dependency tree 和 CVE 评审记录归档。
10. TOTP secret、恢复码、短信验证码不得以明文日志输出。
11. `/oauth/interactions/resume` 必须按 command type、method、tenant、interaction 与来源执行分层限流，Passkey options、验证选择与重发不得绕过统一限流入口。
12. SMS 必须同时具备单次冷却、每日上限和异常告警。
13. 同一 interaction 限制活跃 challenge 数。
14. 新增安全事件接入现有审计 / 指标体系。

## 16. 发布与回滚

发布采用维护窗口内一次性切换：

```text
发布前构建与回归
  -> 备份 DB、Flow 定义、配置和迁移状态
  -> 预检应用验证策略 / Flow 定义 / 废表代码引用
  -> 停止新授权交互
  -> 等待或强制过期活跃 interaction / Flow session
  -> 执行 DDL，直接 DROP sys_user_mfa
  -> 迁移应用策略与 Flow 定义
  -> 撤销旧 trusted device
  -> 同批发布 SparkIAM / Apollo 后端 / Apollo Web
  -> 核心认证与 2FA 回归
  -> 解除冻结
  -> Passkey 按租户灰度
```

灰度策略：

- 按租户 / 应用启用 Passkey；
- 先只展示登录入口，不设为唯一登录方式；
- 已有密码登录保持可用；
- Passkey 管理页只允许已认证用户注册；
- 观察登录成功率、取消率、失败分类、平均耗时、challenge 争夺次数。

回滚：

1. 仅 Passkey 问题时，关闭租户 / 应用 Passkey，前端隐藏入口，保留已注册凭据。
2. 附加验证模型整体失败时，恢复迁移前数据库备份和上一版发布包，不做运行时双链路回退。
3. 完整回滚会丢弃切换窗口内新增的 Passkey 和新绑定数据；如部分保留新表，必须标记 quarantine，不允许旧代码或重升级代码直接信任。
4. 回滚后必须重新执行密码、社交、TOTP、Consent 和 Token 回归。

## 17. 待评审问题

> 后续任务与待确认/决策项统一收敛在
> `spark-iam/docs/plans/2026-09-14-overall-implementation-task-list.md`（总体实施任务清单，单一入口）：
> 发布验收（维护窗口、核心回归、真实设备、灰度）、Redis/多节点验证、Kingbase 实测、
> WebAuthn ACR 口径与待评审问题的当前状态、验收证据与外部依赖都在该文件；Flow 侧决策结论见
> `2026-09-13-flow-end-state-b-implementation-plan.md` §9.21。

| 问题 | 建议 | 结论（2026-09-23） |
| --- | --- | --- |
| Yubico 具体版本 | Phase 0 锁定；必须通过 Java 8 / Boot2 / Boot3 / 许可证 / 安全评审 | 锁定 **2.9.0**，确认（T-30 已完成锁定与 CVE 归档） |
| SMS 是否默认展示 | 可选，但不作为高 assurance；TOTP 优先展示 | 采纳：可选但**不作为高 assurance，TOTP 优先展示** |
| 恢复路径首选 | 多 Passkey、恢复码、受控人工恢复；避免单一短信恢复 | 采纳：**多 Passkey / 恢复码优先**，避免单一短信恢复；补充要求：**恢复码提供生成文件下载的选项** |
| 社交登录 Handler 边界 | `SOCIAL` 保留为 AuthenticationMethod；各 provider 通过 `providerId` 区分。`SocialAuthenticationMethodHandler` 只收敛认证结果，第三方协议由 adapter 负责，绑定/自动注册由独立 resolver、persister 和 provisioning policy 负责 | 确认，维持现设计与实现 |
| Passkey 直接 Token Grant | 本期不实现；如未来确有非 Browser 需求，另立 Grant、ADR 和威胁模型，并复用 `PasskeyAuthenticationMethodHandler` | 确认**本期不做** |
| 原生 App Passkey | Web 先行；App 后续补 `webcredentials` Associated Domains 与 AASA | 确认**延后**，App 后续补 Associated Domains 与 AASA |
