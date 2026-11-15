package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.TreeMap;

/**
 * operationHash 计算器（051 方案 §4.2）。
 *
 * <p>{@code operationHash = sha256Hex("v1" | operationType | operationReference
 * | 按 hashParams 名称排序后 "name=value" 依次拼接)}。参数值先经
 * {@link SensitiveOperationParamCanonicalizer} 归一再拼接；挑战创建与执行守卫两侧
 * 分别计算，前端不接触 hash。验证通过后修改任何参数都会使 hash 失配而拒绝执行。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public final class SensitiveOperationHashCalculator {

    private static final String VERSION = "v1";
    private static final String SEPARATOR = "|";

    private SensitiveOperationHashCalculator() {
    }

    /**
     * 计算操作哈希。
     *
     * @param operationType      场景名称（注册表枚举名）
     * @param operationReference 操作引用
     * @param hashParams         参与哈希的参数名清单（来自注册表声明）
     * @param params             请求参数；缺失的声明参数按空串参与哈希
     * @return 64 位十六进制哈希
     * @throws IllegalArgumentException 场景、引用或参数名清单为空时抛出
     */
    public static String compute(String operationType, String operationReference,
                                 java.util.Set<String> hashParams, Map<String, String> params) {
        if (operationType == null || operationType.trim().isEmpty()
                || operationReference == null || operationReference.trim().isEmpty()) {
            throw new IllegalArgumentException("operation type and reference are required");
        }
        if (hashParams == null || hashParams.isEmpty()) {
            throw new IllegalArgumentException("hash params must be declared by the catalog");
        }
        TreeMap<String, String> sorted = new TreeMap<>();
        for (String name : hashParams) {
            String key = name == null ? "" : name.trim();
            if (key.isEmpty()) {
                throw new IllegalArgumentException("hash param name must not be blank");
            }
            String raw = params == null ? null : params.get(name);
            sorted.put(key, SensitiveOperationParamCanonicalizer.canonicalize(raw));
        }
        StringBuilder material = new StringBuilder()
                .append(VERSION).append(SEPARATOR)
                .append(operationType.trim()).append(SEPARATOR)
                .append(operationReference.trim());
        for (Map.Entry<String, String> entry : sorted.entrySet()) {
            material.append(SEPARATOR).append(entry.getKey()).append('=').append(entry.getValue());
        }
        return sha256Hex(material.toString());
    }

    private static String sha256Hex(String material) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(material.getBytes(StandardCharsets.UTF_8));
            StringBuilder value = new StringBuilder(digest.length * 2);
            for (byte item : digest) {
                value.append(String.format("%02x", item));
            }
            return value.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
