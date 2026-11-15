package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import lombok.Getter;

/**
 * 已锁定目标的不可变固定身份、租户范围与显式挂载。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public final class OssPublicationScope {

    private final long targetId;

    private final String serviceCode;

    private final String tenantScope;

    private final Set<String> tenantIds;

    private final Set<Long> configIds;

    /**
     * 构造发布目标的消费服务、租户范围及配置挂载快照。
     *
     * @param id      记录主键
     * @param service 允许消费该快照的服务编码
     * @param scope   全部租户或指定租户范围编码
     * @param tenants 指定范围内的租户ID集合
     * @param configs 挂载的存储配置ID集合
     */
    public OssPublicationScope(
            long id,
            String service,
            String scope,
            Collection<String> tenants,
            Collection<Long> configs) {
        if (id <= 0
                || service == null
                || !service.matches("[a-z][a-z0-9-]{0,63}")
                || !("ALL".equals(scope) || "SELECTED".equals(scope))) {
            throw new IllegalArgumentException("OSS目标范围非法");
        }
        this.targetId = id;
        this.serviceCode = service;
        this.tenantScope = scope;
        this.tenantIds = Collections.unmodifiableSet(new TreeSet<>(tenants));
        this.configIds = Collections.unmodifiableSet(new TreeSet<>(configs));
        if ("ALL".equals(scope) && !tenantIds.isEmpty()) {
            throw new IllegalArgumentException("全部租户目标不能保留明细");
        }
    }

    /**
     * 检查租户是否属于快照声明的授权范围。
     *
     * @param tenant 待验证是否在快照授权范围内的租户标识
     * @return 租户属于明确授权范围时返回true
     */
    public boolean acceptsTenant(String tenant) {
        return "ALL".equals(tenantScope) || tenantIds.contains(tenant);
    }
}
