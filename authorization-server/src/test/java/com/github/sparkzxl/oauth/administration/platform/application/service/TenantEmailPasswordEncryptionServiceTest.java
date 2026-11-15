package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 租户邮箱密码Encryption服务测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
class TenantEmailPasswordEncryptionServiceTest {
    private final java.util.IdentityHashMap<SecurityKeyringProperties, Map<String, String>>
            materials = new java.util.IdentityHashMap<>();

    @Test
    void decryptsValuesEncryptedWithAnOlderConfiguredKeyVersion() {
        SecurityKeyringProperties oldProperties =
                properties(
                        "1",
                        keys(
                                "1",
                                com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.material(
                                        "smtp-1")));
        TenantEmailPasswordEncryptionService.EncryptedPassword encrypted =
                new TenantEmailPasswordEncryptionService(email(oldProperties))
                        .encrypt("smtp-password");

        SecurityKeyringProperties rotatedProperties =
                properties(
                        "2",
                        keys(
                                "1",
                                com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.material(
                                        "smtp-1"),
                                "2",
                                com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.material(
                                        "smtp-2")));
        TenantEmailPasswordEncryptionService service =
                new TenantEmailPasswordEncryptionService(email(rotatedProperties));

        assertEquals(
                "smtp-password",
                service.decrypt(encrypted.getCiphertext(), encrypted.getKeyVersion()));
        TenantEmailPasswordEncryptionService.EncryptedPassword latest =
                service.encrypt("new-password");
        assertEquals("2", latest.getKeyVersion());
        assertNotEquals("new-password", latest.getCiphertext());
    }

    @Test
    void refusesToEncryptWhenTheActiveKeyIsNotConfigured() {
        SecurityKeyringProperties properties = properties("1", new LinkedHashMap<String, String>());
        TenantEmailPasswordEncryptionService service =
                new TenantEmailPasswordEncryptionService(email(properties));

        assertThrows(
                com.github.sparkzxl.security.keyring.api.SecurityKeyException.class,
                () -> service.encrypt("smtp-password"));
    }

    @Test
    void rejectsEnvelopeTooLargeForExistingColumnAndStoredVersionMismatch() {
        TenantEmailPasswordEncryptionService service =
                new TenantEmailPasswordEncryptionService(
                        email(
                                properties(
                                        "1",
                                        keys(
                                                "1",
                                                com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport
                                                        .material("smtp-capacity")))));
        String oversized = String.join("", java.util.Collections.nCopies(512, "x"));
        assertThrows(IllegalStateException.class, () -> service.encrypt(oversized));
        TenantEmailPasswordEncryptionService.EncryptedPassword encrypted =
                service.encrypt("test-password");
        assertThrows(
                com.github.sparkzxl.security.keyring.api.SecurityKeyException.class,
                () -> service.decrypt(encrypted.getCiphertext(), "2"));
    }

    private SecurityKeyringProperties properties(String activeVersion, Map<String, String> keys) {
        SecurityKeyringProperties properties = new SecurityKeyringProperties();
        if (keys.isEmpty()) {
            return properties;
        }
        SecurityKeyringProperties.Key key = new SecurityKeyringProperties.Key();
        key.setPurpose(
                com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
                        .TENANT_EMAIL_PASSWORD_ENCRYPTION);
        key.setActiveVersion(Integer.parseInt(activeVersion));
        for (Map.Entry<String, String> entry : keys.entrySet()) {
            String name = "SMTP_TEST_VERSION_" + entry.getKey();
            // 合成测试属性由下方测试解析器提供。
            key.getVersions().put(Integer.parseInt(entry.getKey()), "property:" + name);
        }
        key.setReadVersions(new java.util.ArrayList<>(key.getVersions().keySet()));
        properties.getKeys().put("tenant-email", key);
        materials.put(properties, keys);
        return properties;
    }

    private com.github.sparkzxl.security.keyring.api.TenantEmailPasswordCipher email(
            SecurityKeyringProperties properties) {
        org.springframework.mock.env.MockEnvironment environment =
                new org.springframework.mock.env.MockEnvironment();
        for (Map.Entry<String, String> entry :
                materials.getOrDefault(properties, java.util.Collections.emptyMap()).entrySet()) {
            environment.setProperty("SMTP_TEST_VERSION_" + entry.getKey(), entry.getValue());
        }
        return new com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration()
                .tenantEmailPasswordCipher(
                        new com.github.sparkzxl.security.keyring.infrastructure.runtime.RuntimeSecurityKeyRegistry(
                                properties,
                                new com.github.sparkzxl.security.keyring.infrastructure.runtime
                                        .SecurityKeyMaterialRefResolver(
                                        environment, name -> null)));
    }

    private Map<String, String> keys(String... values) {
        Map<String, String> keys = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            keys.put(values[index], values[index + 1]);
        }
        return keys;
    }
}
