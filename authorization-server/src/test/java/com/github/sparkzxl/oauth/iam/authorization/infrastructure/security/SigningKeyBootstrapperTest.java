package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.oauth.iam.authorization.domain.IamSignKeyState;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.IamSignKeyRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 签名密钥引导器测试：覆盖 0006 第 8 节 P0 单元测试计划（源解析、材料校验、落盘复用与冲突、
 * 并发收敛、generated 显式生成、auto 永不生成、审计 fail-closed、0400 权限）。
 *
 * @author zhouxinlei
 * @since 2026-12-10
 */
class SigningKeyBootstrapperTest {

    private static final String ISSUER = "https://issuer.test";
    private static final String CLASSPATH_JWK_SET = "classpath:json/jwks.json";

    @TempDir
    Path directory;

    // ===== SKIPPED / DISABLED =====

    @Test
    void skipsWhenActiveKeyExistsWithoutTouchingRepositoryWrites() throws Exception {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.listByIssuer(ISSUER)).thenReturn(Collections.singletonList(
                activeMetadata("existing", privateKey("existing").toJSONString())));

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties(),
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());

        bootstrapper.bootstrapIfNeeded(ISSUER);

        verify(repository, never()).save(any(IamSignKey.class));
    }

    @Test
    void disabledWithoutSourceFailsWithGuidanceAndNeverGenerates() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        SigningKeyGenerator generator = mock(SigningKeyGenerator.class);

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties(),
                CLASSPATH_JWK_SET, event -> { }, generator);

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(failure.getMessage()).contains("no ACTIVE managed signing key");
        assertThat(failure.getMessage()).contains("bootstrap.jwk-file");
        assertThat(failure.getMessage()).contains("allow-classpath-source");
        verify(repository, never()).save(any(IamSignKey.class));
        verify(generator, never()).generate(anyString(), anyInt(), anyString());
    }

    // ===== 材料校验 =====

    @Test
    void rejectsMissingJwkFileWithoutWrites() {
        IamSignKeyRepository repository = emptyRepository();
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_FILE);
        properties.setJwkFile(directory.resolve("missing-source.json").toAbsolutePath().toString());

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(failure.getMessage()).contains("bootstrap jwk source is not readable");
        verify(repository, never()).save(any(IamSignKey.class));
    }

    @Test
    void rejectsPublicOnlySourceWithoutWrites() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        Path source = directory.resolve("public-source.json");
        Files.write(source, privateKey("public-only").toPublicJWK().toJSONString()
                .getBytes(StandardCharsets.UTF_8));
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_FILE);
        properties.setJwkFile(source.toAbsolutePath().toString());

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(failure.getMessage()).contains("bootstrap jwk is not a private signing JWK");
        verify(repository, never()).save(any(IamSignKey.class));
    }

    @Test
    void rejectsAlgorithmOutsideWhitelist() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        RSAKey key = privateKey("bad-alg");
        String swapped = key.toJSONString().replace("\"alg\":\"RS256\"", "\"alg\":\"ES256\"");
        Path source = directory.resolve("bad-alg.json");
        Files.write(source, swapped.getBytes(StandardCharsets.UTF_8));
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_FILE);
        properties.setJwkFile(source.toAbsolutePath().toString());

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(failure.getMessage()).contains("bootstrap jwk algorithm is not supported");
        verify(repository, never()).save(any(IamSignKey.class));
    }

    @Test
    void rejectsAlgorithmKeyTypeMismatch() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        java.security.KeyPair pair = ecPair();
        ECKey key = new ECKey.Builder(Curve.P_256, ecPublic(pair))
                .privateKey(ecPrivate(pair))
                .keyID("ec-mismatch")
                .keyUse(com.nimbusds.jose.jwk.KeyUse.SIGNATURE)
                .build();
        // EC 材料强行声明 RS 算法：kty=EC + alg=RS256 属于组合不匹配
        String noAlg = key.toJSONString().replace("\"alg\":\"ES256\"", "\"alg\":\"RS256\"");
        Path source = directory.resolve("ec-mismatch.json");
        Files.write(source, noAlg.getBytes(StandardCharsets.UTF_8));
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_FILE);
        properties.setJwkFile(source.toAbsolutePath().toString());

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(failure.getMessage()).contains("bootstrap jwk algorithm is not supported");
        verify(repository, never()).save(any(IamSignKey.class));
    }

    // ===== 正常引导（jwk-file）=====

    @Test
    void bootstrapsFromEnvironmentJwkFileWithAuditAndOwnerReadOnlyFile() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        IamAuditEventPublisher audit = mock(IamAuditEventPublisher.class);
        RSAKey key = privateKey("env-key-01");
        Path source = directory.resolve("env-source.json");
        Files.write(source, key.toJSONString().getBytes(StandardCharsets.UTF_8));
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_FILE);
        properties.setJwkFile(source.toAbsolutePath().toString());

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, audit, new SigningKeyGenerator());
        bootstrapper.bootstrapIfNeeded(ISSUER);

        Path stored = directory.resolve("env-key-01.json");
        assertThat(stored).exists();
        JWK parsed = JWK.parse(new String(Files.readAllBytes(stored), StandardCharsets.UTF_8));
        assertThat(parsed.isPrivate()).isTrue();
        assertThat(parsed.getKeyID()).isEqualTo("env-key-01");
        // POSIX 环境断言 0400（非 POSIX 跳过，F5）
        try {
            Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(stored);
            assertThat(permissions).containsExactly(PosixFilePermission.OWNER_READ);
        } catch (UnsupportedOperationException ignored) {
            assumeTrue(false, "POSIX attributes unsupported");
        }

        ArgumentCaptor<IamSignKey> saved = ArgumentCaptor.forClass(IamSignKey.class);
        verify(repository).save(saved.capture());
        IamSignKey metadata = saved.getValue();
        assertThat(metadata.getState()).isEqualTo("ACTIVE");
        assertThat(metadata.getActiveKeyMarker()).isEqualTo("ACTIVE");
        assertThat(metadata.getStateVersion()).isZero();
        assertThat(metadata.getPrivateKeyLocation()).isEqualTo(stored.toString());
        assertThat(metadata.getContentSha256()).isEqualTo(sha256Hex(Files.readAllBytes(stored)));
        assertThat(metadata.getPublishedAt()).isNotNull();
        assertThat(metadata.getActivatedAt()).isNotNull();

        ArgumentCaptor<IamAuditEvent> auditCaptor = ArgumentCaptor.forClass(IamAuditEvent.class);
        verify(audit).publish(auditCaptor.capture());
        assertThat(auditCaptor.getValue().attributes().get(IamAuditAttribute.KEY_ID)).isEqualTo("env-key-01");
        assertThat(auditCaptor.getValue().attributes().get(IamAuditAttribute.REASON_CODE))
                .isEqualTo("BOOTSTRAP_INITIAL");
    }

    @Test
    void reusesIdenticalExistingFileWithoutOverwriteFailure() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        RSAKey key = privateKey("reuse-key");
        Path stored = directory.resolve("reuse-key.json");
        byte[] original = key.toJSONString().getBytes(StandardCharsets.UTF_8);
        Files.write(stored, original);
        Path source = directory.resolve("reuse-source.json");
        Files.write(source, original);
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_FILE);
        properties.setJwkFile(source.toAbsolutePath().toString());

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());
        bootstrapper.bootstrapIfNeeded(ISSUER);

        assertThat(Files.readAllBytes(stored)).isEqualTo(original);
        verify(repository).save(any(IamSignKey.class));
    }

    @Test
    void rejectsConflictingExistingFileWithoutOverwrite() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        RSAKey existing = privateKey("conflict-key");
        RSAKey incoming = privateKey("conflict-key");
        Path stored = directory.resolve("conflict-key.json");
        byte[] original = existing.toJSONString().getBytes(StandardCharsets.UTF_8);
        Files.write(stored, original);
        Path source = directory.resolve("conflict-source.json");
        Files.write(source, incoming.toJSONString().getBytes(StandardCharsets.UTF_8));
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_FILE);
        properties.setJwkFile(source.toAbsolutePath().toString());

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(failure.getMessage()).contains("bootstrap jwk conflicts with existing file");
        assertThat(Files.readAllBytes(stored)).isEqualTo(original);
        verify(repository, never()).save(any(IamSignKey.class));
    }

    // ===== 并发收敛 =====

    @Test
    void convergesWhenUniqueKeyViolatedForSameMaterial() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        RSAKey key = privateKey("converge-same");
        Path source = directory.resolve("converge-same-source.json");
        Files.write(source, key.toJSONString().getBytes(StandardCharsets.UTF_8));
        when(repository.save(any(IamSignKey.class)))
                .thenThrow(new DataIntegrityViolationException("uk_iam_sign_key_active"));
        when(repository.findActive(ISSUER, "RS256"))
                .thenReturn(null)
                .thenReturn(activeMetadata("converge-same", key.toJSONString()));
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_FILE);
        properties.setJwkFile(source.toAbsolutePath().toString());

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());
        bootstrapper.bootstrapIfNeeded(ISSUER);

        verify(repository, times(1)).save(any(IamSignKey.class));
    }

    @Test
    void failsWhenConvergedToDifferentKidForFixedMaterial() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        RSAKey incoming = privateKey("converge-diff-incoming");
        RSAKey winner = privateKey("converge-diff-winner");
        Path source = directory.resolve("converge-diff-source.json");
        Files.write(source, incoming.toJSONString().getBytes(StandardCharsets.UTF_8));
        when(repository.save(any(IamSignKey.class)))
                .thenThrow(new DataIntegrityViolationException("uk_iam_sign_key_active"));
        when(repository.findActive(ISSUER, "RS256"))
                .thenReturn(null)
                .thenReturn(activeMetadata("converge-diff-winner", winner.toJSONString()));
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_FILE);
        properties.setJwkFile(source.toAbsolutePath().toString());

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(failure.getMessage()).contains("converged to a different ACTIVE signing key kid");
        // 孤儿文件已清理
        assertThat(directory.resolve("converge-diff-incoming.json")).doesNotExist();
    }

    @Test
    void generatedSourceConvergesWithDifferentKidAndCleansOrphan() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        SigningKeyGenerator generator = mock(SigningKeyGenerator.class);
        RSAKey generated = privateKey("iam-gen-20261210000001");
        when(generator.generate(anyString(), anyInt(), anyString())).thenReturn(generated);
        when(repository.save(any(IamSignKey.class)))
                .thenThrow(new DataIntegrityViolationException("uk_iam_sign_key_active"));
        RSAKey winner = privateKey("iam-gen-20261210000000");
        when(repository.findActive(ISSUER, "RS256"))
                .thenReturn(null)
                .thenReturn(activeMetadata("iam-gen-20261210000000", winner.toJSONString()));
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_GENERATED);

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, generator);
        bootstrapper.bootstrapIfNeeded(ISSUER);

        assertThat(directory.resolve("iam-gen-20261210000001.json")).doesNotExist();
        verify(repository).save(any(IamSignKey.class));
    }

    // ===== generated =====

    @Test
    void generatedSourceCreatesActiveKeyWithGeneratedAuditReason() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        IamAuditEventPublisher audit = mock(IamAuditEventPublisher.class);
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_GENERATED);
        properties.getGenerated().setKidPrefix("iam-gen-test");

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, audit, new SigningKeyGenerator());
        bootstrapper.bootstrapIfNeeded(ISSUER);

        ArgumentCaptor<IamSignKey> saved = ArgumentCaptor.forClass(IamSignKey.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getState()).isEqualTo("ACTIVE");
        assertThat(saved.getValue().getKeyId()).startsWith("iam-gen-test-");
        Path stored = Paths.get(saved.getValue().getPrivateKeyLocation());
        assertThat(stored).exists();
        assertThat(JWK.parse(new String(Files.readAllBytes(stored), StandardCharsets.UTF_8)).isPrivate()).isTrue();

        ArgumentCaptor<IamAuditEvent> auditCaptor = ArgumentCaptor.forClass(IamAuditEvent.class);
        verify(audit).publish(auditCaptor.capture());
        assertThat(auditCaptor.getValue().attributes().get(IamAuditAttribute.REASON_CODE))
                .isEqualTo("BOOTSTRAP_GENERATED");
    }

    @Test
    void autoSourceNeverGeneratesEvenWhenEnabled() {
        IamSignKeyRepository repository = emptyRepository();
        SigningKeyGenerator generator = mock(SigningKeyGenerator.class);
        SigningKeyBootstrapProperties properties = properties();
        properties.setAllowClasspathSource(false);
        properties.getGenerated().setAlgorithm("RS256");

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, generator);

        assertThrows(IllegalStateException.class, () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        verify(generator, never()).generate(anyString(), anyInt(), anyString());
    }

    // ===== F3：jwk-set-file 源 =====

    @Test
    void importsClasspathJwkSetFirstKeyWhenExplicitlyAllowed() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_SET_FILE);
        properties.setAllowClasspathSource(true);

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());
        bootstrapper.bootstrapIfNeeded(ISSUER);

        ArgumentCaptor<IamSignKey> saved = ArgumentCaptor.forClass(IamSignKey.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getKeyId()).isEqualTo("apollo-resource-20260815-01");
        Path stored = Paths.get(saved.getValue().getPrivateKeyLocation());
        JWK parsed = JWK.parse(new String(Files.readAllBytes(stored), StandardCharsets.UTF_8));
        assertThat(parsed.isPrivate()).isTrue();
        assertThat(parsed.getAlgorithm().getName()).isEqualTo("RS256");
    }

    @Test
    void rejectsClasspathJwkSetWhenSourceNotAllowed() {
        IamSignKeyRepository repository = emptyRepository();
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_SET_FILE);
        properties.setAllowClasspathSource(false);

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(failure.getMessage()).contains("no ACTIVE managed signing key");
        verify(repository, never()).save(any(IamSignKey.class));
    }

    @Test
    void rejectsJwkSetWithoutPrivateKeyInFirstKeyAndEmptyKeys() throws Exception {
        RSAKey key = privateKey("no-private-first");
        String publicOnlySet = "{\"keys\":[" + key.toPublicJWK().toJSONString() + "]}";
        Path publicFile = directory.resolve("jwkset-public.json");
        Files.write(publicFile, publicOnlySet.getBytes(StandardCharsets.UTF_8));

        IamSignKeyRepository repository = emptyRepository();
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_SET_FILE);
        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                publicFile.toAbsolutePath().toString(), event -> { }, new SigningKeyGenerator());

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(failure.getMessage()).contains("bootstrap jwk is not a private signing JWK");
        verify(repository, never()).save(any(IamSignKey.class));

        Path emptyFile = directory.resolve("jwkset-empty.json");
        Files.write(emptyFile, "{\"keys\":[]}".getBytes(StandardCharsets.UTF_8));
        SigningKeyBootstrapProperties emptyProperties = properties();
        emptyProperties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_SET_FILE);
        SigningKeyBootstrapper emptyBootstrapper = bootstrapper(repository, emptyProperties,
                emptyFile.toAbsolutePath().toString(), event -> { }, new SigningKeyGenerator());
        IllegalStateException emptyFailure = assertThrows(IllegalStateException.class,
                () -> emptyBootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(emptyFailure.getMessage()).contains("bootstrap jwk source is not readable");
    }

    @Test
    void autoPrefersJwkFileOverClasspathSource() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        RSAKey key = privateKey("auto-prefers-file");
        Path source = directory.resolve("auto-source.json");
        Files.write(source, key.toJSONString().getBytes(StandardCharsets.UTF_8));
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_AUTO);
        properties.setAllowClasspathSource(true);
        properties.setJwkFile(source.toAbsolutePath().toString());

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, event -> { }, new SigningKeyGenerator());
        bootstrapper.bootstrapIfNeeded(ISSUER);

        ArgumentCaptor<IamSignKey> saved = ArgumentCaptor.forClass(IamSignKey.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getKeyId()).isEqualTo("auto-prefers-file");
    }

    // ===== 预检 / 审计 =====

    @Test
    void rootPrecheckFailureAvoidsAnyWrite() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        Path notADirectory = directory.resolve("not-a-directory");
        Files.write(notADirectory, "x".getBytes(StandardCharsets.UTF_8));
        ManagedSigningKeyProperties managed = new ManagedSigningKeyProperties();
        managed.setPrivateKeyRoot(notADirectory.toAbsolutePath().toString());
        SigningKeyBootstrapper bootstrapper = new SigningKeyBootstrapper(repository, properties(),
                CLASSPATH_JWK_SET, new DefaultResourceLoader(), provider(null), provider(null),
                managed, new SigningKeyGenerator(), provider(null));

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(failure.getMessage()).contains("bootstrap precheck failed");
        verify(repository, never()).save(any(IamSignKey.class));
    }

    @Test
    void auditFailureFailsStartupButKeepsCreatedKey() throws Exception {
        IamSignKeyRepository repository = emptyRepository();
        IamAuditEventPublisher audit = event -> {
            throw new IllegalStateException("outbox unavailable");
        };
        RSAKey key = privateKey("audit-fail");
        Path source = directory.resolve("audit-source.json");
        Files.write(source, key.toJSONString().getBytes(StandardCharsets.UTF_8));
        SigningKeyBootstrapProperties properties = properties();
        properties.setSource(SigningKeyBootstrapProperties.SOURCE_JWK_FILE);
        properties.setJwkFile(source.toAbsolutePath().toString());

        SigningKeyBootstrapper bootstrapper = bootstrapper(repository, properties,
                CLASSPATH_JWK_SET, audit, new SigningKeyGenerator());

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> bootstrapper.bootstrapIfNeeded(ISSUER));
        assertThat(failure.getMessage()).contains("audit write failed");
        assertThat(failure.getMessage()).contains("key created in DB");
        // 库内 ACTIVE 保留（save 已发生，不回滚）
        verify(repository).save(any(IamSignKey.class));
        assertThat(directory.resolve("audit-fail.json")).exists();
    }

    // ===== helpers =====

    private SigningKeyBootstrapper bootstrapper(IamSignKeyRepository repository,
                                                SigningKeyBootstrapProperties properties,
                                                String jwkSetFile,
                                                IamAuditEventPublisher audit,
                                                SigningKeyGenerator generator) {
        ManagedSigningKeyProperties managed = new ManagedSigningKeyProperties();
        managed.setPrivateKeyRoot(directory.toAbsolutePath().toString());
        return new SigningKeyBootstrapper(repository, properties, jwkSetFile, new DefaultResourceLoader(),
                provider(audit), provider(null), managed, generator, provider(null));
    }

    private IamSignKeyRepository emptyRepository() {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.listByIssuer(ISSUER)).thenReturn(Collections.emptyList());
        when(repository.save(any(IamSignKey.class))).thenReturn(true);
        return repository;
    }

    private IamSignKey activeMetadata(String kid, String jwkJson) throws Exception {
        Path file = directory.resolve(kid + ".json");
        byte[] content = jwkJson.getBytes(StandardCharsets.UTF_8);
        Files.write(file, content);
        return new IamSignKey().setIssuer(ISSUER).setKeyId(kid).setKeyType("RSA").setAlgorithm("RS256")
                .setState(IamSignKeyState.ACTIVE.name()).setActiveKeyMarker("ACTIVE").setStateVersion(0)
                .setPrivateKeyLocation(file.toAbsolutePath().toString()).setContentSha256(sha256Hex(content))
                .setPublishedAt(LocalDateTime.now()).setActivatedAt(LocalDateTime.now())
                .setCreatedAt(LocalDateTime.now()).setUpdatedAt(LocalDateTime.now());
    }

    private RSAKey privateKey(String kid) throws Exception {
        return new RSAKeyGenerator(2048).keyID(kid).algorithm(JWSAlgorithm.RS256).generate();
    }

    private java.security.KeyPair ecPair() throws Exception {
        java.security.KeyPairGenerator generator = java.security.KeyPairGenerator.getInstance("EC");
        generator.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    private java.security.interfaces.ECPublicKey ecPublic(java.security.KeyPair pair) {
        return (java.security.interfaces.ECPublicKey) pair.getPublic();
    }

    private java.security.interfaces.ECPrivateKey ecPrivate(java.security.KeyPair pair) {
        return (java.security.interfaces.ECPrivateKey) pair.getPrivate();
    }

    private SigningKeyBootstrapProperties properties() {
        return new SigningKeyBootstrapProperties();
    }

    private String sha256Hex(byte[] value) throws Exception {
        StringBuilder result = new StringBuilder();
        for (byte item : MessageDigest.getInstance("SHA-256").digest(value)) {
            result.append(String.format("%02x", item & 0xff));
        }
        return result.toString();
    }

    private <T> ObjectProvider<T> provider(final T value) {
        return new ObjectProvider<T>() {
            @Override
            public T getObject() {
                return value;
            }

            @Override
            public T getObject(Object... args) {
                return value;
            }

            @Override
            public T getIfAvailable() {
                return value;
            }

            @Override
            public T getIfUnique() {
                return value;
            }
        };
    }
}