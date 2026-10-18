package org.apollo.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.flow.FlowSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.platform.application.convert.FlowResolutionAuditConvert;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditDTO;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditResult;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditSaveDTO;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditUpdateDTO;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditVO;
import org.apollo.oauth.administration.platform.domain.repository.FlowResolutionAuditRepository;
import org.apollo.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import org.apollo.oauth.administration.authentication.domain.repository.TenantFlowDefinitionRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.FlowResolutionAudit;
import org.apollo.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import org.apollo.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * Flow解析审计 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FlowResolutionAuditServiceImpl implements FlowResolutionAuditService {

    private final FlowResolutionAuditRepository flowResolutionAuditRepository;
    private final PlatformFlowDefinitionRepository platformFlowDefinitionRepository;
    private final TenantFlowDefinitionRepository tenantFlowDefinitionRepository;

    /**
     * 分页条件查询
     *
     * @param flowResolutionAuditDto: Flow解析审计DTO对象
     * @param page:                   分页入参
     * @return Page<FlowResolutionAuditVO>
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    @Override
    public Page<FlowResolutionAuditVO> page(Page<FlowResolutionAudit> page, FlowResolutionAuditDTO flowResolutionAuditDto) {
        queryPageCheck(flowResolutionAuditDto);
        FlowResolutionAudit flowResolutionAudit = convertPageQueryFlowResolutionAudit(flowResolutionAuditDto);
        QueryWrapper<FlowResolutionAudit> queryWrapper = new QueryWrapper<>(flowResolutionAudit);
        buildPageQueryWrapper(flowResolutionAudit, queryWrapper);
        Page<FlowResolutionAudit> flowResolutionAuditPage = flowResolutionAuditRepository.page(page, queryWrapper);
        return assignment(convertFlowResolutionAuditVoPage(flowResolutionAuditPage));
    }

    /**
     * 分页条件检查
     *
     * @param flowResolutionAuditDto: Flow解析审计DTO对象
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private void queryPageCheck(FlowResolutionAuditDTO flowResolutionAuditDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param flowResolutionAuditDto: Flow解析审计DTO对象
     * @return FlowResolutionAudit
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private FlowResolutionAudit convertPageQueryFlowResolutionAudit(FlowResolutionAuditDTO flowResolutionAuditDto) {
        return FlowResolutionAuditConvert.INSTANCE.convertFlowResolutionAudit(flowResolutionAuditDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param flowResolutionAudit: Flow解析审计
     * @param queryWrapper:        查询Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private void buildPageQueryWrapper(FlowResolutionAudit flowResolutionAudit, QueryWrapper<FlowResolutionAudit> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param flowResolutionAuditVoPage: 分页显示VO
     * @return Page<FlowResolutionAudit>
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private Page<FlowResolutionAuditVO> assignment(Page<FlowResolutionAuditVO> flowResolutionAuditVoPage) {
        enrichDisplayNames(flowResolutionAuditVoPage.getRecords());
        return flowResolutionAuditVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<FlowResolutionAudit>
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private Page<FlowResolutionAuditVO> convertFlowResolutionAuditVoPage(Page<FlowResolutionAudit> page) {
        return FlowResolutionAuditConvert.INSTANCE.convertFlowResolutionAuditVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param flowResolutionAuditDto: Flow解析审计DTO对象
     * @return List<FlowResolutionAuditVO>
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    @Override
    public List<FlowResolutionAuditVO> list(FlowResolutionAuditDTO flowResolutionAuditDto) {
        queryListCheck(flowResolutionAuditDto);
        FlowResolutionAudit flowResolutionAudit = convertFlowResolutionAuditListQuery(flowResolutionAuditDto);
        QueryWrapper<FlowResolutionAudit> queryWrapper = new QueryWrapper<>(flowResolutionAudit);
        buildListQueryWrapper(flowResolutionAudit, queryWrapper);
        List<FlowResolutionAudit> flowResolutionAuditList = flowResolutionAuditRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<FlowResolutionAuditVO> flowResolutionAuditVoList = convertFlowResolutionAuditVoList(flowResolutionAuditList);
        return assignment(flowResolutionAuditVoList);
    }

    /**
     * 集合条件检查
     *
     * @param flowResolutionAuditDto: Flow解析审计DTO对象
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private void queryListCheck(FlowResolutionAuditDTO flowResolutionAuditDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param flowResolutionAuditDto: Flow解析审计DTO对象
     * @return Page<FlowResolutionAudit>
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private FlowResolutionAudit convertFlowResolutionAuditListQuery(FlowResolutionAuditDTO flowResolutionAuditDto) {
        return FlowResolutionAuditConvert.INSTANCE.convertFlowResolutionAudit(flowResolutionAuditDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param flowResolutionAudit: Flow解析审计
     * @param queryWrapper:        查询Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private void buildListQueryWrapper(FlowResolutionAudit flowResolutionAudit, QueryWrapper<FlowResolutionAudit> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param flowResolutionAuditList: Flow解析审计列表
     * @return List<FlowResolutionAuditVO>
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    public List<FlowResolutionAuditVO> convertFlowResolutionAuditVoList(List<FlowResolutionAudit> flowResolutionAuditList) {
        return FlowResolutionAuditConvert.INSTANCE.convertFlowResolutionAuditVoList(flowResolutionAuditList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param flowResolutionAuditVoList: Flow解析审计VO列表
     * @return List<FlowResolutionAudit>
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private List<FlowResolutionAuditVO> assignment(List<FlowResolutionAuditVO> flowResolutionAuditVoList) {
        enrichDisplayNames(flowResolutionAuditVoList);
        return flowResolutionAuditVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return FlowResolutionAuditVO
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    @Override
    public FlowResolutionAuditVO getById(Long id) {
        FlowResolutionAudit flowResolutionAudit = flowResolutionAuditRepository.getById(id);
        FlowResolutionAuditVO flowResolutionAuditVo = convertFlowResolutionAuditVo(flowResolutionAudit);
        return assignment(flowResolutionAuditVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param flowResolutionAudit: Flow解析审计
     * @return FlowResolutionAuditVO
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private FlowResolutionAuditVO convertFlowResolutionAuditVo(FlowResolutionAudit flowResolutionAudit) {
        return FlowResolutionAuditConvert.INSTANCE.convertFlowResolutionAuditVo(flowResolutionAudit);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param flowResolutionAuditVo: Flow解析审计VO
     * @return FlowResolutionAudit
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private FlowResolutionAuditVO assignment(FlowResolutionAuditVO flowResolutionAuditVo) {
        if (flowResolutionAuditVo != null) {
            enrichDisplayNames(java.util.Collections.singletonList(flowResolutionAuditVo));
        }
        return flowResolutionAuditVo;
    }

    /**
     * enrichDisplay名称。
     *
     * @param audits 审计参数
     */
    private void enrichDisplayNames(List<FlowResolutionAuditVO> audits) {
        if (audits == null || audits.isEmpty()) {
            return;
        }

        Set<String> platformFlowKeys = new HashSet<>();
        Set<String> tenantFlowKeys = new HashSet<>();
        Set<String> tenantIds = new HashSet<>();
        for (FlowResolutionAuditVO audit : audits) {
            if (audit == null || isBlank(audit.getFlowKey())) {
                continue;
            }
            FlowSource flowSource = parseFlowSource(audit.getSource());
            if (FlowSource.PLATFORM_DEFAULT.equals(flowSource)) {
                platformFlowKeys.add(audit.getFlowKey());
            } else if (FlowSource.TENANT_CUSTOM.equals(flowSource) && !isBlank(audit.getTenantId())) {
                tenantFlowKeys.add(audit.getFlowKey());
                tenantIds.add(audit.getTenantId());
            }
        }

        Map<String, String> platformNames = findPlatformFlowNames(platformFlowKeys);
        Map<String, String> tenantNames = findTenantFlowNames(tenantIds, tenantFlowKeys);
        for (FlowResolutionAuditVO audit : audits) {
            if (audit == null) {
                continue;
            }
            audit.setSourceName(sourceDisplayName(audit.getSource()));
            audit.setResultName(resultDisplayName(audit.getResult()));
            audit.setFlowName(flowName(audit, platformNames, tenantNames));
        }
    }

    private Map<String, String> findPlatformFlowNames(Set<String> flowKeys) {
        Map<String, String> names = new HashMap<>();
        if (flowKeys.isEmpty()) {
            return names;
        }
        List<PlatformFlowDefinition> definitions = platformFlowDefinitionRepository.list(
                new LambdaQueryWrapper<PlatformFlowDefinition>().in(PlatformFlowDefinition::getFlowKey, flowKeys));
        for (PlatformFlowDefinition definition : definitions) {
            if (definition == null || isBlank(definition.getFlowKey()) || isBlank(definition.getDisplayName())) {
                continue;
            }
            names.put(flowNameKey(null, definition.getFlowKey(), definition.getVersion()), definition.getDisplayName());
            names.putIfAbsent(flowNameKey(null, definition.getFlowKey(), null), definition.getDisplayName());
        }
        return names;
    }

    private Map<String, String> findTenantFlowNames(Set<String> tenantIds, Set<String> flowKeys) {
        Map<String, String> names = new HashMap<>();
        if (tenantIds.isEmpty() || flowKeys.isEmpty()) {
            return names;
        }
        List<TenantFlowDefinition> definitions = tenantFlowDefinitionRepository.list(
                new LambdaQueryWrapper<TenantFlowDefinition>()
                        .in(TenantFlowDefinition::getTenantId, tenantIds)
                        .in(TenantFlowDefinition::getFlowKey, flowKeys));
        for (TenantFlowDefinition definition : definitions) {
            if (definition == null || isBlank(definition.getTenantId()) || isBlank(definition.getFlowKey())
                    || isBlank(definition.getDisplayName())) {
                continue;
            }
            names.put(flowNameKey(definition.getTenantId(), definition.getFlowKey(), definition.getVersion()),
                    definition.getDisplayName());
            names.putIfAbsent(flowNameKey(definition.getTenantId(), definition.getFlowKey(), null),
                    definition.getDisplayName());
        }
        return names;
    }

    private String flowName(FlowResolutionAuditVO audit, Map<String, String> platformNames,
                            Map<String, String> tenantNames) {
        if (isBlank(audit.getFlowKey())) {
            return null;
        }
        FlowSource source = parseFlowSource(audit.getSource());
        Map<String, String> names = FlowSource.TENANT_CUSTOM.equals(source) ? tenantNames : platformNames;
        String tenantId = FlowSource.TENANT_CUSTOM.equals(source) ? audit.getTenantId() : null;
        String name = names.get(flowNameKey(tenantId, audit.getFlowKey(), audit.getVersion()));
        if (isBlank(name)) {
            name = names.get(flowNameKey(tenantId, audit.getFlowKey(), null));
        }
        return isBlank(name) ? audit.getFlowKey() : name;
    }

    private static String sourceDisplayName(String source) {
        FlowSource flowSource = parseFlowSource(source);
        return flowSource == null ? source : flowSource.displayName();
    }

    private static String resultDisplayName(String result) {
        FlowResolutionAuditResult auditResult = parseResult(result);
        return auditResult == null ? result : auditResult.displayName();
    }

    private static FlowSource parseFlowSource(String source) {
        if (isBlank(source)) {
            return null;
        }
        try {
            return FlowSource.fromValue(source.trim());
        } catch (IllegalArgumentException exception) {
            try {
                return FlowSource.valueOf(source.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
    }

    private static FlowResolutionAuditResult parseResult(String result) {
        if (isBlank(result)) {
            return null;
        }
        try {
            return FlowResolutionAuditResult.fromValue(result);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static String flowNameKey(String tenantId, String flowKey, Integer version) {
        return String.valueOf(tenantId) + '\u0000' + flowKey + '\u0000' + version;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * 新增Flow解析审计
     *
     * @param flowResolutionAuditSaveDto Flow解析审计新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(FlowResolutionAuditSaveDTO flowResolutionAuditSaveDto) {
        saveCheck(flowResolutionAuditSaveDto);
        FlowResolutionAudit flowResolutionAudit = convertFlowResolutionAuditSaveModel(flowResolutionAuditSaveDto);
        return flowResolutionAuditRepository.save(flowResolutionAudit);
    }

    /**
     * 保存检查
     *
     * @param flowResolutionAuditSaveDto: Flow解析审计保存Dto
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private void saveCheck(FlowResolutionAuditSaveDTO flowResolutionAuditSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param flowResolutionAuditSaveDto: Flow解析审计保存Dto
     * @return FlowResolutionAudit
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private FlowResolutionAudit convertFlowResolutionAuditSaveModel(FlowResolutionAuditSaveDTO flowResolutionAuditSaveDto) {
        return FlowResolutionAuditConvert.INSTANCE.convertFlowResolutionAudit(flowResolutionAuditSaveDto);
    }

    /**
     * 修改Flow解析审计
     *
     * @param flowResolutionAuditUpdateDto Flow解析审计修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(FlowResolutionAuditUpdateDTO flowResolutionAuditUpdateDto) {
        updateCheck(flowResolutionAuditUpdateDto);
        FlowResolutionAudit flowResolutionAudit = convertUpdateFlowResolutionAuditModel(flowResolutionAuditUpdateDto);
        LambdaUpdateWrapper<FlowResolutionAudit> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(flowResolutionAudit, lambdaUpdateWrapper);
        return flowResolutionAuditRepository.update(flowResolutionAudit, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param flowResolutionAuditUpdateDto: Flow解析审计更新对象
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private void updateCheck(FlowResolutionAuditUpdateDTO flowResolutionAuditUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param flowResolutionAudit: Flow解析审计
     * @param updateWrapper:       更新Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    private void buildUpdateWrapper(FlowResolutionAudit flowResolutionAudit, LambdaUpdateWrapper<FlowResolutionAudit> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(FlowResolutionAudit::getId, flowResolutionAudit.getId());
    }

    /**
     * 修改模型转换
     *
     * @param flowResolutionAuditUpdateDto: Flow解析审计更新对象
     * @return FlowResolutionAudit
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    public FlowResolutionAudit convertUpdateFlowResolutionAuditModel(FlowResolutionAuditUpdateDTO flowResolutionAuditUpdateDto) {
        ArgumentAssert.notNull(flowResolutionAuditUpdateDto.getId(), "ID不能为空");
        return FlowResolutionAuditConvert.INSTANCE.convertFlowResolutionAudit(flowResolutionAuditUpdateDto);
    }

    /**
     * 删除
     *
     * @param id: id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-02 17:37:38
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return flowResolutionAuditRepository.removeById(id);
    }
}
