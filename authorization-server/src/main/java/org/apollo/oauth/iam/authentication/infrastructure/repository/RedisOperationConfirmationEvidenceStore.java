package org.apollo.oauth.iam.authentication.infrastructure.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidence;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidenceStore;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import org.apollo.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/**
 * Redis 承载的敏感操作确认证据。
 *
 * <p>消费使用 GET + DEL Lua 原子执行；返回后仍复核租户、主体、操作、哈希和有效期。
 * key 使用 operationReference 摘要，Redis 内容不包含业务 payload 或凭据。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-05
 */
public class RedisOperationConfirmationEvidenceStore implements OperationConfirmationEvidenceStore {

    private static final String PREFIX =
            OauthConstant.AUTHORIZATION_CACHE_PREFIX + "sensitive-operation-evidence:";
    private static final DefaultRedisScript<String> GET_AND_DELETE = script();

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final java.time.Clock clock;

    /**
     * RedisOperationConfirmationEvidenceStore构造器。
     *
     * @param redisTemplate redis模板参数
     * @param objectMapper  objectMapper参数
     */
    public RedisOperationConfirmationEvidenceStore(StringRedisTemplate redisTemplate,
                                                   ObjectMapper objectMapper) {
        this(redisTemplate, objectMapper, java.time.Clock.systemUTC());
    }

    /**
     * RedisOperationConfirmationEvidenceStore构造器。
     *
     * @param redisTemplate redis模板参数
     * @param objectMapper  objectMapper参数
     * @param clock         clock参数
     */
    public RedisOperationConfirmationEvidenceStore(StringRedisTemplate redisTemplate,
                                                   ObjectMapper objectMapper,
                                                   java.time.Clock clock) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.clock = clock == null ? java.time.Clock.systemUTC() : clock;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void save(OperationConfirmationEvidence evidence) {
        Duration ttl = Duration.between(clock.instant(), evidence.expiresAt());
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("operation confirmation evidence is already expired");
        }
        try {
            redisTemplate.opsForValue().set(key(evidence.operationReference()), serialize(evidence), ttl);
        } catch (Exception ex) {
            throw new IllegalStateException("unable to persist operation confirmation evidence", ex);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<OperationConfirmationEvidence> consume(TenantId tenantId, String subject,
                                                           String operationType, String operationReference,
                                                           String operationHash, Instant now) {
        String value;
        try {
            value = redisTemplate.execute(GET_AND_DELETE, Collections.singletonList(key(operationReference)));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
        if (value == null || value.isEmpty()) {
            return Optional.empty();
        }
        try {
            OperationConfirmationEvidence evidence = restore(objectMapper.readTree(value));
            if (!evidence.tenantId().equals(tenantId)
                    || !evidence.subject().equals(subject)
                    || !evidence.operationType().equals(operationType)
                    || !evidence.operationReference().equals(operationReference)
                    || !evidence.operationHash().equals(operationHash)
                    || !now.isBefore(evidence.expiresAt())) {
                return Optional.empty();
            }
            return Optional.of(evidence);
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String serialize(OperationConfirmationEvidence evidence) {
        try {
            ObjectNode root = objectMapper.createObjectNode();
            root.put("tenantId", evidence.tenantId().value());
            root.put("subject", evidence.subject());
            root.put("operationType", evidence.operationType());
            root.put("operationReference", evidence.operationReference());
            root.put("operationHash", evidence.operationHash());
            root.put("achievedAcr", evidence.achievedAcr());
            ArrayNode amr = root.putArray("amr");
            evidence.amr().forEach(amr::add);
            root.put("confirmedAt", evidence.confirmedAt().toEpochMilli());
            root.put("expiresAt", evidence.expiresAt().toEpochMilli());
            root.put("policyVersion", evidence.policyVersion());
            return objectMapper.writeValueAsString(root);
        } catch (Exception ex) {
            throw new IllegalStateException("unable to serialize operation confirmation evidence", ex);
        }
    }

    private OperationConfirmationEvidence restore(JsonNode root) {
        Set<String> amr = new LinkedHashSet<>();
        root.path("amr").forEach(item -> amr.add(item.asText()));
        return new OperationConfirmationEvidence(
                TenantId.of(root.required("tenantId").asText()),
                root.required("subject").asText(),
                root.required("operationType").asText(),
                root.required("operationReference").asText(),
                root.required("operationHash").asText(),
                root.required("achievedAcr").asText(),
                amr,
                Instant.ofEpochMilli(root.required("confirmedAt").asLong()),
                Instant.ofEpochMilli(root.required("expiresAt").asLong()),
                root.required("policyVersion").asText());
    }

    private static String key(String operationReference) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(operationReference.getBytes(StandardCharsets.UTF_8));
            StringBuilder value = new StringBuilder(PREFIX);
            for (byte item : digest) {
                value.append(String.format("%02x", item));
            }
            return value.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private static DefaultRedisScript<String> script() {
        DefaultRedisScript<String> script = new DefaultRedisScript<>();
        script.setResultType(String.class);
        script.setScriptText(
                "local value = redis.call('GET', KEYS[1]); if value then redis.call('DEL', KEYS[1]); end; "
                        + "return value;");
        return script;
    }
}
