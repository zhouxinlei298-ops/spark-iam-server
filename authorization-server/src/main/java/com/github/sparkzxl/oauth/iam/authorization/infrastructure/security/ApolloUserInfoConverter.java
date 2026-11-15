package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.oidc.userinfo.UserInfoConverter;
import com.github.sparkzxl.iam.server.oidc.userinfo.UserInfoEndpointResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Apollo用户信息转换器。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloUserInfoConverter implements UserInfoConverter {

    /**
     * ApolloUserInfoConverter构造器。
     *
     */
    public ApolloUserInfoConverter() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserInfoEndpointResponse convert(AuthenticatedIdentity identity, Set<String> scopes) {
        if (identity == null || identity.principal() == null) {
            throw new IamException(OAuth2ErrorCodes.INVALID_TOKEN,
                    "No authenticated identity is associated with this token");
        }
        Map<String, Object> claims = identity.claims();
        Map<String, Object> customClaims = new LinkedHashMap<>();
        customClaims.put("userType", claims.get("userType"));
        customClaims.put("userTypeName", claims.get("userTypeName"));
        customClaims.put("tenant_id", identity.principal().tenantId());
        return new UserInfoEndpointResponse(
                identity.principal().subject(),
                stringClaim(claims, "name"),
                identity.principal().username(),
                null,
                null,
                null,
                stringClaim(claims, "nickname"),
                null,
                stringClaim(claims, "picture"),
                null,
                identity.principal().email(),
                booleanClaim(claims, "email_verified"),
                stringClaim(claims, "gender"),
                stringClaim(claims, "birthdate"),
                null,
                null,
                stringClaim(claims, "phone_number"),
                booleanClaim(claims, "phone_number_verified"),
                stringClaim(claims, "address"),
                null,
                customClaims);
    }

    private String stringClaim(Map<String, Object> claims, String name) {
        Object value = claims == null ? null : claims.get(name);
        return value instanceof String ? (String) value : null;
    }

    private Boolean booleanClaim(Map<String, Object> claims, String name) {
        Object value = claims == null ? null : claims.get(name);
        return value instanceof Boolean ? (Boolean) value : null;
    }
}
