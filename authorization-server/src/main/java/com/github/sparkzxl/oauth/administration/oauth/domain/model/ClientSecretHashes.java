package com.github.sparkzxl.oauth.administration.oauth.domain.model;

import com.github.sparkzxl.iam.core.util.DigestAlgorithm;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 客户端密钥哈希（{@code {sha256}<hex>}）：应用客户端密钥展示镜像与哈希行一致性比对所用的同一套算法与格式。
 *
 * <p>镜像是否可展示，取决于「明文的哈希是否等于某条有效密钥行的哈希」，因此比对必须与签发时写入的格式逐字节一致；
 * 格式在此收敛为唯一定义，签发与策略播种都委托到这里，避免多份拼接实现漂移后互相认不出。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-09
 */
public final class ClientSecretHashes {

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private ClientSecretHashes() {
    }

    /**
     * 计算客户端密钥哈希。
     *
     * @param rawSecret 密钥明文
     * @return {@code {sha256}} 前缀的小写十六进制摘要
     */
    public static String sha256(String rawSecret) {
        try {
            byte[] digest = MessageDigest.getInstance(DigestAlgorithm.SHA_256.jcaName())
                    .digest(rawSecret.getBytes(StandardCharsets.UTF_8));
            char[] text = new char[8 + digest.length * 2];
            text[0] = '{';
            text[1] = 's';
            text[2] = 'h';
            text[3] = 'a';
            text[4] = '2';
            text[5] = '5';
            text[6] = '6';
            text[7] = '}';
            for (int index = 0; index < digest.length; index++) {
                int value = digest[index] & 0xff;
                text[8 + index * 2] = HEX[value >>> 4];
                text[9 + index * 2] = HEX[value & 0x0f];
            }
            return new String(text);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 must be available", exception);
        }
    }

    /**
     * 判断明文是否与存储哈希匹配（常量时间比较，任一侧为空即不匹配）。
     *
     * @param rawSecret  密钥明文
     * @param storedHash 存储的密钥哈希
     * @return 匹配返回 true
     */
    public static boolean matches(String rawSecret, String storedHash) {
        if (rawSecret == null || storedHash == null || storedHash.isEmpty()) {
            return false;
        }
        return MessageDigest.isEqual(sha256(rawSecret).getBytes(StandardCharsets.UTF_8),
                storedHash.getBytes(StandardCharsets.UTF_8));
    }
}
