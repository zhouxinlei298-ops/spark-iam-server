package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TenantInteractionFrontendRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantInteractionFrontend;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantFrontendBindingQuery;
import com.github.sparkzxl.oauth.administration.shared.domain.model.TenantFrontendBindingSnapshot;
import com.github.sparkzxl.oauth.administration.shared.domain.model.TenantFrontendBindingStatus;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AuthCacheKey;
import org.springframework.stereotype.Component;

/**
 * 数据库驱动的租户交互页前端绑定查询。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Slf4j
@Component
public class DatabaseTenantFrontendBindingQuery implements TenantFrontendBindingQuery {

    private final TenantInteractionFrontendRepository repository;
    private final CacheService cacheService;

    /**
     * 创建绑定查询。
     *
     * @param repository   绑定仓储
     * @param cacheService 缓存服务
     */
    public DatabaseTenantFrontendBindingQuery(TenantInteractionFrontendRepository repository,
                                              CacheService cacheService) {
        this.repository = repository;
        this.cacheService = cacheService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<TenantFrontendBindingSnapshot> find(String tenantId, String page) {
        if (StringUtils.isBlank(tenantId) || StringUtils.isBlank(page)) {
            return Optional.empty();
        }
        String tenant = tenantId.trim();
        CacheKey cacheKey = AuthCacheKey.tenantInteractionFrontendAppId(tenant, page.trim());
        TenantFrontendBindingSnapshot cached = readCache(cacheKey);
        if (cached != null) {
            return Optional.of(cached);
        }
        TenantInteractionFrontend row = repository.findByTenantId(tenant).orElse(null);
        if (row == null) {
            return Optional.empty();
        }
        TenantFrontendBindingStatus status = parseStatus(row);
        TenantFrontendBindingSnapshot snapshot = new TenantFrontendBindingSnapshot(tenant, row.getFrontendAppId(),
                status, row.getPublishedVersion(), row.getVersion());
        cacheService.set(cacheKey, snapshot, false);
        return Optional.of(snapshot);
    }

    /**
     * 读取绑定缓存。
     *
     * <p>缓存只用于降低数据库压力，不是事实来源：读取失败（例如历史快照与当前类型不兼容）按未命中处理并回落
     * 数据库，避免缓存反序列化问题把整个落点解析 fail-closed。</p>
     *
     * @param cacheKey 缓存键
     * @return 缓存快照；未命中或读取失败时为空
     */
    private TenantFrontendBindingSnapshot readCache(CacheKey cacheKey) {
        try {
            return cacheService.get(cacheKey, false);
        } catch (RuntimeException exception) {
            log.warn("failed to read tenant interaction frontend binding cache, fallback to database: key={}, "
                    + "reason={}", cacheKey.getKey(), exception.getMessage());
            return null;
        }
    }

    private TenantFrontendBindingStatus parseStatus(TenantInteractionFrontend row) {
        try {
            return TenantFrontendBindingStatus.valueOf(row.getStatus());
        } catch (RuntimeException exception) {
            log.error("tenant interaction frontend binding has an invalid status: tenantId={}, status={}",
                    row.getTenantId(), row.getStatus());
            throw new IllegalStateException("tenant interaction frontend binding status is invalid", exception);
        }
    }
}
