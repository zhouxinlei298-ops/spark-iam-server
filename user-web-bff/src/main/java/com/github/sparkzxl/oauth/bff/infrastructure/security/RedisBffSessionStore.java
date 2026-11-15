package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.oauth.bff.domain.model.BffLoginContext;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.core.observability.IamEventCategory;
import com.github.sparkzxl.iam.core.observability.IamEventResult;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEvents;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationSession;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistrationRepository;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.github.sparkzxl.oauth.bff.domain.policy.BffObservabilityOperation;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/**
 * RedisBFF会话存储。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
public final class RedisBffSessionStore implements BffSessionStore {

    private static final String AUTHORIZATION_PREFIX = OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:authorization:";
    private static final String RETURN_TO_PREFIX = OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:return-to:";
    private static final String RECOVERY_ATTEMPT_PREFIX =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:recovery-attempt:";
    private static final String SESSION_PREFIX = OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:session:";
    private static final String REFRESH_LOCK_PREFIX = OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:refresh-lock:";
    private static final String SUBJECT_SESSIONS_PREFIX = OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:user-sessions:";
    private static final DefaultRedisScript<String> GET_AND_DELETE = new DefaultRedisScript<>(
            "local v=redis.call('GET',KEYS[1]); if v~=false then redis.call('DEL',KEYS[1]) end; return v",
            String.class);
    private static final DefaultRedisScript<Long> UPDATE_SESSION = new DefaultRedisScript<>(
            "if redis.call('EXISTS',KEYS[1]) == 0 then return 0 end; "
                    + "redis.call('SET',KEYS[1],ARGV[1],'PX',ARGV[2]); return 1", Long.class);
    private static final DefaultRedisScript<Long> UPDATE_SESSION_IF_MATCH = new DefaultRedisScript<>(
            "if redis.call('GET',KEYS[1]) ~= ARGV[1] then return 0 end; "
                    + "redis.call('SET',KEYS[1],ARGV[2],'PX',ARGV[3]); return 1", Long.class);
    /**
     * 单键 compare-DEL-返回旧值脚本：仅操作会话键一个 key，天然 Redis Cluster 安全。
     *
     * <p>主体索引 SREM 由 Java 侧按脚本返回的旧 payload 维护（镜像 {@link #removeSession} 惯用法）；
     * SREM 缺失由 {@link #findSessionsBySubject} 的 stale-member 清理兜底。</p>
     */
    private static final DefaultRedisScript<String> REMOVE_IF_MATCH = new DefaultRedisScript<>(
            "local v=redis.call('GET',KEYS[1]); if v~=ARGV[1] then return false; end; "
                    + "redis.call('DEL',KEYS[1]); return v", String.class);

    private static final DefaultRedisScript<Long> RELEASE_LOCK = new DefaultRedisScript<>(
            "if redis.call('GET',KEYS[1]) == ARGV[1] then return redis.call('DEL',KEYS[1]) else return 0 end",
            Long.class);

    private final RedisOps redisOps;
    private final ObjectMapper objectMapper;
    private final OAuth2ClientRegistrationRepository registrationRepository;
    private IamObservabilityEventListener observabilityListener = IamObservabilityEventListener.NO_OP;

    /**
     * RedisBffSessionStore构造器。
     *
     * @param redisOps               redisOps参数
     * @param objectMapper           objectMapper参数
     * @param registrationRepository 注册Repository参数
     */
    public RedisBffSessionStore(RedisOps redisOps, ObjectMapper objectMapper,
                                OAuth2ClientRegistrationRepository registrationRepository) {
        this.redisOps = redisOps;
        this.objectMapper = objectMapper;
        this.registrationRepository = registrationRepository;
    }

    /**
     * RedisBffSessionStore构造器。
     *
     * @param redisOps               redisOps参数
     * @param objectMapper           objectMapper参数
     * @param registrationRepository 注册Repository参数
     * @param observabilityListener  observability监听器参数
     */
    public RedisBffSessionStore(RedisOps redisOps, ObjectMapper objectMapper,
                                OAuth2ClientRegistrationRepository registrationRepository,
                                IamObservabilityEventListener observabilityListener) {
        this(redisOps, objectMapper, registrationRepository);
        this.observabilityListener = observabilityListener == null
                ? IamObservabilityEventListener.NO_OP : observabilityListener;
    }

    /**
     * 设置Observability监听器。
     *
     * @param listener 监听器参数
     */
    public void setObservabilityListener(IamObservabilityEventListener listener) {
        this.observabilityListener = listener == null ? IamObservabilityEventListener.NO_OP : listener;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void save(OAuth2AuthorizationSession session) {
        Duration ttl = ttl(session.expiresAt());
        AuthorizationPayload payload = AuthorizationPayload.from(session);
        write(AUTHORIZATION_PREFIX + session.state(), payload, ttl);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<OAuth2AuthorizationSession> consume(String state) {
        AuthorizationPayload payload = readAndDelete(AUTHORIZATION_PREFIX + state, AuthorizationPayload.class);
        if (payload == null || payload.expiresAt == null || !payload.expiresAt.isAfter(Instant.now())) {
            return Optional.empty();
        }
        Optional<OAuth2ClientRegistration> registration =
                registrationRepository.findByRegistrationId(payload.registrationId);
        return registration.map(oAuth2ClientRegistration -> new OAuth2AuthorizationSession(state, oAuth2ClientRegistration, URI.create(payload.redirectUri),
                payload.scopes, payload.codeVerifier, payload.nonce, payload.attributes, payload.expiresAt));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveLoginContext(String state, BffLoginContext context, Duration ttl) {
        write(RETURN_TO_PREFIX + state, new ReturnToPayload(context), ttl);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<BffLoginContext> consumeLoginContext(String state) {
        ReturnToPayload payload = readAndDelete(RETURN_TO_PREFIX + state, ReturnToPayload.class);
        if (payload == null || payload.returnTo == null) {
            return Optional.empty();
        }
        String prompt = payload.prompt == null || payload.prompt.isEmpty() ? null : payload.prompt;
        return Optional.of(new BffLoginContext(payload.returnTo,
                payload.prompt == null ? "login" : prompt));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveRecoveryAttempt(String state, Duration ttl) {
        if (state != null) {
            write(RECOVERY_ATTEMPT_PREFIX + state, new RecoveryAttemptPayload(true), ttl);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isRecoveryAttempt(String state) {
        if (state == null) {
            return false;
        }
        RecoveryAttemptPayload payload = read(RECOVERY_ATTEMPT_PREFIX + state, RecoveryAttemptPayload.class);
        return payload != null && payload.used;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveSession(BffSession session) {
        write(SESSION_PREFIX + session.sessionId(), SessionPayload.from(session), ttl(session.expiresAt()));
        addToSubjectIndex(session);
    }

    /**
     * {@inheritDoc}
     */
    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateSession(BffSession session) {
        if (session == null || !session.isSessionActive(Instant.now())) {
            return false;
        }
        try {
            Long updated = redisOps.getStringRedisTemplate().execute(UPDATE_SESSION,
                    Collections.singletonList(SESSION_PREFIX + session.sessionId()),
                    objectMapper.writeValueAsString(SessionPayload.from(session)),
                    String.valueOf(ttl(session.expiresAt()).toMillis()));
            return Long.valueOf(1L).equals(updated);
        } catch (Exception failure) {
            throw new IllegalStateException("Unable to update BFF session", failure);
        }
    }

    @Override
    public boolean updateSessionIfSame(BffSession expected, BffSession replacement) {
        if (expected == null || replacement == null || expected.sessionId() == null
                || !expected.sessionId().equals(replacement.sessionId())
                || !replacement.isSessionActive(Instant.now())) {
            return false;
        }
        try {
            Long updated = redisOps.getStringRedisTemplate().execute(UPDATE_SESSION_IF_MATCH,
                    Collections.singletonList(SESSION_PREFIX + expected.sessionId()),
                    objectMapper.writeValueAsString(SessionPayload.from(expected)),
                    objectMapper.writeValueAsString(SessionPayload.from(replacement)),
                    String.valueOf(ttl(replacement.expiresAt()).toMillis()));
            return Long.valueOf(1L).equals(updated);
        } catch (Exception failure) {
            throw new IllegalStateException("Unable to conditionally update BFF session", failure);
        }
    }

    @Override
    public Optional<BffSession> findSession(String sessionId) {
        SessionPayload payload = read(SESSION_PREFIX + sessionId, SessionPayload.class);
        if (payload == null) {
            return Optional.empty();
        }
        BffSession session = payload.toSession(sessionId);
        if (session == null || !session.isSessionActive(Instant.now())) {
            removeSession(sessionId);
            return Optional.empty();
        }
        return Optional.of(session);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<BffSession> findSessionsBySubject(String subject) {
        if (subject == null || subject.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String indexKey = SUBJECT_SESSIONS_PREFIX + subject;
        Set<String> sessionIds = members(indexKey);
        if (sessionIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<BffSession> liveSessions = new ArrayList<>();
        for (String sessionId : sessionIds) {
            Optional<BffSession> session = findSession(sessionId);
            if (session.isPresent()) {
                liveSessions.add(session.get());
            } else {
                redisOps.getStringRedisTemplate().opsForSet().remove(indexKey, sessionId);
            }
        }
        // 主体名下已无活跃会话时清掉索引键，避免为注销用户留下永久空集合。
        if (liveSessions.isEmpty()) {
            redisOps.del(indexKey);
        }
        return liveSessions;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeSession(String sessionId) {
        if (sessionId == null) {
            return;
        }
        SessionPayload payload = read(SESSION_PREFIX + sessionId, SessionPayload.class);
        redisOps.del(SESSION_PREFIX + sessionId);
        removeFromSubjectIndex(payload, sessionId);
    }

    /**
     * 按会话 payload 内的主体清理索引成员（镜像既有惯用法，不信任调用方传入的 subject）；
     * payload 缺失或反序列化失败时跳过，残留成员由 {@link #findSessionsBySubject} 清理兜底。
     */
    private void removeFromSubjectIndex(SessionPayload payload, String sessionId) {
        if (payload == null || payload.identity == null || payload.identity.principal() == null
                || payload.identity.principal().subject() == null) {
            return;
        }
        String indexKey = SUBJECT_SESSIONS_PREFIX + payload.identity.principal().subject();
        redisOps.getStringRedisTemplate().opsForSet().remove(indexKey, sessionId);
    }

    @Override
    public boolean removeSessionIfSame(BffSession expected) {
        if (expected == null || expected.sessionId() == null) {
            return false;
        }
        try {
            String payload = objectMapper.writeValueAsString(SessionPayload.from(expected));
            String removed = redisOps.getStringRedisTemplate().execute(REMOVE_IF_MATCH,
                    Collections.singletonList(SESSION_PREFIX + expected.sessionId()), payload);
            if (removed == null) {
                return false;
            }
            removeFromSubjectIndex(deserialize(removed, SessionPayload.class), expected.sessionId());
            return true;
        } catch (Exception failure) {
            throw new IllegalStateException("Unable to conditionally remove BFF session", failure);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean touchSession(String sessionId, Instant newExpiresAt) {
        if (sessionId == null || newExpiresAt == null || !newExpiresAt.isAfter(Instant.now())) {
            return false;
        }
        SessionPayload payload = read(SESSION_PREFIX + sessionId, SessionPayload.class);
        if (payload == null || payload.identity == null || payload.identity.principal() == null) {
            return false;
        }
        payload.expiresAt = newExpiresAt;
        BffSession expected = payload.toSession(sessionId);
        return expected != null && updateSessionIfSame(expected, expected.withExpiresAt(newExpiresAt));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean tryAcquireRefreshLock(String sessionId, String lockValue, Duration ttl) {
        if (sessionId == null || lockValue == null || ttl == null || ttl.isNegative() || ttl.isZero()) {
            return false;
        }
        Boolean acquired = redisOps.getStringRedisTemplate().opsForValue().setIfAbsent(
                REFRESH_LOCK_PREFIX + sessionId, lockValue, ttl);
        return Boolean.TRUE.equals(acquired);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void releaseRefreshLock(String sessionId, String lockValue) {
        if (sessionId != null && lockValue != null) {
            redisOps.getStringRedisTemplate().execute(RELEASE_LOCK,
                    Collections.singletonList(REFRESH_LOCK_PREFIX + sessionId), lockValue);
        }
    }

    private void addToSubjectIndex(BffSession session) {
        if (session.identity() == null || session.identity().principal() == null
                || session.identity().principal().subject() == null) {
            return;
        }
        String indexKey = SUBJECT_SESSIONS_PREFIX + session.identity().principal().subject();
        redisOps.getStringRedisTemplate().opsForSet().add(indexKey, session.sessionId());
    }

    private Set<String> members(String indexKey) {
        Set<String> members = redisOps.getStringRedisTemplate().opsForSet().members(indexKey);
        return members == null ? Collections.emptySet() : members;
    }

    private void write(String key, Object value, Duration ttl) {
        if (key == null || value == null || ttl == null || ttl.isNegative() || ttl.isZero()) {
            return;
        }
        try {
            redisOps.getStringRedisTemplate().opsForValue().set(key, objectMapper.writeValueAsString(value), ttl);
        } catch (Exception exception) {
            IamObservabilityEvents.publish(observabilityListener,
                    IamEventCategory.INFRASTRUCTURE, BffObservabilityOperation.BFF_SESSION_STORE_WRITE_ERROR.value(),
                    null, IamEventResult.FAILURE, "redis_write_error",
                    "Failed to persist BFF session data to Redis",
                    IamObservabilityEvents.attributes());
            throw new IllegalStateException("Unable to persist BFF session data", exception);
        }
    }

    private <T> T read(String key, Class<T> type) {
        return deserialize(redisOps.getStringRedisTemplate().opsForValue().get(key), type);
    }

    private <T> T readAndDelete(String key, Class<T> type) {
        String payload = redisOps.getStringRedisTemplate().execute(GET_AND_DELETE,
                Collections.singletonList(key));
        return deserialize(payload, type);
    }

    private <T> T deserialize(String payload, Class<T> type) {
        if (payload == null || payload.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(payload, type);
        } catch (Exception exception) {
            return null;
        }
    }

    private Duration ttl(Instant expiresAt) {
        Duration ttl = expiresAt == null ? Duration.ZERO : Duration.between(Instant.now(), expiresAt);
        return ttl.isNegative() || ttl.isZero() ? Duration.ofSeconds(1) : ttl;
    }

    /**
     * 授权Payload。
     *
     * @author zhouxinlei
     * @since 2026-08-17
     */
    public static final class AuthorizationPayload {
        public String registrationId;
        public String redirectUri;
        public Set<String> scopes = new LinkedHashSet<>();
        public String codeVerifier;
        /**
         * OIDC nonce；回调阶段必须从会话恢复，缺失会让运行期门禁以 oidc_missing_nonce 拒绝。
         */
        public String nonce;
        public Map<String, String> attributes = new LinkedHashMap<>();
        public Instant expiresAt;

        /**
         * AuthorizationPayload构造器。
         *
         */
        public AuthorizationPayload() {
        }

        static AuthorizationPayload from(OAuth2AuthorizationSession session) {
            AuthorizationPayload payload = new AuthorizationPayload();
            payload.registrationId = session.registration().registrationId();
            payload.redirectUri = session.redirectUri().toString();
            payload.scopes = new LinkedHashSet<>(session.scopes());
            payload.codeVerifier = session.codeVerifier();
            payload.nonce = session.nonce();
            payload.attributes = new LinkedHashMap<>(session.attributes());
            payload.expiresAt = session.expiresAt();
            return payload;
        }
    }

    /**
     * 返回目标载荷。
     *
     * @author zhouxinlei
     * @since 2026-08-17
     */
    public static final class ReturnToPayload {
        public String returnTo;
        /** 空字符串表示明确无 prompt；旧载荷缺字段时按 login 收紧恢复。 */
        public String prompt;

        /**
         * ReturnToPayload构造器。
         *
         */
        public ReturnToPayload() {
        }

        ReturnToPayload(BffLoginContext context) {
            this.returnTo = context.returnTo();
            this.prompt = context.prompt() == null ? "" : context.prompt();
        }
    }

    /**
     * 自动重启预算标记载荷。
     *
     * @author zhouxinlei
     * @since 2026-10-11
     */
    public static final class RecoveryAttemptPayload {
        /**
         * 是否已使用自动重启预算。
         */
        public boolean used;

        /**
         * RecoveryAttemptPayload构造器。
         */
        public RecoveryAttemptPayload() {
        }

        RecoveryAttemptPayload(boolean used) {
            this.used = used;
        }
    }

    /**
     * 会话Payload。
     *
     * @author zhouxinlei
     * @since 2026-08-17
     */
    public static final class SessionPayload {
        public AuthenticatedIdentity identity;
        public String registrationId;
        public String csrfToken;
        public String accessToken;
        public String refreshToken;
        public String tokenType;
        public Instant accessTokenExpiresAt;
        public Set<String> scopes = new LinkedHashSet<>();
        public Instant expiresAt;
        public String selectedTenantId;
        public String publicHandle;
        public Instant createdAt;
        public Instant lastAccessedAt;
        public String loginIpAddress;
        public String loginUserAgent;
        /** 服务端保存的 OIDC ID Token；仅存 Redis，不下发浏览器（标准 OIDC 退出 hint 来源）。 */
        public String idToken;

        /**
         * SessionPayload构造器。
         *
         */
        public SessionPayload() {
        }

        static SessionPayload from(BffSession session) {
            SessionPayload payload = new SessionPayload();
            payload.identity = session.identity();
            payload.registrationId = session.registrationId();
            payload.csrfToken = session.csrfToken();
            payload.accessToken = session.accessToken();
            payload.refreshToken = session.refreshToken();
            payload.tokenType = session.tokenType();
            payload.accessTokenExpiresAt = session.accessTokenExpiresAt();
            payload.scopes = new LinkedHashSet<>(session.scopes());
            payload.expiresAt = session.expiresAt();
            payload.selectedTenantId = session.selectedTenantId();
            payload.publicHandle = session.publicHandle();
            payload.createdAt = session.createdAt();
            payload.lastAccessedAt = session.lastAccessedAt();
            payload.loginIpAddress = session.loginIpAddress();
            payload.loginUserAgent = session.loginUserAgent();
            payload.idToken = session.idToken();
            return payload;
        }

        BffSession toSession(String sessionId) {
            if (identity == null || identity.principal() == null) {
                return null;
            }
            return new BffSession(sessionId, identity, registrationId, csrfToken, accessToken,
                    refreshToken, tokenType, accessTokenExpiresAt, scopes, expiresAt, selectedTenantId,
                    publicHandle, createdAt, lastAccessedAt, loginIpAddress, loginUserAgent)
                    .withIdToken(idToken);
        }
    }
}
