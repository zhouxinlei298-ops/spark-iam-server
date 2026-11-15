package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.cache.service.CacheService;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantPasskeyConfigRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantPasskeyConfig;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.TenantPasskeyConfigMapper;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户PasskeyRP配置仓储实现
 * </p>
 * <p>
 * 写入后立即按租户前缀清理 RP 解析缓存，使保存后的下一次解析读到新值。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Repository
public class TenantPasskeyConfigRepositoryImpl
        extends ServiceImpl<TenantPasskeyConfigMapper, TenantPasskeyConfig>
        implements TenantPasskeyConfigRepository {

    private final CacheService cacheService;

    /**
     * 创建租户PasskeyRP配置仓储实现
     *
     * @param cacheService 缓存服务
     */
    public TenantPasskeyConfigRepositoryImpl(CacheService cacheService) {
        this.cacheService = cacheService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<TenantPasskeyConfig> findByTenantId(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            return Optional.empty();
        }
        return Optional.ofNullable(baseMapper.selectByTenantId(tenantId.trim()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean save(TenantPasskeyConfig entity) {
        boolean saved = super.save(entity);
        if (saved) {
            evictTenantRpCache(entity.getTenantId());
        }
        return saved;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateById(TenantPasskeyConfig entity) {
        boolean updated = super.updateById(entity);
        if (updated) {
            evictTenantRpCache(entity.getTenantId());
        }
        return updated;
    }

    /**
     * 清理租户维度的 RP 解析缓存
     *
     * @param tenantId 租户 ID
     */
    private void evictTenantRpCache(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            return;
        }
        cacheService.scanUnlink(CacheKeyDefinition.TENANT_PASSKEY_RP_CONFIG + ":" + tenantId.trim() + ":*");
    }
}
