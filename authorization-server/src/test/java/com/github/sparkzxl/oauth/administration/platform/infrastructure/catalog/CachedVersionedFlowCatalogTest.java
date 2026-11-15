package com.github.sparkzxl.oauth.administration.platform.infrastructure.catalog;

import com.github.sparkzxl.iam.flow.ExecutionRequirement;
import com.github.sparkzxl.iam.flow.FlowDefinition;
import com.github.sparkzxl.iam.flow.FlowExecution;
import com.github.sparkzxl.iam.flow.FlowSource;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.binding.FlowResolutionResult;
import com.github.sparkzxl.iam.flow.graph.FlowEdge;
import com.github.sparkzxl.iam.flow.graph.FlowOutcome;
import java.util.Collections;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 缓存目录的失败关闭语义：只缓存已解析定义与权威 NotFound，不可用/禁用/无效不得被缓存。
 */
class CachedVersionedFlowCatalogTest {

    private static final FlowType FLOW_TYPE = FlowType.BROWSER;
    private static final String FLOW_KEY = FLOW_TYPE.value();
    private static final FlowSource SOURCE = FlowSource.PLATFORM_DEFAULT;
    private static final String POINTER_KEY =
            FlowResolutionCache.pointerKeyPlatformDefault(FLOW_KEY);

    private final DatabaseVersionedFlowCatalog delegate = mock(DatabaseVersionedFlowCatalog.class);
    private final FlowResolutionCache cache = mock(FlowResolutionCache.class);
    private final CachedVersionedFlowCatalog catalog =
            new CachedVersionedFlowCatalog(delegate, cache);

    @Test
    void resolvedPointerIsCachedAndServedWithoutDelegate() {
        FlowResolutionResult.Resolved resolved = resolved(3);
        when(cache.getCachedPointer(POINTER_KEY)).thenReturn(null, resolved);
        when(cache.hasNegativePointer(POINTER_KEY)).thenReturn(false);
        when(delegate.loadPlatformDefault(FLOW_TYPE)).thenReturn(resolved);

        catalog.loadPlatformDefault(FLOW_TYPE);
        catalog.loadPlatformDefault(FLOW_TYPE);

        verify(delegate, times(1)).loadPlatformDefault(FLOW_TYPE);
        verify(cache).putCachedPointer(POINTER_KEY, resolved);
    }

    @Test
    void authoritativeNotFoundIsNegativeCached() {
        FlowResolutionResult.NotFound notFound = new FlowResolutionResult.NotFound(SOURCE, FLOW_TYPE);
        when(cache.getCachedPointer(POINTER_KEY)).thenReturn(null);
        when(cache.hasNegativePointer(POINTER_KEY)).thenReturn(false, true);
        when(delegate.loadPlatformDefault(FLOW_TYPE)).thenReturn(notFound);

        catalog.loadPlatformDefault(FLOW_TYPE);
        FlowResolutionResult second = catalog.loadPlatformDefault(FLOW_TYPE);

        verify(delegate, times(1)).loadPlatformDefault(FLOW_TYPE);
        verify(cache).putNegativePointer(POINTER_KEY, notFound);
        org.assertj.core.api.Assertions.assertThat(second.errorCode())
                .isEqualTo(FlowResolutionResult.CODE_NOT_FOUND);
    }

    @Test
    void unavailableResultIsNotCachedAndIsRetried() {
        FlowResolutionResult.Unavailable unavailable =
                new FlowResolutionResult.Unavailable(SOURCE, FLOW_KEY, "database unavailable");
        when(cache.getCachedPointer(POINTER_KEY)).thenReturn(null);
        when(cache.hasNegativePointer(POINTER_KEY)).thenReturn(false);
        when(delegate.loadPlatformDefault(FLOW_TYPE)).thenReturn(unavailable);

        catalog.loadPlatformDefault(FLOW_TYPE);
        catalog.loadPlatformDefault(FLOW_TYPE);

        verify(delegate, times(2)).loadPlatformDefault(FLOW_TYPE);
        verify(cache, never()).putCachedPointer(eq(POINTER_KEY), any());
        verify(cache, never()).putNegativePointer(eq(POINTER_KEY), any());
    }

    @Test
    void versionNotFoundIsNotCached() {
        when(cache.getCachedVersion(SOURCE, FLOW_KEY, 7)).thenReturn(null);
        when(delegate.loadByVersion(SOURCE, FLOW_KEY, 7))
                .thenReturn(new FlowResolutionResult.NotFound(SOURCE, FLOW_TYPE));

        catalog.loadByVersion(SOURCE, FLOW_KEY, 7);

        verify(delegate).loadByVersion(SOURCE, FLOW_KEY, 7);
        verify(cache, never()).putCachedVersion(any());
    }

    private static FlowResolutionResult.Resolved resolved(int version) {
        return new FlowResolutionResult.Resolved(SOURCE, FLOW_KEY, version, "hash-" + version,
                sampleDefinition());
    }

    private static FlowDefinition sampleDefinition() {
        return new FlowDefinition(FLOW_KEY, FLOW_TYPE, "test", null, true,
                Collections.singletonList(new FlowExecution("identity-verification",
                        "identity-verification", ExecutionRequirement.REQUIRED, 10, null, null)),
                Collections.singletonList(new FlowEdge("identity-end", "identity-verification",
                        FlowOutcome.SUCCESS, null, false)));
    }
}
