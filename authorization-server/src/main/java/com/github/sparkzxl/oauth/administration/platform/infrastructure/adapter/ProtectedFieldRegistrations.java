package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldRegistryPort;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedEntityDescriptor;

/**
 * 聚合业务提供方声明，歧义或空注册必须在启动时失败。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
final class ProtectedFieldRegistrations {
    private ProtectedFieldRegistrations() { }

    static Map<String, ProtectedEntityDescriptor> collect(List<ProtectedFieldRegistryPort> providers) {
        Map<String, ProtectedEntityDescriptor> registrations = new LinkedHashMap<>();
        for (ProtectedFieldRegistryPort provider : providers) {
            for (ProtectedEntityDescriptor descriptor : provider.descriptors()) {
                if (registrations.putIfAbsent(descriptor.getEntityName(), descriptor) != null) {
                    throw new IllegalStateException("duplicate protected entity registration: " + descriptor.getEntityName());
                }
            }
        }
        if (registrations.isEmpty()) {
            throw new IllegalStateException("protected entity registrations are required");
        }
        return Collections.unmodifiableMap(registrations);
    }
}
