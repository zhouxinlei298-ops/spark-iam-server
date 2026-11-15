package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.cache.service.CacheService;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TenantInteractionFrontendRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantInteractionFrontend;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.TenantInteractionFrontendMapper;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 租户交互页前端绑定仓储实现。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Repository
public class TenantInteractionFrontendRepositoryImpl extends ServiceImpl<TenantInteractionFrontendMapper, TenantInteractionFrontend>
        implements TenantInteractionFrontendRepository {

    private final CacheService cacheService;

    /**
     * 创建仓储实现。
     *
     * @param cacheService 缓存服务
     */
    public TenantInteractionFrontendRepositoryImpl(CacheService cacheService) {
        this.cacheService = cacheService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<TenantInteractionFrontend> findByTenantId(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            return Optional.empty();
        }
        return Optional.ofNullable(baseMapper.selectByTenantId(tenantId.trim()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean save(TenantInteractionFrontend entity) {
        boolean saved = super.save(entity);
        if (saved) {
            evict(entity.getTenantId());
        }
        return saved;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateById(TenantInteractionFrontend entity) {
        boolean updated = super.updateById(entity);
        if (updated) {
            evict(entity.getTenantId());
        }
        return updated;
    }

    private void evict(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            return;
        }
        cacheService.scanUnlink(CacheKeyDefinition.TENANT_INTERACTION_FRONTEND + ":" + tenantId.trim() + ":*");
    }
}
