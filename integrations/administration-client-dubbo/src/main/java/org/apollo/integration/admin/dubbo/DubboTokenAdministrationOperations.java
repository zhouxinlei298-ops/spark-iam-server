package org.apollo.integration.admin.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.authentication.ApplicationMfaConfigResult;
import org.apollo.oauth.administration.api.authentication.LoginMfaChallengeResult;
import org.apollo.oauth.administration.api.authentication.RestrictLoginResult;
import org.apollo.oauth.administration.api.authentication.TokenAdministrationOperations;
import org.apollo.oauth.administration.api.authentication.TokenUserInfoResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo令牌管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Component
@RequiredArgsConstructor
public class DubboTokenAdministrationOperations implements TokenAdministrationOperations {

    @DubboReference
    private TokenAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public RestrictLoginResult checkUserRestrictLogin(String appId, String username) {
        return delegate.checkUserRestrictLogin(appId, username);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationMfaConfigResult getMfaConfigByAppId(String appId, String username, String scene) {
        return delegate.getMfaConfigByAppId(appId, username, scene);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TokenUserInfoResult userinfo(String accessToken) {
        return delegate.userinfo(accessToken);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean revokeToken(String accessToken) {
        return delegate.revokeToken(accessToken);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LoginMfaChallengeResult createLoginMfaChallenge(String appId, String username) {
        return delegate.createLoginMfaChallenge(appId, username);
    }
}
