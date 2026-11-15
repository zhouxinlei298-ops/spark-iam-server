package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * 验证 OSS 操作契约与资源安全边界。
 *
 * @author zhouxinlei
 * @see OssSecretResolver
 * @since 2026-10-06
 */
public class OssSecretResolverTest {

    /**
     * 验证本地凭据引用解析与脱敏输出。
     */
    @Test
    public void localReferenceResolvesWithoutCredentialOutput() {
        EnvironmentOssSecretResolver resolver =
                new EnvironmentOssSecretResolver(
                        name -> name.endsWith("ACCESS_KEY") ? "access-value" : "secret-value");
        OssCredentials credentials = resolver.resolve("env:BUSINESS_TEST");
        assertEquals("access-value", credentials.getAccessKey());
        assertFalse(credentials.toString().contains("access-value"));
        assertFalse(credentials.toString().contains("secret-value"));
    }

    /**
     * 验证缺失或不支持的凭据引用被拒绝。
     */
    @Test
    public void missingOrUnsupportedReferencesFailClosed() {
        EnvironmentOssSecretResolver resolver = new EnvironmentOssSecretResolver(name -> null);
        for (String ref : new String[]{null, "env:lowercase", "file:/tmp/key", "env:TEST"}) {
            try {
                resolver.resolve(ref);
                fail("Missing/unsupported secret was accepted");
            } catch (IllegalArgumentException expected) {
            }
        }
    }
}
