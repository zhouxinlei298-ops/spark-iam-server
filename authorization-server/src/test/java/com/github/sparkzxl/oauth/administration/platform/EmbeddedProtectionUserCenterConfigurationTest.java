package com.github.sparkzxl.oauth.administration.platform;

import com.github.sparkzxl.protection.api.spi.KeyResolver;
import com.github.sparkzxl.protection.embedded.audit.LoggingOperationAuditWriter;
import com.github.sparkzxl.protection.embedded.client.EmbeddedDataProtectionClient;
import com.github.sparkzxl.protection.embedded.config.EmbeddedProtectionAutoConfiguration;
import com.github.sparkzxl.protection.embedded.security.EmbeddedStartupValidator;
import com.github.sparkzxl.protection.protection.domain.port.OperationAuditPort;
import com.github.sparkzxl.protection.provider.config.StandardProviderAutoConfiguration;
import com.github.sparkzxl.protection.sdk.DataProtectionClient;
import com.github.sparkzxl.protection.sdk.config.DataProtectionAutoConfiguration;
import com.github.sparkzxl.protection.sdk.operation.ProtectionOperationGateway;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * EmbeddedProtection用户Center配置测试。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
class EmbeddedProtectionUserCenterConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withPropertyValues(
                    "protection.sdk.enabled=true",
                    "protection.sdk.mode=embedded",
                    "protection.sdk.application.id=spark-iam-server",
                    "protection.providers.active[0]=gm-sm4-envelope",
                    "protection.providers.active[1]=hmac-sm3",
                    "protection.nacos-key-provider.enabled=false",
                    "protection.embedded.policy.location=classpath:protection/protection-policy.json")
            .withBean(TestKeyResolver.class)
            .withConfiguration(AutoConfigurations.of(StandardProviderAutoConfiguration.class,
                    DataProtectionAutoConfiguration.class,
                    EmbeddedProtectionAutoConfiguration.class));

    @Test
    void registersEmbeddedPipelineAfterAllRegisteredDescriptorsPassStartupGates() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(EmbeddedStartupValidator.class);
            assertThat(context).hasSingleBean(ProtectionOperationGateway.class);
            assertThat(context).hasSingleBean(DataProtectionClient.class);
            assertThat(context.getBean(DataProtectionClient.class)).isInstanceOf(EmbeddedDataProtectionClient.class);
            assertThat(context).hasSingleBean(OperationAuditPort.class);
            assertThat(context.getBean(OperationAuditPort.class)).isInstanceOf(LoggingOperationAuditWriter.class);
        });
    }

    /**
     * Test键解析器。
     *
     * @author zhouxinlei
     * @since 2026-09-27
     */
    static class TestKeyResolver implements KeyResolver {

        /**
         * {@inheritDoc}
         */
        @Override
        public String keySourceType() {
            return "NACOS";
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean isAvailable(String keyReference, int keyVersion) {
            return "spark-iam-server:pii".equals(keyReference) && keyVersion == 1;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public byte[] resolveDek(String keyReference, int keyVersion) {
            throw new IllegalStateException("test resolver only verifies startup availability");
        }
    }
}
