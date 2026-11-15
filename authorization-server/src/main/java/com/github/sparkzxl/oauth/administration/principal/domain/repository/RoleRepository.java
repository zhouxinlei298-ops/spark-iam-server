package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.github.sparkzxl.mybatis.base.service.SuperCacheService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;

/**
 * <p>
 * 角色信息 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface RoleRepository extends SuperCacheService<Role> {

    /**
     * 根据角色编码列表查询角色信息列表
     *
     * @param roleCodes 角色编码列表
     * @return List<Role>
     */
    List<Role> listByRoleCodeList(List<String> roleCodes);
}
