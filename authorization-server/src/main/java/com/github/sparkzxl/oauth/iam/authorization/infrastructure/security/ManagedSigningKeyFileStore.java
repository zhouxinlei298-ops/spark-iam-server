package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.nimbusds.jose.jwk.JWK;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.text.ParseException;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 * 受管签名私钥的版本化文件存储。
 * </p>
 *
 * <p>只接受绝对目录和单个含私钥材料的 JWK。文件先写入受限临时文件并原子移动；
 * 调用方只能持久化返回的路径和摘要，不能将 JWK 内容写入数据库或日志。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Slf4j
public final class ManagedSigningKeyFileStore {

    private final Path rootDirectory;

    /**
     * 创建文件存储。
     *
     * @param rootDirectory 私钥版本根目录，必须为绝对路径
     */
    public ManagedSigningKeyFileStore(String rootDirectory) {
        if (rootDirectory == null || rootDirectory.trim().isEmpty()) {
            throw new IllegalArgumentException("rootDirectory must not be blank");
        }
        Path configured = java.nio.file.Paths.get(rootDirectory.trim());
        if (!configured.isAbsolute()) {
            throw new IllegalArgumentException("rootDirectory must be absolute");
        }
        Path resolved = configured.normalize();
        this.rootDirectory = resolved;
    }

    /**
     * 校验并原子保存一个私有 JWK。
     *
     * @param expectedKeyId 管理面分配的 kid
     * @param jwkJson       单个私有 JWK JSON
     * @return 不含私钥内容的文件描述
     */
    public StoredSigningKey store(String expectedKeyId, String jwkJson) {
        if (expectedKeyId == null || !expectedKeyId.matches("[A-Za-z0-9._-]{1,128}")) {
            throw new IllegalArgumentException("expectedKeyId is invalid");
        }
        JWK jwk = parsePrivateJwk(jwkJson, expectedKeyId);
        byte[] content = jwk.toJSONString().getBytes(StandardCharsets.UTF_8);
        try {
            Files.createDirectories(rootDirectory);
            Path target = rootDirectory.resolve(expectedKeyId + ".json").normalize();
            if (!target.getParent().equals(rootDirectory)) {
                throw new IllegalArgumentException("keyId resolves outside root directory");
            }
            if (Files.exists(target)) {
                throw new IllegalStateException("managed signing key file already exists");
            }
            Path temporary = Files.createTempFile(rootDirectory, "." + expectedKeyId + "-", ".tmp");
            try {
                Files.write(temporary, content);
                moveAtomically(temporary, target);
            } finally {
                Files.deleteIfExists(temporary);
            }
            restrictPermissions(target);
            return new StoredSigningKey(target.toString(), sha256(content), keyType(jwk), jwk.getAlgorithm() == null
                    ? null : jwk.getAlgorithm().getName());
        } catch (IOException exception) {
            throw new IllegalStateException("failed to store managed signing key", exception);
        }
    }

    /**
     * 读取已由本机受限操作预置的私钥文件。
     *
     * @param expectedKeyId 管理面分配的 kid
     * @return 不含私钥内容的文件描述
     */
    public StoredSigningKey inspect(String expectedKeyId) {
        if (expectedKeyId == null || !expectedKeyId.matches("[A-Za-z0-9._-]{1,128}")) {
            throw new IllegalArgumentException("expectedKeyId is invalid");
        }
        Path target = rootDirectory.resolve(expectedKeyId + ".json").normalize();
        if (!target.getParent().equals(rootDirectory)) {
            throw new IllegalArgumentException("keyId resolves outside root directory");
        }
        byte[] content;
        try {
            content = Files.readAllBytes(target);
        } catch (IOException exception) {
            throw new ManagedSigningKeyFileNotFoundException(
                    "managed signing key file is not readable", exception);
        }
        try {
            JWK jwk = parsePrivateJwk(new String(content, StandardCharsets.UTF_8), expectedKeyId);
            return new StoredSigningKey(target.toString(), sha256(content), keyType(jwk), jwk.getAlgorithm() == null
                    ? null : jwk.getAlgorithm().getName());
        } catch (IllegalArgumentException exception) {
            // 文件存在但 kid 不匹配、材料非私钥或 JSON 无效：一律按冲突处理，不允许覆盖
            throw new ManagedSigningKeyFileConflictException(
                    "managed signing key file conflicts with the requested key", exception);
        }
    }

    private static JWK parsePrivateJwk(String jwkJson, String expectedKeyId) {
        try {
            JWK jwk = JWK.parse(jwkJson);
            if (!expectedKeyId.equals(jwk.getKeyID()) || !jwk.isPrivate()) {
                throw new IllegalArgumentException("JWK must contain the requested private key");
            }
            return jwk;
        } catch (ParseException exception) {
            throw new IllegalArgumentException("invalid JWK document", exception);
        }
    }

    private static String keyType(JWK jwk) {
        return jwk.getKeyType() == null ? null : jwk.getKeyType().getValue();
    }

    private static void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target);
        }
    }

    /**
     * 落盘后尽力把私钥文件权限收敛为 0400（仅属主可读）。
     *
     * <p>非 POSIX 文件系统或权限设置失败只记录告警，不改变保存结果（F5 裁决：
     * 权限收敛是 best-effort，存储成功与否由原子移动决定）。</p>
     *
     * @param target 已落盘的私钥文件
     */
    private static void restrictPermissions(Path target) {
        try {
            Set<PosixFilePermission> ownerReadOnly = PosixFilePermissions.fromString("r--------");
            Files.setPosixFilePermissions(target, ownerReadOnly);
        } catch (UnsupportedOperationException exception) {
            log.warn("managed signing key file permissions were not restricted: POSIX attributes unsupported");
        } catch (IOException exception) {
            log.warn("managed signing key file permissions were not restricted", exception);
        }
    }

    private static String sha256(byte[] value) {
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

    /**
     * <p>
     * 已保存私钥的不敏感描述。
     * </p>
     *
     * @author zhouxinlei
     * @since 2026-08-15
     */
    public static final class StoredSigningKey {
        private final String location;
        private final String contentSha256;
        private final String keyType;
        private final String algorithm;

        private StoredSigningKey(String location, String contentSha256, String keyType, String algorithm) {
            this.location = location;
            this.contentSha256 = contentSha256;
            this.keyType = keyType;
            this.algorithm = algorithm;
        }

        /**
         * 位置。
         *
         * @return 字符串结果
         */
        public String location() {
            return location;
        }

        /**
         * 内容Sha256。
         *
         * @return 字符串结果
         */
        public String contentSha256() {
            return contentSha256;
        }

        /**
         * 键类型。
         *
         * @return 字符串结果
         */
        public String keyType() {
            return keyType;
        }

        /**
         * 算法。
         *
         * @return 字符串结果
         */
        public String algorithm() {
            return algorithm;
        }
    }
}
