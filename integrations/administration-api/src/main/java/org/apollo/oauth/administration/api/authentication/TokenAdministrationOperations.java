package org.apollo.oauth.administration.api.authentication;

/**
 * 令牌管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface TokenAdministrationOperations {

    /**
     * 检查用户Restrict登录。
     *
     * @param appId    应用ID
     * @param username 用户名参数
     * @return 处理结果
     */
    RestrictLoginResult checkUserRestrictLogin(String appId, String username);

    /**
     * 获取MFA配置（按应用ID）。
     *
     * @param appId    应用ID
     * @param username 用户名参数
     * @param scene    scene参数
     * @return 处理结果
     */
    ApplicationMfaConfigResult getMfaConfigByAppId(String appId, String username, String scene);

    /**
     * 用户信息。
     *
     * @param accessToken 访问令牌参数
     * @return 处理结果
     */
    TokenUserInfoResult userinfo(String accessToken);

    /**
     * 撤销ken。
     *
     * @param accessToken 访问令牌参数
     * @return 是否成功
     */
    Boolean revokeToken(String accessToken);

    /**
     * 创建登录MFA挑战。
     *
     * @param appId    应用ID
     * @param username 用户名参数
     * @return 处理结果
     */
    LoginMfaChallengeResult createLoginMfaChallenge(String appId, String username);
}
