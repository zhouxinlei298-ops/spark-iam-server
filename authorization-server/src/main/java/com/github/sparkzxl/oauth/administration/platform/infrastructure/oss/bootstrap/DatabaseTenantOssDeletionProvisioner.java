package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bootstrap;

import java.util.*;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingCommand;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.*;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.TenantOssDeletionOperations;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssBindingScopeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssTenantScopeEnum;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTarget;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationConfigMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTargetMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTenantMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPurposeBindingMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssPublicationTargetHydrator;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 租户注销时收敛OSS授权，并在同一事务登记受影响目标的新版本发布。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@RequiredArgsConstructor
public class DatabaseTenantOssDeletionProvisioner implements TenantOssDeletionOperations {

    private static final String TENANT_SCOPE_TYPE = OssBindingScopeEnum.TENANT.getCode();

    private final OssPlatformManagementAccess ossPlatformManagementAccess;
    private final ObjectProvider<OssManagementEnvironment> environment;
    private final OssPublicationQueue ossPublicationQueue;
    private final OssPublicationTargetMapper targetMapper;
    private final OssPublicationTenantMapper targetTenantMapper;
    private final OssPublicationConfigMapper targetConfigMapper;
    private final OssPurposeBindingMapper bindingMapper;
    private final TenantInfoRepository tenantInfoRepository;

    /**
     * 删除租户级用途绑定与目标明细，并登记受影响目标的发布任务。
     *
     * @param tenantId 待注销租户标识
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void delete(String tenantId) {
        String actor = ossPlatformManagementAccess.requiredActor();
        if (tenantId == null || !tenantId.matches("[A-Za-z0-9_.-]{1,100}")) {
            throw new IllegalArgumentException("租户标识非法");
        }
        // 上传初始化与租户注销共用目录占位版本：先取得修改权，后续删除与会话创建整体提交或回滚。
        if (tenantInfoRepository.claimUploadInitialization(tenantId).isEmpty()) {
            throw new IllegalArgumentException("租户不存在");
        }
        List<OssPurposeBindingCommand> bindings = bindingMapper.findTenantBindings(TENANT_SCOPE_TYPE, tenantId);
        Map<Long, OssPublicationTargetDefinition> targets = affectedTargets(tenantId, bindings);
        bindingMapper.deleteTenantBindings(TENANT_SCOPE_TYPE, tenantId);
        targetTenantMapper.deleteByTenantId(tenantId);
        String env = environment.getObject().target().getEnvironment();
        for (Long targetId : targets.keySet()) {
            OssPublicationTarget row = targetMapper.claimManagedTarget(targetId).stream()
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("OSS发布目标缺失"));
            ossPublicationQueue.enqueue(definition(row, env), UUID.randomUUID().toString(), actor);
        }
    }

    private Map<Long, OssPublicationTargetDefinition> affectedTargets(
            String tenantId, List<OssPurposeBindingCommand> bindings) {
        Map<Long, OssPublicationTargetDefinition> targets = new LinkedHashMap<>();
        String env = environment.getObject().target().getEnvironment();
        for (OssPublicationTargetDefinition target : OssPublicationTargetHydrator.hydrate(
                targetMapper.findEnabledTargets(1), targetMapper, targetTenantMapper,
                targetConfigMapper, env)) {
            targets.put(target.getScope().getTargetId(), target);
        }
        Set<Long> retained = new java.util.LinkedHashSet<>();
        for (OssPurposeBindingCommand binding : bindings) {
            for (OssPublicationTargetDefinition target : targets.values()) {
                if (target.getScope().getServiceCode().equals(binding.getServiceCode())
                        && target.getScope().getConfigIds().contains(binding.getConfigId())
                        && target.getScope().acceptsTenant(tenantId)) {
                    retained.add(target.getScope().getTargetId());
                }
            }
        }
        for (OssPublicationTargetDefinition target : targets.values()) {
            if (target.getScope().getTenantIds().contains(tenantId)) {
                retained.add(target.getScope().getTargetId());
            }
        }
        Map<Long, OssPublicationTargetDefinition> result = new LinkedHashMap<>();
        for (Long targetId : retained) {
            OssPublicationTargetDefinition target = targets.get(targetId);
            if (target != null) {
                result.put(targetId, target);
            }
        }
        return result;
    }

    private OssPublicationTargetDefinition definition(OssPublicationTarget row, String environment) {
        List<String> tenants = OssTenantScopeEnum.ALL.getCode().equals(row.getTenantScope())
                ? Collections.emptyList() : targetTenantMapper.findTenantIdsByTargetId(row.getId());
        return new OssPublicationTargetDefinition(row.getNamespaceId(), row.getGroupName(),
                row.getDataId(), environment)
                .withScope(new OssPublicationScope(row.getId(), row.getServiceCode(),
                        row.getTenantScope(), tenants,
                        targetConfigMapper.findConfigIdsByTargetId(row.getId())));
    }
}
