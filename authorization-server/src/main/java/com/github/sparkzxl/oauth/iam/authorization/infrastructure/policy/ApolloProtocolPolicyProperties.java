package com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy;

import java.util.LinkedHashSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * <p>
 * SparkIAM ST1 协议策略灰度配置。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "spark-iam.protocol-policy")
public class ApolloProtocolPolicyProperties {

    /**
     * 设置启用。
     */
    private boolean enabled;

    /**
     * 设置Shadow启用。
     */
    private boolean shadowEnabled;

    /**
     * 获取允许客户端。
     */
    private Set<String> allowedClients = new LinkedHashSet<>();

    /**
     * 获取允许Extension授权许可。
     */
    private Set<String> allowedExtensionGrants = new LinkedHashSet<>();

    /**
     * 客户端最低 ACR 的灰度清单。
     *
     * <p>仅清单内客户端会强制执行 {@code minimum_acr_value}；空集合表示暂不强制，
     * {@code *} 表示全部客户端。用于避免一次性收紧影响存量客户端。</p>
     */
    private Set<String> minimumAcrAllowedClients = new LinkedHashSet<>();

    /**
     * 设置允许客户端。
     *
     * @param allowedClients 允许客户端参数
     */
    public void setAllowedClients(Set<String> allowedClients) {
        this.allowedClients = allowedClients == null
                ? new LinkedHashSet<String>()
                : new LinkedHashSet<>(allowedClients);
    }

    /**
     * 设置允许Extension授权许可。
     *
     * @param allowedExtensionGrants 允许Extension授权许可参数
     */
    public void setAllowedExtensionGrants(Set<String> allowedExtensionGrants) {
        this.allowedExtensionGrants = allowedExtensionGrants == null
                ? new LinkedHashSet<String>()
                : new LinkedHashSet<>(allowedExtensionGrants);
    }

    /**
     * 设置MinimumACR允许客户端。
     *
     * @param minimumAcrAllowedClients minimumACR允许客户端参数
     */
    public void setMinimumAcrAllowedClients(Set<String> minimumAcrAllowedClients) {
        this.minimumAcrAllowedClients = minimumAcrAllowedClients == null
                ? new LinkedHashSet<String>()
                : new LinkedHashSet<>(minimumAcrAllowedClients);
    }
}
