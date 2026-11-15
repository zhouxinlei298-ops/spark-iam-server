package com.github.sparkzxl.oauth.administration.shared.contract.application;

/**
 * OAuth 客户端上下文不存在。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-07
 */
public class OAuthClientContextNotFoundException extends RuntimeException {

    /**
     * OAuthClientContextNotFoundException构造器。
     *
     */
    public OAuthClientContextNotFoundException() {
        super("CLIENT_CONTEXT_NOT_FOUND");
    }
}
