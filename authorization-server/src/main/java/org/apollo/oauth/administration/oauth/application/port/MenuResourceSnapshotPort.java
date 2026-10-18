package org.apollo.oauth.administration.oauth.application.port;

import java.util.List;
import org.apollo.oauth.administration.oauth.application.model.MenuSnapshot;
import org.apollo.oauth.administration.oauth.application.model.ResourceIdentitySnapshot;

/**
 * OAuth 应用资源管理所需的只读投影。
 * <p>consumer/contract owner: oauth；provider/data owner: principal。
 * 同步读取当前租户可见数据，不缓存，保留原仓储过滤和排序。
 * 菜单投影保留既有展示契约；授权关联仅使用资源 ID 和类型。
 */
public interface MenuResourceSnapshotPort {
    List<MenuSnapshot> findMenus(String menuType);
    List<ResourceIdentitySnapshot> findResourcesByIds(List<Long> resourceIds);
}
