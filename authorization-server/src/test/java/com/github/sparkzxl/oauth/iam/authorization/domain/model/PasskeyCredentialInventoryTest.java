package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Passkey凭证Inventory测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class PasskeyCredentialInventoryTest {

    private static final LocalDateTime TIMESTAMP = LocalDateTime.ofInstant(Instant.parse("2026-09-12T04:05:06Z"),
            ZoneId.systemDefault());

    @Test
    void refusesToRevokeTheLastActivePasskeyWithoutAlternativeRecoveryMethod() {
        PasskeyCredential only = credential(7L, PasskeyCredential.STATUS_ACTIVE);

        PasskeyCredentialInventory inventory =
                new PasskeyCredentialInventory(Collections.singletonList(only));

        assertThat(inventory.activeCount()).isEqualTo(1);
        assertThat(inventory.canRevoke(only, false)).isFalse();
    }

    @Test
    void allowsRevokingTheLastActivePasskeyWhenAlternativeRecoveryMethodExists() {
        PasskeyCredential only = credential(7L, PasskeyCredential.STATUS_ACTIVE);

        PasskeyCredentialInventory inventory =
                new PasskeyCredentialInventory(Collections.singletonList(only));

        assertThat(inventory.canRevoke(only, true)).isTrue();
    }

    @Test
    void allowsRevokingWhenAnotherActivePasskeyRemains() {
        PasskeyCredential first = credential(7L, PasskeyCredential.STATUS_ACTIVE);
        PasskeyCredential second = credential(8L, PasskeyCredential.STATUS_ACTIVE);

        PasskeyCredentialInventory inventory = new PasskeyCredentialInventory(Arrays.asList(first, second));

        assertThat(inventory.canRevoke(first, false)).isTrue();
        assertThat(inventory.canRevoke(first, true)).isTrue();
        assertThat(inventory.canRevoke(credential(9L, PasskeyCredential.STATUS_REVOKED), true)).isFalse();
        assertThat(inventory.canRevoke(null, true)).isFalse();
    }

    @Test
    void revokedCredentialsDoNotCountTowardsTheActiveInventory() {
        PasskeyCredential active = credential(7L, PasskeyCredential.STATUS_ACTIVE);
        PasskeyCredential revoked = credential(8L, PasskeyCredential.STATUS_REVOKED);

        PasskeyCredentialInventory inventory = new PasskeyCredentialInventory(Arrays.asList(active, revoked));

        assertThat(inventory.activeCount()).isEqualTo(1);
        assertThat(inventory.canRevoke(active, false)).isFalse();
    }

    @Test
    void ownershipAndDeviceNameRulesLiveInTheAggregate() {
        PasskeyCredential credential = credential(7L, PasskeyCredential.STATUS_ACTIVE);

        assertThat(credential.isOwnedBy("tenant-a", 42L)).isTrue();
        assertThat(credential.isOwnedBy("tenant-b", 42L)).isFalse();
        assertThat(credential.isOwnedBy("tenant-a", 43L)).isFalse();
        assertThat(PasskeyCredential.normalizedDeviceName(" Laptop ")).isEqualTo("Laptop");
        assertThatIllegalArgumentException().isThrownBy(() -> PasskeyCredential.normalizedDeviceName("   "))
                .withMessage("deviceName is invalid");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> PasskeyCredential.normalizedDeviceName(repeat('x', 121)))
                .withMessage("deviceName is invalid");
    }

    private static String repeat(char character, int times) {
        StringBuilder builder = new StringBuilder(times);
        for (int index = 0; index < times; index++) {
            builder.append(character);
        }
        return builder.toString();
    }

    private static PasskeyCredential credential(long id, String status) {
        return new PasskeyCredential(id, "tenant-a", 42L, "Y3JlZGVudGlhbC1h", "Laptop", "login.example.com",
                status, TIMESTAMP, TIMESTAMP, true, true, false, null, null, null, null, null);
    }
}
