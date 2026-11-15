package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantRegistrationMode;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 租户登录策略初始化服务
 * </p>
 * <p>
 * 为新建租户写入统一的安全默认登录策略，避免默认值散落在租户初始化、存量数据脚本和管理端服务中。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Service
public class TenantLoginPolicyProvisioner {

    private final TenantLoginPolicyRepository repository;
    private final RoleRepository roleRepository;

    /**
     * 创建租户登录策略初始化服务
     *
     * @param repository     租户登录策略仓储
     * @param roleRepository 角色仓储
     */
    public TenantLoginPolicyProvisioner(TenantLoginPolicyRepository repository,
                                        RoleRepository roleRepository) {
        this.repository = repository;
        this.roleRepository = roleRepository;
    }

    /**
     * 为指定租户补齐失败关闭的默认登录策略
     *
     * @param tenantId 租户 ID
     * @return 初始化成功或策略已存在时返回 {@code true}
     */
    public boolean provisionDefault(String tenantId) {
        boolean policyReady = repository.findActiveByTenantId(tenantId).isPresent();
        if (!policyReady) {
            TenantLoginPolicy policy = new TenantLoginPolicy()
                    .setTenantId(tenantId)
                    .setRegistrationMode(TenantRegistrationMode.DISABLED.code())
                    .setAllowedLoginMethods(TenantLoginMethod.defaultLoginMethodsCsv())
                    .setRegistrationMethods(TenantLoginMethod.EMAIL.wireValue())
                    .setRegistrationUserType(UserTypeEnum.defaultPublicRegistrationUserType(tenantId))
                    .setPasswordResetEnabled(false)
                    .setPasswordResetMethods(TenantLoginMethod.EMAIL.wireValue())
                    .setRememberMeEnabled(false)
                    .setRememberMeMaxAgeSeconds(0)
                    .setRevokeSessionsAfterReset(true)
                    .setStatus(true);
            policyReady = repository.save(policy);
        }
        return policyReady && provisionPublicRegistrationRole(tenantId);
    }

    /**
     * 为租户补齐公开注册用户的最小权限默认角色
     *
     * @param tenantId 租户 ID
     * @return 角色已存在或初始化成功时返回 {@code true}
     */
    private boolean provisionPublicRegistrationRole(String tenantId) {
        Role existing = roleRepository.getOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getTenantId, tenantId)
                .eq(Role::getCode, UserTypeEnum.PUBLIC_REGISTRATION_ROLE_CODE)
                .eq(Role::getStatus, Boolean.TRUE)
                .eq(Role::getIsDelete, Boolean.FALSE)
                .orderByAsc(Role::getId)
                .last("LIMIT 1"), false);
        if (existing != null) {
            return true;
        }
        Role role = new Role()
                .setTenantId(tenantId)
                .setType(UserTypeEnum.defaultPublicRegistrationUserType(tenantId))
                .setCode(UserTypeEnum.PUBLIC_REGISTRATION_ROLE_CODE)
                .setName("公开注册用户")
                .setDescribe("公开注册用户默认最小角色")
                .setStatus(true)
                .setEditStatus(false)
                .setIsDelete(false);
        return roleRepository.save(role);
    }
}
