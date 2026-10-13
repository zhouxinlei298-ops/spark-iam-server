package org.apollo.oauth.administration.sociallogin.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.List;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialProviderConfigRepository;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialProviderConfig;
import org.apollo.oauth.administration.sociallogin.infrastructure.mapper.SocialProviderConfigMapper;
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
}
