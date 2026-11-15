package com.github.sparkzxl.integration.admin.dubbo;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.util.ClassUtils;

/**
 * Dubbo 契约 Bean 的失败翻译后置处理器。
 *
 * <p>包装规则与 starter 的调用上下文绑定器一致：Bean 实现的接口位于
 * {@code com.github.sparkzxl.integration.admin.api.*} 且以 {@code AdministrationOperations} 结尾。
 * 只翻译运行时失败：契约异常原样透出，非契约错误码原样透出。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
public class AdministrationFailureTranslationBeanPostProcessor implements BeanPostProcessor {

    /**
     * 契约接口所在包前缀。
     */
    private static final String CONTRACT_PACKAGE_PREFIX = "com.github.sparkzxl.integration.admin.api.";

    /**
     * 契约接口名称后缀。
     */
    private static final String CONTRACT_INTERFACE_SUFFIX = "AdministrationOperations";

    /**
     * {@inheritDoc}
     */
    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        Class<?>[] contractInterfaces = contractInterfaces(bean.getClass());
        if (contractInterfaces.length == 0) {
            return bean;
        }
        return Proxy.newProxyInstance(bean.getClass().getClassLoader(), contractInterfaces,
                new FailureTranslatingInvocationHandler(bean));
    }

    private static Class<?>[] contractInterfaces(Class<?> beanType) {
        Set<Class<?>> matched = new LinkedHashSet<>();
        for (Class<?> candidate : ClassUtils.getAllInterfacesForClassAsSet(beanType)) {
            if (candidate.getName().startsWith(CONTRACT_PACKAGE_PREFIX)
                    && candidate.getSimpleName().endsWith(CONTRACT_INTERFACE_SUFFIX)) {
                matched.add(candidate);
            }
        }
        return matched.toArray(new Class<?>[0]);
    }

    /**
     * 翻译契约调用失败的动态代理处理器。
     *
     * @author zhouxinlei
     * @since 2026-10-15
     */
    private static final class FailureTranslatingInvocationHandler implements InvocationHandler {

        private final Object target;

        private FailureTranslatingInvocationHandler(Object target) {
            this.target = target;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (method.getDeclaringClass() == Object.class) {
                return method.invoke(target, args);
            }
            try {
                return method.invoke(target, args);
            } catch (InvocationTargetException exception) {
                Throwable failure = exception.getTargetException();
                if (failure instanceof RuntimeException) {
                    throw AdministrationFailureTranslator.translate((RuntimeException) failure);
                }
                throw failure;
            }
        }
    }
}
