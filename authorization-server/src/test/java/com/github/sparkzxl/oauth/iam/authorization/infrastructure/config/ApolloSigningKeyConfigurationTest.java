package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerProperties;
import com.github.sparkzxl.iam.server.jwk.AuthorizationServerJwkSource;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Collections;
import com.github.sparkzxl.oauth.iam.authorization.domain.IamSignKeyState;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.IamSignKeyRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.DatabaseManagedSigningKeyProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.FileManagedAuthorizationServerJwkProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ManagedSigningKeyProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.SigningKeyBootstrapProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * ApolloSigning键配置测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApolloSigningKeyConfigurationTest {

    private static final String ISSUER = "https://issuer.test";

    @TempDir
    Path privateKeyRoot;

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(
                    ApolloSigningKeyConfiguration.class,
                    IamAuthorizationServerPropertiesConfiguration.class)
            .withBean(SigningKeyBootstrapProperties.class)
            .withPropertyValues(
                    "spark-iam.enabled=true",
                    "spark-iam.authorization-server.key-mode=provided",
                    "spark-iam.authorization-server.issuer=" + ISSUER,
                    "spark.iam.authorization-server.signing-key.jwk-set-file=classpath:json/jwks.json");

    @Test
    void managedModeDisabledKeepsLegacyFileProvider() {
        contextRunner
                .withPropertyValues("spark.iam.authorization-server.signing-key.managed.enabled=false")
                .withBean(IamSignKeyRepository.class, () -> mock(IamSignKeyRepository.class))
                .run(context -> {
                    assertThat(context).hasSingleBean(FileManagedAuthorizationServerJwkProvider.class);
                    assertThat(context).doesNotHaveBean(DatabaseManagedSigningKeyProvider.class);
                    assertThat(context).hasSingleBean(AuthorizationServerJwkSource.class);
                });
    }

    @Test
    void managedModeEnabledUsesDatabaseProviderAndActivePrivateKey() throws Exception {
        IamSignKeyRepository repository = repositoryWithActiveKey();

        contextRunner
                .withPropertyValues(
                        "spark.iam.authorization-server.signing-key.managed.enabled=true",
                        "spark.iam.authorization-server.signing-key.managed.private-key-root=" + privateKeyRoot)
                .withBean(IamSignKeyRepository.class, () -> repository)
                .withBean(ManagedSigningKeyProperties.class, this::properties)
                .run(context -> {
                    assertThat(context).hasSingleBean(DatabaseManagedSigningKeyProvider.class);
                    assertThat(context).doesNotHaveBean(FileManagedAuthorizationServerJwkProvider.class);
                    assertThat(context).hasSingleBean(AuthorizationServerJwkSource.class);
                    AuthorizationServerJwkSource source = context.getBean(AuthorizationServerJwkSource.class);
                    assertThat(source.jwkSet().keys().get(0).keyId()).isEqualTo("assembly-active");
                    assertThat(source.jwkSet().keys().get(0).privateKeyParameter("d")).isNotBlank();
                });
    }

    @Test
    void managedModeRequiresPrivateKeyRoot() {
        contextRunner
                .withPropertyValues(
                        "spark.iam.authorization-server.signing-key.managed.enabled=true",
                        "spark.iam.authorization-server.signing-key.managed.private-key-root=")
                .withBean(IamSignKeyRepository.class, () -> mock(IamSignKeyRepository.class))
                .withBean(ManagedSigningKeyProperties.class, () -> properties(""))
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasMessageContaining("private-key-root");
                });
    }

    @Test
    void managedModeWithoutActiveKeyFailsStartupWithoutLegacyFallback() {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.listByIssuer(ISSUER)).thenReturn(Collections.emptyList());

        contextRunner
                .withPropertyValues(
                        "spark.iam.authorization-server.signing-key.managed.enabled=true",
                        "spark.iam.authorization-server.signing-key.managed.private-key-root=" + privateKeyRoot)
                .withBean(IamSignKeyRepository.class, () -> repository)
                .withBean(ManagedSigningKeyProperties.class, this::properties)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasMessageContaining("no ACTIVE managed signing key");
                    assertThat(context.getStartupFailure()).hasMessageContaining("bootstrap.jwk-file");
                });
    }

    @Test
    void managedModeEnabledBootstrapsFromClasspathJwkSetWhenExplicitlyAllowed() {
        java.util.concurrent.atomic.AtomicReference<com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey> savedKey =
                new java.util.concurrent.atomic.AtomicReference<>();
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.save(org.mockito.ArgumentMatchers.any(
                com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey.class)))
                .thenAnswer(invocation -> {
                    savedKey.set(invocation.getArgument(0));
                    return true;
                });
        when(repository.findActive(ISSUER, "RS256")).thenReturn(null);
        when(repository.listByIssuer(ISSUER)).thenAnswer(invocation -> savedKey.get() == null
                ? Collections.emptyList()
                : java.util.Collections.singletonList(savedKey.get()));

        contextRunner
                .withPropertyValues(
                        "spark.iam.authorization-server.signing-key.managed.enabled=true",
                        "spark.iam.authorization-server.signing-key.managed.private-key-root=" + privateKeyRoot,
                        "spark.iam.authorization-server.signing-key.bootstrap.source=jwk-set-file",
                        "spark.iam.authorization-server.signing-key.bootstrap.allow-classpath-source=true")
                .withBean(IamSignKeyRepository.class, () -> repository)
                .withBean(ManagedSigningKeyProperties.class, this::properties)
                .run(context -> {
                    assertThat(context).hasSingleBean(DatabaseManagedSigningKeyProvider.class);
                    assertThat(context).hasSingleBean(AuthorizationServerJwkSource.class);
                    AuthorizationServerJwkSource source = context.getBean(AuthorizationServerJwkSource.class);
                    assertThat(source.jwkSet().keys().get(0).keyId()).isEqualTo("apollo-resource-20260815-01");
                    org.mockito.ArgumentCaptor<com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey> saved =
                            org.mockito.ArgumentCaptor.forClass(
                                    com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey.class);
                    org.mockito.Mockito.verify(repository).save(saved.capture());
                    assertThat(saved.getValue().getState()).isEqualTo("ACTIVE");
                });
    }

    private IamSignKeyRepository repositoryWithActiveKey() throws Exception {
        RSAKey key = new RSAKeyGenerator(2048).keyID("assembly-active")
                .algorithm(JWSAlgorithm.RS256).generate();
        Path file = privateKeyRoot.resolve("assembly-active.json");
        byte[] content = key.toJSONString().getBytes(StandardCharsets.UTF_8);
        Files.write(file, content);
        IamSignKey metadata = new IamSignKey()
                .setIssuer(ISSUER)
                .setKeyId("assembly-active")
                .setKeyType("RSA")
                .setAlgorithm("RS256")
                .setState(IamSignKeyState.ACTIVE.name())
                .setActiveKeyMarker("ACTIVE")
                .setPrivateKeyLocation(file.toString())
                .setContentSha256(sha256(content))
                .setStateVersion(0)
                .setCreatedAt(LocalDateTime.now())
                .setUpdatedAt(LocalDateTime.now());
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.listByIssuer(ISSUER)).thenReturn(Collections.singletonList(metadata));
        return repository;
    }

    private ManagedSigningKeyProperties properties() {
        return properties(privateKeyRoot.toAbsolutePath().toString());
    }

    private ManagedSigningKeyProperties properties(String privateKeyRoot) {
        ManagedSigningKeyProperties properties = new ManagedSigningKeyProperties();
        properties.setPrivateKeyRoot(privateKeyRoot);
        return properties;
    }

    private String sha256(byte[] value) throws Exception {
        StringBuilder result = new StringBuilder();
        for (byte item : MessageDigest.getInstance("SHA-256").digest(value)) {
            result.append(String.format("%02x", item & 0xff));
        }
        return result.toString();
    }

    /**
     * 生产环境由 SparkIAM 自动配置注册授权服务器属性；定向上下文测试按同一契约显式绑定。
     */
    @Configuration
    @EnableConfigurationProperties(IamAuthorizationServerProperties.class)
    static class IamAuthorizationServerPropertiesConfiguration {
    }
}