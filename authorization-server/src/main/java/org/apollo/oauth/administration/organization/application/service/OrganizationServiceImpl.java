package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.tree.TreeUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.access.application.service.ExtendedAttributeService;
import org.apollo.oauth.administration.access.domain.repository.executor.IRBACExecutor;
import org.apollo.oauth.administration.access.domain.repository.executor.RBACExecutorFactory;
import org.apollo.oauth.administration.identity.application.convert.UserConvert;
import org.apollo.oauth.administration.identity.application.model.UserVO;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.organization.application.convert.OrganizationConvert;
import org.apollo.oauth.administration.organization.application.model.OrganizationDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationSaveDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationTree;
import org.apollo.oauth.administration.organization.application.model.OrganizationUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationVO;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.Organization;
import org.apollo.oauth.administration.platform.domain.repository.DictRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.Dict;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.TemplateTypeEnum;
import org.apollo.oauth.administration.shared.infrastructure.utils.StreamUtils;
import org.apollo.protection.sdk.spring.ProtectedOperation;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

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
    private final UserRepository userRepository;
    private final UserRoleRelationRepository userRoleRelationRepository;
    private final DictRepository dictRepository;
    private final ExtendedAttributeService extendedAttributeService;
    private final RBACExecutorFactory rbacExecutorFactory;

    /**
     * 分页条件查询
     *
     * @param organizationDto: 组织DTO对象
     * @param page:            分页入参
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
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(TemplateTypeEnum.ORGANIZATION.getCode(), organizationDto.getConditionList());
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
     * @param organizationDto: 组织DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryPageCheck(OrganizationDTO organizationDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param organizationDto: 组织DTO对象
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
     * @param organization: 组织
     * @param queryWrapper: 查询Wrapper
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
     * @param organizationVoPage: 分页显示VO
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
     * @param page: 分页显示VO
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
     * @param organizationDto: 组织DTO对象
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
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(TemplateTypeEnum.ORGANIZATION.getCode(), organizationDto.getConditionList());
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
     * @param organizationDto: 组织DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryListCheck(OrganizationDTO organizationDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param organizationDto: 组织DTO对象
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
     * @param organization: 组织
     * @param queryWrapper: 查询Wrapper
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
     * @param organizationList: 组织列表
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
     * @param organizationVoList: 组织VO列表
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
     * @param id: id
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
     * @param organization: 组织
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
     * @param organizationVo: 组织VO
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
        boolean saved = organizationRepository.save(organization);
        if (saved) {
            extendedAttributeService.saveExtendedAttribute(TemplateTypeEnum.ORGANIZATION.getCode(), organization.getId(), organizationSaveDto);
        }
        return organization.getId();
    }

    /**
     * 保存检查
     *
     * @param organizationSaveDto: 组织保存Dto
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
        Dict dict = dictRepository.getOne(new LambdaQueryWrapper<Dict>()
                .eq(Dict::getDataType, "organizationType")
                .eq(Dict::getDataValue, organizationType));
        ArgumentAssert.notNull(dict, "组织类型不合法");
    }

    /**
     * 新增模型转换
     *
     * @param organizationSaveDto: 组织保存Dto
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
            extendedAttributeService.saveExtendedAttribute(TemplateTypeEnum.ORGANIZATION.getCode(), organization.getId(), organizationUpdateDto);
        }
        return organization.getId();
    }

    /**
     * 更新检查
     *
     * @param organizationUpdateDto: 组织更新对象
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
     * @param organization:  组织
     * @param updateWrapper: 更新Wrapper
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
     * @param organizationUpdateDto: 组织更新对象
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
     * @param id: id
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
        return TreeUtils.buildTree(organizationTreeList);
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
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(TemplateTypeEnum.ORGANIZATION.getCode(), organizationDto.getConditionList());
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
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(TemplateTypeEnum.ORGANIZATION.getCode(), organizationDto.getConditionList());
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
     * 组织用户查询。
     *
     * <p>返回对象按 USER 主体执行受保护字段投影：普通读取只回填 {@code masked_value}
     * （手机号、邮箱），不再把业务表 {@code adp:v1:} 密文当作安全值下发给调用方；
     * 缺失租户上下文时由 SDK fail-closed 抛错。</p>
     *
     * @param organizationDto 组织DTO对象
     * @return 用户安全投影列表
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER)
    public List<UserVO> organizationUserList(OrganizationDTO organizationDto) {
        List<String> organizationTypeList = Lists.newArrayList();
        // 聚合多类组织类型，防止出现一个有值一个无值的判断，统一组装list聚合查询
        if (CollectionUtils.isNotEmpty(organizationDto.getOrganizationTypeList())) {
            organizationTypeList.addAll(organizationDto.getOrganizationTypeList());
        }
        if (StringUtils.isNotEmpty(organizationDto.getOrganizationType())) {
            organizationTypeList.add(organizationDto.getOrganizationType());
        }
        LambdaQueryWrapper<Organization> organizationLambdaQueryWrapper = new LambdaQueryWrapper<>();
        // 后续仅用到组织 id，只查询 id 列以减少数据传输
        organizationLambdaQueryWrapper.select(Organization::getId);
        if (StringUtils.isNotEmpty(organizationDto.getLabel())) {
            organizationLambdaQueryWrapper.like(Organization::getLabel, organizationDto.getLabel());
        }
        if (CollectionUtils.isNotEmpty(organizationTypeList)) {
            organizationLambdaQueryWrapper.in(Organization::getOrganizationType, organizationTypeList);
        }
        if (ObjectUtils.isNotEmpty(organizationDto.getStatus())) {
            organizationLambdaQueryWrapper.eq(Organization::getStatus, organizationDto.getStatus());
        }
        if (CollectionUtils.isNotEmpty(organizationDto.getIdList())) {
            organizationLambdaQueryWrapper.in(Organization::getId, organizationDto.getIdList());
        }
        if (ObjectUtils.isNotEmpty(organizationDto.getId())) {
            organizationLambdaQueryWrapper.eq(Organization::getId, organizationDto.getId());
        }
        List<Organization> organizationList = organizationRepository.list(organizationLambdaQueryWrapper);
        if (CollectionUtils.isEmpty(organizationList)) {
            return Collections.emptyList();
        }
        List<Long> organizationIdList = organizationList.stream().map(Organization::getId).distinct().collect(Collectors.toList());
        // 合并「关联关系」与「直挂组织」两个用户来源，并按 id 去重
        List<User> relationUsers = userRoleRelationRepository.userListByOrganizationIdList(organizationIdList);
        List<User> directUsers = userRepository.listByOrganizationIdList(organizationIdList);
        List<User> finalUserList = Stream.concat(relationUsers.stream(), directUsers.stream())
                .filter(StreamUtils.distinctByKey(User::getId))
                .collect(Collectors.toList());
        List<UserVO> userVoList = UserConvert.INSTANCE.convertUserVoList(finalUserList);
        if (ObjectUtils.isNotEmpty(organizationDto.getRbacEnabled()) && organizationDto.getRbacEnabled()) {
            Map<String, List<UserVO>> grouped = userVoList.stream()
                    .filter(v -> StringUtils.isNotBlank(v.getRbacModel()))
                    .collect(Collectors.groupingBy(UserVO::getRbacModel));
            for (Map.Entry<String, List<UserVO>> entry : grouped.entrySet()) {
                IRBACExecutor executor;
                try {
                    RBACModelEnum modelEnum = RBACModelEnum.getByCode(entry.getKey());
                    if (modelEnum == null) {
                        continue;
                    }
                    executor = rbacExecutorFactory.getExecutor(modelEnum);
                } catch (Exception e) {
                    continue;
                }
                for (UserVO userVo : entry.getValue()) {
                    userVo.setRbacData(executor.getRbacData(userVo));
                }
            }
        }
        return userVoList;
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
