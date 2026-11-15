package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Authenticated身份快照工厂测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class AuthenticatedIdentitySnapshotFactoryTest {

    @Test
    void mergesCustomAttributesFromCustomDataIntoIdentityAttributes() {
        Map<String, Object> customData = new LinkedHashMap<>();
        customData.put("department", "engineering");
        customData.put("employee_no", "EMP-001");
        customData.put("metadata", "{\"level\":5}");

        User user = activeUser().setCustomData(customData);

        Optional<AuthenticatedIdentitySnapshot> result = AuthenticatedIdentitySnapshotFactory.from(
                user, null, null);

        assertTrue(result.isPresent());
        Map<String, String> attributes = result.get().getAttributes();
        assertEquals("engineering", attributes.get("department"));
        assertEquals("EMP-001", attributes.get("employee_no"));
        assertEquals("{\"level\":5}", attributes.get("metadata"));
    }

    @Test
    void reservedKeysKeepPrecedenceOverCustomDataDuplicates() {
        Map<String, Object> customData = new LinkedHashMap<>();
        customData.put("user_code", "SHOULD-BE-IGNORED");
        customData.put("department", "sales");

        User user = activeUser().setUserCode("U-42").setCustomData(customData);

        Map<String, String> attributes = AuthenticatedIdentitySnapshotFactory.from(user, null, null)
                .orElseThrow(AssertionError::new).getAttributes();

        assertEquals("U-42", attributes.get("user_code"));
        assertEquals("sales", attributes.get("department"));
    }

    @Test
    void returnsSnapshotWhenCustomDataIsNull() {
        User user = activeUser().setCustomData(null);

        Optional<AuthenticatedIdentitySnapshot> result = AuthenticatedIdentitySnapshotFactory.from(
                user, null, null);

        assertTrue(result.isPresent());
        assertFalse(result.get().getAttributes().containsKey("department"));
    }

    @Test
    void usesProtectedProjectionsInsteadOfUserCiphertextColumns() {
        User user = activeUser()
                .setEmail("adp:v1:email-ciphertext")
                .setPhoneNumber("adp:v1:phone-ciphertext");

        AuthenticatedIdentitySnapshot result = AuthenticatedIdentitySnapshotFactory.from(
                user, "a****@example.com", "138****8000").orElseThrow(AssertionError::new);

        assertEquals("a****@example.com", result.getEmail());
        assertEquals("138****8000", result.getPhoneNumber());
    }

    @Test
    void independentGenerationCannotComeFromCustomDataOrProfileVersion() {
        Map<String, Object> custom = new LinkedHashMap<>();
        custom.put("credential_generation", "999");
        User user = activeUser().setVersion(3).setCredentialGeneration(51L).setCustomData(custom);
        AuthenticatedIdentitySnapshot snapshot = AuthenticatedIdentitySnapshotFactory.from(user, null, null).get();
        assertEquals(Long.valueOf(51L), snapshot.getCredentialGeneration());
        user.setCredentialGeneration(52L);
        assertEquals(Long.valueOf(51L), snapshot.getCredentialGeneration());
        user.setCredentialGeneration(null);
        assertEquals(null, AuthenticatedIdentitySnapshotFactory.from(user, null, null).get().getCredentialGeneration());
    }

    private static User activeUser() {
        return new User()
                .setId(1L)
                .setUsername("alice")
                .setName("Alice")
                .setTenantId("tenant-a")
                .setStatus(Boolean.TRUE);
    }
}
