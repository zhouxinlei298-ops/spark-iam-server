package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;

/**
 * <p>
 * 社交供应商配置 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
public interface SocialProviderConfigRepository extends IService<SocialProviderConfig> {

    /**
     * 查询启用公开ID协议。
     *
     * @param publicId 公开ID
     * @return 处理结果
     */
    SocialProviderConfig findEnabledByPublicIdForProtocol(String publicId);

    /**
     * 查询启用租户ID协议列表。
     *
     * @param tenantId 租户ID
     * @return 结果列表，无匹配记录时为空
     */
    List<SocialProviderConfig> listEnabledByTenantIdForProtocol(String tenantId);

    /**
     * 跨租户统计供应商被租户配置引用的行数。
     *
     * @param providerId 供应商ID
     * @return 引用数
     */
    long countByProviderIdAcrossTenants(Long providerId);
}
