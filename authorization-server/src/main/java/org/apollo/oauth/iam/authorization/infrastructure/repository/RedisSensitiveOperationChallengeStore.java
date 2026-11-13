package org.apollo.oauth.iam.authorization.infrastructure.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.iam.authorization.application.sensitive.SensitiveOperationChallenge;
import org.apollo.oauth.iam.authorization.application.sensitive.SensitiveOperationChallengeStore;
import org.apollo.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/**
 * Redis 承载的敏感操作步进挑战存储。
 *
 * <p>键空间与登录侧挑战（{@code sys_verification_challenge} / 登录短信码）完全分离（§4.8）；
 * 挑战内容为操作描述符与方法集合，不含验证码、手机号或任何 secret。双实例下"作旧 + 建新"
 * 由 Lua 原子完成（B6）。全部操作 Redis 故障时抛出 fail-closed。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Slf4j
public class RedisSensitiveOperationChallengeStore implements SensitiveOperationChallengeStore {

    private static final String PREFIX = OauthConstant.AUTHORIZATION_CACHE_PREFIX + "sensitive-op:";
    private static final String CHALLENGE_KEY = PREFIX + "challenge:%s:%s:%s";
    private static final String ACTIVE_INDEX_KEY = PREFIX + "active:%s:%s:%s:%s";
    private static final String ATTEMPTS_SUFFIX = ":attempts";
    private static final String SUBJECT_CHALLENGES_KEY = PREFIX + "subject-challenges:%s";
    private static final String CREATE_RATE_KEY = PREFIX + "create-rate:%s";
    private static final String GLOBAL_FAILURE_KEY = PREFIX + "global-fail:%s";
    private static final String GLOBAL_COOLDOWN_KEY = PREFIX + "global-cooldown:%s";
    private static final String TOTP_REPLAY_KEY = PREFIX + "totp-last:%s:%s";

    private static final DefaultRedisScript<Long> SAVE_SCRIPT = saveScript();
    private static final DefaultRedisScript<String> CONSUME_SCRIPT = consumeScript();
    private static final DefaultRedisScript<Long> FAILED_ATTEMPT_SCRIPT = failedAttemptScript();
    private static final DefaultRedisScript<Long> CREATE_QUOTA_SCRIPT = createQuotaScript();

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    /**
     * 创建挑战存储。
     *
     * @param redisTemplate redis 模板
     * @param objectMapper  objectMapper 参数
     */
    public RedisSensitiveOperationChallengeStore(StringRedisTemplate redisTemplate,
                                                 ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void save(SensitiveOperationChallenge challenge) {
        long ttlMillis = ttlMillis(challenge);
        String challengeKey = challengeKey(challenge.getTenantId(), challenge.getSubject(),
                challenge.getChallengeId());
        String activeIndexKey = activeIndexKey(challenge.getTenantId(), challenge.getSubject(),
                challenge.getOperationType(), challenge.getOperationReference());
        String subjectKey = subjectChallengesKey(challenge.getSubject());
        try {
            redisTemplate.execute(SAVE_SCRIPT,
                    java.util.Arrays.asList(activeIndexKey, challengeKey, subjectKey),
                    serialize(challenge), Long.toString(ttlMillis), challenge.getChallengeId(),
                    challengeKeyPrefix(challenge.getTenantId(), challenge.getSubject()));
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to persist sensitive operation challenge", ex);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<SensitiveOperationChallenge> find(String tenantId, String subject,
                                                      String challengeId) {
        String value;
        try {
            value = redisTemplate.opsForValue()
                    .get(challengeKey(tenantId, subject, challengeId));
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to read sensitive operation challenge", ex);
        }
        return deserialize(value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int recordFailedAttempt(String tenantId, String subject, String challengeId,
                                   int maxAttempts) {
        Optional<SensitiveOperationChallenge> challenge = find(tenantId, subject, challengeId);
        if (!challenge.isPresent()) {
            return 0;
        }
        String challengeKey = challengeKey(tenantId, subject, challengeId);
        String activeIndexKey = activeIndexKey(challenge.get().getTenantId(), subject,
                challenge.get().getOperationType(), challenge.get().getOperationReference());
        Long attempts;
        try {
            attempts = redisTemplate.execute(FAILED_ATTEMPT_SCRIPT,
                    java.util.Arrays.asList(challengeKey + ATTEMPTS_SUFFIX, challengeKey,
                            activeIndexKey, subjectChallengesKey(subject)),
                    Integer.toString(maxAttempts),
                    Long.toString(Duration.ofMinutes(10).toMillis()));
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to record sensitive operation attempt", ex);
        }
        return attempts == null ? 0 : attempts.intValue();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<SensitiveOperationChallenge> consume(String tenantId, String subject,
                                                         String challengeId) {
        Optional<SensitiveOperationChallenge> challenge = find(tenantId, subject, challengeId);
        if (!challenge.isPresent()) {
            return Optional.empty();
        }
        String challengeKey = challengeKey(tenantId, subject, challengeId);
        String activeIndexKey = activeIndexKey(challenge.get().getTenantId(), subject,
                challenge.get().getOperationType(), challenge.get().getOperationReference());
        String value;
        try {
            value = redisTemplate.execute(CONSUME_SCRIPT,
                    java.util.Arrays.asList(challengeKey, activeIndexKey,
                            challengeKey + ATTEMPTS_SUFFIX, subjectChallengesKey(subject)));
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to consume sensitive operation challenge", ex);
        }
        return deserialize(value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean tryAcquireCreateQuota(String subject, int limit,
                                         long windowMillis) {
        Long current;
        try {
            current = redisTemplate.execute(CREATE_QUOTA_SCRIPT,
                    Collections.singletonList(String.format(CREATE_RATE_KEY, subject)),
                    Integer.toString(limit), Long.toString(windowMillis));
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to check sensitive operation create quota", ex);
        }
        return current != null && current <= limit;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void invalidateForSubject(String subject) {
        String subjectKey = subjectChallengesKey(subject);
        java.util.Set<String> challengeKeys;
        try {
            challengeKeys = redisTemplate.opsForSet().members(subjectKey);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to list sensitive operation challenges", ex);
        }
        if (challengeKeys == null || challengeKeys.isEmpty()) {
            return;
        }
        for (String challengeKey : challengeKeys) {
            Optional<SensitiveOperationChallenge> challenge = deserialize(
                    redisTemplate.opsForValue().get(challengeKey));
            challenge.ifPresent(item -> {
                try {
                    redisTemplate.delete(java.util.Arrays.asList(
                            challengeKey,
                            challengeKey + ATTEMPTS_SUFFIX,
                            activeIndexKey(item.getTenantId(), item.getSubject(),
                                    item.getOperationType(), item.getOperationReference())));
                } catch (RuntimeException ex) {
                    log.warn("Failed to invalidate sensitive operation challenge {}: {}",
                            item.getChallengeId(), ex.getMessage());
                }
            });
            try {
                redisTemplate.opsForSet().remove(subjectKey, challengeKey);
            } catch (RuntimeException ex) {
                log.warn("Failed to remove challenge index for subject {}: {}", subject,
                        ex.getMessage());
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean recordGlobalFailure(String subject, int threshold, long windowMillis,
                                       long cooldownMillis) {
        String failureKey = String.format(GLOBAL_FAILURE_KEY, subject);
        Long count;
        try {
            count = redisTemplate.execute(CREATE_QUOTA_SCRIPT,
                    Collections.singletonList(failureKey),
                    Integer.toString(Integer.MAX_VALUE), Long.toString(windowMillis));
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to record sensitive operation global failure", ex);
        }
        if (count == null || count < threshold) {
            return false;
        }
        try {
            redisTemplate.opsForValue().set(String.format(GLOBAL_COOLDOWN_KEY, subject), "1",
                    Duration.ofMillis(cooldownMillis));
            redisTemplate.delete(failureKey);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to mark sensitive operation cooldown", ex);
        }
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isCoolingDown(String subject) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(String.format(GLOBAL_COOLDOWN_KEY, subject)));
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to check sensitive operation cooldown", ex);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean tryAcquireTotpReplayGuard(String credentialId, String code, long windowMillis) {
        if (windowMillis <= 0L) {
            throw new IllegalArgumentException("totp replay window must be positive");
        }
        try {
            Boolean first = redisTemplate.opsForValue().setIfAbsent(
                    String.format(TOTP_REPLAY_KEY, credentialId, code), "1",
                    Duration.ofMillis(windowMillis));
            return Boolean.TRUE.equals(first);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to check totp replay guard", ex);
        }
    }

    private long ttlMillis(SensitiveOperationChallenge challenge) {
        long ttl = Duration.between(Instant.now(), challenge.getExpiresAt()).toMillis();
        if (ttl <= 0) {
            throw new IllegalArgumentException("sensitive operation challenge is already expired");
        }
        return ttl;
    }

    private String serialize(SensitiveOperationChallenge challenge) {
        try {
            ObjectNode root = objectMapper.createObjectNode();
            root.put("challengeId", challenge.getChallengeId());
            root.put("tenantId", challenge.getTenantId());
            root.put("subject", challenge.getSubject());
            root.put("operationType", challenge.getOperationType());
            root.put("operationReference", challenge.getOperationReference());
            ObjectNode params = root.putObject("params");
            challenge.getParams().forEach(params::put);
            root.put("operationHash", challenge.getOperationHash());
            ArrayNode methods = root.putArray("methods");
            challenge.getMethods().forEach(methods::add);
            root.put("defaultMethod", challenge.getDefaultMethod());
            root.put("summary", challenge.getSummary());
            root.put("createdAt", challenge.getCreatedAt().toEpochMilli());
            root.put("expiresAt", challenge.getExpiresAt().toEpochMilli());
            if (challenge.getKnowledgeVerifiedAt() != null) {
                root.put("knowledgeVerifiedAt", challenge.getKnowledgeVerifiedAt().toEpochMilli());
            }
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("unable to serialize sensitive operation challenge", ex);
        }
    }

    private Optional<SensitiveOperationChallenge> deserialize(String value) {
        if (value == null || value.isEmpty()) {
            return Optional.empty();
        }
        try {
            JsonNode root = objectMapper.readTree(value);
            Map<String, String> params = new LinkedHashMap<>();
            root.path("params").fields().forEachRemaining(entry -> params.put(entry.getKey(),
                    entry.getValue().asText()));
            Set<String> methods = new LinkedHashSet<>();
            root.path("methods").forEach(item -> methods.add(item.asText()));
            JsonNode knowledgeVerifiedAt = root.path("knowledgeVerifiedAt");
            return Optional.of(new SensitiveOperationChallenge(
                    root.required("challengeId").asText(),
                    root.required("tenantId").asText(),
                    root.required("subject").asText(),
                    root.required("operationType").asText(),
                    root.required("operationReference").asText(),
                    params,
                    root.required("operationHash").asText(),
                    methods,
                    root.required("defaultMethod").asText(),
                    root.path("summary").asText(""),
                    Instant.ofEpochMilli(root.required("createdAt").asLong()),
                    Instant.ofEpochMilli(root.required("expiresAt").asLong()),
                    knowledgeVerifiedAt.isMissingNode() || knowledgeVerifiedAt.isNull()
                            ? null : Instant.ofEpochMilli(knowledgeVerifiedAt.asLong())));
        } catch (Exception ex) {
            log.warn("Discarding malformed sensitive operation challenge payload");
            return Optional.empty();
        }
    }

    private static String challengeKey(String tenantId, String subject, String challengeId) {
        return String.format(CHALLENGE_KEY, tenantId, subject, challengeId);
    }

    private static String challengeKeyPrefix(String tenantId, String subject) {
        return (PREFIX + "challenge:" + tenantId + ":" + subject + ":");
    }

    private static String activeIndexKey(String tenantId, String subject, String operationType,
                                         String operationReference) {
        return String.format(ACTIVE_INDEX_KEY, tenantId, subject, operationType,
                digest(operationReference));
    }

    private static String subjectChallengesKey(String subject) {
        return String.format(SUBJECT_CHALLENGES_KEY, subject);
    }

    private static String digest(String value) {
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte item : hash) {
                hex.append(String.format("%02x", item));
            }
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private static DefaultRedisScript<Long> saveScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText(
                "local old = redis.call('GET', KEYS[1]); "
                        + "if old then "
                        + "redis.call('DEL', ARGV[4] .. old); "
                        + "redis.call('DEL', ARGV[4] .. old .. ':attempts'); "
                        + "redis.call('SREM', KEYS[3], ARGV[4] .. old); "
                        + "end; "
                        + "redis.call('SET', KEYS[2], ARGV[1], 'PX', ARGV[2]); "
                        + "redis.call('SET', KEYS[1], ARGV[3], 'PX', ARGV[2]); "
                        + "redis.call('SADD', KEYS[3], KEYS[2]); "
                        + "redis.call('PEXPIRE', KEYS[3], tonumber(ARGV[2]) + 60000); "
                        + "return 1;");
        return script;
    }

    private static DefaultRedisScript<String> consumeScript() {
        DefaultRedisScript<String> script = new DefaultRedisScript<>();
        script.setResultType(String.class);
        script.setScriptText(
                "local value = redis.call('GET', KEYS[1]); "
                        + "if not value then return nil; end; "
                        + "redis.call('DEL', KEYS[1]); "
                        + "redis.call('DEL', KEYS[2]); "
                        + "redis.call('DEL', KEYS[3]); "
                        + "redis.call('SREM', KEYS[4], KEYS[1]); "
                        + "return value;");
        return script;
    }

    private static DefaultRedisScript<Long> failedAttemptScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText(
                "local current = redis.call('INCR', KEYS[1]); "
                        + "redis.call('PEXPIRE', KEYS[1], ARGV[2]); "
                        + "if current >= tonumber(ARGV[1]) then "
                        + "redis.call('DEL', KEYS[2]); "
                        + "redis.call('DEL', KEYS[3]); "
                        + "redis.call('SREM', KEYS[4], KEYS[2]); "
                        + "end; "
                        + "return current;");
        return script;
    }

    /**
     * 单键 CAS：仅操作挑战键一个 key（Redis Cluster 天然安全，0013 §3.4）。
     * 旧 JSON 与 ARGV 比对防与 attempt 作废脚本竞态；匹配则以剩余 TTL（PTTL）重写新值。
     */
    private static final DefaultRedisScript<String> MARK_KNOWLEDGE_SCRIPT = new DefaultRedisScript<>(
            "local current = redis.call('GET', KEYS[1]); "
                    + "if not current or current ~= ARGV[1] then return nil; end; "
                    + "local ttl = redis.call('PTTL', KEYS[1]); "
                    + "if ttl <= 0 then return nil; end; "
                    + "redis.call('SET', KEYS[1], ARGV[2], 'PX', ttl); "
                    + "return ARGV[2];", String.class);

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean markKnowledgeVerified(String tenantId, String subject, String challengeId,
                                         SensitiveOperationChallenge expected,
                                         Instant verifiedAt) {
        String challengeKey = challengeKey(tenantId, subject, challengeId);
        String updated;
        try {
            updated = redisTemplate.execute(MARK_KNOWLEDGE_SCRIPT,
                    Collections.singletonList(challengeKey),
                    serialize(expected), serialize(expected.withKnowledgeVerifiedAt(verifiedAt)));
        } catch (RuntimeException ex) {
            throw new IllegalStateException(
                    "unable to mark sensitive operation knowledge verification", ex);
        }
        return updated != null;
    }

    private static DefaultRedisScript<Long> createQuotaScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText(
                "local current = redis.call('INCR', KEYS[1]); "
                        + "if current == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[2]); end; "
                        + "return current;");
        return script;
    }
}
