package org.apollo.oauth.administration.application.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationScopeUser;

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
