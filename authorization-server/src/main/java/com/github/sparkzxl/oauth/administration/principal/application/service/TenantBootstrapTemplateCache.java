package com.github.sparkzxl.oauth.administration.principal.application.service;

import cn.hutool.core.io.resource.ResourceUtil;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * 租户引导模板缓存。
 *
 * @author zhouxinlei
 * @since 2026-07-31
 */
@Component
public class TenantBootstrapTemplateCache {

    private final Map<String, String> templates = new ConcurrentHashMap<>();

    /**
     * JSON。
     *
     * @param resourcePath 资源Path参数
     * @return 字符串结果
     */
    public String json(String resourcePath) {
        return templates.computeIfAbsent(resourcePath, ResourceUtil::readUtf8Str);
    }
}
