package org.apollo.oauth.administration.shared.contract.identity;

/**
 * 用户资料查询对象。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public interface UserProfileQuery {

    /**
     * 查询用户名。
     *
     * @param tenantId 租户ID
     * @param username 用户名参数
     * @return 处理结果
     */
    UserProfileSnapshot findByUsername(String tenantId, String username);
}
