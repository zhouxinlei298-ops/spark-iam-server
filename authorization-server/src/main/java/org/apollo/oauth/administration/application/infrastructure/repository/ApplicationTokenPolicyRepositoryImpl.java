package org.apollo.oauth.administration.application.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.Optional;
import org.apollo.oauth.administration.application.domain.repository.ApplicationTokenPolicyRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationTokenPolicy;
import org.apollo.oauth.administration.application.infrastructure.mapper.ApplicationTokenPolicyMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 应用令牌TTL覆盖策略 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Repository
public class ApplicationTokenPolicyRepositoryImpl extends ServiceImpl<ApplicationTokenPolicyMapper, ApplicationTokenPolicy> implements ApplicationTokenPolicyRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<ApplicationTokenPolicy> findByAppId(String appId) {
        if (appId == null || appId.isEmpty()) {
            return java.util.Optional.empty();
        }
        ApplicationTokenPolicy record = getOne(new LambdaQueryWrapper<ApplicationTokenPolicy>()
                .eq(ApplicationTokenPolicy::getAppId, appId), false);
        return java.util.Optional.ofNullable(record);
    }

}
