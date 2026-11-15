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
     * @param request 请求参数
     * @return 处理结果
     */
    OidcProtocolCompletion complete(OidcLoginAuthenticationRequest request);
}
