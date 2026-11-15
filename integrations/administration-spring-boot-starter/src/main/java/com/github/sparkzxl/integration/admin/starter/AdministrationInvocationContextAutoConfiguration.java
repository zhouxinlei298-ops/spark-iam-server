package com.github.sparkzxl.integration.admin.starter;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 调用上下文绑定自动配置。
 *
 * <p>宿主持有 {@code sparkzxl-core}（标准请求上下文）且 {@code transport=http} 时生效：注册
 * {@link BeanPostProcessor}，把 {@code InvocationContext} 的绑定下沉到 SDK，宿主不再手工构造。
 * Dubbo 线由宿主的 {@code RequestContextFilter} 整包传播 {@code RequestLocalContextHolder}，
 * 无需此绑定；缺少条件时本配置整体跳过，不影响 {@code administration-client-dubbo} 的使用。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
@Configuration
@ConditionalOnClass(RequestLocalContextHolder.class)
public class AdministrationInvocationContextAutoConfiguration {

    /**
     * 注册调用上下文绑定后置处理器。
     *
     * <p>声明为 {@code static} 以便在普通单例 Bean 实例化前完成注册，避免契约 Bean 逃过包装。</p>
     *
     * @return 调用上下文绑定后置处理器
     */
    @Bean
    @ConditionalOnProperty(
            prefix = "spark.iam-server.administration",
            name = "transport",
            havingValue = "http")
    public static BeanPostProcessor administrationInvocationContextBinder() {
        return new AdministrationInvocationContextBinder();
    }
}
