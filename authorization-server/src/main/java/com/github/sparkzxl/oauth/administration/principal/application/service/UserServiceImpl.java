package com.github.sparkzxl.oauth.administration.principal.application.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.support.LoginExpireException;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.google.common.collect.Lists;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import com.github.sparkzxl.core.entity.UploadFileModel;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.sharedkernel.common.PhoneNumberUtil;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBAC0DTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBACDTO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.executor.IRBACExecutor;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.executor.RBACExecutorFactory;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBACData;
import com.github.sparkzxl.oauth.administration.principal.application.convert.UserConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.*;
import com.github.sparkzxl.oauth.administration.principal.application.service.query.OrganizationCountEnhancer;
import com.github.sparkzxl.oauth.administration.principal.application.service.query.RBACDataPageAssemblerFactory;
import com.github.sparkzxl.oauth.administration.principal.application.service.query.RBACDataQueryValidator;
import com.github.sparkzxl.oauth.administration.principal.application.service.query.UserPageEnhanceContext;
import com.github.sparkzxl.oauth.administration.principal.application.service.query.UserPageRelationSnapshotLoader;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserProtectionService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectionOwnerType;
import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.AttributeSubjectType;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.UserCodeCacheKeyBuilder;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionWritePlan;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedProjectionLifecycle;
import com.github.sparkzxl.protection.sdk.spring.ProtectedOperation;
import com.github.sparkzxl.protection.sdk.spring.ProtectedQueryCriteriaApplier;
import com.github.sparkzxl.protection.sdk.spring.ProtectedQueryCriteriaHolder;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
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
 * @see UserService
 * @see UserRepository
 * @see UserPageVO
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final ExtendedAttributeService extendedAttributeService;
    private final UserRoleRelationRepository userRoleRelationRepository;
    private final PasswordBlockRepository passwordBlockRepository;
    private final PasswordPolicyValidator passwordPolicyValidator;
    private final RBACExecutorFactory rbacExecutorFactory;
    private final UserCenterProtectionOperations userCenterProtectionOperations;
    private final UserProtectionService userProtectionService;
    private final ProtectedQueryCriteriaApplier<QueryWrapper<?>> protectedQueryCriteriaApplier;
    private final CurrentTenantProvider currentTenantProvider;
    private final ProtectedProjectionLifecycle protectedProjectionLifecycle;
    private final RBACDataQueryValidator rbacDataQueryValidator;
    private final UserPageRelationSnapshotLoader userPageRelationSnapshotLoader;
    private final OrganizationCountEnhancer organizationCountEnhancer;
    private final RBACDataPageAssemblerFactory rbacDataPageAssemblerFactory;
    private final SmsCodeService smsCodeService;

    /**
     * 管理端普通用户分页；只统计组织数量，不加载RBAC快照。
     *
     * @param page    分页参数
     * @param userDto 用户查询条件
     * @return 用户分页
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER, query = true)
    public Page<UserPageVO> pageByManagement(Page<User> page, UserDTO userDto) {
        ArgumentAssert.notNull(userDto, "用户查询条件不能为空");
        ArgumentAssert.isTrue(userDto.getRbacDataQuery() == null,
                "管理分页不支持RBAC查询条件");
        ArgumentAssert.isTrue(!Boolean.TRUE.equals(userDto.getRbacDataEnabled()),
                "管理分页不支持返回RBAC数据");
        return doPage(page, userDto, false);
    }

    /**
     * RBAC 用户分页；结构化条件控制过滤，结果开关控制权限快照注入。
     *
     * <p>两个开关相互独立：传入 {@code rbacDataQuery} 时走 RBAC 过滤；
     * {@code rbacDataEnabled=true} 时无论是否过滤都装配结果快照。</p>
     *
     * @param page    分页参数
     * @param userDto RBAC 用户查询条件
     * @return 用户分页结果
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER, query = true)
    public Page<UserPageVO> pageByRbac(Page<User> page, UserDTO userDto) {
        ArgumentAssert.notNull(userDto, "用户查询条件不能为空");
        return doPage(page, userDto, true);
    }

    private Page<UserPageVO> doPage(Page<User> page, UserDTO userDto, boolean rbacPage) {
        // 1. 先校验查询契约和数量上限，非法请求不进入数据库。
        queryPageCheck(userDto);
        RbacDataCriteria rbacDataQuery = rbacPage ? userDto.getRbacDataQuery() : null;
        String rbacTenantId = null;
        // 2. RBAC 分页和结果注入都依赖可信租户，不能依赖租户拦截器隐式兜底。
        if (rbacPage || Boolean.TRUE.equals(userDto.getRbacDataEnabled())) {
            rbacTenantId = currentTenantProvider.currentTenantId();
            ArgumentAssert.isTrue(StringUtils.isNotBlank(rbacTenantId), "租户不能为空");
        }
        User user = convertPageQueryUser(userDto);
        QueryWrapper<User> queryWrapper = new QueryWrapper<>(user);
        if (CollectionUtils.isNotEmpty(userDto.getUserIdList())) {
            queryWrapper.lambda().in(User::getId, userDto.getUserIdList().stream().distinct().collect(Collectors.toList()));
        }
        if (CollectionUtils.isNotEmpty(userDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(AttributeSubjectType.USER.getCode(), userDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(User::getId, ownerIdList);
            } else {
                applyProtectedQueryCriteria(queryWrapper);
                return new Page<>(page.getCurrent(), page.getSize());
            }
        }
        applyProtectedQueryCriteria(queryWrapper);
        if (rbacDataQuery == null) {
            // 3. 无 RBAC 过滤仍走普通分页，但 RBAC 入口必须显式固定租户和排序。
            if (rbacTenantId != null) {
                queryWrapper.lambda().eq(User::getTenantId, rbacTenantId);
            }
            queryWrapper.lambda().orderByDesc(User::getCreatedAt);
        }
        // 4. RBAC 过滤条件由 XML 统一维护，避免在 Java 中拼接 SQL 片段。
        Page<User> userPage = rbacDataQuery == null
                ? userRepository.page(page, queryWrapper)
                : userRepository.pageByRbac(page, queryWrapper, rbacDataQuery, rbacTenantId);
        return enhancePageResult(convertUserVoPage(userPage), userDto);
    }

    /**
     * 分页条件检查
     *
     * @param userDto 用户信息DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryPageCheck(UserDTO userDto) {
        rbacDataQueryValidator.validateListSize(userDto.getUserIdList());
        rbacDataQueryValidator.validate(userDto.getRbacDataQuery());
    }

    /**
     * 分页查询模型转换
     *
     * @param userDto 用户信息DTO对象
     * @return User
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private User convertPageQueryUser(UserDTO userDto) {
        return clearProtectedQueryColumns(UserConvert.INSTANCE.convertUser(userDto));
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param userVoPage 分页显示VO
     * @return Page<User>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<UserPageVO> enhancePageResult(Page<UserPageVO> userVoPage, UserDTO userDto) {
        UserPageEnhanceContext context =
                userPageRelationSnapshotLoader.load(userVoPage.getRecords());
        organizationCountEnhancer.enhance(userVoPage.getRecords(), context);
        if (Boolean.TRUE.equals(userDto.getRbacDataEnabled())) {
            rbacDataPageAssemblerFactory.assemble(userVoPage.getRecords(), context);
        }
        return userVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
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
     * @param userDto 用户信息DTO对象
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
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(AttributeSubjectType.USER.getCode(), userDto.getConditionList());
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
     * @param userDto 用户信息DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryListCheck(UserDTO userDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param userDto 用户信息DTO对象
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
     * @param user 用户信息
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildListQueryWrapper(User user, QueryWrapper<User> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param userList 用户信息列表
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
     * @param userVoList 用户信息VO列表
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
     * @param id id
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
                .setUserTypeName(userTypeNameOf(user.getUserType()))
                .setUsername(user.getUsername())
                .setName(user.getName())
                .setNickname(user.getNickname())
                .setGender(user.getGender())
                .setBirthdate(user.getBirthdate())
                .setEmail(user.getEmail())
                .setEmailVerified(user.getEmailVerified())
                .setPhoneNumber(user.getPhoneNumber())
                .setPhoneNumberVerified(user.getPhoneNumberVerified())
                .setAvatar(avatarModels(user.getAvatar()))
                .setAddress(user.getAddress())
                .setCreatedAt(user.getCreatedAt());
    }

    /**
     * 按用户类型编码取名称。
     *
     * <p>{@code userTypeName} 不是表字段，从库中读出的实体上恒为空；个人资料又刻意不走字典回显，
     * 因此这里按 {@link UserTypeEnum} 显式翻译，未登记的类型返回 {@code null}。</p>
     *
     * @param userType 用户类型编码
     * @return 用户类型名称；未登记的类型为 {@code null}
     */
    private String userTypeNameOf(String userType) {
        UserTypeEnum typeEnum = UserTypeEnum.getByCode(userType);
        return typeEnum == null ? null : typeEnum.getName();
    }

    /**
     * 详情显示模型转换
     *
     * @param user 用户信息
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
     * @param userVo 用户信息VO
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
            extendedAttributeService.saveExtendedAttribute(AttributeSubjectType.USER.getCode(), user.getId(), userSaveDto);
            executor.saveRbacData(user, rbacData);
        }
        return user.getId();
    }

    /**
     * 保存检查
     *
     * @param userSaveDto 用户信息保存Dto
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void saveCheck(UserSaveDTO userSaveDto) {
        String username = userSaveDto.getUsername();
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(tenantId, "租户不能为空");
        long count = userRepository.countByTenantIdAndUsername(tenantId, username);
        ArgumentAssert.isFalse(count > 0, "用户已存在");
        // 密码策略（泄露黑名单 + 强度，租户策略优先）统一由 PasswordPolicyValidator 校验
        passwordPolicyValidator.checkForUserSave(userSaveDto.getPassword());
        assertPlainPhoneNumberFormat(userSaveDto.getPhoneNumber());
    }

    /**
     * 新增模型转换
     *
     * @param userSaveDto 用户信息保存Dto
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
     * 修改用户基本资料，并在同一事务中维护受保护字段、扩展属性和RBAC关联。
     *
     * <p>租户和乐观锁版本取自当前用户记录，基本资料的SQL更新由仓储执行；
     * 保护写入或版本校验失败时抛出异常，回滚本次修改。</p>
     *
     * @param userUpdateDto 用户资料、权限模型及受保护字段清空指令
     * @return 已修改用户的ID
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
            extendedAttributeService.updateExtendedAttribute(AttributeSubjectType.USER.getCode(), user.getId(), userUpdateDto);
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

    /**
     * 编排受保护字段写入及旧数据投影补齐，基本资料始终在保护回调中持久化。
     *
     * @param user 已绑定可信租户和当前版本的用户资料
     * @param protectedClearFieldCodes 调用方明确要求清空的受保护字段编码
     * @return 保护写入和基本资料更新均成功时为true
     * @throws IllegalStateException 基本资料更新未命中当前版本时抛出，交由外层事务回滚
     */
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

    /**
     * 将保护计划转换为显式的联系方式变更，再由仓储更新基本资料。
     *
     * @param user 已绑定可信租户和当前版本的用户资料
     * @param plan 保护流程产生的字段写入计划
     * @return 当前版本匹配且更新成功时为true
     */
    private boolean updateUser(User user, ProtectionWritePlan plan) {
        Map<String, String> contactUpdates = new HashMap<>();
        if (plan.shouldWrite(ProtectedFieldCode.USER_EMAIL)) {
            contactUpdates.put(ProtectedFieldCode.USER_EMAIL, user.getEmail());
        }
        if (plan.shouldClear(ProtectedFieldCode.USER_EMAIL)) {
            contactUpdates.put(ProtectedFieldCode.USER_EMAIL, null);
        }
        if (plan.shouldWrite(ProtectedFieldCode.USER_PHONE)) {
            contactUpdates.put(ProtectedFieldCode.USER_PHONE, user.getPhoneNumber());
        }
        if (plan.shouldClear(ProtectedFieldCode.USER_PHONE)) {
            contactUpdates.put(ProtectedFieldCode.USER_PHONE, null);
        }
        markPhoneUnverifiedOnContactChange(user, plan.shouldWrite(ProtectedFieldCode.USER_PHONE)
                || plan.shouldClear(ProtectedFieldCode.USER_PHONE));
        return userRepository.updateProfile(user, contactUpdates);
    }

    /**
     * 管理端补录/更换/清空手机号后，验证标志不再可信，统一置为未验证。
     *
     * <p>verified 语义是「用户本人验证过该号码」；管理员填写的号码未经本人验证，
     * 沿用旧标志会失真。掩码回传（未变更）不触发。</p>
     *
     * @param user 待更新的用户模型
     * @param phoneContactChanged 本次是否写入或清空了手机号
     */
    private void markPhoneUnverifiedOnContactChange(User user, boolean phoneContactChanged) {
        if (phoneContactChanged) {
            user.setPhoneNumberVerified(Boolean.FALSE);
        }
    }

    /**
     * 更新检查
     *
     * @param userUpdateDto 用户信息更新对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void updateCheck(UserUpdateDTO userUpdateDto) {
        ArgumentAssert.notNull(userUpdateDto.getId(), "用户ID不能为空");
        assertPlainPhoneNumberFormat(userUpdateDto.getPhoneNumber());
    }

    /**
     * 校验管理端提交的手机号为明文大陆手机号。
     *
     * <p>空值表示不提供/随清空指令删除；含星号视为掩码回传，交由保护写入计划的保留协议判定，
     * 此处不做格式约束。仅拦截确认为明文但格式非法的值，作为前端校验之后的服务端兜底。</p>
     *
     * @param phoneNumber 提交的手机号
     */
    private void assertPlainPhoneNumberFormat(String phoneNumber) {
        if (StringUtils.isBlank(phoneNumber) || phoneNumber.indexOf('*') >= 0) {
            return;
        }
        ArgumentAssert.isTrue(PhoneNumberUtil.isValidMobile(phoneNumber), "手机号格式不正确");
    }

    /**
     * 修改模型转换
     *
     * @param userUpdateDto 用户信息更新对象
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
                basicUpdate.set(avatarReference(basicInfoUpdateDto.getAvatar()) != null, User::getAvatar,
                        avatarReference(basicInfoUpdateDto.getAvatar()));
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
            basicUpdate.set(avatarReference(basicInfoUpdateDto.getAvatar()) != null, User::getAvatar, avatarReference(basicInfoUpdateDto.getAvatar()));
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
        // 自服务资料实体不携带受保护字段，此分支不可达；到达即说明有人往资料实体装了联系方式，必须先实现引导分支。
        if (requiresProjectionBootstrap(current.getTenantId(), current.getId(), update)) {
            throw new IllegalStateException("自服务资料更新不应携带受保护联系方式字段");
        }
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
            profileUpdate.set(avatarReference(profileUpdateDto.getAvatar()) != null, User::getAvatar,
                    avatarReference(profileUpdateDto.getAvatar()));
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

    /**
     * 持久化首次补齐保护投影后的基本资料，未提交的联系方式保留原值。
     *
     * @param user 保护流程处理后的用户资料及当前版本
     * @param clearFieldCodes 明确清空的受保护字段编码，清空优先于写入
     * @return 当前版本匹配且更新成功时为true
     */
    private boolean updateBootstrappedUser(User user, Set<String> clearFieldCodes) {
        Map<String, String> contactUpdates = new HashMap<>();
        if (StringUtils.isNotBlank(user.getEmail())) {
            contactUpdates.put(ProtectedFieldCode.USER_EMAIL, user.getEmail());
        }
        if (clearFieldCodes.contains(ProtectedFieldCode.USER_EMAIL)) {
            contactUpdates.put(ProtectedFieldCode.USER_EMAIL, null);
        }
        boolean phoneContactChanged = StringUtils.isNotBlank(user.getPhoneNumber())
                || clearFieldCodes.contains(ProtectedFieldCode.USER_PHONE);
        if (StringUtils.isNotBlank(user.getPhoneNumber())) {
            contactUpdates.put(ProtectedFieldCode.USER_PHONE, user.getPhoneNumber());
        }
        if (clearFieldCodes.contains(ProtectedFieldCode.USER_PHONE)) {
            contactUpdates.put(ProtectedFieldCode.USER_PHONE, null);
        }
        markPhoneUnverifiedOnContactChange(user, phoneContactChanged);
        return userRepository.updateProfile(user, contactUpdates);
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
     * @param id id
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
     * @param id id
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
            extendedAttributeService.deletePhysicalByOwnerId(AttributeSubjectType.USER.getCode(), id);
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
        // 051 评审修复：verificationCode 此前从未被校验（知道手机号即可改任意用户密码），
        // 统一在服务层校验短信验证码，HTTP/internal/Dubbo 三个暴露面同时收口，fail-closed。
        ArgumentAssert.isTrue(smsCodeService.checkVerificationCode(
                        forgotPasswordDto.getPhoneNumber(), forgotPasswordDto.getVerificationCode(),
                        SmsTemplateEnum.FORGOT_PASSWORD),
                "短信验证码错误或已过期");
        User user = userProtectionService.findActiveUsers(forgotPasswordDto.getPhoneNumber()).stream().findFirst().orElse(null);
        ArgumentAssert.notNull(user, "手机号对应的用户不存在");
        String encodePassword = PasswordUtils.encodePassword(forgotPasswordDto.getPassword());
        User updateUser = new User();
        updateUser.setId(user.getId());
        updateUser.setVersion(user.getVersion());
        updateUser.setPassword(encodePassword);
        return userRepository.updateById(updateUser);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean resetPassword(UserResetPasswordDTO resetUserPasswordDto) {
        // 重置密码走统一密码策略：泄露黑名单 + 强度（租户策略优先，基线兜底），与前端口径一致
        passwordPolicyValidator.checkResetPassword(resetUserPasswordDto.getPassword());
        User user = userRepository.getByIdCache(resetUserPasswordDto.getId());
        String encodePassword = PasswordUtils.encodePassword(resetUserPasswordDto.getPassword());
        User updateUser = new User();
        updateUser.setId(user.getId());
        updateUser.setVersion(user.getVersion());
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
        userDetailInfo.setAvatar(avatarModels(user.getAvatar()));
        userDetailInfo.setStatus(user.getStatus());
        userDetailInfo.setCreatedBy(user.getCreatedBy());
        userDetailInfo.setCreatedAt(user.getCreatedAt());
        userDetailInfo.setUpdatedBy(user.getUpdatedBy());
        userDetailInfo.setUpdatedAt(user.getUpdatedAt());
        Map<String, Object> customData = user.getCustomData();
        if (customData != null) {
            userDetailInfo.setCustomData(new LinkedHashMap<>(customData));
        }
        String rbacModel = user.getRbacModel();
        RBACModelEnum rbacModelEnum = RBACModelEnum.getByCode(rbacModel);
        IRBACExecutor executor = rbacExecutorFactory.getExecutor(rbacModelEnum);
        RBACData rbacData = executor.getRbacData(user);
        userDetailInfo.setRbacData(rbacData);
        return userDetailInfo;
    }
    /**
     * 持久化头像标量还原为结构化附件模型；兼容历史 URL 与稳定引用两种存量格式。
     *
     * @param stored 头像列原值；引用、URL 或附件 JSON
     * @return 附件模型集合；空值返回空集合
     */
    private static List<UploadFileModel> avatarModels(String stored) {
        List<UploadFileModel> models = new ArrayList<>();
        String text = stored == null ? "" : stored.trim();
        if (text.isEmpty()) {
            return models;
        }
        if (text.startsWith("[")) {
            return com.github.sparkzxl.oss.attachment.AttachmentModelJson.read(text);
        }
        UploadFileModel model = new UploadFileModel();
        String referenceId = UploadFileModel.referenceId(text);
        if (referenceId != null) {
            model.setAttachmentReference(UploadFileModel.REFERENCE_PREFIX + referenceId);
            model.setFileId(Long.parseLong(referenceId));
        } else {
            model.setFileUrl(text);
        }
        models.add(model);
        return models;
    }

    /**
     * 提取结构化头像的持久化标量：优先稳定引用，无引用时保留原始地址。
     *
     * @param models 结构化头像集合
     * @return 稳定引用或地址标量；无可持久化内容返回 null
     */
    private static String avatarReference(List<UploadFileModel> models) {
        if (models == null || models.isEmpty()) {
            return null;
        }
        UploadFileModel model = models.get(0);
        if (model == null) {
            return null;
        }
        if (model.getAttachmentReference() != null && !model.getAttachmentReference().trim().isEmpty()) {
            return model.getAttachmentReference().trim();
        }
        Long fileId = model.attachmentId();
        if (fileId != null) {
            return UploadFileModel.referenceOf(fileId);
        }
        String url = model.getFileUrl();
        return url == null || url.trim().isEmpty() ? null : url.trim();
    }
}
