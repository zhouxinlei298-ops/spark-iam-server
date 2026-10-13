package org.apollo.oauth.iam.authentication.infrastructure.security;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.iam.authentication.application.port.CurrentTenantProvider;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 从请求上下文读取当前管理租户。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Component
public class RequestContextTenantProvider implements CurrentTenantProvider {

    /**
     * {@inheritDoc}
     */
    @Override
    public String currentTenantId() {
        return StringUtils.trimToNull(RequestLocalContextHolder.getTenantId());
    }
}
