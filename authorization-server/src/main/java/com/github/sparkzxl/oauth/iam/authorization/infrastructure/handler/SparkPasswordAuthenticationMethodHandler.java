package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.iam.authentication.*;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationAuthenticator;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationRequest;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationResult;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import java.util.Objects;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationLoginRestrictionQuery;
import com.github.sparkzxl.oauth.iam.authorization.application.service.LoginAuditApplicationService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.AuthenticationEvidenceFactory;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 将 PASSWORD proof 分派给 Apollo 凭据认证器。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 11:20:00
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class SparkPasswordAuthenticationMethodHandler implements PasswordAuthenticationMethodHandler {
    private final CredentialVerificationAuthenticator authenticator;
    private final RegisteredClientRepository clientRepository;
    private final ApplicationLoginRestrictionQuery loginRestrictionQuery;
    private final LoginAuditApplicationService loginAuditApplicationService;

    /**
     * 创建密码认证处理器。
     *
     * @param authenticator    Apollo 凭据认证器
     * @param clientRepository 注册客户端仓储
     * @param loginRestrictionQuery 应用登录准入查询
     * @param loginAuditApplicationService 登录审计应用服务
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public SparkPasswordAuthenticationMethodHandler(CredentialVerificationAuthenticator authenticator,
                                                     RegisteredClientRepository clientRepository,
                                                     ApplicationLoginRestrictionQuery loginRestrictionQuery,
                                                     LoginAuditApplicationService loginAuditApplicationService) {
        this.authenticator = Objects.requireNonNull(authenticator, "authenticator must not be null");
        this.clientRepository = Objects.requireNonNull(clientRepository, "clientRepository must not be null");
        this.loginRestrictionQuery = Objects.requireNonNull(loginRestrictionQuery,
                "loginRestrictionQuery must not be null");
        this.loginAuditApplicationService = Objects.requireNonNull(loginAuditApplicationService,
                "loginAuditApplicationService must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticationMethodDescriptor descriptor() {
        return new AuthenticationMethodDescriptor(AuthenticationMethod.PASSWORD,
                AuthenticationInteractionMode.DIRECT_PROOF, true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticationResult authenticate(AuthenticationRequest request) {
        PasswordAuthenticationProof proof = getPasswordAuthenticationProof(request);
        RegisteredClient client = clientRepository.findByClientId(request.clientId());
        char[] password = proof.passwordCopy();
        try {
            CredentialVerificationResult result = authenticator.authenticate(new CredentialVerificationRequest(
                    client, proof.username(), new String(password)));
            if (!result.isAuthenticated() || result.identity() == null
                    || result.identity().principal() == null) {
                throw credentialFailure(result);
            }
            ApplicationLoginRestrictionGuard.requireAllowed(loginRestrictionQuery, request, result.identity());
            recordAuthenticationAudit(result.identity(), request.tenantId());
            return new AuthenticationResult(result.identity(), AuthenticationEvidenceFactory.password(
                    result.identity(), request.tenantId(), request.clientId(), request.now()));
        } finally {
            java.util.Arrays.fill(password, '\0');
            proof.clear();
        }
    }

    /**
     * 记录登录页密码认证成功的审计事件。
     *
     * <p>审计按尽力而为处理：主体标识无法解析为用户 ID，或事件发布失败时，只告警、不阻断已经通过的认证。
     * 密码模式的扩展授权在授权成功后另有记录，且不经过本处理器，不会产生重复记录。</p>
     *
     * @param identity 已认证的身份
     * @param tenantId 登录请求的租户ID
     */
    private void recordAuthenticationAudit(AuthenticatedIdentity identity, String tenantId) {
        Long userId;
        try {
            userId = Long.valueOf(identity.principal().subject());
        } catch (NumberFormatException exception) {
            log.warn("登录页密码认证成功的审计未记录，主体标识不是用户ID | tenantId={}", tenantId);
            return;
        }
        try {
            loginAuditApplicationService.recordPasswordAuthenticationSuccess(userId, tenantId);
        } catch (RuntimeException exception) {
            log.warn("登录页密码认证成功的审计记录失败 | errorType={}", exception.getClass().getSimpleName());
        }
    }

    private @NonNull PasswordAuthenticationProof getPasswordAuthenticationProof(AuthenticationRequest request) {
        if (!(request.command() instanceof AuthenticationCommand.Complete)) {
            throw new IamException(OAuth2ErrorCodes.INVALID_REQUEST,
                    "password authentication requires completion command");
        }
        AuthenticationCommand.Complete command = (AuthenticationCommand.Complete) request.command();
        if (!(command.proof() instanceof PasswordAuthenticationProof)) {
            throw new IamException(OAuth2ErrorCodes.INVALID_REQUEST, "password proof is required");
        }
        return (PasswordAuthenticationProof) command.proof();
    }

    private IamException credentialFailure(CredentialVerificationResult result) {
        CredentialVerificationResult.Reason reason = result.reason();
        if (reason == CredentialVerificationResult.Reason.ACCOUNT_DISABLED) {
            return new IamException(OAuth2ErrorCodes.ACCOUNT_DISABLED, "account disabled");
        }
        if (reason == CredentialVerificationResult.Reason.ACCOUNT_LOCKED) {
            return AuthorizationServerException.publicError(OAuth2ErrorCodes.ACCOUNT_LOCKED,
                    retryAfterText(result.retryAfterSeconds()));
        }
        if (reason == null) {
            return new IamException(OAuth2ErrorCodes.SERVER_ERROR, "credential verification returned no reason");
        }
        // 用户不存在、密码错误和租户不匹配保持同一对外结果，避免账号探测。
        return new IamException(OAuth2ErrorCodes.INVALID_CREDENTIALS, "invalid credentials");
    }

    private static long roundedRetryAfterSeconds(long retryAfterSeconds) {
        if (retryAfterSeconds <= 0L) {
            return 60L;
        }
        return ((retryAfterSeconds + 29L) / 30L) * 30L;
    }

    private static String retryAfterText(long retryAfterSeconds) {
        long seconds = roundedRetryAfterSeconds(retryAfterSeconds);
        if (seconds < 60L) {
            return "登录尝试次数过多，为保护账号已临时限制登录，请约 " + seconds + " 秒后重试。";
        }
        long minutes = (seconds + 59L) / 60L;
        return "登录尝试次数过多，为保护账号已临时限制登录，请约 " + minutes + " 分钟后重试。";
    }
}
