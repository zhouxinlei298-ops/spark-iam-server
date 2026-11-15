package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.observability.IamMetricsRecorder;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialLifecycleCommand;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialLifecycleService;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord;
import com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.PasskeyCredentialEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.PasskeyCredentialMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * ApolloWeb认证凭证LifecycleStore测试。
 *
 * @author zhouxinlei
 * @since 2026-10-05
 */
@ExtendWith(MockitoExtension.class)
class ApolloWebAuthnCredentialLifecycleStoreTest {
    private static final Instant NOW = Instant.parse("2026-10-04T02:00:00Z");
    private static final LocalDateTime NOW_LOCAL =
            LocalDateTime.ofInstant(NOW, ZoneId.systemDefault());
    private static final byte[] CREDENTIAL_ID = "credential-a".getBytes(StandardCharsets.US_ASCII);

    @Mock
    private PasskeyCredentialMapper mapper;

    /**
     * 归属查询必须返回任意状态凭据，并还原协议无关快照。
     */
    @Test
    void findOwnedReturnsAnyStatusCredentialForExactOwner() {
        when(mapper.selectOwnedByCredentialId("tenant-a", 42L, encoded())).thenReturn(entity("DISABLED"));
        ApolloWebAuthnCredentialLifecycleStore store = store();

        Optional<WebAuthnCredentialRecord> record = store.findOwned(TenantId.of("tenant-a"), "42",
                CREDENTIAL_ID);

        assertThat(record).isPresent();
        assertThat(record.get().status()).isEqualTo("DISABLED");
        assertThat(record.get().credentialId()).isEqualTo(CREDENTIAL_ID);
    }

    /**
     * 状态迁移必须在数据库命中后返回目标状态快照。
     */
    @Test
    void transitionStatusReturnsTargetSnapshotAfterConditionalUpdate() {
        when(mapper.transitionStatus("tenant-a", 42L, encoded(), "login.example.com", "ACTIVE",
                "DISABLED", NOW_LOCAL)).thenReturn(1);
        when(mapper.selectOwnedByCredentialId("tenant-a", 42L, encoded()))
                .thenReturn(entity("ACTIVE"), entity("DISABLED"));
        ApolloWebAuthnCredentialLifecycleStore store = store();
        WebAuthnCredentialLifecycleService service = new WebAuthnCredentialLifecycleService(store,
                IamObservabilityEventListener.NO_OP, IamMetricsRecorder.NO_OP);

        WebAuthnCredentialRecord updated = service.disable(disable());

        assertThat(updated.status()).isEqualTo("DISABLED");
    }

    /**
     * 条件更新命中 0 行时必须 fail-closed，不能伪造成功快照。
     */
    @Test
    void transitionStatusFailsClosedWhenScopedPredicateMatchesNothing() {
        when(mapper.selectOwnedByCredentialId("tenant-a", 42L, encoded())).thenReturn(entity("ACTIVE"));
        when(mapper.transitionStatus("tenant-a", 42L, encoded(), "login.example.com", "ACTIVE",
                "DISABLED", NOW_LOCAL)).thenReturn(0);
        ApolloWebAuthnCredentialLifecycleStore store = store();

        WebAuthnCredentialLifecycleService service = new WebAuthnCredentialLifecycleService(store,
                IamObservabilityEventListener.NO_OP, IamMetricsRecorder.NO_OP);
        assertThatThrownBy(() -> service.disable(disable()))
                .isInstanceOf(WebAuthnProtocolException.class);
    }

    private ApolloWebAuthnCredentialLifecycleStore store() {
        return new ApolloWebAuthnCredentialLifecycleStore(mapper,
                Clock.fixed(NOW, ZoneId.systemDefault()));
    }

    private WebAuthnCredentialLifecycleCommand disable() {
        return WebAuthnCredentialLifecycleCommand.disable(TenantId.of("tenant-a"), "42", CREDENTIAL_ID,
                "client-a", "login.example.com", "apollo-lifecycle-v1");
    }

    private static String encoded() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(CREDENTIAL_ID);
    }

    private static PasskeyCredentialEntity entity(String status) {
        byte[] userHandle = new byte[32];
        for (int index = 0; index < userHandle.length; index++) userHandle[index] = (byte) index;
        byte[] publicKey = new byte[32];
        return new PasskeyCredentialEntity()
                .setTenantId("tenant-a")
                .setUserId(42L)
                .setUserHandle(Base64.getUrlEncoder().withoutPadding().encodeToString(userHandle))
                .setCredentialId(encoded())
                .setPublicKey(publicKey)
                .setSignCount(0L)
                .setBackupEligible(true)
                .setBackupState(true)
                .setUvInitialized(true)
                .setRpId("login.example.com")
                .setStatus(status);
    }
}
