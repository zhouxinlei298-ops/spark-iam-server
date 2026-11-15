package com.github.sparkzxl.oauth.iam.authorization.application.exception;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.social.error.SocialLoginErrorCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 授权交互异常语义工厂契约。
 *
 * @author zhouxinlei
 * @since 2026-11-12
 */
class AuthorizationInteractionExceptionTest {

    @Test
    void interactionAndCapabilityFactoriesPreserveNotFoundProtocolCode() {
        assertEquals(OAuth2ErrorCodes.NOT_FOUND,
                AuthorizationInteractionException.interactionNotFound().code());
        assertEquals(OAuth2ErrorCodes.NOT_FOUND,
                AuthorizationInteractionException.recordNotFound().code());
        assertEquals(OAuth2ErrorCodes.NOT_FOUND,
                AuthorizationInteractionException.capabilityNotFound().code());
    }

    @Test
    void lifecycleAndParameterFactoriesUseDistinctDiagnosticCodes() {
        assertEquals(OAuth2ErrorCodes.INVALID_INTERACTION,
                AuthorizationInteractionException.interactionExpiredOrConsumed().code());
        assertEquals(OAuth2ErrorCodes.INVALID_INTERACTION,
                AuthorizationInteractionException.invalidInteraction().code());
        assertEquals(OAuth2ErrorCodes.INVALID_REQUEST,
                AuthorizationInteractionException.invalidRequestParameter().code());
    }

    @Test
    void identityFailureKeepsDiagnosticAndSocialProviderUsesItsOwnErrorCode() {
        AuthorizationInteractionException identity =
                AuthorizationInteractionException.identityUnresolved("USER_NOT_FOUND");

        assertEquals(OAuth2ErrorCodes.IDENTITY_UNRESOLVED, identity.code());
        assertEquals("USER_NOT_FOUND", identity.getMessage());
        assertEquals(SocialLoginErrorCode.PROVIDER_NOT_FOUND,
                AuthorizationInteractionException.socialProviderNotFound().code());
    }
}
