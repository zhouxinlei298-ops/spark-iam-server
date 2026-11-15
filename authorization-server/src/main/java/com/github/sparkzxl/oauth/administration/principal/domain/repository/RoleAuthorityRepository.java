package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.principal.domain.model.RoleMenuResource;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAuthority;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleResource;

/**
 * <p>
 * 角色资源 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface RoleAuthorityRepository extends IService<RoleAuthority> {

    /**
     * 查询角色资源
     *
     * @param roleId   角色id
     * @param menuType 菜单类型（PC,H5）
     * @return RoleResource
     */
    RoleResource getRoleResource(Long roleId, String menuType);

    /**
     * 查询指定菜单类型角色菜单资源数据
     *
     * @param roleId   角色id
     * @param menuType 菜单类型（PC,H5）
     * @return RoleResource
     */
    RoleMenuResource getRoleMenuResourceByMenuType(Long roleId, String menuType);

    /**
     * 保存角色资源
     *
     * @param roleId      角色id
     * @param menuType    菜单类型（PC,H5）
     * @param resourceIds 菜单id列表
     * @param menuIds     资源id列表
     * @return boolean
     */
    boolean saveRoleAuthorityBatch(Long roleId, String menuType, Set<Long> resourceIds, Set<Long> menuIds);

    /**
     * 根据角色ID集合和应用ID查询角色权限列表
     *
     * @param roleIdList 角色ID集合
     * @param appId      应用ID
     * @return List<RoleAuthority>
     */
    List<RoleAuthority> listByRoleIdListAndAppId(List<Long> roleIdList, String appId);
}
