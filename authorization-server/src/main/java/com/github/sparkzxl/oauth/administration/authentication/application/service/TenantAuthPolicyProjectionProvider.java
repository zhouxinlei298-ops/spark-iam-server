package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.github.sparkzxl.cache.service.CacheService;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPolicyProjection;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AuthCacheKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 租户登录页策略投影的读写入口。
 * </p>
 *
 * <p>同一次登录往返里，登录页策略接口、注册页策略接口、授权交互与交互恢复会分别读取
 * {@code tenant_info} 与 {@code tenant_login_policy}，此前各自直查仓储导致同一行被重复读取。
 * 这里把两行合成一次读取并按行缓存（与 {@code Application}、{@code ApplicationMfa} 同款：
 * 缓存值都是普通实体，不缓存复合对象）：命中缓存时零 SQL，未命中时各读一次；
 * 租户不存在或已禁用时不读策略（保持既有 fail-closed 语义）。</p>
 *
 * <p>失效责任：租户资料保存/更新/删除、登录策略保存、租户注销都必须调用 {@link #evict(String)}；
 * 兜底 TTL 只用于带外改库场景。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-21
 */
@Component
public class TenantAuthPolicyProjectionProvider {

    private static final Logger log = LoggerFactory.getLogger(TenantAuthPolicyProjectionProvider.class);

    private final TenantInfoRepository tenantInfoRepository;
    private final TenantLoginPolicyRepository loginPolicyRepository;
    private final CacheService cacheService;

    /**
     * 创建租户登录页策略投影提供者。
     *
     * @param tenantInfoRepository  租户仓储
     * @param loginPolicyRepository 登录策略仓储
     * @param cacheService          缓存服务
     */
    public TenantAuthPolicyProjectionProvider(TenantInfoRepository tenantInfoRepository,
                                              TenantLoginPolicyRepository loginPolicyRepository,
                                              CacheService cacheService) {
        this.tenantInfoRepository = tenantInfoRepository;
        this.loginPolicyRepository = loginPolicyRepository;
        this.cacheService = cacheService;
    }

    /**
     * 读取租户登录页策略投影（带租户级缓存）。
     *
     * @param tenantId 租户标识
     * @return 投影；租户标识为空时返回空投影（租户为 {@code null}）
     */
    public TenantAuthPolicyProjection projection(String tenantId) {
        String normalized = StringUtils.trimToNull(tenantId);
        if (normalized == null) {
            return TenantAuthPolicyProjection.of(null, null);
        }
        TenantInfo tenant = cacheService.get(AuthCacheKey.tenantInfoDetailKey(normalized),
                key -> tenantInfoRepository.getByTenantId(normalized), false);
        if (tenant == null || !Boolean.TRUE.equals(tenant.getStatus())) {
            return TenantAuthPolicyProjection.of(tenant, null);
        }
        // 策略行缺失是**合法**的失败关闭输入：公开登录/注册策略端点必须据此返回 enabled=false，
        // 而不是抛 NPE 变成 500。空值不会进入缓存，由 cacheNullValues=false 保证（Redis/Caffeine
        // 两条实现都不会缓存 null），因此这里不需要（也不能）用 requireNonNull 兜底。
        TenantLoginPolicy policy = cacheService.get(AuthCacheKey.tenantLoginPolicyActiveKey(normalized),
                key -> loginPolicyRepository.findActiveByTenantId(normalized).orElse(null), false);
        return TenantAuthPolicyProjection.of(tenant, policy);
    }

    /**
     * 失效指定租户的投影缓存。
     *
     * @param tenantId 租户标识；为空时不做处理
     */
    public void evict(String tenantId) {
        String normalized = StringUtils.trimToNull(tenantId);
        if (normalized == null) {
            return;
        }
        try {
            cacheService.del(AuthCacheKey.tenantInfoDetailKey(normalized),
                    AuthCacheKey.tenantLoginPolicyActiveKey(normalized));
        } catch (RuntimeException exception) {
            // 失效失败必须让写事务感知：陈旧策略比写失败更危险。
            log.error("Failed to evict tenant auth policy projection | tenantId={}", normalized, exception);
            throw exception;
        }
    }

}
