package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationSession;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistrationRepository;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Redis BFF 会话存储的主体索引行为测试
 *
 * <p>用内存 Map 模拟 Redis 的字符串与集合语义，锁定「会话键 + 主体索引」的
 * 双写一致性、过期清理与删除联动，不依赖真实 Redis。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@ExtendWith(MockitoExtension.class)
class RedisBffSessionStoreTest {

    private static final String SESSION_KEY_PREFIX =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:session:";
    private static final String SUBJECT_INDEX_PREFIX =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:user-sessions:";

    @Mock
    private RedisOps redisOps;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private SetOperations<String, String> setOperations;

    private final Map<String, String> strings = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> sets = new HashMap<>();

    private RedisBffSessionStore store;

    @BeforeEach
    void setUp() {
        store = new RedisBffSessionStore(redisOps, new ObjectMapper().registerModule(new JavaTimeModule()), null);
        lenient().when(redisOps.getStringRedisTemplate()).thenReturn(redisTemplate);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(redisTemplate.opsForSet()).thenReturn(setOperations);
        doAnswer(invocation -> {
            strings.put(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        })
                .when(valueOperations).set(anyString(), anyString(), any(Duration.class));
        lenient().when(valueOperations.get(anyString())).thenAnswer(invocation -> strings.get(invocation.getArgument(0)));
        lenient().when(redisOps.del(anyString())).thenAnswer(invocation -> {
            strings.remove(invocation.getArgument(0));
            return 1L;
        });
        lenient().when(setOperations.add(anyString(), anyString())).thenAnswer(invocation -> {
            sets.computeIfAbsent(invocation.getArgument(0), key -> ConcurrentHashMap.newKeySet())
                    .add(invocation.getArgument(1));
            return 1L;
        });
        lenient().when(setOperations.members(anyString()))
                .thenAnswer(invocation -> new HashSet<>(sets.getOrDefault(invocation.getArgument(0), Collections.emptySet())));
        lenient().when(setOperations.remove(anyString(), anyString())).thenAnswer(invocation -> {
            Set<String> members = sets.get(invocation.getArgument(0));
            return members == null ? 0L : members.remove(invocation.getArgument(1)) ? 1L : 0L;
        });
        // 单键 compare-DEL-返回旧值脚本（REMOVE_IF_MATCH）：命中返回旧 payload，不匹配/键缺失返回 null。
        lenient().when(redisTemplate.execute(any(RedisScript.class), anyList(), any(String.class)))
                .thenAnswer(invocation -> {
                    String key = ((List<String>) invocation.getArgument(1)).get(0);
                    String expected = invocation.getArgument(2);
                    String stored = strings.get(key);
                    if (stored == null || !stored.equals(expected)) {
                        return null;
                    }
                    strings.remove(key);
                    return stored;
                });
    }

    @Test
    void loginContextRetainsPromptAndIsConsumedAcrossStoreInstances() {
        org.mockito.Mockito.when(redisTemplate.execute(any(RedisScript.class), anyList()))
                .thenAnswer(invocation -> strings.remove(((List<String>) invocation.getArgument(1)).get(0)));
        RedisBffSessionStore other = new RedisBffSessionStore(redisOps, new ObjectMapper(), null);
        for (String prompt : java.util.Arrays.asList("login", "consent", null)) {
            store.saveLoginContext("intent", new com.github.sparkzxl.oauth.bff.domain.model.BffLoginContext("/users", prompt),
                    Duration.ofMinutes(10));
            com.github.sparkzxl.oauth.bff.domain.model.BffLoginContext actual = other.consumeLoginContext("intent").get();
            assertEquals("/users", actual.returnTo());
            assertEquals(prompt, actual.prompt());
            assertFalse(store.consumeLoginContext("intent").isPresent());
        }
        strings.put(OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:return-to:legacy", "{\"returnTo\":\"/users\"}");
        assertEquals("login", other.consumeLoginContext("legacy").get().prompt(),
                "旧事务缺少 prompt 事实时必须收紧为重新认证");
    }

    @Test
    void saveSessionWritesSessionKeyAndSubjectIndexTogether() {
        store.saveSession(session("session-a", "sub-1", "handle-a", Instant.now().plusSeconds(300)));

        assertTrue(strings.containsKey(SESSION_KEY_PREFIX + "session-a"));
        assertEquals(Collections.singleton("session-a"), sets.get(SUBJECT_INDEX_PREFIX + "sub-1"));
    }

    @Test
    void findSessionsBySubjectReturnsOnlyLiveSessionsOfThatSubject() {
        store.saveSession(session("session-a", "sub-1", "handle-a", Instant.now().plusSeconds(300)));
        store.saveSession(session("session-b", "sub-1", "handle-b", Instant.now().plusSeconds(300)));
        store.saveSession(session("session-c", "sub-2", "handle-c", Instant.now().plusSeconds(300)));

        List<BffSession> sessions = store.findSessionsBySubject("sub-1");

        assertEquals(2, sessions.size());
        assertTrue(sessions.stream().allMatch(session -> session.subject().equals("sub-1")));
    }

    @Test
    void expiredSessionsAreDroppedAndCleanedFromTheSubjectIndex() {
        store.saveSession(session("session-expired", "sub-1", "handle-expired", Instant.now().minusSeconds(1)));
        store.saveSession(session("session-live", "sub-1", "handle-live", Instant.now().plusSeconds(300)));

        List<BffSession> sessions = store.findSessionsBySubject("sub-1");

        assertEquals(1, sessions.size());
        assertEquals("session-live", sessions.get(0).sessionId());
        // 过期清理是幂等的：读取路径与索引清扫可能各清一次，只要求保证清掉。
        verify(setOperations, atLeastOnce()).remove(SUBJECT_INDEX_PREFIX + "sub-1", "session-expired");
    }

    @Test
    void removeSessionDeletesBothSessionKeyAndIndexEntry() {
        store.saveSession(session("session-a", "sub-1", "handle-a", Instant.now().plusSeconds(300)));

        store.removeSession("session-a");

        assertFalse(strings.containsKey(SESSION_KEY_PREFIX + "session-a"));
        assertTrue(store.findSessionsBySubject("sub-1").isEmpty());
        verify(setOperations).remove(eq(SUBJECT_INDEX_PREFIX + "sub-1"), eq("session-a"));
    }

    /**
     * compare-DEL-返回旧值语义：payload 一致才删，并按脚本返回的旧 payload 内 subject 清索引
     * （镜像 removeSession 惯用法，索引键与会话键分属不同槽位也不需要跨键脚本）。
     */
    @Test
    void removeSessionIfSameDeletesSessionKeyAndIndexEntryWhenPayloadMatches() {
        store.saveSession(session("session-a", "sub-1", "handle-a", Instant.now().plusSeconds(300)));
        BffSession live = store.findSession("session-a")
                .orElseThrow(() -> new IllegalStateException("session-a must be found"));

        assertTrue(store.removeSessionIfSame(live));

        assertFalse(strings.containsKey(SESSION_KEY_PREFIX + "session-a"));
        assertTrue(store.findSessionsBySubject("sub-1").isEmpty());
        verify(setOperations).remove(eq(SUBJECT_INDEX_PREFIX + "sub-1"), eq("session-a"));
    }

    @Test
    void removeSessionIfSameKeepsSessionWhenStoredPayloadDiffers() {
        store.saveSession(session("session-a", "sub-1", "handle-a", Instant.now().plusSeconds(300)));
        // 同 id 但 payload 已变化（如刷新期间 token 轮换），compare 不匹配必须保留存量会话与索引。
        BffSession stale = session("session-a", "sub-1", "handle-a", Instant.now().plusSeconds(900));

        assertFalse(store.removeSessionIfSame(stale));
        assertTrue(strings.containsKey(SESSION_KEY_PREFIX + "session-a"));
        assertEquals(Collections.singleton("session-a"), sets.get(SUBJECT_INDEX_PREFIX + "sub-1"));
        assertFalse(store.removeSessionIfSame(null));
    }

    /**
     * OIDC 授权会话必须把 nonce 一起持久化并在回调消费时恢复。
     *
     * <p>回归背景：框架已在 2026-09-22 收敛为「nonce 由框架生成、随授权会话保存、回调只读已消费
     * 会话」，但本存储的载荷一度漏掉 nonce，回调阶段取到 null 后被运行期门禁以
     * {@code oidc_missing_nonce} 拒绝，表现为「每次登录都在 /bff/callback 失败」。</p>
     */
    @Test
    void consumeRestoresOidcNonceFromStoredAuthorizationSession() {
        OAuth2ClientRegistration registration = OAuth2ClientRegistration.builder("master")
                .clientId("master")
                .clientSecret("secret")
                .authorizationEndpoint(URI.create("http://localhost:3000/api/oauth/authorize"))
                .tokenEndpoint(URI.create("http://127.0.0.1:8701/oauth/token"))
                .redirectUri(URI.create("http://localhost:3000/api/bff/callback"))
                .clientAuthenticationMethod("client_secret_post")
                .defaultScopes(Collections.singleton("openid"))
                .build();
        OAuth2ClientRegistrationRepository registrationRepository =
                mock(OAuth2ClientRegistrationRepository.class);
        lenient().when(registrationRepository.findByRegistrationId("master"))
                .thenReturn(Optional.of(registration));
        lenient().when(redisTemplate.execute(any(RedisScript.class), anyList())).thenAnswer(invocation -> {
            List<String> keys = invocation.getArgument(1);
            return strings.remove(keys.get(0));
        });
        RedisBffSessionStore storeWithRegistration = new RedisBffSessionStore(
                redisOps, new ObjectMapper().registerModule(new JavaTimeModule()), registrationRepository);

        storeWithRegistration.save(new OAuth2AuthorizationSession(
                "state-nonce", registration, URI.create("http://localhost:3000/api/bff/callback"),
                new LinkedHashSet<>(Collections.singletonList("openid")), "verifier-1", "nonce-1",
                Collections.emptyMap(), Instant.now().plusSeconds(60)));

        Optional<OAuth2AuthorizationSession> consumed = storeWithRegistration.consume("state-nonce");

        assertTrue(consumed.isPresent(), "已保存的授权会话必须可被消费");
        assertEquals("nonce-1", consumed.get().nonce(), "回调阶段必须能取回 OIDC nonce");
        assertEquals("verifier-1", consumed.get().codeVerifier());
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
