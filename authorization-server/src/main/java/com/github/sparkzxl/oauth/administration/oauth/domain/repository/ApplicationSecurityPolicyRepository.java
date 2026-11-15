package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationSecurityPolicy;

/**
 * <p>
 * 应用安全策略 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface ApplicationSecurityPolicyRepository extends IService<ApplicationSecurityPolicy> {

    /**
     * 查询租户IDAnd应用ID。
     *
     * @param tenantId 租户ID
     * @param appId    应用ID
     * @return 处理结果
     */
    ApplicationSecurityPolicy findByTenantIdAndAppId(String tenantId, String appId);
}
