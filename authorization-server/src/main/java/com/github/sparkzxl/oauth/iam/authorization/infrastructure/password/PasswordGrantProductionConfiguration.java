package com.github.sparkzxl.oauth.iam.authorization.infrastructure.password;

import com.github.sparkzxl.iam.flow.binding.FlowResolver;
import com.github.sparkzxl.iam.flow.binding.VersionedFlowLoader;
import com.github.sparkzxl.iam.flow.source.FlowDefaultsProviderFactory;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.ClientFlowBindingQuery;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowMetricsRecorder;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowResolutionAuditRecorder;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.TenantFlowSelectionQuery;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.V2FlowSelectionResolver;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * <p>
 * 直接授权 Flow 的生产装配。
 * </p>
 *
 * <p>Flow 解析器与 MFA 节点均按直接授权 Flow 装配。账号密码由 SparkIAM
 * {@code CredentialVerificationAuthenticator} 在授权入口校验；其他能够先建立可信身份的 Grant 可以复用同一 Flow，
 * 不依赖 {@code extension_password} 的任务分支。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-24 17:00:00
 */
@Configuration
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class PasswordGrantProductionConfiguration {

    /**
     * direct授权许可流程解析器。
     *
     * @param catalog               catalog参数
     * @param bindingQuery         绑定Mapper参数
     * @param selectionQuery   选择Repository参数
     * @param defaultsFactory       默认工厂参数
     * @param auditRecorderProvider 审计Recorder提供方参数
     * @param metricsProvider       metrics提供方参数
     * @return 处理结果
     */
    @Bean
    @Primary
    public FlowResolver directGrantFlowResolver(VersionedFlowLoader catalog,
                                                ClientFlowBindingQuery bindingQuery,
                                                TenantFlowSelectionQuery selectionQuery,
                                                ObjectProvider<FlowDefaultsProviderFactory> defaultsFactory,
                                                ObjectProvider<FlowResolutionAuditRecorder> auditRecorderProvider,
                                                ObjectProvider<FlowMetricsRecorder> metricsProvider) {
        return new V2FlowSelectionResolver(catalog, selectionQuery, bindingQuery,
                defaultsFactory::getIfAvailable,
                auditRecorderProvider.getIfAvailable(),
                metricsProvider.getIfAvailable());
    }

}
