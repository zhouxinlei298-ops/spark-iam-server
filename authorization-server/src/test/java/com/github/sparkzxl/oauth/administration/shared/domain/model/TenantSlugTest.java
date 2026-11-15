package com.github.sparkzxl.oauth.administration.shared.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 公开租户标识规则测试。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-11
 */
class TenantSlugTest {

    @Test
    void acceptsUrlSafeTenantIdentifiers() {
        assertTrue(TenantSlug.isValid("master"));
        assertTrue(TenantSlug.isValid("210500"));
        assertTrue(TenantSlug.isValid("tenant_a-1"));
    }

    @Test
    void rejectsValuesThatWouldBreakInteractionPageUrls() {
        assertFalse(TenantSlug.isValid(null));
        assertFalse(TenantSlug.isValid(""));
        assertFalse(TenantSlug.isValid(" tenant"));
        assertFalse(TenantSlug.isValid("-tenant"));
        assertFalse(TenantSlug.isValid("tenant a"));
        assertFalse(TenantSlug.isValid("tenant/../x"));
        assertFalse(TenantSlug.isValid("租户"));
        assertFalse(TenantSlug.isValid(repeat('a', 65)));
    }

    private static String repeat(char value, int count) {
        char[] chars = new char[count];
        java.util.Arrays.fill(chars, value);
        return new String(chars);
    }
}
