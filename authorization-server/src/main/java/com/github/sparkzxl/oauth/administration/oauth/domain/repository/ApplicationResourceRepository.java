package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationResource;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.ApplicationResourceBO;

/**
 * <p>
 * 应用菜单资源 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-05-14
 */
public interface ApplicationResourceRepository extends IService<ApplicationResource> {

    /**
     * 查询应用菜单资源
     *
     * @param appId 应用ID
     * @return ApplicationResourceBO
     */
    ApplicationResourceBO getApplicationResource(String appId, String menuType);

    /**
     * 根据应用ID查询应用菜单资源列表
     *
     * @param appId 应用ID
     * @return List<ApplicationResource>
     */
    List<ApplicationResource> listByAppId(String appId);

    /**
     * 批量保存应用菜单资源
     *
     * @param appId       应用ID
     * @param menuType    菜单类型
     * @param resourceIds 菜单资源ID列表
     * @param menuIds     菜单ID列表
     * @return boolean
     */
    boolean saveApplicationResourceBatch(String appId, String menuType, Set<Long> resourceIds, Set<Long> menuIds);

    /**
     * 根据应用ID删除应用菜单资源
     *
     * @param appId 应用ID
     */
    void removeByAppId(String appId);

}
