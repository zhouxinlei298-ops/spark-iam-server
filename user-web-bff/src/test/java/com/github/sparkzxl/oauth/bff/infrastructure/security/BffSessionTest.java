package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Instant;
import java.util.Collections;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * BFF会话测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
class BffSessionTest {

    @Test
    void keepsOAuthScopesSeparateFromIdentityAuthorities() {
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal("subject-1", "alice", "Alice", "alice@example.test", null,
                        Collections.emptyMap()),
                Collections.singleton("ROLE_ADMIN"), Instant.now(), Collections.emptyMap());

        BffSession session = new BffSession("session-1", identity, "client-1", "csrf", "access", "refresh",
                "Bearer", Instant.now().plusSeconds(60), Collections.singleton("openid"),
                Instant.now().plusSeconds(300), "tenant-2");

        assertEquals("subject-1", session.identity().principal().subject());
        assertEquals(Collections.singleton("openid"), session.scopes());
        assertEquals(Collections.singleton("ROLE_ADMIN"), session.identity().authorities());
        assertEquals("tenant-2", session.selectedTenantId());
    }

    @Test
    void idTokenSurvivesSessionPayloadRoundTrip() {
        // 演练回归（2026-11-11）：SessionPayload 漏序列化 idToken 导致退出拿不到 hint。
        BffSession session = base().withIdToken("header.payload.signature");

        RedisBffSessionStore.SessionPayload payload = RedisBffSessionStore.SessionPayload.from(session);
        assertEquals("header.payload.signature", payload.idToken);
        BffSession restored = payload.toSession(session.sessionId());
        assertEquals("header.payload.signature", restored.idToken());
    }

    @Test
    void rejectsLegacyRedisPayloadWithoutAnIdentity() {
        RedisBffSessionStore.SessionPayload legacyPayload = new RedisBffSessionStore.SessionPayload();
        legacyPayload.registrationId = "client-1";
        legacyPayload.expiresAt = Instant.now().plusSeconds(300);

        assertNull(legacyPayload.toSession("session-1"));
    }

    @Test
    void sessionSecurityMetadataSurvivesImmutableUpdates() {
        BffSession session = session("handle-1");

        BffSession extended = session.withExpiresAt(Instant.now().plusSeconds(600))
                .withSelectedTenantId("tenant-9");

        assertEquals("handle-1", extended.publicHandle());
        assertEquals("tenant-9", extended.selectedTenantId());
        assertEquals(session.createdAt(), extended.createdAt());
        assertEquals(session.loginIpAddress(), extended.loginIpAddress());
        assertEquals(session.loginUserAgent(), extended.loginUserAgent());
    }

    @Test
    void legacySessionCanBeHealedWithSecurityMetadataExactlyOnce() {
        BffSession legacy = new BffSession("session-1", identity("sub-1"), "client-1", "csrf", "access",
                "refresh", "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(300), null);

        assertNull(legacy.publicHandle());
        BffSession healed = legacy.withSessionSecurityMetadata("handle-9", Instant.now(), Instant.now(),
                "203.0.113.7", "UA");

        assertEquals("handle-9", healed.publicHandle());
        assertEquals("203.0.113.7", healed.loginIpAddress());
    }

    private BffSession session(String publicHandle) {
        return new BffSession("session-1", identity("sub-1"), "client-1", "csrf", "access", "refresh",
                "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(300), null, publicHandle,
                Instant.now(), Instant.now(), "203.0.113.7", "UA");
    }

    private AuthenticatedIdentity identity(String subject) {
        return new AuthenticatedIdentity(
                new IdentityPrincipal(subject, "alice", "Alice", "alice@example.test", "tenant-1",
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }

    private BffSession base() {
        return new BffSession("session-1", identity("sub-1"), "client-1", "csrf", "access", "refresh",
                "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(300), "tenant-2",
                "handle-1", Instant.now(), Instant.now(), "127.0.0.1", "UA");
    }
}
