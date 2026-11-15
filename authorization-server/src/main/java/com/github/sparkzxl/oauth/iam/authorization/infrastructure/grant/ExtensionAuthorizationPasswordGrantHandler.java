package com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant;

import com.github.sparkzxl.iam.authentication.OtpVerificationProof;
import com.github.sparkzxl.iam.authentication.RecoveryCodeVerificationProof;
import com.github.sparkzxl.iam.authentication.VerificationCommand;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.core.oauth2.*;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.flow.FlowContext;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationAuthenticator;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationRequest;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationResult;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import com.github.sparkzxl.iam.server.grant.*;
import com.github.sparkzxl.iam.server.token.endpoint.TokenEndpointRequest;
import com.github.sparkzxl.iam.server.token.endpoint.TokenIssuanceResult;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.application.service.LoginAuditApplicationService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloFlowResumePolicyGuard;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;

/**
 * <p>
 * {@code extension_password} 扩展授权的 Flow 输入适配器。
 * </p>
 *
 * <p>该处理器负责扩展 Grant 的租户边界、参数白名单和完成后的令牌语义；Flow 的解析、会话冻结、恢复、
 * 客户端绑定与交互响应由 SparkIAM 顶层 {@link com.github.sparkzxl.iam.server.grant.AuthorizationGrantFlowOrchestrator}
 * 统一编排。密码凭据校验只作为建立初始身份的输入，恢复阶段的附加验证只通过 transient
 * {@link VerificationCommand} 进入 Flow。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-24 10:20:00
 */
@Slf4j
public final class ExtensionAuthorizationPasswordGrantHandler
        implements ExtensionAuthorizationGrantHandler, AuthorizationGrantFlowHandler {

    /**
     * 已登记的存量密码扩展授权类型。
     */
    static final OAuth2Grant GRANT = ExtensionOAuth2Grant.EXTENSION_PASSWORD.grantType();
    /**
     * 恢复请求中声明附加验证方法的参数名。
     */
    static final String PARAM_VERIFICATION_METHOD = "verification_method";
    /**
     * 恢复请求中承载一次性验证码或恢复码的参数名。
     */
    static final String PARAM_VERIFICATION_CODE = "verification_code";
    /**
     * 指向待恢复 Flow 会话的不透明引用参数名。
     */
    static final String PARAM_INTERACTION_REFERENCE = "interaction_reference";
    /**
     * 直接授权 Flow 的类型值。
     */
    private static final String DIRECT_GRANT_FLOW_TYPE = "direct-grant";
    /**
     * 已登记客户端属性中的可信租户标识键。
     */
    private static final String TENANT_ID = "tenant_id";

    /**
     * 扩展授权的用途、展示名称及 Access/Refresh Token 签发策略。
     */
    public static final ExtensionGrantDescriptor DESCRIPTOR = ExtensionGrantDescriptor.of(
                    GRANT, ExtensionGrantUsage.AUTHORIZATION_SERVER, ExtensionGrantUsage.OAUTH2_CLIENT)
            .withIssuancePolicy(ExtensionGrantIssuancePolicy.accessAndRefreshToken())
            .withDisplayName(ExtensionOAuth2Grant.EXTENSION_PASSWORD.displayName());

    private final LoginAuditApplicationService loginAuditApplicationService;
    private final ApolloFlowResumePolicyGuard flowResumePolicyGuard;
    private final CredentialVerificationAuthenticator credentialVerificationAuthenticator;
    /**
     * 附加验证方法解析：内建与宿主自定义编码统一走注册表。
     */
    private final VerificationMethodResolver verificationMethodResolver;

    /**
     * 创建密码扩展授权的 Flow 输入适配器。
     *
     * @param credentialVerificationAuthenticator 认证资源拥有者密码凭据的顶层 SPI
     * @param loginAuditApplicationService        统一登录审计应用服务
     * @param flowResumePolicyGuard               恢复中断 Flow 前执行协议策略校验的守卫
     * @param verificationMethodResolver          附加验证方法解析器
     */
    public ExtensionAuthorizationPasswordGrantHandler(CredentialVerificationAuthenticator credentialVerificationAuthenticator,
                                                      LoginAuditApplicationService loginAuditApplicationService,
                                                      ApolloFlowResumePolicyGuard flowResumePolicyGuard,
                                                      VerificationMethodResolver verificationMethodResolver) {
        this.credentialVerificationAuthenticator = java.util.Objects.requireNonNull(credentialVerificationAuthenticator,
                "credentialVerificationAuthenticator 不能为空");
        this.loginAuditApplicationService = java.util.Objects.requireNonNull(loginAuditApplicationService,
                "loginAuditApplicationService 不能为空");
        this.flowResumePolicyGuard = java.util.Objects.requireNonNull(flowResumePolicyGuard,
                "flowResumePolicyGuard 不能为空");
        this.verificationMethodResolver = java.util.Objects.requireNonNull(verificationMethodResolver,
                "verificationMethodResolver 不能为空");
    }

    /**
     * 返回该处理器支持的扩展授权描述。
     *
     * @return 存量密码扩展授权的描述与签发策略
     */
    @Override
    public ExtensionGrantDescriptor descriptor() {
        return DESCRIPTOR;
    }

    /**
     * 为仅依赖旧认证 SPI 的调用方返回空身份。
     *
     * <p>密码授权必须由顶层 Token Grant Flow 路径执行，避免绕过 Flow 会话与 MFA 编排。</p>
     *
     * @param request Token Endpoint 的扩展授权请求
     * @param client  已完成客户端认证的注册客户端
     * @param scopes  已解析的请求 Scope
     * @return 始终为空，要求调用方经 Token Grant Flow 执行
     */
    @Override
    public Optional<AuthenticatedIdentity> authenticate(TokenEndpointRequest request, RegisteredClient client,
                                                        Set<String> scopes) {
        return Optional.empty();
    }

    /**
     * 判断请求是否用于恢复已有的 MFA 交互。
     *
     * @param request Token Endpoint 请求
     * @return 请求包含交互引用时返回 {@code true}
     */
    @Override
    public boolean isFlowResumeRequest(TokenEndpointRequest request) {
        return request != null && request.additionalParameters().containsKey(PARAM_INTERACTION_REFERENCE);
    }

    /**
     * 创建首次直接授权 Flow 的受控输入。
     *
     * @param context 已通过客户端认证和 Grant 准入校验的授权上下文
     * @return 直接授权 Flow 的类型和已认证初始身份
     * @throws AuthorizationServerException 客户端租户、凭证或参数白名单无效时抛出
     */
    @Override
    public AuthorizationGrantFlowStart start(AuthorizationGrantContext context) {
        TokenEndpointRequest request = context.request();
        String tenantId = tenantId(context.client());
        if (tenantId == null || StringUtils.isAnyBlank(request.username(), request.password())
                || !hasOnlyInitialInput(request)) {
            throw invalidCredentials();
        }
        CredentialVerificationResult authentication = credentialVerificationAuthenticator.authenticate(
                new CredentialVerificationRequest(context.client(), request.username().trim(), request.password()));
        if (authentication == null) {
            log.error("Extension password credential verifier returned no result: clientId={}, tenantId={}",
                    context.client().clientId(), tenantId);
            throw new AuthorizationServerException(OAuth2ErrorCodes.SERVER_ERROR, "凭证校验器未返回结果");
        }
        if (!authentication.isAuthenticated()) {
            CredentialVerificationResult.Reason reason = authentication.reason();
            if (reason == null) {
                log.error("Extension password credential verifier returned an invalid failure result: "
                        + "clientId={}, tenantId={}", context.client().clientId(), tenantId);
                throw new AuthorizationServerException(OAuth2ErrorCodes.SERVER_ERROR, "凭证校验器返回了无效的失败结果");
            }
            log.error("Extension password credential verification rejected: reason={}, clientId={}, tenantId={}",
                    reason, context.client().clientId(), tenantId);
            throw invalidCredentials(reason);
        }
        AuthenticatedIdentity identity = authentication.identity();
        String subject = identity.principal() == null ? null : identity.principal().subject();
        if (StringUtils.isBlank(subject)) {
            throw new AuthorizationServerException(OAuth2ErrorCodes.SERVER_ERROR, "凭证校验器返回的身份信息不完整");
        }
        return new AuthorizationGrantFlowStart(DIRECT_GRANT_FLOW_TYPE, Collections.emptyMap(),
                Collections.emptyMap(), identity, null);
    }

    /**
     * 创建恢复 Flow 的 transient 附加验证输入。
     *
     * @param context 已通过客户端认证和 Grant 准入校验的授权上下文
     * @return 绑定当前客户端的交互引用和 VerificationCommand
     * @throws AuthorizationServerException 恢复参数或租户边界无效时抛出
     */
    @Override
    public AuthorizationGrantFlowResume resume(AuthorizationGrantContext context) {
        TokenEndpointRequest request = context.request();
        if (tenantId(context.client()) == null || !hasOnlyResumeInput(request)) {
            throw new AuthorizationServerException(OAuth2ErrorCodes.INVALID_REQUEST, "密码授权交互输入无效");
        }
        flowResumePolicyGuard.check(context.client());
        String methodValue = request.additionalParameters().get(PARAM_VERIFICATION_METHOD);
        String verificationCode = request.additionalParameters().get(PARAM_VERIFICATION_CODE);
        VerificationCommand command = verificationCommand(methodValue, verificationCode);
        try {
            return new AuthorizationGrantFlowResume(
                    request.additionalParameters().get(PARAM_INTERACTION_REFERENCE),
                    Collections.singletonMap(FlowContext.KEY_VERIFICATION_COMMAND, command));
        } finally {
            if (verificationCode != null) {
                request.additionalParameters().put(PARAM_VERIFICATION_CODE, "");
            }
        }
    }

    /**
     * 在 Flow 建立身份后校验租户、发布登录事件并签发令牌。
     *
     * @param context  当前授权上下文
     * @param identity Flow 已建立的认证身份
     * @param scopes   首次请求解析并冻结在 Flow 会话中的 Scope
     * @return Access Token 与允许时的 Refresh Token
     * @throws AuthorizationServerException 身份租户与客户端租户不一致时抛出
     */
    @Override
    public TokenIssuanceResult complete(AuthorizationGrantContext context, AuthenticatedIdentity identity,
                                        Set<String> scopes) {
        if (!tenantMatches(identity, tenantId(context.client()))) {
            throw new AuthorizationServerException(OAuth2ErrorCodes.INVALID_GRANT, "扩展授权凭证无效");
        }
        String resource = context.issuanceService().resolveResourceIndicator(context.client(),
                context.request().resource());
        TokenIssuanceResult result = TokenIssuanceResult.ofToken(context.issuanceService().issueTokenPair(context.client(), identity,
                GRANT, scopes, DESCRIPTOR.issuancePolicy().refreshTokenEnabled(), resource));
        loginAuditApplicationService.recordPasswordGrantSuccess(Long.valueOf(identity.principal().subject()),
                identity.principal().tenantId());
        return result;
    }

    private boolean hasOnlyInitialInput(TokenEndpointRequest request) {
        return request.additionalParameters().isEmpty();
    }

    private boolean hasOnlyResumeInput(TokenEndpointRequest request) {
        if (request == null || request.additionalParameters().size() != 3
                || StringUtils.isAnyBlank(request.additionalParameters().get(PARAM_INTERACTION_REFERENCE),
                request.additionalParameters().get(PARAM_VERIFICATION_METHOD),
                request.additionalParameters().get(PARAM_VERIFICATION_CODE))
                || hasUnexpectedResumeEndpointParameters(request)
                || !request.scopes().isEmpty()) {
            return false;
        }
        return request.additionalParameters().containsKey(PARAM_INTERACTION_REFERENCE)
                && request.additionalParameters().containsKey(PARAM_VERIFICATION_METHOD)
                && request.additionalParameters().containsKey(PARAM_VERIFICATION_CODE);
    }

    private VerificationCommand verificationCommand(String methodValue, String verificationCode) {
        VerificationMethod method = verificationMethodResolver.resolveOrNull(methodValue);
        if (method == null) {
            throw new AuthorizationServerException(OAuth2ErrorCodes.INVALID_REQUEST, "附加验证方式无效");
        }
        try {
            // 证明种类由方法自身声明，宿主不再维护"方法 → 证明类型"的分支。
            if (VerificationMethod.PROOF_KIND_RECOVERY_CODE.equals(method.proofKind())) {
                return VerificationCommand.complete(method, new RecoveryCodeVerificationProof(verificationCode));
            }
            if (VerificationMethod.PROOF_KIND_OTP.equals(method.proofKind())) {
                return VerificationCommand.complete(method, new OtpVerificationProof(verificationCode));
            }
        } catch (RuntimeException exception) {
            throw new AuthorizationServerException(OAuth2ErrorCodes.INVALID_REQUEST, "验证码无效");
        }
        throw new AuthorizationServerException(OAuth2ErrorCodes.INVALID_REQUEST, "不支持该附加验证方式");
    }

    private boolean hasUnexpectedResumeEndpointParameters(TokenEndpointRequest request) {
        return StringUtils.isNotBlank(request.username()) || StringUtils.isNotBlank(request.password())
                || StringUtils.isNotBlank(request.code()) || StringUtils.isNotBlank(request.redirectUri())
                || StringUtils.isNotBlank(request.refreshToken()) || StringUtils.isNotBlank(request.codeVerifier());
    }

    private AuthorizationServerException invalidCredentials() {
        return new AuthorizationServerException(OAuth2ErrorCodes.INVALID_GRANT, "扩展授权凭证无效");
    }

    private AuthorizationServerException invalidCredentials(CredentialVerificationResult.Reason reason) {
        // 描述由 Apollo 本地化目录按 Accept-Language 选择；原因仅供日志与审计使用。
        return AuthorizationServerException.publicError(OAuth2ErrorCodes.INVALID_GRANT, null);
    }

    private boolean tenantMatches(AuthenticatedIdentity identity, String tenantId) {
        return identity != null && identity.principal() != null && identity.principal().tenantId() != null
                && tenantId != null && tenantId.equals(identity.principal().tenantId());
    }

    private String tenantId(RegisteredClient client) {
        if (client == null
                || !OAuth2ClientAuthenticationMethods.isClientSecretAuthentication(client.clientAuthenticationMethod())) {
            return null;
        }
        Object tenantId = client.attributes().get(TENANT_ID);
        return tenantId instanceof String && StringUtils.isNotBlank((String) tenantId) ? (String) tenantId : null;
    }
}
