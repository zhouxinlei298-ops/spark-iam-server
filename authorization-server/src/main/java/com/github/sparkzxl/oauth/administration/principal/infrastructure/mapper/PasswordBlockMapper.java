package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordBlock;

/**
 * <p>
 * 密码拦截 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-08-29
 */
@Mapper
public interface PasswordBlockMapper extends BaseMapper<PasswordBlock> {

}
