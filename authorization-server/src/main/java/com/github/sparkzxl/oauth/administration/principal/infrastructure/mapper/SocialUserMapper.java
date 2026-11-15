package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialUser;

/**
 * <p>
 * 社交用户信息 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Mapper
public interface SocialUserMapper extends BaseMapper<SocialUser> {

}
