package org.apollo.oauth.administration.sociallogin.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.Collections;
import java.util.List;
import org.apache.commons.collections4.CollectionUtils;
import org.apollo.oauth.administration.sociallogin.domain.repository.ThirdLoginUserRepository;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUser;
import org.apollo.oauth.administration.sociallogin.infrastructure.mapper.ThirdLoginUserMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 三方登录用户 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-28
 */
@Repository
public class ThirdLoginUserRepositoryImpl extends ServiceImpl<ThirdLoginUserMapper, ThirdLoginUser> implements ThirdLoginUserRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUser listByPlatformAndMobile(String platform, String mobile) {
        return baseMapper.selectOne(new LambdaQueryWrapper<ThirdLoginUser>()
                .eq(ThirdLoginUser::getPlatform, platform)
                .eq(ThirdLoginUser::getMobile, mobile)
                .orderByAsc(ThirdLoginUser::getId)
                .last("limit 1"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUser getByPlatformAndUuid(String platform, String uuid) {
        return baseMapper.selectOne(new LambdaQueryWrapper<ThirdLoginUser>()
                .eq(ThirdLoginUser::getPlatform, platform)
                .eq(ThirdLoginUser::getUuid, uuid)
                .orderByAsc(ThirdLoginUser::getId)
                .last("limit 1"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ThirdLoginUser> listByUuidList(List<String> uuidList) {
        if (CollectionUtils.isEmpty(uuidList)) {
            return Collections.emptyList();
        }
        return list(new LambdaQueryWrapper<ThirdLoginUser>()
                .in(ThirdLoginUser::getUuid, uuidList));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long countByMobile(String platform, String mobile) {
        return count(new LambdaQueryWrapper<ThirdLoginUser>()
                .eq(ThirdLoginUser::getPlatform, platform)
                .eq(ThirdLoginUser::getMobile, mobile));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUser getByMobile(String platform, String mobile) {
        return baseMapper.selectOne(new LambdaQueryWrapper<ThirdLoginUser>()
                .eq(ThirdLoginUser::getPlatform, platform)
                .eq(ThirdLoginUser::getMobile, mobile));
    }

}
