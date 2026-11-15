package com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties;

import java.time.Duration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 交互内 TOTP 绑定配置默认值与就绪判定测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class TotpEnrollmentPropertiesTest {

    @Test
    void defaultsAllowInteractionBoundEnrollmentWithBoundedLifetime() {
        TotpEnrollmentProperties properties = new TotpEnrollmentProperties();

        assertTrue(properties.isEnabled());
        assertTrue(properties.isReady());
        assertTrue(properties.getTtl().getSeconds() > 0);
        assertTrue(properties.getMaxAttempts() > 0);
    }

    @Test
    void disabledEnrollmentIsNotReady() {
        TotpEnrollmentProperties properties = new TotpEnrollmentProperties();
        properties.setEnabled(false);

        assertFalse(properties.isReady());
    }

    @Test
    void zeroLifetimeOrZeroAttemptsIsNotReady() {
        TotpEnrollmentProperties zeroTtl = new TotpEnrollmentProperties();
        zeroTtl.setTtl(Duration.ZERO);
        assertFalse(zeroTtl.isReady());

        TotpEnrollmentProperties zeroAttempts = new TotpEnrollmentProperties();
        zeroAttempts.setMaxAttempts(0);
        assertFalse(zeroAttempts.isReady());
    }
}
