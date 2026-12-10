package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;
import com.nimbusds.jose.jwk.JWK;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.ParseException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * <p>
 * 受管签名密钥材料的唯一校验器：引导（bootstrap）与运行时 provider 共用同一规则，
 * 避免两处校验口径漂移。
 * </p>
 *
 * <p>规则来源与 0006 P0 设计一致：kid 形态、私钥性、kty 白名单（RSA/EC）、alg 白名单
 * （RS256/RS384/RS512/ES256/ES384/ES512）与 kty 组合、use 缺省或 sig；已落盘文件必须
 * 位于受控根目录内且与库内元数据（kid/kty/alg/SHA-256）一致。本类无状态，不持有密钥材料。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-10
 */
public final class SigningKeyMaterialValidator {

    /** 允许的 kid 形态：字母数字点下划线连字符，1-128 字符。 */
    public static final String KEY_ID_PATTERN = "[A-Za-z0-9._-]{1,128}";

    private static final Set<String> SUPPORTED_KEY_TYPES =
            Collections.unmodifiableSet(new HashSet<String>(Arrays.asList("RSA", "EC")));
    private static final Set<String> SUPPORTED_RSA_ALGORITHMS =
            Collections.unmodifiableSet(new HashSet<String>(Arrays.asList("RS256", "RS384", "RS512")));
    private static final Set<String> SUPPORTED_EC_ALGORITHMS =
            Collections.unmodifiableSet(new HashSet<String>(Arrays.asList("ES256", "ES384", "ES512")));

    private SigningKeyMaterialValidator() {
    }

    /**
     * 校验单个私有签名 JWK 材料（引导源或发布材料），失败抛出带原因的异常。
     *
     * @param jwk 待校验的 JWK
     * @throws IllegalArgumentException kid 形态非法、材料非私钥、kty 或 alg 不在白名单、
     *                                  alg 与 kty 组合不匹配、use 不是 sig 时抛出
     */
    public static void validateJwkMaterial(JWK jwk) {
        if (jwk == null) {
            throw new IllegalArgumentException("signing key material must not be null");
        }
        String keyId = jwk.getKeyID();
        if (keyId == null || !keyId.matches(KEY_ID_PATTERN)) {
            throw new IllegalArgumentException("signing key material kid is missing or invalid");
        }
        if (!jwk.isPrivate()) {
            throw new IllegalArgumentException("signing key material must be a private JWK");
        }
        String keyType = jwk.getKeyType() == null ? null : jwk.getKeyType().getValue();
        if (keyType == null || !SUPPORTED_KEY_TYPES.contains(keyType)) {
            throw new IllegalArgumentException("signing key material kty is not supported: " + keyType);
        }
        String algorithm = jwk.getAlgorithm() == null ? null : jwk.getAlgorithm().getName();
        if (!isSupportedAlgorithm(keyType, algorithm)) {
            throw new IllegalArgumentException("signing key material alg is not supported or mismatched with kty: "
                    + algorithm);
        }
        if (jwk.getKeyUse() != null && jwk.getKeyUse().identifier() != null
                && !"sig".equals(jwk.getKeyUse().identifier().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("signing key material use must be sig");
        }
    }

    /**
     * 判断 kty 与 alg 是否属于受支持组合。
     *
     * @param keyType   JWK kty
     * @param algorithm JWS alg 名称
     * @return 受支持返回 true
     */
    public static boolean isSupportedAlgorithm(String keyType, String algorithm) {
        if (algorithm == null) {
            return false;
        }
        if ("RSA".equals(keyType)) {
            return SUPPORTED_RSA_ALGORITHMS.contains(algorithm);
        }
        if ("EC".equals(keyType)) {
            return SUPPORTED_EC_ALGORITHMS.contains(algorithm);
        }
        return false;
    }

    /**
     * 校验库内私钥位置并解析为受控根目录内的绝对路径。
     *
     * <p>与 {@link DatabaseManagedSigningKeyProvider} 的历史行为一致：禁止 classpath 位置、
     * 必须绝对路径、归一化后必须位于受控根目录之内。</p>
     *
     * @param root     受控私钥根目录（绝对路径）
     * @param location 库内 private_key_location
     * @return 归一化后的文件路径
     * @throws IllegalArgumentException location 为空、使用 classpath、相对路径或越界时抛出
     */
    public static Path requireKeyFileWithinRoot(Path root, String location) {
        String normalized = requireText(location, "private_key_location");
        if (normalized.startsWith("classpath:")) {
            throw new IllegalArgumentException("managed signing key cannot use classpath location");
        }
        Path path = Paths.get(normalized);
        if (!path.isAbsolute()) {
            throw new IllegalArgumentException("managed signing key location must be absolute");
        }
        path = path.normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("managed signing key location is outside configured root");
        }
        return path;
    }

    /**
     * 读取已落盘的密钥文件并按库内元数据完整校验，返回解析后的 JWK。
     *
     * <p>校验链与 provider 历史行为一致：文件字节 SHA-256 与 content_sha256 一致、
     * kid/kty/alg 与元数据一致、requirePrivate 时必须含私钥参数。文件不存在时抛出
     * {@link ManagedSigningKeyFileNotFoundException}，内容与期望不符时抛出
     * {@link ManagedSigningKeyFileConflictException}，其余失败抛出
     * {@link IllegalStateException}。</p>
     *
     * @param root           受控私钥根目录
     * @param metadata       库内密钥元数据
     * @param requirePrivate true 要求私钥材料（ACTIVE），false 只要求公钥（RETIRED）
     * @return 已解析并核验的 JWK
     */
    public static JWK loadVerifiedKeyMaterial(Path root, IamSignKey metadata, boolean requirePrivate) {
        Path path;
        try {
            path = requireKeyFileWithinRoot(root, metadata.getPrivateKeyLocation());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(exception.getMessage(), exception);
        }
        byte[] content;
        try {
            content = Files.readAllBytes(path);
        } catch (IOException exception) {
            throw new ManagedSigningKeyFileNotFoundException(
                    "managed signing key file does not exist or is not readable: " + metadata.getKeyId(), exception);
        }
        String digest = sha256Hex(content);
        if (!digest.equalsIgnoreCase(requireText(metadata.getContentSha256(), "content_sha256"))) {
            throw new IllegalStateException("managed signing key digest does not match");
        }
        JWK parsed;
        try {
            parsed = JWK.parse(new String(content, java.nio.charset.StandardCharsets.UTF_8));
        } catch (ParseException exception) {
            throw new IllegalStateException("managed signing key file is invalid", exception);
        }
        String storedAlgorithm = metadata.getAlgorithm();
        String parsedAlgorithm = parsed.getAlgorithm() == null ? null : parsed.getAlgorithm().getName();
        if (!metadata.getKeyId().equals(parsed.getKeyID())
                || !metadata.getKeyType().equals(parsed.getKeyType() == null ? null : parsed.getKeyType().getValue())
                || (storedAlgorithm == null ? parsedAlgorithm != null : !storedAlgorithm.equals(parsedAlgorithm))
                || (requirePrivate && !parsed.isPrivate())) {
            throw new ManagedSigningKeyFileConflictException("managed signing key metadata does not match file");
        }
        return parsed;
    }

    /**
     * 计算字节内容的 SHA-256 十六进制摘要。
     *
     * @param value 原始字节
     * @return 64 位小写十六进制字符串
     */
    public static String sha256Hex(byte[] value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value);
            StringBuilder result = new StringBuilder(hash.length * 2);
            for (byte item : hash) {
                result.append(String.format("%02x", item & 0xff));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static String requireText(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value.trim();
    }
}
