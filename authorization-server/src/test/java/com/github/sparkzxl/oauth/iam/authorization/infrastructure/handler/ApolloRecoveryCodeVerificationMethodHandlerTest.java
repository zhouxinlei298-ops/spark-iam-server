package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.iam.authentication.RecoveryCodeVerificationProof;
import com.github.sparkzxl.iam.authentication.VerificationCommand;
import com.github.sparkzxl.iam.authentication.VerificationErrorCode;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationRequest;
import com.github.sparkzxl.iam.authentication.VerificationResult;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Instant;
import java.util.Collections;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.RecoveryCodeValue;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationDigest;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.RecoveryCodeRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ApolloRecovery编码VerificationMethod处理器测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class ApolloRecoveryCodeVerificationMethodHandlerTest {
    private static final Instant FIXED_INSTANT = Instant.parse("2026-09-12T04:05:06Z");

    private final RecoveryCodeRepository repository = mock(RecoveryCodeRepository.class);
    private final ApolloRecoveryCodeVerificationMethodHandler handler =
            new ApolloRecoveryCodeVerificationMethodHandler(repository);

    @Test
    void consumesActiveRecoveryCodeAtomicallyAndReturnsEvidenceOnly() {
        when(repository.consumeActive(anyString(), anyLong(), any(VerificationDigest.class), eq(FIXED_INSTANT)))
                .thenReturn(true);
        VerificationResult result = handler.verify(request());
        assertThat(result.evidence().method()).isEqualTo(VerificationMethod.RECOVERY_CODE);
        assertThat(result.evidence().subject()).isEqualTo("1");
        assertThat(result.evidence().tenantId()).isEqualTo("tenant-a");
        assertThat(result.evidence().clientId()).isEqualTo("web-client");
        assertThat(result.evidence().verifiedAt()).isEqualTo(FIXED_INSTANT);
    }

    @Test
    void failsWhenRecoveryCodeWasAlreadyConsumedByAnotherNode() {
        when(repository.consumeActive(anyString(), anyLong(), any(VerificationDigest.class), eq(FIXED_INSTANT)))
                .thenReturn(false);
        assertThatThrownBy(() -> handler.verify(request()))
                .isInstanceOfSatisfying(IamException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(VerificationErrorCode.VERIFICATION_CODE_INVALID.code()));
    }

    @Test
    void normalisesWhitespaceAndCaseBeforeHashingRecoveryCode() {
        when(repository.consumeActive(anyString(), anyLong(), any(VerificationDigest.class), eq(FIXED_INSTANT)))
                .thenReturn(true);

        handler.verify(request(" aaaaa-bbbbb-ccccc "));

        verify(repository).consumeActive(eq("tenant-a"), eq(1L), eq(RecoveryCodeValue.of("AAAAA-BBBBB-CCCCC").digest()),
                eq(FIXED_INSTANT));
    }

    private VerificationRequest request() {
        return request("AAAAA-BBBBB-CCCCC");
    }

    @Test
    void rejectsMalformedCodesBeforeQueryingTheRepository() {
        assertThatThrownBy(() -> handler.verify(request("recover-code")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("recovery code format is invalid");

        org.mockito.Mockito.verifyNoInteractions(repository);
    }

    private VerificationRequest request(String value) {
        IdentityPrincipal principal = new IdentityPrincipal("1", "alice", "Alice", null,
                "tenant-a", Collections.emptyMap());
        AuthenticatedIdentity identity = new AuthenticatedIdentity(principal, Collections.emptySet(),
                FIXED_INSTANT, Collections.emptyMap());
        return new VerificationRequest("tenant-a", "web-client", "interaction-1", identity,
                VerificationCommand.complete(VerificationMethod.RECOVERY_CODE,
                        new RecoveryCodeVerificationProof(value)),
                FIXED_INSTANT);
    }
}
