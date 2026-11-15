package com.github.sparkzxl.oauth.administration.principal.application.service;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.Semaphore;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * 含密码的公开账号请求重试比较，不持有或派生需要维护的服务端密钥。
 *
 * <p>数据库事务必须固定首个盐、校验值及版本并校验执行者权限；本类不提供幂等写入授权。
 * 校验值具有密码验证器的离线猜测风险，调用方必须限制访问、保留期与请求预算。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
public final class PublicAccountRequestVerifier {
    /** 持久记录必须保存版本，不能按当前算法静默解释历史校验值。 */
    public static final String VERSION = "pbkdf2-sha256-v1";
    private static final int ITERATIONS = 600_000;
    private static final int SALT_BYTES = 32;
    private static final int MAX_FIELD_BYTES = 4096;
    private static final int MAX_FIELDS = 16;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Semaphore COMPUTATIONS = new Semaphore(2);

    private PublicAccountRequestVerifier() {
    }

    /**
     * 为一条新操作记录生成独立盐；并发首次写入由数据库唯一约束确定胜者。
     *
     * @return 32 字节随机盐，不是密钥
     */
    public static byte[] newSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return salt;
    }

    /**
     * 按固定顺序比较完整请求，调用前必须已校验来源、浏览器绑定及预算。
     *
     * @param version  数据库保存的算法版本；未知版本失败关闭
     * @param fields   规范业务字段，须包含租户、用途、流程和完整密码；顺序由用例固定
     * @param salt     首次事务固定的随机盐
     * @param expected 首次事务固定的 32 字节校验值
     * @return 所有编码字段一致时为真；格式或版本不匹配为假
     */
    public static boolean matches(String version, List<String> fields, byte[] salt, byte[] expected) {
        if (!VERSION.equals(version) || expected == null || expected.length != 32) {
            return false;
        }
        byte[] actual = derive(fields, salt);
        try {
            return MessageDigest.isEqual(expected, actual);
        } finally {
            Arrays.fill(actual, (byte) 0);
        }
    }

    /**
     * 生成首个请求的慢速比较值；采用长度前缀防止字段拼接歧义，处理完整 UTF-8 输入。
     *
     * @param fields 固定顺序的规范业务字段，不接受 null 或无限长输入
     * @param salt   32 字节随机盐
     * @return 32 字节 PBKDF2 输出；不得以裸摘要替换
     * @throws IllegalStateException 计算预算耗尽或密码实现不可用时拒绝，不排队无限占用线程
     */
    public static byte[] derive(List<String> fields, byte[] salt) {
        if (salt == null || salt.length != SALT_BYTES || fields == null || fields.isEmpty()
                || fields.size() > MAX_FIELDS) {
            throw new IllegalArgumentException("invalid request verifier input");
        }
        if (!COMPUTATIONS.tryAcquire()) {
            throw new IllegalStateException("request verifier capacity exhausted");
        }
        PBEKeySpec specification = null;
        char[] encoded = null;
        byte[] input = null;
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            DataOutputStream output = new DataOutputStream(buffer);
            for (String field : fields) {
                if (field == null || field.length() > MAX_FIELD_BYTES) {
                    throw new IllegalArgumentException("invalid request verifier field");
                }
                byte[] bytes = field.getBytes(StandardCharsets.UTF_8);
                if (bytes.length > MAX_FIELD_BYTES) {
                    throw new IllegalArgumentException("request verifier field too large");
                }
                output.writeInt(bytes.length);
                output.write(bytes);
                Arrays.fill(bytes, (byte) 0);
            }
            input = buffer.toByteArray();
            // PBEKeySpec 使用字符接口；规范 Base64 转换保持 LP 字节一一对应，避免编码器差异或截断。
            encoded = Base64.getEncoder().encodeToString(input).toCharArray();
            specification = new PBEKeySpec(encoded, salt, ITERATIONS, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(specification).getEncoded();
        } catch (java.security.GeneralSecurityException | java.io.IOException exception) {
            throw new IllegalStateException("request verifier unavailable", exception);
        } finally {
            if (specification != null) {
                specification.clearPassword();
            }
            if (encoded != null) {
                Arrays.fill(encoded, '\0');
            }
            if (input != null) {
                Arrays.fill(input, (byte) 0);
            }
            COMPUTATIONS.release();
        }
    }
}
