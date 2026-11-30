package com.github.sparkzxl.integration.admin.starter;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.context.TraceIdContext;
import com.github.sparkzxl.core.spring.SpringContextUtils;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicReference;
import com.github.sparkzxl.integration.admin.api.principal.user.UserAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.platform.area.AreaAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.shared.invocation.InvocationContext;
import com.github.sparkzxl.integration.admin.api.shared.invocation.InvocationContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 调用上下文绑定自动配置测试。
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
class AdministrationInvocationContextBindingTest {

    private static final AtomicReference<InvocationContext> CAPTURED = new AtomicReference<>();

    private static final AtomicReference<Boolean> FAIL_NEXT_CALL = new AtomicReference<>(Boolean.FALSE);

    private static final java.util.concurrent.atomic.AtomicReference<String> TRACE_ID =
            new java.util.concurrent.atomic.AtomicReference<>();

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AdministrationInvocationContextAutoConfiguration.class))
            .withUserConfiguration(Fixture.class)
            .withPropertyValues("spark.iam-server.administration.transport=http");

    @AfterEach
    void resetContext() {
        RequestLocalContextHolder.remove();
        InvocationContextHolder.clear();
        CAPTURED.set(null);
        FAIL_NEXT_CALL.set(Boolean.FALSE);
        TRACE_ID.set(null);
        new SpringContextUtils().setApplicationContext(null);
    }

    @Test
    void derivesAllFourFieldsFromStandardRequestContext() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        RequestLocalContextHolder.setUserId(42L);
        RequestLocalContextHolder.setToken("raw-token");

        TRACE_ID.set("trace-1");
        runner.run(context -> {
            new SpringContextUtils().setApplicationContext(context);
            context.getBean(UserAdministrationOperations.class).getUserById(7L);
        });

        InvocationContext derived = CAPTURED.get();
        assertThat(derived).isNotNull();
        assertThat(derived.getTenantId()).isEqualTo("tenant-a");
        assertThat(derived.getActor()).isEqualTo("42");
        assertThat(derived.getBearerToken()).isEqualTo("raw-token");
        assertThat(derived.getTraceId()).isEqualTo("trace-1");
    }

    @Test
    void missingValuesBecomeNull() {
        RequestLocalContextHolder.setTenantId("");
        RequestLocalContextHolder.setToken("");
        TRACE_ID.set(null);

        runner.run(context -> {
            new SpringContextUtils().setApplicationContext(context);
            context.getBean(UserAdministrationOperations.class).getUserById(7L);
        });

        InvocationContext derived = CAPTURED.get();
        assertThat(derived.getTenantId()).isNull();
        assertThat(derived.getActor()).isNull();
        assertThat(derived.getBearerToken()).isNull();
        assertThat(derived.getTraceId()).isNull();
    }


    @Test
    void restoresPreviousContextAfterCall() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        InvocationContext previous = new InvocationContext("outer", "outer-actor", "outer-token", "outer-trace");

        runner.run(context -> {
            InvocationContextHolder.bind(previous);
            context.getBean(UserAdministrationOperations.class).getUserById(7L);
            assertThat(InvocationContextHolder.get()).isSameAs(previous);
        });

        assertThat(InvocationContextHolder.get()).isSameAs(previous);
    }

    @Test
    void clearsContextWhenNoPreviousValueExists() {
        RequestLocalContextHolder.setTenantId("tenant-a");

        runner.run(context -> {
            context.getBean(UserAdministrationOperations.class).getUserById(7L);
            assertThat(InvocationContextHolder.get()).isNull();
        });

        assertThat(InvocationContextHolder.get()).isNull();
    }

    @Test
    void restoresPreviousContextOnExceptionPath() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        InvocationContext previous = new InvocationContext("outer", "outer-actor", "outer-token", "outer-trace");
        FAIL_NEXT_CALL.set(Boolean.TRUE);

        runner.run(context -> {
            InvocationContextHolder.bind(previous);
            UserAdministrationOperations operations = context.getBean(UserAdministrationOperations.class);
            assertThatThrownBy(() -> operations.getUserById(7L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("boom");
            assertThat(InvocationContextHolder.get()).isSameAs(previous);
        });

        assertThat(InvocationContextHolder.get()).isSameAs(previous);
    }

    @Test
    void dubboTransportDoesNotInstallHttpContextBinder() {
        runner.withPropertyValues("spark.iam-server.administration.transport=dubbo").run(context -> {
            assertThat(context).doesNotHaveBean(AdministrationInvocationContextBinder.class);
            context.getBean(UserAdministrationOperations.class).getUserById(7L);
            assertThat(CAPTURED.get()).isNull();
        });
    }

    @Test
    void leavesNonContractBeansUnwrapped() {
        runner.run(context -> assertThat(context.getBean(NotAnAdministrationContract.class).getClass())
                .isEqualTo(NotAnAdministrationContract.class));
    }

    @Test
    void wrapsEveryContractInterfaceImplementedByTheBean() {
        runner.run(context -> {
            Object bean = context.getBean(AreaAdministrationOperations.class);
            assertThat(Proxy.isProxyClass(bean.getClass())).isTrue();
            assertThat(bean).isInstanceOf(AreaAdministrationOperations.class);
            Object dictionary = context.getBean(DictionaryAdministrationOperations.class);
            assertThat(Proxy.isProxyClass(dictionary.getClass())).isTrue();
            assertThat(dictionary).isInstanceOf(DictionaryAdministrationOperations.class);
            assertThat(dictionary).isNotSameAs(bean);
        });
    }

    /**
     * 非契约类型，用于验证后置处理器不改写无关 Bean。
     *
     * @author zhouxinlei
     * @since 2026-10-15
     */
    static class NotAnAdministrationContract {
    }

    /**
     * 测试装配：以 JDK 代理模拟契约实现，记录调用时刻绑定的上下文。
     *
     * @author zhouxinlei
     * @since 2026-10-15
     */
    @Configuration
    static class Fixture {

        /**
         * 注册用户契约 Bean。
         *
         * @return 用户契约测试替身
         */
        @Bean
        UserAdministrationOperations userAdministrationOperations() {
            return contractProxy(UserAdministrationOperations.class);
        }

        /**
         * 注册平台契约 Bean。
         *
         * @return 平台契约测试替身
         */
        @Bean
        AreaAdministrationOperations areaAdministrationOperations() {
            return contractProxy(AreaAdministrationOperations.class);
        }

        @Bean
        DictionaryAdministrationOperations dictionaryAdministrationOperations() {
            return contractProxy(DictionaryAdministrationOperations.class);
        }

        /**
         * 注册非契约 Bean。
         *
         * @return 非契约测试 Bean
         */
        @Bean
        NotAnAdministrationContract notAnAdministrationContract() {
            return new NotAnAdministrationContract();
        }

        @Bean
        TraceIdContext traceIdContext() {
            return new TraceIdContext() {
                @Override
                public String getTraceId() {
                    return TRACE_ID.get();
                }

                @Override
                public String type() {
                    return TRACE_ID.get() == null ? "none" : "test";
                }
            };
        }

        @SuppressWarnings("unchecked")
        private static <T> T contractProxy(Class<T> contract) {
            InvocationHandler handler = new InvocationHandler() {
                @Override
                public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                    if (method.getDeclaringClass() == Object.class) {
                        return method.getName().equals("toString") ? contract.getSimpleName() + "Stub" : null;
                    }
                    CAPTURED.set(InvocationContextHolder.get());
                    if (Boolean.TRUE.equals(FAIL_NEXT_CALL.get())) {
                        FAIL_NEXT_CALL.set(Boolean.FALSE);
                        throw new IllegalStateException("boom");
                    }
                    if (method.getReturnType() == UserResult.class) {
                        return new UserResult();
                    }
                    return null;
                }
            };
            return (T) Proxy.newProxyInstance(Fixture.class.getClassLoader(), new Class<?>[]{contract}, handler);
        }
    }
}
