package org.apollo.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 从请求上下文读取当前租户
 * </p>
 * <p>
 * 与迁移前 {@code RequestLocalContextHolder.getTenantId()} 完全等价：原值透传，不做 trim，也不把空值转成 null，
 * 避免改变既有查询与缓存键口径。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
@Component
public class RequestContextCurrentTenantProvider implements CurrentTenantProvider {

    /**
     * {@inheritDoc}
     */
    @Override
    public String currentTenantId() {
        return RequestLocalContextHolder.getTenantId();
    }
}
