package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.social.spi;

import com.github.sparkzxl.iam.core.exception.IamInvalidArgumentException;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidence;
import com.github.sparkzxl.iam.social.flow.profile.SocialProfileLoader;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import java.util.Collections;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Apollo社交资料Loader。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloSocialProfileLoader implements SocialProfileLoader {

    /**
     * {@inheritDoc}
     */
    @Override
    public SocialUserProfile load(ExternalLoginEvidence evidence) {
        if (evidence == null) {
            return null;
        }
        Map<String, Object> claims = evidence.verifiedClaims();
        if (claims == null || claims.isEmpty()) {
            throw new IamInvalidArgumentException("Social profile verifiedClaims not null ");
        }
        String providerId = stringClaim(claims, "providerId", evidence.registrationId());
        String providerUserId = stringClaim(claims, "providerUserId", evidence.externalSubject());
        String username = stringClaim(claims, "username", null);
        String displayName = stringClaim(claims, "displayName", null);
        String email = stringClaim(claims, "email", null);
        String avatarUrl = stringClaim(claims, "avatarUrl", null);
        String unionId = stringClaim(claims, "unionId", null);
        String phoneNumber = stringClaim(claims, "phoneNumber", null);
        return SocialUserProfile.builder()
                .providerId(providerId)
                .providerUserId(providerUserId)
                .username(username)
                .displayName(displayName)
                .email(email)
                .avatarUrl(avatarUrl)
                .unionId(unionId)
                .phoneNumber(phoneNumber)
                .attributes(profileAttributes(claims.get("profileAttributes")))
                .build();
    }

    private Map<String, Object> profileAttributes(Object value) {
        if (!(value instanceof Map)) {
            return Collections.emptyMap();
        }
        Map<?, ?> source = (Map<?, ?>) value;
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (entry.getKey() instanceof String && entry.getValue() != null) {
                result.put((String) entry.getKey(), entry.getValue());
            }
        }
        return result;
    }

    private String stringClaim(Map<String, Object> claims, String key, String defaultValue) {
        Object value = claims.get(key);
        String result = value == null ? null : String.valueOf(value);
        return StringUtils.isBlank(result) ? defaultValue : result;
    }
}
