package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.SocialProviderConfigMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 社交供应商配置 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Repository
public class SocialProviderConfigRepositoryImpl extends ServiceImpl<SocialProviderConfigMapper, SocialProviderConfig> implements SocialProviderConfigRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public SocialProviderConfig findEnabledByPublicIdForProtocol(String publicId) {
        return baseMapper.findEnabledByPublicIdForProtocol(publicId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<SocialProviderConfig> listEnabledByTenantIdForProtocol(String tenantId) {
        return baseMapper.listEnabledByTenantIdForProtocol(tenantId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countByProviderIdAcrossTenants(Long providerId) {
        return baseMapper.countByProviderIdAcrossTenants(providerId);
    }
}
