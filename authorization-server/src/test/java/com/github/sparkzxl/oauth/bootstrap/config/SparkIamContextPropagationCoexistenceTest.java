package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.boot.config.ThreadPoolAutoConfig;
import com.github.sparkzxl.core.context.ContextTaskDecorator;
import com.github.sparkzxl.iam.core.context.propagation.MdcContextContributor;
import com.github.sparkzxl.iam.core.observability.CorrelationContext;
import com.github.sparkzxl.iam.core.observability.IamEventCategory;
import com.github.sparkzxl.iam.core.observability.IamEventResult;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEvent;
import com.github.sparkzxl.iam.core.observability.IamObservationDimension;
import com.github.sparkzxl.iam.oauth2.client.transport.CorrelationIdRequestInterceptor;
import com.github.sparkzxl.iam.oauth2.client.transport.TransportPolicyRestOperations;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.context.IamContextPropagationAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.context.IamContextPropagationProperties;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.context.IamContextTaskDecorator;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.observability.IamObservabilityAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.oauth2.IamOAuth2ClientAutoConfiguration;
import com.github.sparkzxl.iam.spring.observability.IamObservabilityLogListener;
import com.github.sparkzxl.iam.spring.observability.IamObservabilitySpringEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.TaskDecorator;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.web.client.RestOperations;
import org.springframework.web.client.RestTemplate;

import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import java.lang.reflect.Field;
import java.net.URI;
import java.time.Instant;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 验收 7 宿主侧共存实测（017）：sparkzxl-boot-starter 在 classpath 的装配环境中引入
 * 017 全部新类后的共存契约
 * </p>
 *
 * <p>覆盖四条验收断言：默认配置 IAM 零 Bean 且 sparkzxl {@code TaskDecorator} 唯一；
 * 方案 A 组合 decorator（sparkzxl → IAM 串联，{@code @Primary}）经 {@code getIfUnique()}
 * 解析且两条装饰恰好各执行一次、双装饰嵌套 MDC 无踩踏无残留；D7 事件自恢复恰好传递一次；
 * 出站 {@code X-Correlation-ID} 恰好注入一次。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-02
 */
class SparkIamContextPropagationCoexistenceTest {

    private static final AtomicInteger OUTER_APPLY = new AtomicInteger();
    private static final AtomicInteger INNER_APPLY = new AtomicInteger();

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    IamContextPropagationAutoConfiguration.class,
                    org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration.class))
            .withUserConfiguration(ThreadPoolAutoConfig.class);

    @AfterEach
    void cleanup() {
        MDC.clear();
        CorrelationContext.clear();
        OUTER_APPLY.set(0);
        INNER_APPLY.set(0);
    }

    @Test
    void defaultConfigurationRegistersZeroIamBeansAndKeepsSparkzxlDecoratorUnique() {
        runner.run(context -> {
            assertThat(context.getBeansOfType(TaskDecorator.class)).hasSize(1);
            assertThat(context.getBean(TaskDecorator.class)).isInstanceOf(ContextTaskDecorator.class);
            assertThat(context).doesNotHaveBean(IamContextTaskDecorator.class);
            assertThat(context).doesNotHaveBean(IamContextPropagationProperties.class);
        });
    }

    @Test
    void planACombinedDecoratorIsResolvedByGetIfUniqueAndEachDecorationRunsExactlyOnce()
            throws Exception {
        runner.withPropertyValues("spark-iam.context.async-propagation.enabled=true")
                .withUserConfiguration(PlanACombinedDecoratorConfiguration.class)
                .run(context -> {
                    assertThat(context.getBeansOfType(TaskDecorator.class)).hasSize(2);

                    TaskDecorator resolved = context.getBeanProvider(TaskDecorator.class).getIfUnique();
                    assertThat(resolved).as("getIfUnique 在多候选时必须解析 @Primary")
                            .isSameAs(context.getBean("iamSparkzxlCombinedDecorator", TaskDecorator.class));

                    String baseline = sparkzxlOnlyResidueBaseline();

                    MDC.put("correlationId", "corr-plan-a");
                    ExecutorService executor = Executors.newSingleThreadExecutor();
                    try {
                        Runnable decorated = resolved.decorate(() ->
                                assertThat(MDC.get("correlationId")).isEqualTo("corr-plan-a"));
                        executor.submit(decorated).get(5, TimeUnit.SECONDS);

                        java.util.concurrent.atomic.AtomicReference<String> residue =
                                new java.util.concurrent.atomic.AtomicReference<>();
                        executor.submit(() -> residue.set(String.valueOf(MDC.getCopyOfContextMap())))
                                .get(5, TimeUnit.SECONDS);

                        assertThat(OUTER_APPLY.get()).as("sparkzxl 装饰恰好应用一次").isEqualTo(1);
                        assertThat(INNER_APPLY.get()).as("IAM 装饰恰好应用一次").isEqualTo(1);
                        assertThat(residue.get())
                                .as("组合残留必须与 sparkzxl 单独残留一致（IAM 无踩踏、无额外残留）")
                                .isEqualTo(baseline);
                    } finally {
                        executor.shutdownNow();
                    }
                    assertThat(MDC.get("correlationId")).isEqualTo("corr-plan-a");
                });
    }

    @Test
    void observabilityEventCorrelationRecoversExactlyOnceInHostContext() {
        ApplicationContextRunner observabilityRunner = new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(IamObservabilityAutoConfiguration.class));
        observabilityRunner.run(context -> {
            IamObservabilityLogListener listener =
                    context.getBean(IamObservabilityLogListener.class);
            IamObservabilityEvent event = IamObservabilityEvent.builder(
                            IamObservationDimension.IAM_RUNTIME,
                            IamEventCategory.ENDPOINT_ERROR, "host-op", Instant.now())
                    .correlationId("corr-host-1")
                    .result(IamEventResult.SUCCESS)
                    .build();

            listener.onObservabilityEvent(new IamObservabilitySpringEvent(event));

            assertThat(MDC.get(CorrelationContext.MDC_KEY))
                    .as("事件自恢复结束后 MDC 必须清理（恰好传递一次，不残留）").isNull();
            assertThat(CorrelationContext.current()).isNull();
        });
    }

    /**
     * 投产验证（017 §10 方案 A）：生产配置 {@link IamContextPropagationConfiguration}
     * 的组合 decorator Bean 激活、@Primary 被 getIfUnique 解析，行为与测试样板一致。
     */
    @Test
    void productionCombinedDecoratorBeanIsActiveAndPrimary() throws Exception {
        ApplicationContextRunner productionRunner = new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        IamContextPropagationAutoConfiguration.class,
                        org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration.class))
                .withUserConfiguration(ThreadPoolAutoConfig.class,
                        IamContextPropagationConfiguration.class);
        productionRunner.run(context -> {
            assertThat(context.getBeansOfType(TaskDecorator.class)).hasSize(2);

            TaskDecorator resolved = context.getBeanProvider(TaskDecorator.class).getIfUnique();
            assertThat(resolved).as("生产组合 decorator 必须被 getIfUnique 解析")
                    .isSameAs(context.getBean("iamSparkzxlCombinedDecorator", TaskDecorator.class));

            String baseline = sparkzxlOnlyResidueBaseline();
            MDC.put("correlationId", "corr-prod");
            ExecutorService executor = Executors.newSingleThreadExecutor();
            try {
                executor.submit(resolved.decorate(() ->
                        assertThat(MDC.get("correlationId")).isEqualTo("corr-prod")))
                        .get(5, TimeUnit.SECONDS);
                java.util.concurrent.atomic.AtomicReference<String> residue =
                        new java.util.concurrent.atomic.AtomicReference<>();
                executor.submit(() -> residue.set(String.valueOf(MDC.getCopyOfContextMap())))
                        .get(5, TimeUnit.SECONDS);
                assertThat(residue.get()).isEqualTo(baseline);
            } finally {
                executor.shutdownNow();
            }
            assertThat(MDC.get("correlationId")).isEqualTo("corr-prod");
        });
    }

    /** 残留基线：单独 sparkzxl 装饰在 virgin 线程上的收尾行为（空 map 非 null，非 017 引入）。 */
    private String sparkzxlOnlyResidueBaseline() throws Exception {
        MDC.put("correlationId", "corr-baseline");
        ExecutorService baselinePool = Executors.newSingleThreadExecutor();
        baselinePool.submit(new ContextTaskDecorator().decorate(() -> { })).get(5, TimeUnit.SECONDS);
        java.util.concurrent.atomic.AtomicReference<String> baseline =
                new java.util.concurrent.atomic.AtomicReference<>();
        baselinePool.submit(() -> baseline.set(String.valueOf(MDC.getCopyOfContextMap())))
                .get(5, TimeUnit.SECONDS);
        baselinePool.shutdownNow();
        MDC.clear();
        return baseline.get();
    }

    @Test
    void outboundCorrelationInjectedExactlyOnceThroughHostAssembly() throws Exception {
        ApplicationContextRunner oauthRunner = new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(IamOAuth2ClientAutoConfiguration.class))
                .withPropertyValues(
                        "spark-iam.oauth2.enabled=true",
                        "spark-iam.oauth2.clients.demo.client-id=client-id",
                        "spark-iam.oauth2.clients.demo.client-secret=client-secret",
                        "spark-iam.oauth2.clients.demo.authorization-endpoint=https://idp.example.com/oauth/authorize",
                        "spark-iam.oauth2.clients.demo.token-endpoint=https://idp.example.com/oauth/token",
                        "spark-iam.oauth2.clients.demo.redirect-uri=https://app.example.com/oauth/callback");
        oauthRunner.run(context -> {
            RestOperations tokenOps =
                    context.getBean("oauth2TokenRestOperations", RestOperations.class);
            assertThat(tokenOps).isInstanceOf(TransportPolicyRestOperations.class);
            RestTemplate inner = innerTemplate(tokenOps);
            MockRestServiceServer server = MockRestServiceServer.bindTo(inner).build();

            server.expect(MockRestRequestMatchers.requestTo(
                            URI.create("https://idp.example.com/oauth/token")))
                    .andExpect(request -> {
                        assertThat(request.getHeaders()
                                .get(CorrelationIdRequestInterceptor.CORRELATION_HEADER))
                                .as("出站关联头恰好注入一次（单值）")
                                .containsExactly("corr-host-out");
                        assertThat(request.getHeaders().containsKey("tenantId")).isFalse();
                        assertThat(request.getHeaders().containsKey("Authorization")).isFalse();
                    })
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            CorrelationContext.set("corr-host-out");
            tokenOps.execute(URI.create("https://idp.example.com/oauth/token"),
                    HttpMethod.POST, null, null);
            server.verify();
        });
    }

    /**
     * 方案 A（017 §10）：宿主注册 sparkzxl → IAM 串联的组合 decorator Bean 并标注
     * {@code @Primary}；sparkzxl 与 IAM 的装饰都保留。计数器在 decorate（提交线程）时递增。
     */
    @Configuration
    static class PlanACombinedDecoratorConfiguration {

        @Bean
        @Primary
        TaskDecorator iamSparkzxlCombinedDecorator() {
            ContextTaskDecorator sparkzxlDecorator = new ContextTaskDecorator();
            IamContextTaskDecorator iamDecorator = new IamContextTaskDecorator(
                    Arrays.asList(new MdcContextContributor()));
            return runnable -> {
                OUTER_APPLY.incrementAndGet();
                Runnable iamDecorated = iamDecorator.decorate(runnable);
                INNER_APPLY.incrementAndGet();
                return sparkzxlDecorator.decorate(iamDecorated);
            };
        }
    }

    /** 反射读取 TransportPolicyRestOperations 的 delegate（宿主测试专用桥）。 */
    private static RestTemplate innerTemplate(RestOperations operations) {
        try {
            Field field = TransportPolicyRestOperations.class.getDeclaredField("delegate");
            field.setAccessible(true);
            return (RestTemplate) field.get(operations);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("cannot access transport delegate", failure);
        }
    }
}
