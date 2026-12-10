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
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertTrue;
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

    /**
     * 并发压测（0006 第 8 节 P1 关键项）：N 线程持续 jwkSet() 读快照、1 线程反复 refresh()，
     * 断言无异常、每次返回完整快照、无死锁——refresh 先完整校验再原子替换的语义验证。
     */
    @Test
    void concurrentReadsAndRefreshesAlwaysExposeCompleteSnapshot() throws Exception {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        RSAKey active = new RSAKeyGenerator(2048).keyID("active").algorithm(JWSAlgorithm.RS256).generate();
        RSAKey retired = new RSAKeyGenerator(2048).keyID("retired").algorithm(JWSAlgorithm.RS256).generate();
        java.util.List<IamSignKey> keys = java.util.Arrays.asList(
                write(retired, IamSignKeyState.RETIRED), write(active, IamSignKeyState.ACTIVE));
        Mockito.when(repository.listByIssuer("https://issuer.test")).thenReturn(keys);
        DatabaseManagedSigningKeyProvider provider = new DatabaseManagedSigningKeyProvider(
                repository, "https://issuer.test", directory.toString());

        int readerCount = 4;
        int refreshRounds = 40;
        java.util.concurrent.atomic.AtomicInteger readFailures = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.CountDownLatch startLatch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch doneLatch = new java.util.concurrent.CountDownLatch(readerCount + 1);
        java.util.List<Throwable> errors = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
        for (int i = 0; i < readerCount; i++) {
            new Thread(() -> {
                try {
                    startLatch.await();
                    for (int round = 0; round < 200; round++) {
                        com.github.sparkzxl.iam.oidc.client.jwks.JwkSet snapshot = provider.loadJwkSet();
                        if (snapshot == null || snapshot.keys() == null || snapshot.keys().size() != 2
                                || !"active".equals(snapshot.keys().get(0).keyId())) {
                            readFailures.incrementAndGet();
                        }
                    }
                } catch (Throwable error) {
                    errors.add(error);
                } finally {
                    doneLatch.countDown();
                }
            }).start();
        }
        Thread refresher = new Thread(() -> {
            try {
                startLatch.await();
                for (int round = 0; round < refreshRounds; round++) {
                    provider.refresh();
                }
            } catch (Throwable error) {
                errors.add(error);
            } finally {
                doneLatch.countDown();
            }
        });
        refresher.start();
        startLatch.countDown();
        assertTrue(doneLatch.await(30, java.util.concurrent.TimeUnit.SECONDS), "no deadlock");
        assertTrue(errors.isEmpty(), () -> errors.get(0).toString());
        assertEquals(0, readFailures.get());
        assertEquals("active", provider.loadJwkSet().keys().get(0).keyId());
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