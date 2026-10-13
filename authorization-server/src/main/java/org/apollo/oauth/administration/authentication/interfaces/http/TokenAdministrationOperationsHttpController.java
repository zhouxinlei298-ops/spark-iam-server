package org.apollo.oauth.administration.authentication.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.api.authentication.ApplicationMfaConfigResult;
import org.apollo.oauth.administration.api.authentication.LoginMfaChallengeResult;
import org.apollo.oauth.administration.api.authentication.RestrictLoginResult;
import org.apollo.oauth.administration.api.authentication.TokenAdministrationOperations;
import org.apollo.oauth.administration.api.authentication.TokenUserInfoResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 令牌管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
@RequiredArgsConstructor
public class TokenAdministrationOperationsHttpController {

    private final TokenAdministrationOperations operations;

    /**
     * 检查用户Restrict登录。
     *
     * @param appId    应用ID
     * @param username 用户名参数
     * @return 处理结果
     */
    @GetMapping("/tokens:restrict-login")
    public RestrictLoginResult checkUserRestrictLogin(@RequestParam("appId") String appId,
                                                      @RequestParam("username") String username) {
        return operations.checkUserRestrictLogin(appId, username);
    }

    /**
     * 获取MFA配置（按应用ID）。
     *
     * @param appId    应用ID
     * @param username 用户名参数
     * @param scene    scene参数
     * @return 处理结果
     */
    @GetMapping("/tokens:mfa-config")
    public ApplicationMfaConfigResult getMfaConfigByAppId(@RequestParam("appId") String appId,
                                                          @RequestParam("username") String username,
                                                          @RequestParam("scene") String scene) {
        return operations.getMfaConfigByAppId(appId, username, scene);
    }

    /**
     * 用户信息。
     *
     * @param accessToken 访问令牌参数
     * @return 处理结果
     */
    @GetMapping("/tokens:userinfo")
    public TokenUserInfoResult userinfo(@RequestParam("accessToken") String accessToken) {
        return operations.userinfo(accessToken);
    }

    /**
     * 撤销ken。
     *
     * @param accessToken 访问令牌参数
     * @return 是否成功
     */
    @PostMapping("/tokens:revoke")
    public Boolean revokeToken(@RequestParam("accessToken") String accessToken) {
        return operations.revokeToken(accessToken);
    }

    /**
     * 创建登录MFA挑战。
     *
     * @param appId    应用ID
     * @param username 用户名参数
     * @return 处理结果
     */
    @PostMapping("/tokens:mfa-challenge")
    public LoginMfaChallengeResult createLoginMfaChallenge(@RequestParam("appId") String appId,
                                                           @RequestParam("username") String username) {
        return operations.createLoginMfaChallenge(appId, username);
    }
}
