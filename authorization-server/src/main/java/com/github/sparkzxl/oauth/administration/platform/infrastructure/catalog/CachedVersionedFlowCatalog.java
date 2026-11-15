package com.github.sparkzxl.oauth.administration.platform.infrastructure.catalog;

import com.github.sparkzxl.iam.flow.FlowDefinition;
import com.github.sparkzxl.iam.flow.FlowSource;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.binding.FlowResolutionResult;
import com.github.sparkzxl.iam.flow.binding.VersionedFlowLoader;
import com.github.sparkzxl.iam.flow.source.FlowDefinitionLoader;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * CachedVersioned流程Catalog。
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
@Component
@Primary
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class CachedVersionedFlowCatalog implements VersionedFlowLoader, FlowDefinitionLoader {

    private final DatabaseVersionedFlowCatalog delegate;
    private final FlowResolutionCache cache;

    // ==================== 版本化流程加载器 ====================

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowResolutionResult loadPlatformDefault(FlowType flowType) {
        String pointerKey = FlowResolutionCache.pointerKeyPlatformDefault(flowType.value());
        // 优先尝试发布指针缓存
        FlowResolutionResult cached = cache.getCachedPointer(pointerKey);
        if (cached != null) {
            return cached;
        }
        if (cache.hasNegativePointer(pointerKey)) {
            return FlowResolutionResult.notFound(FlowSource.PLATFORM_DEFAULT, flowType);
        }
        // 数据库
        FlowResolutionResult result = delegate.loadPlatformDefault(flowType);
        if (result.isResolved()) {
            cache.putCachedPointer(pointerKey, (FlowResolutionResult.Resolved) result);
        } else if (result instanceof FlowResolutionResult.NotFound) {
            cache.putNegativePointer(pointerKey, (FlowResolutionResult.NotFound) result);
        }
        // 不可用/已禁用/无效：不缓存
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowResolutionResult loadPlatformDefaultByKey(String flowKey) {
        String pointerKey = FlowResolutionCache.pointerKeyPlatformDefaultByKey(flowKey);
        FlowResolutionResult cached = cache.getCachedPointer(pointerKey);
        if (cached != null) {
            return cached;
        }
        if (cache.hasNegativePointer(pointerKey)) {
            return FlowResolutionResult.notFound(FlowSource.PLATFORM_DEFAULT, null);
        }
        FlowResolutionResult result = delegate.loadPlatformDefaultByKey(flowKey);
        if (result.isResolved()) {
            cache.putCachedPointer(pointerKey, (FlowResolutionResult.Resolved) result);
        } else if (result instanceof FlowResolutionResult.NotFound) {
            cache.putNegativePointer(pointerKey, (FlowResolutionResult.NotFound) result);
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowResolutionResult loadTenantCustom(String tenantId, String flowKey) {
        String pointerKey = FlowResolutionCache.pointerKeyTenantCustom(tenantId, flowKey);
        FlowResolutionResult cached = cache.getCachedPointer(pointerKey);
        if (cached != null) {
            return cached;
        }
        if (cache.hasNegativePointer(pointerKey)) {
            return FlowResolutionResult.notFound(FlowSource.TENANT_CUSTOM, null);
        }
        FlowResolutionResult result = delegate.loadTenantCustom(tenantId, flowKey);
        if (result.isResolved()) {
            cache.putCachedPointer(pointerKey, (FlowResolutionResult.Resolved) result);
        } else if (result instanceof FlowResolutionResult.NotFound) {
            cache.putNegativePointer(pointerKey, (FlowResolutionResult.NotFound) result);
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowResolutionResult loadByVersion(FlowSource source, String flowKey, int version) {
        // 不可变版本：尝试长 TTL 版本缓存
        FlowResolutionResult cached = cache.getCachedVersion(source, flowKey, version);
        if (cached != null) {
            return cached;
        }
        FlowResolutionResult result = delegate.loadByVersion(source, flowKey, version);
        if (result.isResolved()) {
            cache.putCachedVersion((FlowResolutionResult.Resolved) result);
        }
        // 版本加载的 NotFound 很少见，不应缓存（版本可能很快发布，例如发布事务期间）
        return result;
    }

    // ==================== FlowDefinitionLoader（引擎兼容） ====================

    /**
     * {@inheritDoc}
     */
    @Override
    public List<FlowDefinition> loadFlows(FlowType flowType) {
        FlowResolutionResult result = loadPlatformDefault(flowType);
        if (result.isResolved()) {
            return Collections.singletonList(
                    ((FlowResolutionResult.Resolved) result).definition());
        }
        return Collections.emptyList();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowDefinition loadFlowByKey(String flowKey) {
        FlowResolutionResult result = loadPlatformDefaultByKey(flowKey);
        if (result.isResolved()) {
            return ((FlowResolutionResult.Resolved) result).definition();
        }
        return null;
    }
}
