package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ManagedSigning键文件Store测试。
 *
 * @author zhouxinlei
 * @since 2026-08-15
 */
class ManagedSigningKeyFileStoreTest {

    @TempDir
    Path directory;

    @Test
    void storesValidatedPrivateJwkOutsideTheClasspath() throws Exception {
        RSAKey privateKey = new RSAKeyGenerator(2048).keyID("key-20260815-01").generate();

        ManagedSigningKeyFileStore.StoredSigningKey stored = new ManagedSigningKeyFileStore(
                directory.toAbsolutePath().toString()).store("key-20260815-01", privateKey.toJSONString());

        assertTrue(Files.isRegularFile(java.nio.file.Paths.get(stored.location())));
        assertEquals(64, stored.contentSha256().length());
    }

    @Test
    void distinguishesMissingAndConflictingFileFailures() throws Exception {
        ManagedSigningKeyFileStore fileStore = new ManagedSigningKeyFileStore(directory.toAbsolutePath().toString());
        // 文件不存在：独立异常类型（引导器据此判定可以首次落盘）
        ManagedSigningKeyFileNotFoundException missing = assertThrows(
                ManagedSigningKeyFileNotFoundException.class, () -> fileStore.inspect("missing-key"));
        assertThat(missing.getMessage()).contains("not readable");

        // 文件存在但内容 kid 与期望不一致：冲突类型，不允许覆盖（inspect 不改写文件）
        RSAKey storedKey = new RSAKeyGenerator(2048).keyID("other-kid").generate();
        java.nio.file.Path conflictFile = java.nio.file.Paths.get(
                directory.toAbsolutePath().toString(), "shared-kid.json");
        Files.write(conflictFile, storedKey.toJSONString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        ManagedSigningKeyFileConflictException conflict = assertThrows(
                ManagedSigningKeyFileConflictException.class, () -> fileStore.inspect("shared-kid"));
        assertThat(conflict.getMessage()).contains("conflicts with the requested key");
        assertThat(new String(java.nio.file.Files.readAllBytes(conflictFile),
                java.nio.charset.StandardCharsets.UTF_8)).contains("other-kid");
    }

    @Test
    void restrictsStoredFileToOwnerReadOnPosix() throws Exception {
        RSAKey privateKey = new RSAKeyGenerator(2048).keyID("perm-key").generate();
        ManagedSigningKeyFileStore fileStore = new ManagedSigningKeyFileStore(directory.toAbsolutePath().toString());
        ManagedSigningKeyFileStore.StoredSigningKey stored = fileStore.store("perm-key", privateKey.toJSONString());
        java.nio.file.Path target = java.nio.file.Paths.get(stored.location());
        try {
            java.util.Set<java.nio.file.attribute.PosixFilePermission> permissions =
                    java.nio.file.Files.getPosixFilePermissions(target);
            org.assertj.core.api.Assertions.assertThat(permissions)
                    .containsExactly(java.nio.file.attribute.PosixFilePermission.OWNER_READ);
        } catch (UnsupportedOperationException ignored) {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, "POSIX attributes unsupported");
        }
    }

    @Test
    void rejectsRelativeRootsAndPublicOnlyKeys() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> new ManagedSigningKeyFileStore("keys"));
        RSAKey privateKey = new RSAKeyGenerator(2048).keyID("key-20260815-01").generate();

        assertThrows(IllegalArgumentException.class, () -> new ManagedSigningKeyFileStore(
                directory.toAbsolutePath().toString()).store("key-20260815-01",
                privateKey.toPublicJWK().toJSONString()));
    }
}