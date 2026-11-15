package com.github.sparkzxl.oauth.iam.authorization.application.port;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;

/**
 * <p>
 * 管理面当前认证身份读取端口
 * </p>
 * <p>返回 {@code /admin/**} 请求边界上由 Bearer 拦截器解析并绑定一次的
 * {@link AuthenticatedIdentity}（含 authenticatedAt 与登录 claims）；请求上下文与
 * 框架身份类型属于 infrastructure 细节。未绑定身份时 fail-closed。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public interface AdminAuthenticatedIdentityProvider {

    /**
     * 读取当前请求的管理面认证身份。
     *
     * @return 非空认证身份
     * @throws IllegalStateException 未绑定受信上下文或身份缺失时抛出
     */
    AuthenticatedIdentity requiredIdentity();

    /**
     * 读取当前请求的已注册客户端标识（Bearer 拦截器绑定的 OauthContext clientId）。
     *
     * @return 非空客户端标识
     * @throws IllegalStateException 未绑定受信上下文或客户端标识缺失时抛出
     */
    String requiredClientId();
}
