package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProvider;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.SocialProviderMapper;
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
