package org.apollo.oauth.iam.federation.social.login.infrastructure.security;

import com.github.sparkzxl.iam.core.util.StringUtils;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2CallbackRequest;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenResponse;
import com.github.sparkzxl.iam.social.adapter.SocialLoginAdapterResult;
import com.github.sparkzxl.iam.social.adapter.SocialLoginProviderAdapter;
import com.github.sparkzxl.iam.social.authorization.SocialAuthorizationTransaction;
import com.github.sparkzxl.iam.social.authorization.ValidatedSocialCallback;
import com.github.sparkzxl.iam.social.error.SocialLoginException;
import com.github.sparkzxl.iam.social.flow.client.SocialLoginProviderAdapterDispatcher;
import com.github.sparkzxl.iam.social.flow.client.SocialLoginProviderGateway;
import com.github.sparkzxl.iam.social.flow.model.SocialLoginResult;
import com.github.sparkzxl.iam.social.profile.DefaultSocialProfileConverter;
import com.github.sparkzxl.iam.social.profile.SocialProfileConverter;
import com.github.sparkzxl.iam.social.profile.SocialUserProfile;
import com.github.sparkzxl.iam.social.provider.SocialLoginProvider;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Apollo社交登录提供方Gateway。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloSocialLoginProviderGateway implements SocialLoginProviderGateway {

    private final SocialLoginProviderAdapterDispatcher adapterDispatcher;
    private final SocialProfileConverter profileConverter;

    /**
     * ApolloSocialLoginProviderGateway构造器。
     *
     * @param adapters 适配器参数
     */
    public ApolloSocialLoginProviderGateway(List<SocialLoginProviderAdapter> adapters) {
        this.adapterDispatcher = new SocialLoginProviderAdapterDispatcher(adapters);
        this.profileConverter = new DefaultSocialProfileConverter();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean supportsAdapter(SocialLoginProvider provider) {
        return adapterDispatcher.findAdapter(provider).isPresent();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String beginAuthorization(SocialAuthorizationTransaction transaction) {
        return requireAdapter(transaction.provider()).beginAuthorization(transaction);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SocialLoginResult completeAuthorization(ValidatedSocialCallback callback) {
        SocialLoginProvider provider = callback.provider();
        SocialLoginAdapterResult adapterResult = requireAdapter(provider).completeAuthorization(callback);
        SocialUserProfile profile = requireProfile(adapterResult == null ? null : adapterResult.profile(),
                provider.providerId());
        return new SocialLoginResult(provider, adapterResult.tokenResponse(), profile, profileConverter.convert(profile));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String beginOAuth2Authorization(SocialLoginProvider provider, java.net.URI requestedRedirectUri,
                                           java.util.Set<String> scopes) {
        throw SocialLoginException.adapterOperationUnsupported(provider.providerId(), "oauth2_authorization");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SocialLoginResult completeOAuth2Authorization(SocialLoginProvider provider,
                                                         OAuth2CallbackRequest callbackRequest) {
        throw SocialLoginException.adapterOperationUnsupported(provider.providerId(), "oauth2_authorization");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SocialUserProfile loadProfile(SocialLoginProvider provider, String accessToken) {
        return requireProfile(requireAdapter(provider).loadProfile(provider, accessToken), provider.providerId());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OAuth2TokenResponse refreshToken(SocialLoginProvider provider, String refreshToken) {
        return adapterDispatcher.refreshToken(provider, refreshToken);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void revokeToken(SocialLoginProvider provider, String accessToken) {
        adapterDispatcher.revokeToken(provider, accessToken);
    }

    private SocialLoginProviderAdapter requireAdapter(SocialLoginProvider provider) {
        return adapterDispatcher.findAdapter(provider)
                .orElseThrow(() -> SocialLoginException.adapterOperationUnsupported(provider.providerId(), "login"));
    }

    private SocialUserProfile requireProfile(SocialUserProfile profile, String providerId) {
        if (profile == null || StringUtils.isBlank(profile.providerUserId())) {
            throw SocialLoginException.profileUserIdMissing(providerId);
        }
        return profile;
    }
}
