package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.oidc.client.flow.OidcLoginAuthenticationRequest;
import com.github.sparkzxl.iam.oidc.client.flow.OidcProtocolCompletion;

/**
 * BFFOIDC回调服务。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@FunctionalInterface
public interface BffOidcCallbackService {

    /**
     * 完成。
     *
     * @param request OIDC 登录认证请求
     * @return 协议完成结果，标明认证是否完成
     */
    OidcProtocolCompletion complete(OidcLoginAuthenticationRequest request);
}
