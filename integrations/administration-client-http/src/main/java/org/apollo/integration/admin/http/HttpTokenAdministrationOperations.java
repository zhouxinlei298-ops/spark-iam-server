package org.apollo.integration.admin.http;

import java.util.HashMap;
import java.util.Map;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.authentication.ApplicationMfaConfigResult;
import org.apollo.oauth.administration.api.authentication.LoginMfaChallengeResult;
import org.apollo.oauth.administration.api.authentication.RestrictLoginResult;
import org.apollo.oauth.administration.api.authentication.TokenAdministrationOperations;
import org.apollo.oauth.administration.api.authentication.TokenUserInfoResult;

/**
 * HTTP令牌管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpTokenAdministrationOperations implements TokenAdministrationOperations {

    private final HttpInvocationExecutor executor;

    /**
     * HttpTokenAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpTokenAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RestrictLoginResult checkUserRestrictLogin(String appId, String username) {
        Map<String, Object> params = new HashMap<>();
        params.put("appId", appId);
        params.put("username", username);
        return executor.getForObject(AdministrationPaths.TOKENS_RESTRICT_LOGIN, RestrictLoginResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationMfaConfigResult getMfaConfigByAppId(String appId, String username, String scene) {
        Map<String, Object> params = new HashMap<>();
        params.put("appId", appId);
        params.put("username", username);
        params.put("scene", scene);
        return executor.getForObject(AdministrationPaths.TOKENS_MFA_CONFIG, ApplicationMfaConfigResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TokenUserInfoResult userinfo(String accessToken) {
        Map<String, Object> params = new HashMap<>();
        params.put("accessToken", accessToken);
        return executor.getForObject(AdministrationPaths.TOKENS_USERINFO, TokenUserInfoResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean revokeToken(String accessToken) {
        Map<String, Object> params = new HashMap<>();
        params.put("accessToken", accessToken);
        return executor.postForObject(AdministrationPaths.TOKENS_REVOKE, null, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LoginMfaChallengeResult createLoginMfaChallenge(String appId, String username) {
        Map<String, Object> params = new HashMap<>();
        params.put("appId", appId);
        params.put("username", username);
        return executor.postForObject(AdministrationPaths.TOKENS_MFA_CHALLENGE, params, LoginMfaChallengeResult.class);
    }
}
