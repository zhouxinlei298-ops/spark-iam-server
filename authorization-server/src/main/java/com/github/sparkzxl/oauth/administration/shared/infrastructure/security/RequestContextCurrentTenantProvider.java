package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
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

    /**
     * {@inheritDoc}
     *
     * <p>优先取管理面上下文绑定的身份租户（actorTenantId），无上下文时回落到工作租户。</p>
     */
    @Override
    public String currentActorTenantId() {
        Object actorTenantId = OauthContextHolder.current().map(context -> context.attribute("actorTenantId"))
                .orElse(null);
        return actorTenantId == null ? currentTenantId() : String.valueOf(actorTenantId);
    }
}
