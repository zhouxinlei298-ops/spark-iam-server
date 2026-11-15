package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.SensitiveOperationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 部署未装配 WebAuthn 仪式栈时的 fail-closed 语义（051 步进）：处理器为 null，WEBAUTHN 一律不可达。
 *
 * @author zhouxinlei
 * @since 2026-11-01
 */
class SensitiveOperationFactorServiceWithoutWebAuthnTest {

    @Test
    @SuppressWarnings("unchecked")
    void beginAndVerifyWebAuthnFailClosedWhenNoCeremonyStackIsWired() {
        ObjectProvider<SensitiveOperationWebAuthnHandlerProvider> absent = mock(ObjectProvider.class);
        when(absent.getIfAvailable()).thenReturn(null);
        SensitiveOperationFactorService service = new SensitiveOperationFactorService(
                mock(com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository.class),
                mock(com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher.class),
                mock(com.github.sparkzxl.oauth.iam.authorization.application.port.TotpCodeVerifier.class),
                mock(com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService.class),
                mock(com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService.class),
                mock(com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade.class),
                mock(SensitiveOperationChallengeStore.class),
                absent,
                mock(com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository.class));

        // 两个入口都在 handler == null 处 fail-closed，identity 不会被解引用（AuthenticatedIdentity 为 final，不可 mock）。
        AuthenticatedIdentity identity = null;

        SensitiveOperationException begin = assertThrows(SensitiveOperationException.class,
                () -> service.beginWebAuthn("tenant-a", "42", "master", identity, "challenge-1"));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_ACR_UNAVAILABLE, begin.getErrorCode());

        SensitiveOperationException verify = assertThrows(SensitiveOperationException.class,
                () -> service.verifyWebAuthn("tenant-a", "42", "master", identity, "challenge-1", "{}"));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CODE_INVALID, verify.getErrorCode());
        assertThat(Optional.of(verify.getErrorCode())).isPresent();
    }
}
