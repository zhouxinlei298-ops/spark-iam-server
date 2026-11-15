package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import java.util.Objects;

/**
 * <p>
 * 已认证请求的受信主体快照。
 * </p>
 * <p>
 * 领域层只持有主体自身的最小信息，不依赖任何框架身份类型；框架身份到本快照的映射由宿主
 * infrastructure 适配器完成。租户、客户端与主体三者必须同时存在，否则调用方必须 fail-closed。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public final class AuthenticatedSubject {

    private final long userId;
    private final String tenantId;
    private final String clientId;
    private final String username;
    private final String displayName;

    /**
     * 创建受信主体快照。
     *
     * @param userId      用户 ID
     * @param tenantId    租户 ID
     * @param clientId    客户端 ID
     * @param username    用户名
     * @param displayName 显示名
     * @throws IllegalArgumentException 租户、客户端或用户 ID 缺失时抛出
     */
    public AuthenticatedSubject(long userId, String tenantId, String clientId, String username, String displayName) {
        if (userId <= 0) {
            throw new IllegalArgumentException("authenticated subject userId is required");
        }
        if (tenantId == null || tenantId.trim().isEmpty()) {
            throw new IllegalArgumentException("authenticated subject tenantId is required");
        }
        if (clientId == null || clientId.trim().isEmpty()) {
            throw new IllegalArgumentException("authenticated subject clientId is required");
        }
        this.userId = userId;
        this.tenantId = tenantId;
        this.clientId = clientId;
        this.username = username;
        this.displayName = displayName;
    }

    /**
     * 获取用户 ID。
     *
     * @return 用户 ID
     */
    public long userId() {
        return userId;
    }

    /**
     * 获取租户 ID。
     *
     * @return 租户 ID
     */
    public String tenantId() {
        return tenantId;
    }

    /**
     * 获取客户端 ID。
     *
     * @return 客户端 ID
     */
    public String clientId() {
        return clientId;
    }

    /**
     * 获取用户名，可能为空。
     *
     * @return 用户名
     */
    public String username() {
        return username;
    }

    /**
     * 获取显示名，可能为空。
     *
     * @return 显示名
     */
    public String displayName() {
        return displayName;
    }

    /**
     * 获取用于展示与绑定材料生成的账户名；缺失时回退为用户 ID。
     *
     * @return 非空账户名
     */
    public String accountName() {
        if (username != null && !username.trim().isEmpty()) {
            return username.trim();
        }
        return String.valueOf(userId);
    }

    /**
     * 获取用于展示的显示名；缺失时回退为账户名。
     *
     * @return 非空显示名
     */
    public String resolvedDisplayName() {
        if (displayName != null && !displayName.trim().isEmpty()) {
            return displayName.trim();
        }
        return accountName();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AuthenticatedSubject)) {
            return false;
        }
        AuthenticatedSubject that = (AuthenticatedSubject) other;
        return userId == that.userId && tenantId.equals(that.tenantId) && clientId.equals(that.clientId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return Objects.hash(userId, tenantId, clientId);
    }
}
