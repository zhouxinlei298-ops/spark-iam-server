package com.github.sparkzxl.oauth.iam.authorization.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.github.sparkzxl.cache.redis.RedisOps;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.VerificationSecretEncryptionService;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionTotpEnrollment;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.RedisInteractionTotpEnrollmentStore;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Redis交互TOTP登记Store测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class RedisInteractionTotpEnrollmentStoreTest {

    private static final String PREFIX =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "totp-enrollment:";
    @Mock
    private RedisOps redisOps;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private RedisInteractionTotpEnrollmentStore store;
    private final VerificationSecretCipher secretCipher =
            new VerificationSecretEncryptionService(com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.verification("MDEyMzQ1Njc4OWFiY2RlZg=="));

    @BeforeEach
    void setUp() {
        when(redisOps.getStringRedisTemplate()).thenReturn(redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        store = new RedisInteractionTotpEnrollmentStore(redisOps,
                new ObjectMapper().registerModule(new JavaTimeModule()), secretCipher);
    }

    @Test
    void saveEncryptsPendingSecretAndFindRestoresIt() {
        InteractionTotpEnrollment enrollment = enrollment();
        ArgumentCaptor<String> encrypted = ArgumentCaptor.forClass(String.class);

        store.save(enrollment, Duration.ofMinutes(5));

        verify(valueOperations).set(eq(PREFIX + "{interaction-1}"), encrypted.capture(),
                eq(Duration.ofMinutes(5)));
        assertFalse(encrypted.getValue().contains(enrollment.secret()));
        when(valueOperations.get(PREFIX + "{interaction-1}")).thenReturn(encrypted.getValue());

        InteractionTotpEnrollment restored = store.find("interaction-1").orElseThrow(AssertionError::new);

        assertEquals(enrollment.secret(), restored.secret());
        assertEquals(enrollment.subject(), restored.subject());
        assertEquals(enrollment.tenantId(), restored.tenantId());
        assertEquals(enrollment.clientId(), restored.clientId());
    }

    @Test
    void corruptPayloadFailsClosedAsMissingEnrollment() {
        when(valueOperations.get(PREFIX + "{interaction-1}")).thenReturn("opaque-ciphertext");

        assertFalse(store.find("interaction-1").isPresent());
    }

    @Test
    void expiredEnrollmentIsDroppedOnReadSoCallersNeedNoSecondExpiryCheck() {
        InteractionTotpEnrollment expired = new InteractionTotpEnrollment("interaction-1", "42", "tenant-a",
                "master", "JBSWY3DPEHPK3PXP", "data:image/png;base64,opaque", Instant.now().minusSeconds(5));
        ArgumentCaptor<String> encrypted = ArgumentCaptor.forClass(String.class);
        store.save(expired, Duration.ofMinutes(5));
        verify(valueOperations).set(eq(PREFIX + "{interaction-1}"), encrypted.capture(),
                eq(Duration.ofMinutes(5)));
        when(valueOperations.get(PREFIX + "{interaction-1}")).thenReturn(encrypted.getValue());

        assertFalse(store.find("interaction-1").isPresent());

        verify(redisOps).del(PREFIX + "{interaction-1}",
                PREFIX + "{interaction-1}:attempts");
    }

    @Test
    void undecryptablePayloadFailsClosedAsMissingEnrollment() {
        // 用另一把密钥写入的绑定材料（例如密钥轮换后）必须按"不存在"处理，不得抛出异常。
        RedisInteractionTotpEnrollmentStore foreignKeyStore = new RedisInteractionTotpEnrollmentStore(redisOps,
                new ObjectMapper().registerModule(new JavaTimeModule()),
                new VerificationSecretEncryptionService(com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.verification("YWJjZGVmZ2hpamtsbW5vcA==")));
        ArgumentCaptor<String> encrypted = ArgumentCaptor.forClass(String.class);
        foreignKeyStore.save(enrollment(), Duration.ofMinutes(5));
        verify(valueOperations).set(eq(PREFIX + "{interaction-1}"), encrypted.capture(),
                eq(Duration.ofMinutes(5)));
        when(valueOperations.get(PREFIX + "{interaction-1}")).thenReturn(encrypted.getValue());

        assertFalse(store.find("interaction-1").isPresent());
    }

    @Test
    void consumeUsesAtomicGetAndDeleteScriptAndClearsAttempts() {
        InteractionTotpEnrollment enrollment = enrollment();
        ArgumentCaptor<String> encrypted = ArgumentCaptor.forClass(String.class);
        store.save(enrollment, Duration.ofMinutes(5));
        verify(valueOperations).set(eq(PREFIX + "{interaction-1}"), encrypted.capture(),
                eq(Duration.ofMinutes(5)));
        when(redisTemplate.execute(any(DefaultRedisScript.class),
                eq(Collections.singletonList(PREFIX + "{interaction-1}"))))
                .thenReturn(encrypted.getValue());

        InteractionTotpEnrollment consumed = store.consume("interaction-1").orElseThrow(AssertionError::new);

        assertEquals(enrollment.secret(), consumed.secret());
        ArgumentCaptor<DefaultRedisScript> script = ArgumentCaptor.forClass(DefaultRedisScript.class);
        verify(redisTemplate).execute(script.capture(), eq(Collections.singletonList(PREFIX + "{interaction-1}")));
        assertTrue(script.getValue().getScriptAsString().contains("GET"));
        assertTrue(script.getValue().getScriptAsString().contains("DEL"));
        verify(redisOps).del(PREFIX + "{interaction-1}:attempts");
    }

    private InteractionTotpEnrollment enrollment() {
        return new InteractionTotpEnrollment("interaction-1", "42", "tenant-a", "master",
                "JBSWY3DPEHPK3PXP", "data:image/png;base64,opaque", Instant.now().plusSeconds(300));
    }
}
