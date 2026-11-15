package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.github.sparkzxl.mybatis.base.mapper.SuperMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;

/**
 * <p>
 * 角色信息 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface RoleMapper extends SuperMapper<Role> {

}
