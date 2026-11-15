package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import java.util.Collections;
import java.util.List;
import lombok.Getter;

/**
 * 从可信部署环境读取的发布目标选项，浏览器只能在该目录中选择。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Getter
public final class OssPublicationTargetOptions {

    private final List<String> namespaces;

    private final List<String> groups;

    private final List<String> services;

    private final List<String> tenants;

    /**
     * 构建只读发布目标选项。
     *
     * @param namespaces 受控命名空间
     * @param groups     受控分组
     * @param services   受控消费服务
     * @param tenants    受控启用租户
     */
    public OssPublicationTargetOptions(
            List<String> namespaces,
            List<String> groups,
            List<String> services,
            List<String> tenants) {
        this.namespaces = immutable(namespaces);
        this.groups = immutable(groups);
        this.services = immutable(services);
        this.tenants = immutable(tenants);
    }

    private static List<String> immutable(List<String> values) {
        return values == null ? Collections.emptyList() : Collections.unmodifiableList(values);
    }
}
