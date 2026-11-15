package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 基于宿主线程上下文的请求上下文写入实现
 * </p>
 * <p>
 * 迁移前分散在应用服务里的 {@code setTenantId}/{@code getLocalMap}/{@code setLocalMap}/{@code setUserId} 组合
 * 逻辑集中到本类：{@link #runAsTenant(String, Supplier)} 保持"复制上下文 → 设置租户 → 执行 → 恢复原上下文"的
 * 既有语义，{@link #bindTenant(String)} 与 {@link #markAsSystemActor()} 保持"不恢复"的既有语义。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
@Component
public class RequestLocalContextScope implements RequestContextScope {

    private static final int SYSTEM_ACTOR_ID = 0;
    private static final String SYSTEM_ACTOR_NAME = "system";

    /**
     * {@inheritDoc}
     */
    @Override
    public void bindTenant(String tenantId) {
        RequestLocalContextHolder.setTenantId(tenantId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> T runAsTenant(String tenantId, Supplier<T> action) {
        Map<String, Object> previousContext = RequestLocalContextHolder.getLocalMap() == null
                ? Collections.emptyMap() : new LinkedHashMap<>(RequestLocalContextHolder.getLocalMap());
        try {
            RequestLocalContextHolder.setLocalMap(new LinkedHashMap<>(previousContext));
            RequestLocalContextHolder.setTenantId(tenantId);
            return action.get();
        } finally {
            RequestLocalContextHolder.setLocalMap(previousContext);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void markAsSystemActor() {
        RequestLocalContextHolder.setUserId(SYSTEM_ACTOR_ID);
        RequestLocalContextHolder.setName(SYSTEM_ACTOR_NAME);
    }
}
