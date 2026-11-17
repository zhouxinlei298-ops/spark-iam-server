package com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 社交Auto注册配置属性。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark.iam.social-login.auto-registration")
public class SocialAutoRegistrationProperties {

    /**
     * 总开关，默认关闭，必须按环境显式配置。
     */
    private boolean enabled;
    /**
     * 自动注册用户的默认用户类型（例如 third_party）。
     */
    private String defaultUserType = "system";
    /**
     * 默认 RBAC 模型编码（RBAC0 需要指定组织）。
     */
    private String defaultRbacModel = "RBAC0";
    /**
     * 用户预置的默认组织ID；当 rbacModel 为 RBAC0 时必填。
     */
    private Long defaultOrganizationId;
    /**
     * 生成用户名使用的前缀。
     */
    private String usernamePrefix = "social";
}
