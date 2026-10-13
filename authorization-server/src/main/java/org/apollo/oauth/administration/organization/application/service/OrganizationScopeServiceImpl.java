package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.google.common.collect.Lists;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.organization.application.convert.OrganizationConvert;
import org.apollo.oauth.administration.organization.application.convert.OrganizationScopeConvert;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeSaveDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeVO;
import org.apollo.oauth.administration.organization.application.service.OrganizationScopeService;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationRepository;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationScopeRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.Organization;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationScope;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 组织范围 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-09-16
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrganizationScopeServiceImpl implements OrganizationScopeService {

    private final OrganizationScopeRepository organizationScopeRepository;
    private final OrganizationRepository organizationRepository;

    /**
     * 分页条件查询
     *
     * @param organizationScopeDto: 组织范围DTO对象
     * @param page:                 分页入参
     * @return Page<OrganizationScopeVO>
     * @author zhouxinlei
     * @since 2025-09-16
     */
    @Override
    public Page<OrganizationScopeVO> page(Page<OrganizationScope> page, OrganizationScopeDTO organizationScopeDto) {
        queryPageCheck(organizationScopeDto);
        OrganizationScope organizationScope = convertPageQueryOrganizationScope(organizationScopeDto);
        QueryWrapper<OrganizationScope> queryWrapper = new QueryWrapper<>(organizationScope);
        buildPageQueryWrapper(organizationScope, queryWrapper);
        Page<OrganizationScope> organizationScopePage = organizationScopeRepository.page(page, queryWrapper);
        Boolean associatedData = organizationScopeDto.getAssociatedData();
        return enhancePageResult(associatedData, convertorganizationScopeVoPage(organizationScopePage));
    }

    /**
     * 分页条件检查
     *
     * @param organizationScopeDto: 组织范围DTO对象
     * @author zhouxinlei
     * @since 2025-09-16
     */
    private void queryPageCheck(OrganizationScopeDTO organizationScopeDto) {
        ArgumentAssert.notNull(organizationScopeDto.getOrganizationId(), "组织范围查询，组织ID不能为空");
    }

    /**
     * 分页查询模型转换
     *
     * @param organizationScopeDto: 组织范围DTO对象
     * @return OrganizationScope
     * @author zhouxinlei
     * @since 2025-09-16
     */
    private OrganizationScope convertPageQueryOrganizationScope(OrganizationScopeDTO organizationScopeDto) {
        return OrganizationScopeConvert.INSTANCE.convertOrganizationScope(organizationScopeDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param organizationScope: 组织范围
     * @param queryWrapper:      查询Wrapper
     * @author zhouxinlei
     * @since 2025-09-16
     */
    private void buildPageQueryWrapper(OrganizationScope organizationScope, QueryWrapper<OrganizationScope> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param organizationScopeVoPage: 分页显示VO
     * @return Page<OrganizationScope>
     * @author zhouxinlei
     * @since 2025-09-16
     */
    private Page<OrganizationScopeVO> enhancePageResult(Boolean associatedData, Page<OrganizationScopeVO> organizationScopeVoPage) {
        if (CollectionUtils.isEmpty(organizationScopeVoPage.getRecords())) {
            return organizationScopeVoPage;
        }
        if (ObjectUtils.isNotEmpty(associatedData) && associatedData) {
            List<Long> scopeIdList = organizationScopeVoPage.getRecords().stream().map(OrganizationScopeVO::getScopeId).distinct().collect(Collectors.toList());
            List<Organization> organizationList = organizationRepository.listByIds(scopeIdList);
            Map<Long, Organization> organizationMap = organizationList.stream().collect(Collectors.toMap((Organization::getId), Function.identity(), (k1, k2) -> k2));
            organizationScopeVoPage.getRecords().forEach(organizationScopeVo -> {
                Organization organization = organizationMap.get(organizationScopeVo.getScopeId());
                organizationScopeVo.setOrganization(OrganizationConvert.INSTANCE.convertOrganizationVo(organization));
            });
        }
        return organizationScopeVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<OrganizationScope>
     * @author zhouxinlei
     * @since 2025-09-16
     */
    private Page<OrganizationScopeVO> convertorganizationScopeVoPage(Page<OrganizationScope> page) {
        return OrganizationScopeConvert.INSTANCE.convertorganizationScopeVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param organizationScopeDto: 组织范围DTO对象
     * @return List<OrganizationScopeVO>
     * @author zhouxinlei
     * @since 2025-09-16
     */
    @Override
    public List<OrganizationScopeVO> list(OrganizationScopeDTO organizationScopeDto) {
        queryListCheck(organizationScopeDto);
        OrganizationScope organizationScope = convertOrganizationScopeListQuery(organizationScopeDto);
        QueryWrapper<OrganizationScope> queryWrapper = new QueryWrapper<>();
        List<Long> organizationIdList = Lists.newArrayList();
        if (ObjectUtils.isNotEmpty(organizationScopeDto.getOrganizationId())) {
            organizationIdList.add(organizationScopeDto.getOrganizationId());
        }
        if (CollectionUtils.isNotEmpty(organizationScopeDto.getOrganizationIdList())) {
            organizationIdList.addAll(organizationScopeDto.getOrganizationIdList());
        }
        ArgumentAssert.notNull(organizationIdList, "组织范围查询，组织ID不能为空");
        queryWrapper.lambda().in(OrganizationScope::getOrganizationId, organizationIdList);
        queryWrapper.lambda().eq(ObjectUtils.isNotEmpty(organizationScopeDto.getScopeId()), OrganizationScope::getScopeId, organizationScopeDto.getScopeId());
        queryWrapper.lambda().eq(StringUtils.isNotBlank(organizationScopeDto.getScopeType()), OrganizationScope::getScopeType, organizationScopeDto.getScopeType());
        buildListQueryWrapper(organizationScope, queryWrapper);
        List<OrganizationScope> organizationScopeList = organizationScopeRepository.list(queryWrapper);
        List<OrganizationScopeVO> organizationScopeVoList = convertOrganizationScopeVoList(organizationScopeList);
        Boolean associatedData = organizationScopeDto.getAssociatedData();
        return enhanceListResult(associatedData, organizationScopeVoList);
    }

    /**
     * 集合条件检查
     *
     * @param organizationScopeDto: 组织范围DTO对象
     * @author zhouxinlei
     * @since 2025-09-16
     */
    private void queryListCheck(OrganizationScopeDTO organizationScopeDto) {
    }

    /**
     * 列表查询模型转换
     *
     * @param organizationScopeDto: 组织范围DTO对象
     * @return Page<OrganizationScope>
     * @author zhouxinlei
     * @since 2025-09-16
     */
    private OrganizationScope convertOrganizationScopeListQuery(OrganizationScopeDTO organizationScopeDto) {
        return OrganizationScopeConvert.INSTANCE.convertOrganizationScope(organizationScopeDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param organizationScope: 组织范围
     * @param queryWrapper:      查询Wrapper
     * @author zhouxinlei
     * @since 2025-09-16
     */
    private void buildListQueryWrapper(OrganizationScope organizationScope, QueryWrapper<OrganizationScope> queryWrapper) {
    }

    /**
     * 列表显示模型转换
     *
     * @param organizationScopeList: 组织范围列表
     * @return List<OrganizationScopeVO>
     * @author zhouxinlei
     * @since 2025-09-16
     */
    public List<OrganizationScopeVO> convertOrganizationScopeVoList(List<OrganizationScope> organizationScopeList) {
        return OrganizationScopeConvert.INSTANCE.convertOrganizationScopeVoList(organizationScopeList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param organizationScopeVoList: 组织范围VO列表
     * @return List<OrganizationScope>
     * @author zhouxinlei
     * @since 2025-09-16
     */
    private List<OrganizationScopeVO> enhanceListResult(Boolean associatedData, List<OrganizationScopeVO> organizationScopeVoList) {
        if (CollectionUtils.isEmpty(organizationScopeVoList)) {
            return organizationScopeVoList;
        }
        if (ObjectUtils.isNotEmpty(associatedData) && associatedData) {
            List<Long> scopeIdList = organizationScopeVoList.stream().map(OrganizationScopeVO::getScopeId).distinct().collect(Collectors.toList());
            List<Organization> organizationList = organizationRepository.listByIds(scopeIdList);
            Map<Long, Organization> organizationMap = organizationList.stream().collect(Collectors.toMap((Organization::getId), Function.identity(), (k1, k2) -> k2));
            organizationScopeVoList.forEach(organizationScopeVo -> {
                Organization organization = organizationMap.get(organizationScopeVo.getScopeId());
                organizationScopeVo.setOrganization(OrganizationConvert.INSTANCE.convertOrganizationVo(organization));
            });
        }
        return organizationScopeVoList;
    }

    /**
     * 新增组织范围
     *
     * @param organizationScopeSaveDto 组织范围新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2025-09-16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(OrganizationScopeSaveDTO organizationScopeSaveDto) {
        saveCheck(organizationScopeSaveDto);
        List<Long> scopeIds = organizationScopeSaveDto.getScopeIds();
        List<OrganizationScope> organizationScopeList = Lists.newArrayList();
        for (Long scopeId : scopeIds) {
            OrganizationScope organizationScope = new OrganizationScope();
            organizationScope.setOrganizationId(organizationScopeSaveDto.getOrganizationId());
            organizationScope.setScopeId(scopeId);
            organizationScope.setScopeType(organizationScopeSaveDto.getScopeType());
            organizationScopeList.add(organizationScope);
        }
        return organizationScopeRepository.saveBatch(organizationScopeList);
    }

    /**
     * 保存检查
     *
     * @param organizationScopeSaveDto: 组织范围保存Dto
     * @author zhouxinlei
     * @since 2025-09-16
     */
    private void saveCheck(OrganizationScopeSaveDTO organizationScopeSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param organizationScopeSaveDto: 组织范围保存Dto
     * @return OrganizationScope
     * @author zhouxinlei
     * @since 2025-09-16
     */
    private OrganizationScope convertOrganizationScopeSaveModel(OrganizationScopeSaveDTO organizationScopeSaveDto) {
        return OrganizationScopeConvert.INSTANCE.convertOrganizationScope(organizationScopeSaveDto);
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteById(Long id) {
        return organizationScopeRepository.removeById(id);
    }
}
