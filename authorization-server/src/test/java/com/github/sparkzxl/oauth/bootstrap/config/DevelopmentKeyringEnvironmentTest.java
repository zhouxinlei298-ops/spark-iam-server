package com.github.sparkzxl.oauth.bootstrap.config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import com.github.sparkzxl.security.keyring.api.BffTenantContextSigner;
import com.github.sparkzxl.security.keyring.api.OssCredentialSealer;
import com.github.sparkzxl.security.keyring.api.SecurityKeyException;
import com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose;
import com.github.sparkzxl.security.keyring.api.SocialSecretStoreCipher;
import com.github.sparkzxl.security.keyring.api.TenantEmailPasswordCipher;
import com.github.sparkzxl.security.keyring.api.VerificationSecretCipher;
import com.github.sparkzxl.security.keyring.infrastructure.runtime.RuntimeSecurityKeyRegistry;
import com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 本地开发环境显式联调冒烟测试。
 *
 * <p>仅装配加密组件，不启动外部基础设施；材料只保留在进程环境中，不写入断言输出。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class DevelopmentKeyringEnvironmentTest {
    @Test
    void explicitlyLoadedDevelopmentEnvironmentResolvesAllPurposes() {
        runner().run(
                context -> {
                    assertTrue(
                            context.getStartupFailure() == null,
                            "Explicit crypto assembly must succeed");
                    RuntimeSecurityKeyRegistry registry =
                            context.getBean(RuntimeSecurityKeyRegistry.class);
                    for (SecurityKeyPurpose purpose : SecurityKeyPurpose.values()) {
                        assertTrue(registry.requireForWrite(purpose) != null);
                        assertTrue(registry.requireForRead(purpose, 1) != null);
                    }
                });
    }

    @Test
    void allPurposeServicesSurviveFreshAssemblyAndRejectSubstitution() {
        Map<String, String> records = new HashMap<>();
        runner().run(
                context -> {
                    assertTrue(context.getStartupFailure() == null);
                    VerificationSecretCipher verification =
                            context.getBean(VerificationSecretCipher.class);
                    TenantEmailPasswordCipher email =
                            context.getBean(
                                    com.github.sparkzxl.security.keyring.api
                                            .TenantEmailPasswordCipher.class);
                    SocialSecretStoreCipher social =
                            context.getBean(SocialSecretStoreCipher.class);
                    OssCredentialSealer oss = context.getBean(OssCredentialSealer.class);
                    records.put(
                            "verification", verification.encrypt("local-synthetic-record"));
                    records.put("email", email.encrypt("local-synthetic-record"));
                    records.put("subject", social.encryptSubject("local-synthetic-record"));
                    records.put(
                            "provider",
                            social.encryptClientSecret(
                                    "local-provider-a", "local-synthetic-record"));
                    records.put("oss", oss.encrypt("local-synthetic-record"));
                    records.put(
                            "audit",
                            context.getBean(
                                            com.github.sparkzxl.security.keyring.api
                                                    .AuditReferenceHasher.class)
                                    .hash("local-subject"));
                    records.put(
                            "social-hmac",
                            context.getBean(
                                            com.github.sparkzxl.security.keyring.api
                                                    .SocialSubjectHasher.class)
                                    .hash("local-subject"));
                    records.put(
                            "bff",
                            context.getBean(
                                            com.github.sparkzxl.security.keyring.api
                                                    .BffTenantContextSigner.class)
                                    .sign(
                                            "local-bff",
                                            "local-tenant",
                                            "1",
                                            "synthetic-bearer"));
                });
        // 新上下文会重建注册表/编解码器，且必须使用完全相同的稳定材料。
        runner().run(
                context -> {
                    assertTrue(context.getStartupFailure() == null);
                    VerificationSecretCipher verification =
                            context.getBean(VerificationSecretCipher.class);
                    TenantEmailPasswordCipher email =
                            context.getBean(
                                    com.github.sparkzxl.security.keyring.api
                                            .TenantEmailPasswordCipher.class);
                    SocialSecretStoreCipher social =
                            context.getBean(SocialSecretStoreCipher.class);
                    assertTrue(
                            "local-synthetic-record"
                                    .equals(
                                            verification.decrypt(
                                                    records.get("verification"))));
                    assertTrue(
                            "local-synthetic-record"
                                    .equals(email.decrypt(records.get("email"), "1")));
                    assertTrue(
                            "local-synthetic-record"
                                    .equals(social.decryptSubject(records.get("subject"))));
                    assertTrue(
                            "local-synthetic-record"
                                    .equals(
                                            social.decryptClientSecret(
                                                    "local-provider-a",
                                                    records.get("provider"))));
                    assertTrue(
                            "local-synthetic-record"
                                    .equals(
                                            context.getBean(
                                                            com.github.sparkzxl.security.keyring.api
                                                                    .OssCredentialSealer
                                                                    .class)
                                                    .decrypt(records.get("oss"))));
                    assertTrue(
                            records.get("audit")
                                    .equals(
                                            context.getBean(
                                                            com.github.sparkzxl.security.keyring.api
                                                                    .AuditReferenceHasher
                                                                    .class)
                                                    .hash("local-subject")));
                    assertTrue(
                            records.get("social-hmac")
                                    .equals(
                                            context.getBean(
                                                            com.github.sparkzxl.security.keyring.api
                                                                    .SocialSubjectHasher
                                                                    .class)
                                                    .hash("local-subject")));
                    assertFalse(records.get("audit").equals(records.get("social-hmac")));
                    BffTenantContextSigner bff =
                            context.getBean(BffTenantContextSigner.class);
                    assertTrue(
                            bff.verify(
                                    "local-bff",
                                    "local-tenant",
                                    "1",
                                    "synthetic-bearer",
                                    records.get("bff")));
                    assertFalse(
                            bff.verify(
                                    "local-bff",
                                    "other-tenant",
                                    "1",
                                    "synthetic-bearer",
                                    records.get("bff")));
                    assertFalse(
                            bff.verify(
                                    "local-bff",
                                    "local-tenant",
                                    "1",
                                    "changed-bearer",
                                    records.get("bff")));
                    assertThrows(
                            SecurityKeyException.class,
                            () -> email.decrypt(records.get("verification")));
                    assertThrows(
                            SecurityKeyException.class,
                            () ->
                                    social.decryptClientSecret(
                                            "local-provider-b", records.get("provider")));
                    assertThrows(
                            SecurityKeyException.class,
                            () -> social.decryptSubject(records.get("provider")));
                    String original = records.get("verification");
                    int start = original.lastIndexOf('.') + 1;
                    String tampered =
                            original.substring(0, start)
                                    + (original.charAt(start) == 'A' ? 'B' : 'A')
                                    + original.substring(start + 1);
                    assertThrows(
                            SecurityKeyException.class, () -> verification.decrypt(tampered));
                });
    }

    @Test
    void ownerOnlySecretFileLoadsSameMaterialAsEnvironment() throws Exception {
        assumeTrue("true".equals(System.getenv("APOLLO_LOCAL_KEYRING_SMOKE")));
        Path directory = Files.createTempDirectory("local-keyring-secret-").toRealPath();
        Path file = directory.resolve("verification-v1");
        try {
            Files.createFile(
                    file,
                    PosixFilePermissions.asFileAttribute(
                            PosixFilePermissions.fromString("rw-------")));
            Files.write(
                    file,
                    System.getenv("APOLLO_VERIFICATION_KEY")
                            .getBytes(StandardCharsets.US_ASCII));
            final String[] envelope = new String[1];
            runner().run(
                    context ->
                            envelope[0] =
                                    context.getBean(
                                                    com.github.sparkzxl.security.keyring.api
                                                            .VerificationSecretCipher.class)
                                            .encrypt("local-file-record"));
            runner().withPropertyValues(
                            "spark.iam.security.keyring.keys.verification-secret.material-ref=file:"
                                    + file)
                    .run(
                            context -> {
                                assertTrue(context.getStartupFailure() == null);
                                assertTrue(
                                        "local-file-record"
                                                .equals(
                                                        context.getBean(
                                                                        com.github.sparkzxl.security.keyring
                                                                                .api
                                                                                .VerificationSecretCipher
                                                                                .class)
                                                                .decrypt(envelope[0])));
                            });
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(directory);
        }
    }

    private ApplicationContextRunner runner() {
        boolean localFiles = "true".equals(System.getenv("APOLLO_LOCAL_KEYRING_FILE_SMOKE"));
        assumeTrue(
                localFiles || "true".equals(System.getenv("APOLLO_LOCAL_KEYRING_SMOKE")),
                "Run explicitly with controlled env or local files");
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        if (localFiles) {
            yaml.setResources(
                    new ClassPathResource("config/bootstrap-crypto.yml"),
                    new ClassPathResource("bootstrap-local.yml"));
        } else {
            yaml.setResources(new ClassPathResource("config/bootstrap-crypto.yml"));
        }
        Properties properties = yaml.getObject();
        String[] values =
                properties.stringPropertyNames().stream()
                        .map(name -> name + "=" + properties.getProperty(name))
                        .toArray(String[]::new);
        return new ApplicationContextRunner()
                .withUserConfiguration(SecurityKeyringConfiguration.class)
                .withPropertyValues(values)
                .withPropertyValues("spark.iam.security.keyring.validate-on-startup=true");
    }
}
