package com.github.sparkzxl.oauth.sharedkernel.security;

/**
 * 管理面认证身份在 OauthContext 中的属性键。
 *
 * <p>{@code IamAdminBearerInterceptor} 在请求边界绑定，IAM authorization 域的身份端口读取；
 * 常量下沉共享内核，避免 administration 与 iam 两侧因常量引用产生跨域依赖。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public final class AdminIdentityContextAttributes {

    /**
     * OauthContext 属性键：承载管理面 {@code AuthenticatedIdentity}。
     */
    public static final String IDENTITY = "spark.iam.admin.identity";

    private AdminIdentityContextAttributes() {
    }
}
