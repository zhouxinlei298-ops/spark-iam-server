# ADR-0012：认证方法、附加验证与 Yubico WebAuthn 边界

## 状态

已接受。

## 背景

Apollo 需要支持 Password、Passkey、Social 三种主体认证，以及已建立主体后的 TOTP、SMS OTP、恢复码等附加验证。既有实现以 `MfaTask`、`MfaStrategy`、`MfaChallengeService` 和 `mfa_code` 为中心，只适合验证码，不适合 WebAuthn assertion、typed proof、独立 assurance 证据或多实例凭据。

同时，SparkIAM 已有 `ExtensionAuthorizationGrantHandler`。需要明确 OAuth Grant 与认证方法的边界，避免因为密码存在扩展 Grant，就把 Passkey 也错误地建模为 Grant，或让每种认证方法演化为一套独立 Flow。

Keycloak 的参考实现同样区分 OAuth/OIDC Grant 协议处理与 Authenticator、Credential SPI：Passkey/WebAuthn 属于认证执行与凭据能力，不是 OAuth Grant。本项目采纳这一职责分离，但不照搬“每种方法一个 Flow execution”的实现形态，而采用通用 Task + Registry，以保持 Flow 拓扑稳定。

## 决策

1. 新增 SparkIAM `iam-authentication` 模块，承载协议无关的认证与附加验证契约。该模块只依赖 `iam-core`，不得依赖 OAuth Grant、FlowEngine、Spring Web、Yubico 或 Apollo 类型。
2. `AuthenticationMethod` 只表示能够建立主体或重新确认当前主体的方法，本期固定为 `PASSWORD`、`PASSKEY`、`SOCIAL`。不引入“主认证方式”分类；社交平台由 `providerId` 区分，不改名为 `FEDERATED`。
   `SOCIAL` 仅表示认证结果层的方法；第三方 OAuth/OIDC/JustAuth 授权协议由 `SocialProviderProtocolAdapter` 处理，本地绑定、自动注册和资料刷新由独立的主体解析、绑定持久化与账户 provisioning 策略处理。
3. `VerificationMethod` 表示已知主体后的附加验证，本期内置 `TOTP`、`SMS_OTP`、`RECOVERY_CODE`，并允许业务扩展远程生物核验。附加验证只能产生 `VerificationEvidence`，不得建立、替换或切换主体。
4. Browser Flow 使用唯一通用 `AuthenticationTask`，由 `AuthenticationMethodRegistry` 分派 `PasswordAuthenticationMethodHandler`、`PasskeyAuthenticationMethodHandler`、`SocialAuthenticationMethodHandler`。Flow 不为具体认证方法创建 Task 或拓扑分支。
5. 认证完成后执行 `IdentityStatusValidationTask`；需要第二因素时执行唯一通用 `VerificationTask`，由 `VerificationMethodRegistry` 分派具体 Handler；随后由 `AssuranceAssessmentTask` 汇总认证与附加验证证据。
   未绑定的社交身份进入 `ACCOUNT_BINDING_REQUIRED`，在绑定或显式允许的自动注册完成前，不产生可签发令牌的 `AuthenticatedIdentity`。
6. Browser 交互统一通过 `POST /oauth/interactions/resume` 提交封闭的 typed command：`authentication.begin`、`authentication.complete`、`verification.begin`、`verification.complete`、`verification.resend`。Social callback 保留专用 GET 协议适配器；已登录用户的 Passkey 凭据管理 API 保持独立。
7. `ExtensionAuthorizationGrantHandler` 只负责 OAuth Grant、Client、参数、Scope、Flow 启动/恢复和 Token 语义，不等同于认证方法。Browser Password、Passkey、Social 最终使用 `authorization_code`。
8. 存量 `ExtensionAuthorizationPasswordGrantHandler` 保留为 Token Endpoint 协议适配器；它完成 Grant、Client 和参数白名单校验后，将 PASSWORD command/proof 作为 transient attachment 交给通用 `AuthenticationTask`，不得持久化密码 proof。
9. 本期不实现 Passkey 扩展 Grant。未来若出现不经 Authorization Code + PKCE 的直接 Token 需求，必须另立 Grant、ADR 与威胁模型，并复用 `PasskeyAuthenticationMethodHandler`，不得复制 WebAuthn 认证实现。
10. 新增 `iam-webauthn`，采用 Yubico `java-webauthn-server` 实现 WebAuthn ceremony。Yubico 类型不得泄漏到 `iam-authentication`、Flow Task、Apollo 或 HTTP contract。
11. WebAuthn credential、challenge、RP 配置与用户解析使用 SparkIAM Port，由 Apollo 提供数据库和业务 Adapter。Challenge 使用原子 claim / complete / fail 生命周期，禁止查询后再单独消费。
12. `sys_user_mfa` 已确认为无实际作用的历史废表，不迁移、不治理、不建立专项备份表或兼容期；在维护窗口直接删除，同时清除 Entity、Mapper、Service、Controller、前端入口和当前文档引用。新的 TOTP 绑定仅由上线后的 enrollment 流程产生。
13. 旧 `MfaTask`、`MfaStrategy`、`MfaChallengeService`、`mfa_code` 和旧应用 MFA 运行时模型一次性退役。应用策略迁移为 `VerificationMethod` 集合与默认方法，一次只执行一种附加验证。
14. Passkey 产生 `AuthenticationEvidence`；附加验证产生 `VerificationEvidence`。原始 Password、WebAuthn assertion、OTP 和恢复码 proof 仅存在于当次 transient execution，不写入持久化 FlowSession、日志或审计正文。
15. TOTP 不声明 phishing-resistant，SMS 不满足 high assurance；Passkey 的 AMR / ACR 由统一 Assurance 策略根据 WebAuthn 验证结果输出。

目标 Flow：

```text
AuthenticationTask
  -> AuthenticationMethodRegistry [PASSWORD | PASSKEY | SOCIAL]
  -> IdentityStatusValidationTask
  -> VerificationTask [conditional]
       -> VerificationMethodRegistry [TOTP | SMS_OTP | RECOVERY_CODE]
  -> AssuranceAssessmentTask
  -> ConsentTask [conditional]
```

## 后果

### 正面

- OAuth Grant、主体认证、附加验证和 Assurance 职责清晰，命名不再与 WebAuthn authenticator 术语冲突。
- Browser 与存量直接密码 Grant 复用同一认证实现，减少绕过 Flow、策略和审计的风险。
- Flow 拓扑不随认证方法增加而膨胀；新增方法主要通过 descriptor、Registry 与 Handler 扩展。
- 社交登录保留第三方协议和本地账户生命周期的独立边界，同时可将最终认证结果纳入统一 Assurance 与授权链路。
- SparkIAM 复用成熟 WebAuthn 实现，Apollo 保留租户、用户、凭据、渠道和业务策略所有权。
- 直接退役废表，避免为无效数据设计迁移、兼容和恢复链路。

### 负面与权衡

- 需要重构 Browser 登录 Flow，并调整存量密码 Grant 对认证实现的调用方式。
- 维护窗口必须同时处理活跃 interaction、Flow session、默认 Flow、租户自定义 Flow 与前后端协议切换。
- Yubico 依赖版本需要完成 Java 8、Boot2、Boot3、许可证、传递依赖和安全维护评审。
- 第一版禁用 remember device，现有可信设备全部失效，用户需要重新完成附加验证。
- 不提供 Passkey 直接 Token Grant；需要此能力的客户端必须先采用 Authorization Code + PKCE，或等待独立安全评审。

## 备选方案

- **把 Passkey 作为附加验证方法**：拒绝。Passkey 在本场景中负责建立或重新确认主体，不能与已知主体后的 OTP/恢复码混为一类。
- **每种认证方法一个 FlowTask**：拒绝。方法差异属于 Handler 内的认证协议细节，会造成 Flow 拓扑与扩展类型耦合。
- **把 Passkey 实现成 Extension Authorization Grant**：拒绝作为默认方案。Grant 是令牌端点协议，Passkey 是认证方法；Browser 登录已有 Authorization Code + PKCE 的标准完成路径。
- **按 Keycloak execution 结构逐项照搬**：拒绝。采纳其 Grant 与认证 SPI 分离原则，但保留 SparkIAM 的通用 Task + Registry 模型。
- **由 Apollo 直接调用 WebAuthn 库**：拒绝。会绕过 Flow 并把通用协议实现散落在宿主业务中。
- **使用 Spring Security WebAuthn 作为核心实现**：拒绝。版本与当前 Java 8 / Boot2 主线不匹配，且会把框架耦合引入 SparkIAM。
- **使用 Keycloak 作为运行时组件**：拒绝。与 SparkIAM 的框架定位冲突，仅作为架构和安全实现参考。
- **自研 JCA 验签**：拒绝。WebAuthn 包含 CBOR、COSE、attestation、origin、RP hash、backup flags 和兼容性细节，安全维护成本过高。

## 实施状态（2026-09-11）

- SparkIAM `iam-authentication` 已落地并通过单元测试；模块依赖方向为仅依赖 `iam-core`。
- SparkIAM `iam-webauthn` 已采用 Yubico `webauthn-server-core:2.9.0`，当前公共 Port 未暴露 Yubico 类型；完整 ceremony 服务仍在实现中。
- Browser Flow 已切换为通用 `AuthenticationTask -> IdentityStatusValidationTask -> VerificationTask -> AssuranceAssessmentTask`，认证与附加验证 proof 仅进入 transient attachment，不进入 FlowSession。
- Flow adapter 与自动配置中的旧 `MfaTask`、`mfa` Task ID、`mfa-condition` 和 `mfa_code` context key 已删除；SparkIAM 协议核心旧 MFA runtime 包和 Apollo 旧引用仍待 Phase 4 清理。

## 关联

- [Passkey 与附加验证接入实施计划](../../../implementation-plans/014-passkey-2fa-mfa-implementation-plan.md)
- [ADR-0002：路由拥有认证](0002-route-owned-authentication.md)
- [ADR-0010：Token Grant Flow 编排](0010-token-grant-flow-orchestration.md)
- [ADR-0011：SparkIAM 租户能力与 Apollo 租户业务解耦](0011-spark-iam-tenant-boundary.md)
