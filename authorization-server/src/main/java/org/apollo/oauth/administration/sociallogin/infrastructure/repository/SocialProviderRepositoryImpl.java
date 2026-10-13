package org.apollo.oauth.administration.sociallogin.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialProviderRepository;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialProvider;
import org.apollo.oauth.administration.sociallogin.infrastructure.mapper.SocialProviderMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 社交供应商 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Repository
public class SocialProviderRepositoryImpl extends ServiceImpl<SocialProviderMapper, SocialProvider> implements SocialProviderRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public SocialProvider findEnabledByIdForProtocol(Long id) {
        return baseMapper.findEnabledByIdForProtocol(id);
    }
}
