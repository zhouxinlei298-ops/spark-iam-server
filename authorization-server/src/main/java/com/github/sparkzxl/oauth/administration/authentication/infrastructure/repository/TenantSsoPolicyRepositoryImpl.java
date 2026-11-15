package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantSsoPolicyRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantSsoPolicy;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.TenantSsoPolicyMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户SSO策略 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Repository
public class TenantSsoPolicyRepositoryImpl extends ServiceImpl<TenantSsoPolicyMapper, TenantSsoPolicy> implements TenantSsoPolicyRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public java.util.Optional<TenantSsoPolicy> findByTenantId(String tenantId) {
        if (tenantId == null || tenantId.isEmpty()) {
            return java.util.Optional.empty();
        }
        TenantSsoPolicy tenantSsoPolicy = baseMapper.selectByTenantId(tenantId);
        return java.util.Optional.ofNullable(tenantSsoPolicy);
    }

}
