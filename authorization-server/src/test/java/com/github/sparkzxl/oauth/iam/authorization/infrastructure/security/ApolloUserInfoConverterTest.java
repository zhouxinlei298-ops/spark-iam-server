package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.oidc.userinfo.UserInfoEndpointResponse;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Apollo用户信息转换器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApolloUserInfoConverterTest {

    private ApolloUserInfoConverter converter;

    @BeforeEach
    void setUp() {
        converter = new ApolloUserInfoConverter();
    }

    @Test
    void convertsStandardOidcFieldsAndApolloUserTypeClaimsFromTokenIdentity() {
        AuthenticatedIdentity identity = identity("42", userInfoClaims());

        UserInfoEndpointResponse response = converter.convert(identity, Collections.singleton("openid"));

        assertEquals("42", response.subject());
        assertEquals("Alice Zhang", response.name());
        assertEquals("alice", response.preferredUsername());
        assertEquals("alice-z", response.nickname());
        assertEquals("a****e@example.com", response.email());
        assertEquals("138****8000", response.phoneNumber());
        assertEquals("https://cdn.example/avatar.png", response.picture());
        assertEquals("Hangzhou", response.address());
        assertEquals("master", response.claims().get("userType"));
        assertEquals("管理端用户", response.claims().get("userTypeName"));
        assertEquals("tenant-a", response.claims().get("tenant_id"));
    }

    @Test
    void rejectsNullIdentity() {
        IamException exception = assertThrows(IamException.class,
                () -> converter.convert(null, Collections.singleton("openid")));

        assertEquals("invalid_token", exception.code());
    }

    private AuthenticatedIdentity identity(String subject, Map<String, Object> claims) {
        return new AuthenticatedIdentity(new IdentityPrincipal(subject, "alice", "Alice", "a****e@example.com",
                "tenant-a", Collections.emptyMap()), Collections.emptySet(),
                Instant.now(), claims);
    }

    private Map<String, Object> userInfoClaims() {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("name", "Alice Zhang");
        claims.put("nickname", "alice-z");
        claims.put("picture", "https://cdn.example/avatar.png");
        claims.put("email_verified", Boolean.TRUE);
        claims.put("phone_number", "138****8000");
        claims.put("phone_number_verified", Boolean.FALSE);
        claims.put("gender", "female");
        claims.put("birthdate", "2000-01-01");
        claims.put("address", "Hangzhou");
        claims.put("userType", "master");
        claims.put("userTypeName", "管理端用户");
        return claims;
    }
}
