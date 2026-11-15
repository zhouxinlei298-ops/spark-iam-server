package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationSession;
import com.github.sparkzxl.oauth.bff.domain.model.BffLoginContext;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * InMemoryBFF会话存储。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
public final class InMemoryBffSessionStore implements BffSessionStore {

    private final Map<String, OAuth2AuthorizationSession> authorizationSessions = new ConcurrentHashMap<>();
    private final Map<String, ExpiringValue<BffLoginContext>> returnTargets = new ConcurrentHashMap<>();
    private final Map<String, BffSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, ExpiringValue<String>> refreshLocks = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> subjectIndex = new ConcurrentHashMap<>();
    /**
     * 自动重启预算标记：state → 过期时间。
     */
    private final Map<String, Instant> recoveryAttempts = new ConcurrentHashMap<>();

    /**
     * {@inheritDoc}
     */
    @Override
    public void save(OAuth2AuthorizationSession session) {
        authorizationSessions.put(session.state(), session);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<OAuth2AuthorizationSession> consume(String state) {
        OAuth2AuthorizationSession session = state == null ? null : authorizationSessions.remove(state);
        if (session == null || session.expiresAt() == null || !session.expiresAt().isAfter(Instant.now())) {
            return Optional.empty();
        }
        return Optional.of(session);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveLoginContext(String state, BffLoginContext context, Duration ttl) {
        returnTargets.put(state, new ExpiringValue<>(context, Instant.now().plus(ttl)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<BffLoginContext> consumeLoginContext(String state) {
        ExpiringValue<BffLoginContext> value = state == null ? null : returnTargets.remove(state);
        return value == null || !value.expiresAt.isAfter(Instant.now())
                ? Optional.empty() : Optional.of(value.value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveRecoveryAttempt(String state, Duration ttl) {
        if (state != null) {
            recoveryAttempts.put(state, Instant.now().plus(ttl));
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isRecoveryAttempt(String state) {
        Instant expiresAt = state == null ? null : recoveryAttempts.get(state);
        if (expiresAt == null) {
            return false;
        }
        if (!expiresAt.isAfter(Instant.now())) {
            recoveryAttempts.remove(state);
            return false;
        }
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveSession(BffSession session) {
        sessions.put(session.sessionId(), session);
        subjectIndex.computeIfAbsent(session.subject(), key -> ConcurrentHashMap.newKeySet())
                .add(session.sessionId());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateSession(BffSession session) {
        return sessions.computeIfPresent(session.sessionId(), (key, current) ->
                current.isSessionActive(Instant.now()) ? session : null) != null;
    }

    @Override
    public boolean updateSessionIfSame(BffSession expected, BffSession replacement) {
        if (expected == null || replacement == null || expected.sessionId() == null
                || !expected.sessionId().equals(replacement.sessionId())) {
            return false;
        }
        return sessions.computeIfPresent(expected.sessionId(), (key, current) -> {
            if (!current.isSessionActive(Instant.now()) || !sameTokenState(current, expected)) {
                return current;
            }
            return replacement.isSessionActive(Instant.now()) ? replacement : current;
        }) == replacement;
    }

    @Override
    public Optional<BffSession> findSession(String sessionId) {
        BffSession session = sessionId == null ? null : sessions.get(sessionId);
        if (session == null || !session.isSessionActive(Instant.now())) {
            if (sessionId != null) {
                removeSession(sessionId);
            }
            return Optional.empty();
        }
        return Optional.of(session);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<BffSession> findSessionsBySubject(String subject) {
        if (subject == null) {
            return Collections.emptyList();
        }
        List<BffSession> liveSessions = new ArrayList<>();
        for (String sessionId : subjectIndex.getOrDefault(subject, Collections.emptySet())) {
            findSession(sessionId).ifPresent(liveSessions::add);
        }
        if (liveSessions.isEmpty()) {
            subjectIndex.remove(subject);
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
        BffSession session = sessions.remove(sessionId);
        if (session != null) {
            Set<String> indexed = subjectIndex.get(session.subject());
            if (indexed != null) {
                indexed.remove(sessionId);
                if (indexed.isEmpty()) {
                    subjectIndex.remove(session.subject(), indexed);
                }
            }
        }
    }

    @Override
    public boolean removeSessionIfSame(BffSession expected) {
        if (expected == null || expected.sessionId() == null) {
            return false;
        }
        BffSession current = sessions.get(expected.sessionId());
        if (current == null || !sameTokenState(current, expected)) {
            return false;
        }
        if (!sessions.remove(expected.sessionId(), current)) {
            return false;
        }
        Set<String> indexed = subjectIndex.get(current.subject());
        if (indexed != null) {
            indexed.remove(current.sessionId());
            if (indexed.isEmpty()) {
                subjectIndex.remove(current.subject(), indexed);
            }
        }
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean touchSession(String sessionId, Instant newExpiresAt) {
        if (sessionId == null || newExpiresAt == null || !newExpiresAt.isAfter(Instant.now())) {
            return false;
        }
        BffSession session = sessions.get(sessionId);
        if (session == null) {
            return false;
        }
        return sessions.replace(sessionId, session, session.withExpiresAt(newExpiresAt));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean tryAcquireRefreshLock(String sessionId, String lockValue, Duration ttl) {
        if (sessionId == null || lockValue == null || ttl == null || ttl.isZero() || ttl.isNegative()) {
            return false;
        }
        ExpiringValue<String> candidate = new ExpiringValue<>(lockValue, Instant.now().plus(ttl));
        while (true) {
            ExpiringValue<String> existing = refreshLocks.get(sessionId);
            if (existing != null && existing.expiresAt.isAfter(Instant.now())) {
                return false;
            }
            if (existing == null) {
                if (refreshLocks.putIfAbsent(sessionId, candidate) == null) {
                    return true;
                }
            } else if (refreshLocks.replace(sessionId, existing, candidate)) {
                return true;
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void releaseRefreshLock(String sessionId, String lockValue) {
        if (sessionId == null || lockValue == null) {
            return;
        }
        ExpiringValue<String> existing = refreshLocks.get(sessionId);
        if (existing != null && lockValue.equals(existing.value)) {
            refreshLocks.remove(sessionId, existing);
        }
    }

    /**
     * Expiring值。
     *
     * @author zhouxinlei
     * @since 2026-08-17
     */
    private static final class ExpiringValue<T> {
        private final T value;
        private final Instant expiresAt;

        private ExpiringValue(T value, Instant expiresAt) {
            this.value = value;
            this.expiresAt = expiresAt;
        }
    }
}
