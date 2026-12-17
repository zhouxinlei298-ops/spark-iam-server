package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.iam.authentication.*;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.webauthn.*;
import java.util.Objects;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationLoginRestrictionQuery;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnRelyingPartyPort;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.AuthenticationEvidenceFactory;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 调用 WebAuthn ceremony 并将本地凭据解析为 Apollo 身份。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 11:20:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloPasskeyAuthenticationMethodHandler implements PasskeyAuthenticationMethodHandler {

    private final WebAuthnCeremonyService ceremonyService;
    private final WebAuthnRelyingPartyPort relyingPartyPort;
    private final ApolloUserDetailsService userDetailsService;
    private final WebAuthnCredentialStore credentialStore;
    private final WebAuthnChallengeStore challengeStore;
    private final ApplicationLoginRestrictionQuery loginRestrictionQuery;

    /**
     * 创建 Passkey 认证处理器。
     *
     * @param ceremonyService    WebAuthn ceremony 服务
     * @param relyingPartyPort   RP 配置解析器
     * @param userDetailsService Apollo 用户详情服务
     * @param credentialStore    凭据存储 Port
     * @param challengeStore     challenge 存储 Port
     * @param loginRestrictionQuery 应用登录准入查询
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public ApolloPasskeyAuthenticationMethodHandler(WebAuthnCeremonyService ceremonyService,
                                                    WebAuthnRelyingPartyPort relyingPartyPort,
                                                    ApolloUserDetailsService userDetailsService,
                                                    WebAuthnCredentialStore credentialStore,
                                                    WebAuthnChallengeStore challengeStore,
                                                    ApplicationLoginRestrictionQuery loginRestrictionQuery) {
        this.ceremonyService = Objects.requireNonNull(ceremonyService, "ceremonyService must not be null");
        this.relyingPartyPort = Objects.requireNonNull(relyingPartyPort,
                "relyingPartyPort must not be null");
        this.userDetailsService = Objects.requireNonNull(userDetailsService, "userDetailsService must not be null");
        this.credentialStore = Objects.requireNonNull(credentialStore, "credentialStore must not be null");
        this.challengeStore = Objects.requireNonNull(challengeStore, "challengeStore must not be null");
        this.loginRestrictionQuery = Objects.requireNonNull(loginRestrictionQuery,
                "loginRestrictionQuery must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticationMethodDescriptor descriptor() {
        return new AuthenticationMethodDescriptor(AuthenticationMethod.PASSKEY,
                // Passkey 必须先取 WebAuthn options 再交断言，属于挑战-响应式交互。
                AuthenticationInteractionMode.CHALLENGE_RESPONSE, true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticationChallenge begin(AuthenticationBeginRequest request) {
        WebAuthnRpConfiguration configuration = resolveConfiguration(
                TenantId.of(request.tenantId()), request.clientId());
        WebAuthnCeremonyStart start = ceremonyService.startAuthentication(configuration, credentialStore,
                challengeStore, request.interactionId(), request.challengeTtl());
        return new AuthenticationChallenge(AuthenticationMethod.PASSKEY, start.challengeId(),
                start.optionsJson(), start.expiresAt());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticationResult authenticate(AuthenticationRequest request) {
        if (!(request.command() instanceof AuthenticationCommand.Complete)) {
            throw new IamException(OAuth2ErrorCodes.INVALID_REQUEST,
                    "passkey authentication requires completion command");
        }
        AuthenticationCommand.Complete command = (AuthenticationCommand.Complete) request.command();
        if (!(command.proof() instanceof PasskeyAuthenticationProof)) {
            throw new IamException(OAuth2ErrorCodes.INVALID_REQUEST,
                    "passkey assertion proof is required");
        }
        WebAuthnRpConfiguration configuration = resolveConfiguration(
                TenantId.of(request.tenantId()), request.clientId());
        PasskeyAuthenticationProof proof = (PasskeyAuthenticationProof) command.proof();
        WebAuthnAuthenticationSuccess success;
        try {
            success = ceremonyService.finishAuthentication(configuration, credentialStore, challengeStore,
                    request.interactionId(), proof);
        } catch (WebAuthnProtocolException failure) {
            // 仅将稳定的框架失败转换为产品/OAuth 错误；存储失败继续向上抛出。
            if (WebAuthnErrorCodes.CREDENTIAL_UNKNOWN.equals(failure.getErrorCode())) {
                throw com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyAssertionException.credentialUnknown(failure);
            }
            if (WebAuthnErrorCodes.CREDENTIAL_NOT_ACTIVE.equals(failure.getErrorCode())) {
                throw com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyAssertionException.credentialNotActive(failure);
            }
            if (WebAuthnErrorCodes.ASSERTION_INVALID.equals(failure.getErrorCode())) {
                throw com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyAssertionException.assertionRejected(failure);
            }
            if (WebAuthnErrorCodes.CHALLENGE_EXPIRED.equals(failure.getErrorCode())) {
                throw com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyChallengeException.expired(failure);
            }
            throw new com.github.sparkzxl.iam.core.exception.IamException(failure.getErrorCode(),
                    "Passkey 校验未通过，请重新发起请求", failure);
        }
        if (!configuration.tenantId().equals(success.credential().tenantId())) {
            throw new IamException(OAuth2ErrorCodes.INVALID_REQUEST, "credential tenant mismatch");
        }
        AuthenticatedIdentity identity = userDetailsService.loadBySubject(success.credential().userId());
        ApplicationLoginRestrictionGuard.requireAllowed(loginRestrictionQuery, request, identity);
        return new AuthenticationResult(identity, AuthenticationEvidenceFactory.passkey(identity,
                request.tenantId(), request.clientId(), request.now(), success.userVerified()));
    }

    private WebAuthnRpConfiguration resolveConfiguration(TenantId tenantId, String clientId) {
        return relyingPartyPort.resolve(tenantId, clientId).orElseThrow(
                () -> new IllegalArgumentException("passkey is not enabled for client")
        );
    }

}
