package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * <p>
 * 协议面能力配置（{@code spark.iam.protocol-plane.*}）。
 * </p>
 *
 * <p>这是**部署级**能力声明，不是按调用方的 HTTP ACL：同一 issuer 的 JWKS/Discovery 内容不随
 * {@code client_id}、来源 IP 或 Header 变化。切换能力必须改部署配置并重启，避免同一 URL 对不同调用方
 * 表现为不同协议面（见协议面能力与 Token 受众绑定设计计划 D-P01/D-P02）。</p>
 *
 * <p>本类只声明能力与受众策略，实际端点开关由框架配置
 * {@code spark-iam.authorization-server.jwks-enabled} / {@code discovery-enabled} 承载；
 * 两者的组合由 {@link ApolloProtocolPlaneContractValidator} 在启动期强制一致，不一致直接拒绝启动。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@ConfigurationProperties(prefix = "spark.iam.protocol-plane")
public class ApolloProtocolPlaneProperties
        implements
                com.github.sparkzxl.oauth.administration.shared.contract.application.ProtocolPlaneAudiencePolicyReader {

    /**
     * 对外稳定 issuer；必须与部署契约和框架 issuer 完全一致。
     */
    private String issuer;

    /**
     * 是否发布 OAuth 授权服务器元数据。
     */
    private boolean oauthMetadata = true;

    /**
     * 是否启用 OIDC 能力（Discovery 与 ID Token 语义）。
     */
    private boolean oidcEnabled = true;

    /**
     * access token 格式；本期仅支持 {@code jwt}，不引入 opaque 第二格式。
     */
    private String accessTokenFormat = "jwt";

    /**
     * 受众策略：{@code required-resource} 强制携带 RFC 8707 {@code resource}；
     * {@code default-client} 允许第一方缺省回退 {@code aud=client_id}。
     */
    private AudiencePolicy audiencePolicy = AudiencePolicy.REQUIRED_RESOURCE;

    /**
     * 策略 Bean 未装配（{@code spark.iam.protocol-plane.issuer} 未配置）时的对外展示值；
     * 该状态下框架保持历史行为（带 resource 才写 aud），即 pass-through。
     */
    public static final String AUDIENCE_POLICY_PASS_THROUGH = "pass-through";

    /**
     * 返回受众策略的对外展示值（wire 值）。
     *
     * <p>唯一映射事实源：issuer 未配置时返回 {@link #AUDIENCE_POLICY_PASS_THROUGH}（策略 Bean
     * 未装配，框架缺省行为），否则返回 {@link AudiencePolicy#value()}。展示与契约分发共用本方法，
     * 不得在别处复制映射逻辑。</p>
     *
     * @return pass-through / default-client / required-resource
     */
    @java.lang.Override
    public String audiencePolicyValue() {
        return issuer == null || issuer.trim().isEmpty()
                ? AUDIENCE_POLICY_PASS_THROUGH : audiencePolicy.value();
    }

    /**
     * <p>
     * 受众策略枚举。
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-16
     */
    public enum AudiencePolicy {
        /**
         * 必须携带 resource；缺失或未绑定一律 {@code invalid_target}。
         */
        REQUIRED_RESOURCE("required-resource"),
        /**
         * 允许第一方在未携带 resource 时回退为 {@code aud=client_id}；资源服务器必须显式接受该值。
         */
        DEFAULT_CLIENT("default-client");

        private final String value;

        AudiencePolicy(String value) {
            this.value = value;
        }

        /**
         * @return 配置取值
         */
        public String value() {
            return value;
        }

        /**
         * 解析配置取值。
         *
         * @param value 配置值
         * @return 策略
         * @throws IllegalArgumentException 取值不受支持时抛出
         */
        public static AudiencePolicy from(String value) {
            for (AudiencePolicy policy : values()) {
                if (policy.value.equalsIgnoreCase(String.valueOf(value).trim())) {
                    return policy;
                }
            }
            throw new IllegalArgumentException("unsupported audience policy: " + value);
        }
    }

    /**
     * @return 对外稳定 issuer
     */
    public String getIssuer() {
        return issuer;
    }

    /**
     * @param issuer 对外稳定 issuer
     */
    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    /**
     * @return 是否发布 OAuth 元数据
     */
    public boolean isOauthMetadata() {
        return oauthMetadata;
    }

    /**
     * @param oauthMetadata 是否发布 OAuth 元数据
     */
    public void setOauthMetadata(boolean oauthMetadata) {
        this.oauthMetadata = oauthMetadata;
    }

    /**
     * @return 是否启用 OIDC
     */
    public boolean isOidcEnabled() {
        return oidcEnabled;
    }

    /**
     * @param oidcEnabled 是否启用 OIDC
     */
    public void setOidcEnabled(boolean oidcEnabled) {
        this.oidcEnabled = oidcEnabled;
    }

    /**
     * @return access token 格式
     */
    public String getAccessTokenFormat() {
        return accessTokenFormat;
    }

    /**
     * @param accessTokenFormat access token 格式
     */
    public void setAccessTokenFormat(String accessTokenFormat) {
        this.accessTokenFormat = accessTokenFormat;
    }

    /**
     * @return 受众策略
     */
    public AudiencePolicy getAudiencePolicy() {
        return audiencePolicy;
    }

    /**
     * @param audiencePolicy 受众策略
     */
    public void setAudiencePolicy(AudiencePolicy audiencePolicy) {
        this.audiencePolicy = audiencePolicy;
    }
}
