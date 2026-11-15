package com.github.sparkzxl.oauth.administration.shared.infrastructure.config;

import javax.annotation.PostConstruct;
import com.github.sparkzxl.oauth.administration.shared.interfaces.dubbo.AdministrationExceptionErrorCodeRegistrar;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * Administration 契约异常的错误码注册装配
 * </p>
 * <p>
 * 进程启动时把契约异常族注册进框架的 {@code ExceptionCodeResolver}，使 Dubbo provider 侧
 * {@code ExceptionEnhancedFilter} 能把 {@code ADMN_*} 写入错误码附件，消费方按同一错误码还原契约异常。
 * HTTP 线不受影响：HTTP 侧由既有 ControllerAdvice 与状态码渲染。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
@Configuration
public class AdministrationExceptionErrorCodeConfiguration {

    /**
     * 注册契约异常的错误码解析器。
     */
    @PostConstruct
    public void registerAdministrationExceptionErrorCodes() {
        AdministrationExceptionErrorCodeRegistrar.registerAll();
    }
}
