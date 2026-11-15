package com.github.sparkzxl.oauth.administration.principal.application.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

/**
 * 公开账号流程的随机凭证编码；不含业务声明，不需要签名密钥。
 *
 * <p>调用方只持久化摘要，必须在 Redis 原子操作中同时校验动作、期限和所有流程绑定。
 * 此类只保证凭证格式与熵，不提供身份、真人或消费授权。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
public final class PublicAccountOpaqueCredential {
    private static final int RANDOM_BYTES = 32;
    private static final int ENCODED_LENGTH = 43;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PublicAccountOpaqueCredential() {
    }

    /**
     * 生成一次性动作、匿名 Cookie 或 CSRF 的独立随机值。
     *
     * @return 仅可通过受保护响应交付的原文，不得写入日志或浏览器持久存储
     */
    public static String generate() {
        byte[] bytes = new byte[RANDOM_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * 校验规范编码并计算存储摘要；拒绝 padding、空白及未使用位的非规范编码。
     *
     * @param credential 未受信任的浏览器输入
     * @return 有效高熵格式的 SHA-256 十六进制摘要；非法输入返回空
     */
    public static Optional<String> digest(String credential) {
        if (credential == null || credential.length() != ENCODED_LENGTH
                || !credential.matches("[A-Za-z0-9_-]{43}")) {
            return Optional.empty();
        }
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(credential);
            if (decoded.length != RANDOM_BYTES || !credential.equals(
                    Base64.getUrlEncoder().withoutPadding().encodeToString(decoded))) {
                return Optional.empty();
            }
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(credential.getBytes(StandardCharsets.US_ASCII));
            StringBuilder result = new StringBuilder(64);
            for (byte value : digest) {
                result.append(Character.forDigit((value >>> 4) & 15, 16));
                result.append(Character.forDigit(value & 15, 16));
            }
            return Optional.of(result.toString());
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("credential digest unavailable", exception);
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
