package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.FileManagedAuthorizationServerJwkProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ManagedAuthorizationServerJwkSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 文件Managed授权ServerJWK提供方测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class FileManagedAuthorizationServerJwkProviderTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void loadsTheActivePrivateKeyFromTheDeploymentManagedFile() throws Exception {
        RSAKey key = new RSAKeyGenerator(2048)
                .keyID("active-2026-07")
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .generate();
        Path file = temporaryDirectory.resolve("authorization-server.jwks");
        Files.write(file, new com.nimbusds.jose.jwk.JWKSet(Collections.singletonList(key))
                .toString(false).getBytes(StandardCharsets.UTF_8));

        FileManagedAuthorizationServerJwkProvider provider =
                new FileManagedAuthorizationServerJwkProvider(file.toString());

        assertEquals("active-2026-07", provider.loadJwkSet().keys().get(0).keyId());
        assertNotNull(provider.loadJwkSet().keys().get(0).privateKeyParameter("d"));
        assertEquals("active-2026-07", new ManagedAuthorizationServerJwkSource(provider)
                .jwkSet().keys().get(0).keyId());
    }

    @Test
    void rejectsAnUnreadableConfiguredFile() {
        FileManagedAuthorizationServerJwkProvider provider =
                new FileManagedAuthorizationServerJwkProvider(
                        temporaryDirectory.resolve("missing.jwks").toString());

        assertThrows(IllegalStateException.class, provider::loadJwkSet);
    }

    @Test
    void loadsTheBundledClasspathKey() {
        FileManagedAuthorizationServerJwkProvider provider =
                new FileManagedAuthorizationServerJwkProvider("classpath:json/jwks.json");

        assertEquals("apollo-resource-20260815-01", provider.loadJwkSet().keys().get(0).keyId());
        assertNotNull(provider.loadJwkSet().keys().get(0).privateKeyParameter("d"));
    }
}
