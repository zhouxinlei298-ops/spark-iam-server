package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.iam.authorization.domain.IamSignKeyState;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.IamSignKeyRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 数据库ManagedSigning键提供方测试。
 *
 * @author zhouxinlei
 * @since 2026-08-15
 */
class DatabaseManagedSigningKeyProviderTest {
    @TempDir
    Path directory;

    @Test
    void exposesActivePrivateAndRetiredPublicOnly() throws Exception {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        RSAKey active = new RSAKeyGenerator(2048).keyID("active").algorithm(JWSAlgorithm.RS256).generate();
        RSAKey retired = new RSAKeyGenerator(2048).keyID("retired").algorithm(JWSAlgorithm.RS256).generate();
        when(repository.listByIssuer("https://issuer.test")).thenReturn(Arrays.asList(write(retired, IamSignKeyState.RETIRED), write(active, IamSignKeyState.ACTIVE)));

        DatabaseManagedSigningKeyProvider provider = new DatabaseManagedSigningKeyProvider(repository, "https://issuer.test", directory.toString());
        assertEquals("active", provider.loadJwkSet().keys().get(0).keyId());
        assertEquals("retired", provider.loadJwkSet().keys().get(1).keyId());
        assertNotNull(provider.loadJwkSet().keys().get(0).privateKeyParameter("d"));
        assertNull(provider.loadJwkSet().keys().get(1).privateKeyParameter("d"));
    }

    @Test
    void rejectsClasspathAndKeepsLastValidSnapshotOnRefreshFailure() throws Exception {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        RSAKey active = new RSAKeyGenerator(2048).keyID("active").algorithm(JWSAlgorithm.RS256).generate();
        IamSignKey good = write(active, IamSignKeyState.ACTIVE);
        when(repository.listByIssuer("https://issuer.test")).thenReturn(Collections.singletonList(good));
        DatabaseManagedSigningKeyProvider provider = new DatabaseManagedSigningKeyProvider(repository, "https://issuer.test", directory.toString());
        good.setPrivateKeyLocation("classpath:bad.json");

        assertThrows(IllegalStateException.class, provider::refresh);
        assertEquals("active", provider.loadJwkSet().keys().get(0).keyId());
        assertEquals("IllegalStateException", provider.lastRefreshError());
    }

    private IamSignKey write(RSAKey key, IamSignKeyState state) throws Exception {
        Path file = directory.resolve(key.getKeyID() + ".json");
        byte[] content = key.toJSONString().getBytes(StandardCharsets.UTF_8);
        Files.write(file, content);
        return new IamSignKey().setIssuer("https://issuer.test").setKeyId(key.getKeyID()).setKeyType("RSA")
                .setAlgorithm("RS256").setState(state.name()).setPrivateKeyLocation(file.toString())
                .setContentSha256(sha256(content)).setCreatedAt(LocalDateTime.now()).setUpdatedAt(LocalDateTime.now());
    }

    private String sha256(byte[] value) throws Exception {
        StringBuilder text = new StringBuilder();
        for (byte valueByte : MessageDigest.getInstance("SHA-256").digest(value)) {
            text.append(String.format("%02x", valueByte & 0xff));
        }
        return text.toString();
    }
}
