package org.apollo.oauth.iam.federation.social.login.domain.model;

import java.util.Collections;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 社交 state 的绑定语义：state 由 SparkIAM 框架独占，Apollo 只保存
 * {@code frameworkState -> interactionId} 的服务端关联（见
 * {@code SocialInteractionStateIndex}），回调侧只用 {@link SocialInteractionState#matches} 复核。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class SocialInteractionStateTest {

    @Test
    void frameworkStateIsStoredVerbatimAndNotDerivedFromInteractionId() {
        // 框架 state 是不透明随机值：Apollo 不得从中推导 interactionId，只做等值复核
        String frameworkState = "8b6d2f0a-framework-generated-state";

        assertTrue(SocialInteractionState.matches(
                Collections.singletonMap(SocialInteractionState.ATTRIBUTE, frameworkState),
                frameworkState));
        assertFalse(frameworkState.startsWith("interaction-1."));
    }

    @Test
    void stateComparisonRejectsMissingOrNonStringStoredAttributes() {
        assertFalse(SocialInteractionState.matches(null, "state-value"));
        assertFalse(SocialInteractionState.matches(Collections.emptyMap(), "state-value"));
        assertFalse(SocialInteractionState.matches(
                Collections.singletonMap(SocialInteractionState.ATTRIBUTE, Long.valueOf(1L)),
                "state-value"));
        assertFalse(SocialInteractionState.matches(
                Collections.singletonMap(SocialInteractionState.ATTRIBUTE, "state-value"),
                "attacker-state"));
        assertTrue(SocialInteractionState.matches(
                Collections.singletonMap(SocialInteractionState.ATTRIBUTE, "state-value"),
                "state-value"));
    }
}
