package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetCommand;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementEnvironment;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationCatalog;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationScope;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssBindingScopeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssTenantScopeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssConfigPublicationRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssConfigPublication;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTarget;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationConfigMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTargetMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTenantMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPurposeBindingMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssStorageConfigMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.TenantInfoMapper;
import org.springframework.stereotype.Component;

/**
 * 目标/范围/挂载由管理事务统一锁定及保存，版本与队列在同一事务。
 *
 * @author zhouxinlei
 * @see OssPublicationCatalog
 * @since 2026-10-07
 */
@Component
@RequiredArgsConstructor
public class DatabaseOssPublicationCatalog implements OssPublicationCatalog {

    private final OssPublicationTargetMapper mapper;

    private final OssPublicationTenantMapper targetTenantMapper;

    private final OssPublicationConfigMapper targetConfigMapper;

    private final TenantInfoMapper tenantMapper;

    private final OssStorageConfigMapper storageMapper;

    private final OssPurposeBindingMapper purposeBindingMapper;

    private final OssManagementEnvironment environment;

    private final OssConfigPublicationRepository publications;

    /**
     * 读取当前已启用的受控发布目标。
     *
     * @return 已启用的发布目标列表
     */
    public List<OssPublicationTargetDefinition> enabledTargets() {
        return definitions(mapper.findEnabledTargets(1));
    }

    /**
     * 读取已启用或仍有待确认发布任务的目标。
     *
     * @return 当前需要处理发布任务的目标列表
     */
    public List<OssPublicationTargetDefinition> dispatchableTargets() {
        return definitions(mapper.findDispatchableTargets(1));
    }

    /**
     * 读取显式挂载指定配置的已启用目标。
     *
     * @param id 受控记录主键
     * @return 挂载指定配置的启用目标列表
     */
    public List<OssPublicationTargetDefinition> forConfig(long id) {
        List<Long> targetIds = targetConfigMapper.findTargetIdsByConfigId(id);
        return targetIds.isEmpty()
                ? Collections.emptyList()
                : definitions(mapper.findEnabledTargetsByIds(targetIds, 1));
    }

    /**
     * 读取服务身份匹配的已启用目标。
     *
     * @param service 受控消费服务身份
     * @return 指定服务身份的启用目标列表
     */
    public List<OssPublicationTargetDefinition> forService(String service) {
        return definitions(mapper.findTargetsForService(service, 1));
    }

    private List<OssPublicationTargetDefinition> definitions(List<OssPublicationTarget> rows) {
        return OssPublicationTargetHydrator.hydrate(
                rows, mapper, targetTenantMapper, targetConfigMapper,
                environment.target().getEnvironment());
    }

    /**
     * 复用队列锁定的目标行，仅补查租户与挂载范围。
     *
     * @param row 已锁定的目标定义
     * @param env 当前受控发布环境
     * @return 固定服务身份、授权租户与挂载配置的发布定义
     */
    public OssPublicationTargetDefinition hydrate(OssPublicationTarget row, String env) {
        List<String> tenants = targetTenantMapper.findTenantIdsByTargetId(row.getId());
        List<Long> configs = targetConfigMapper.findConfigIdsByTargetId(row.getId());
        if (!Integer.valueOf(1).equals(row.getEnabled())) {
            tenants = Collections.emptyList();
            configs = Collections.emptyList();
        }
        return new OssPublicationTargetDefinition(
                row.getNamespaceId(), row.getGroupName(), row.getDataId(), env)
                .withScope(
                        new OssPublicationScope(
                                row.getId(),
                                row.getServiceCode(),
                                Integer.valueOf(1).equals(row.getEnabled())
                                        ? row.getTenantScope()
                                        : OssTenantScopeEnum.SELECTED.getCode(),
                                tenants,
                                configs));
    }

    /**
     * {@inheritDoc}
     */
    public List<OssPublicationTargetCommand> list() {
        List<OssPublicationTargetCommand> result = new ArrayList<>();
        List<OssPublicationTarget> rows = mapper.findAllTargets();
        if (rows.isEmpty()) {
            return result;
        }
        List<Long> ids = rows.stream().map(OssPublicationTarget::getId).collect(java.util.stream.Collectors.toList());
        java.util.Map<Long, List<String>> tenants = new java.util.HashMap<>();
        java.util.Map<Long, List<Long>> configs = new java.util.HashMap<>();
        targetTenantMapper.findByTargetIds(ids).forEach(row -> tenants.computeIfAbsent(row.getTargetId(), id -> new ArrayList<>()).add(row.getTenantId()));
        targetConfigMapper.findByTargetIds(ids).forEach(row -> configs.computeIfAbsent(row.getTargetId(), id -> new ArrayList<>()).add(row.getConfigId()));
        for (OssPublicationTarget row : rows) {
            OssPublicationTargetCommand c = new OssPublicationTargetCommand();
            c.setId(row.getId());
            c.setVersion(row.getVersion());
            c.setName(row.getName());
            c.setNamespaceId(row.getNamespaceId());
            c.setGroupName(row.getGroupName());
            c.setDataId(row.getDataId());
            c.setServiceCode(row.getServiceCode());
            c.setTenantScope(row.getTenantScope());
            c.setEnabled(Integer.valueOf(1).equals(row.getEnabled()));
            c.setTenantIds(tenants.getOrDefault(row.getId(), Collections.emptyList()));
            c.setConfigIds(configs.getOrDefault(row.getId(), Collections.emptyList()));
            result.add(c);
        }
        return result;
    }

    /**
     * 保存管理定义并校验版本及引用边界。
     *
     * @param c     已校验的发布目标变更命令
     * @param actor 可信操作主体标识
     * @return 已保存配置及各目标发布回执
     */
    public OssPublicationTargetDefinition save(OssPublicationTargetCommand c, String actor) {
        Long id = c.getId();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Set<Long> previousMounts = new HashSet<>();
        Set<String> previousTenants = new HashSet<>();
        String previousScope = OssTenantScopeEnum.SELECTED.getCode();
        if (id == null) {
            id = IdUtil.getSnowflakeNextId();
            mapper.insertManagedTarget(
                    id,
                    c.getNamespaceId(),
                    c.getGroupName(),
                    c.getDataId(),
                    c.getServiceCode(),
                    c.getName(),
                    c.getTenantScope(),
                    c.isEnabled() ? 1 : 0,
                    1L,
                    0L,
                    0L,
                    0L,
                    now,
                    actor);
        } else {
            List<OssPublicationTarget> old = mapper.claimManagedTarget(id);
            if (old.isEmpty() || old.get(0).getVersion() != c.getVersion()) {
                throw new IllegalArgumentException("发布目标已变化");
            }
            OssPublicationTarget row = old.get(0);
            previousScope = row.getTenantScope();
            previousMounts.addAll(targetConfigMapper.findConfigIdsByTargetId(id));
            previousTenants.addAll(targetTenantMapper.findTenantIdsByTargetId(id));
            if (row.getLastAllocatedVersion() > 0
                    && (!Objects.equals(row.getNamespaceId(), c.getNamespaceId())
                    || !Objects.equals(row.getGroupName(), c.getGroupName())
                    || !Objects.equals(row.getDataId(), c.getDataId())
                    || !Objects.equals(row.getServiceCode(), c.getServiceCode()))) {
                throw new IllegalArgumentException("已发布目标身份不可修改");
            }
            if (mapper.updateManagedTarget(
                    c.getNamespaceId(),
                    c.getGroupName(),
                    c.getDataId(),
                    c.getServiceCode(),
                    c.getName(),
                    c.getTenantScope(),
                    c.isEnabled() ? 1 : 0,
                    now,
                    actor,
                    id,
                    c.getVersion())
                    != 1) {
                throw new IllegalArgumentException("发布目标已变化");
            }
        }
        for (String tenant : c.getTenantIds()) {
            if (tenantMapper.countByTenantId(tenant) != 1) {
                throw new IllegalArgumentException("指定租户不存在");
            }
        }
        // 全局锁顺序：先目标，再校验挂载配置。启用绑定不能因范围调整悄然失效。
        for (Long config : c.getConfigIds()) {
            if (storageMapper.countById(config) != 1) {
                throw new IllegalArgumentException("挂载配置不存在");
            }
        }
        for (Map<String, Object> binding :
                purposeBindingMapper.findServiceBindings(c.getServiceCode(), 1)) {
            String tenant = (String) binding.get("scope_id");
            long config = ((Number) binding.get("config_id")).longValue();
            boolean wasRelevant =
                    previousMounts.contains(config)
                            && (OssBindingScopeEnum.PLATFORM
                            .getCode()
                            .equals(binding.get("scope_type"))
                            || OssTenantScopeEnum.ALL.getCode().equals(previousScope)
                            || previousTenants.contains(tenant));
            boolean retained =
                    c.isEnabled()
                            && c.getConfigIds().contains(config)
                            && (OssBindingScopeEnum.PLATFORM
                            .getCode()
                            .equals(binding.get("scope_type"))
                            || OssTenantScopeEnum.ALL.getCode().equals(c.getTenantScope())
                            || c.getTenantIds().contains(tenant));
            if (wasRelevant && !retained) {
                throw new IllegalArgumentException("请先停用被卸载或移出范围的用途绑定");
            }
        }
        targetTenantMapper.deleteByTargetId(id);
        targetConfigMapper.deleteByTargetId(id);
        for (String tenant : c.getTenantIds()) {
            targetTenantMapper.insertRelation(IdUtil.getSnowflakeNextId(), id, tenant, now, actor);
        }
        for (Long config : c.getConfigIds()) {
            targetConfigMapper.insertRelation(IdUtil.getSnowflakeNextId(), id, config, now, actor);
        }
        c.setId(id);
        return new OssPublicationTargetDefinition(
                c.getNamespaceId(),
                c.getGroupName(),
                c.getDataId(),
                environment.target().getEnvironment())
                .withScope(
                        new OssPublicationScope(
                                id,
                                c.getServiceCode(),
                                c.isEnabled()
                                        ? c.getTenantScope()
                                        : OssTenantScopeEnum.SELECTED.getCode(),
                                c.isEnabled() ? c.getTenantIds() : Collections.emptyList(),
                                c.isEnabled() ? c.getConfigIds() : Collections.emptyList()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void delete(long id, long version, String actor) {
        List<OssPublicationTarget> rows = mapper.claimManagedTarget(id);
        if (rows.isEmpty() || rows.get(0).getVersion() != version) {
            throw new IllegalArgumentException("发布目标已变化");
        }
        OssPublicationTarget row = rows.get(0);
        if (row.getEnabled() != null && row.getEnabled() == 1) {
            throw new IllegalArgumentException("删除前必须先停用发布目标");
        }
        Set<Long> mounts = new HashSet<>(targetConfigMapper.findConfigIdsByTargetId(id));
        for (Map<String, Object> binding : purposeBindingMapper.findServiceBindings(row.getServiceCode(), 1)) {
            long config = ((Number) binding.get("config_id")).longValue();
            if (mounts.contains(config)) {
                throw new IllegalArgumentException("请先停用引用该目标的用途绑定");
            }
        }
        publications.remove(
                new LambdaQueryWrapper<OssConfigPublication>()
                        .eq(OssConfigPublication::getTargetId, id));
        targetTenantMapper.deleteByTargetId(id);
        targetConfigMapper.deleteByTargetId(id);
        mapper.deleteById(id);
    }
}
