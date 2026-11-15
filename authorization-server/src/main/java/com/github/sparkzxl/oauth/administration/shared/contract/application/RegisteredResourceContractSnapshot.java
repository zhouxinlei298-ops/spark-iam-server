package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.Getter;

/**
 * <p>
 * 面向协议面的客户端资源契约快照：准入绑定集合 + 展示名，fail-closed。
 * </p>
 *
 * <p>契约与运行期准入出自同一 {@link ApplicationProtocolProfileQuery#findByAppId(String)} 读取：
 * 缺失、停用或非法配置一律返回空契约，不做部分下发；本类型只在该快照之上补充展示名。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-28
 */
@Getter
public final class RegisteredResourceContractSnapshot {

    private final String appId;
    private final String tenantId;
    private final long profileVersion;
    private final List<RegisteredResourceContractEntry> resources;

    /**
     * 创建契约快照。
     *
     * @param appId          应用标识（与 OAuth client_id 同值）
     * @param tenantId       应用所属租户
     * @param profileVersion profile 配置版本
     * @param resources      有效资源契约条目；0 绑定的合法应用为空列表
     * @throws IllegalArgumentException 必填项缺失或条目重复时抛出
     */
    public RegisteredResourceContractSnapshot(String appId, String tenantId, long profileVersion,
                                              List<RegisteredResourceContractEntry> resources) {
        if (appId == null || appId.trim().isEmpty() || tenantId == null || tenantId.trim().isEmpty()
                || resources == null) {
            throw new IllegalArgumentException("Invalid registered resource contract snapshot");
        }
        Set<String> seen = new HashSet<>();
        for (RegisteredResourceContractEntry entry : resources) {
            if (entry == null || !seen.add(entry.getResourceIndicator())) {
                throw new IllegalArgumentException("Invalid or duplicate contract entry");
            }
        }
        this.appId = appId;
        this.tenantId = tenantId;
        this.profileVersion = profileVersion;
        this.resources = Collections.unmodifiableList(new ArrayList<>(resources));
    }
}
