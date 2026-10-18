package org.apollo.oauth.administration.oauth.application.port;

import java.util.Collection;
import java.util.List;
import org.apollo.oauth.administration.oauth.application.model.UserSummarySnapshot;

/**
 * OAuth 授权准入所需的用户摘要读取。
 * <p>consumer/contract owner: oauth；provider/data owner: principal。
 * 沿用当前租户可见性与事务读取规则，缺失用户不返回，不缓存。
 */
public interface UserSummarySnapshotPort {
    List<UserSummarySnapshot> listByIds(Collection<Long> userIds);
    UserSummarySnapshot getByTenantIdAndUsername(String tenantId, String username);
}
