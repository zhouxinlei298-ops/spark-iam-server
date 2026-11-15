package com.github.sparkzxl.oauth.administration.shared.domain.model;

import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionType;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 交互类型 → 页面落点分类的穷尽性测试。
 *
 * <p>框架新增交互类型时必须显式决定「前端承接」还是「框架自持」：漏配会被解析器判定为配置漂移，
 * 用户落到受控异常页，而不是静默拿到框架原样响应。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-11
 */
class InteractionPageTest {

    @Test
    void everyFrameworkInteractionTypeIsEitherMappedOrFrameworkOwned() {
        for (AuthorizationInteractionType type : AuthorizationInteractionType.values()) {
            boolean mapped = InteractionPage.fromAuthorizationInteractionType(type).isPresent();
            boolean frameworkOwned = InteractionPage.isFrameworkOwned(type);
            assertTrue(mapped ^ frameworkOwned,
                    "interaction type is neither mapped to a page nor declared framework-owned: " + type);
        }
    }

    @Test
    void frontendServedTypesMapToTheirDeclaredPage() {
        assertEquals(Optional.of(InteractionPage.LOGIN),
                InteractionPage.fromAuthorizationInteractionType(AuthorizationInteractionType.LOGIN_REQUIRED));
        assertEquals(Optional.of(InteractionPage.CONSENT),
                InteractionPage.fromAuthorizationInteractionType(AuthorizationInteractionType.CONSENT_REQUIRED));
        assertEquals(Optional.of(InteractionPage.VERIFICATION),
                InteractionPage.fromAuthorizationInteractionType(AuthorizationInteractionType.VERIFICATION_REQUIRED));
        assertEquals(Optional.of(InteractionPage.LOGOUT_CONFIRM),
                InteractionPage.fromAuthorizationInteractionType(
                        AuthorizationInteractionType.LOGOUT_CONFIRMATION_REQUIRED));
    }

    @Test
    void frameworkOwnedTypesCarryNoFrontendPage() {
        assertTrue(InteractionPage.isFrameworkOwned(AuthorizationInteractionType.ACCOUNT_SELECTION_REQUIRED));
        assertTrue(InteractionPage.isFrameworkOwned(AuthorizationInteractionType.AUTO_APPROVE));
        assertFalse(InteractionPage.fromAuthorizationInteractionType(
                AuthorizationInteractionType.ACCOUNT_SELECTION_REQUIRED).isPresent());
        assertFalse(InteractionPage.fromAuthorizationInteractionType(
                AuthorizationInteractionType.AUTO_APPROVE).isPresent());
        assertFalse(InteractionPage.isFrameworkOwned(null));
    }
}
