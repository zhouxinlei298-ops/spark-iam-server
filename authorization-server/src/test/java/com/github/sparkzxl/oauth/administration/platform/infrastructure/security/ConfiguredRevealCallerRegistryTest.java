package com.github.sparkzxl.oauth.administration.platform.infrastructure.security;

import java.util.Collections;
import java.util.LinkedHashSet;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 配置驱动的揭示调用方登记表测试。
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
class ConfiguredRevealCallerRegistryTest {

    @Test
    void registersConfiguredCallerAndAlwaysAdmitsInProcessCaller() {
        ConfiguredRevealCallerRegistry registry = new ConfiguredRevealCallerRegistry(
                new LinkedHashSet<>(Collections.singletonList("apollo-iam-server-dubbo")));

        assertTrue(registry.isRegistered("apollo-iam-server-dubbo"));
        assertTrue(registry.isRegistered(RevealCallerProvider.IN_PROCESS_CALLER));
    }

    @Test
    void rejectsCallersOutsideTheRegistryIncludingFormerFacade() {
        ConfiguredRevealCallerRegistry registry = new ConfiguredRevealCallerRegistry(
                new LinkedHashSet<>(Collections.singletonList("apollo-iam-server-dubbo")));

        assertFalse(registry.isRegistered("apollo-auth-server"));
        assertFalse(registry.isRegistered("quota"));
        assertFalse(registry.isRegistered(null));
        assertFalse(registry.isRegistered("  "));
    }

    @Test
    void trimsAndIgnoresBlankConfiguredEntries() {
        LinkedHashSet<String> configured = new LinkedHashSet<>();
        configured.add(" apollo-iam-server-dubbo ");
        configured.add("");
        configured.add(null);
        ConfiguredRevealCallerRegistry registry = new ConfiguredRevealCallerRegistry(configured);

        assertTrue(registry.isRegistered("apollo-iam-server-dubbo"));
        assertFalse(registry.isRegistered(""));
    }
}
