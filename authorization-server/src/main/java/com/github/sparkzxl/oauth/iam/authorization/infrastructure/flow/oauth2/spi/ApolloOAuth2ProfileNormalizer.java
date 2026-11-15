package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.oauth2.spi;

import com.github.sparkzxl.iam.oauth2.client.flow.profile.OAuth2ProfileNormalizer;
import com.github.sparkzxl.iam.oauth2.client.userinfo.OAuth2UserProfile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * ApolloO认证2资料Normalizer。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloOAuth2ProfileNormalizer implements OAuth2ProfileNormalizer {

    /**
     * {@inheritDoc}
     */
    @Override
    public OAuth2UserProfile normalize(OAuth2UserProfile profile) {
        return profile;
    }
}
