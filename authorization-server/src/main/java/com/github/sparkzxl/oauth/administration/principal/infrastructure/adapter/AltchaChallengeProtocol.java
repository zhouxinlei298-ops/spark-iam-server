package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * <p>
 * ALTCHA v2 挑战协议的宿主内自实现：服务端随机选取 [0, maxnumber] 内的解并发布其哈希，
 * 浏览器暴力求解后回传；服务端以 HMAC-SHA256 防篡改、服务端 Clock 判过期、重算哈希防伪造、
 * 绑定比对防跨用，一次性消费由适配器在 Redis 完成。全程无外部调用，算法仅依赖 JDK。
 * </p>
 *
 * <p>挑战 JSON 字段：{@code algorithm/challenge/maxnumber/salt/expiresAt/binding/signature}；
 * 应答在挑战 JSON 基础上追加 {@code number} 后整体 Base64 编码。签名输入为固定顺序的
 * 规范化串，覆盖全部挑战字段与租户/用途/流程/动作绑定。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-23 20:00:00
 */
final class AltchaChallengeProtocol {

    /** 挑战 JSON 与应答的最大长度，防止恶意大报文消耗解析资源。 */
    private static final int MAX_PAYLOAD_CHARS = 4096;
    private static final String ALGORITHM = "SHA-256";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final char SEPARATOR = '\n';

    private final Clock clock;
    private final byte[] secret;
    private final long maxnumber;
    private final long expiresInSeconds;
    private final ObjectMapper objectMapper;
    private final SecureRandom random = new SecureRandom();

    /**
     * 创建协议实现
     *
     * @param clock           服务端时钟，过期判定唯一来源
     * @param secret          HMAC 密钥字节，来自部署配置，不得为空
     * @param maxnumber       求解空间上限，正数
     * @param expiresInSeconds 挑战有效期秒数，正数
     * @param objectMapper    JSON 序列化器
     * @throws IllegalArgumentException 参数非法时抛出
     */
    AltchaChallengeProtocol(Clock clock, byte[] secret, long maxnumber, long expiresInSeconds,
                            ObjectMapper objectMapper) {
        if (secret == null || secret.length < 32) {
            throw new IllegalArgumentException("altcha hmac secret must be at least 32 bytes");
        }
        if (maxnumber <= 0 || maxnumber > 1_000_000_000L || expiresInSeconds <= 0) {
            throw new IllegalArgumentException("altcha difficulty and expiry must be positive and bounded");
        }
        this.clock = clock;
        this.secret = secret.clone();
        this.maxnumber = maxnumber;
        this.expiresInSeconds = expiresInSeconds;
        this.objectMapper = objectMapper;
    }

    /**
     * 校验结果分类；除 VERIFIED 外均对外按统一拒绝处理
     */
    enum Outcome {
        /** 全部校验通过 */
        VERIFIED,
        /** 报文缺失、超长、编码或字段非法 */
        MALFORMED,
        /** HMAC 签名不匹配 */
        BAD_SIGNATURE,
        /** 已过期 */
        EXPIRED,
        /** 租户/用途/流程/动作绑定与权威状态不符 */
        BINDING_MISMATCH,
        /** 求解值缺失、越界或哈希不匹配 */
        WRONG_SOLUTION
    }

    /**
     * 校验结果
     */
    static final class Result {
        /** 校验分类 */
        final Outcome outcome;
        /** 挑权威哈希十六进制串，仅 VERIFIED 时非空，用作一次性消费键 */
        final String challengeHex;

        private Result(Outcome outcome, String challengeHex) {
            this.outcome = outcome;
            this.challengeHex = challengeHex;
        }
    }

    /**
     * 签发绑定当前流程与动作的挑战
     *
     * @param tenant  路径租户
     * @param purpose 注册或密码重置用途
     * @param flowId  权威流程 ID
     * @param action  后端固定动作
     * @return 挑战 JSON 字符串
     */
    String issue(String tenant, String purpose, String flowId, String action) {
        byte[] saltBytes = new byte[16];
        random.nextBytes(saltBytes);
        String salt = Base64.getUrlEncoder().withoutPadding().encodeToString(saltBytes);
        long expiresAt = clock.instant().getEpochSecond() + expiresInSeconds;
        long secretNumber = boundedRandom(maxnumber);
        String challengeHex = sha256Hex(salt + ":" + secretNumber);
        ObjectNode node = objectMapper.createObjectNode();
        node.put("algorithm", ALGORITHM);
        node.put("challenge", challengeHex);
        node.put("maxnumber", maxnumber);
        node.put("salt", salt);
        node.put("expiresAt", expiresAt);
        node.putObject("binding")
                .put("tenant", tenant).put("purpose", purpose)
                .put("flowId", flowId).put("action", action);
        node.put("signature", sign(challengeHex, salt, expiresAt, tenant, purpose, flowId, action));
        return node.toString();
    }

    /**
     * 校验浏览器应答：解析、验签、过期、绑定、求解哈希与数值边界依次判定
     *
     * @param response 浏览器提交的不可信 Base64 应答
     * @param tenant   权威租户
     * @param purpose  权威用途
     * @param flowId   权威流程 ID
     * @param action   权威动作
     * @return 校验结果；解析失败即 MALFORMED，后续步骤短路返回首个失败分类
     */
    Result verify(String response, String tenant, String purpose, String flowId, String action) {
        if (response == null || response.isEmpty() || response.length() > MAX_PAYLOAD_CHARS) {
            return failure(Outcome.MALFORMED);
        }
        JsonNode node = parse(response);
        if (node == null || !hasText(node, "algorithm") || !hasText(node, "challenge")
                || !hasText(node, "salt") || !hasText(node, "signature")
                || !node.hasNonNull("maxnumber") || !node.hasNonNull("expiresAt")
                || !(node.path("binding").isObject())) {
            return failure(Outcome.MALFORMED);
        }
        if (!ALGORITHM.equals(node.get("algorithm").asText())) {
            return failure(Outcome.MALFORMED);
        }
        String challengeHex = node.get("challenge").asText();
        String salt = node.get("salt").asText();
        long maxnumberValue = node.get("maxnumber").asLong(-1L);
        long expiresAt = node.get("expiresAt").asLong(-1L);
        JsonNode binding = node.get("binding");
        if (challengeHex.length() != 64 || salt.isEmpty() || salt.length() > 128
                || maxnumberValue <= 0 || expiresAt <= 0
                || !isHex(challengeHex)) {
            return failure(Outcome.MALFORMED);
        }
        byte[] provided = tryBase64Url(node.get("signature").asText());
        if (provided == null) {
            return failure(Outcome.MALFORMED);
        }
        byte[] expected = hmac(challengeHex, salt, expiresAt,
                binding.path("tenant").asText(), binding.path("purpose").asText(),
                binding.path("flowId").asText(), binding.path("action").asText());
        if (provided.length != expected.length || !MessageDigest.isEqual(provided, expected)) {
            return failure(Outcome.BAD_SIGNATURE);
        }
        if (clock.instant().getEpochSecond() >= expiresAt) {
            return failure(Outcome.EXPIRED);
        }
        if (!tenant.equals(binding.path("tenant").asText())
                || !purpose.equals(binding.path("purpose").asText())
                || !flowId.equals(binding.path("flowId").asText())
                || !action.equals(binding.path("action").asText())) {
            return failure(Outcome.BINDING_MISMATCH);
        }
        JsonNode number = node.get("number");
        if (number == null || !number.canConvertToLong() || !hasText(node, "number")) {
            return failure(Outcome.WRONG_SOLUTION);
        }
        long solution = number.asLong(-1L);
        if (solution < 0 || solution > maxnumberValue) {
            return failure(Outcome.WRONG_SOLUTION);
        }
        if (!challengeHex.equals(sha256Hex(salt + ":" + solution))) {
            return failure(Outcome.WRONG_SOLUTION);
        }
        return new Result(Outcome.VERIFIED, challengeHex);
    }

    /** 剩余有效期基准秒数，供适配器设置消费键 TTL。 */
    long expiresInSeconds() {
        return expiresInSeconds;
    }

    private JsonNode parse(String response) {
        try {
            return objectMapper.readTree(Base64.getDecoder().decode(response));
        } catch (java.io.IOException | RuntimeException exception) {
            return null;
        }
    }

    private static boolean hasText(JsonNode node, String field) {
        return node.hasNonNull(field) && !node.get(field).asText().isEmpty();
    }

    private static boolean isHex(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c < '0' || c > '9') && (c < 'a' || c > 'f')) {
                return false;
            }
        }
        return true;
    }

    private static byte[] tryBase64Url(String value) {
        try {
            return Base64.getUrlDecoder().decode(value);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private String sign(String challengeHex, String salt, long expiresAt,
                        String tenant, String purpose, String flowId, String action) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(hmac(challengeHex, salt, expiresAt, tenant, purpose, flowId, action));
    }

    private byte[] hmac(String challengeHex, String salt, long expiresAt,
                        String tenant, String purpose, String flowId, String action) {
        String canonical = ALGORITHM + SEPARATOR + challengeHex + SEPARATOR + salt + SEPARATOR + expiresAt
                + SEPARATOR + tenant + SEPARATOR + purpose + SEPARATOR + flowId + SEPARATOR + action;
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
            return mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException | java.security.InvalidKeyException exception) {
            throw new IllegalStateException("altcha hmac unavailable", exception);
        }
    }

    private String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance(ALGORITHM)
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte item : digest) {
                hex.append(Character.forDigit((item >> 4) & 0xF, 16))
                        .append(Character.forDigit(item & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("sha-256 unavailable", exception);
        }
    }

    /** Java 8 无 nextLong(bound)，按拒绝采样生成 [0, bound] 内均匀随机数。 */
    private long boundedRandom(long bound) {
        long exclusive = bound + 1;
        long mask = Long.highestOneBit(Math.max(1, exclusive - 1)) * 2 - 1;
        if (mask == -1L) {
            mask = Long.MAX_VALUE;
        }
        while (true) {
            long candidate = random.nextLong() & mask;
            if (candidate <= bound) {
                return candidate;
            }
        }
    }

    private static Result failure(Outcome outcome) {
        return new Result(outcome, null);
    }

    /** 防止密钥随适配器误序列化或泄漏到日志。 */
    @Override
    public String toString() {
        return "AltchaChallengeProtocol{maxnumber=" + maxnumber + ", expiresInSeconds=" + expiresInSeconds + "}";
    }
}
