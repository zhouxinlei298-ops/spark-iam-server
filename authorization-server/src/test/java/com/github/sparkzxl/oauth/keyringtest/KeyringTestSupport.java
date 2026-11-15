package com.github.sparkzxl.oauth.keyringtest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import com.github.sparkzxl.security.keyring.api.*;
import com.github.sparkzxl.security.keyring.infrastructure.runtime.*;
import org.springframework.mock.env.MockEnvironment;

/**
 * 密钥环Test支持类。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public final class KeyringTestSupport {
    private KeyringTestSupport() {
    }

    /**
     * 材料。
     *
     * @param label label参数
     * @return 字符串结果
     */
    public static String material(String label) {
        try {
            return Base64.getEncoder()
                    .encodeToString(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(label.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
    }

    /**
     * 注册表。
     *
     * @param purpose  用途参数
     * @param material material参数
     * @return 处理结果
     */
    public static RuntimeSecurityKeyRegistry registry(SecurityKeyPurpose purpose, String material) {
        MockEnvironment environment = new MockEnvironment().withProperty("test.key", material);
        SecurityKeyringProperties properties = new SecurityKeyringProperties();
        SecurityKeyringProperties.Key key = new SecurityKeyringProperties.Key();
        key.setPurpose(purpose);
        key.setMaterialRef("property:test.key");
        properties.getKeys().put("test-purpose", key);
        return new RuntimeSecurityKeyRegistry(
                properties, new SecurityKeyMaterialRefResolver(environment, name -> null));
    }

    /**
     * 验证。
     *
     * @param label label参数
     * @return 处理结果
     */
    public static VerificationSecretCipher verification(String label) {
        return new SecurityKeyringConfiguration()
                .verificationSecretCipher(
                        registry(
                                SecurityKeyPurpose.VERIFICATION_SECRET_ENCRYPTION,
                                material(label)));
    }

    /**
     * BFF。
     *
     * @param label label参数
     * @return 处理结果
     */
    public static BffTenantContextSigner bff(String label) {
        return new SecurityKeyringConfiguration()
                .bffTenantContextSigner(
                        registry(SecurityKeyPurpose.BFF_TENANT_CONTEXT_SIGNING, material(label)));
    }

    /**
     * 审计。
     *
     * @param encoded encoded参数
     * @return 处理结果
     */
    public static AuditReferenceHasher audit(String encoded) {
        AuditReferenceHasher hasher =
                new SecurityKeyringConfiguration()
                        .auditReferenceHasher(
                                registry(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC, encoded));
        hasher.writeVersion();
        return hasher;
    }

    /**
     * 社交Cipher。
     *
     * @return 处理结果
     */
    public static SocialSecretStoreCipher socialCipher() {
        return new SecurityKeyringConfiguration()
                .socialSecretStoreCipher(
                        registry(
                                SecurityKeyPurpose.SOCIAL_SECRET_STORE_ENCRYPTION,
                                material("social-cipher-test")));
    }

    /**
     * 社交Hasher。
     *
     * @param configured configured参数
     * @return 处理结果
     */
    public static SocialSubjectHasher socialHasher(boolean configured) {
        return new SecurityKeyringConfiguration()
                .socialSubjectHasher(
                        registry(
                                SecurityKeyPurpose.SOCIAL_SUBJECT_HMAC,
                                configured ? material("social-subject-test") : ""));
    }

}
