package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentSubjectProvider;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 从请求上下文读取当前主体标识
 * </p>
 * <p>
 * 与迁移前 {@code RequestLocalContextHolder.getUserId(String.class)} 完全等价：只读取原始值，不校验、不抛异常。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
@Component
public class RequestContextCurrentSubjectProvider implements CurrentSubjectProvider {

    /**
     * {@inheritDoc}
     */
    @Override
    public String currentSubjectId() {
        return RequestLocalContextHolder.getUserId(String.class);
    }
}
