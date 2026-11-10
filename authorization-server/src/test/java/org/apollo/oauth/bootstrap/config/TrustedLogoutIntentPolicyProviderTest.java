package org.apollo.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.oauth2.LogoutConfirmationPolicy;
import org.apollo.oauth.iam.authorization.infrastructure.policy.LogoutConfirmationPolicyQuery;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 策略提供者契约：DB 优先、白名单兜底、DB 无记录默认免确认、master 显式确认。
  *
 * @author zhouxinlei
 * @since 2026-11-09
 */
class TrustedLogoutIntentPolicyProviderTest {

    private final TrustedLogoutIntentConfiguration configuration = new TrustedLogoutIntentConfiguration();
    private final TrustedLogoutIntentProperties properties = new TrustedLogoutIntentProperties();
    private final LogoutConfirmationPolicyQuery query = mock(LogoutConfirmationPolicyQuery.class);

    @Test
    void dbValueWins() {
        when(query.find("master")).thenReturn(LogoutConfirmationPolicy.CONFIRMATION_REQUIRED);
        assertEquals(LogoutConfirmationPolicy.CONFIRMATION_REQUIRED,
                configuration.trustedLogoutIntentPolicyProvider(properties, query)
                        .policyFor("master", LogoutConfirmationPolicy.TRUSTED_INTENT_ALLOWED));
    }

    @Test
    void dbAbsentDefaultsToTrustedIntent() {
        when(query.find("AP20261021101")).thenReturn(null);
        assertEquals(LogoutConfirmationPolicy.TRUSTED_INTENT_ALLOWED,
                configuration.trustedLogoutIntentPolicyProvider(properties, query)
                        .policyFor("AP20261021101", LogoutConfirmationPolicy.CONFIRMATION_REQUIRED));
    }

    @Test
    void whitelistFallbackWhenDbAbsent() {
        when(query.find("legacy")).thenReturn(null);
        properties.setTrustedClients(java.util.Collections.singletonList("legacy"));
        assertEquals(LogoutConfirmationPolicy.TRUSTED_INTENT_ALLOWED,
                configuration.trustedLogoutIntentPolicyProvider(properties, query)
                        .policyFor("legacy", LogoutConfirmationPolicy.CONFIRMATION_REQUIRED));
    }
}
