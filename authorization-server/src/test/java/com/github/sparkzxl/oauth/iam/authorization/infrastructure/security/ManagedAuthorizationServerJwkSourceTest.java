package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.oidc.client.jwks.Jwk;
import com.github.sparkzxl.iam.oidc.client.jwks.JwkSet;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ManagedAuthorizationServerJwkSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Managed授权ServerJWK来源测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ManagedAuthorizationServerJwkSourceTest {

    @Test
    void returnsTheActiveSigningKeyAndRetainedVerificationKeysFromTheProvider() {
        Jwk active = jwk("active-2026-07", "private-material");
        Jwk retired = jwk("retired-2026-01", null);
        JwkSet expected = new JwkSet(Arrays.asList(active, retired));
        ManagedAuthorizationServerJwkSource source =
                new ManagedAuthorizationServerJwkSource(() -> expected);

        JwkSet actual = source.jwkSet();

        assertSame(expected, actual);
        assertEquals("active-2026-07", actual.keys().get(0).keyId());
        assertEquals("retired-2026-01", actual.keys().get(1).keyId());
    }

    @Test
    void rejectsAProviderWithoutAnActivePrivateSigningKey() {
        ManagedAuthorizationServerJwkSource source =
                new ManagedAuthorizationServerJwkSource(() -> new JwkSet(Collections.singletonList(
                        jwk("public-only", null))));

        assertThrows(IllegalStateException.class, source::jwkSet);
    }

    private Jwk jwk(String keyId, String privateExponent) {
        java.util.Map<String, Object> parameters = new java.util.LinkedHashMap<>();
        parameters.put("kty", "RSA");
        parameters.put("kid", keyId);
        parameters.put("use", "sig");
        parameters.put("alg", "RS256");
        parameters.put("n", "modulus");
        parameters.put("e", "AQAB");
        if (privateExponent != null) {
            parameters.put("d", privateExponent);
        }
        return new Jwk("RSA", keyId, "sig", "RS256", "modulus", "AQAB",
                null, null, null, parameters);
    }
}
