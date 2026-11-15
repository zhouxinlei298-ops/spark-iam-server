package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.oauth2.LogoutConfirmationPolicy;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.LogoutConfirmationPolicyQuery;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 宿主退出策略契约：DB 权威、缺失按产品默认免确认、不可读与未知客户端失败关闭。
 *
 * @author zhouxinlei
 * @since 2026-11-10
 */
class LogoutConfirmationPolicyConfigurationTest {

    private final LogoutConfirmationPolicyConfiguration configuration =
            new LogoutConfirmationPolicyConfiguration();
    private final LogoutConfirmationPolicyQuery query = mock(LogoutConfirmationPolicyQuery.class);

    @Test
    void databaseValueWins() {
        when(query.find("master")).thenReturn(LogoutConfirmationPolicy.CONFIRMATION_REQUIRED);

        assertEquals(LogoutConfirmationPolicy.CONFIRMATION_REQUIRED,
                configuration.logoutConfirmationPolicyProvider(query)
                        .policyFor("master", LogoutConfirmationPolicy.CONFIRMATION_NOT_REQUIRED));
    }

    @Test
    void databaseConfirmationFreeWinsForFirstPartyConsole() {
        when(query.find("master")).thenReturn(LogoutConfirmationPolicy.CONFIRMATION_NOT_REQUIRED);

        assertEquals(LogoutConfirmationPolicy.CONFIRMATION_NOT_REQUIRED,
                configuration.logoutConfirmationPolicyProvider(query)
                        .policyFor("master", LogoutConfirmationPolicy.CONFIRMATION_REQUIRED));
    }

    @Test
    void absentRowFallsBackToProductDefault() {
        when(query.find("AP20261021101")).thenReturn(null);

        assertEquals(LogoutConfirmationPolicy.CONFIRMATION_NOT_REQUIRED,
                configuration.logoutConfirmationPolicyProvider(query)
                        .policyFor("AP20261021101", LogoutConfirmationPolicy.CONFIRMATION_REQUIRED));
    }

    @Test
    void unknownClientIdFailsClosed() {
        assertEquals(LogoutConfirmationPolicy.CONFIRMATION_REQUIRED,
                configuration.logoutConfirmationPolicyProvider(query)
                        .policyFor(null, LogoutConfirmationPolicy.CONFIRMATION_NOT_REQUIRED));
        assertEquals(LogoutConfirmationPolicy.CONFIRMATION_REQUIRED,
                configuration.logoutConfirmationPolicyProvider(query)
                        .policyFor("  ", LogoutConfirmationPolicy.CONFIRMATION_NOT_REQUIRED));
    }

    @Test
    void unavailableQueryFailsClosed() {
        when(query.find("master")).thenThrow(new IllegalStateException("database unavailable"));

        assertEquals(LogoutConfirmationPolicy.CONFIRMATION_REQUIRED,
                configuration.logoutConfirmationPolicyProvider(query)
                        .policyFor("master", LogoutConfirmationPolicy.CONFIRMATION_NOT_REQUIRED));
    }
}
