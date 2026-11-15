package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
    void rejectsRelativeRootsAndPublicOnlyKeys() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> new ManagedSigningKeyFileStore("keys"));
        RSAKey privateKey = new RSAKeyGenerator(2048).keyID("key-20260815-01").generate();

        assertThrows(IllegalArgumentException.class, () -> new ManagedSigningKeyFileStore(
                directory.toAbsolutePath().toString()).store("key-20260815-01",
                privateKey.toPublicJWK().toJSONString()));
    }
}
