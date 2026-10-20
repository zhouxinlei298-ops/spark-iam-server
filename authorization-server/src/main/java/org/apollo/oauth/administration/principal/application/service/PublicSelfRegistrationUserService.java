package org.apollo.oauth.administration.principal.application.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDateTime;
import java.util.Optional;
import org.apollo.oauth.administration.principal.domain.repository.RoleRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.Role;
import org.apollo.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import org.apollo.oauth.administration.principal.domain.repository.UserConsentRepository;
import org.apollo.oauth.administration.principal.domain.repository.UserRepository;
import org.apollo.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.PasswordBlock;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.principal.infrastructure.entity.UserConsent;
import org.apollo.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import org.apollo.oauth.administration.shared.contract.application.TenantLoginMethod;
import org.apollo.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import org.apollo.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import org.apollo.oauth.protection.operation.UserCenterProtectionOperations;
import org.apollo.oauth.protection.operation.UserCenterWriteOutcome;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 自助注册用户创建服务
 * </p>
 * <p>
 * 聚合标准用户保护写、泄露密码检查、最小角色分配和协议同意记录，保证匿名注册不绕开管理面用户创建边界。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Service
public class PublicSelfRegistrationUserService {

    private static final long GLOBAL_ORGANIZATION_ID = 0L;

    private final UserRepository userRepository;
    private final PasswordBlockRepository passwordBlockRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRelationRepository userRoleRelationRepository;
    private final UserConsentRepository userConsentRepository;
    private final UserCenterProtectionOperations userCenterProtectionOperations;

    /**
     * 创建自助注册用户创建服务
     *
     * @param userRepository                  用户仓储
     * @param passwordBlockRepository         泄露密码仓储
     * @param roleRepository                  角色仓储
     * @param userRoleRelationRepository      用户角色关系仓储
     * @param userConsentRepository           用户协议同意仓储
     * @param userCenterProtectionOperations 受保护字段事务操作
     */
    public PublicSelfRegistrationUserService(UserRepository userRepository,
                                             PasswordBlockRepository passwordBlockRepository,
                                             RoleRepository roleRepository,
                                             UserRoleRelationRepository userRoleRelationRepository,
                                             UserConsentRepository userConsentRepository,
                                             UserCenterProtectionOperations userCenterProtectionOperations) {
        this.userRepository = userRepository;
        this.passwordBlockRepository = passwordBlockRepository;
        this.roleRepository = roleRepository;
        this.userRoleRelationRepository = userRoleRelationRepository;
        this.userConsentRepository = userConsentRepository;
        this.userCenterProtectionOperations = userCenterProtectionOperations;
    }

    /**
     * 判断密码是否命中启用中的泄露密码名单
     *
     * @param password 明文密码
     * @return 命中时返回 {@code true}
     */
    public boolean passwordBlocked(String password) {
        return passwordBlockRepository.count(new LambdaQueryWrapper<PasswordBlock>()
                .eq(PasswordBlock::getBlockList, password)
                .eq(PasswordBlock::getStatus, Boolean.TRUE)) > 0;
    }

    /**
     * 创建自助注册用户、最小角色和协议同意记录
     *
     * <p>用户类型由调用方从租户登录策略解析后传入，本服务不自行读取策略，也不接受策略白名单
     * 之外的值；角色 ID 与用户授权关系在角色重命名后保持稳定。</p>
     *
     * @param tenant       租户 ID
     * @param identifier   账号标识
     * @param password     明文初始密码
     * @param active       是否立即启用
     * @param termsVersion 服务条款版本
     * @param method       注册方式
     * @param userType     策略解析并校验通过的公开注册用户类型
     * @return 创建成功的用户；密码被阻止时返回空
     * @throws IllegalArgumentException 用户类型不在该租户公开注册白名单内时抛出
     * @throws org.springframework.dao.DataIntegrityViolationException 唯一键冲突时抛出以触发事务回滚
     */
    @Transactional(rollbackFor = Exception.class)
    public Optional<User> create(String tenant,
                                 String identifier,
                                 String password,
                                 boolean active,
                                 String termsVersion,
                                 TenantLoginMethod method,
                                 String userType) {
        if (!UserTypeEnum.isPublicRegistrationUserType(tenant, userType)) {
            throw new IllegalArgumentException("公开注册用户类型无效");
        }
        if (passwordBlocked(password)) {
            return Optional.empty();
        }
        boolean emailRegistration = TenantLoginMethod.EMAIL.equals(method);
        // 设计约定：公开注册链路的租户上下文由入口层（PublicRegistrationController）绑定一次，
        // 本服务及其下游**不再**显式设置或回填上下文；受保护字段读写与角色目录查询
        // （TenantContextResolver / MybatisProtectedQueryCriteriaApplier）直接复用该上下文。
        User user = new User()
                .setUserCode(IdUtil.fastSimpleUUID())
                .setUserType(userType)
                .setRbacModel(RBACModelEnum.RBAC0.getCode())
                .setUsername(identifier)
                .setName(identifier)
                .setEmail(emailRegistration ? identifier : null)
                .setEmailVerified(emailRegistration)
                .setStatus(active)
                .setOrganizationId(GLOBAL_ORGANIZATION_ID)
                .setTenantId(tenant)
                .setVersion(0);
        user.setId(IdUtil.getSnowflakeNextId());
        user.setPassword(PasswordUtils.encodePassword(password));
        UserCenterWriteOutcome<Boolean> outcome = userCenterProtectionOperations.save(
                user, tenant, user.getId(), command -> {
                    if (!userRepository.save(user)) {
                        throw new IllegalStateException("自助注册用户保存失败");
                    }
                    return Boolean.TRUE;
                });
        if (!Boolean.TRUE.equals(outcome.getValue())) {
            throw new IllegalStateException("自助注册用户保存失败");
        }
        Role role = publicRegistrationRole(tenant, userType);
        if (!userRoleRelationRepository.save(new UserRoleRelation()
                .setUserId(user.getId())
                .setOrganizationId(GLOBAL_ORGANIZATION_ID)
                .setRelationType(RelationTypeEnum.ROLE.getCode())
                .setRelationId(String.valueOf(role.getId()))
                .setTenantId(tenant))) {
            throw new IllegalStateException("自助注册角色关系保存失败");
        }
        if (!userConsentRepository.save(new UserConsent()
                .setTenantId(tenant)
                .setUserId(user.getId())
                .setTermsVersion(termsVersion)
                .setAcceptedAt(LocalDateTime.now()))) {
            throw new IllegalStateException("自助注册协议记录保存失败");
        }
        return Optional.of(user);

    }

    /**
     * 读取或创建公开注册最小角色
     *
     * @param tenant   租户 ID
     * @param userType 公开注册用户类型
     * @return 租户内启用的公开注册角色
     */
    private Role publicRegistrationRole(String tenant, String userType) {
        Role existing = roleRepository.getOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getTenantId, tenant)
                .eq(Role::getCode, UserTypeEnum.PUBLIC_REGISTRATION_ROLE_CODE)
                .eq(Role::getStatus, Boolean.TRUE)
                .eq(Role::getIsDelete, Boolean.FALSE)
                .orderByAsc(Role::getId)
                .last("LIMIT 1"), false);
        if (existing != null) {
            return existing;
        }
        Role role = new Role()
                .setTenantId(tenant)
                .setType(userType)
                .setCode(UserTypeEnum.PUBLIC_REGISTRATION_ROLE_CODE)
                .setName("公开注册用户")
                .setDescribe("公开注册用户默认最小角色")
                .setStatus(true)
                .setEditStatus(false)
                .setIsDelete(false);
        if (!roleRepository.save(role) || role.getId() == null) {
            throw new IllegalStateException("自助注册最小角色保存失败");
        }
        return role;
    }
}
