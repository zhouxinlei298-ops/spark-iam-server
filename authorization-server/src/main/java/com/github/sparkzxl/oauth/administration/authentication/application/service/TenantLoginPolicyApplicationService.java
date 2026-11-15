package com.github.sparkzxl.oauth.administration.authentication.application.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.service.PersistentSessionCeilingService;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantLoginPolicySaveCommand;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantLoginPolicyView;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantPasskeyConfigRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantPasskeyConfig;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantRegistrationMode;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 租户登录策略应用服务
 * </p>
 * <p>
 * 聚合策略读取、失败关闭默认值、字段校验、乐观锁和记住我部署硬上限，接口层不再直接操作仓储。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Service
public class TenantLoginPolicyApplicationService {

    private final TenantLoginPolicyRepository repository;
    private final TenantPasskeyConfigRepository passkeyConfigRepository;
    private final PersistentSessionCeilingService persistentSessionCeilingService;
    /**
     * 登录策略变化后必须失效登录页策略投影，避免公开接口继续下发旧策略。
     */
    private final TenantAuthPolicyProjectionProvider tenantAuthPolicyProjectionProvider;

    /**
     * 创建租户登录策略应用服务
     *
     * @param repository                         租户登录策略仓储
     * @param passkeyConfigRepository            租户PasskeyRP配置仓储（只读展示）
     * @param persistentSessionCeilingService    持久会话硬上限服务
     * @param tenantAuthPolicyProjectionProvider 租户登录页策略投影提供者（失效用）
     */
    public TenantLoginPolicyApplicationService(TenantLoginPolicyRepository repository,
                                               TenantPasskeyConfigRepository passkeyConfigRepository,
                                               PersistentSessionCeilingService persistentSessionCeilingService,
                                               TenantAuthPolicyProjectionProvider tenantAuthPolicyProjectionProvider) {
        this.repository = repository;
        this.passkeyConfigRepository = passkeyConfigRepository;
        this.persistentSessionCeilingService = persistentSessionCeilingService;
        this.tenantAuthPolicyProjectionProvider = tenantAuthPolicyProjectionProvider;
    }

    /**
     * 查询租户当前登录策略
     *
     * @param tenantId 租户 ID
     * @return 管理端策略视图
     */
    public TenantLoginPolicyView current(String tenantId) {
        requireTenant(tenantId);
        return view(policyOrDefault(tenantId));
    }

    /**
     * 保存租户当前登录策略
     *
     * @param tenantId 租户 ID
     * @param command  策略保存命令
     * @return 保存成功时返回 {@code true}
     * @throws IllegalArgumentException 字段或策略值无效时抛出
     * @throws IllegalStateException    策略版本冲突时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveCurrent(String tenantId, TenantLoginPolicySaveCommand command) {
        requireTenant(tenantId);
        if (command == null || command.hasUnexpectedFields()) {
            throw new IllegalArgumentException("登录策略字段无效");
        }
        TenantLoginPolicy existing = repository.findActiveByTenantId(tenantId).orElse(null);
        if (existing != null && (command.getVersion() == null
                || !command.getVersion().equals(existing.getVersion()))) {
            throw new IllegalStateException("登录策略已被其他管理员修改，请刷新后重试");
        }

        TenantRegistrationMode registrationMode = TenantRegistrationMode
                .fromCode(command.getRegistrationMode())
                .orElseThrow(() -> new IllegalArgumentException("登录策略配置无效"));
        if (!registrationMode.isRuntimeEnabled()) {
            throw new IllegalArgumentException("邀请码注册本期未启用");
        }
        String allowedLoginMethods = canonicalMethods(command.getAllowedLoginMethods(), MethodScope.LOGIN);
        String registrationMethods = canonicalMethods(command.getRegistrationMethods(), MethodScope.REGISTRATION);
        String resetMethods = canonicalMethods(command.getPasswordResetMethods(), MethodScope.PASSWORD_RESET);
        String registrationUserType = UserTypeEnum.resolvePublicRegistrationUserType(
                tenantId, command.getRegistrationUserType());
        boolean rememberMeEnabled = Boolean.TRUE.equals(command.getRememberMeEnabled());
        Integer requestedRememberSeconds = command.getRememberMeMaxAgeSeconds();
        int rememberCeiling = persistentSessionCeilingService.ceilingSeconds();
        int rememberSeconds = rememberMeEnabled && requestedRememberSeconds == null
                ? rememberCeiling : requestedRememberSeconds == null ? 0 : requestedRememberSeconds;
        boolean invalidRememberMeSeconds = rememberMeEnabled
                && rememberSeconds < persistentSessionCeilingService.minimumSeconds();
        if (StringUtils.isBlank(allowedLoginMethods) || StringUtils.isBlank(registrationMethods)
                || StringUtils.isBlank(resetMethods) || invalidRememberMeSeconds
                || (!rememberMeEnabled && requestedRememberSeconds != null && requestedRememberSeconds != 0)
                || rememberSeconds < 0 || rememberSeconds > rememberCeiling) {
            throw new IllegalArgumentException("登录策略配置无效");
        }

        TenantLoginPolicy policy = existing == null
                ? new TenantLoginPolicy().setTenantId(tenantId).setStatus(true) : existing;
        policy.setRegistrationMode(registrationMode.code())
                .setAllowedLoginMethods(allowedLoginMethods)
                .setRegistrationMethods(registrationMethods)
                .setRegistrationUserType(registrationUserType)
                .setPasswordResetEnabled(Boolean.TRUE.equals(command.getPasswordResetEnabled()))
                .setPasswordResetMethods(resetMethods)
                .setRememberMeEnabled(rememberMeEnabled)
                .setRememberMeMaxAgeSeconds(rememberSeconds)
                .setRevokeSessionsAfterReset(Boolean.TRUE.equals(command.getRevokeSessionsAfterReset()))
                .setStatus(true);
        boolean saved = existing == null ? repository.save(policy) : repository.updateById(policy);
        if (saved) {
            tenantAuthPolicyProjectionProvider.evict(tenantId);
        }
        return saved;
    }

    /**
     * 读取策略或构造失败关闭默认策略
     *
     * @param tenantId 租户 ID
     * @return 当前策略或默认策略
     */
    private TenantLoginPolicy policyOrDefault(String tenantId) {
        return repository.findActiveByTenantId(tenantId)
                .orElseGet(() -> new TenantLoginPolicy().setTenantId(tenantId)
                        .setRegistrationMode(TenantRegistrationMode.DISABLED.code())
                        .setAllowedLoginMethods(TenantLoginMethod.defaultLoginMethodsCsv())
                        .setRegistrationMethods(TenantLoginMethod.EMAIL.wireValue())
                        .setRegistrationUserType(UserTypeEnum.defaultPublicRegistrationUserType(tenantId))
                        .setPasswordResetEnabled(false)
                        .setPasswordResetMethods(TenantLoginMethod.EMAIL.wireValue())
                        .setRememberMeEnabled(false)
                        .setRememberMeMaxAgeSeconds(0)
                        .setRevokeSessionsAfterReset(true)
                        .setStatus(true));
    }

    /**
     * 构造管理端策略视图
     *
     * @param policy 租户策略
     * @return 管理端策略视图
     */
    private TenantLoginPolicyView view(TenantLoginPolicy policy) {
        TenantPasskeyConfig passkeyConfig = passkeyConfigRepository.findByTenantId(policy.getTenantId()).orElse(null);
        return new TenantLoginPolicyView()
                .setRegistrationMode(policy.getRegistrationMode())
                .setAllowedLoginMethods(policy.getAllowedLoginMethods())
                .setRegistrationMethods(policy.getRegistrationMethods())
                .setRegistrationUserType(policy.getRegistrationUserType() == null
                        ? UserTypeEnum.defaultPublicRegistrationUserType(policy.getTenantId())
                        : policy.getRegistrationUserType())
                .setPasswordResetEnabled(policy.getPasswordResetEnabled())
                .setPasswordResetMethods(policy.getPasswordResetMethods())
                .setRememberMeEnabled(policy.getRememberMeEnabled())
                .setRememberMeMaxAgeSeconds(policy.getRememberMeMaxAgeSeconds())
                .setRevokeSessionsAfterReset(policy.getRevokeSessionsAfterReset())
                .setVersion(policy.getVersion())
                .setRememberMeMaxAgeSecondsLimit(persistentSessionCeilingService.ceilingSeconds())
                .setPasskeyRpEnabled(passkeyConfig != null && Boolean.TRUE.equals(passkeyConfig.getEnabled()))
                .setPasskeyRpId(passkeyConfig == null ? null : passkeyConfig.getRpId())
                .setPasskeyRpOrigins(passkeyConfig == null ? null : passkeyConfig.getOrigins());
    }

    /**
     * 规范化逗号分隔方式配置
     *
     * @param value 输入配置
     * @param scope 方式适用场景
     * @return 规范化配置
     * @throws IllegalArgumentException 存在无效方式时抛出
     */
    private static String canonicalMethods(String value, MethodScope scope) {
        List<String> result = new ArrayList<>();
        for (String item : StringUtils.defaultString(value).split(",")) {
            if (StringUtils.isBlank(item)) {
                continue;
            }
            Optional<TenantLoginMethod> method = TenantLoginMethod.fromWireValue(item);
            if (!method.isPresent()) {
                throw new IllegalArgumentException("登录策略方式无效");
            }
            TenantLoginMethod loginMethod = method.get();
            if (!scope.allowed(loginMethod)) {
                throw new IllegalArgumentException("登录策略方式无效");
            }
            if (!result.contains(loginMethod.wireValue())) {
                result.add(loginMethod.wireValue());
            }
        }
        return StringUtils.join(result, ',');
    }

    /**
     * 登录策略方式适用场景
     *
     * @author zhouxinlei
     * @since 2026-08-30
     */
    private enum MethodScope {
        /**
         * 登录方式
         */
        LOGIN,
        /**
         * 独立注册方式
         */
        REGISTRATION,
        /**
         * 密码重置验证方式
         */
        PASSWORD_RESET;

        /**
         * 判断方式是否允许进入当前场景
         *
         * @param method 登录策略方式
         * @return 允许时返回 {@code true}
         */
        private boolean allowed(TenantLoginMethod method) {
            switch (this) {
                case LOGIN:
                    return method.isLoginRuntimeEnabled();
                case REGISTRATION:
                    return method.isRegistrationMethod() && method.isRegistrationRuntimeEnabled();
                case PASSWORD_RESET:
                    return method.isPasswordResetMethod() && method.isPasswordResetRuntimeEnabled();
                default:
                    return false;
            }
        }
    }

    /**
     * 校验受信任租户标识
     *
     * @param tenantId 租户 ID
     * @throws IllegalArgumentException 租户标识缺失时抛出
     */
    private static void requireTenant(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            throw new IllegalArgumentException("缺少受信任租户上下文");
        }
    }
}
