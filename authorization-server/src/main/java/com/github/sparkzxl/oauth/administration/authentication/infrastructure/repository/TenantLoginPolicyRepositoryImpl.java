package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.TenantLoginPolicyMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户登录策略仓储实现
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:24:00
 */
@Repository
public class TenantLoginPolicyRepositoryImpl extends ServiceImpl<TenantLoginPolicyMapper, TenantLoginPolicy>
        implements TenantLoginPolicyRepository {

    /**
     * 查询租户当前启用的登录策略
     *
     * @param tenantId 租户 ID
     * @return 启用策略
     */
    @Override
    public Optional<TenantLoginPolicy> findActiveByTenantId(String tenantId) {
        return Optional.ofNullable(baseMapper.selectActiveByTenantId(tenantId));
    }
}
