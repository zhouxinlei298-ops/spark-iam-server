package org.apollo.oauth.administration.authentication.interfaces.operations;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.authentication.ApplicationMfaConfigResult;
import org.apollo.oauth.administration.api.authentication.LoginMfaChallengeResult;
import org.apollo.oauth.administration.api.authentication.RestrictLoginResult;
import org.apollo.oauth.administration.api.authentication.TokenAdministrationOperations;
import org.apollo.oauth.administration.api.authentication.TokenUserInfoResult;
import org.apollo.oauth.administration.application.application.model.RestrictLoginVO;
import org.apollo.oauth.administration.application.application.service.ApplicationScopeUserService;
import org.apollo.oauth.iam.federation.social.login.application.service.TokenRevocationCompatibilityService;
import org.apollo.oauth.iam.federation.social.login.application.service.TokenUserInfoCompatibilityService;
import org.springframework.stereotype.Service;

/**
 * 令牌管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@Service
@DubboService
@RequiredArgsConstructor
public class TokenAdministrationOperationsDubboImpl implements TokenAdministrationOperations {

    private final ApplicationScopeUserService applicationScopeUserService;
    private final TokenUserInfoCompatibilityService tokenUserInfoCompatibilityService;
    private final TokenRevocationCompatibilityService tokenRevocationCompatibilityService;

    /**
     * {@inheritDoc}
     */
    @Override
    public RestrictLoginResult checkUserRestrictLogin(String appId, String username) {
        RestrictLoginVO vo = applicationScopeUserService.checkUserRestrictLogin(appId, username);
        return RestrictLoginResult.builder()
                .allowLogin(vo.isAllowLogin())
                .build();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationMfaConfigResult getMfaConfigByAppId(String appId, String username, String scene) {
        return ApplicationMfaConfigResult.builder()
                .mfaStatus(false)
                .build();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LoginMfaChallengeResult createLoginMfaChallenge(String appId, String username) {
        return LoginMfaChallengeResult.builder().required(false).build();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TokenUserInfoResult userinfo(String accessToken) {
        return tokenUserInfoCompatibilityService.userinfo(accessToken);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean revokeToken(String accessToken) {
        return tokenRevocationCompatibilityService.revoke(accessToken);
    }
}
