package org.apollo.oauth.administration.identity.application.service;

import cn.hutool.core.util.IdUtil;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.support.LoginExpireException;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.google.common.collect.Lists;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.access.application.model.RBAC0DTO;
import org.apollo.oauth.administration.access.application.model.RBACDTO;
import org.apollo.oauth.administration.access.application.service.ExtendedAttributeService;
import org.apollo.oauth.administration.access.domain.repository.executor.IRBACExecutor;
import org.apollo.oauth.administration.access.domain.repository.executor.RBACExecutorFactory;
import org.apollo.oauth.administration.access.infrastructure.entity.RBACData;
import org.apollo.oauth.administration.identity.application.convert.UserConvert;
import org.apollo.oauth.administration.identity.application.model.*;
import org.apollo.oauth.administration.identity.domain.repository.PasswordBlockRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.PasswordBlock;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.identity.infrastructure.entity.UserRoleRelation;
import org.apollo.oauth.administration.organization.application.model.OrganizationSaveDTO;
import org.apollo.oauth.administration.organization.application.service.OrganizationService;
import org.apollo.oauth.administration.protection.application.service.UserProtectionService;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.TemplateTypeEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import org.apollo.oauth.administration.shared.infrastructure.cache.UserCodeCacheKeyBuilder;
import org.apollo.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import org.apollo.oauth.protection.operation.ProtectionWritePlan;
import org.apollo.oauth.protection.operation.UserCenterProtectionOperations;
import org.apollo.oauth.protection.operation.UserCenterWriteOutcome;
import org.apollo.oauth.protection.read.application.ProtectedProjectionLifecycle;
import org.apollo.protection.sdk.spring.ProtectedOperation;
import org.apollo.protection.sdk.spring.ProtectedQueryCriteriaApplier;
import org.apollo.protection.sdk.spring.ProtectedQueryCriteriaHolder;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 用户信息 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final ExtendedAttributeService extendedAttributeService;
    private final UserRoleRelationRepository userRoleRelationRepository;
    private final PasswordBlockRepository passwordBlockRepository;
    private final OrganizationService organizationService;
    private final RBACExecutorFactory rbacExecutorFactory;
    private final UserCenterProtectionOperations userCenterProtectionOperations;
    private final UserProtectionService userProtectionService;
    private final ProtectedQueryCriteriaApplier<QueryWrapper<?>> protectedQueryCriteriaApplier;
    private final CurrentTenantProvider currentTenantProvider;
    private final ProtectedProjectionLifecycle protectedProjectionLifecycle;

    /**
     * 分页条件查询
     *
     * @param userDto: 用户信息DTO对象
     * @param page:    分页入参
     * @return Page<UserVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER, query = true)
    public Page<UserPageVO> page(Page<User> page, UserDTO userDto) {
        queryPageCheck(userDto);
        User user = convertPageQueryUser(userDto);
        QueryWrapper<User> queryWrapper = new QueryWrapper<>(user);
        buildPageQueryWrapper(user, queryWrapper);
        if (CollectionUtils.isNotEmpty(userDto.getUserIdList())) {
            queryWrapper.lambda().in(User::getId, userDto.getUserIdList().stream().distinct().collect(Collectors.toList()));
        }
        if (CollectionUtils.isNotEmpty(userDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(TemplateTypeEnum.USER.getCode(), userDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(User::getId, ownerIdList);
            } else {
                applyProtectedQueryCriteria(queryWrapper);
                return new Page<>(page.getCurrent(), page.getSize());
            }
        }
        applyProtectedQueryCriteria(queryWrapper);
        Page<User> userPage = userRepository.page(page, queryWrapper);
        return enhancePageResult(convertUserVoPage(userPage));
    }

    /**
     * 分页条件检查
     *
     * @param userDto: 用户信息DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryPageCheck(UserDTO userDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param userDto: 用户信息DTO对象
     * @return User
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private User convertPageQueryUser(UserDTO userDto) {
        return clearProtectedQueryColumns(UserConvert.INSTANCE.convertUser(userDto));
    }

    /**
     * 构建分页查询条件
     *
     * @param user:         用户信息
     * @param queryWrapper: 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildPageQueryWrapper(User user, QueryWrapper<User> queryWrapper) {
        queryWrapper.lambda().orderByDesc(User::getCreatedAt);
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param userVoPage: 分页显示VO
     * @return Page<User>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<UserPageVO> enhancePageResult(Page<UserPageVO> userVoPage) {
        if (CollectionUtils.isNotEmpty(userVoPage.getRecords())) {
            List<Long> userIdList = userVoPage.getRecords().stream()
                    .map(UserPageVO::getId).collect(Collectors.toList());

            // 同步查询用户角色关系
            List<UserRoleRelation> userRoleRelationList = userRoleRelationRepository.list(
                    new LambdaQueryWrapper<UserRoleRelation>()
                            .in(UserRoleRelation::getUserId, userIdList));

            // 优化：单次遍历，分类统计
            Map<Long, Long> userEnterpriseCountMap = new HashMap<>();
            Map<Long, Set<Long>> userOrganizationMap = new HashMap<>();
            String enterpriseCode = RelationTypeEnum.ENTERPRISE.getCode();

            for (UserRoleRelation relation : userRoleRelationList) {
                Long userId = relation.getUserId();
                String relationType = relation.getRelationType();
                Long organizationId = relation.getOrganizationId();

                if (enterpriseCode.equals(relationType) && organizationId == 0L) {
                    // 企业用户：统计关联企业数量
                    userEnterpriseCountMap.merge(userId, 1L, Long::sum);
                } else if (!enterpriseCode.equals(relationType) && organizationId != 0L) {
                    // 普通用户：收集去重的组织ID
                    userOrganizationMap.computeIfAbsent(userId, k -> new HashSet<>()).add(organizationId);
                }
            }

            // 转换组织数量 Map
            Map<Long, Integer> userOrganizationCountMap = userOrganizationMap.entrySet().stream()
                    .collect(Collectors.toMap(
                            Map.Entry::getKey,
                            e -> e.getValue().size()
                    ));

            userVoPage.getRecords().forEach(userVo -> {
                String userType = userVo.getUserType();
                String rbacModel = userVo.getRbacModel();
                Long userId = userVo.getId();
                Long organizationCount;

                if (UserTypeEnum.ENTERPRISE.getCode().equals(userType)) {
                    // 企业用户
                    organizationCount = userEnterpriseCountMap.getOrDefault(userId, 0L);
                } else if (RBACModelEnum.RBAC0.getCode().equals(rbacModel)
                        && ObjectUtils.isNotEmpty(userVo.getOrganizationId())) {
                    // RBAC0 且有组织ID
                    organizationCount = 1L;
                } else {
                    // 其他情况
                    organizationCount = (long) userOrganizationCountMap.getOrDefault(userId, 0);
                }
                userVo.setOrganizationCount(organizationCount);
            });
        }
        return userVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<User>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<UserPageVO> convertUserVoPage(Page<User> page) {
        return UserConvert.INSTANCE.convertUserVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param userDto: 用户信息DTO对象
     * @return List<UserVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER, query = true)
    public List<UserVO> list(UserDTO userDto) {
        return findList(userDto, false);
    }

    /** 普通管理展示列表，数据库最多返回500条；完整集合仍使用原list契约。 */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER, query = true)
    public List<UserVO> listForManagement(UserDTO userDto) {
        return findList(userDto, true);
    }

    private List<UserVO> findList(UserDTO userDto, boolean managementList) {
        queryListCheck(userDto);
        User user = convertUserListQuery(userDto);
        QueryWrapper<User> queryWrapper = new QueryWrapper<>(user);
        buildListQueryWrapper(user, queryWrapper);
        List<Long> userIdList = Lists.newArrayList();
        if (CollectionUtils.isNotEmpty(userDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(TemplateTypeEnum.USER.getCode(), userDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(User::getId, ownerIdList);
            } else {
                applyProtectedQueryCriteria(queryWrapper);
                return Collections.emptyList();
            }
        }
        if (CollectionUtils.isNotEmpty(userDto.getUserIdList())) {
            userIdList.addAll(userDto.getUserIdList());
            queryWrapper.lambda().in(User::getId, userDto.getUserIdList());
        }
        List<Long> finalUserIdList = userIdList.stream().distinct().collect(Collectors.toList());
        if (CollectionUtils.isNotEmpty(finalUserIdList)) {
            queryWrapper.lambda().in(User::getId, finalUserIdList);
        }
        applyProtectedQueryCriteria(queryWrapper);
        if (managementList) {
            queryWrapper.last(QueryLimiter.listLimitSql());
        }
        List<User> userList = userRepository.list(queryWrapper);
        List<UserVO> userVoList = convertUserVoList(userList);
        return enhanceListResult(userVoList);
    }

    /**
     * 集合条件检查
     *
     * @param userDto: 用户信息DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryListCheck(UserDTO userDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param userDto: 用户信息DTO对象
     * @return Page<User>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private User convertUserListQuery(UserDTO userDto) {
        return clearProtectedQueryColumns(UserConvert.INSTANCE.convertUser(userDto));
    }

    private User clearProtectedQueryColumns(User user) {
        if (user != null) {
            user.setEmail(null).setPhoneNumber(null);
        }
        return user;
    }

    private void applyProtectedQueryCriteria(QueryWrapper<User> queryWrapper) {
        protectedQueryCriteriaApplier.apply(ProtectionOwnerType.USER.getCode(), queryWrapper, ProtectedQueryCriteriaHolder.get());
    }

    /**
     * 构建列表查询条件
     *
     * @param user:         用户信息
     * @param queryWrapper: 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildListQueryWrapper(User user, QueryWrapper<User> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param userList: 用户信息列表
     * @return List<UserVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public List<UserVO> convertUserVoList(List<User> userList) {
        return UserConvert.INSTANCE.convertUserVoList(userList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param userVoList: 用户信息VO列表
     * @return List<User>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private List<UserVO> enhanceListResult(List<UserVO> userVoList) {
        return userVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return UserVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER)
    public UserVO getById(Long id) {
        User user = userRepository.getByIdCache(id);
        UserVO userVo = convertUserVo(user);
        return enhanceResult(userVo);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER)
    public PersonalInfo getPersonalInfo(Long id) {
        ArgumentAssert.notNull(id, "用户ID不能为空");
        User user = userRepository.getByIdCache(id);
        ArgumentAssert.notNull(user, () -> new LoginExpireException("登录用户不存在"));
        return convertPersonalInfo(user);
    }

    /**
     * 个人资料视图转换。
     *
     * <p>刻意不做 {@link #getById(Long)} 里的 {@code enhanceResult}：RBAC 数据、状态名、职位与审计字段属于
     * 管理面用户视图，身份自服务与 BFF 会话装配都不需要，避免每次会话初始化都去查 RBAC。</p>
     *
     * @param user 用户实体
     * @return 个人资料视图
     */
    private PersonalInfo convertPersonalInfo(User user) {
        return new PersonalInfo()
                .setId(user.getId())
                .setUserCode(user.getUserCode())
                .setTenantId(user.getTenantId())
                .setUserType(user.getUserType())
                .setUserTypeName(user.getUserTypeName())
                .setUsername(user.getUsername())
                .setName(user.getName())
                .setNickname(user.getNickname())
                .setGender(user.getGender())
                .setBirthdate(user.getBirthdate())
                .setEmail(user.getEmail())
                .setEmailVerified(user.getEmailVerified())
                .setPhoneNumber(user.getPhoneNumber())
                .setPhoneNumberVerified(user.getPhoneNumberVerified())
                .setAvatar(user.getAvatar())
                .setAddress(user.getAddress())
                .setCreatedAt(user.getCreatedAt());
    }

    /**
     * 详情显示模型转换
     *
     * @param user: 用户信息
     * @return UserVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private UserVO convertUserVo(User user) {
        return UserConvert.INSTANCE.convertUserVo(user);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param userVo: 用户信息VO
     * @return User
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private UserVO enhanceResult(UserVO userVo) {
        if (ObjectUtils.isEmpty(userVo)) {
            return userVo;
        }
        String rbacModel = userVo.getRbacModel();
        RBACModelEnum rbacModelEnum = RBACModelEnum.getByCode(rbacModel);
        IRBACExecutor executor = rbacExecutorFactory.getExecutor(rbacModelEnum);
        RBACData rbacData = executor.getRbacData(userVo);
        userVo.setRbacData(rbacData);
        return userVo;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER)
    public UserVO getByCode(String code) {
        User user = userRepository.getByCode(code);
        UserVO userVo = convertUserVo(user);
        return enhanceResult(userVo);
    }


    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER)
    public UserVO getByPhoneNumber(String phoneNumber) {
        List<User> users = userProtectionService.findActiveUsers(phoneNumber);
        List<UserVO> userVo = convertUserVoList(users);
        return CollectionUtils.isEmpty(userVo) ? null : enhanceResult(userVo.get(0));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER)
    public UserVO getByPhoneNumberAndOrganizationId(String phoneNumber, Long organizationId) {
        User user = userProtectionService.findActiveUserByOrganization(phoneNumber, Collections.singletonList(organizationId));
        if (user == null) {
            return null;
        }
        UserVO userVO = convertUserVo(user);
        return enhanceResult(userVO);
    }

    /**
     * 新增用户信息
     *
     * @param userSaveDto 用户信息新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long save(UserSaveDTO userSaveDto) {
        saveCheck(userSaveDto);
        User user = convertUserSaveModel(userSaveDto);
        String rbacModel = userSaveDto.getRbacModel();
        RBACModelEnum rbacModelEnum = RBACModelEnum.getByCode(rbacModel);
        RBACDTO rbacData = userSaveDto.getRbacData();
        if (RBACModelEnum.RBAC0.equals(rbacModelEnum)) {
            RBAC0DTO rbac0 = rbacData.getRbac0();
            Long organizationId = rbac0.getOrganizationId();
            user.setOrganizationId(organizationId);
        }
        boolean saved = saveUserWithProtection(user);
        IRBACExecutor executor = rbacExecutorFactory.getExecutor(rbacModelEnum);
        if (saved) {
            extendedAttributeService.saveExtendedAttribute(TemplateTypeEnum.USER.getCode(), user.getId(), userSaveDto);
            executor.saveRbacData(user, rbacData);
        }
        return user.getId();
    }

    /**
     * 保存检查
     *
     * @param userSaveDto: 用户信息保存Dto
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void saveCheck(UserSaveDTO userSaveDto) {
        String username = userSaveDto.getUsername();
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(tenantId, "租户不能为空");
        long count = userRepository.countByTenantIdAndUsername(tenantId, username);
        long counted = passwordBlockRepository.count(new LambdaQueryWrapper<PasswordBlock>()
                .eq(PasswordBlock::getBlockList, userSaveDto.getPassword())
                .eq(PasswordBlock::getStatus, Boolean.TRUE));
        ArgumentAssert.isFalse(count > 0, "用户已存在");
        ArgumentAssert.isFalse(counted > 0, "该密码存在泄露风险，请重新换个复杂密码");
    }

    /**
     * 新增模型转换
     *
     * @param userSaveDto: 用户信息保存Dto
     * @return User
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private User convertUserSaveModel(UserSaveDTO userSaveDto) {
        User user = UserConvert.INSTANCE.convertUser(userSaveDto);
        user.setUserCode(IdUtil.fastSimpleUUID());
        String encodePass = PasswordUtils.encodePassword(userSaveDto.getPassword());
        user.setPassword(encodePass);
        return user;
    }

    /**
     * 修改用户信息
     *
     * @param userUpdateDto 用户信息修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long updateById(UserUpdateDTO userUpdateDto) {
        updateCheck(userUpdateDto);
        User user = convertUpdateUserModel(userUpdateDto);
        String rbacModel = userUpdateDto.getRbacModel();
        RBACModelEnum rbacModelEnum = RBACModelEnum.getByCode(rbacModel);
        RBACDTO rbacData = userUpdateDto.getRbacData();
        if (RBACModelEnum.RBAC0.equals(rbacModelEnum)) {
            RBAC0DTO rbac0 = rbacData.getRbac0();
            Long organizationId = rbac0.getOrganizationId();
            user.setOrganizationId(organizationId);
        } else {
            user.setOrganizationId(null);
        }
        User current = userRepository.getById(user.getId());
        ArgumentAssert.notNull(current, "用户不存在");
        user.setTenantId(current.getTenantId()).setVersion(current.getVersion());
        boolean updated = updateUserWithProtection(user, userUpdateDto.getProtectedClearFieldCodes());
        IRBACExecutor executor = rbacExecutorFactory.getExecutor(rbacModelEnum);
        if (updated) {
            extendedAttributeService.saveExtendedAttribute(TemplateTypeEnum.USER.getCode(), user.getId(), userUpdateDto);
            if (ObjectUtils.isNotEmpty(userUpdateDto.getRbacData())) {
                executor.saveRbacData(user, userUpdateDto.getRbacData());
            }
        }
        return user.getId();
    }

    private boolean saveUserWithProtection(User user) {
        user.setId(user.getId() == null ? IdUtil.getSnowflakeNextId() : user.getId());
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(tenantId, "租户不能为空");
        user.setTenantId(tenantId).setVersion(0);
        UserCenterWriteOutcome<Boolean> outcome = userCenterProtectionOperations.save(user, tenantId, user.getId(), command -> {
            if (!userRepository.save(user)) {
                throw new IllegalStateException("用户保存失败");
            }
            return Boolean.TRUE;
        });
        return Boolean.TRUE.equals(outcome.getValue());
    }

    private boolean updateUserWithProtection(User user, Collection<String> protectedClearFieldCodes) {
        Set<String> clearFieldCodes = clearFieldCodes(protectedClearFieldCodes);
        if (requiresProjectionBootstrap(user.getTenantId(), user.getId(), user)) {
            UserCenterWriteOutcome<Boolean> outcome = userCenterProtectionOperations.save(user,
                    user.getTenantId(), user.getId(), command -> {
                        if (!updateBootstrappedUser(user, clearFieldCodes)) {
                            throw new IllegalStateException("用户信息并发更新失败");
                        }
                        return Boolean.TRUE;
                    });
            deleteClearedProjections(user.getTenantId(), user.getId(), clearFieldCodes);
            return Boolean.TRUE.equals(outcome.getValue());
        }
        UserCenterWriteOutcome<Boolean> outcome = userCenterProtectionOperations.update(user, user.getTenantId(), user.getId(),
                protectedClearFieldCodes, command -> {
                    if (!updateUser(user, command.getWritePlan())) {
                        throw new IllegalStateException("用户信息并发更新失败");
                    }
                    return Boolean.TRUE;
                });
        return Boolean.TRUE.equals(outcome.getValue());
    }

    private boolean updateUser(User user, ProtectionWritePlan plan) {
        LambdaUpdateWrapper<User> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(User::getId, user.getId());
        updateWrapper.eq(User::getVersion, user.getVersion());
        updateWrapper.set(User::getUserType, user.getUserType());
        updateWrapper.set(User::getRbacModel, user.getRbacModel());
        updateWrapper.set(User::getUsername, user.getUsername());
        updateWrapper.set(User::getName, user.getName());
        updateWrapper.set(User::getNickname, user.getNickname());
        updateWrapper.set(plan.shouldWrite(ProtectedFieldCode.USER_EMAIL), User::getEmail, user.getEmail());
        updateWrapper.set(plan.shouldClear(ProtectedFieldCode.USER_EMAIL), User::getEmail, null);
        updateWrapper.set(User::getBirthdate, user.getBirthdate());
        updateWrapper.set(User::getGender, user.getGender());
        updateWrapper.set(plan.shouldWrite(ProtectedFieldCode.USER_PHONE), User::getPhoneNumber, user.getPhoneNumber());
        updateWrapper.set(plan.shouldClear(ProtectedFieldCode.USER_PHONE), User::getPhoneNumber, null);
        updateWrapper.set(User::getAddress, user.getAddress());
        updateWrapper.set(User::getAvatar, user.getAvatar());
        updateWrapper.set(User::getStatus, user.getStatus());
        updateWrapper.set(User::getOrganizationId, user.getOrganizationId());
        updateWrapper.set(User::getVersion, user.getVersion() + 1);
        if (ObjectUtils.isNotEmpty(user.getPositionStatus())) {
            updateWrapper.set(User::getPositionStatus, user.getPositionStatus());
        }
        return userRepository.update(updateWrapper);
    }

    /**
     * 更新检查
     *
     * @param userUpdateDto: 用户信息更新对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void updateCheck(UserUpdateDTO userUpdateDto) {
        ArgumentAssert.notNull(userUpdateDto.getId(), "用户ID不能为空");
    }

    /**
     * 修改模型转换
     *
     * @param userUpdateDto: 用户信息更新对象
     * @return User
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public User convertUpdateUserModel(UserUpdateDTO userUpdateDto) {
        return UserConvert.INSTANCE.convertUser(userUpdateDto);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long updateUserBasicInfo(UserBasicInfoUpdateDTO basicInfoUpdateDto) {
        ArgumentAssert.notNull(basicInfoUpdateDto.getId(), "用户ID不能为空");
        User current = userRepository.getById(basicInfoUpdateDto.getId());
        ArgumentAssert.notNull(current, "用户不存在");
        User update = new User().setId(current.getId()).setTenantId(current.getTenantId()).setVersion(current.getVersion())
                .setEmail(basicInfoUpdateDto.getEmail());
        if (requiresProjectionBootstrap(current.getTenantId(), current.getId(), update)) {
            userCenterProtectionOperations.save(update, current.getTenantId(), current.getId(), command -> {
                LambdaUpdateWrapper<User> basicUpdate = new LambdaUpdateWrapper<>();
                basicUpdate.eq(User::getId, basicInfoUpdateDto.getId());
                basicUpdate.eq(User::getVersion, current.getVersion());
                basicUpdate.set(User::getName, basicInfoUpdateDto.getName());
                basicUpdate.set(User::getNickname, basicInfoUpdateDto.getNickname());
                basicUpdate.set(StringUtils.isNotBlank(update.getEmail()), User::getEmail, update.getEmail());
                basicUpdate.set(User::getGender, basicInfoUpdateDto.getGender());
                basicUpdate.set(StringUtils.isNotEmpty(basicInfoUpdateDto.getAddress()), User::getAddress,
                        basicInfoUpdateDto.getAddress());
                basicUpdate.set(StringUtils.isNotEmpty(basicInfoUpdateDto.getAvatar()), User::getAvatar,
                        basicInfoUpdateDto.getAvatar());
                basicUpdate.set(User::getVersion, current.getVersion() + 1);
                if (!userRepository.update(basicUpdate)) {
                    throw new IllegalStateException("用户基本信息并发更新失败");
                }
                return Boolean.TRUE;
            });
            userRepository.delCache(basicInfoUpdateDto.getId());
            User user = userRepository.getById(basicInfoUpdateDto.getId());
            userRepository.delCache(new UserCodeCacheKeyBuilder().key(user.getUserCode()));
            return basicInfoUpdateDto.getId();
        }
        userCenterProtectionOperations.update(update, current.getTenantId(), current.getId(), Collections.emptySet(), command -> {
            ProtectionWritePlan plan = command.getWritePlan();
            LambdaUpdateWrapper<User> basicUpdate = new LambdaUpdateWrapper<>();
            basicUpdate.eq(User::getId, basicInfoUpdateDto.getId());
            basicUpdate.eq(User::getVersion, current.getVersion());
            basicUpdate.set(User::getName, basicInfoUpdateDto.getName());
            basicUpdate.set(User::getNickname, basicInfoUpdateDto.getNickname());
            basicUpdate.set(plan.shouldWrite(ProtectedFieldCode.USER_EMAIL), User::getEmail, update.getEmail());
            basicUpdate.set(User::getGender, basicInfoUpdateDto.getGender());
            basicUpdate.set(StringUtils.isNotEmpty(basicInfoUpdateDto.getAddress()), User::getAddress, basicInfoUpdateDto.getAddress());
            basicUpdate.set(StringUtils.isNotEmpty(basicInfoUpdateDto.getAvatar()), User::getAvatar, basicInfoUpdateDto.getAvatar());
            basicUpdate.set(User::getVersion, current.getVersion() + 1);
            if (!userRepository.update(basicUpdate)) {
                throw new IllegalStateException("用户基本信息并发更新失败");
            }
            return Boolean.TRUE;
        });
        userRepository.delCache(basicInfoUpdateDto.getId());
        User user = userRepository.getById(basicInfoUpdateDto.getId());
        userRepository.delCache(new UserCodeCacheKeyBuilder().key(user.getUserCode()));
        return basicInfoUpdateDto.getId();
    }

    /**
     * 修改登录用户自服务资料。
     *
     * <p>邮箱和手机号是受保护身份字段，不属于普通资料更新：DTO 中没有对应字段，
     * 写入 SQL 也不会构造受保护字段赋值。头像地址只接受非空值，避免空值意外清空资料。</p>
     *
     * @param profileUpdateDto 登录用户资料更新对象
     * @param userId           用户ID
     * @return Long
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long updateMyProfile(Long userId, MyProfileUpdateDTO profileUpdateDto) {
        ArgumentAssert.notNull(profileUpdateDto, "资料更新内容不能为空");
        ArgumentAssert.notNull(userId, "用户ID不能为空");
        ArgumentAssert.notEmpty(profileUpdateDto.getName(), "用户姓名不能为空");
        ArgumentAssert.notEmpty(profileUpdateDto.getNickname(), "昵称不能为空");
        ArgumentAssert.notEmpty(profileUpdateDto.getGender(), "性别不能为空");
        validateBirthdate(profileUpdateDto.getBirthdate());
        User current = userRepository.getById(userId);
        ArgumentAssert.notNull(current, "用户不存在");
        User update = new User().setId(current.getId()).setTenantId(current.getTenantId())
                .setVersion(current.getVersion());
        userCenterProtectionOperations.update(update, current.getTenantId(), current.getId(), Collections.emptySet(), command -> {
            LambdaUpdateWrapper<User> profileUpdate = new LambdaUpdateWrapper<>();
            profileUpdate.eq(User::getId, current.getId());
            profileUpdate.eq(User::getVersion, current.getVersion());
            profileUpdate.set(User::getName, profileUpdateDto.getName());
            profileUpdate.set(User::getNickname, profileUpdateDto.getNickname());
            profileUpdate.set(User::getGender, profileUpdateDto.getGender());
            profileUpdate.set(StringUtils.isNotEmpty(profileUpdateDto.getBirthdate()), User::getBirthdate,
                    profileUpdateDto.getBirthdate());
            profileUpdate.set(StringUtils.isNotEmpty(profileUpdateDto.getAddress()), User::getAddress,
                    profileUpdateDto.getAddress());
            profileUpdate.set(StringUtils.isNotEmpty(profileUpdateDto.getAvatar()), User::getAvatar,
                    profileUpdateDto.getAvatar());
            profileUpdate.set(User::getVersion, current.getVersion() + 1);
            if (!userRepository.update(profileUpdate)) {
                throw new IllegalStateException("用户资料并发更新失败");
            }
            return Boolean.TRUE;
        });
        userRepository.delCache(current.getId());
        User user = userRepository.getById(current.getId());
        userRepository.delCache(new UserCodeCacheKeyBuilder().key(user.getUserCode()));
        return current.getId();
    }

    /**
     * 修改登录用户邮箱。
     *
     * <p>写入口保留在既有受保护字段事务中，只构造邮箱与验证状态的最小更新实体，
     * 避免自服务流程扩大到账号、租户或其他资料字段。</p>
     *
     * @param userId   当前登录用户 ID
     * @param tenantId 可信登录租户 ID
     * @param email    新邮箱
     * @return 用户 ID
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long updateMyEmail(Long userId, String tenantId, String email) {
        return updateMyContact(userId, tenantId, email, true);
    }

    /**
     * 修改登录用户手机号。
     *
     * <p>写入口保留在既有受保护字段事务中，只构造手机号与验证状态的最小更新实体，
     * 避免自服务流程扩大到账号、租户或其他资料字段。</p>
     *
     * @param userId      当前登录用户 ID
     * @param tenantId    可信登录租户 ID
     * @param phoneNumber 新手机号
     * @return 用户 ID
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long updateMyPhoneNumber(Long userId, String tenantId, String phoneNumber) {
        return updateMyContact(userId, tenantId, phoneNumber, false);
    }

    private Long updateMyContact(Long userId, String tenantId, String target, boolean email) {
        ArgumentAssert.notNull(userId, "用户ID不能为空");
        ArgumentAssert.notEmpty(tenantId, "租户不能为空");
        ArgumentAssert.notEmpty(target, email ? "邮箱不能为空" : "手机号不能为空");
        User current = userRepository.getById(userId);
        ArgumentAssert.notNull(current, "用户不存在");
        if (!tenantId.equals(current.getTenantId())) {
            throw new LoginExpireException("登录用户与租户上下文不匹配，请重新登录");
        }
        User update = new User().setId(current.getId()).setTenantId(current.getTenantId())
                .setVersion(current.getVersion());
        if (email) {
            update.setEmail(target);
        } else {
            update.setPhoneNumber(target);
        }
        if (requiresProjectionBootstrap(current.getTenantId(), current.getId(), update)) {
            userCenterProtectionOperations.save(update, current.getTenantId(), current.getId(), command -> {
                LambdaUpdateWrapper<User> contactUpdate = new LambdaUpdateWrapper<>();
                contactUpdate.eq(User::getId, current.getId());
                contactUpdate.eq(User::getVersion, current.getVersion());
                if (email) {
                    contactUpdate.set(User::getEmail, update.getEmail());
                    contactUpdate.set(User::getEmailVerified, Boolean.TRUE);
                } else {
                    contactUpdate.set(User::getPhoneNumber, update.getPhoneNumber());
                    contactUpdate.set(User::getPhoneNumberVerified, Boolean.TRUE);
                }
                contactUpdate.set(User::getVersion, current.getVersion() + 1);
                if (!userRepository.update(contactUpdate)) {
                    throw new IllegalStateException(email ? "用户邮箱并发更新失败" : "用户手机号并发更新失败");
                }
                return Boolean.TRUE;
            });
            userRepository.delCache(current.getId());
            userRepository.delCache(new UserCodeCacheKeyBuilder().key(current.getUserCode()));
            return current.getId();
        }
        UserCenterWriteOutcome<Boolean> outcome = userCenterProtectionOperations.update(update,
                current.getTenantId(), current.getId(), Collections.emptySet(), command -> {
                    ProtectionWritePlan plan = command.getWritePlan();
                    LambdaUpdateWrapper<User> contactUpdate = new LambdaUpdateWrapper<>();
                    contactUpdate.eq(User::getId, current.getId());
                    contactUpdate.eq(User::getVersion, current.getVersion());
                    if (email) {
                        contactUpdate.set(plan.shouldWrite(ProtectedFieldCode.USER_EMAIL), User::getEmail,
                                update.getEmail());
                        contactUpdate.set(User::getEmailVerified, Boolean.TRUE);
                    } else {
                        contactUpdate.set(plan.shouldWrite(ProtectedFieldCode.USER_PHONE), User::getPhoneNumber,
                                update.getPhoneNumber());
                        contactUpdate.set(User::getPhoneNumberVerified, Boolean.TRUE);
                    }
                    contactUpdate.set(User::getVersion, current.getVersion() + 1);
                    if (!userRepository.update(contactUpdate)) {
                        throw new IllegalStateException(email ? "用户邮箱并发更新失败" : "用户手机号并发更新失败");
                    }
                    return Boolean.TRUE;
                });
        if (!Boolean.TRUE.equals(outcome.getValue())) {
            throw new IllegalStateException(email ? "用户邮箱更新失败" : "用户手机号更新失败");
        }
        userRepository.delCache(current.getId());
        userRepository.delCache(new UserCodeCacheKeyBuilder().key(current.getUserCode()));
        return current.getId();
    }

    private boolean updateBootstrappedUser(User user, Set<String> clearFieldCodes) {
        LambdaUpdateWrapper<User> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(User::getId, user.getId());
        updateWrapper.eq(User::getVersion, user.getVersion());
        updateWrapper.set(User::getUserType, user.getUserType());
        updateWrapper.set(User::getRbacModel, user.getRbacModel());
        updateWrapper.set(User::getUsername, user.getUsername());
        updateWrapper.set(User::getName, user.getName());
        updateWrapper.set(User::getNickname, user.getNickname());
        updateWrapper.set(StringUtils.isNotBlank(user.getEmail()), User::getEmail, user.getEmail());
        updateWrapper.set(clearFieldCodes.contains(ProtectedFieldCode.USER_EMAIL), User::getEmail, null);
        updateWrapper.set(User::getBirthdate, user.getBirthdate());
        updateWrapper.set(User::getGender, user.getGender());
        updateWrapper.set(StringUtils.isNotBlank(user.getPhoneNumber()), User::getPhoneNumber, user.getPhoneNumber());
        updateWrapper.set(clearFieldCodes.contains(ProtectedFieldCode.USER_PHONE), User::getPhoneNumber, null);
        updateWrapper.set(User::getAddress, user.getAddress());
        updateWrapper.set(User::getAvatar, user.getAvatar());
        updateWrapper.set(User::getStatus, user.getStatus());
        updateWrapper.set(User::getOrganizationId, user.getOrganizationId());
        updateWrapper.set(User::getVersion, user.getVersion() + 1);
        if (ObjectUtils.isNotEmpty(user.getPositionStatus())) {
            updateWrapper.set(User::getPositionStatus, user.getPositionStatus());
        }
        return userRepository.update(updateWrapper);
    }

    private boolean requiresProjectionBootstrap(String tenantId, Long ownerId, User user) {
        if (StringUtils.isBlank(user.getEmail()) && StringUtils.isBlank(user.getPhoneNumber())) {
            return false;
        }
        Set<String> fieldCodes = protectedProjectionLifecycle.findFieldCodes(tenantId,
                ProtectionOwnerType.USER.getCode(), ownerId);
        return StringUtils.isNotBlank(user.getEmail()) && !fieldCodes.contains(ProtectedFieldCode.USER_EMAIL)
                || StringUtils.isNotBlank(user.getPhoneNumber())
                && !fieldCodes.contains(ProtectedFieldCode.USER_PHONE);
    }

    private Set<String> clearFieldCodes(Collection<String> protectedClearFieldCodes) {
        return CollectionUtils.isEmpty(protectedClearFieldCodes)
                ? Collections.emptySet() : new HashSet<>(protectedClearFieldCodes);
    }

    private void deleteClearedProjections(String tenantId, Long ownerId, Set<String> clearFieldCodes) {
        if (!clearFieldCodes.isEmpty()) {
            protectedProjectionLifecycle.delete(tenantId, ProtectionOwnerType.USER.getCode(), ownerId,
                    clearFieldCodes);
        }
    }

    private void validateBirthdate(String birthdate) {
        if (StringUtils.isEmpty(birthdate)) {
            return;
        }
        try {
            LocalDate parsed = LocalDate.parse(birthdate);
            ArgumentAssert.isFalse(parsed.isAfter(LocalDate.now()), "生日不能晚于当前日期");
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("生日格式不正确", exception);
        }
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
        User user = userRepository.getById(id);
        boolean removed = userRepository.removeById(id);
        if (removed) {
            userCenterProtectionOperations.removeProtected(user.getTenantId(), ProtectionOwnerType.Code.USER, user.getId());
            deleteUserRelation(id);
        }
        return removed;
    }

    /**
     * 物理删除
     *
     * @param id: id
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deletePhysicalById(Long id) {
        User user = userRepository.getById(id);
        userRepository.delCache(new UserCodeCacheKeyBuilder().key(user.getUserCode()));
        boolean removed = userRepository.deletePhysicalById(id);
        if (removed) {
            userCenterProtectionOperations.removeProtected(user.getTenantId(), ProtectionOwnerType.Code.USER, user.getId());
            extendedAttributeService.deletePhysicalByOwnerId(TemplateTypeEnum.USER.getCode(), id);
            deleteUserRelation(id);
        }
        return removed;
    }

    /**
     * 删除用户关联关系
     *
     * @param id 用户ID
     */
    private void deleteUserRelation(Long id) {
        userRoleRelationRepository.remove(new LambdaQueryWrapper<UserRoleRelation>()
                .eq(UserRoleRelation::getUserId, id));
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
        List<User> users = userRepository.listByIds(ids);
        boolean removed = userRepository.removeByIds(ids);
        if (removed) {
            for (User user : users) {
                userCenterProtectionOperations.removeProtected(user.getTenantId(), ProtectionOwnerType.Code.USER, user.getId());
            }
            extendedAttributeService.deleteByOwnerIds(TemplateTypeEnum.USER.getCode(), ids);
            userRoleRelationRepository.remove(new LambdaQueryWrapper<UserRoleRelation>()
                    .in(UserRoleRelation::getUserId, ids));
        }
        return removed;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean changePassword(UserPasswordDTO userPasswordDto) {
        User user = userRepository.getById(userPasswordDto.getId());
        String originalPassword = userPasswordDto.getOriginalPassword();
        boolean matches = PasswordUtils.verifyPassword(originalPassword, user.getPassword());
        ArgumentAssert.isTrue(matches, "用户原密码错误");
        String encodePassword = PasswordUtils.encodePassword(userPasswordDto.getPassword());
        user.setPassword(encodePassword);
        return userRepository.updateById(user);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean forgotPassword(ForgotPasswordDTO forgotPasswordDto) {
        User user = userProtectionService.findActiveUsers(forgotPasswordDto.getPhoneNumber()).stream().findFirst().orElse(null);
        ArgumentAssert.notNull(user, "手机号对应的用户不存在");
        String encodePassword = PasswordUtils.encodePassword(forgotPasswordDto.getPassword());
        User updateUser = new User();
        updateUser.setId(user.getId());
        updateUser.setPassword(encodePassword);
        return userRepository.updateById(updateUser);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean resetPassword(ResetUserPasswordDTO resetUserPasswordDto) {
        User user = userRepository.getByIdCache(resetUserPasswordDto.getId());
        String encodePassword = PasswordUtils.encodePassword(resetUserPasswordDto.getPassword());
        User updateUser = new User();
        updateUser.setId(user.getId());
        updateUser.setPassword(encodePassword);
        return userRepository.updateById(updateUser);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER)
    public UserVO getByUsername(String username) {
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(tenantId, "租户不能为空");
        User user = userRepository.getByTenantIdAndUsername(tenantId, username);
        UserVO userVo = convertUserVo(user);
        return enhanceResult(userVo);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Boolean updateCustomData(UserUpdateDTO userUpdateDto) {
        ArgumentAssert.notNull(userUpdateDto.getId(), "用户ID不能为空");
        ArgumentAssert.notNull(userUpdateDto.getCustomData(), "用户扩展信息不能为空");
        extendedAttributeService.saveExtendedAttribute(TemplateTypeEnum.USER.getCode(), userUpdateDto.getId(), userUpdateDto);
        userRepository.delCache(userUpdateDto.getId());
        return Boolean.TRUE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Long registerUser(UserRegistrationDTO userRegistrationDto) {
        OrganizationSaveDTO organizationSaveDto = userRegistrationDto.getOrganization();
        // 保存组织信息
        Long organizationId = organizationService.save(organizationSaveDto);
        // 添加用户信息
        UserSaveDTO userSaveDto = userRegistrationDto.getUser();
        userSaveDto.setOrganizationId(organizationId);
        RBACDTO rbacData = userSaveDto.getRbacData();
        RBAC0DTO rbac0 = new RBAC0DTO();
        rbac0.setOrganizationId(organizationId);
        rbacData.setRbac0(rbac0);
        userSaveDto.setRbacData(rbacData);
        return this.save(userSaveDto);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserDetailInfo getDetailByTenantIdAndUsername(String tenantId, String username) {
        User user = userRepository.getByTenantIdAndUsername(tenantId, username);
        ArgumentAssert.notNull(user, "用户或密码不存在");
        UserDetailInfo userDetailInfo = new UserDetailInfo();
        userDetailInfo.setId(String.valueOf(user.getId()));
        userDetailInfo.setUserCode(user.getUserCode());
        userDetailInfo.setUserType(user.getUserType());
        userDetailInfo.setUserTypeName(user.getUserTypeName());
        userDetailInfo.setRbacModel(user.getRbacModel());
        userDetailInfo.setRbacModelName(user.getRbacModelName());
        userDetailInfo.setUsername(user.getUsername());
        userDetailInfo.setName(user.getName());
        userDetailInfo.setNickname(user.getNickname());
        userDetailInfo.setEmail(userProtectionService.maskedValue(user.getId(), ProtectedFieldCode.USER_EMAIL));
        userDetailInfo.setEmailVerified(user.getEmailVerified());
        userDetailInfo.setBirthdate(user.getBirthdate());
        userDetailInfo.setGender(user.getGender());
        userDetailInfo.setPhoneNumber(userProtectionService.maskedValue(user.getId(), ProtectedFieldCode.USER_PHONE));
        userDetailInfo.setPhoneNumberVerified(user.getPhoneNumberVerified());
        userDetailInfo.setAddress(user.getAddress());
        userDetailInfo.setAvatar(user.getAvatar());
        userDetailInfo.setStatus(user.getStatus());
        userDetailInfo.setCreatedBy(user.getCreatedBy());
        userDetailInfo.setCreatedAt(user.getCreatedAt());
        userDetailInfo.setUpdatedBy(user.getUpdatedBy());
        userDetailInfo.setUpdatedAt(user.getUpdatedAt());
        JSONObject customData = user.getCustomData();
        if (customData != null) {
            userDetailInfo.setCustomData(new JSONObject(customData));
        }
        String rbacModel = user.getRbacModel();
        RBACModelEnum rbacModelEnum = RBACModelEnum.getByCode(rbacModel);
        IRBACExecutor executor = rbacExecutorFactory.getExecutor(rbacModelEnum);
        RBACData rbacData = executor.getRbacData(user);
        userDetailInfo.setRbacData(rbacData);
        return userDetailInfo;
    }
}
