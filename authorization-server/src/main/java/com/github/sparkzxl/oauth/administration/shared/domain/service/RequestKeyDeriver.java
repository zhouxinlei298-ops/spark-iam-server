package com.github.sparkzxl.oauth.administration.shared.domain.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.apache.commons.lang3.StringUtils;

/**
 * 通用请求键派生器。
 *
 * <p>本组件只解决一件事：把同一次创建请求的 {@code Idempotency-Key}，在明确
 * operation / scope / branch 作用域下派生成稳定摘要。它不理解租户、应用，也不负责
 * 业务标识前缀、格式校验和数据库唯一约束；这些边界由调用方业务规则承担。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-11-07
 */
public final class RequestKeyDeriver {

    private static final String CANONICAL_VERSION = "request-key-deriver:v1";
    private static final String OPERATION_PATTERN = "[a-z][a-z0-9_.:-]{2,63}";
    private static final String BRANCH_PATTERN = "[a-z0-9_.:-]{0,64}";

    private RequestKeyDeriver() {
    }

    /**
     * 归一化外部请求键。
     *
     * @param value HTTP Header 或内部传入的请求键
     * @return 去除首尾空白后的请求键
     */
    public static String normalize(String value) {
        String requestKey = StringUtils.trimToEmpty(value);
        ArgumentAssert.isTrue(requestKey.matches("[A-Za-z0-9][A-Za-z0-9._:-]{7,127}"),
                "请求幂等键必须为8到128位可见字符，且以字母或数字开头");
        return requestKey;
    }

    /**
     * 归一化可选请求键。
     *
     * @param value HTTP Header；调用方未携带时可为空
     * @return 归一化请求键；未携带时为 null
     */
    public static String normalizeOptional(String value) {
        return StringUtils.isBlank(value) ? null : normalize(value);
    }

    /**
     * 为同一请求内的不同派生目标构造稳定分支键。
     *
     * @param requestKey 归一化请求键
     * @param branch 分支标识
     * @return 子请求键
     */
    public static String branchRequestKey(String requestKey, String branch) {
        String normalizedRequestKey = normalize(requestKey);
        String normalizedBranch = StringUtils.trimToEmpty(branch).toLowerCase();
        ArgumentAssert.isTrue(normalizedBranch.matches(BRANCH_PATTERN), "请求键派生分支标识非法");
        return normalizedRequestKey + ":" + normalizedBranch;
    }

    /**
     * 开始定义一次派生用途。
     *
     * @param operation 调用方业务操作标识，例如 {@code example:create}
     * @return 派生定义构建器
     */
    public static Builder derivation(String operation) {
        return new Builder(operation);
    }

    /**
     * 派生十六进制摘要。
     *
     * @param derivation 派生定义
     * @param bitLength 摘要长度，8到256且必须按字节对齐
     * @return 小写十六进制摘要
     */
    public static String hex(Derivation derivation, int bitLength) {
        validateBitLength(bitLength);
        return hex(digest(derivation), bitLength);
    }

    /**
     * 派生无符号十进制摘要。
     *
     * @param derivation 派生定义
     * @param bitLength 摘要长度，8到256且必须按字节对齐
     * @return 无符号十进制字符串
     */
    public static String unsignedDecimal(Derivation derivation, int bitLength) {
        validateBitLength(bitLength);
        byte[] digest = digest(derivation);
        int byteLength = bitLength / 8;
        byte[] values = new byte[byteLength];
        System.arraycopy(digest, 0, values, 0, byteLength);
        return new BigInteger(1, values).toString(10);
    }

    private static byte[] digest(Derivation derivation) {
        String payload = CANONICAL_VERSION
                + "\noperation:" + lengthValue(derivation.operation())
                + "\nscope:" + lengthValue(derivation.scope())
                + "\nbranch:" + lengthValue(derivation.branch())
                + "\nrequest:" + lengthValue(derivation.requestKey());
        try {
            return MessageDigest.getInstance("SHA-256").digest(payload.getBytes(StandardCharsets.UTF_8));
        }
        catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static String lengthValue(String value) {
        return value.length() + ":" + value;
    }

    private static void validateBitLength(int bitLength) {
        ArgumentAssert.isTrue(bitLength >= 8 && bitLength <= 256 && bitLength % 8 == 0,
                "请求键派生长度必须为8到256且按字节对齐");
    }

    private static String hex(byte[] digest, int bitLength) {
        int byteLength = bitLength / 8;
        StringBuilder result = new StringBuilder(byteLength * 2);
        for (int index = 0; index < byteLength; index++) {
            result.append(Character.forDigit((digest[index] >> 4) & 0xF, 16));
            result.append(Character.forDigit(digest[index] & 0xF, 16));
        }
        return result.toString();
    }

    /** 派生用途定义。 */
    public static final class Derivation {
        private final String operation;
        private final String scope;
        private final String branch;
        private final String requestKey;

        private Derivation(Builder builder) {
            this.operation = builder.operation;
            this.scope = builder.scope;
            this.branch = builder.branch;
            this.requestKey = builder.requestKey;
        }

        public String operation() {
            return operation;
        }

        public String scope() {
            return scope;
        }

        public String branch() {
            return branch;
        }

        public String requestKey() {
            return requestKey;
        }
    }

    /** 派生用途构建器。 */
    public static final class Builder {
        private final String operation;
        private String scope = StringUtils.EMPTY;
        private String branch = StringUtils.EMPTY;
        private String requestKey;

        private Builder(String operation) {
            String normalizedOperation = StringUtils.trimToEmpty(operation).toLowerCase();
            ArgumentAssert.isTrue(normalizedOperation.matches(OPERATION_PATTERN),
                    "请求键派生操作标识非法");
            this.operation = normalizedOperation;
        }

        /**
         * 设置作用域，例如租户、聚合根或部署命名空间。
         *
         * @param value 作用域；平台级用途可为空
         * @return 构建器
         */
        public Builder scope(String value) {
            this.scope = StringUtils.trimToEmpty(value);
            return this;
        }

        /**
         * 设置同一聚合内的稳定分支。
         *
         * @param value 分支标识；可为空
         * @return 构建器
         */
        public Builder branch(String value) {
            String normalizedBranch = StringUtils.trimToEmpty(value).toLowerCase();
            ArgumentAssert.isTrue(normalizedBranch.matches(BRANCH_PATTERN),
                    "请求键派生分支标识非法");
            this.branch = normalizedBranch;
            return this;
        }

        /**
         * 设置请求键。
         *
         * @param value HTTP Header 或内部传入的请求键
         * @return 构建器
         */
        public Builder requestKey(String value) {
            this.requestKey = normalize(value);
            return this;
        }

        public Derivation build() {
            ArgumentAssert.notEmpty(requestKey, "请求幂等键不能为空");
            ArgumentAssert.isTrue(operation.length() + scope.length() + branch.length()
                    + requestKey.length() <= 512, "请求键派生输入过长");
            return new Derivation(this);
        }
    }
}
