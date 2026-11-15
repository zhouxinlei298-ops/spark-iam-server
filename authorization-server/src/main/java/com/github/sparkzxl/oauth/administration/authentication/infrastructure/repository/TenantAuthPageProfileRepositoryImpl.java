package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.cache.service.CacheService;
import java.io.Serializable;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageProfileRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageProfile;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.TenantAuthPageProfileMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AuthCacheKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户认证页品牌配置 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 17:44:03
 */
@Repository
public class TenantAuthPageProfileRepositoryImpl extends ServiceImpl<TenantAuthPageProfileMapper, TenantAuthPageProfile> implements TenantAuthPageProfileRepository {

    private static final Logger log = LoggerFactory.getLogger(TenantAuthPageProfileRepositoryImpl.class);

    /**
     * 认证页配置行缓存。
     *
     * <p>登录页每次渲染都会读取本行（缺失时回退平台默认品牌），行内容只在管理端保存/发布时变化，
     * 因此按租户行缓存并在写路径立即失效；只缓存非 final 普通实体，未命中不写空值。</p>
     */
    private final CacheService cacheService;

    /**
     * 创建认证页品牌配置仓储。
     *
     * @param cacheService 缓存服务
     */
    public TenantAuthPageProfileRepositoryImpl(CacheService cacheService) {
        this.cacheService = cacheService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<TenantAuthPageProfile> findByTenantId(String tenantId) {
        String normalized = StringUtils.trimToNull(tenantId);
        if (normalized == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(cacheService.get(AuthCacheKey.tenantAuthPageProfileKey(normalized),
                key -> baseMapper.selectByTenantId(normalized), false));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean save(TenantAuthPageProfile entity) {
        boolean saved = super.save(entity);
        if (saved) {
            evict(entity == null ? null : entity.getTenantId());
        }
        return saved;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean update(TenantAuthPageProfile entity, Wrapper<TenantAuthPageProfile> updateWrapper) {
        boolean updated = super.update(entity, updateWrapper);
        if (updated) {
            evict(entity == null ? null : entity.getTenantId());
        }
        return updated;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean removeById(Serializable id) {
        String tenantId = tenantIdOf(id);
        boolean removed = super.removeById(id);
        if (removed) {
            evict(tenantId);
        }
        return removed;
    }

    /**
     * 失效指定租户的认证页配置缓存。
     *
     * <p>失效失败必须让写事务感知：陈旧品牌配置比写失败更危险（与 C1/C3 同策略）。</p>
     *
     * @param tenantId 租户标识；为空时不做处理
     */
    private void evict(String tenantId) {
        String normalized = StringUtils.trimToNull(tenantId);
        if (normalized == null) {
            return;
        }
        try {
            cacheService.del(AuthCacheKey.tenantAuthPageProfileKey(normalized));
        } catch (RuntimeException exception) {
            log.error("Failed to evict tenant auth page profile | tenantId={}", normalized, exception);
            throw exception;
        }
    }

    private String tenantIdOf(Serializable id) {
        TenantAuthPageProfile row = super.getById(id);
        if (row == null || StringUtils.isBlank(row.getTenantId())) {
            log.warn("Auth page profile cache may stay warm: cannot resolve tenantId for removed row id={}", id);
            return null;
        }
        return row.getTenantId();
    }

}
