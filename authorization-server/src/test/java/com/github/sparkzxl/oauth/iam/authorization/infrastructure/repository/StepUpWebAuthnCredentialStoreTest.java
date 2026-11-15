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
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 步进专用 WebAuthn 凭据存储测试：读写必须走 {@code ForStepUp} 方法（显式归属租户），不触碰共享方法。
 *
 * @author zhouxinlei
 * @since 2026-11-01
 */
@ExtendWith(MockitoExtension.class)
class StepUpWebAuthnCredentialStoreTest {

    @Mock
    private PasskeyCredentialMapper mapper;

    private StepUpWebAuthnCredentialStore store() {
        return new StepUpWebAuthnCredentialStore(mapper,
                Clock.fixed(Instant.parse("2026-11-01T01:00:00Z"), ZoneId.systemDefault()));
    }

    @Test
    void credentialIdLookupUsesStepUpQueryAndKeepsOnlyActiveRecords() {
        byte[] userHandle = new byte[32];
        PasskeyCredentialEntity active = entity(1L, userHandle);
        PasskeyCredentialEntity revoked = entity(2L, userHandle).setStatus("REVOKED");
        when(mapper.selectByCredentialIdForStepUp(active.getCredentialId())).thenReturn(active);
        when(mapper.selectByCredentialIdForStepUp(revoked.getCredentialId())).thenReturn(revoked);

        assertThat(store().findByCredentialId(Base64.getUrlDecoder().decode(active.getCredentialId())))
                .hasValueSatisfying(record -> assertThat(record.tenantId()).isEqualTo("tenant-a"));
        assertThat(store().findByCredentialId(Base64.getUrlDecoder().decode(revoked.getCredentialId()))).isEmpty();
    }

    @Test
    void activeCredentialsAreQueriedWithTheExplicitHomeTenant() {
        when(mapper.selectActiveByUserForStepUp("tenant-a", 42L))
                .thenReturn(Arrays.asList(entity(1L, new byte[32]), entity(2L, new byte[32])));

        assertThat(store().findActiveByUser(TenantId.of("tenant-a"), "42")).hasSize(2);
    }

    @Test
    void authenticationStateWriteRejectsAConditionalMiss() {
        com.github.sparkzxl.iam.webauthn.WebAuthnAuthenticationState state =
                new com.github.sparkzxl.iam.webauthn.WebAuthnAuthenticationState("tenant-a", new byte[]{1}, 1, false);
        when(mapper.updateAuthenticationStateForStepUp(org.mockito.ArgumentMatchers.eq("tenant-a"),
                org.mockito.ArgumentMatchers.eq("AQ"), org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(false), any())).thenReturn(0);
        assertThatThrownBy(() -> store().updateAuthenticationState(state))
                .isInstanceOf(com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException.class);
    }

    @Test
    void authenticationStateWriteUsesStepUpUpdateWithTheExplicitTenant() {
        com.github.sparkzxl.iam.webauthn.WebAuthnAuthenticationState state =
                new com.github.sparkzxl.iam.webauthn.WebAuthnAuthenticationState("tenant-a", new byte[]{1}, 1, false);
        when(mapper.updateAuthenticationStateForStepUp(org.mockito.ArgumentMatchers.eq("tenant-a"),
                org.mockito.ArgumentMatchers.eq("AQ"), org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(false), any())).thenReturn(1);
        assertThatCode(() -> store().updateAuthenticationState(state)).doesNotThrowAnyException();

        ArgumentCaptor<String> tenant = ArgumentCaptor.forClass(String.class);
        verify(mapper).updateAuthenticationStateForStepUp(tenant.capture(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq(false), any());
        assertThat(tenant.getValue()).isEqualTo("tenant-a");
    }

    @Test
    void userHandleLookupUsesTheExplicitHomeTenant() {
        byte[] userHandle = new byte[32];
        PasskeyCredentialEntity active = entity(1L, userHandle);
        when(mapper.selectFirstActiveByUserHandleForStepUp("tenant-a", active.getUserHandle())).thenReturn(active);

        assertThat(store().findByUserHandle(TenantId.of("tenant-a"), userHandle))
                .hasValueSatisfying(record -> assertThat(record.userId()).isEqualTo("42"));
        assertThat(store().findByUserHandle(TenantId.of("tenant-a"), null)).isEmpty();
    }

    @Test
    void registrationInsertKeepsTheSharedPath() {
        byte[] userHandle = new byte[32];
        byte[] credentialId = new byte[16];
        WebAuthnCredentialRecord record = new WebAuthnCredentialRecord("tenant-a", "42", credentialId,
                userHandle, new byte[32], 0L, true, true, true, "login.example.com", "ACTIVE",
                "00000000-0000-0000-0000-000000000000", "NONE", "none", "internal,hybrid");

        assertThatCode(() -> store().insert(record)).doesNotThrowAnyException();

        ArgumentCaptor<PasskeyCredentialEntity> captor = ArgumentCaptor.forClass(PasskeyCredentialEntity.class);
        verify(mapper).insert(captor.capture());
        assertThat(captor.getValue().getTenantId()).isEqualTo("tenant-a");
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
