package org.apollo.oauth.administration.application.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.application.domain.repository.ApplicationScopeUserRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationScopeUser;
import org.apollo.oauth.administration.application.infrastructure.mapper.ApplicationScopeUserMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 应用授权用户 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-03-27
 */
@Repository
public class ApplicationScopeUserRepositoryImpl extends ServiceImpl<ApplicationScopeUserMapper, ApplicationScopeUser> implements ApplicationScopeUserRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeByAppId(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return;
        }
        remove(new LambdaQueryWrapper<ApplicationScopeUser>().eq(ApplicationScopeUser::getAppId, appId));
    }
}
