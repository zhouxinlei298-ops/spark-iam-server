package org.apollo.oauth.administration.protection;

import org.apollo.oauth.administration.protection.infrastructure.config.DynamicProtectedAttributeCatalogConfiguration;
import org.apollo.protection.api.spi.KeyResolver;
import org.apollo.protection.embedded.audit.LoggingOperationAuditWriter;
import org.apollo.protection.embedded.client.EmbeddedDataProtectionClient;
import org.apollo.protection.embedded.config.EmbeddedProtectionAutoConfiguration;
import org.apollo.protection.embedded.security.EmbeddedStartupValidator;
import org.apollo.protection.protection.domain.port.OperationAuditPort;
import org.apollo.protection.provider.config.StandardProviderAutoConfiguration;
import org.apollo.protection.sdk.DataProtectionClient;
import org.apollo.protection.sdk.config.DataProtectionAutoConfiguration;
import org.apollo.protection.sdk.operation.ProtectionOperationGateway;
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
                    "protection.sdk.application.id=apollo-user-center",
                    "protection.providers.active[0]=gm-sm4-envelope",
                    "protection.providers.active[1]=hmac-sm3",
                    "protection.nacos-key-provider.enabled=false",
                    "protection.embedded.policy.location=classpath:protection/protection-policy.json")
            .withBean(TestKeyResolver.class)
            .withConfiguration(AutoConfigurations.of(StandardProviderAutoConfiguration.class,
                    DynamicProtectedAttributeCatalogConfiguration.class,
                    DataProtectionAutoConfiguration.class,
                    EmbeddedProtectionAutoConfiguration.class));

    @Test
    void registersEmbeddedPipelineAfterAllThirteenDescriptorsPassStartupGates() {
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
            return "apollo-user-center:pii".equals(keyReference) && keyVersion == 1;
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
