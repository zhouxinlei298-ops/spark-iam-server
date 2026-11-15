package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationScopeUser;

/**
 * <p>
 * 应用授权用户 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-03-27
 */
public interface ApplicationScopeUserRepository extends IService<ApplicationScopeUser> {

    /**
     * remove（按应用ID）。
     *
     * @param appId 应用ID
     */
    void removeByAppId(String appId);

}
