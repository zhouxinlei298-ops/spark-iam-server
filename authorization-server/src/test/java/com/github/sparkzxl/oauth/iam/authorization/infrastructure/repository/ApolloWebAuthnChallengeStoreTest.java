package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeClaim;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengePurpose;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeRecord;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.WebAuthnChallengeEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.WebAuthnChallengeMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ApolloWeb认证挑战Store测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class ApolloWebAuthnChallengeStoreTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-09-12T04:05:06Z");
    private static final LocalDateTime EXPECTED_NOW = LocalDateTime.ofInstant(FIXED_INSTANT, ZoneId.systemDefault());

    @Mock
    private WebAuthnChallengeMapper mapper;

    @Test
    void lifecycleUpdatesUseApplicationSuppliedTime() {
        ApolloWebAuthnChallengeStore store = new ApolloWebAuthnChallengeStore(mapper,
                Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        WebAuthnChallengeClaim claim = new WebAuthnChallengeClaim("challenge-1", TenantId.of("tenant-a"), "client-a", "interaction-1", WebAuthnChallengePurpose.AUTHENTICATION, null);
        when(mapper.claimForVerification("challenge-1", "tenant-a", "client-a", "interaction-1",
                "AUTHENTICATION", null, EXPECTED_NOW)).thenReturn(0);

        store.claimForVerification(claim);
        store.complete("challenge-1", "completed");
        store.fail("challenge-1", "invalid_proof");
        store.invalidatePending(TenantId.of("tenant-a"), "client-a", "interaction-1", WebAuthnChallengePurpose.AUTHENTICATION, "superseded");

        verify(mapper).claimForVerification("challenge-1", "tenant-a", "client-a", "interaction-1",
                "AUTHENTICATION", null, EXPECTED_NOW);
        verify(mapper).completeIfVerifying("challenge-1", EXPECTED_NOW);
        verify(mapper).failActiveChallenge("challenge-1", "invalid_proof", EXPECTED_NOW);
        verify(mapper).invalidatePending("tenant-a", "client-a", "interaction-1", "AUTHENTICATION", "superseded", EXPECTED_NOW);
    }

    /**
     * 所有宿主使用交互绑定，完整请求和策略快照必须持久化。
     */
    @Test
    void createStoresRequestAndPolicySnapshots() {
        ApolloWebAuthnChallengeStore store = new ApolloWebAuthnChallengeStore(mapper,
                Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC));
        WebAuthnChallengeRecord record = new WebAuthnChallengeRecord("challenge-flowless", "tenant-a", null, "interaction-1", "client-a", "challenge-hash", "login.example.com", "https://login.example.com", WebAuthnChallengePurpose.AUTHENTICATION, WebAuthnChallengeStatus.PENDING, 0, FIXED_INSTANT.plusSeconds(120), null, null, null, null, "{}", "{}");

        store.create(record);

        ArgumentCaptor<WebAuthnChallengeEntity> entity = ArgumentCaptor.forClass(WebAuthnChallengeEntity.class);
        verify(mapper).insert(entity.capture());
        assertEquals("{}", entity.getValue().getRequestJson());
        assertEquals("{}", entity.getValue().getPolicyJson());
    }
}
