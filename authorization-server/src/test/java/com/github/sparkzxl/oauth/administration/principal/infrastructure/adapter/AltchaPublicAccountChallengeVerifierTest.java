package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountChallengeVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicAccountChallengeProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** ALTCHA 适配器的消费登记与 fail-closed 行为；Redis 故障与重放一律拒绝。 */
@ExtendWith(MockitoExtension.class)
class AltchaPublicAccountChallengeVerifierTest {

    @Mock
    private RedisOps redisOps;

    @Mock
    private StringRedisTemplate redisTemplate;

    private AltchaPublicAccountChallengeVerifier verifier;
    private MutableClock clock;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-10-23T08:00:00Z"));
        PublicAccountChallengeProperties properties = new PublicAccountChallengeProperties();
        properties.setEnabled(true);
        properties.setSecret("unit-test-secret-0123456789abcdef-0123456789");
        properties.setMaxnumber(2000L);
        properties.setExpiresInSeconds(120L);
        lenient().when(redisOps.getStringRedisTemplate()).thenReturn(redisTemplate);
        lenient().when(redisTemplate.execute(any(RedisScript.class), anyList(), anyString())).thenReturn(1L);
        verifier = new AltchaPublicAccountChallengeVerifier(properties, clock, redisOps, new ObjectMapper());
    }

    private String solvedPayload(String tenant, String purpose, String flowId) {
        String challenge = verifier.issue(tenant, purpose, flowId, "SEND_CODE").getPayload();
        try {
            com.fasterxml.jackson.databind.JsonNode node = new ObjectMapper().readTree(challenge);
            String salt = node.get("salt").asText();
            String target = node.get("challenge").asText();
            for (long number = 0; number <= node.get("maxnumber").asLong(); number++) {
                if (target.equals(sha256Hex(salt + ":" + number))) {
                    ((com.fasterxml.jackson.databind.node.ObjectNode) node).put("number", number);
                    return java.util.Base64.getEncoder()
                            .encodeToString(node.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            throw new AssertionError("unsolvable challenge");
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    @Test
    void availableWhenEnabled() {
        assertTrue(verifier.available());
    }

    @Test
    void issueReturnsPayloadAndExpiry() {
        PublicAccountChallengeVO challenge = verifier.issue("master", "registration", "flow-1", "SEND_CODE");
        assertNotNull(challenge.getPayload());
        assertEquals(120L, challenge.getExpiresIn());
    }

    @Test
    void firstConsumptionVerifiesAndReplayRejected() {
        String payload = solvedPayload("master", "registration", "flow-1");
        when(redisTemplate.execute(any(RedisScript.class), anyList(), anyString())).thenReturn(1L);
        assertTrue(verifier.verify("master", "registration", "flow-1", "SEND_CODE", payload, "127.0.0.1"));
        when(redisTemplate.execute(any(RedisScript.class), anyList(), anyString())).thenReturn(0L);
        assertFalse(verifier.verify("master", "registration", "flow-1", "SEND_CODE", payload, "127.0.0.1"));
    }

    @Test
    void bindingMismatchRejectedBeforeRedis() {
        String payload = solvedPayload("master", "registration", "flow-1");
        assertFalse(verifier.verify("master", "password-reset", "flow-1", "SEND_CODE", payload, "127.0.0.1"));
    }

    @Test
    void redisFailureFailsClosed() {
        String payload = solvedPayload("master", "registration", "flow-1");
        when(redisTemplate.execute(any(RedisScript.class), anyList(), anyString()))
                .thenThrow(new IllegalStateException("redis down"));
        assertFalse(verifier.verify("master", "registration", "flow-1", "SEND_CODE", payload, "127.0.0.1"));
    }

    @Test
    void nullRedisResultFailsClosed() {
        String payload = solvedPayload("master", "registration", "flow-1");
        when(redisTemplate.execute(any(RedisScript.class), anyList(), anyString())).thenReturn(null);
        assertFalse(verifier.verify("master", "registration", "flow-1", "SEND_CODE", payload, "127.0.0.1"));
    }

    @Test
    void malformedResponseRejectedWithoutRedis() {
        assertFalse(verifier.verify("master", "registration", "flow-1", "SEND_CODE", "@@@", "127.0.0.1"));
    }

    private static String sha256Hex(String value) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte item : digest) {
                hex.append(Character.forDigit((item >> 4) & 0xF, 16)).append(Character.forDigit(item & 0xF, 16));
            }
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** 手动推进的测试时钟。 */
    private static final class MutableClock extends Clock {
        private volatile Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
