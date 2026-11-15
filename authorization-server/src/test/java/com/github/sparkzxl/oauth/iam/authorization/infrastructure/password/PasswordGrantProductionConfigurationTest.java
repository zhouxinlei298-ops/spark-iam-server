package com.github.sparkzxl.oauth.iam.authorization.infrastructure.password;

import com.github.sparkzxl.iam.flow.binding.FlowResolver;
import com.github.sparkzxl.iam.flow.binding.VersionedFlowLoader;
import com.github.sparkzxl.iam.flow.engine.FlowEngine;
import com.github.sparkzxl.iam.flow.engine.FlowSessionStore;
import com.github.sparkzxl.iam.flow.source.FlowDefinitionLoader;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.ClientFlowBindingQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.TenantFlowSelectionQuery;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 密码授权许可Production配置测试。
 *
 * @author zhouxinlei
 * @since 2026-07-31
 */
class PasswordGrantProductionConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(PasswordGrantProductionConfiguration.class)
            .withBean(RegisteredClientRepository.class, () -> mock(RegisteredClientRepository.class))
            .withBean(FlowDefinitionLoader.class, () -> mock(FlowDefinitionLoader.class))
            .withBean(VersionedFlowLoader.class, () -> mock(VersionedFlowLoader.class))
            .withBean(TenantFlowSelectionQuery.class, () -> mock(TenantFlowSelectionQuery.class))
            .withBean(ClientFlowBindingQuery.class, () -> mock(ClientFlowBindingQuery.class))
            .withBean(FlowEngine.class, () -> mock(FlowEngine.class))
            .withBean(FlowSessionStore.class, () -> mock(FlowSessionStore.class));

    @Test
    void assemblesPasswordGrantWithThePrimarySparkIamSwitch() {
        contextRunner.withPropertyValues("spark-iam.enabled=true").run(context -> {
            assertThat(context).hasSingleBean(FlowResolver.class);
        });
    }

    @Test
    void doesNotAssemblePasswordGrantWhenSparkIamIsDisabled() {
        contextRunner.withPropertyValues("spark-iam.enabled=false").run(context -> {
            assertThat(context).doesNotHaveBean(FlowResolver.class);
        });
    }
}
