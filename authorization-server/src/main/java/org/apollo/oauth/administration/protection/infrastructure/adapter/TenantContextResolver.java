package org.apollo.oauth.administration.protection.infrastructure.adapter;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import org.apollo.protection.sdk.context.TenantResolver;
import org.apollo.protection.sdk.operation.ProtectionSearchTokenPreparer;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 用户中心租户上下文解析器
 * </p>
 *
 * <p>实现 SDK 的 {@link TenantResolver} SPI，从 {@code RequestLocalContextHolder} 获取当前请求的租户标识。
 * SDK 的 {@code ProtectionSearchTokenPreparer}、{@code DefaultProtectedReadProjectionHandler} 等组件
 * 通过此接口获取租户，不直接依赖业务侧的 ThreadLocal 实现。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 00:00:00
 */
@Component
public class TenantContextResolver implements TenantResolver {

    /**
     * 获取当前请求的租户标识。
     *
     * @return 当前租户标识，缺失时返回 null
     */
    @Override
    public String getTenantId() {
        return RequestLocalContextHolder.getTenantId();
    }
}
