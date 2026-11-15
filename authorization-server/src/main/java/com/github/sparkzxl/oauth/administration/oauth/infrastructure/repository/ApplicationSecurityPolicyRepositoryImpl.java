package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationSecurityPolicyRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationSecurityPolicy;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationSecurityPolicyMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 应用安全策略 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Repository
public class ApplicationSecurityPolicyRepositoryImpl extends ServiceImpl<ApplicationSecurityPolicyMapper, ApplicationSecurityPolicy> implements ApplicationSecurityPolicyRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationSecurityPolicy findByTenantIdAndAppId(String tenantId, String appId) {
        return baseMapper.selectByTenantIdAndAppId(tenantId, appId);
    }
}
