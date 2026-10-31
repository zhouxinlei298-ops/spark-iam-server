package org.apollo.oauth.iam.authorization.infrastructure.properties;

import org.apollo.oauth.iam.authorization.application.sensitive.SensitiveOperationEnforcePolicy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 基于部署配置的步进执行灰度开关适配器。
 *
 * <p>实时委托 {@link SensitiveOperationProperties}，Nacos 热更新后即时生效。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class PropertiesSensitiveOperationEnforcePolicy implements SensitiveOperationEnforcePolicy {

    private final SensitiveOperationProperties properties;

    /**
     * 创建灰度开关适配器。
     *
     * @param properties 步进配置
     */
    public PropertiesSensitiveOperationEnforcePolicy(SensitiveOperationProperties properties) {
        this.properties = properties;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean enforce() {
        return properties.isEnforce();
    }
}
