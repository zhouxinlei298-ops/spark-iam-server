package com.github.sparkzxl.oauth.administration.principal.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPolicyProjection;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPolicyProjectionProvider;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountChallengeVO;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountChallengeVerifier;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountOperationJournal;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountRecoveryContact;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCommit;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** start/resetStart 内联下发挑战：未启用或签发异常时仅标注必需位并保持发码门槛关闭。 */
@ExtendWith(MockitoExtension.class)
class PublicRegistrationChallengeInlineTest {

    @Mock
    private TenantAuthPolicyProjectionProvider projectionProvider;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PublicRegistrationStateStore stateStore;

    @Mock
    private PublicRegistrationVerificationDelivery verificationDelivery;

    @Mock
    private PublicRegistrationAuditPublisher auditPublisher;

    @Mock
    private PublicPasswordResetCommit passwordResetCommit;

    @Mock
    private PublicAccountRequestRateLimiter rateLimiter;

    @Mock
    private PublicSelfRegistrationUserService selfRegistrationUserService;

    @Mock
    private PublicAccountChallengeVerifier challengeVerifier;

    @Mock
    private PublicAccountRecoveryContact recoveryContacts;

    @Mock
    private PublicAccountOperationJournal operations;

    @Mock
    private TenantLoginPolicy policy;

    @Mock
    private TenantInfo tenantInfo;

    private PublicRegistrationApplicationService service;

    @BeforeEach
    void setUp() {
        when(tenantInfo.getStatus()).thenReturn(Boolean.TRUE);
        when(projectionProvider.projection("master")).thenReturn(
                TenantAuthPolicyProjection.of(tenantInfo, policy));
        when(rateLimiter.allow(anyString(), anyString(), any(), anyString(), anyInt(), any()))
                .thenReturn(true);
        service = new PublicRegistrationApplicationService(projectionProvider, userRepository, stateStore,
                verificationDelivery, auditPublisher, passwordResetCommit, rateLimiter,
                selfRegistrationUserService, challengeVerifier, recoveryContacts, operations);
    }

    private void stubOpenRegistration() {
        when(policy.getRegistrationMode()).thenReturn("SELF_SERVICE");
        when(policy.getRegistrationMethods()).thenReturn("email");
    }

    @Test
    void startAttachesChallengeWhenVerifierAvailable() {
        stubOpenRegistration();
        when(stateStore.create("master", "email", "registration")).thenReturn("flow-1");
        when(challengeVerifier.available()).thenReturn(true);
        when(challengeVerifier.issue("master", "registration", "flow-1", "SEND_CODE"))
                .thenReturn(new PublicAccountChallengeVO("{\"algorithm\":\"SHA-256\"}", 120L));
        Map<String, Object> body = service.start("master", "email", "127.0.0.1").body();
        assertEquals(Boolean.TRUE, body.get("challengeRequired"));
        PublicAccountChallengeVO challenge = (PublicAccountChallengeVO) body.get("challenge");
        assertNotNull(challenge);
        assertEquals(120L, challenge.getExpiresIn());
    }

    @Test
    void startWithoutVerifierOnlyMarksRequiredFlag() {
        stubOpenRegistration();
        when(stateStore.create("master", "email", "registration")).thenReturn("flow-1");
        when(challengeVerifier.available()).thenReturn(false);
        Map<String, Object> body = service.start("master", "email", "127.0.0.1").body();
        assertEquals(Boolean.FALSE, body.get("challengeRequired"));
        assertNull(body.get("challenge"));
    }

    @Test
    void issueFailureKeepsFlowOpenButWithoutChallenge() {
        stubOpenRegistration();
        when(stateStore.create("master", "email", "registration")).thenReturn("flow-1");
        when(challengeVerifier.available()).thenReturn(true);
        when(challengeVerifier.issue(anyString(), anyString(), anyString(), anyString()))
                .thenThrow(new IllegalStateException("protocol unavailable"));
        Map<String, Object> body = service.start("master", "email", "127.0.0.1").body();
        assertEquals(Boolean.TRUE, body.get("challengeRequired"));
        assertNull(body.get("challenge"));
        assertNotNull(body.get("registrationId"));
    }

    @Test
    void resetStartAttachesResetBoundChallenge() {
        when(policy.getPasswordResetEnabled()).thenReturn(Boolean.TRUE);
        when(policy.getRevokeSessionsAfterReset()).thenReturn(Boolean.TRUE);
        when(policy.getPasswordResetMethods()).thenReturn("email");
        when(userRepository.getByTenantIdAndUsername("master", "user@example.com")).thenReturn(null);
        when(stateStore.createReset(eq("master"), eq("user@example.com"), isNull(), isNull(), isNull()))
                .thenReturn("reset-1");
        when(challengeVerifier.available()).thenReturn(true);
        when(challengeVerifier.issue("master", "password-reset", "reset-1", "SEND_CODE"))
                .thenReturn(new PublicAccountChallengeVO("{}", 120L));
        Map<String, Object> body = service.resetStart("master", "user@example.com", "127.0.0.1").body();
        PublicAccountChallengeVO challenge = (PublicAccountChallengeVO) body.get("challenge");
        assertNotNull(challenge);
        assertTrue(Boolean.TRUE.equals(body.get("challengeRequired")));
        assertFalse(challenge.getPayload().isEmpty());
    }
}
