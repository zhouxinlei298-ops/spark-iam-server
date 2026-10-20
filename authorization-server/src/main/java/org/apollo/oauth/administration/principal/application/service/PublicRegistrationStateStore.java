package org.apollo.oauth.administration.principal.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Collections;
import org.apollo.security.keyring.api.VerificationSecretCipher;
import java.util.UUID;
import java.util.List;
import java.util.ArrayList;
import java.util.Base64;
import org.apollo.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.apollo.oauth.administration.shared.contract.application.TenantLoginMethod;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 公共注册与密码重置状态存储
 * </p>
 * <p>
 * 使用 Redis 保存短生命周期状态与用途加密验证码，并绑定租户和账号标识，保证验证码只能被消费一次。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:20:00
 */
@Service
public class PublicRegistrationStateStore {
    private static final String PREFIX = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "public-registration:";
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final int MAX_VERIFICATION_ATTEMPTS = 5;
    private static final int MAX_CODE_SENDS = 3;
    private static final Duration SEND_COOLDOWN = Duration.ofSeconds(60);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DefaultRedisScript<String> CONSUME_VERIFIED = consumeScript();
    private static final DefaultRedisScript<String> CLAIM_PASSWORD = claimPasswordScript();
    private static final DefaultRedisScript<Long> ISSUE_CODE = issueCodeScript();

    private final RedisOps redisOps;
    private final ObjectMapper objectMapper;
    private final VerificationSecretCipher secretCipher;

    /**
     * 创建公共注册状态存储
     *
     * @param redisOps     Redis 操作组件
     * @param objectMapper JSON 序列化器
     * @param secretCipher 既有 verification 用途加密能力，不接触密钥材料
     */
    public PublicRegistrationStateStore(RedisOps redisOps, ObjectMapper objectMapper,
                                        VerificationSecretCipher secretCipher) {
        this.redisOps = redisOps;
        this.objectMapper = objectMapper;
        this.secretCipher = secretCipher;
    }

    /**
     * 创建未绑定账号标识的流程状态
     *
     * @param tenant  租户 ID
     * @param method  验证方式
     * @param purpose 流用途
     * @return 状态 ID
     */
    public String create(String tenant, String method, String purpose) {
        return create(tenant, method, purpose, null);
    }

    /**
     * 创建已绑定账号标识摘要的流程状态
     *
     * @param tenant     租户 ID
     * @param method     验证方式
     * @param purpose    流用途
     * @param identifier 账号标识
     * @return 状态 ID
     */
    public String create(String tenant, String method, String purpose, String identifier) {
        String id = UUID.randomUUID().toString();
        put(id, new State(tenant, method, purpose, identifier == null ? null : hash(identifier),
                System.currentTimeMillis() + TTL.toMillis()));
        return id;
    }

    /**
     * 创建固定恢复主体和已验证渠道的重置流程；未知账号保存同形虚拟流程。
     *
     * @param tenant         已验证的租户标识
     * @param identifier     规范化的账号标识
     * @param subjectId      同租户固定内部主体标识
     * @param subjectVersion 启动时的用户版本；虚拟流程可为空
     * @param verifiedEmail  受控读取的已验证邮箱；虚拟流程可为空
     * @return 同结构的重置流程标识，不公开账号是否存在
     */
    public String createReset(String tenant, String identifier, Long subjectId, Integer subjectVersion, String verifiedEmail) {
        State state = new State(tenant, "email", "password-reset", hash(identifier),
                System.currentTimeMillis() + TTL.toMillis());
        state.subjectId = subjectId;
        state.subjectVersion = subjectVersion;
        state.recoveryChannelHash = verifiedEmail == null ? null : hash(verifiedEmail);
        String id = UUID.randomUUID().toString();
        put(id, state);
        return id;
    }

    /**
     * 读取匹配入口绑定的重置快照；仅供核对恢复主体，不授权数据库写入。
     *
     * @param id         服务端流程标识
     * @param tenant     已验证的租户标识
     * @param identifier 规范化的账号标识
     * @return 入口绑定匹配且未过期的流程快照；校验失败返回空
     */
    public Optional<State> resetState(String id, String tenant, String identifier) {
        if (blank(id) || blank(tenant) || blank(identifier)) {
            return Optional.empty();
        }
        try {
            String value = raw(id);
            if (value == null) {
                return Optional.empty();
            }
            State state = objectMapper.readValue(value, State.class);
            return !state.expired() && tenant.equals(state.tenant) && "password-reset".equals(state.purpose)
                    && "email".equals(state.method) && hash(identifier).equals(state.identifierHash)
                    ? Optional.of(state) : Optional.empty();
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    /**
     * 以固定渠道摘要核验当前可信邮箱，不接受调用者替换收件人。
     *
     * @param state 已验证入口绑定的流程快照
     * @param email 当前受控读取的可信明文邮箱
     * @return 可信邮箱与固定渠道摘要一致时返回 true，否则返回 false
     */
    public boolean matchesRecoveryChannel(State state, String email) {
        return state != null && email != null && hash(email).equals(state.recoveryChannelHash);
    }

    /**
     * 为指定账号标识签发验证码
     *
     * @param id         状态 ID
     * @param tenant     租户 ID
     * @param identifier 账号标识
     * @param purpose    入口固定的用途，必须与权威状态一致
     * @param method     入口固定的验证方式
     * @return 签发成功时返回验证码
     */
    public Optional<String> issueCode(String id, String tenant, String identifier, String purpose, String method) {
        if (blank(id) || blank(tenant) || blank(identifier) || blank(purpose)
                || !TenantLoginMethod.EMAIL.wireValue().equals(method)) {
            return Optional.empty();
        }
        String currentStateJson = raw(id);
        if (currentStateJson == null) {
            return Optional.empty();
        }
        State state;
        try {
            state = objectMapper.readValue(currentStateJson, State.class);
        } catch (Exception exception) {
            return Optional.empty();
        }
        if (!tenant.equals(state.tenant) || !purpose.equals(state.purpose)
                || !method.equals(state.method) || state.expired() || state.sendCount >= MAX_CODE_SENDS
                || state.nextSendAt > System.currentTimeMillis() || state.processing) {
            return Optional.empty();
        }
        String identifierHash = hash(identifier);
        if (state.identifierHash != null && !state.identifierHash.equals(identifierHash)) {
            return Optional.empty();
        }
        state.identifierHash = identifierHash;
        // 预留发送即消耗预算；更新后的快照必须不同，使并发首次发送只有一名胜者。
        state.sendCount++;
        state.nextSendAt = System.currentTimeMillis() + SEND_COOLDOWN.toMillis();
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        try {
            Long issued = redisOps.getStringRedisTemplate().execute(ISSUE_CODE,
                    Arrays.asList(key(id), codeKey(id), attemptKey(id)),
                    currentStateJson,
                    secretCipher.encrypt(verificationValue(id, state, code)),
                    objectMapper.writeValueAsString(state));
            return Long.valueOf(1L).equals(issued) ? Optional.of(code) : Optional.empty();
        } catch (Exception exception) {
            return Optional.empty();
        }
    }

    /**
     * 原子校验并一次性消费验证码状态
     *
     * @param id         状态 ID
     * @param tenant     租户 ID
     * @param identifier 账号标识
     * @param code       验证码
     * @param purpose    入口固定的用途；不匹配不得消费或计错
     * @param method     入口固定的验证方式
     * @return 校验通过时返回流程状态
     */
    public Optional<State> consumeVerified(String id, String tenant, String identifier, String code,
                                           String purpose, String method) {
        if (blank(id) || blank(tenant) || blank(identifier) || blank(code) || blank(purpose) || blank(method)) {
            return Optional.empty();
        }
        String currentStateJson = raw(id);
        if (currentStateJson == null) {
            return Optional.empty();
        }
        String stateJson;
        try {
            State current = objectMapper.readValue(currentStateJson, State.class);
            if (!tenant.equals(current.tenant) || !purpose.equals(current.purpose)
                    || !method.equals(current.method) || !hash(identifier).equals(current.identifierHash)
                    || current.expired() || current.processing) {
                return Optional.empty();
            }
            String envelope = redisOps.getStringRedisTemplate().opsForValue().get(codeKey(id));
            if (envelope == null) {
                return Optional.empty();
            }
            // 解密后比较完整绑定，Lua 再 CAS 当前密文，防止解密期间重发导致旧码被消费。
            boolean matches = MessageDigest.isEqual(
                    secretCipher.decrypt(envelope).getBytes(StandardCharsets.UTF_8),
                    verificationValue(id, current, code).getBytes(StandardCharsets.UTF_8));
            stateJson = redisOps.getStringRedisTemplate().execute(CONSUME_VERIFIED,
                    Arrays.asList(key(id), codeKey(id), attemptKey(id)),
                    envelope, String.valueOf(MAX_VERIFICATION_ATTEMPTS), tenant, purpose, method,
                    hash(identifier), String.valueOf(System.currentTimeMillis()),
                    matches ? "1" : "0", currentStateJson);
        } catch (Exception exception) {
            // Redis、序列化或密钥不可用均不能退回弱摘要验证。
            return Optional.empty();
        }
        if (stateJson == null) {
            return Optional.empty();
        }
        try {
            State state = objectMapper.readValue(stateJson, State.class);
            if (state.expired() || !tenant.equals(state.tenant) || !purpose.equals(state.purpose)
                    || !method.equals(state.method) || !hash(identifier).equals(state.identifierHash)) {
                return Optional.empty();
            }
            return Optional.of(state);
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    /**
     * 校验一次验证码并原子固定 PROCESSING 证明；同请求重试只比较固定证明，不再消费验证码。
     * 调用前必须通过浏览器、CSRF、动作票据和请求预算；业务字段不得遗漏完整密码或授权输入。
     * 失败或竞争返回空，不重建盐、不延长截止，不写数据库或投递邮件。
     *
     * @param id            服务端流程标识
     * @param tenant        已验证的租户标识
     * @param identifier    规范化的账号标识
     * @param code          本次输入的验证码
     * @param purpose       固定入口用途
     * @param method        入口固定验证方式
     * @param requestFields 参与固定比较的完整业务字段，必须包含密码及授权输入
     * @return 请求证明和账号绑定均已固定的 PROCESSING 快照；校验或竞争失败返回空
     */
    public Optional<State> claimProcessing(String id, String tenant, String identifier, String code,
                                            String purpose, String method, List<String> requestFields) {
        if (blank(id) || blank(tenant) || blank(identifier) || blank(code) || blank(purpose) || blank(method)) {
            return Optional.empty();
        }
        String snapshot = raw(id);
        if (snapshot == null) {
            return Optional.empty();
        }
        try {
            State state = objectMapper.readValue(snapshot, State.class);
            if (state.expired() || !tenant.equals(state.tenant) || !purpose.equals(state.purpose)
                    || !method.equals(state.method) || !hash(identifier).equals(state.identifierHash)) {
                return Optional.empty();
            }
            List<String> fields = new ArrayList<>(Arrays.asList(id, tenant, purpose, method, state.identifierHash,
                    String.valueOf(state.subjectId), String.valueOf(state.subjectVersion),
                    String.valueOf(state.recoveryChannelHash), code));
            fields.addAll(requestFields);
            if (state.processing) {
                boolean matches = PublicAccountRequestVerifier.matches(state.verifierVersion, fields,
                        Base64.getDecoder().decode(state.verifierSalt), Base64.getDecoder().decode(state.requestVerifier));
                // 慢速比较期间票据恢复等状态变化同样参与竞争，不能用旧快照授予执行权。
                return matches && compareAndSet(id, snapshot, state) ? Optional.of(state) : Optional.empty();
            }
            String envelope = redisOps.getStringRedisTemplate().opsForValue().get(codeKey(id));
            if (envelope == null) {
                return Optional.empty();
            }
            boolean matches = MessageDigest.isEqual(secretCipher.decrypt(envelope).getBytes(StandardCharsets.UTF_8),
                    verificationValue(id, state, code).getBytes(StandardCharsets.UTF_8));
            String processingJson = "";
            if (matches) {
                byte[] salt = PublicAccountRequestVerifier.newSalt();
                state.processing = true;
                state.verifierVersion = PublicAccountRequestVerifier.VERSION;
                state.verifierSalt = Base64.getEncoder().encodeToString(salt);
                state.requestVerifier = Base64.getEncoder().encodeToString(PublicAccountRequestVerifier.derive(fields, salt));
                processingJson = objectMapper.writeValueAsString(state);
            }
            String claimed = redisOps.getStringRedisTemplate().execute(CONSUME_VERIFIED,
                    Arrays.asList(key(id), codeKey(id), attemptKey(id)), envelope,
                    String.valueOf(MAX_VERIFICATION_ATTEMPTS), tenant, purpose, method, hash(identifier),
                    String.valueOf(System.currentTimeMillis()), matches ? "1" : "0", snapshot, processingJson);
            return claimed == null ? Optional.empty() : Optional.of(state);
        } catch (Exception unavailable) {
            return Optional.empty();
        }
    }

    /**
     * 原子进入密码注册的 PROCESSING 状态并固定完整请求证明；不需要验证码键。
     * 调用前必须通过策略、格式、限流、浏览器、CSRF 和动作票据；后续同绑定重试只能复现同一请求。
     *
     * @param id            服务端流程标识
     * @param tenant        已验证的租户标识
     * @param identifier    规范化的用户名
     * @param purpose       固定入口用途
     * @param method        入口固定注册方式
     * @param requestFields 参与固定比较的完整业务字段，必须包含密码及授权输入
     * @return 请求证明已固定的 PROCESSING 快照；校验或竞争失败返回空
     */
    public Optional<State> claimPasswordProcessing(String id, String tenant, String identifier,
                                                    String purpose, String method, List<String> requestFields) {
        if (blank(id) || blank(tenant) || blank(identifier) || blank(purpose) || blank(method)) {
            return Optional.empty();
        }
        String snapshot = raw(id);
        if (snapshot == null) {
            return Optional.empty();
        }
        try {
            String identifierHash = hash(identifier);
            State state = objectMapper.readValue(snapshot, State.class);
            // 直启密码流程在 start 阶段没有账号输入；首次 COMPLETE 原子绑定用户名，
            // 已绑定流程则拒绝任何标识替换，防止同一浏览器凭证切换提交主体。
            boolean identifierMatches = state.identifierHash == null || identifierHash.equals(state.identifierHash);
            if (state.expired() || !identifierMatches || !tenant.equals(state.tenant)
                    || !purpose.equals(state.purpose) || !method.equals(state.method)) {
                return Optional.empty();
            }
            List<String> fields = new ArrayList<>(Arrays.asList(id, tenant, purpose, method, identifierHash,
                    String.valueOf(state.subjectId), String.valueOf(state.subjectVersion),
                    String.valueOf(state.recoveryChannelHash), "password-registration-claim-v1"));
            fields.addAll(requestFields);
            if (state.processing) {
                boolean matches = PublicAccountRequestVerifier.matches(state.verifierVersion, fields,
                        Base64.getDecoder().decode(state.verifierSalt),
                        Base64.getDecoder().decode(state.requestVerifier));
                return matches && compareAndSet(id, snapshot, state) ? Optional.of(state) : Optional.empty();
            }
            byte[] salt = PublicAccountRequestVerifier.newSalt();
            state.processing = true;
            state.identifierHash = identifierHash;
            state.verifierVersion = PublicAccountRequestVerifier.VERSION;
            state.verifierSalt = Base64.getEncoder().encodeToString(salt);
            state.requestVerifier = Base64.getEncoder().encodeToString(
                    PublicAccountRequestVerifier.derive(fields, salt));
            String claimed = redisOps.getStringRedisTemplate().execute(CLAIM_PASSWORD,
                    Arrays.asList(key(id), codeKey(id), attemptKey(id)), snapshot,
                    objectMapper.writeValueAsString(state), String.valueOf(System.currentTimeMillis()));
            if (claimed == null) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(claimed, State.class));
        } catch (Exception unavailable) {
            return Optional.empty();
        }
    }

    /**
     * 初始化浏览器绑定，只能为尚未绑定的新流程执行一次。
     *
     * @param id      服务端新流程 ID
     * @param tenant  路径租户
     * @param purpose 固定入口用途
     * @param browser 高熵匿名 Cookie 原文
     * @return 仅此响应交付的 CSRF 和动作凭证；竞争或依赖失败返回空
     */
    public Optional<Map<String, Object>> bindBrowser(String id, String tenant, String purpose, String browser) {
        if (!PublicAccountOpaqueCredential.digest(browser).isPresent()) {
            return Optional.empty();
        }
        String snapshot = raw(id);
        if (snapshot == null) {
            return Optional.empty();
        }
        try {
            State state = objectMapper.readValue(snapshot, State.class);
            if (!tenant.equals(state.tenant) || !purpose.equals(state.purpose) || state.expired()
                    || state.browserDigest != null) {
                return Optional.empty();
            }
            String csrf = PublicAccountOpaqueCredential.generate();
            state.browserDigest = PublicAccountOpaqueCredential.digest(browser).get();
            state.csrfDigest = PublicAccountOpaqueCredential.digest(csrf).get();
            Map<String, Object> result = rotateTicket(state, TenantLoginMethod.PASSWORD.wireValue().equals(state.method)
                    ? "COMPLETE" : "SEND_CODE");
            result.put("csrfToken", csrf);
            return compareAndSet(id, snapshot, state) ? Optional.of(result) : Optional.empty();
        } catch (Exception exception) {
            return Optional.empty();
        }
    }

    /**
     * 原子消费当前动作凭证并换发后继凭证；恢复仅校验 Cookie/CSRF，不能触发投递或账号修改。
     *
     * @param id       流程 ID
     * @param tenant   路径租户
     * @param purpose  固定入口用途
     * @param browser  匿名 Cookie
     * @param csrf     独立 CSRF 证明
     * @param ticket   当前 opaque 动作凭证，恢复时可为空
     * @param action   后端固定的 SEND_CODE 或 COMPLETE 动作
     * @param recovery 是否仅恢复动作凭证
     * @return 后继动作凭证；绑定、期限、动作或并发竞争失败返回空
     */
    public Optional<Map<String, Object>> claimBrowser(String id, String tenant, String purpose,
                                                      String browser, String csrf, String ticket,
                                                      String action, boolean recovery) {
        if ((!"SEND_CODE".equals(action) && !"COMPLETE".equals(action))
                || !PublicAccountOpaqueCredential.digest(browser).isPresent()
                || !PublicAccountOpaqueCredential.digest(csrf).isPresent()) {
            return Optional.empty();
        }
        String snapshot = raw(id);
        if (snapshot == null) {
            return Optional.empty();
        }
        try {
            State state = objectMapper.readValue(snapshot, State.class);
            if (!tenant.equals(state.tenant) || !purpose.equals(state.purpose) || state.expired()
                    || !PublicAccountOpaqueCredential.digest(browser).get().equals(state.browserDigest)
                    || !PublicAccountOpaqueCredential.digest(csrf).get().equals(state.csrfDigest)) {
                return Optional.empty();
            }
            if (state.processing && !"COMPLETE".equals(action)) {
                return Optional.empty();
            }
            if (!recovery && (state.ticketExpiresAt <= System.currentTimeMillis()
                    || !action.equals(state.ticketAction)
                    || !PublicAccountOpaqueCredential.digest(ticket).map(value -> value.equals(state.ticketDigest)).orElse(false))) {
                return Optional.empty();
            }
            // 恢复不会重新验码、写账号或刷新硬 TTL；只能旋转当前许可，使丢失响应中的旧票据失效。
            String next = recovery ? action : ("SEND_CODE".equals(action) ? "COMPLETE" : action);
            Map<String, Object> result = rotateTicket(state, next);
            return compareAndSet(id, snapshot, state) ? Optional.of(result) : Optional.empty();
        } catch (Exception exception) {
            return Optional.empty();
        }
    }

    /** 只保存凭证摘要和动作序号；不延长整个流程的固定硬期限。 */
    private Map<String, Object> rotateTicket(State state, String action) {
        String ticket = PublicAccountOpaqueCredential.generate();
        state.ticketDigest = PublicAccountOpaqueCredential.digest(ticket).get();
        state.ticketAction = action;
        state.ticketExpiresAt = Math.min(state.expiresAt, System.currentTimeMillis() + 120_000L);
        state.sequence++;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("actionTicket", ticket);
        result.put("ticketExpiresAt", state.ticketExpiresAt);
        result.put("nextAction", action);
        result.put("protocolVersion", 1);
        return result;
    }

    /** 使用完整快照竞争序号，浏览器恢复与发码/消费都在同一个状态键上串行决胜。 */
    private boolean compareAndSet(String id, String expected, State state) throws Exception {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>(
                "if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0; end; "
                        + "local ttl=redis.call('PTTL', KEYS[1]); if ttl<=0 then return 0; end; "
                        + "redis.call('SET', KEYS[1], ARGV[2], 'PX', ttl); return 1;", Long.class);
        return Long.valueOf(1).equals(redisOps.getStringRedisTemplate().execute(script,
                Collections.singletonList(key(id)), expected, objectMapper.writeValueAsString(state)));
    }

    /**
     * 作废指定流程状态与验证码
     *
     * @param id 状态 ID
     */
    public void invalidate(String id) {
        redisOps.del(key(id), codeKey(id), attemptKey(id));
    }

    /**
     * 读取流程状态原始 JSON
     *
     * @param id 状态 ID
     * @return 原始 JSON；不存在或 Redis 异常时返回 {@code null}
     */
    private String raw(String id) {
        try {
            return redisOps.getStringRedisTemplate().opsForValue().get(key(id));
        } catch (Exception ignored) {
            return null;
        }
    }

    /**
     * 保存流程状态
     *
     * @param id    状态 ID
     * @param state 流程状态
     */
    private void put(String id, State state) {
        try {
            redisOps.getStringRedisTemplate().opsForValue().set(key(id), objectMapper.writeValueAsString(state), TTL);
        } catch (Exception exception) {
            throw new IllegalStateException("registration state unavailable", exception);
        }
    }

    /**
     * 编码受加密保护的验证码和完整流程绑定；JSON 数组消除分隔符歧义。
     *
     * @param id    权威流程 ID
     * @param state 已校验的流程快照
     * @param code  仅在内存中处理的验证码
     * @return 待加密明文，不得持久化或记录日志
     */
    private String verificationValue(String id, State state, String code) {
        try {
            return objectMapper.writeValueAsString(Arrays.asList("public-account-code-v2", id,
                    state.tenant, state.purpose, state.method, state.identifierHash,
                    state.subjectId, state.subjectVersion, state.recoveryChannelHash, code));
        } catch (Exception exception) {
            throw new IllegalStateException("verification encoding unavailable", exception);
        }
    }

    /**
     * 计算 SHA-256 摘要
     *
     * @param value 原始值
     * @return 十六进制摘要
     */
    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.trim().getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                result.append(String.format("%02x", b));
            }
            return result.toString();
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    /**
     * 创建原子消费验证码的 Redis 脚本
     *
     * @return Redis 脚本
     */
    private static DefaultRedisScript<String> consumeScript() {
        DefaultRedisScript<String> script = new DefaultRedisScript<>();
        script.setResultType(String.class);
        // 绑定先于错误计数和删除检查；跨用途或跨账号请求不得破坏合法流程。
        script.setScriptText("local state = redis.call('GET', KEYS[1]); "
                + "local expected = redis.call('GET', KEYS[2]); "
                + "if not state or not expected or state ~= ARGV[9] or expected ~= ARGV[1] then return nil; end; "
                + "local data = cjson.decode(state); "
                + "if data.tenant ~= ARGV[3] or data.purpose ~= ARGV[4] or data.method ~= ARGV[5] "
                + "or data.identifierHash ~= ARGV[6] or tonumber(data.expiresAt) <= tonumber(ARGV[7]) "
                + "then return nil; end; "
                + "local ttl = redis.call('PTTL', KEYS[1]); if ttl <= 0 then return nil; end; "
                + "if ARGV[8] ~= '1' then local attempts = redis.call('INCR', KEYS[3]); "
                + "if attempts == 1 then redis.call('PEXPIRE', KEYS[3], ttl); end; "
                + "if attempts >= tonumber(ARGV[2]) then redis.call('DEL', KEYS[1], KEYS[2], KEYS[3]); end; return nil; end; "
                + "if ARGV[10] and ARGV[10] ~= '' then redis.call('SET', KEYS[1], ARGV[10], 'PX', ttl); "
                + "redis.call('DEL', KEYS[2]); return ARGV[10]; end; "
                + "redis.call('DEL', KEYS[1], KEYS[2], KEYS[3]); return state;");
        return script;
    }

    /**
     * 创建密码注册进入 PROCESSING 的 CAS 脚本
     *
     * @return Redis 脚本
     */
    private static DefaultRedisScript<String> claimPasswordScript() {
        DefaultRedisScript<String> script = new DefaultRedisScript<>();
        script.setResultType(String.class);
        // 同一状态快照只允许一个密码请求进入 PROCESSING；清理遗留验证码键，避免后续方式混用。
        script.setScriptText("local state = redis.call('GET', KEYS[1]); "
                + "if not state or state ~= ARGV[1] then return nil; end; "
                + "local ttl = redis.call('PTTL', KEYS[1]); if ttl <= 0 then return nil; end; "
                + "redis.call('SET', KEYS[1], ARGV[2], 'PX', ttl); "
                + "redis.call('DEL', KEYS[2], KEYS[3]); return ARGV[2];");
        return script;
    }

    /**
     * 创建原子签发验证码的 Redis 脚本
     *
     * @return Redis 脚本
     */
    private static DefaultRedisScript<Long> issueCodeScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        // 只沿用剩余期限；重发既不续期，也不删除累计错误预算。
        script.setScriptText("local state = redis.call('GET', KEYS[1]); "
                + "if not state or state ~= ARGV[1] then return 0; end; "
                + "local ttl = redis.call('PTTL', KEYS[1]); if ttl <= 0 then return 0; end; "
                + "redis.call('SET', KEYS[1], ARGV[3], 'PX', ttl); "
                + "redis.call('SET', KEYS[2], ARGV[2], 'PX', ttl); return 1;");
        return script;
    }

    /**
     * 判断值是否为空白
     *
     * @param value 输入值
     * @return 为空白时返回 {@code true}
     */
    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * 构造状态键
     *
     * @param id 状态 ID
     * @return 状态键
     */
    private String key(String id) {
        // 同流程多键必须使用同一 Cluster hash tag；旧流程不迁移，部署切换时失效。
        return PREFIX + "{" + id + "}";
    }

    /**
     * 构造验证码键
     *
     * @param id 状态 ID
     * @return 验证码键
     */
    private String codeKey(String id) {
        return key(id) + ":code";
    }

    /**
     * 构造尝试次数键
     *
     * @param id 状态 ID
     * @return 尝试次数键
     */
    private String attemptKey(String id) {
        return key(id) + ":attempts";
    }

    /**
     * <p>
     * 公共账号流程状态
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-08-26 22:20:00
     */
    public static class State {
        public String tenant;
        public String method;
        public String purpose;
        public String identifierHash;
        /** 已验码并固定请求证明；该状态只能重试 COMPLETE，不能再发送验证码。 */
        public boolean processing;
        public String verifierVersion;
        public String verifierSalt;
        public String requestVerifier;
        /** 仅后端读取的恢复主体与渠道摘要；虚拟流程均为空。 */
        public Long subjectId;
        public Integer subjectVersion;
        public String recoveryChannelHash;
        public long expiresAt;
        /** 浏览器、独立 CSRF 和当前动作的高熵摘要，不保存原始秘密。 */
        public String browserDigest;
        public String csrfDigest;
        public String ticketDigest;
        public String ticketAction;
        public long ticketExpiresAt;
        public long sequence;
        /** 包含已预留但投递结果未知的发送次数，重试不得退还。 */
        public int sendCount;
        /** 下次允许发送的时间，不改变固定过期时间。 */
        public long nextSendAt;

        /**
         * 创建反序列化用流程状态
         */
        public State() {
        }

        /**
         * 创建流程状态
         *
         * @param tenant         租户 ID
         * @param method         验证方式
         * @param purpose        流程用途
         * @param identifierHash 账号标识摘要
         * @param expiresAt      过期时间戳
         */
        State(String tenant, String method, String purpose, String identifierHash, long expiresAt) {
            this.tenant = tenant;
            this.method = method;
            this.purpose = purpose;
            this.identifierHash = identifierHash;
            this.expiresAt = expiresAt;
        }

        /**
         * 判断流程状态是否过期
         *
         * @return 已过期时返回 {@code true}
         */
        boolean expired() {
            return System.currentTimeMillis() >= expiresAt;
        }
    }
}
