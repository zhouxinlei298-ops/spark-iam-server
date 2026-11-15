package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TenantEmailConfigRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantEmailConfig;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.TenantEmailConfigMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户邮件配置 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Repository
public class TenantEmailConfigRepositoryImpl extends ServiceImpl<TenantEmailConfigMapper, TenantEmailConfig> implements TenantEmailConfigRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public TenantEmailConfig findEnabledByTenantId(String tenantId) {
        return baseMapper.selectEnabledByTenantId(tenantId);
    }
}
