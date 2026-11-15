package com.github.sparkzxl.oauth.administration.support;

import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.util.function.Function;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPolicyProjectionProvider;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

/**
 * 租户登录页策略投影的测试辅助。
 *
 * <p>消费方单测仍按老方式给租户仓储打桩；这里提供"直通式"缓存（每次 get 都走 loader，等价未命中），
 * 让既有断言继续成立，同时把缓存行为本身留给 {@code TenantAuthPolicyProjectionProviderTest} 覆盖。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
public final class TenantAuthPolicyTestSupport {

    private TenantAuthPolicyTestSupport() {
    }

    /**
     * 构造直通式缓存服务：不保存任何值，每次读都调用 loader。
     *
     * @return 直通式 CacheService
     */
    public static CacheService passThroughCacheService() {
        return CacheServiceTestSupport.passThrough();
    }

    /**
     * 构造使用直通式缓存的投影提供者。
     *
     * @param tenantInfoRepository  租户仓储（测试打桩）
     * @param loginPolicyRepository 登录策略仓储（测试打桩）
     * @return 投影提供者
     */
    public static TenantAuthPolicyProjectionProvider projectionProvider(TenantInfoRepository tenantInfoRepository,
                                                                        TenantLoginPolicyRepository loginPolicyRepository) {
        return new TenantAuthPolicyProjectionProvider(tenantInfoRepository, loginPolicyRepository,
                passThroughCacheService());
    }
}
