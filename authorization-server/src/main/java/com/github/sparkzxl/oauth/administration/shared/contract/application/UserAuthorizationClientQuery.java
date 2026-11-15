package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.List;
import java.util.Optional;

/**
 * 用户授权目标查询契约。
 *
 * <p>供授权运行时在展示用户已授权应用和撤销授权时获取最小客户端展示信息。
 * 常规授权目标查询必须只返回应用与客户端均启用且租户归属一致的记录；
 * 凭证撤销查询允许返回未删除的历史目标，但仍必须校验租户归属。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
public interface UserAuthorizationClientQuery {

    /**
     * 查询租户内可用的授权目标。
     *
     * @param tenantId 租户 ID
     * @return 授权目标快照列表
     */
    List<UserAuthorizationClientSnapshot> listActiveByTenantId(String tenantId);

    /**
     * 查询租户内可作为凭证撤销目标的客户端。
     *
     * <p>安全撤销必须覆盖已禁用但未删除的客户端，避免历史 refresh token
     * 因客户端状态变化而无法被清理。</p>
     *
     * @param tenantId 租户 ID
     * @return 凭证撤销目标快照列表
     */
    List<UserAuthorizationClientSnapshot> listCredentialRevocationTargetsByTenantId(String tenantId);

    /**
     * 按 OAuth client ID 查询可用授权目标。
     *
     * @param registeredClientId OAuth client ID
     * @return 授权目标快照
     */
    Optional<UserAuthorizationClientSnapshot> findByRegisteredClientId(String registeredClientId);
}
