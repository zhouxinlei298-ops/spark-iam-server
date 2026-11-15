package com.github.sparkzxl.oauth.administration.oauth.application.port;

import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.MenuSnapshot;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ResourceIdentitySnapshot;

/**
 * <p>
 * OAuth 应用资源管理所需的菜单与资源只读投影端口。
 * </p>
 *
 * <p>consumer/contract owner: oauth；provider/data owner: principal。
 * 同步读取当前租户可见数据，不缓存，保留原仓储过滤和排序。
 * 菜单投影保留既有展示契约；授权关联仅使用资源 ID 和类型。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-18
 * @see com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.MenuResourceSnapshotAdapter
 */
public interface MenuResourceSnapshotPort {

    /**
     * 查询指定类型的菜单树。
     *
     * @param menuType 菜单类型
     * @return 不可变菜单快照列表
     */
    List<MenuSnapshot> findMenus(String menuType);

    /**
     * 按资源 ID 查询授权关联所需的最小资源标识。
     *
     * @param resourceIds 资源 ID 集合
     * @return 不可变资源标识快照列表
     */
    List<ResourceIdentitySnapshot> findResourcesByIds(List<Long> resourceIds);
}
