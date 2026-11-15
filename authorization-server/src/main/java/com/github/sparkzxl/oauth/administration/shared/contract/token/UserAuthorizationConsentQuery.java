package com.github.sparkzxl.oauth.administration.shared.contract.token;

import java.util.List;

/**
 * 查询和撤销当前用户客户端授权同意的 SPI。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-21 21:30:00
 */
public interface UserAuthorizationConsentQuery {

    /**
     * 查询主体在租户内仍有效的客户端授权同意。
     *
     * @param subjectId     稳定用户主体标识
     * @param principalName 协议遗留 principal（通常为登录名）
     * @param tenantId      租户标识
     * @return 授权同意快照
     */
    List<UserAuthorizationConsentSnapshot> findByPrincipalAndTenant(String subjectId,
                                                                    String principalName,
                                                                    String tenantId);

    /**
     * 撤销主体对客户端的授权同意。
     * <p>实现应同时失效该主体在该客户端下仍存在的授权码、访问令牌和刷新令牌。</p>
     *
     * @param subjectId          稳定用户主体标识
     * @param principalName      协议遗留 principal（通常为登录名）
     * @param tenantId           租户标识
     * @param registeredClientId 客户端标识
     * @return 找到并撤销有效授权时返回 true
     */
    boolean revoke(String subjectId, String principalName, String tenantId, String registeredClientId);

    /**
     * 撤销主体在租户内仍有效的全部客户端授权同意。
     *
     * @param subjectId     稳定用户主体标识
     * @param principalName 协议遗留 principal（通常为登录名）
     * @param tenantId      租户标识
     * @return 实际找到并撤销的有效授权数量
     */
    int revokeAll(String subjectId, String principalName, String tenantId);
}
