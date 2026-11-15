package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bootstrap;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantOssBindingDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantOssBindingOptionVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantOssBootstrapDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantOssBootstrapOptionsVO;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementEnvironment;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementRepository;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPlatformManagementAccess;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationScope;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.TenantOssBootstrapOperations;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssBindingScopeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPurposeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageConfigQuery;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssTenantScopeEnum;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTarget;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationConfigMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTargetMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTenantMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPurposeBindingMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssPublicationTargetHydrator;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 新租户OSS授权初始化器；只引用平台配置，不创建存储位置或凭据。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@RequiredArgsConstructor
public class DatabaseTenantOssBootstrapProvisioner implements TenantOssBootstrapOperations {

    private static final String TENANT_SCOPE_TYPE = OssBindingScopeEnum.TENANT.getCode();

    private static final Integer BINDING_ENABLED = 1;

    private static final long BINDING_INITIAL_REVISION = 1L;

    private static final long BINDING_INITIAL_VERSION = 0L;

    private final OssPlatformManagementAccess access;
    private final OssManagementRepository repository;
    private final ObjectProvider<OssManagementEnvironment> environment;
    private final OssPublicationQueue publications;
    private final OssPublicationTargetMapper targetMapper;
    private final OssPublicationTenantMapper targetTenantMapper;
    private final OssPublicationConfigMapper targetConfigMapper;
    private final OssPurposeBindingMapper bindingMapper;

    /**
     * 读取租户创建向导可用的OSS配置和目标组合。
     *
     * @return 平台默认与可选择项
     */
    public TenantOssBootstrapOptionsVO options() {
        access.requiredActor();
        TenantOssBootstrapOptionsVO result = new TenantOssBootstrapOptionsVO();
        Map<Long, OssStorageDefinition> configs = storageConfigs();
        Map<Long, OssPublicationTargetDefinition> targets = targets();
        Map<Long, String> targetNames = new LinkedHashMap<>();
        targets.values().forEach(target -> targetNames.put(target.getScope().getTargetId(), target.getName()));

        for (OssPurposeBindingCommand binding : repository.enabledPlatformBindings()) {
            if (!OssBindingScopeEnum.PLATFORM.getCode().equals(binding.getScopeType())
                    || !binding.isEnabled()) {
                continue;
            }
            for (OssPublicationTargetDefinition target : targets.values()) {
                if (target.getScope().getServiceCode().equals(binding.getServiceCode())
                        && target.getScope().getConfigIds().contains(binding.getConfigId())) {
                    result.getPlatformDefaults()
                            .add(option(binding.getServiceCode(), binding.getPurpose(),
                                    binding.getConfigId(), target, configs, targetNames));
                }
            }
        }

        for (OssStorageDefinition config : configs.values()) {
            for (OssPublicationTargetDefinition target : targets.values()) {
                if (!target.getScope().getConfigIds().contains(config.getId())) {
                    continue;
                }
                result.getSelectableBindings()
                        .add(option(target.getScope().getServiceCode(), config.getPurpose(),
                                config.getId(), target, configs, targetNames));
            }
        }
        return result;
    }

    /**
     * 在租户创建事务中初始化目标范围、用途绑定和发布任务。
     *
     * @param tenantId 已保存租户标识
     * @param plan     OSS初始化请求
     * @return 登记发布任务的目标数量
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public int provision(String tenantId, TenantOssBootstrapDTO plan) {
        if (plan == null || !Boolean.TRUE.equals(plan.getEnabled())) {
            return 0;
        }
        String actor = access.requiredActor();
        validateTenantId(tenantId);
        if (plan.getBindings() == null || plan.getBindings().isEmpty()) {
            throw new IllegalArgumentException("启用OSS初始化时必须选择用途绑定");
        }
        Set<String> identities = new HashSet<>();
        Set<Long> targetIds = new HashSet<>();
        for (TenantOssBindingDTO binding : plan.getBindings()) {
            prepareTarget(tenantId, binding, actor);
            saveBinding(tenantId, binding, actor);
            if (!identities.add(bindingIdentity(binding))) {
                throw new IllegalArgumentException("OSS用途绑定重复");
            }
            targetIds.add(binding.getTargetId());
        }
        enqueueTargets(targetIds, actor);
        return targetIds.size();
    }

    private void prepareTarget(String tenantId, TenantOssBindingDTO request, String actor) {
        validateTenantId(tenantId);
        if (request.getServiceCode() == null
                || !request.getServiceCode().matches("[a-z][a-z0-9-]{0,63}")
                || request.getPurpose() == null
                || request.getConfigId() == null || request.getConfigId() <= 0
                || request.getTargetId() == null || request.getTargetId() <= 0
                || Boolean.FALSE.equals(request.getEnabled())) {
            throw new IllegalArgumentException("OSS初始化绑定参数非法");
        }
        OssPurposeEnum.fromCode(request.getPurpose());

        List<OssPublicationTarget> rows = targetMapper.claimManagedTarget(request.getTargetId());
        if (rows.isEmpty() || !Integer.valueOf(1).equals(rows.get(0).getEnabled())) {
            throw new IllegalArgumentException("OSS发布目标不存在或已停用");
        }
        OssPublicationTarget target = rows.get(0);
        if (!request.getServiceCode().equals(target.getServiceCode())) {
            throw new IllegalArgumentException("OSS发布目标服务身份不匹配");
        }
        if (!targetConfigMapper.findConfigIdsByTargetId(target.getId()).contains(request.getConfigId())) {
            throw new IllegalArgumentException("OSS配置未挂载到发布目标");
        }

        if (OssTenantScopeEnum.ALL.getCode().equals(target.getTenantScope())) {
            if (targetTenantMapper.countByTargetIdAndTenantId(target.getId(), tenantId) != 0) {
                throw new IllegalArgumentException("全部租户目标不能保留租户明细");
            }
        } else if (targetTenantMapper.countByTargetIdAndTenantId(target.getId(), tenantId) == 0
                && insertTenantRelation(target.getId(), tenantId, actor) != 1) {
            throw new IllegalArgumentException("OSS目标租户范围初始化失败");
        }

        validateConfig(repository.claimVersion(request.getConfigId()), request.getPurpose());
    }

    private void validateConfig(OssStorageDefinition config, String purpose) {
        if (config == null) {
            throw new IllegalArgumentException("OSS存储配置不存在");
        }
        if (!config.getPurpose().equals(purpose)
                || !repository.dictionaryEnabled(OssPurposeEnum.DICTIONARY_TYPE, purpose)
                || !config.isWriteEnabled()
                || config.isRetired()
                || config.getFileFormat().isEmpty()) {
            throw new IllegalArgumentException("OSS存储配置不允许新增用途绑定");
        }
        if ((OssPurposeEnum.AUDIT_ARCHIVE.name().equals(purpose)
                || OssPurposeEnum.AUDIT_QUERY_RESULT.name().equals(purpose))
                && !repository.privateBucketVerified(config.getId(), config.getRevision())) {
            throw new IllegalArgumentException("OSS私有桶尚未通过验证");
        }
    }

    private void saveBinding(String tenantId, TenantOssBindingDTO request, String actor) {
        if (bindingMapper.countBindingIdentity(request.getServiceCode(), TENANT_SCOPE_TYPE,
                tenantId, request.getPurpose()) != 0) {
            throw new IllegalArgumentException("OSS用途绑定已存在");
        }
        if (bindingMapper.insertBinding(IdUtil.getSnowflakeNextId(),
                request.getServiceCode(), TENANT_SCOPE_TYPE, tenantId, request.getPurpose(),
                request.getConfigId(), BINDING_ENABLED, BINDING_INITIAL_REVISION,
                BINDING_INITIAL_VERSION, LocalDateTime.now(ZoneOffset.UTC), actor) != 1) {
            throw new IllegalStateException("OSS用途绑定初始化失败");
        }
    }

    private void enqueueTargets(Set<Long> targetIds, String actor) {
        // 当前事务已新增目标租户范围，发布前重新读取授权快照，不能复用变更前的范围。
        Map<Long, OssPublicationTargetDefinition> definitions = targets();
        for (Long targetId : targetIds) {
            OssPublicationTargetDefinition definition = definitions.get(targetId);
            if (definition == null) {
                throw new IllegalStateException("OSS发布目标不可发布");
            }
            publications.enqueue(definition, UUID.randomUUID().toString(), actor);
        }
    }

    private int insertTenantRelation(Long targetId, String tenantId, String actor) {
        return targetTenantMapper.insertRelation(IdUtil.getSnowflakeNextId(), targetId, tenantId,
                LocalDateTime.now(ZoneOffset.UTC), actor);
    }

    private Map<Long, OssStorageDefinition> storageConfigs() {
        Page<OssStorageDefinition> page =
                repository.page(new Page<>(1, 100), new OssStorageConfigQuery());
        Map<Long, OssStorageDefinition> result = new LinkedHashMap<>();
        while (true) {
            for (OssStorageDefinition config : page.getRecords()) {
                result.put(config.getId(), config);
            }
            if (page.getCurrent() >= page.getPages()) {
                break;
            }
            page = repository.page(new Page<>(page.getCurrent() + 1, page.getSize()), new OssStorageConfigQuery());
        }
        return result;
    }

    private Map<Long, OssPublicationTargetDefinition> targets() {
        Map<Long, OssPublicationTargetDefinition> result = new LinkedHashMap<>();
        String env = environment.getObject().target().getEnvironment();
        for (OssPublicationTargetDefinition target : OssPublicationTargetHydrator.hydrate(
                targetMapper.findEnabledTargets(1), targetMapper, targetTenantMapper,
                targetConfigMapper, env)) {
            result.put(target.getScope().getTargetId(), target);
        }
        return result;
    }

    private TenantOssBindingOptionVO option(String serviceCode, String purpose, Long configId,
                                            OssPublicationTargetDefinition target, Map<Long, OssStorageDefinition> configs,
                                            Map<Long, String> targetNames) {
        OssStorageDefinition config = configId == null ? null : configs.get(configId);
        if (config == null || target == null) {
            throw new IllegalStateException("OSS初始化选项引用缺失");
        }
        return new TenantOssBindingOptionVO()
                .setServiceCode(serviceCode)
                .setPurpose(purpose)
                .setConfigId(String.valueOf(config.getId()))
                .setConfigName(config.getName())
                .setWriteEnabled(config.isWriteEnabled())
                .setFileFormats(String.join(",", config.getFileFormat()))
                .setTargetId(String.valueOf(target.getScope().getTargetId()))
                .setTargetName(targetNames.getOrDefault(target.getScope().getTargetId(), ""))
                .setTenantScope(target.getScope().getTenantScope());
    }

    private String bindingIdentity(TenantOssBindingDTO binding) {
        return binding.getServiceCode() + "\n" + TENANT_SCOPE_TYPE + "\n" + binding.getPurpose();
    }

    private void validateTenantId(String tenantId) {
        if (tenantId == null || !tenantId.matches("[A-Za-z0-9_.-]{1,100}")) {
            throw new IllegalArgumentException("租户标识非法");
        }
    }
}
