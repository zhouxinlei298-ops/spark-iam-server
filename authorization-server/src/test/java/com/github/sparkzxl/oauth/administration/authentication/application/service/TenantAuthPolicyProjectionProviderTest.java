package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPolicyProjection;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.support.CacheServiceTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 租户登录页策略投影提供者测试。
 *
 * <p>固化 C1 的目标：同一租户的资料与登录策略在一次缓存生命周期内只读一次，
 * 租户不存在/禁用时不读策略，失效后立即重新加载。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
@ExtendWith(MockitoExtension.class)
class TenantAuthPolicyProjectionProviderTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private TenantInfoRepository tenantInfoRepository;
    @Mock
    private TenantLoginPolicyRepository loginPolicyRepository;

    private TenantAuthPolicyProjectionProvider provider;

    @BeforeEach
    void setUp() {
        provider = new TenantAuthPolicyProjectionProvider(tenantInfoRepository, loginPolicyRepository,
                inMemoryCacheService());
    }

    @Test
    void tenantAndPolicyAreLoadedOnceAndReusedWithinCacheLifetime() {
        activeTenantWithPolicy();

        TenantAuthPolicyProjection first = provider.projection(TENANT);
        TenantAuthPolicyProjection second = provider.projection(TENANT);

        assertThat(first.tenantEnabled()).isTrue();
        assertThat(first.loginPolicy()).isNotNull();
        // 投影本身是每次调用装配的内存对象，可复用的是被缓存的两行：仓储只允许各读一次。
        assertThat(second.tenantEnabled()).isTrue();
        assertThat(second.loginPolicy().getTenantId()).isEqualTo(TENANT);
        verify(tenantInfoRepository, times(1)).getByTenantId(TENANT);
        verify(loginPolicyRepository, times(1)).findActiveByTenantId(TENANT);
    }

    @Test
    void evictForcesReloadOnNextRead() {
        activeTenantWithPolicy();
        provider.projection(TENANT);

        provider.evict(TENANT);
        provider.projection(TENANT);

        verify(tenantInfoRepository, times(2)).getByTenantId(TENANT);
        verify(loginPolicyRepository, times(2)).findActiveByTenantId(TENANT);
    }

    @Test
    void disabledTenantDoesNotReadPolicy() {
        when(tenantInfoRepository.getByTenantId(TENANT))
                .thenReturn(new TenantInfo().setTenantId(TENANT).setStatus(false));

        assertThat(provider.projection(TENANT).tenantEnabled()).isFalse();
        assertThat(provider.projection(TENANT).loginPolicy()).isNull();

        verify(loginPolicyRepository, never()).findActiveByTenantId(TENANT);
    }

    @Test
    void missingTenantDoesNotReadPolicy() {
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(null);

        TenantAuthPolicyProjection projection = provider.projection(TENANT);

        assertThat(projection.tenant()).isNull();
        assertThat(projection.loginPolicy()).isNull();
        verify(loginPolicyRepository, never()).findActiveByTenantId(TENANT);
    }

    @Test
    void blankTenantShortCircuitsWithoutTouchingRepositories() {
        TenantAuthPolicyProjection projection = provider.projection("  ");

        assertThat(projection.tenant()).isNull();
        assertThat(projection.loginPolicy()).isNull();
        verifyNoInteractions(tenantInfoRepository, loginPolicyRepository);
    }

    @Test
    void blankTenantEvictIsNoOp() {
        provider.evict(null);
        verifyNoInteractions(tenantInfoRepository, loginPolicyRepository);
    }

    private void activeTenantWithPolicy() {
        when(tenantInfoRepository.getByTenantId(TENANT))
                .thenReturn(new TenantInfo().setTenantId(TENANT).setStatus(true));
        when(loginPolicyRepository.findActiveByTenantId(TENANT))
                .thenReturn(Optional.of(new TenantLoginPolicy().setTenantId(TENANT).setStatus(true)));
    }

    private static CacheService inMemoryCacheService() {
        return CacheServiceTestSupport.inMemory();
    }
}
