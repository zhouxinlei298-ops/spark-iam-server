package com.github.sparkzxl.integration.admin.starter;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.LinkedHashSet;
import java.util.Set;
import com.github.sparkzxl.integration.admin.api.shared.invocation.InvocationContext;
import com.github.sparkzxl.integration.admin.api.shared.invocation.InvocationContextHolder;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.util.ClassUtils;
import org.springframework.util.StringUtils;

/**
 * 管理调用上下文绑定器：把宿主线程上下文派生的 {@link InvocationContext} 绑定到契约 Bean 的每次调用。
 *
 * <p>SDK 契约 Bean（实现 {@code com.github.sparkzxl.integration.admin.api.*AdministrationOperations}）被本后置处理器
 * 用 JDK 动态代理包装：调用前保存旧值 → 从宿主标准请求上下文派生并绑定 → 调用 → finally 恢复旧值/清空，
 * 异常路径同样恢复。宿主不再手工 {@code new InvocationContext(...)}。</p>
 *
 * <p>字段映射与 {@code InvocationContextHolder} 的唯一消费者（HTTP 执行器）保持一致：
 * {@code tenantId ← RequestLocalContextHolder.getTenantId()}、{@code actor ← JWT_KEY_USER_ID}、
 * {@code bearerToken ← JWT_TOKEN_HEADER}（裸 token，执行器自动补 {@code Bearer } 前缀）、
 * {@code traceId ← traceId()}（占位值 {@code N/A} 视为空）。空值一律归一为 {@code null}，
 * 由执行器按"缺失即不发送该头"处理。</p>
 *
 * <p>Dubbo 线的上下文传递由宿主引入的运行时（{@code RequestContextFilter} 整包传播
 * {@code RequestLocalContextHolder}）负责，本绑定器不改变该行为；绑定只为 HTTP 执行器提供四个标准头。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
public class AdministrationInvocationContextBinder implements BeanPostProcessor {

    /**
     * 契约接口所在包前缀。
     */
    private static final String CONTRACT_PACKAGE_PREFIX = "com.github.sparkzxl.integration.admin.api.";

    /**
     * 契约接口名称后缀。
     */
    private static final String CONTRACT_INTERFACE_SUFFIX = "AdministrationOperations";

    /**
     * traceId 缺省占位值，等同未提供。
     */
    private static final String TRACE_ID_PLACEHOLDER = "N/A";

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
                new BindingInvocationHandler(bean));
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
     * 从宿主标准请求上下文派生调用上下文。
     *
     * @return 当前上下文派生的调用上下文；缺失字段为 {@code null}
     */
    static InvocationContext deriveInvocationContext() {
        return new InvocationContext(
                emptyToNull(RequestLocalContextHolder.getTenantId()),
                emptyToNull(RequestLocalContextHolder.get(BaseContextConstants.JWT_KEY_USER_ID)),
                emptyToNull(RequestLocalContextHolder.get(BaseContextConstants.JWT_TOKEN_HEADER)),
                traceIdToNull(RequestLocalContextHolder.traceId()));
    }

    private static String emptyToNull(String value) {
        return StringUtils.hasText(value) ? value : null;
    }

    private static String traceIdToNull(String value) {
        if (!StringUtils.hasText(value) || TRACE_ID_PLACEHOLDER.equals(value)) {
            return null;
        }
        return value;
    }

    /**
     * 绑定并恢复调用上下文的动态代理处理器。
     *
     * @author zhouxinlei
     * @since 2026-10-15
     */
    private static final class BindingInvocationHandler implements InvocationHandler {

        private final Object target;

        private BindingInvocationHandler(Object target) {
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
            InvocationContext previous = InvocationContextHolder.get();
            InvocationContextHolder.bind(deriveInvocationContext());
            try {
                return method.invoke(target, args);
            } catch (InvocationTargetException exception) {
                throw exception.getTargetException();
            } finally {
                if (previous == null) {
                    InvocationContextHolder.clear();
                } else {
                    InvocationContextHolder.bind(previous);
                }
            }
        }
    }
}
