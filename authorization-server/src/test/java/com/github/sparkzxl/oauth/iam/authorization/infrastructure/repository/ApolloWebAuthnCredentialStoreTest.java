package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.PasskeyCredentialEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.PasskeyCredentialMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ApolloWeb认证凭证Store测试。
 *
 * @author zhouxinlei
 * @since 2026-09-17
 */
@ExtendWith(MockitoExtension.class)
class ApolloWebAuthnCredentialStoreTest {

    @Mock
    private PasskeyCredentialMapper mapper;

    @Test
    void findByUserHandleResolvesDeterministicallyWhenSubjectHasMultipleCredentials() {
        byte[] userHandle = new byte[32];
        for (int index = 0; index < userHandle.length; index++) userHandle[index] = (byte) index;
        when(mapper.selectList(any())).thenReturn(Arrays.asList(entity(1L, userHandle), entity(2L, userHandle)));

        ApolloWebAuthnCredentialStore store = new ApolloWebAuthnCredentialStore(mapper,
                Clock.fixed(Instant.parse("2026-09-17T02:03:04Z"), ZoneId.systemDefault()));

        Optional<WebAuthnCredentialRecord> record = store.findByUserHandle(TenantId.of("tenant-a"),
                userHandle);

        assertThat(record).isPresent();
        assertThat(record.get().userId()).isEqualTo("42");
        assertThat(record.get().userHandle()).isEqualTo(userHandle);
    }

    @Test
    void insertPersistsRegistrationReadModelMetadata() {
        byte[] userHandle = new byte[32];
        byte[] credentialId = new byte[16];
        WebAuthnCredentialRecord record = new WebAuthnCredentialRecord("tenant-a", "42", credentialId,
                userHandle, new byte[32], 0L, true, true, true, "login.example.com", "ACTIVE",
                "00000000-0000-0000-0000-000000000000", "NONE", "none", "internal,hybrid");
        ApolloWebAuthnCredentialStore store = new ApolloWebAuthnCredentialStore(mapper,
                Clock.fixed(Instant.parse("2026-10-05T01:00:00Z"), ZoneId.systemDefault()));

        assertThatNoException().isThrownBy(() -> store.insert(record));

        ArgumentCaptor<PasskeyCredentialEntity> captor = ArgumentCaptor.forClass(PasskeyCredentialEntity.class);
        verify(mapper).insert(captor.capture());
        assertThat(captor.getValue().getAaguid())
                .isEqualTo("00000000-0000-0000-0000-000000000000");
        assertThat(captor.getValue().getAttestationType()).isEqualTo("NONE");
        assertThat(captor.getValue().getAttestationFormat()).isEqualTo("none");
        assertThat(captor.getValue().getTransports()).isEqualTo("internal,hybrid");
    }

    @Test
    void authenticationStateWriteMustAffectExactlyOneActiveCredential() {
        ApolloWebAuthnCredentialStore store = new ApolloWebAuthnCredentialStore(mapper,
                Clock.fixed(Instant.parse("2026-10-06T01:00:00Z"), ZoneId.systemDefault()));
        com.github.sparkzxl.iam.webauthn.WebAuthnAuthenticationState state =
                new com.github.sparkzxl.iam.webauthn.WebAuthnAuthenticationState("tenant-a", new byte[]{1}, 1, false);
        com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException failure = org.junit.jupiter.api.Assertions.assertThrows(
                com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException.class, () -> store.updateAuthenticationState(state));
        assertThat(failure.getErrorCode()).isEqualTo(
                com.github.sparkzxl.iam.webauthn.WebAuthnErrorCodes.CREDENTIAL_STATE_TRANSITION_INVALID);
        when(mapper.updateAuthenticationState(org.mockito.ArgumentMatchers.eq("tenant-a"),
                org.mockito.ArgumentMatchers.eq("AQ"), org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(false), any())).thenReturn(1);
        assertThatNoException().isThrownBy(() -> store.updateAuthenticationState(state));
    }

    /** 零计数设备必须允许以 0 计数继续更新，不能被严格递增规则误拒。 */
    @Test
    void zeroCountCredentialAuthenticationStateIsPersisted() {
        ApolloWebAuthnCredentialStore store = new ApolloWebAuthnCredentialStore(mapper,
                Clock.fixed(Instant.parse("2026-10-06T01:00:00Z"), ZoneId.systemDefault()));
        com.github.sparkzxl.iam.webauthn.WebAuthnAuthenticationState state =
                new com.github.sparkzxl.iam.webauthn.WebAuthnAuthenticationState("tenant-a",
                        new byte[]{1}, 0L, false);
        when(mapper.updateAuthenticationState(org.mockito.ArgumentMatchers.eq("tenant-a"),
                org.mockito.ArgumentMatchers.eq("AQ"), org.mockito.ArgumentMatchers.eq(0L),
                org.mockito.ArgumentMatchers.eq(false), any())).thenReturn(1);

        assertThatNoException().isThrownBy(() -> store.updateAuthenticationState(state));
    }

    private static PasskeyCredentialEntity entity(long id, byte[] userHandle) {
        byte[] credentialId = new byte[16];
        credentialId[15] = (byte) id;
        byte[] publicKey = new byte[32];
        return new PasskeyCredentialEntity()
                .setTenantId("tenant-a")
                .setUserId(42L)
                .setUserHandle(Base64.getUrlEncoder().withoutPadding().encodeToString(userHandle))
                .setCredentialId(Base64.getUrlEncoder().withoutPadding().encodeToString(credentialId))
                .setPublicKey(publicKey)
                .setSignCount(0L)
                .setBackupEligible(true)
                .setBackupState(true)
                .setUvInitialized(true)
                .setRpId("login.example.com")
                .setStatus("ACTIVE");
    }
}
