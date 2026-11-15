package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.github.sparkzxl.iam.core.assurance.FactorCategory;
import com.github.sparkzxl.iam.core.assurance.FactorEvidence;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.assurance.AcrLevel;
import com.github.sparkzxl.iam.server.assurance.AcrSatisfactionPolicy;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpCodeVerifier;
import com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 方法 → 类目/强度静态映射与实际验证产出一致性锁定（0013 方案 §3.1）。
 *
 * <p>{@code satisfiesAcrAlone} 的知识步判定依据是「所选方法单条全量证据能否独立满足
 * ACR」；本测试用与生产同源的 {@link AcrSatisfactionPolicy}，把映射表与
 * {@code verifyWebAuthn}/{@code verifyTotp} 实际产出的证据对齐——任何一侧单独漂移
 * （如 verifyWebAuthn 丢失 INHERENCE、映射表漏改）都会被本测试捕获。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-13
 */
class SensitiveOperationFactorServiceMethodAcrTest {

    private static final String TENANT = "tenant-home";
    private static final long USER_ID = 42L;
    private static final String SUBJECT = "42";
    private static final String CLIENT_ID = "master";

    private SensitiveOperationFactorService factorService;
    private UserVerificationCredentialRepository credentialRepository;
    private VerificationSecretCipher secretCipher;
    private TotpCodeVerifier totpCodeVerifier;
    private SensitiveOperationChallengeStore challengeStore;
    private com.github.sparkzxl.iam.authentication.VerificationMethodHandler webAuthnHandler;

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    void wire() {
        credentialRepository = mock(UserVerificationCredentialRepository.class);
        secretCipher = mock(VerificationSecretCipher.class);
        totpCodeVerifier = mock(TotpCodeVerifier.class);
        challengeStore = mock(SensitiveOperationChallengeStore.class);
        webAuthnHandler = mock(com.github.sparkzxl.iam.authentication.VerificationMethodHandler.class);
        ObjectProvider<SensitiveOperationWebAuthnHandlerProvider> provider = mock(ObjectProvider.class);
        lenient().when(provider.getIfAvailable()).thenReturn(() -> webAuthnHandler);
        @SuppressWarnings("unchecked")
        PasskeyCredentialRepository passkeyCredentialRepository = mock(PasskeyCredentialRepository.class);
        lenient().when(passkeyCredentialRepository.findActiveByUserForStepUp(anyString(), anyLong()))
                .thenReturn(Collections.singletonList(new com.github.sparkzxl.oauth.iam.authorization.domain.model.PasskeyCredential(
                        1L, TENANT, USER_ID, "cred-id-1", "测试 Passkey", null,
                        com.github.sparkzxl.oauth.iam.authorization.domain.model.PasskeyCredential.STATUS_ACTIVE,
                        null, LocalDateTime.now(), false, false, false, null, null, null, null, null)));
        factorService = new SensitiveOperationFactorService(credentialRepository, secretCipher,
                totpCodeVerifier, mock(SmsApiService.class), mock(SmsCodeService.class),
                mock(MfaContactFacade.class), challengeStore, provider,
                passkeyCredentialRepository);
    }

    /**
     * WEBAUTHN：verifyWebAuthn 实际产出 {POSSESSION, INHERENCE}+strong，与映射一致，
     * 单条证据即可独立满足 mfa-strong——非密码会话 + Tier-1 挑战免密码步（§3.1 量化依据）。
     */
    @Test
    void webAuthnMappingMatchesRealVerifyEvidenceAndAloneSatisfiesMfaStrong() {
        lenient().when(webAuthnHandler.verify(any())).thenAnswer(InvocationOnMock -> null);
        AuthenticatedIdentity identity = identity();
        FactorEvidence evidence = factorService.verifyWebAuthn(TENANT, SUBJECT, CLIENT_ID,
                identity, "challenge-1", "{\"challengeId\":\"sensitive-op:challenge-1\","
                        + "\"id\":\"credential-id-1\",\"rawId\":\"raw-credential-id\","
                        + "\"clientDataJSON\":\"e30\",\"authenticatorData\":\"aw\","
                        + "\"signature\":\"c2ln\"}");

        assertTrue(evidence.categories().contains(FactorCategory.POSSESSION));
        assertTrue(evidence.categories().contains(FactorCategory.INHERENCE));
        assertTrue(evidence.strong());
        AcrSatisfactionPolicy policy = new AcrSatisfactionPolicy();
        assertTrue(policy.satisfies(Collections.singletonList(evidence), AcrLevel.MFA_STRONG),
                "实际产出证据必须独立满足 mfa-strong");
        assertTrue(factorService.satisfiesAcrAlone("WEBAUTHN", AcrLevel.MFA_STRONG),
                "映射表必须与实际产出一致");
    }

    /**
     * TOTP：verifyTotp 实际产出单持有类目（非 strong），映射一致；单方法证据不可独立
     * 满足 mfa / mfa-strong——Tier-2 选 TOTP 时需要密码补知识类目。
     */
    @Test
    void totpMappingMatchesRealVerifyEvidenceAndAloneFailsMfa() {
        VerificationCredential credential = new VerificationCredential(7L, TENANT, USER_ID,
                "TOTP", "instance-1", VerificationCredential.STATUS_ACTIVE, "TOTP",
                "cipher-secret", null, null, LocalDateTime.now(), null, 0, null);
        when(credentialRepository.findActiveForStepUp(eq(TENANT), eq(USER_ID), eq("TOTP")))
                .thenReturn(Optional.of(credential));
        when(secretCipher.decrypt("cipher-secret")).thenReturn("JBSWY3DPEHPK3PXP");
        when(totpCodeVerifier.verify(eq("JBSWY3DPEHPK3PXP"), anyInt())).thenReturn(true);
        when(totpCodeVerifier.replayWindowMillis()).thenReturn(30_000L);
        when(challengeStore.tryAcquireTotpReplayGuard(anyString(), anyString(), anyLong()))
                .thenReturn(true);
        FactorEvidence evidence = factorService.verifyTotp(TENANT, USER_ID, SUBJECT, CLIENT_ID,
                "123456");

        assertEquals(Collections.singleton(FactorCategory.POSSESSION), evidence.categories());
        assertFalse(evidence.strong());
        AcrSatisfactionPolicy policy = new AcrSatisfactionPolicy();
        assertFalse(policy.satisfies(Collections.singletonList(evidence), AcrLevel.MFA),
                "单持有类目证据不可独立满足 mfa");
        assertFalse(factorService.satisfiesAcrAlone("TOTP", AcrLevel.MFA));
        assertFalse(factorService.satisfiesAcrAlone("TOTP", AcrLevel.MFA_STRONG));
        assertFalse(factorService.satisfiesAcrAlone("SMS_OTP", AcrLevel.MFA));
        assertFalse(factorService.satisfiesAcrAlone("SMS_OTP", AcrLevel.MFA_STRONG));
    }

    /**
     * 未登记方法（PASSWORD 无步进单方法语义、未知方法）一律 false（fail-closed）。
     */
    @Test
    void unregisteredMethodsNeverSatisfyAcrAlone() {
        assertFalse(factorService.satisfiesAcrAlone("PASSWORD", AcrLevel.MFA_STRONG));
        assertFalse(factorService.satisfiesAcrAlone("PASSWORD", AcrLevel.PWD));
        assertFalse(factorService.satisfiesAcrAlone("UNKNOWN", AcrLevel.PWD));
        assertFalse(factorService.satisfiesAcrAlone(null, AcrLevel.PWD));
    }

    private AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(
                new IdentityPrincipal(SUBJECT, "alice", "Alice", null, TENANT,
                        Collections.emptyMap()), Collections.emptySet(),
                java.time.Instant.now(), Collections.emptyMap());
    }
}
