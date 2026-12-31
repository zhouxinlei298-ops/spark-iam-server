package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ParameterNames;

/**
 * BFF令牌Revocation。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
public interface BffTokenRevocation {

    String HINT_ACCESS_TOKEN = OAuth2ParameterNames.ACCESS_TOKEN;
    String HINT_REFRESH_TOKEN = OAuth2ParameterNames.REFRESH_TOKEN;

    /**
     * 撤销。
     *
     * @param token         待撤销的令牌值
     * @param tokenTypeHint 令牌类型提示，access_token 或 refresh_token
     * @param clientId      客户端ID
     */
    void revoke(String token, String tokenTypeHint, String clientId);
}
