package org.apollo.oauth.protection.read.infrastructure.adapter;

import java.util.Set;
import java.util.stream.Collectors;
import org.apollo.oauth.protection.read.application.ProtectedProjectionLifecycle;
import org.apollo.protection.sdk.projection.ProtectedFieldValueStore;
import org.springframework.stereotype.Component;

/**
 * 保护投影生命周期端口适配器。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectedProjectionLifecycleAdapter implements ProtectedProjectionLifecycle {

    private final ProtectedFieldValueStore projectionStore;

    public ProtectedProjectionLifecycleAdapter(ProtectedFieldValueStore projectionStore) {
        this.projectionStore = projectionStore;
    }

    @Override
    public Set<String> findFieldCodes(String tenantId, String ownerType, Long ownerId) {
        return projectionStore.find(tenantId, ownerType, ownerId).stream()
                .map(org.apollo.protection.sdk.projection.ProtectedFieldProjection::getFieldCode)
                .collect(Collectors.toSet());
    }

    @Override
    public void delete(String tenantId, String ownerType, Long ownerId, Set<String> fieldCodes) {
        projectionStore.delete(tenantId, ownerType, ownerId, fieldCodes);
    }
}
