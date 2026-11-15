package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.lang.reflect.Modifier;
import com.github.sparkzxl.security.keyring.api.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * 运行期密钥边界测试。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class RuntimeKeyBoundaryTest {

    @Test
    void onlyInfrastructureCanReachRuntimeMaterial() throws Exception {
        assertFalse(Modifier.isPublic(RuntimeSecurityKey.class.getModifiers()));
        assertFalse(
                Modifier.isPublic(
                        RuntimeSecurityKey.class.getDeclaredMethod("copyMaterial").getModifiers()));
        assertEquals(
                2,
                java.util.Arrays.stream(RuntimeSecurityKeyRegistry.class.getDeclaredMethods())
                        .filter(method -> Modifier.isPublic(method.getModifiers()))
                        .count());
        for (Class<?> api :
                new Class<?>[]{
                        VerificationSecretCipher.class,
                        BffTenantContextSigner.class,
                        AuditReferenceHasher.class,
                        SocialSubjectHasher.class,
                        SocialSecretStoreCipher.class,
                        TenantEmailPasswordCipher.class,
                        OssCredentialSealer.class
                }) {
            for (java.lang.reflect.Method method : api.getMethods()) {
                assertFalse(javax.crypto.SecretKey.class.isAssignableFrom(method.getReturnType()));
                assertNotEquals(RuntimeSecurityKey.class, method.getReturnType());
            }
        }
    }
}
