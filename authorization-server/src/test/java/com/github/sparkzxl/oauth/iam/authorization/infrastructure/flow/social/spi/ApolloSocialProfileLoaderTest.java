package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.social.spi;

import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidence;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenResponse;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Apollo社交资料Loader测试。
 *
 * @author zhouxinlei
 * @since 2026-08-21
 */
class ApolloSocialProfileLoaderTest {

    @Test
    void rebuildsProfileWithSafeAttributesFromEvidence() {
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("gender", "female");
        attributes.put("company", "Apollo");
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("providerId", "spc_42");
        claims.put("providerUserId", "provider-user");
        claims.put("displayName", "Alice");
        claims.put("profileAttributes", attributes);
        ExternalLoginEvidence evidence = new ExternalLoginEvidence("spc_42", "spc_42", "provider-user",
                new OAuth2TokenResponse("access-token", null, "Bearer", Instant.now().plusSeconds(60),
                        Collections.emptySet(), Collections.emptyMap()), claims, Instant.now().plusSeconds(60));

        SocialUserProfile profile = new ApolloSocialProfileLoader().load(evidence);

        assertEquals("Alice", profile.displayName());
        assertEquals("female", profile.attributes().get("gender"));
        assertEquals("Apollo", profile.attributes().get("company"));
        assertFalse(profile.attributes().containsKey("access_token"));
    }
}
