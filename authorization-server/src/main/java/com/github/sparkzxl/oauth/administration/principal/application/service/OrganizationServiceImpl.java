package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.tree.TreeUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.OrganizationConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.*;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationGroup;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.AttributeSubjectType;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * <p>
 * 组织 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrganizationServiceImpl implements OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationGroupRepository organizationGroupRepository;
    private final ExtendedAttributeService extendedAttributeService;
    private final PrincipalDefaultsService principalDefaultsService;

    /**
     * 分页条件查询
     *
     * @param organizationDto 组织DTO对象
     * @param page 分页入参
     * @return Page<OrganizationVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public Page<OrganizationVO> page(Page<Organization> page, OrganizationDTO organizationDto) {
        queryPageCheck(organizationDto);
        Organization organization = convertPageQueryOrganization(organizationDto);
        QueryWrapper<Organization> queryWrapper = new QueryWrapper<>();
        Set<Long> parentIdSet = Sets.newHashSet();
        if (CollectionUtils.isNotEmpty(organizationDto.getParentIdList())) {
            parentIdSet.addAll(organizationDto.getParentIdList());
        }
        if (ObjectUtils.isNotEmpty(organization.getParentId())) {
            parentIdSet.add(organization.getParentId());
        }
        if (ObjectUtils.isNotEmpty(organization.getStatus())) {
            queryWrapper.lambda().eq(Organization::getStatus, organization.getStatus());
        }
        if (CollectionUtils.isNotEmpty(parentIdSet)) {
            queryWrapper.lambda().in(Organization::getParentId, parentIdSet);
        }
        buildPageQueryWrapper(organization, queryWrapper);
        if (CollectionUtils.isNotEmpty(organizationDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(AttributeSubjectType.ORGANIZATION.getCode(), organizationDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(Organization::getId, ownerIdList);
            } else {
                return new Page<>(page.getCurrent(), page.getSize());
            }
        }
        Page<Organization> organizationPage = organizationRepository.page(page, queryWrapper);
        return enhancePageResult(convertOrganizationVoPage(organizationPage));
    }

    /**
     * 分页条件检查
     *
     * @param organizationDto 组织DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryPageCheck(OrganizationDTO organizationDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param organizationDto 组织DTO对象
     * @return Organization
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Organization convertPageQueryOrganization(OrganizationDTO organizationDto) {
        return OrganizationConvert.INSTANCE.convertOrganization(organizationDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param organization 组织
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildPageQueryWrapper(Organization organization, QueryWrapper<Organization> queryWrapper) {
        if (StringUtils.isNotEmpty(organization.getLabel())) {
            queryWrapper.lambda().like(Organization::getLabel, organization.getLabel());
        }
        if (StringUtils.isNotEmpty(organization.getOrganizationType())) {
            queryWrapper.lambda().eq(Organization::getOrganizationType, organization.getOrganizationType());
        }
        queryWrapper.lambda().orderByDesc(Organization::getCreatedAt);
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param organizationVoPage 分页显示VO
     * @return Page<Organization>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<OrganizationVO> enhancePageResult(Page<OrganizationVO> organizationVoPage) {
        return organizationVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<Organization>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<OrganizationVO> convertOrganizationVoPage(Page<Organization> page) {
        return OrganizationConvert.INSTANCE.convertOrganizationVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param organizationDto 组织DTO对象
     * @return List<OrganizationVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public List<OrganizationVO> list(OrganizationDTO organizationDto) {
        return findList(organizationDto, false);
    }

    /** 普通管理展示列表，数据库最多返回500条；完整集合仍使用原list契约。 */
    @Override
    public List<OrganizationVO> listForManagement(OrganizationDTO organizationDto) {
        // 管理端数据源始终确保默认主体数据存在，避免空租户下拉无选项
        principalDefaultsService.ensureDefaults();
        return findList(organizationDto, true);
    }

    private List<OrganizationVO> findList(OrganizationDTO organizationDto, boolean managementList) {
        if (CollectionUtils.isNotEmpty(organizationDto.getIdList())) {
            List<Organization> organizationList = managementList
                    ? organizationRepository.list(new QueryWrapper<Organization>().in("id", organizationDto.getIdList())
                            .last(QueryLimiter.listLimitSql()))
                    : organizationRepository.listByIds(organizationDto.getIdList());
            List<OrganizationVO> organizationVoList = convertOrganizationVoList(organizationList);
            return enhanceListResult(organizationVoList);
        }
        if (ObjectUtils.isNotEmpty(organizationDto.getId())) {
            Organization organization = organizationRepository.getById(organizationDto.getId());
            List<Organization> organizationList = Lists.newArrayList();
            if (ObjectUtils.isNotEmpty(organization)) {
                organizationList.add(organization);
            }
            List<OrganizationVO> organizationVoList = convertOrganizationVoList(organizationList);
            return enhanceListResult(organizationVoList);
        }
        queryListCheck(organizationDto);
        Organization organization = convertOrganizationListQuery(organizationDto);
        QueryWrapper<Organization> queryWrapper = new QueryWrapper<>();
        Set<Long> parentIdSet = Sets.newHashSet();
        if (CollectionUtils.isNotEmpty(organizationDto.getParentIdList())) {
            parentIdSet.addAll(organizationDto.getParentIdList());
        }
        if (ObjectUtils.isNotEmpty(organization.getParentId())) {
            parentIdSet.add(organization.getParentId());
        }
        if (CollectionUtils.isNotEmpty(parentIdSet)) {
            queryWrapper.lambda().in(Organization::getParentId, parentIdSet);
        }
        if (ObjectUtils.isNotEmpty(organizationDto.getQueryDate())) {
            queryWrapper.lambda().ge(Organization::getCreatedAt, organizationDto.getQueryDate().atStartOfDay());
            queryWrapper.lambda().le(Organization::getCreatedAt, organizationDto.getQueryDate().atTime(23, 59, 59));
        }
        buildListQueryWrapper(organization, queryWrapper);
        if (CollectionUtils.isNotEmpty(organizationDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(AttributeSubjectType.ORGANIZATION.getCode(), organizationDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(Organization::getId, ownerIdList);
            } else {
                return Collections.emptyList();
            }
        }
        if (managementList) {
            queryWrapper.last(QueryLimiter.listLimitSql());
        }
        List<Organization> organizationList = organizationRepository.list(queryWrapper);
        List<OrganizationVO> organizationVoList = convertOrganizationVoList(organizationList);
        return enhanceListResult(organizationVoList);
    }

    /**
     * 集合条件检查
     *
     * @param organizationDto 组织DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryListCheck(OrganizationDTO organizationDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param organizationDto 组织DTO对象
     * @return Page<Organization>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Organization convertOrganizationListQuery(OrganizationDTO organizationDto) {
        return OrganizationConvert.INSTANCE.convertOrganization(organizationDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param organization 组织
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildListQueryWrapper(Organization organization, QueryWrapper<Organization> queryWrapper) {
        queryWrapper.lambda().eq(StringUtils.isNotEmpty(organization.getOrganizationType()), Organization::getOrganizationType, organization.getOrganizationType());
        queryWrapper.lambda().like(StringUtils.isNotEmpty(organization.getLabel()), Organization::getLabel, organization.getLabel());
        queryWrapper.lambda().eq(ObjectUtils.isNotEmpty(organization.getStatus()), Organization::getStatus, organization.getStatus());

    }

    /**
     * 列表显示模型转换
     *
     * @param organizationList 组织列表
     * @return List<OrganizationVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public List<OrganizationVO> convertOrganizationVoList(List<Organization> organizationList) {
        return OrganizationConvert.INSTANCE.convertOrganizationVoList(organizationList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param organizationVoList 组织VO列表
     * @return List<Organization>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private List<OrganizationVO> enhanceListResult(List<OrganizationVO> organizationVoList) {
        if (CollectionUtils.isNotEmpty(organizationVoList)) {
            List<Long> parentIdList = organizationVoList.stream().map(OrganizationVO::getParentId).distinct().collect(Collectors.toList());
            List<Organization> organizationList = organizationRepository.listByIds(parentIdList);
            Map<Long, String> organizationMap = organizationList.stream().collect(Collectors.toMap(Organization::getId, Organization::getLabel));
            organizationVoList.forEach(organizationVo ->
                    organizationVo.setParentName(organizationMap.get(organizationVo.getParentId())));
        }
        return organizationVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return OrganizationVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public OrganizationVO getById(Long id) {
        Organization organization = organizationRepository.getByIdCache(id);
        OrganizationVO organizationVo = convertOrganizationVo(organization);
        return enhanceResult(organizationVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param organization 组织
     * @return OrganizationVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private OrganizationVO convertOrganizationVo(Organization organization) {
        return OrganizationConvert.INSTANCE.convertOrganizationVo(organization);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param organizationVo 组织VO
     * @return Organization
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private OrganizationVO enhanceResult(OrganizationVO organizationVo) {
        if (ObjectUtils.isEmpty(organizationVo)) {
            return organizationVo;
        }
        Organization organization = organizationRepository.getByIdCache(organizationVo.getParentId());
        if (ObjectUtils.isNotEmpty(organization)) {
            organizationVo.setParentName(organization.getLabel());
        }
        return organizationVo;
    }

    /**
     * 新增组织
     *
     * @param organizationSaveDto 组织新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long save(OrganizationSaveDTO organizationSaveDto) {
        saveCheck(organizationSaveDto);
        Organization organization = convertOrganizationSaveModel(organizationSaveDto);
        if (organization.getSort() == null) {
            // sort 列 NOT NULL 且无默认值，未传时补 0，避免插入直接落到数据库异常
            organization.setSort(0);
        }
        boolean saved = organizationRepository.save(organization);
        if (saved) {
            extendedAttributeService.saveExtendedAttribute(AttributeSubjectType.ORGANIZATION.getCode(), organization.getId(), organizationSaveDto);
        }
        return organization.getId();
    }

    /**
     * 保存检查
     *
     * @param organizationSaveDto 组织保存Dto
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void saveCheck(OrganizationSaveDTO organizationSaveDto) {
        Boolean checkLabel = ObjectUtils.isEmpty(organizationSaveDto.getCheckLabel()) ? Boolean.TRUE : organizationSaveDto.getCheckLabel();
        if (Boolean.TRUE.equals(checkLabel)) {
            long count = organizationRepository.count(new LambdaQueryWrapper<Organization>()
                    .eq(Organization::getOrganizationType, organizationSaveDto.getOrganizationType())
                    .eq(Organization::getLabel, organizationSaveDto.getLabel()));
            ArgumentAssert.isTrue(count == 0, "组织名称已存在");
        }
        organizationSaveDto.setId(null);
        String organizationType = organizationSaveDto.getOrganizationType();
        long count = organizationGroupRepository.count(new LambdaQueryWrapper<OrganizationGroup>()
                .eq(OrganizationGroup::getCode, organizationType)
                .eq(OrganizationGroup::getStatus, Boolean.TRUE));
        ArgumentAssert.isTrue(count > 0, "组织类型不合法");
    }

    /**
     * 新增模型转换
     *
     * @param organizationSaveDto 组织保存Dto
     * @return Organization
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Organization convertOrganizationSaveModel(OrganizationSaveDTO organizationSaveDto) {
        return OrganizationConvert.INSTANCE.convertOrganization(organizationSaveDto);
    }

    /**
     * 修改组织
     *
     * @param organizationUpdateDto 组织修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long updateById(OrganizationUpdateDTO organizationUpdateDto) {
        updateCheck(organizationUpdateDto);
        Organization organization = convertUpdateOrganizationModel(organizationUpdateDto);
        LambdaUpdateWrapper<Organization> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(organization, lambdaUpdateWrapper);
        boolean updated = organizationRepository.updateEntityById(organization);
        if (updated) {
            extendedAttributeService.updateExtendedAttribute(AttributeSubjectType.ORGANIZATION.getCode(), organization.getId(), organizationUpdateDto);
        }
        return organization.getId();
    }

    /**
     * 更新检查
     *
     * @param organizationUpdateDto 组织更新对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void updateCheck(OrganizationUpdateDTO organizationUpdateDto) {
        ArgumentAssert.notNull(organizationUpdateDto.getId(), "组织ID不能为空");
        Boolean checkLabel = ObjectUtils.isEmpty(organizationUpdateDto.getCheckLabel()) ? Boolean.TRUE : organizationUpdateDto.getCheckLabel();
        if (Boolean.TRUE.equals(checkLabel)) {
            long count = organizationRepository.count(new LambdaQueryWrapper<Organization>()
                    .eq(Organization::getOrganizationType, organizationUpdateDto.getOrganizationType())
                    .eq(Organization::getLabel, organizationUpdateDto.getLabel())
                    .ne(Organization::getId, organizationUpdateDto.getId()));
            ArgumentAssert.isTrue(count == 0, "组织名称已存在");
        }
    }

    /**
     * 构建修改条件
     *
     * @param organization 组织
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildUpdateWrapper(Organization organization, LambdaUpdateWrapper<Organization> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(Organization::getId, organization.getId());
    }

    /**
     * 修改模型转换
     *
     * @param organizationUpdateDto 组织更新对象
     * @return Organization
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public Organization convertUpdateOrganizationModel(OrganizationUpdateDTO organizationUpdateDto) {
        ArgumentAssert.notNull(organizationUpdateDto.getId(), "ID不能为空");
        return OrganizationConvert.INSTANCE.convertOrganization(organizationUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return organizationRepository.deleteOrganization(id);
    }

    /**
     * 批量删除
     *
     * @param deleteDto 删除入参
     * @return boolean
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteBatchByIds(DeleteDTO<Long> deleteDto) {
        ArgumentAssert.notNull(deleteDto.getIds(), "id集合不能为空");
        return organizationRepository.deleteBatchOrganization(deleteDto.getIds());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationTree> findOrganizationTree(OrganizationDTO organizationDto) {
        LambdaQueryWrapper<Organization> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.likeRight(StringUtils.isNotEmpty(organizationDto.getLabel()), Organization::getLabel, organizationDto.getLabel())
                .eq(ObjectUtils.isNotEmpty(organizationDto.getStatus()), Organization::getStatus, organizationDto.getStatus())
                .eq(StringUtils.isNotEmpty(organizationDto.getOrganizationType()), Organization::getOrganizationType,
                        organizationDto.getOrganizationType())
                .eq(ObjectUtils.isNotEmpty(organizationDto.getParentId()), Organization::getParentId, organizationDto.getParentId());
        List<Organization> organizationList = organizationRepository.list(lambdaQueryWrapper);
        List<OrganizationTree> organizationTreeList = OrganizationConvert.INSTANCE.convertOrganizationTreeList(organizationList);
        List<OrganizationTree> treeList = TreeUtils.buildTree(organizationTreeList);
        attachOrganizationAttributeValues(treeList);
        return treeList;
    }

    /**
     * 为组织树批量聚合扩展属性取值；单次属性查询，避免逐节点往返。
     *
     * @param treeList 组织树列表参数
     * @author zhouxinlei
     * @since 2026-11-22
     */
    private void attachOrganizationAttributeValues(List<OrganizationTree> treeList) {
        List<Long> organizationIdList = new ArrayList<>();
        collectOrganizationIds(treeList, organizationIdList);
        if (CollectionUtils.isEmpty(organizationIdList)) {
            return;
        }
        Map<Long, Map<String, Object>> attributeValues =
                extendedAttributeService.loadAttributeValues(AttributeSubjectType.ORGANIZATION.getCode(), organizationIdList);
        fillOrganizationAttributeValues(treeList, attributeValues);
    }

    private void collectOrganizationIds(List<OrganizationTree> nodes, List<Long> organizationIdList) {
        if (CollectionUtils.isEmpty(nodes)) {
            return;
        }
        for (OrganizationTree node : nodes) {
            organizationIdList.add(node.getId());
            collectOrganizationIds(node.getChildren(), organizationIdList);
        }
    }

    private void fillOrganizationAttributeValues(List<OrganizationTree> nodes, Map<Long, Map<String, Object>> attributeValues) {
        if (CollectionUtils.isEmpty(nodes)) {
            return;
        }
        for (OrganizationTree node : nodes) {
            node.setCustomData(new LinkedHashMap<>(attributeValues.getOrDefault(node.getId(), Collections.emptyMap())));
            fillOrganizationAttributeValues(node.getChildren(), attributeValues);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationTree> findOrganizationFullTree(String organizationType) {
        List<Organization> organizationList = Lists.newArrayList();
        Organization organization = new Organization();
        organization.setId(0L);
        organization.setLabel("全部");
        organization.setSort(1);
        organization.setParentId(-1L);
        organization.setStatus(Boolean.TRUE);
        organizationList.add(organization);
        LambdaQueryWrapper<Organization> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(StringUtils.isNotEmpty(organizationType), Organization::getOrganizationType, organizationType);
        List<Organization> orgList = organizationRepository.list(lambdaQueryWrapper);
        organizationList.addAll(orgList);
        List<OrganizationTree> organizationTreeList = OrganizationConvert.INSTANCE.convertOrganizationTreeList(organizationList);
        return TreeUtils.buildTree(organizationTreeList);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long count(OrganizationDTO organizationDto) {
        if (CollectionUtils.isNotEmpty(organizationDto.getIdList())) {
            return organizationRepository.count(new LambdaQueryWrapper<Organization>().in(Organization::getId, organizationDto.getIdList()));
        }
        if (ObjectUtils.isNotEmpty(organizationDto.getId())) {
            Organization organization = organizationRepository.getById(organizationDto.getId());
            if (ObjectUtils.isNotEmpty(organization)) {
                return 1L;
            }
            return 0L;
        }
        queryListCheck(organizationDto);
        Organization organization = convertOrganizationListQuery(organizationDto);
        QueryWrapper<Organization> queryWrapper = new QueryWrapper<>();
        Set<Long> parentIdSet = Sets.newHashSet();
        if (CollectionUtils.isNotEmpty(organizationDto.getParentIdList())) {
            parentIdSet.addAll(organizationDto.getParentIdList());
        }
        if (ObjectUtils.isNotEmpty(organization.getParentId())) {
            parentIdSet.add(organization.getParentId());
        }
        if (CollectionUtils.isNotEmpty(parentIdSet)) {
            queryWrapper.lambda().in(Organization::getParentId, parentIdSet);
        }
        buildListQueryWrapper(organization, queryWrapper);
        if (CollectionUtils.isNotEmpty(organizationDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(AttributeSubjectType.ORGANIZATION.getCode(), organizationDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(Organization::getId, ownerIdList);
            } else {
                return 0L;
            }
        }
        return organizationRepository.count(queryWrapper);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationVO getByParam(OrganizationDTO organizationDto) {
        Organization organization = convertOrganizationListQuery(organizationDto);
        QueryWrapper<Organization> queryWrapper = new QueryWrapper<>(organization);
        buildListQueryWrapper(organization, queryWrapper);
        if (CollectionUtils.isNotEmpty(organizationDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(AttributeSubjectType.ORGANIZATION.getCode(), organizationDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(Organization::getId, ownerIdList);
            } else {
                return null;
            }
        }
        queryWrapper.lambda().orderByAsc(Organization::getId).last("limit 1");
        Organization repositoryOne = organizationRepository.getOne(queryWrapper);
        return enhanceResult(OrganizationConvert.INSTANCE.convertOrganizationVo(repositoryOne));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationVO> organizationRecursiveList(OrganizationDTO organizationDto) {
        List<Organization> organizationList = Lists.newArrayList();
        Organization organization = organizationRepository.getByIdCache(organizationDto.getId());
        int targetDeepPath = ObjectUtils.isNotEmpty(organizationDto.getDeepPath()) ?
                organizationDto.getDeepPath() : 0;
        if (ObjectUtils.isNotEmpty(organization)) {
            organizationList.add(organization);
            getChildList(organizationList, organization, targetDeepPath, 0);
        }
        return OrganizationConvert.INSTANCE.convertOrganizationVoList(organizationList);
    }

    // 移除AtomicInteger，改用int参数传递当前深度
    private void getChildList(List<Organization> organizationList, Organization parent,
                              int targetDeepPath, int currentDepth) {
        // 子节点的深度为当前深度+1
        int childDepth = currentDepth + 1;

        // 若子节点深度超过目标深度，直接返回
        if (childDepth > targetDeepPath) {
            return;
        }

        // 查询子节点（保持原逻辑）
        LambdaQueryWrapper<Organization> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Organization::getParentId, parent.getId());
        queryWrapper.eq(Organization::getOrganizationType, parent.getOrganizationType());
        List<Organization> childList = organizationRepository.list(queryWrapper);

        if (CollectionUtils.isNotEmpty(childList)) {
            organizationList.addAll(childList);
            // 若未达目标深度，继续递归（传递子节点深度）
            if (childDepth < targetDeepPath) {
                for (Organization child : childList) {
                    getChildList(organizationList, child, targetDeepPath, childDepth);
                }
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findAllParentIdListWithZero(Long id) {
        List<Long> idList = Lists.newArrayList(loadAllParentIdList(id));
        idList.add(0L);
        return idList;
    }

    /**
     * 获取指定节点的所有父级ID列表（包含自身）
     *
     * @param id 起始节点ID
     * @return 父级ID列表，按从下往上的顺序排列
     */
    public List<Long> loadAllParentIdList(Long id) {
        Set<Long> idSet = new LinkedHashSet<>();
        Long currentId = id;
        // 记录已处理的ID，防止循环引用导致无限循环
        Set<Long> processedIds = new HashSet<>();
        while (currentId != null && currentId != 0L) {
            if (processedIds.contains(currentId)) {
                log.error("发现组织层级循环引用，ID: {}", currentId);
                break;
            }
            processedIds.add(currentId);
            Organization organization = organizationRepository.getByIdCache(currentId);
            ArgumentAssert.notNull(organization, "Invalid organization ID:[{}] ", currentId);
            idSet.add(organization.getId());
            currentId = organization.getParentId();
        }
        return new ArrayList<>(idSet);
    }
}
