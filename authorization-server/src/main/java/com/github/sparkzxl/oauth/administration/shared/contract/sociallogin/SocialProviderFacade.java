package com.github.sparkzxl.oauth.administration.shared.contract.sociallogin;

import java.util.List;
import java.util.Optional;

/**
 * 社交提供方Facade。
 *
 * @author zhouxinlei
 * @since 2026-09-25
 */
public interface SocialProviderFacade {

    /**
     * 查询启用公开ID。
     *
     * @param publicId 公开ID
     * @return 查询结果，可能为空
     */
    Optional<SocialProviderSnapshot> findEnabledByPublicId(String publicId);

    /**
     * 检查Exist公开ID。
     *
     * @param publicId 公开ID
     * @param tenantId 租户ID
     * @return 是否成功
     */
    boolean checkExistByPublicId(String publicId, String tenantId);

    /**
     * 查询启用（按租户ID）。
     *
     * @param tenantId 租户ID
     * @return 结果列表，无匹配记录时为空
     */
    List<SocialProviderSnapshot> findEnabledByTenantId(String tenantId);
}
