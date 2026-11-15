package com.github.sparkzxl.oauth.administration.principal.application.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 社交主体Hmac服务测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class SocialSubjectHmacServiceTest {

    @Test
    void digestIsDeterministicAndVersioned() {
        SocialSubjectHmacService service =
                new SocialSubjectHmacService(
                        com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.socialHasher(true));
        String first = service.digest("provider-user-1");
        String second = service.digest("provider-user-1");

        assertEquals(first, second);
        assertEquals(1, service.currentKeyVersion());
        assertTrue(first.matches("k1\\.test-purpose\\.1\\.[A-Za-z0-9_-]{43}"));
    }

    @Test
    void differentSubjectsProduceDifferentDigests() {
        SocialSubjectHmacService service =
                new SocialSubjectHmacService(
                        com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.socialHasher(true));
        assertNotEquals(service.digest("provider-user-1"), service.digest("provider-user-2"));
    }

    @Test
    void rejectsEmptySubject() {
        SocialSubjectHmacService service =
                new SocialSubjectHmacService(
                        com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.socialHasher(true));
        assertThrows(IllegalArgumentException.class, () -> service.digest(""));
    }

    @Test
    void failsClosedWithoutConfiguredSecret() {
        SocialSubjectHmacService service =
                new SocialSubjectHmacService(
                        com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.socialHasher(false));
        assertThrows(IllegalStateException.class, () -> service.digest("provider-user-1"));
    }

    @Test
    void rejectsMetadataThatCannotFitExistingSubjectColumn() {
        com.github.sparkzxl.security.keyring.api.SocialSubjectHasher hasher =
                org.mockito.Mockito.mock(com.github.sparkzxl.security.keyring.api.SocialSubjectHasher.class);
        org.mockito.Mockito.when(hasher.hash("test-subject"))
                .thenReturn(String.join("", java.util.Collections.nCopies(65, "x")));
        assertThrows(
                IllegalStateException.class,
                () -> new SocialSubjectHmacService(hasher).digest("test-subject"));
    }
}
