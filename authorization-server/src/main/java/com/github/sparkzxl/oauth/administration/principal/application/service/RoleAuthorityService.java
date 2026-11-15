package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAuthoritySaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleResourceVO;

/**
 * <p>
 * 角色资源 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface RoleAuthorityService {

    /**
     * 查询角色资源
     *
     * @param roleId   角色ID
     * @param menuType 菜单类型
     * @return RoleResourceVO
     */
    RoleResourceVO getRoleResource(Long roleId, String menuType);

    /**
     * 批量保存角色资源
     *
     * @param roleAuthoritySaveDto 角色资源新增DTO
     * @return boolean
     */
    boolean saveRoleAuthorityBatch(RoleAuthoritySaveDTO roleAuthoritySaveDto);

}
