package com.github.sparkzxl.oauth.administration.platform.infrastructure.security;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.dubbo.rpc.RpcContext;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 从 Dubbo 调用上下文派生揭示调用方
 * </p>
 * <p>
 * provider 侧读取消费方声明的应用名（Dubbo 隐式参数 {@code application}），不做任何信任判断；
 * 准入由 {@link RevealCallerRegistry} 与应用服务/提供方入口共同完成。非 Dubbo 调用（宿主进程内）
 * 返回保留标识；读取失败返回 {@code null}，由调用方 fail-closed。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
@Slf4j
@Component
public class DubboRevealCallerProvider implements RevealCallerProvider {

    /**
     * {@inheritDoc}
     */
    @Override
    public String currentCallerId() {
        try {
            RpcContext context = RpcContext.getServiceContext();
            if (context != null && context.isProviderSide()) {
                String remoteApplication = context.getRemoteApplicationName();
                if (StringUtils.isBlank(remoteApplication)) {
                    log.warn("揭示调用缺少 Dubbo 应用名派生值，按未登记调用方处理");
                    return null;
                }
                return remoteApplication;
            }
        } catch (RuntimeException exception) {
            log.warn("读取 Dubbo 调用上下文失败，按未登记调用方处理", exception);
            return null;
        }
        return IN_PROCESS_CALLER;
    }
}
