package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.Getter;

/**
 * <p>
 * 管理面提供的不可变应用 profile 与资源绑定快照
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
public final class ApplicationProtocolProfileSnapshot {
    private final String appId;
    private final String tenantId;
    private final ApplicationProtocolProfileType protocolProfile;
    private final long profileVersion;
    private final List<ApplicationResourceBindingSnapshot> resources;
    private final boolean introspectionCallerTrusted;
    private final boolean introspectionExposable;

    /**
     * 创建已经过准入校验的快照。
     * @param appId 应用标识
     * @param tenantId 应用所属租户
     * @param protocolProfile 显式 profile
     * @param profileVersion profile 版本
     * @param resources 有效资源绑定
     * @param introspectionCallerTrusted 是否为受信内省调用方
     * @param introspectionExposable 是否允许受信方内省
     * @throws IllegalArgumentException 必填项、版本或资源集合非法时抛出
     */
    public ApplicationProtocolProfileSnapshot(String appId, String tenantId,
            ApplicationProtocolProfileType protocolProfile, long profileVersion,
            List<ApplicationResourceBindingSnapshot> resources,
            boolean introspectionCallerTrusted, boolean introspectionExposable) {
        if (appId == null || appId.trim().isEmpty() || tenantId == null || tenantId.trim().isEmpty()
                || protocolProfile == null || profileVersion < 1 || resources == null) {
            throw new IllegalArgumentException("Invalid application protocol profile snapshot");
        }
        Set<String> seen = new HashSet<>();
        for (ApplicationResourceBindingSnapshot binding : resources) {
            if (binding == null || !seen.add(binding.getResourceIndicator())) {
                throw new IllegalArgumentException("Invalid or duplicate resource binding");
            }
        }
        this.introspectionCallerTrusted = introspectionCallerTrusted;
        this.introspectionExposable = introspectionExposable;
        this.appId = appId;
        this.tenantId = tenantId;
        this.protocolProfile = protocolProfile;
        this.profileVersion = profileVersion;
        this.resources = Collections.unmodifiableList(new ArrayList<>(resources));
    }
}
