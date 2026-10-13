package org.apollo.oauth.administration.sociallogin.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialUserRepository;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialUser;
import org.apollo.oauth.administration.sociallogin.infrastructure.mapper.SocialUserMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 社交用户信息 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Repository
public class SocialUserRepositoryImpl extends ServiceImpl<SocialUserMapper, SocialUser> implements SocialUserRepository {

}
