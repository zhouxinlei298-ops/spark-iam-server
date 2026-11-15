package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.bff.BffServerTokens;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BFF 令牌窄端口适配器契约：条件刷新、旧写拒绝与令牌读取（H02 试点）。
 */
class BffTokenStoreAdapterTest {

    private static BffSession session() {
        Instant now = Instant.now();
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal("u-1", "u1", "U1", null, "tenant-a",
                        Collections.emptyMap()), Collections.emptySet(), now,
                Collections.emptyMap());
        return new BffSession("s-1", identity, "master", "csrf",
                "at-1", "rt-1", "Bearer", now.plusSeconds(60),
                Collections.singleton("openid"), now.plusSeconds(3600),
                "tenant-a", null, now, now, "127.0.0.1", "test");
    }

    @Test
    void findsAndReplacesTokensWithConditionalWrite() {
        InMemoryBffSessionStore sessions = new InMemoryBffSessionStore();
        sessions.saveSession(session());
        BffTokenStoreAdapter adapter = new BffTokenStoreAdapter(sessions);

        assertEquals("at-1", adapter.find("s-1").accessToken());
        BffServerTokens next = new BffServerTokens("at-2", "rt-2", Instant.now().plusSeconds(120));

        assertFalse(adapter.replaceForRefresh("s-1", "stale-at", next));
        assertEquals("at-1", adapter.find("s-1").accessToken());

        assertTrue(adapter.replaceForRefresh("s-1", "at-1", next));
        assertEquals("at-2", adapter.find("s-1").accessToken());
        assertEquals("rt-2", adapter.find("s-1").refreshToken());
    }

    @Test
    void saveUsesConditionalUpdateAndRemoveClearsSession() {
        InMemoryBffSessionStore sessions = new InMemoryBffSessionStore();
        sessions.saveSession(session());
        BffTokenStoreAdapter adapter = new BffTokenStoreAdapter(sessions);

        adapter.save("s-1", new BffServerTokens("at-3", "rt-3", Instant.now().plusSeconds(60)));
        assertEquals("at-3", adapter.find("s-1").accessToken());

        adapter.remove("s-1");
        assertNull(adapter.find("s-1"));
    }
}
