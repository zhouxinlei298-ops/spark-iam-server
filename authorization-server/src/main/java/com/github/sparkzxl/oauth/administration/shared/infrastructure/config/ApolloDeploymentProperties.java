package com.github.sparkzxl.oauth.administration.shared.infrastructure.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * <p>部署级地址契约配置。</p>
 *
 * <p>本类只绑定三个部署事实，不做运行期派生或兜底；契约形状由
 * {@code com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract} 构造期校验。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "spark.iam.deployment")
public class ApolloDeploymentProperties {

    /**
     * 浏览器可达的前端页面 origin。
     */
    private URI browserOrigin;

    /**
     * 服务端进程内拨号基址。
     */
    private URI internalBaseUri;

    /**
     * 授权服务器 canonical issuer。
     */
    private URI issuer;

    /**
     * 浏览器访问后端 API 时的部署侧路径前缀（如 {@code /api}），默认空表示直连后端形态。
     *
     * <p>该前缀属于前端与反代的部署契约，不是后端路由：后端对外 URL 只做拼接，
     * 反代负责剥离前缀（{@code /api/bff/...} → 后端 {@code /bff/...}）。非空值必须形如
     * {@code /api}，由 OSS 传输策略在启动期校验，非法即失败。</p>
     */
    private String browserApiPrefix = "";

    /**
     * 部署级 SSO 安全配置。该配置只约束本部署内的租户会话策略，不属于 SparkIAM 通用配置。
     */
    private final Sso sso = new Sso();

    /**
     * 部署级 SSO 会话安全配置。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    @Getter
    @Setter
    public static class Sso {
        /**
         * 本部署的 SSO 会话安全硬上限。租户级会话策略只能在这些上限内取值，
         * 不读取 SparkIAM 的同名配置，也不允许通过租户配置绕过。
         */
        private final HardLimits hardLimits = new HardLimits();
    }

    /**
     * SSO 会话策略的部署级硬上限。
     *
     * <p>这些值用于保存和运行时解析的双重约束；缺失、非法或相互矛盾时应拒绝启动或拒绝策略。</p>
      * @author zhouxinlei
      * @since 2026-10-23
     */
    @Getter
    @Setter
    public static class HardLimits {
        /**
         * 租户可配置的 SSO 空闲超时下限，防止会话策略被设置为过短值。
         */
        private Duration minIdleTimeout = Duration.ofMinutes(1);

        /**
         * 租户可配置的 SSO 空闲超时上限，超过时保存和运行时解析均拒绝或截断。
         */
        private Duration maxIdleTimeoutCeiling = Duration.ofHours(24);

        /**
         * SSO 会话绝对生命周期上限，防止租户策略无限延长会话有效期。
         */
        private Duration maxLifetimeCeiling = Duration.ofHours(24);
    }
}
