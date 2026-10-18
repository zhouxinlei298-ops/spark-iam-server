package org.apollo.oauth.iam.telemetry.infrastructure.security;

import java.util.Base64;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 安全审计ReferenceHasher测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
class SecurityAuditReferenceHasherTest {

    @Test
    void producesStableOpaqueReferenceWithoutReturningSubject() {
        SecurityAuditReferenceHasher hasher = new SecurityAuditReferenceHasher(org.apollo.oauth.keyringtest.KeyringTestSupport.audit(
                Base64.getEncoder().encodeToString(new byte[32])));

        String first = hasher.reference("subject-under-test");
        String second = hasher.reference("subject-under-test");

        assertEquals(first, second);
        assertFalse(first.contains("subject-under-test"));
        assertFalse(first.isEmpty());
    }

    @Test
    void rejectsBlankOrShortSecretAndNoOpNeverReturnsRawInput() {
        assertThrows(org.apollo.security.keyring.api.SecurityKeyException.class,
                () -> new SecurityAuditReferenceHasher(org.apollo.oauth.keyringtest.KeyringTestSupport.audit("")));
        assertThrows(org.apollo.security.keyring.api.SecurityKeyException.class,
                () -> new SecurityAuditReferenceHasher(org.apollo.oauth.keyringtest.KeyringTestSupport.audit(
                        Base64.getEncoder().encodeToString(new byte[31]))));

        assertNull(SecurityAuditReferenceHasher.NO_OP.reference("subject-under-test"));
    }
}
