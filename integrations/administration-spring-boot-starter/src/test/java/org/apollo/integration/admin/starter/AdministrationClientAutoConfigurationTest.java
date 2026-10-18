package org.apollo.integration.admin.starter;

import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.integration.admin.api.principal.user.UserAdministrationOperations;
import org.apollo.integration.admin.api.platform.area.AreaAdministrationOperations;
import org.apollo.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestOperations;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 管理客户端Auto配置测试。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
class AdministrationClientAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AdministrationClientAutoConfiguration.class));

    @Test
    void httpTransportRegistersHttpProxiesAndExecutor() {
        runner.withPropertyValues(
                        "spark.iam-server.administration.transport=http",
                        "spark.iam-server.administration.http-base-url=http://apollo.test")
                .run(context -> {
                    assertThat(context).hasSingleBean(HttpInvocationExecutor.class);
                    assertThat(context).hasSingleBean(RestOperations.class);
                    assertThat(context).hasSingleBean(AreaAdministrationOperations.class);
                    assertThat(context).hasSingleBean(DictionaryAdministrationOperations.class);
                    assertThat(context.getBean(DictionaryAdministrationOperations.class).getClass().getSimpleName())
                            .startsWith("Http");
                    assertThat(context).hasSingleBean(UserAdministrationOperations.class);
                    assertThat(context).hasSingleBean(org.apollo.integration.admin.api.principal.onboarding.EnterpriseOnboardingAdministrationOperations.class);
                    assertThat(context.getBean(AreaAdministrationOperations.class).getClass().getSimpleName())
                            .startsWith("Http");
                    assertThat(context.getBean(AdministrationClientAutoConfiguration.TransportSelection.class)
                            .getTransport())
                            .isEqualTo(AdministrationTransportProperties.Transport.HTTP);
                });
    }

    @Test
    void dubboTransportFailsFastWhenDubboRuntimeAbsent() {
        // 本 starter 模块不引入 Dubbo 运行时，因此选择 dubbo 时会快速失败并给出明确提示，而不是绑定一个 @DubboReference 字段永远无法注入的客户端。真实使用方会引入 Dubbo 运行时，Bean 扫描会接收 Dubbo*
        // 代理；这里的快速失败用于证明防护有效。
        runner.withPropertyValues("spark.iam-server.administration.transport=dubbo")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(IllegalStateException.class);
                    assertThat(context.getStartupFailure().getMessage()).contains("dubbo");
                });
    }

    @Test
    void missingTransportFailsFast() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Test
    void missingTransportFailureMentionsProperty() {
        runner.run(context ->
                assertThat(context.getStartupFailure().getMessage()).contains("transport"));
    }

    @Test
    void illegalTransportValueFailsFast() {
        runner.withPropertyValues("spark.iam-server.administration.transport=grpc")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void httpTransportWithoutBaseUrlFailsFast() {
        runner.withPropertyValues("spark.iam-server.administration.transport=http")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void userDefinedRestOperationsBeanIsRespected() {
        runner.withPropertyValues(
                        "spark.iam-server.administration.transport=http",
                        "spark.iam-server.administration.http-base-url=http://apollo.test")
                .withUserConfiguration(CustomRestOperationsConfiguration.class)
                .run(context -> {
                    assertThat(context).hasSingleBean(RestOperations.class);
                    assertThat(context.getBean(RestOperations.class))
                            .isSameAs(context.getBean(CustomRestOperationsConfiguration.class).custom());
                });
    }

    /**
     * CustomRestOperations配置。
     *
     * @author zhouxinlei
     * @since 2026-07-21
     */
    @Configuration
    static class CustomRestOperationsConfiguration {

        private final RestTemplate custom = new RestTemplate();

        @Bean
        RestOperations customRestOperations() {
            return custom;
        }

        RestTemplate custom() {
            return custom;
        }
    }
}
