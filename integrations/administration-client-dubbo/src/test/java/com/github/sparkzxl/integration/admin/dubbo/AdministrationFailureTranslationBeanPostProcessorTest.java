package com.github.sparkzxl.integration.admin.dubbo;

import com.github.sparkzxl.dubbo.support.RpcCaptureException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import com.github.sparkzxl.integration.admin.api.principal.user.UserAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationErrorCode;
import com.github.sparkzxl.integration.admin.api.shared.error.ForbiddenException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Dubbo 契约 Bean 失败翻译后置处理器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
class AdministrationFailureTranslationBeanPostProcessorTest {

    private final AdministrationFailureTranslationBeanPostProcessor processor =
            new AdministrationFailureTranslationBeanPostProcessor();

    @Test
    void translatesContractCallFailure() {
        Object bean = processor.postProcessAfterInitialization(
                userContractStub(new RpcCaptureException("spark-iam-server",
                        AdministrationErrorCode.FORBIDDEN.code(), "forbidden")), "userAdministrationOperations");

        assertThatThrownBy(() -> ((UserAdministrationOperations) bean).getUserById(7L))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("forbidden");
    }

    @Test
    void forwardsSuccessfulCallsUnchanged() {
        Object bean = processor.postProcessAfterInitialization(userContractStub(null), "userAdministrationOperations");

        assertThatCode(() -> ((UserAdministrationOperations) bean).getUserById(7L)).doesNotThrowAnyException();
    }

    @Test
    void leavesNonContractBeansUnwrapped() {
        Object bean = new Object();

        assertThat(processor.postProcessAfterInitialization(bean, "plain")).isSameAs(bean);
    }

    @Test
    void keepsNonContractRuntimeFailureUntouched() {
        Object bean = processor.postProcessAfterInitialization(
                userContractStub(new IllegalStateException("plain")), "userAdministrationOperations");

        assertThatThrownBy(() -> ((UserAdministrationOperations) bean).getUserById(7L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("plain");
    }

    private static UserAdministrationOperations userContractStub(RuntimeException failure) {
        return (UserAdministrationOperations) Proxy.newProxyInstance(
                AdministrationFailureTranslationBeanPostProcessorTest.class.getClassLoader(),
                new Class<?>[]{UserAdministrationOperations.class},
                new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        if (method.getDeclaringClass() == Object.class) {
                            return method.getName().equals("toString") ? "UserContractStub" : null;
                        }
                        if (failure != null) {
                            throw failure;
                        }
                        return null;
                    }
                });
    }

}
