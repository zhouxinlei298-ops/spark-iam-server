package org.apollo.oauth.iam.telemetry.infrastructure.config;

import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.IamFeatureEnabled;
import org.apollo.oauth.iam.telemetry.application.service.BffTenantSwitchSecurityAuditIngressService;
import org.apollo.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 安全审计 Outbox 装配。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Configuration
@IamFeatureEnabled("security-audit")
@EnableConfigurationProperties(SecurityAuditProperties.class)
public class SecurityAuditConfiguration {

    /**
     * 装配用于主体、租户等稳定标识的不可逆审计引用器。
     *
     * @param hasher purpose-bound 审计引用服务
     * @return 审计引用器
     */
    @Bean
    public SecurityAuditReferenceHasher securityAuditReferenceHasher(org.apollo.security.keyring.api.AuditReferenceHasher hasher) {
        return new SecurityAuditReferenceHasher(hasher);
    }

    /**
     * 装配 BFF 租户切换安全审计 ingress 服务。
     *
     * @param auditEventPublisher 当前事务 Outbox 发布器
     * @param properties          安全审计配置
     * @return BFF 租户切换审计 ingress 服务
     */
    @Bean
    @ConditionalOnProperty(prefix = "spark-iam.security-audit",
            name = "bff-tenant-switch-ingress-enabled", havingValue = "true")
    public BffTenantSwitchSecurityAuditIngressService bffTenantSwitchSecurityAuditIngressService(
            IamAuditEventPublisher auditEventPublisher, SecurityAuditProperties properties) {
        return new BffTenantSwitchSecurityAuditIngressService(auditEventPublisher, properties);
    }

}
