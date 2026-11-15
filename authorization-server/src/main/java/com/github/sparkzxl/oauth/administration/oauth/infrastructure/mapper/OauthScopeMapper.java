package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;

/**
 * <p>
 * 全局Scope目录 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 09:58:26
 */
@Mapper
public interface OauthScopeMapper extends BaseMapper<OauthScope> {

}
