package com.github.sparkzxl.oauth.administration.principal.application.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.RoleConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleAuthorityRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleGroup;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAttribute;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAuthority;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.AttributeSubjectType;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 角色信息 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;
    private final RoleGroupRepository roleGroupRepository;
    private final ExtendedAttributeService extendedAttributeService;
    private final RoleAttributeRepository roleAttributeRepository;
    private final RoleAuthorityRepository roleAuthorityRepository;
    private final UserRoleRelationRepository userRoleRelationRepository;
    private final PrincipalDefaultsService principalDefaultsService;

    /**
     * 分页条件查询
     *
     * @param roleDto 角色信息DTO对象
     * @param page 分页入参
     * @return Page<RoleVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public Page<RoleVO> page(Page<Role> page, RoleDTO roleDto) {
        queryPageCheck(roleDto);
        Role role = convertPageQueryRole(roleDto);
        QueryWrapper<Role> queryWrapper = new QueryWrapper<>();
        buildPageQueryWrapper(role, queryWrapper);
        if (CollectionUtils.isNotEmpty(roleDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(AttributeSubjectType.ROLE.getCode(), roleDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(Role::getId, ownerIdList);
            } else {
                return new Page<>(page.getCurrent(), page.getSize());
            }
        }
        Page<Role> rolePage = roleRepository.page(page, queryWrapper);
        return enhancePageResult(convertRoleVoPage(rolePage));
    }

    /**
     * 分页条件检查
     *
     * @param roleDto 角色信息DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryPageCheck(RoleDTO roleDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param roleDto 角色信息DTO对象
     * @return Role
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Role convertPageQueryRole(RoleDTO roleDto) {
        return RoleConvert.INSTANCE.convertRole(roleDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param role 角色信息
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildPageQueryWrapper(Role role, QueryWrapper<Role> queryWrapper) {
        queryWrapper.lambda().eq(StringUtils.isNotEmpty(role.getType()), Role::getType, role.getType());
        queryWrapper.lambda().like(StringUtils.isNotEmpty(role.getName()), Role::getName, role.getName());
        queryWrapper.lambda().eq(StringUtils.isNotEmpty(role.getCode()), Role::getCode, role.getCode());
        queryWrapper.lambda().eq(ObjectUtils.isNotEmpty(role.getStatus()), Role::getStatus, role.getStatus());
        queryWrapper.lambda().orderByDesc(Role::getCreatedAt);
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param roleVoPage 分页显示VO
     * @return Page<Role>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<RoleVO> enhancePageResult(Page<RoleVO> roleVoPage) {
        if (CollectionUtils.isNotEmpty(roleVoPage.getRecords())) {
            List<Long> roleIdList = roleVoPage.getRecords().stream().map(RoleVO::getId).collect(Collectors.toList());
            List<UserRoleRelation> userRoleRelationList = userRoleRelationRepository.list(new LambdaQueryWrapper<UserRoleRelation>()
                    .eq(UserRoleRelation::getRelationType, RelationTypeEnum.ROLE.getCode())
                    .in(UserRoleRelation::getRelationId, roleIdList));
            Map<Long, Integer> roleUserCountMap = userRoleRelationList.stream()
                    .collect(Collectors.groupingBy((x) -> Long.valueOf(x.getRelationId()),
                            Collectors.collectingAndThen(
                                    Collectors.mapping(
                                            UserRoleRelation::getUserId,
                                            Collectors.toSet()
                                    ),
                                    Set::size
                            )
                    ));
            Map<Long, Map<String, Object>> attributeValues =
                    extendedAttributeService.loadAttributeValues(AttributeSubjectType.ROLE.getCode(), roleIdList);
            roleVoPage.getRecords().forEach(roleVo -> {
                Long roleId = roleVo.getId();
                int userCount = roleUserCountMap.getOrDefault(roleId, 0);
                roleVo.setMembers(userCount);
                roleVo.setCustomData(attributeValues.getOrDefault(roleId, Collections.emptyMap()));
            });
        }
        return roleVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<Role>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<RoleVO> convertRoleVoPage(Page<Role> page) {
        return RoleConvert.INSTANCE.convertRoleVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param roleDto 角色信息DTO对象
     * @return List<RoleVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public List<RoleVO> list(RoleDTO roleDto) {
        return findList(roleDto, false);
    }

    /** 普通管理展示列表，数据库最多返回500条；完整集合仍使用原list契约。 */
    @Override
    public List<RoleVO> listForManagement(RoleDTO roleDto) {
        // 管理端数据源始终确保默认主体数据存在，避免空租户下拉无选项
        principalDefaultsService.ensureDefaults();
        return findList(roleDto, true);
    }

    private List<RoleVO> findList(RoleDTO roleDto, boolean managementList) {
        queryListCheck(roleDto);
        Role role = convertRoleListQuery(roleDto);
        QueryWrapper<Role> queryWrapper = new QueryWrapper<>(role);
        buildListQueryWrapper(role, queryWrapper);
        if (CollectionUtils.isNotEmpty(roleDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(AttributeSubjectType.ROLE.getCode(), roleDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(Role::getId, ownerIdList);
            } else {
                return Collections.emptyList();
            }
        }
        if (managementList) {
            queryWrapper.last(QueryLimiter.listLimitSql());
        }
        List<Role> roleList = roleRepository.list(queryWrapper);
        List<RoleVO> roleVoList = convertRoleVoList(roleList);
        return enhanceListResult(roleVoList);
    }

    /**
     * 集合条件检查
     *
     * @param roleDto 角色信息DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryListCheck(RoleDTO roleDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param roleDto 角色信息DTO对象
     * @return Page<Role>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Role convertRoleListQuery(RoleDTO roleDto) {
        return RoleConvert.INSTANCE.convertRole(roleDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param role 角色信息
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildListQueryWrapper(Role role, QueryWrapper<Role> queryWrapper) {
        queryWrapper.lambda().like(StringUtils.isNotEmpty(role.getName()), Role::getName, role.getName());
        queryWrapper.lambda().eq(StringUtils.isNotEmpty(role.getCode()), Role::getCode, role.getCode());
        queryWrapper.lambda().eq(ObjectUtils.isNotEmpty(role.getStatus()), Role::getStatus, role.getStatus());
    }

    /**
     * 列表显示模型转换
     *
     * @param roleList 角色信息列表
     * @return List<RoleVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public List<RoleVO> convertRoleVoList(List<Role> roleList) {
        return RoleConvert.INSTANCE.convertRoleVoList(roleList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param roleVoList 角色信息VO列表
     * @return List<Role>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private List<RoleVO> enhanceListResult(List<RoleVO> roleVoList) {
        if (CollectionUtils.isEmpty(roleVoList)) {
            return roleVoList;
        }
        List<Long> roleIdList = roleVoList.stream().map(RoleVO::getId).collect(Collectors.toList());
        List<UserRoleRelation> userRoleRelationList = userRoleRelationRepository.list(new LambdaQueryWrapper<UserRoleRelation>()
                .eq(UserRoleRelation::getRelationType, RelationTypeEnum.ROLE.getCode())
                .in(UserRoleRelation::getRelationId, roleIdList));
        Map<Long, Integer> roleUserCountMap = userRoleRelationList.stream()
                .collect(Collectors.groupingBy((x) -> Long.valueOf(x.getRelationId()),
                        Collectors.collectingAndThen(
                                Collectors.mapping(
                                        UserRoleRelation::getUserId,
                                        Collectors.toSet()
                                ),
                                Set::size
                        )
                ));
        roleVoList.forEach(roleVo -> {
            Long roleId = roleVo.getId();
            roleVo.setMembers(roleUserCountMap.getOrDefault(roleId, 0));
        });
        return roleVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return RoleVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public RoleVO getById(Long id) {
        Role role = roleRepository.getByIdCache(id);
        RoleVO roleVO = convertRoleVo(role);
        return enhanceResult(roleVO);
    }

    /**
     * 详情显示模型转换
     *
     * @param role 角色信息
     * @return RoleVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private RoleVO convertRoleVo(Role role) {
        return RoleConvert.INSTANCE.convertRoleVo(role);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param roleVO 角色信息VO
     * @return Role
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private RoleVO enhanceResult(RoleVO roleVO) {
        return roleVO;
    }

    /**
     * 新增角色信息
     *
     * @param roleSaveDto 角色信息新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long save(RoleSaveDTO roleSaveDto) {
        saveCheck(roleSaveDto);
        Role role = convertRoleSaveModel(roleSaveDto);
        boolean saved = roleRepository.save(role);
        if (saved) {
            extendedAttributeService.saveExtendedAttribute(AttributeSubjectType.ROLE.getCode(), role.getId(), roleSaveDto);
        }
        return role.getId();
    }

    /**
     * 保存检查
     *
     * @param roleSaveDto 角色信息保存Dto
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void saveCheck(RoleSaveDTO roleSaveDto) {
        String name = roleSaveDto.getName();
        long count = roleRepository.count(new LambdaQueryWrapper<Role>().eq(Role::getName, name));
        ArgumentAssert.isFalse(count > 0, "角色名称不能重复");
        assertRoleCategoryAvailable(roleSaveDto.getType());
    }

    /**
     * 新增模型转换
     *
     * @param roleSaveDto 角色信息保存Dto
     * @return Role
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Role convertRoleSaveModel(RoleSaveDTO roleSaveDto) {
        if (StringUtils.isEmpty(roleSaveDto.getCode())) {
            roleSaveDto.setCode(IdUtil.fastSimpleUUID());
        }
        return RoleConvert.INSTANCE.convertRole(roleSaveDto);
    }

    /**
     * 修改角色信息
     *
     * @param roleUpdateDto 角色信息修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long updateById(RoleUpdateDTO roleUpdateDto) {
        updateCheck(roleUpdateDto);
        Role role = convertUpdateRoleModel(roleUpdateDto);
        boolean updated = roleRepository.updateById(role);
        if (updated) {
            extendedAttributeService.updateExtendedAttribute(AttributeSubjectType.ROLE.getCode(), role.getId(), roleUpdateDto);
        }
        return role.getId();
    }

    /**
     * 更新检查
     *
     * @param roleUpdateDto 角色信息更新对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void updateCheck(RoleUpdateDTO roleUpdateDto) {
        ArgumentAssert.notNull(roleUpdateDto.getId(), "主键ID不能为空");
        String name = roleUpdateDto.getName();
        long count = roleRepository.count(new LambdaQueryWrapper<Role>().ne(Role::getId, roleUpdateDto.getId())
                .eq(Role::getName, name));
        ArgumentAssert.isFalse(count > 0, "角色名称不能重复");
        assertRoleCategoryAvailable(roleUpdateDto.getType());
    }
    /**
     * 校验角色类别在当前租户内存在且启用，防止保存引用不存在类别的角色。
     * 租户范围由租户拦截条件保证；与组织保存的「组织类型不合法」口径一致。
     *
     * @param type 角色类别编码参数
     * @author zhouxinlei
     * @since 2026-11-22
     */
    private void assertRoleCategoryAvailable(String type) {
        if (StringUtils.isBlank(type)) {
            throw new IllegalArgumentException("角色类别不能为空");
        }
        long categoryCount = roleGroupRepository.count(new LambdaQueryWrapper<RoleGroup>()
                .eq(RoleGroup::getCode, type)
                .eq(RoleGroup::getStatus, Boolean.TRUE));
        ArgumentAssert.isTrue(categoryCount > 0, "角色类别不合法");
    }


    /**
     * 构建修改条件
     *
     * @param role 角色信息
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildUpdateWrapper(Role role, LambdaUpdateWrapper<Role> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(Role::getId, role.getId());
    }

    /**
     * 修改模型转换
     *
     * @param roleUpdateDto 角色信息更新对象
     * @return Role
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public Role convertUpdateRoleModel(RoleUpdateDTO roleUpdateDto) {
        return RoleConvert.INSTANCE.convertRole(roleUpdateDto);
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
        boolean removed = roleRepository.removeById(id);
        if (removed) {
            extendedAttributeService.deleteByOwnerId(AttributeSubjectType.ROLE.getCode(), id);
            userRoleRelationRepository.remove(new LambdaQueryWrapper<UserRoleRelation>()
                    .eq(UserRoleRelation::getRelationType, RelationTypeEnum.ROLE.getCode())
                    .eq(UserRoleRelation::getRelationId, id));
            roleAttributeRepository.remove(new LambdaQueryWrapper<RoleAttribute>().eq(RoleAttribute::getRoleId, id));
            roleAuthorityRepository.remove(new LambdaQueryWrapper<RoleAuthority>().eq(RoleAuthority::getRoleId, id));
        }
        return removed;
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
        List<Long> ids = deleteDto.getIds();
        ArgumentAssert.notNull(ids, "id集合不能为空");
        boolean removed = roleRepository.removeBatchByIds(ids);
        if (removed) {
            extendedAttributeService.deleteByOwnerIds(AttributeSubjectType.ROLE.getCode(), ids);
            userRoleRelationRepository.remove(new LambdaQueryWrapper<UserRoleRelation>()
                    .eq(UserRoleRelation::getRelationType, RelationTypeEnum.ROLE.getCode())
                    .in(UserRoleRelation::getRelationId, ids));
            roleAttributeRepository.remove(new LambdaQueryWrapper<RoleAttribute>().in(RoleAttribute::getRoleId, ids));
            roleAuthorityRepository.remove(new LambdaQueryWrapper<RoleAuthority>().in(RoleAuthority::getRoleId, ids));
        }
        return removed;
    }
}
