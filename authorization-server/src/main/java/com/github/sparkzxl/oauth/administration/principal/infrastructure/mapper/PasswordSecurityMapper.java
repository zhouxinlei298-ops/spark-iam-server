package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordSecurity;

/**
 * <p>
 * 密码安全配置 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Mapper
public interface PasswordSecurityMapper extends BaseMapper<PasswordSecurity> {

}
