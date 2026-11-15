package com.github.sparkzxl.oauth.administration.shared.contract.token;

import java.io.Serializable;
import java.time.Instant;
import java.util.Set;

/**
 * 授权记录快照。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
public final class AuthorizationRecordSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String id;
    private final String registeredClientId;
    private final String principalName;
    private final String grantType;
    private final Set<String> authorizedScopes;
    private final Instant issuedAt;
    private final Instant accessTokenExpiresAt;
    private final boolean accessTokenInvalidated;
    private final boolean hasRefreshToken;
    private final String tokenFamilyId;

    /**
     * AuthorizationRecordSnapshot构造器。
     *
     * @param id                     主键ID
     * @param registeredClientId     registered客户端ID
     * @param principalName          主体名称参数
     * @param grantType              授权许可类型参数
     * @param authorizedScopes       authorized作用域参数
     * @param issuedAt               issued时间参数
     * @param accessTokenExpiresAt   访问令牌过期时间参数
     * @param accessTokenInvalidated 访问令牌Invalidated参数
     * @param hasRefreshToken        has刷新令牌参数
     * @param tokenFamilyId          令牌FamilyID
     */
    public AuthorizationRecordSnapshot(String id, String registeredClientId, String principalName,
                                       String grantType, Set<String> authorizedScopes, Instant issuedAt,
                                       Instant accessTokenExpiresAt, boolean accessTokenInvalidated,
                                       boolean hasRefreshToken, String tokenFamilyId) {
        this.id = id;
        this.registeredClientId = registeredClientId;
        this.principalName = principalName;
        this.grantType = grantType;
        this.authorizedScopes = authorizedScopes;
        this.issuedAt = issuedAt;
        this.accessTokenExpiresAt = accessTokenExpiresAt;
        this.accessTokenInvalidated = accessTokenInvalidated;
        this.hasRefreshToken = hasRefreshToken;
        this.tokenFamilyId = tokenFamilyId;
    }

    /**
     * 获取ID。
     *
     * @return 字符串结果
     */
    public String getId() {
        return id;
    }

    /**
     * 获取Registered客户端ID。
     *
     * @return 字符串结果
     */
    public String getRegisteredClientId() {
        return registeredClientId;
    }

    /**
     * 获取主体名称。
     *
     * @return 字符串结果
     */
    public String getPrincipalName() {
        return principalName;
    }

    /**
     * 获取授权许可类型。
     *
     * @return 字符串结果
     */
    public String getGrantType() {
        return grantType;
    }

    /**
     * 获取Authorized作用域。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public Set<String> getAuthorizedScopes() {
        return authorizedScopes;
    }

    /**
     * 获取Issued时间。
     *
     * @return 处理结果
     */
    public Instant getIssuedAt() {
        return issuedAt;
    }

    /**
     * 获取访问令牌过期时间。
     *
     * @return 处理结果
     */
    public Instant getAccessTokenExpiresAt() {
        return accessTokenExpiresAt;
    }

    /**
     * 判断访问令牌Invalidated。
     *
     * @return 是否成功
     */
    public boolean isAccessTokenInvalidated() {
        return accessTokenInvalidated;
    }

    /**
     * 判断Has刷新令牌。
     *
     * @return 是否成功
     */
    public boolean isHasRefreshToken() {
        return hasRefreshToken;
    }

    /**
     * 获取kenFamilyID。
     *
     * @return 字符串结果
     */
    public String getTokenFamilyId() {
        return tokenFamilyId;
    }
}
