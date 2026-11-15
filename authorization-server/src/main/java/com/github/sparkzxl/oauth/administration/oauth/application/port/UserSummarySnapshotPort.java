package com.github.sparkzxl.oauth.administration.oauth.application.port;

import java.util.Collection;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.UserSummarySnapshot;

/**
 * <p>
 * OAuth 授权准入所需的用户摘要读取端口。
 * </p>
 *
 * <p>consumer/contract owner: oauth；provider/data owner: principal。
 * 沿用当前租户可见性与事务读取规则，缺失用户不返回，不缓存。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-18
 * @see com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.UserSummarySnapshotAdapter
 */
public interface UserSummarySnapshotPort {

    /**
     * 批量查询用户摘要。
     *
     * @param userIds 用户 ID 集合
     * @return 不可变用户摘要列表；缺失用户不会包含在结果中
     */
    List<UserSummarySnapshot> listByIds(Collection<Long> userIds);

    /**
     * 按租户和用户名查询用户摘要。
     *
     * @param tenantId 租户 ID
     * @param username 用户名
     * @return 用户摘要；用户不存在时返回 {@code null}
     */
    UserSummarySnapshot getByTenantIdAndUsername(String tenantId, String username);
}
