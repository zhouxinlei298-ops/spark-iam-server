package com.github.sparkzxl.oauth.bff.domain.policy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BFFPromptPolicy测试。
 *
 * @author zhouxinlei
 * @since 2026-10-11
 */
class BffPromptPolicyTest {

    @Test
    void acceptsOnlyTheReviewedSingleValuesIncludingBlankPrompt() {
        assertTrue(BffPromptPolicy.supports(null));
        assertTrue(BffPromptPolicy.supports(""));
        assertTrue(BffPromptPolicy.supports("  "));
        assertTrue(BffPromptPolicy.supports("login"));
        assertTrue(BffPromptPolicy.supports("consent"));
        assertTrue(BffPromptPolicy.supports(" login "));
    }

    @Test
    void failsClosedForEveryValueOutsideTheWhitelistIncludingMultiValueLists() {
        assertFalse(BffPromptPolicy.supports("none"));
        assertFalse(BffPromptPolicy.supports("select_account"));
        assertFalse(BffPromptPolicy.supports("none login"));
        assertFalse(BffPromptPolicy.supports("consent select_account"));
        assertFalse(BffPromptPolicy.supports("logins"));
        assertFalse(BffPromptPolicy.supports("login consent"));
        assertFalse(BffPromptPolicy.supports("login consent none"));
        // OIDC 允许空格分隔多值列表，但管理端入口只核定单值，多值一律 fail-closed
        assertFalse(BffPromptPolicy.supports(" login  consent "));
    }

    @Test
    void trimsThePromptValueWithoutRewritingIt() {
        assertNull(BffPromptPolicy.normalize(null));
        assertNull(BffPromptPolicy.normalize("   "));
        assertEquals("login", BffPromptPolicy.normalize(" login "));
        assertEquals("consent", BffPromptPolicy.normalize("\tconsent"));
    }
}
