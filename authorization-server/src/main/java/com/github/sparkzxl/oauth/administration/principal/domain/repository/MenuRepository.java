package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.github.sparkzxl.mybatis.base.service.SuperCacheService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuInfoTree;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Menu;

/**
 * <p>
 * 菜单 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface MenuRepository extends SuperCacheService<Menu> {

    /**
     * 根据编码查询菜单
     *
     * @param code 编码
     * @return Menu
     */
    Menu getByCode(String code);

    /**
     * 根据角色ID列表查询菜单Tree列表
     *
     * @param appId      应用ID
     * @param roleIdList 角色ID列表
     * @return List<MenuInfoTree>
     */
    List<MenuInfoTree> treeListByRoleIdList(String appId, List<Long> roleIdList);

    /**
     * 搜索菜单Tree
     *
     * @param menu 菜单
     * @return List<MenuInfoTree>
     */
    List<MenuInfoTree> findMenuTreeList(Menu menu);

    /**
     * 根据ID删除菜单
     *
     * @param id ID
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 批量删除菜单
     *
     * @param ids 菜单集合
     * @return boolean
     */
    boolean deleteBatchByIds(List<Long> ids);

}
