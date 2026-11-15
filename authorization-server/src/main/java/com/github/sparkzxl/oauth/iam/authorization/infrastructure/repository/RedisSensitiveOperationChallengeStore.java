package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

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
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationChallenge;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationChallengeStore;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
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
    /**
     * 挑战族键统一携带 {tenant:subject} hash tag（0013 §13/D9）：挑战、尝试计数、活跃索引
     * 同槽，Redis Cluster 下多键脚本不再 CROSSSLOT；主体索引集（跨租户作废语义，B7）不进 tag，
     * 维护移 Java 侧尽力而为，缺失由 TTL 兜底。键名变更：部署后在途挑战（≤5 分钟 TTL）自然
     * 过渡，无迁移脚本。
     */
    private static final String CHALLENGE_KEY = PREFIX + "challenge:{%s:%s}:%s";
    private static final String ACTIVE_INDEX_KEY = PREFIX + "active:{%s:%s}:%s:%s";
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
        String tenantId = challenge.getTenantId();
        String subject = challenge.getSubject();
        String challengeKey = challengeKey(tenantId, subject, challenge.getChallengeId());
        String activeIndexKey = activeIndexKey(tenantId, subject,
                challenge.getOperationType(), challenge.getOperationReference());
        // 两段式（0013 §13.1）：Java 先读活跃索引取旧挑战 id，旧挑战/旧尝试键以显式 KEYS
        // 传入（消灭 ARGV 拼键）；脚本内以 GET active == ARGV[4] 做 CAS——并发双建时不删旧键、
        // 照常落新，孤儿键由 5 分钟 TTL 兜底。
        String oldChallengeId;
        try {
            oldChallengeId = redisTemplate.opsForValue().get(activeIndexKey);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to read sensitive operation active index", ex);
        }
        java.util.List<String> keys = oldChallengeId == null
                ? java.util.Arrays.asList(activeIndexKey, challengeKey)
                : java.util.Arrays.asList(activeIndexKey, challengeKey,
                        challengeKey(tenantId, subject, oldChallengeId),
                        challengeKey(tenantId, subject, oldChallengeId) + ATTEMPTS_SUFFIX);
        try {
            redisTemplate.execute(SAVE_SCRIPT, keys,
                    serialize(challenge), Long.toString(ttlMillis), challenge.getChallengeId(),
                    oldChallengeId == null ? "" : oldChallengeId);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to persist sensitive operation challenge", ex);
        }
        // 主体索引集维护移 Java（§13.1）：SADD+PEXPIRE 尽力而为，最坏漏一条作废由
        // 挑战键租户绑定 + TTL 兜底；B7 subject-only 契约不动。
        addToSubjectIndex(subject, challengeKey, ttlMillis);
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
                            activeIndexKey),
                    Integer.toString(maxAttempts),
                    Long.toString(Duration.ofMinutes(10).toMillis()));
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to record sensitive operation attempt", ex);
        }
        int current = attempts == null ? 0 : attempts.intValue();
        if (current >= maxAttempts) {
            // 超限作废：主体索引集维护移 Java（0013 §13.1，尽力而为，TTL 兜底）。
            removeFromSubjectIndex(subject, challengeKey);
        }
        return current;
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
                            challengeKey + ATTEMPTS_SUFFIX));
        } catch (RuntimeException ex) {
            throw new IllegalStateException("unable to consume sensitive operation challenge", ex);
        }
        if (value != null) {
            // 成功即焚：主体索引集维护移 Java（0013 §13.1，尽力而为）。
            removeFromSubjectIndex(subject, challengeKey);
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

    /**
     * 主体索引集维护（0013 §13.1 移 Java）：SADD+PEXPIRE(TTL+60s) 尽力而为；
     * 失败只告警——挑战键租户绑定 + TTL 兜底，不阻断保存主流程。
     */
    private void addToSubjectIndex(String subject, String challengeKey, long ttlMillis) {
        try {
            String subjectKey = subjectChallengesKey(subject);
            redisTemplate.opsForSet().add(subjectKey, challengeKey);
            redisTemplate.expire(subjectKey, Duration.ofMillis(ttlMillis + 60_000));
        } catch (RuntimeException ex) {
            log.warn("Failed to index sensitive operation challenge for subject {}: {}",
                    subject, ex.getMessage());
        }
    }

    /**
     * 主体索引集成员清理（尽力而为）：成员缺失/键已过期均为幂等 no-op。
     */
    private void removeFromSubjectIndex(String subject, String challengeKey) {
        try {
            redisTemplate.opsForSet().remove(subjectChallengesKey(subject), challengeKey);
        } catch (RuntimeException ex) {
            log.warn("Failed to remove sensitive operation challenge index for subject {}: {}",
                    subject, ex.getMessage());
        }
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

    /**
     * SAVE 两段式 CAS（0013 §13.1/D9）：全部键位显式 KEYS、无 ARGV 拼键。
     *
     * <p>KEYS=[活跃索引, 新挑战键(, 旧挑战键, 旧尝试键)]，ARGV=[新 JSON, TTL 毫秒,
     * 新挑战 id, 期望旧 id]；脚本内 {@code GET active == ARGV[4]} 命中才删旧两键（CAS），
     * 并发双建时照常落新、不删旧键，孤儿键由 TTL 兜底；主体索引集 SADD/PEXPIRE 移 Java。</p>
     */
    private static DefaultRedisScript<Long> saveScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText(
                "local active = redis.call('GET', KEYS[1]); "
                        + "if active and #KEYS > 3 and active == ARGV[4] then "
                        + "redis.call('DEL', KEYS[3]); "
                        + "redis.call('DEL', KEYS[4]); "
                        + "end; "
                        + "redis.call('SET', KEYS[2], ARGV[1], 'PX', ARGV[2]); "
                        + "redis.call('SET', KEYS[1], ARGV[3], 'PX', ARGV[2]); "
                        + "return 1;");
        return script;
    }

    /**
     * CONSUME 原子焚毁（0013 §13.1）：挑战/活跃索引/尝试键同 {tenant:subject} 槽全显式；
     * 主体索引集 SREM 移 Java。
     */
    private static DefaultRedisScript<String> consumeScript() {
        DefaultRedisScript<String> script = new DefaultRedisScript<>();
        script.setResultType(String.class);
        script.setScriptText(
                "local value = redis.call('GET', KEYS[1]); "
                        + "if not value then return nil; end; "
                        + "redis.call('DEL', KEYS[1]); "
                        + "redis.call('DEL', KEYS[2]); "
                        + "redis.call('DEL', KEYS[3]); "
                        + "return value;");
        return script;
    }

    /**
     * FAILED_ATTEMPT 计次作废（0013 §13.1）：尝试键 INCR+PEXPIRE，达上限焚挑战+活跃索引；
     * 主体索引集 SREM 移 Java。
     */
    private static DefaultRedisScript<Long> failedAttemptScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText(
                "local current = redis.call('INCR', KEYS[1]); "
                        + "redis.call('PEXPIRE', KEYS[1], ARGV[2]); "
                        + "if current >= tonumber(ARGV[1]) then "
                        + "redis.call('DEL', KEYS[2]); "
                        + "redis.call('DEL', KEYS[3]); "
                        + "end; "
                        + "return current;");
        return script;
    }

    /**
     * 单键 CAS：仅操作挑战键一个 key（Redis Cluster 天然安全，0013 §3.4）。
     * 旧 JSON 与 ARGV 比对防与尝试作废脚本竞态；匹配则以剩余 TTL（PTTL）重写新值。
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
