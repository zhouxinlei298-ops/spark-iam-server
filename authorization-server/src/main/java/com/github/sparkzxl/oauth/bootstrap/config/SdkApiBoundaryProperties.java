package com.github.sparkzxl.oauth.bootstrap.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * HTTP 管理 SDK 面（{@code /internal/api/v1/**}）的 Bearer 边界配置。
 *
 * <p>目标态要求 SDK 调用方令牌绑定 sdk resource（RFC 8707 resource indicator，
 * 由授权属性 {@code authorized_resource} 证明）并携带所需 scope；
 * {@link #enforceResource} 默认开启，此时 {@link #resource} 必填，缺失启动失败。
 * 迁移期可临时置 {@code spark-iam.sdk.enforce-resource=false} 进入观察模式：
 * resource/scope 不匹配只记录审计与告警，不拒绝请求，上线完成后再关闭。</p>
 *
 * <p>本边界不检查 {@code userType}（SDK 转发调用方用户令牌，消费方可能代表普通用户），
 * 租户一律取身份租户，不采信 {@code tenantId} 请求头。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Data
@ConfigurationProperties(prefix = "spark-iam.sdk")
public class SdkApiBoundaryProperties {

    /**
     * 是否装配 SDK Bearer 边界；仅用于显式下线该面的部署形态（配合网络层不暴露该前缀）。
     */
    private boolean enabled = true;

    /**
     * SDK 面 resource 标识（例如 {@code https://<issuer>/internal/api/v1}）。
     * enforceResource=true 时必填，缺失启动失败；观察模式下可空。
     */
    private String resource = "";

    /**
     * 是否强制校验 resource 与 scope；默认 true（目标态）。false 为迁移观察模式。
     */
    private boolean enforceResource = true;

    /**
     * 读操作所需 scope。
     */
    private String readScope = "iam.admin.read";

    /**
     * 写操作所需 scope。
     */
    private String writeScope = "iam.admin.write";
}
