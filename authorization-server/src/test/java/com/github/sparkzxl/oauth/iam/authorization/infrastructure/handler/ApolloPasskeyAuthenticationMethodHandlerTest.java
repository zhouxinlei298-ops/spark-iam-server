package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.iam.authentication.AuthenticationCommand;
import com.github.sparkzxl.iam.authentication.AuthenticationMethod;
import com.github.sparkzxl.iam.authentication.AuthenticationRequest;
import com.github.sparkzxl.iam.authentication.PasskeyAuthenticationProof;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.observability.IamMetricsRecorder;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyService;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeClaim;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnOperation;
import com.github.sparkzxl.iam.webauthn.WebAuthnPolicy;
import com.github.sparkzxl.iam.webauthn.WebAuthnRpConfiguration;
import com.github.sparkzxl.iam.webauthn.YubicoRelyingPartyFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyChallengeException;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnRelyingPartyPort;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.WebAuthnChallengeMapper;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationLoginRestrictionQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;

/**
 * <p>
 * Passkey 认证处理器装配与错误路径测试
 * </p>
 * <p>断言失败的归因分类由框架 ceremony 测试覆盖；
 * 这里固定处理器只把「断言被拒」翻译成协议错误，挑战缺失等生命周期错误保持原样上抛，
 * 避免把基础设施异常伪装成凭据错误。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@ExtendWith(MockitoExtension.class)
class ApolloPasskeyAuthenticationMethodHandlerTest {

    private static final String TENANT = "tenant-a";
    private static final String CLIENT = "master";
    private static final String CREDENTIAL_ID = "XHIdyOkBSVDb6uZA82DNnw";

    @Mock
    private WebAuthnCredentialStore credentialStore;
    @Mock
    private WebAuthnChallengeStore challengeStore;
    @Mock
    private PasskeyCredentialRepository credentialRepository;
    @Mock
    private WebAuthnChallengeMapper challengeMapper;
    @Mock
    private ApolloUserDetailsService userDetailsService;
    @Mock
    private ApplicationLoginRestrictionQuery loginRestrictionQuery;

    private ApolloPasskeyAuthenticationMethodHandler handler;
    private WebAuthnRelyingPartyPort relyingPartyPort;

    @BeforeEach
    void setUp() {
        relyingPartyPort = (tenantId, clientId) -> Optional.of(new WebAuthnRpConfiguration(tenantId.value(), clientId,
                "localhost", Collections.singleton("http://localhost:3000")));
        handler = new ApolloPasskeyAuthenticationMethodHandler(
                new WebAuthnCeremonyService(new YubicoRelyingPartyFactory(), (tenant, client, operation) -> WebAuthnPolicy.builder().userVerification(operation == WebAuthnOperation.SECOND_FACTOR_VERIFICATION ? WebAuthnPolicy.UserVerification.REQUIRED : WebAuthnPolicy.UserVerification.PREFERRED).build(), IamObservabilityEventListener.NO_OP, IamMetricsRecorder.NO_OP),
                relyingPartyPort,
                userDetailsService,
                credentialStore,
                challengeStore,
                loginRestrictionQuery);
        // 挑战在存储中不存在：断言必然失败，用于验证归因翻译路径。
        lenient().when(challengeStore.claimForVerification(any(WebAuthnChallengeClaim.class)))
                .thenReturn(Optional.empty());
        lenient().when(challengeStore.findPending(anyString())).thenReturn(Optional.empty());
        lenient().when(credentialStore.findByCredentialId(any())).thenReturn(Optional.empty());
        lenient().when(credentialStore.findByUserHandle(any(TenantId.class), any()))
                .thenReturn(Optional.empty());
        lenient().when(credentialStore.findActiveByUser(any(TenantId.class), anyString()))
                .thenReturn(Collections.emptyList());
    }

    @Test
    void unavailableFrameworkChallengeIsTranslatedToRecoverableProtocolError() {
        PasskeyChallengeException exception =
                assertThrows(PasskeyChallengeException.class, () -> handler.authenticate(request()));

        // 框架不可用挑战统一映射为可恢复的 challenge_expired，不补查宿主状态。
        assertThat(exception.code()).isEqualTo(PasskeyChallengeException.CODE_EXPIRED);
    }

    @Test
    void infrastructureFailurePropagatesWithoutCredentialReclassification() {
        IllegalStateException storageFailure = new IllegalStateException("storage unavailable");
        org.mockito.Mockito.when(challengeStore.claimForVerification(any(WebAuthnChallengeClaim.class)))
                .thenThrow(storageFailure);
        org.junit.jupiter.api.Assertions.assertSame(storageFailure,
                assertThrows(IllegalStateException.class, () -> handler.authenticate(request())));
        org.mockito.Mockito.verifyNoInteractions(userDetailsService, credentialRepository, challengeMapper);
    }

    @Test
    void unknownAndInactiveFrameworkErrorsKeepDistinctProductRecoveryCodes() throws Exception {
        com.github.sparkzxl.iam.webauthn.InMemoryWebAuthnChallengeStore realChallenges =
                new com.github.sparkzxl.iam.webauthn.InMemoryWebAuthnChallengeStore();
        WebAuthnCeremonyService service = new WebAuthnCeremonyService(new YubicoRelyingPartyFactory(),
                (tenant, client, operation) -> WebAuthnPolicy.builder().build(),
                IamObservabilityEventListener.NO_OP, IamMetricsRecorder.NO_OP);
        handler = new ApolloPasskeyAuthenticationMethodHandler(service, relyingPartyPort, userDetailsService,
                credentialStore, realChallenges, loginRestrictionQuery);
        WebAuthnRpConfiguration rp = relyingPartyPort.resolve(TenantId.of(TENANT), CLIENT).get();
        for (boolean inactive : new boolean[]{false, true}) {
            byte[] id = java.util.Base64.getUrlDecoder().decode(CREDENTIAL_ID);
            if (inactive) {
                org.mockito.Mockito.when(credentialStore.findByCredentialId(any())).thenReturn(Optional.of(
                        new com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord(TENANT, "42", id,
                                new byte[16], new byte[1], 0, false, false, true, "localhost", "REVOKED",
                                null, null, null, null)));
            }
            com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyStart start = service.startAuthentication(rp,
                    credentialStore, realChallenges, "interaction-1", java.time.Duration.ofSeconds(60));
            String challenge = new com.fasterxml.jackson.databind.ObjectMapper().readTree(start.optionsJson())
                    .get("publicKey").get("challenge").asText();
            String clientData = "{\"type\":\"webauthn.get\",\"challenge\":\"" + challenge
                    + "\",\"origin\":\"http://localhost:3000\"}";
            byte[] authData = java.nio.ByteBuffer.allocate(37).put(java.security.MessageDigest.getInstance("SHA-256")
                    .digest("localhost".getBytes(java.nio.charset.StandardCharsets.UTF_8))).put((byte) 1).putInt(0).array();
            PasskeyAuthenticationProof proof = new PasskeyAuthenticationProof(start.challengeId(), CREDENTIAL_ID,
                    CREDENTIAL_ID, java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                    clientData.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(authData), "AAAA", null);
            com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyAssertionException failure = assertThrows(
                    com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyAssertionException.class,
                    () -> handler.authenticate(new AuthenticationRequest(TENANT, CLIENT, "interaction-1",
                            AuthenticationCommand.complete(AuthenticationMethod.PASSKEY, proof), Instant.now())));
            assertThat(failure.code()).isEqualTo(inactive
                    ? com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyAssertionException.CODE_CREDENTIAL_NOT_ACTIVE
                    : com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyAssertionException.CODE_CREDENTIAL_UNKNOWN);
        }
        org.mockito.Mockito.verifyNoInteractions(userDetailsService, credentialRepository, challengeMapper);
    }

    private AuthenticationRequest request() {
        PasskeyAuthenticationProof proof = new PasskeyAuthenticationProof("challenge-1", CREDENTIAL_ID,
                CREDENTIAL_ID, "eyJ0eXBlIjoid2ViYXV0aG4uZ2V0In0", "AAAA", "AAAA", null);
        return new AuthenticationRequest(TENANT, CLIENT, "interaction-1",
                AuthenticationCommand.complete(AuthenticationMethod.PASSKEY, proof), Instant.now());
    }
}
