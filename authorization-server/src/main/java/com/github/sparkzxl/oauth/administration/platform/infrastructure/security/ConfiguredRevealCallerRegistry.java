package com.github.sparkzxl.oauth.administration.platform.infrastructure.security;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerRegistry;

/**
 * <p>
 * 配置驱动的揭示调用方登记表
 * </p>
 * <p>
 * 登记项来自部署配置（Dubbo 应用名），进程内保留标识恒放行。未配置任何登记项时只允许进程内调用，
 * 即"未登记直接拒绝"的 fail-closed 语义。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
public class ConfiguredRevealCallerRegistry implements RevealCallerRegistry {

    private final Set<String> registeredCallers;

    /**
     * ConfiguredRevealCallerRegistry构造器。
     *
     * @param registeredCallers 已登记的调用方标识集合
     */
    public ConfiguredRevealCallerRegistry(Set<String> registeredCallers) {
        Set<String> normalised = new LinkedHashSet<>();
        if (registeredCallers != null) {
            for (String caller : registeredCallers) {
                if (StringUtils.isNotBlank(caller)) {
                    normalised.add(caller.trim());
                }
            }
        }
        this.registeredCallers = Collections.unmodifiableSet(normalised);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isRegistered(String callerId) {
        if (StringUtils.isBlank(callerId)) {
            return false;
        }
        return RevealCallerProvider.IN_PROCESS_CALLER.equals(callerId)
                || registeredCallers.contains(callerId);
    }
}
