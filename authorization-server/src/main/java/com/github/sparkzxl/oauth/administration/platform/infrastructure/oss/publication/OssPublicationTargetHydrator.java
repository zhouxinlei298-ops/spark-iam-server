package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication;

import java.util.*;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationScope;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssTenantScopeEnum;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationConfig;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTarget;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTenant;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationConfigMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTargetMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTenantMapper;

/**
 * 批量装配已读取的目标及授权范围，展示名称复用同一目标行。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class OssPublicationTargetHydrator {
    private OssPublicationTargetHydrator() {
    }

    /**
     * 装配。
     *
     * @param rows         rows参数
     * @param mapper       Mapper参数
     * @param tenantMapper 租户Mapper参数
     * @param configMapper 配置Mapper参数
     * @param environment  environment参数
     * @return 结果列表，无匹配记录时为空
     */
    public static List<OssPublicationTargetDefinition> hydrate(
            List<OssPublicationTarget> rows, OssPublicationTargetMapper mapper,
            OssPublicationTenantMapper tenantMapper, OssPublicationConfigMapper configMapper,
            String environment) {
        if (rows.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = rows.stream().map(OssPublicationTarget::getId).collect(Collectors.toList());
        Map<Long, List<String>> tenants = new HashMap<>();
        Map<Long, List<Long>> configs = new HashMap<>();
        for (OssPublicationTenant row : tenantMapper.findByTargetIds(ids)) {
            tenants.computeIfAbsent(row.getTargetId(), id -> new ArrayList<>()).add(row.getTenantId());
        }
        for (OssPublicationConfig row : configMapper.findByTargetIds(ids)) {
            configs.computeIfAbsent(row.getTargetId(), id -> new ArrayList<>()).add(row.getConfigId());
        }
        List<OssPublicationTargetDefinition> result = new ArrayList<>();
        for (OssPublicationTarget row : rows) {
            boolean enabled = Integer.valueOf(1).equals(row.getEnabled());
            result.add(new OssPublicationTargetDefinition(row.getNamespaceId(), row.getGroupName(), row.getDataId(), environment)
                    .withScope(new OssPublicationScope(row.getId(), row.getServiceCode(),
                            enabled ? row.getTenantScope() : OssTenantScopeEnum.SELECTED.getCode(),
                            enabled ? tenants.getOrDefault(row.getId(), Collections.emptyList()) : Collections.emptyList(),
                            enabled ? configs.getOrDefault(row.getId(), Collections.emptyList()) : Collections.emptyList()))
                    .withName(row.getName()));
        }
        return result;
    }
}
