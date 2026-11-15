package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * InMemoryBFF会话存储测试。
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
class InMemoryBffSessionStoreTest {

    private InMemoryBffSessionStore store;

    @BeforeEach
    void setUp() {
        store = new InMemoryBffSessionStore();
    }

    @Test
    void loginContextIsSingleUseAndExpiresWithState() {
        store.saveLoginContext("live", new com.github.sparkzxl.oauth.bff.domain.model.BffLoginContext("/users", "login"),
                java.time.Duration.ofMinutes(10));
        assertEquals("login", store.consumeLoginContext("live").get().prompt());
        assertTrue(!store.consumeLoginContext("live").isPresent());
        store.saveLoginContext("expired", new com.github.sparkzxl.oauth.bff.domain.model.BffLoginContext("/users", "consent"),
                java.time.Duration.ofSeconds(-1));
        assertTrue(!store.consumeLoginContext("expired").isPresent());
    }

    @Test
    void sessionsAreIndexedBySubjectAndOnlyVisibleToTheirOwner() {
        store.saveSession(session("session-a", "sub-1", "handle-a", Instant.now().plusSeconds(300)));
        store.saveSession(session("session-b", "sub-2", "handle-b", Instant.now().plusSeconds(300)));

        List<BffSession> ownSessions = store.findSessionsBySubject("sub-1");

        assertEquals(1, ownSessions.size());
        assertEquals("session-a", ownSessions.get(0).sessionId());
        assertTrue(store.findSessionsBySubject("sub-2").stream()
                .noneMatch(session -> session.sessionId().equals("session-a")));
    }

    @Test
    void expiredSessionsDropOutOfSubjectListingAndIndex() {
        store.saveSession(session("session-a", "sub-1", "handle-a", Instant.now().minusSeconds(1)));
        store.saveSession(session("session-b", "sub-1", "handle-b", Instant.now().plusSeconds(300)));

        List<BffSession> sessions = store.findSessionsBySubject("sub-1");

        assertEquals(1, sessions.size());
        assertEquals("session-b", sessions.get(0).sessionId());
        // 过期会话被读取路径清理后，再次查询同样为干净结果。
        assertEquals(1, store.findSessionsBySubject("sub-1").size());
    }

    @Test
    void removingSessionAlsoDetachesItFromTheSubjectIndex() {
        store.saveSession(session("session-a", "sub-1", "handle-a", Instant.now().plusSeconds(300)));

        store.removeSession("session-a");

        assertTrue(store.findSessionsBySubject("sub-1").isEmpty());
    }

    @Test
    void blankOrUnknownSubjectYieldsEmptyListing() {
        assertTrue(store.findSessionsBySubject(null).isEmpty());
        assertTrue(store.findSessionsBySubject("").isEmpty());
        assertTrue(store.findSessionsBySubject("nobody").isEmpty());
    }

    @Test
    void staleFailureCannotDeleteNewerRefreshGeneration() {
        BffSession original = session("session-a", "sub-1", "handle-a", Instant.now().plusSeconds(300));
        BffSession refreshed = original.withTokenResponse(new com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenResponse(
                "new-access", "new-refresh", "Bearer", Instant.now().plusSeconds(300),
                Collections.emptySet(), Collections.emptyMap()));
        store.saveSession(original);
        assertTrue(store.updateSession(refreshed));

        assertTrue(!store.removeSessionIfSame(original));
        assertTrue(store.findSession(original.sessionId()).isPresent());
    }

    @Test
    void staleTenantUpdateCannotOverwriteNewerRefreshGeneration() {
        BffSession original = session("session-a", "sub-1", "handle-a", Instant.now().plusSeconds(300));
        BffSession refreshed = original.withTokenResponse(new com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenResponse(
                "new-access", "new-refresh", "Bearer", Instant.now().plusSeconds(300),
                Collections.emptySet(), Collections.emptyMap()));
        BffSession staleTenantChange = original.withSelectedTenantId("tenant-2");
        store.saveSession(original);
        assertTrue(store.updateSession(refreshed));

        assertFalse(store.updateSessionIfSame(original, staleTenantChange));
        assertEquals("new-access", store.findSession(original.sessionId()).get().accessToken());
    }

    @Test
    void staleTouchCannotOverwriteNewerRefreshGeneration() {
        BffSession original = session("session-a", "sub-1", "handle-a", Instant.now().plusSeconds(300));
        BffSession refreshed = original.withTokenResponse(new com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenResponse(
                "new-access", "new-refresh", "Bearer", Instant.now().plusSeconds(300),
                Collections.emptySet(), Collections.emptyMap()));
        store.saveSession(original);
        assertTrue(store.updateSession(refreshed));

        assertFalse(store.updateSessionIfSame(original, original.withExpiresAt(Instant.now().plusSeconds(600))));
        assertEquals("new-access", store.findSession(original.sessionId()).get().accessToken());
    }

    private BffSession session(String sessionId, String subject, String publicHandle, Instant expiresAt) {
        return new BffSession(sessionId, identity(subject), "client-1", "csrf", "access", "refresh",
                "Bearer", expiresAt, Collections.emptySet(), expiresAt, null, publicHandle,
                Instant.now(), Instant.now(), "203.0.113.7", "UA");
    }

    private AuthenticatedIdentity identity(String subject) {
        return new AuthenticatedIdentity(
                new IdentityPrincipal(subject, "alice", "Alice", "alice@example.test", "tenant-1",
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }
}
