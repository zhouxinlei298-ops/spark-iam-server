package com.github.sparkzxl.oauth.administration.platform.infrastructure.security;

import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort;
import org.springframework.stereotype.Component;

/**
 * Administration Dubbo 消费方准入守卫（A-12，2026-11-05）。
 *
 * <p>每个 DubboImpl 公共入口在业务前调用 {@link #assertAllowed()}：进程内调用
 * 直通；远程调用按消费方声明应用名对照
 * {@code spark.iam.administration.dubbo-consumer-allowlist.allowed-consumers}——
 * 未登记应用名 fail-closed 拒绝。</p>
 *
 * <p>声明值不构成可信身份：跨租户一致性与用户级授权仍由消费方 HTTP 入口闸门负责
 * （SDK 运行时契约 §2.2）；本守卫收窄「哪些服务可到达 Dubbo 管理面」。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Slf4j
@Component
public class AdministrationDubboConsumerGuard implements AdministrationDubboConsumerGuardPort {

    private final RevealCallerProvider revealCallerProvider;
    private final AdministrationDubboConsumerProperties properties;

    /**
     * 构造器。
     *
     * @param revealCallerProvider Dubbo 调用方派生端口参数
     * @param properties           消费方准入配置参数
     */
    public AdministrationDubboConsumerGuard(RevealCallerProvider revealCallerProvider,
                                            AdministrationDubboConsumerProperties properties) {
        this.revealCallerProvider = revealCallerProvider;
        this.properties = properties;
    }

    /**
     * 校验当前调用方已登记；未登记抛 {@link IllegalStateException}（Dubbo 线经
     * 异常过滤器折叠为运行时失败，不向未登记消费方披露细节）。
     */
    @Override
    public void assertAllowed() {
        if (!properties.isEnabled()) {
            return;
        }
        String caller = revealCallerProvider.currentCallerId();
        if (RevealCallerProvider.IN_PROCESS_CALLER.equals(caller)) {
            return;
        }
        if (caller != null && properties.getAllowedConsumers().contains(caller)) {
            return;
        }
        log.warn("Administration Dubbo consumer rejected: caller={} (unregistered)", caller);
        throw new IllegalStateException("administration dubbo consumer is not registered");
    }
}
