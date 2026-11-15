package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.Collections;

import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * <p>
 * Registered 客户端快照 Builder 契约测试
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-10-12
 */
class RegisteredClientSnapshotTest {

    @Test
    void requiresOwnershipIdentities() {
        assertThrows(NullPointerException.class, () -> RegisteredClientSnapshot.builder()
                .tenantId(TenantId.of("tenant-a"))
                .build());
        assertThrows(NullPointerException.class, () -> RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("console"))
                .build());
    }

    @Test
    void initializesCollectionsAsImmutableEmptyValues() {
        RegisteredClientSnapshot snapshot = RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("console"))
                .tenantId(TenantId.of("tenant-a"))
                .build();

        assertEquals(Collections.emptySet(), snapshot.getRedirectUris());
        assertEquals(Collections.emptyMap(), snapshot.getJwks());
        assertEquals(Collections.emptyMap(), snapshot.getAcrLoaMap());
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.getRedirectUris().add("https://client.example.com/callback"));
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.getJwks().put("keys", Collections.emptyList()));
    }

    @Test
    void normalizesOptionalProtocolPolicyValues() {
        RegisteredClientSnapshot snapshot = RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("console"))
                .tenantId(TenantId.of("tenant-a"))
                .jwksUri(" https://keys.example.com/jwks.json ")
                .minimumAcrValue(" urn:example:acr:mfa ")
                .acrLoaMap(Collections.singletonMap("urn:example:acr:mfa", 40))
                .build();

        assertEquals("https://keys.example.com/jwks.json", snapshot.getJwksUri());
        assertEquals("urn:example:acr:mfa", snapshot.getMinimumAcrValue());
        assertEquals(Collections.singletonMap("urn:example:acr:mfa", 40), snapshot.getAcrLoaMap());
        assertNull(RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of("console"))
                .tenantId(TenantId.of("tenant-a"))
                .minimumAcrValue(" ")
                .build()
                .getMinimumAcrValue());
    }
}
