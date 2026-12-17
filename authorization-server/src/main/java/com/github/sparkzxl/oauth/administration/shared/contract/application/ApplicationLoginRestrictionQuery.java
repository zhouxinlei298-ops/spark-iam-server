package com.github.sparkzxl.oauth.administration.shared.contract.application;

/**
 * 应用登录准入契约：校验指定租户与用户名是否允许登录该应用。
 *
 * <p>由授权服务器认证链路消费；管理面实现基于应用的「限制登录」开关与授权用户名单。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-16
 */
public interface ApplicationLoginRestrictionQuery {

    /**
     * 判断用户是否允许登录指定应用。
     *
     * @param tenantId 应用所属租户标识
     * @param appId    应用或客户端标识
     * @param username 登录用户名（可能为空）
     * @return 允许登录时返回 {@code true}；未配置限制时默认允许
     */
    boolean isLoginAllowed(String tenantId, String appId, String username);
}
