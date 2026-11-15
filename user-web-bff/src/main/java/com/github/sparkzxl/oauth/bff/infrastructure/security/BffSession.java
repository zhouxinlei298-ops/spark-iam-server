package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenResponse;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Web BFF 服务端会话状态
 *
 * <p>回调阶段捕获的 OIDC 身份是认证主体的唯一来源；OAuth 令牌 Scope 与所选管理租户
 * 语义不同，作为会话状态分别保留。</p>
 *
 * <p>会话安全元数据（不透明 publicHandle、生命周期时间戳、登录客户端证据）只在服务端
 * 登录时采集一次。原始 IP 与 User-Agent 不出存储，对外只允许暴露
 * {@code BffClientDeviceInfo} 产出的脱敏投影。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
public final class BffSession {

    private final String sessionId;
    private final AuthenticatedIdentity identity;
    private final String registrationId;
    private final String csrfToken;
    private final String accessToken;
    private final String refreshToken;
    private final String tokenType;
    private final Instant accessTokenExpiresAt;
    private final Set<String> scopes;
    private final Instant expiresAt;
    private final String selectedTenantId;
    private final String publicHandle;
    private final Instant createdAt;
    private final Instant lastAccessedAt;
    private final String loginIpAddress;
    private final String loginUserAgent;
    /**
     * OIDC ID Token；只保存在 BFF 服务端会话，用于构造标准 RP-Initiated Logout 的 id_token_hint。
     * 不返回前端、不写日志、不进入浏览器存储。
     */
    private final String idToken;

    /**
     * BffSession构造器。
     *
     * @param sessionId            会话ID
     * @param identity             身份参数
     * @param registrationId       注册ID
     * @param csrfToken            csrf令牌参数
     * @param accessToken          访问令牌参数
     * @param refreshToken         刷新令牌参数
     * @param tokenType            令牌类型参数
     * @param accessTokenExpiresAt 访问令牌过期时间参数
     * @param scopes               作用域参数
     * @param expiresAt            过期时间参数
     * @param selectedTenantId     selected租户ID
     */
    public BffSession(String sessionId, AuthenticatedIdentity identity, String registrationId, String csrfToken,
                      String accessToken, String refreshToken, String tokenType,
                      Instant accessTokenExpiresAt, Set<String> scopes, Instant expiresAt,
                      String selectedTenantId) {
        this(sessionId, identity, registrationId, csrfToken, accessToken, refreshToken, tokenType,
                accessTokenExpiresAt, scopes, expiresAt, selectedTenantId, null, null, null, null, null);
    }

    /**
     * BffSession构造器。
     *
     * @param sessionId            会话ID
     * @param identity             身份参数
     * @param registrationId       注册ID
     * @param csrfToken            csrf令牌参数
     * @param accessToken          访问令牌参数
     * @param refreshToken         刷新令牌参数
     * @param tokenType            令牌类型参数
     * @param accessTokenExpiresAt 访问令牌过期时间参数
     * @param scopes               作用域参数
     * @param expiresAt            过期时间参数
     * @param selectedTenantId     selected租户ID
     * @param publicHandle         公开处理参数
     * @param createdAt            创建时间
     * @param lastAccessedAt       最近Accessed时间参数
     * @param loginIpAddress       登录Ip地址参数
     * @param loginUserAgent       登录用户Agent参数
     */
    public BffSession(String sessionId, AuthenticatedIdentity identity, String registrationId, String csrfToken,
                      String accessToken, String refreshToken, String tokenType,
                      Instant accessTokenExpiresAt, Set<String> scopes, Instant expiresAt,
                      String selectedTenantId, String publicHandle, Instant createdAt, Instant lastAccessedAt,
                      String loginIpAddress, String loginUserAgent) {
        this(sessionId, identity, registrationId, csrfToken, accessToken, refreshToken, tokenType,
                accessTokenExpiresAt, scopes, expiresAt, selectedTenantId, publicHandle, createdAt,
                lastAccessedAt, loginIpAddress, loginUserAgent, null);
    }

    private BffSession(String sessionId, AuthenticatedIdentity identity, String registrationId, String csrfToken,
                       String accessToken, String refreshToken, String tokenType,
                       Instant accessTokenExpiresAt, Set<String> scopes, Instant expiresAt,
                       String selectedTenantId, String publicHandle, Instant createdAt, Instant lastAccessedAt,
                       String loginIpAddress, String loginUserAgent, String idToken) {
        if (identity == null || identity.principal() == null
                || identity.principal().subject() == null || identity.principal().subject().trim().isEmpty()) {
            throw new IllegalArgumentException("authenticated identity with subject is required");
        }
        this.sessionId = sessionId;
        this.identity = identity;
        this.registrationId = registrationId;
        this.csrfToken = csrfToken;
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.tokenType = tokenType;
        this.accessTokenExpiresAt = accessTokenExpiresAt;
        this.scopes = scopes == null ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(scopes));
        this.expiresAt = expiresAt;
        this.selectedTenantId = selectedTenantId;
        this.publicHandle = publicHandle;
        this.createdAt = createdAt;
        this.lastAccessedAt = lastAccessedAt;
        this.loginIpAddress = loginIpAddress;
        this.loginUserAgent = loginUserAgent;
        this.idToken = idToken;
    }

    /**
     * 从。
     *
     * @param sessionId        会话ID
     * @param identity         身份参数
     * @param registrationId   注册ID
     * @param csrfToken        csrf令牌参数
     * @param token            令牌参数
     * @param expiresAt        过期时间参数
     * @param selectedTenantId selected租户ID
     * @return 处理结果
     */
    public static BffSession from(String sessionId, AuthenticatedIdentity identity, String registrationId,
                                  String csrfToken, OAuth2TokenResponse token, Instant expiresAt,
                                  String selectedTenantId) {
        return from(sessionId, identity, registrationId, csrfToken, token, expiresAt, selectedTenantId,
                null, null, null, null, null, null);
    }

    /**
     * 从。
     *
     * @param sessionId        会话ID
     * @param identity         身份参数
     * @param registrationId   注册ID
     * @param csrfToken        csrf令牌参数
     * @param token            令牌参数
     * @param expiresAt        过期时间参数
     * @param selectedTenantId selected租户ID
     * @param publicHandle     公开处理参数
     * @param createdAt        创建时间
     * @param lastAccessedAt   最近Accessed时间参数
     * @param loginIpAddress   登录Ip地址参数
     * @param loginUserAgent   登录用户Agent参数
     * @return 处理结果
     */
    public static BffSession from(String sessionId, AuthenticatedIdentity identity, String registrationId,
                                  String csrfToken, OAuth2TokenResponse token, Instant expiresAt,
                                  String selectedTenantId, String publicHandle, Instant createdAt,
                                  Instant lastAccessedAt, String loginIpAddress, String loginUserAgent) {
        return from(sessionId, identity, registrationId, csrfToken, token, expiresAt, selectedTenantId,
                publicHandle, createdAt, lastAccessedAt, loginIpAddress, loginUserAgent, null);
    }

    /**
     * 创建携带服务端 ID Token 的会话。
     *
     * @param sessionId        会话ID
     * @param identity         身份参数
     * @param registrationId   注册ID
     * @param csrfToken        csrf令牌参数
     * @param token            令牌参数
     * @param expiresAt        过期时间参数
     * @param selectedTenantId selected租户ID
     * @param publicHandle     公开处理参数
     * @param createdAt        创建时间
     * @param lastAccessedAt   最近Accessed时间参数
     * @param loginIpAddress   登录Ip地址参数
     * @param loginUserAgent   登录用户Agent参数
     * @param idToken          OIDC ID Token，可为 null
     * @return 处理结果
     */
    public static BffSession from(String sessionId, AuthenticatedIdentity identity, String registrationId,
                                  String csrfToken, OAuth2TokenResponse token, Instant expiresAt,
                                  String selectedTenantId, String publicHandle, Instant createdAt,
                                  Instant lastAccessedAt, String loginIpAddress, String loginUserAgent,
                                  String idToken) {
        if (token == null) {
            throw new IllegalArgumentException("token response is required");
        }
        return new BffSession(sessionId, identity, registrationId, csrfToken,
                token.accessToken(), token.refreshToken(), token.tokenType(), token.expiresAt(),
                token.scopes(), expiresAt, selectedTenantId, publicHandle, createdAt, lastAccessedAt,
                loginIpAddress, loginUserAgent, idToken);
    }

    /**
     * 会话ID。
     *
     * @return 字符串结果
     */
    public String sessionId() {
        return sessionId;
    }

    /**
     * 身份。
     *
     * @return 处理结果
     */
    public AuthenticatedIdentity identity() {
        return identity;
    }

    /**
     * 会话所属的认证主体
     *
     * @return 主体标识，是会话管理按主体隔离的锚点
     */
    public String subject() {
        return identity.principal().subject();
    }

    /**
     * 注册ID。
     *
     * @return 字符串结果
     */
    public String registrationId() {
        return registrationId;
    }

    /**
     * csrf令牌。
     *
     * @return 字符串结果
     */
    public String csrfToken() {
        return csrfToken;
    }

    /**
     * 访问令牌。
     *
     * @return 字符串结果
     */
    public String accessToken() {
        return accessToken;
    }

    /**
     * 刷新ken。
     *
     * @return 字符串结果
     */
    public String refreshToken() {
        return refreshToken;
    }

    /**
     * 转换为ken类型。
     *
     * @return 字符串结果
     */
    public String tokenType() {
        return tokenType;
    }

    /**
     * 访问令牌过期时间。
     *
     * @return 处理结果
     */
    public Instant accessTokenExpiresAt() {
        return accessTokenExpiresAt;
    }

    /**
     * 作用域。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public Set<String> scopes() {
        return scopes;
    }

    /**
     * 过期时间。
     *
     * @return 处理结果
     */
    public Instant expiresAt() {
        return expiresAt;
    }

    /**
     * 查询ed租户ID。
     *
     * @return 字符串结果
     */
    public String selectedTenantId() {
        return selectedTenantId;
    }


    /**
     * 会话管理对外暴露的不透明句柄
     *
     * <p>不等于服务端 sessionId 且不可预测；在主体作用域之外无法解析回任何会话。</p>
     *
     * @return 不透明公开句柄；存量会话可能为 null
     */
    public String publicHandle() {
        return publicHandle;
    }

    /**
     * 会话创建时间
     *
     * @return 创建时间；存量会话在补齐元数据前可能为 null
     */
    public Instant createdAt() {
        return createdAt;
    }

    /**
     * 会话最近访问时间
     *
     * <p>当前在会话创建与存量会话补齐元数据时写入。</p>
     *
     * @return 最近访问时间；存量会话在补齐元数据前可能为 null
     */
    public Instant lastAccessedAt() {
        return lastAccessedAt;
    }

    /**
     * 登录时采集的原始客户端 IP，展示前必须经 {@code BffClientDeviceInfo} 脱敏
     *
     * @return 原始 IP；未采集时返回 null
     */
    public String loginIpAddress() {
        return loginIpAddress;
    }

    /**
     * 登录时采集的原始 User-Agent，展示前必须归约为粗粒度设备事实
     *
     * @return 原始 User-Agent；未采集时返回 null
     */
    public String loginUserAgent() {
        return loginUserAgent;
    }

    /**
     * 是否已具备会话安全管理元数据
     *
     * @return publicHandle 非空时返回 true
     */
    public boolean hasPublicHandle() {
        return publicHandle != null && !publicHandle.trim().isEmpty();
    }

    /**
     * withSelected租户ID。
     *
     * @param selectedTenantId selected租户ID
     * @return 处理结果
     */
    public BffSession withSelectedTenantId(String selectedTenantId) {
        return new BffSession(sessionId, identity, registrationId, csrfToken, accessToken, refreshToken,
                tokenType, accessTokenExpiresAt, scopes, expiresAt, selectedTenantId,
                publicHandle, createdAt, lastAccessedAt, loginIpAddress, loginUserAgent, idToken);
    }

    /**
     * with过期时间。
     *
     * @param nextExpiresAt next过期时间参数
     * @return 处理结果
     */
    public BffSession withExpiresAt(Instant nextExpiresAt) {
        if (nextExpiresAt == null) {
            throw new IllegalArgumentException("nextExpiresAt must not be null");
        }
        return new BffSession(sessionId, identity, registrationId, csrfToken, accessToken, refreshToken,
                tokenType, accessTokenExpiresAt, scopes, nextExpiresAt, selectedTenantId,
                publicHandle, createdAt, lastAccessedAt, loginIpAddress, loginUserAgent, idToken);
    }

    /**
     * with令牌响应。
     *
     * @param tokenResponse 令牌响应参数
     * @return 处理结果
     */
    public BffSession withTokenResponse(OAuth2TokenResponse tokenResponse) {
        if (tokenResponse == null) {
            throw new IllegalArgumentException("tokenResponse must not be null");
        }
        String nextRefreshToken = hasText(tokenResponse.refreshToken()) ? tokenResponse.refreshToken() : refreshToken;
        Set<String> nextScopes = tokenResponse.scopes().isEmpty() ? scopes : tokenResponse.scopes();
        String nextTokenType = hasText(tokenResponse.tokenType()) ? tokenResponse.tokenType() : tokenType;
        // 刷新响应携带新 ID Token 时更新服务端副本（sid 不变），否则保留原值供退出使用。
        Object refreshedIdToken = tokenResponse.additionalClaims()
                .get(com.github.sparkzxl.iam.oidc.client.OidcParameterNames.ID_TOKEN);
        String nextIdToken = refreshedIdToken instanceof String && hasText((String) refreshedIdToken)
                ? (String) refreshedIdToken : idToken;
        return new BffSession(sessionId, identity, registrationId, csrfToken, tokenResponse.accessToken(),
                nextRefreshToken, nextTokenType, tokenResponse.expiresAt(), nextScopes, expiresAt,
                selectedTenantId, publicHandle, createdAt, lastAccessedAt, loginIpAddress, loginUserAgent,
                nextIdToken);
    }

    /**
     * 为存量会话补齐会话安全元数据
     *
     * <p>用于功能上线前创建、缺少该数据的会话（滚动升级路径），补齐后的副本由调用方回写存储。</p>
     *
     * @param publicHandle   不透明公开句柄，必填
     * @param createdAt      会话创建时间（存量会话以补齐时间兜底）
     * @param lastAccessedAt 最近访问时间
     * @param loginIpAddress 登录客户端 IP 原始值
     * @param loginUserAgent 登录 User-Agent 原始值
     * @return 携带完整安全元数据的新会话
     */
    public BffSession withSessionSecurityMetadata(String publicHandle, Instant createdAt, Instant lastAccessedAt,
                                                  String loginIpAddress, String loginUserAgent) {
        if (publicHandle == null || publicHandle.trim().isEmpty()) {
            throw new IllegalArgumentException("publicHandle must not be blank");
        }
        return new BffSession(sessionId, identity, registrationId, csrfToken, accessToken, refreshToken,
                tokenType, accessTokenExpiresAt, scopes, expiresAt, selectedTenantId,
                publicHandle, createdAt, lastAccessedAt, loginIpAddress, loginUserAgent, idToken);
    }

    /**
     * 更新最近访问时间
     *
     * @param lastAccessedAt 新的最近访问时间
     * @return 携带新时间戳的新会话
     */
    public BffSession withLastAccessedAt(Instant lastAccessedAt) {
        return new BffSession(sessionId, identity, registrationId, csrfToken, accessToken, refreshToken,
                tokenType, accessTokenExpiresAt, scopes, expiresAt, selectedTenantId,
                publicHandle, createdAt, lastAccessedAt, loginIpAddress, loginUserAgent, idToken);
    }

    /**
     * 判断会话激活。
     *
     * @param now now参数
     * @return 是否成功
     */
    public boolean isSessionActive(Instant now) {
        return now != null && expiresAt != null && expiresAt.isAfter(now);
    }

    /**
     * 判断访问令牌激活。
     *
     * @param now now参数
     * @return 是否成功
     */
    public boolean isAccessTokenActive(Instant now) {
        return now != null && accessTokenExpiresAt != null && accessTokenExpiresAt.isAfter(now);
    }

    /**
     * 判断激活。
     *
     * @param now now参数
     * @return 是否成功
     */
    public boolean isActive(Instant now) {
        return isSessionActive(now) && isAccessTokenActive(now);
    }

    /**
     * 服务端保存的 OIDC ID Token。
     *
     * @return ID Token；历史会话或未请求 openid 时可能为 null
     */
    public String idToken() {
        return idToken;
    }

    /**
     * 写入服务端 ID Token（刷新响应携带新 ID Token 时使用）。
     *
     * @param nextIdToken 新的 ID Token；为空白时保留原值
     * @return 携带新 ID Token 的新会话
     */
    public BffSession withIdToken(String nextIdToken) {
        return new BffSession(sessionId, identity, registrationId, csrfToken, accessToken, refreshToken,
                tokenType, accessTokenExpiresAt, scopes, expiresAt, selectedTenantId,
                publicHandle, createdAt, lastAccessedAt, loginIpAddress, loginUserAgent,
                hasText(nextIdToken) ? nextIdToken : idToken);
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
