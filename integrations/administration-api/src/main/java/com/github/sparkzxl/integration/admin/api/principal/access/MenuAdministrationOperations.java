package com.github.sparkzxl.integration.admin.api.principal.access;

import com.github.sparkzxl.integration.admin.api.principal.access.result.MenuInfoTreeResult;

import java.util.List;

/**
 * 菜单管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface MenuAdministrationOperations {

    /**
     * 路由。
     *
     * @param appId      应用ID
     * @param roleIdList 角色ID列表
     * @return 结果列表，无匹配记录时为空
     */
    List<MenuInfoTreeResult> routers(String appId, List<Long> roleIdList);

    /**
     * 查询菜单树列表。
     *
     * @param type  类型参数
     * @param code  编码参数
     * @param label 标签参数
     * @return 结果列表，无匹配记录时为空
     */
    List<MenuInfoTreeResult> findMenuTreeList(String type, String code, String label);
}
