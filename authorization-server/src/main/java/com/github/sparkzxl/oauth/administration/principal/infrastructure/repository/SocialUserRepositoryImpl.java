package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialUserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialUser;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.SocialUserMapper;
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
