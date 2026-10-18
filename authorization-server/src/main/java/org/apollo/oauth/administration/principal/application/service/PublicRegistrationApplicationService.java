package org.apollo.oauth.administration.principal.application.service;

import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.principal.application.model.PublicAccountProcessResult;
import org.apollo.oauth.administration.principal.domain.model.PublicAccountProcessPurpose;
import org.apollo.oauth.administration.principal.domain.repository.UserRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPolicyProjection;
import org.apollo.oauth.administration.authentication.application.service.TenantAuthPolicyProjectionProvider;
import org.apollo.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import org.apollo.oauth.administration.shared.contract.application.TenantLoginMethod;
import org.apollo.oauth.administration.shared.contract.application.TenantRegistrationMode;
import org.apollo.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import org.apollo.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 公共注册与密码重置应用服务
 * </p>
 * <p>
 * 聚合租户策略、匿名限流、验证码状态、用户仓储、审计和凭证撤销，完整承载匿名注册与密码重置业务流程。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Service
public class PublicRegistrationApplicationService {

    private static final String GENERIC_DELIVERY_MESSAGE = "如果该账号符合条件，验证码将发送到目标地址";
    private static final String INVALID_MESSAGE = "注册信息无效或已过期";
    private static final String RESET_INVALID_MESSAGE = "重置信息无效或已过期";
    private static final String TERMS_VERSION = "2026-01";
    private static final Duration RATE_WINDOW = Duration.ofMinutes(10);
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{1,62}[A-Za-z0-9]$");

    /**
     * 租户资料与登录策略的唯一读取入口（含租户级缓存，避免注册页与登录页各读一遍同两行）。
     */
    private final TenantAuthPolicyProjectionProvider projectionProvider;
    private final UserRepository userRepository;
    private final PublicRegistrationStateStore stateStore;
    private final PublicRegistrationVerificationDelivery verificationDelivery;
    private final PublicRegistrationAuditPublisher auditPublisher;
    private final PasswordResetSecurityService passwordResetSecurityService;
    private final PublicAccountRequestRateLimiter rateLimiter;
    private final PublicSelfRegistrationUserService selfRegistrationUserService;

    /**
     * 创建公共注册与密码重置应用服务
     *
     * @param projectionProvider           租户登录页策略投影提供者（租户 + 登录策略）
     * @param userRepository               用户仓储
     * @param stateStore                   公共注册状态存储
     * @param verificationDelivery         验证码发送服务
     * @param auditPublisher               公共注册审计发布器
     * @param passwordResetSecurityService 密码重置安全服务
     * @param rateLimiter                  公共账号请求限流器
     * @param selfRegistrationUserService  自助注册用户创建服务
     */
    public PublicRegistrationApplicationService(TenantAuthPolicyProjectionProvider projectionProvider,
                                                UserRepository userRepository,
                                                PublicRegistrationStateStore stateStore,
                                                PublicRegistrationVerificationDelivery verificationDelivery,
                                                PublicRegistrationAuditPublisher auditPublisher,
                                                PasswordResetSecurityService passwordResetSecurityService,
                                                PublicAccountRequestRateLimiter rateLimiter,
                                                PublicSelfRegistrationUserService selfRegistrationUserService) {
        this.projectionProvider = projectionProvider;
        this.userRepository = userRepository;
        this.stateStore = stateStore;
        this.verificationDelivery = verificationDelivery;
        this.auditPublisher = auditPublisher;
        this.passwordResetSecurityService = passwordResetSecurityService;
        this.rateLimiter = rateLimiter;
        this.selfRegistrationUserService = selfRegistrationUserService;
    }

    /**
     * 查询租户公开注册策略
     *
     * @param tenant 租户 ID
     * @return 注册策略结果
     */
    public PublicAccountProcessResult policy(String tenant) {
        TenantLoginPolicy policy = activePolicy(tenant);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("enabled", registrationEnabled(policy));
        body.put("mode", registrationMode(policy).code());
        body.put("methods", split(policy == null ? null : policy.getRegistrationMethods()));
        body.put("termsVersion", TERMS_VERSION);
        Map<String, Object> passwordPolicy = new LinkedHashMap<>();
        passwordPolicy.put("minLength", 12);
        passwordPolicy.put("requireMixedCase", true);
        body.put("passwordPolicy", passwordPolicy);
        return PublicAccountProcessResult.success(body);
    }

    /**
     * 启动独立注册流程
     *
     * @param tenant        租户 ID
     * @param method        请求验证方式
     * @param remoteAddress 来源地址
     * @return 注册流程启动结果
     */
    public PublicAccountProcessResult start(String tenant, String method, String remoteAddress) {
        TenantLoginPolicy policy = activePolicy(tenant);
        String normalizedMethod = normalized(method);
        if (!allow(tenant, "registration-start", null, remoteAddress, 10)
                || !registrationEnabled(policy)
                || !TenantLoginMethod.EMAIL.wireValue().equals(normalizedMethod)
                || !registrationMethodAllowed(policy, TenantLoginMethod.EMAIL)) {
            return invalidRegistration();
        }
        String id = stateStore.create(tenant, normalizedMethod, PublicAccountProcessPurpose.REGISTRATION.code());
        auditPublisher.publish("PUBLIC_REGISTRATION_STARTED", tenant, null, true, null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("registrationId", id);
        result.put("expiresIn", 600);
        return PublicAccountProcessResult.success(result);
    }

    /**
     * 签发独立注册验证码
     *
     * @param tenant         租户 ID
     * @param registrationId 注册流程 ID
     * @param identifier     账号标识
     * @param remoteAddress  来源地址
     * @return 验证码签发结果
     */
    public PublicAccountProcessResult issueRegistrationCode(String tenant, String registrationId,
                                                            String identifier, String remoteAddress) {
        TenantLoginPolicy policy = activePolicy(tenant);
        String normalizedIdentifier = identifier(identifier);
        if (!allow(tenant, "registration-code", normalizedIdentifier, remoteAddress, 3)
                || !registrationEnabled(policy)
                || !registrationMethodAllowed(policy, TenantLoginMethod.EMAIL)
                || !validEmail(normalizedIdentifier)) {
            return PublicAccountProcessResult.throttled(genericDelivery());
        }
        issueCode(tenant, registrationId, normalizedIdentifier, "PUBLIC_REGISTRATION_CODE_REQUESTED");
        return PublicAccountProcessResult.accepted(genericDelivery());
    }

    /**
     * 完成独立注册并创建租户用户
     *
     * @param tenant           租户 ID
     * @param registrationId   注册流程 ID
     * @param identifier       账号标识
     * @param verificationCode 验证码
     * @param password         新密码
     * @param termsVersion     服务条款版本
     * @param termsAccepted    是否接受服务条款
     * @param remoteAddress    来源地址
     * @return 注册完成结果
     */
    public PublicAccountProcessResult complete(String tenant, String registrationId, String identifier,
                                               String verificationCode, String password, String termsVersion,
                                               String termsAccepted, String remoteAddress) {
        TenantLoginPolicy policy = activePolicy(tenant);
        String normalizedIdentifier = identifier(identifier);
        boolean directPasswordRegistration = StringUtils.isBlank(registrationId)
                && registrationMethodAllowed(policy, TenantLoginMethod.PASSWORD);
        boolean validIdentifier = directPasswordRegistration
                ? validUsername(normalizedIdentifier) : validEmail(normalizedIdentifier);
        if (!allow(tenant, "registration-complete", normalizedIdentifier, remoteAddress, 10)
                || !validIdentifier || !validPassword(password)
                || selfRegistrationUserService.passwordBlocked(password)
                || !TERMS_VERSION.equals(termsVersion) || !Boolean.parseBoolean(termsAccepted)
                || !registrationEnabled(policy)) {
            return invalidRegistration();
        }
        PublicRegistrationStateStore.State state = directPasswordRegistration ? null : stateStore.consumeVerified(
                registrationId, tenant, normalizedIdentifier, verificationCode).orElse(null);
        if ((!directPasswordRegistration && (state == null
                || !PublicAccountProcessPurpose.REGISTRATION.code().equals(state.purpose)
                || !TenantLoginMethod.EMAIL.wireValue().equals(state.method)))
                || userRepository.getByTenantIdAndUsername(tenant, normalizedIdentifier) != null) {
            auditPublisher.publish("PUBLIC_REGISTRATION_DENIED", tenant, normalizedIdentifier, false,
                    "verification_or_duplicate");
            return invalidRegistration();
        }
        String registrationUserType;
        try {
            registrationUserType = UserTypeEnum.resolvePublicRegistrationUserType(tenant,
                    policy == null ? null : policy.getRegistrationUserType());
        } catch (IllegalArgumentException exception) {
            auditPublisher.publish("PUBLIC_REGISTRATION_DENIED", tenant, normalizedIdentifier, false,
                    "invalid_registration_user_type");
            return invalidRegistration();
        }
        boolean approvalRequired = TenantRegistrationMode.APPROVAL_REQUIRED.equals(registrationMode(policy));
        User user = selfRegistrationUserService.create(tenant, normalizedIdentifier, password,
                !approvalRequired, TERMS_VERSION,
                directPasswordRegistration ? TenantLoginMethod.PASSWORD : TenantLoginMethod.EMAIL,
                registrationUserType).orElse(null);
        if (user == null) {
            auditPublisher.publish("PUBLIC_REGISTRATION_DENIED", tenant, normalizedIdentifier, false,
                    "verification_or_duplicate");
            return invalidRegistration();
        }
        auditPublisher.publish("PUBLIC_REGISTRATION_COMPLETED", tenant, normalizedIdentifier, true, null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", approvalRequired ? "PENDING_APPROVAL" : "ACTIVE");
        result.put("nextAction", approvalRequired ? "WAIT_FOR_APPROVAL" : "LOGIN");
        return PublicAccountProcessResult.created(result);
    }

    /**
     * 启动密码重置流程
     *
     * @param tenant        租户 ID
     * @param identifier    账号标识
     * @param remoteAddress 来源地址
     * @return 密码重置启动结果
     */
    public PublicAccountProcessResult resetStart(String tenant, String identifier, String remoteAddress) {
        TenantLoginPolicy policy = activePolicy(tenant);
        String normalizedIdentifier = identifier(identifier);
        if (policy == null || !Boolean.TRUE.equals(policy.getPasswordResetEnabled())
                || !TenantLoginMethod.contains(policy.getPasswordResetMethods(), TenantLoginMethod.EMAIL)) {
            return invalidReset();
        }
        if (!validEmail(normalizedIdentifier)
                || !allow(tenant, "reset-start", normalizedIdentifier, remoteAddress, 5)) {
            return invalidReset();
        }
        String id = stateStore.create(tenant, TenantLoginMethod.EMAIL.wireValue(),
                PublicAccountProcessPurpose.PASSWORD_RESET.code(), normalizedIdentifier);
        auditPublisher.publish("PUBLIC_PASSWORD_RESET_STARTED", tenant, normalizedIdentifier, true, null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("resetId", id);
        result.put("expiresIn", 600);
        return PublicAccountProcessResult.success(result);
    }

    /**
     * 签发密码重置验证码
     *
     * @param tenant        租户 ID
     * @param resetId       密码重置流程 ID
     * @param identifier    账号标识
     * @param remoteAddress 来源地址
     * @return 验证码签发结果
     */
    public PublicAccountProcessResult resetCode(String tenant, String resetId, String identifier,
                                                String remoteAddress) {
        TenantLoginPolicy policy = activePolicy(tenant);
        String normalizedIdentifier = identifier(identifier);
        if (allow(tenant, "reset-code", normalizedIdentifier, remoteAddress, 3)
                && policy != null && Boolean.TRUE.equals(policy.getPasswordResetEnabled())
                && TenantLoginMethod.contains(policy.getPasswordResetMethods(), TenantLoginMethod.EMAIL)
                && validEmail(normalizedIdentifier)) {
            issueCode(tenant, resetId, normalizedIdentifier, "PUBLIC_PASSWORD_RESET_CODE_REQUESTED");
        }
        return PublicAccountProcessResult.accepted(genericDelivery());
    }

    /**
     * 校验验证码并完成密码重置
     *
     * @param tenant           租户 ID
     * @param resetId          密码重置流程 ID
     * @param identifier       账号标识
     * @param verificationCode 验证码
     * @param password         新密码
     * @param remoteAddress    来源地址
     * @return 密码重置完成结果
     */
    @Transactional(rollbackFor = Exception.class)
    public PublicAccountProcessResult resetComplete(String tenant, String resetId, String identifier,
                                                    String verificationCode, String password,
                                                    String remoteAddress) {
        TenantLoginPolicy policy = activePolicy(tenant);
        String normalizedIdentifier = identifier(identifier);
        if (policy == null || !Boolean.TRUE.equals(policy.getPasswordResetEnabled())
                || !TenantLoginMethod.contains(policy.getPasswordResetMethods(), TenantLoginMethod.EMAIL)
                || !allow(tenant, "reset-complete", normalizedIdentifier, remoteAddress, 5)
                || !validEmail(normalizedIdentifier) || !validPassword(password)
                || selfRegistrationUserService.passwordBlocked(password)) {
            return invalidReset();
        }
        PublicRegistrationStateStore.State state = stateStore.consumeVerified(resetId, tenant,
                normalizedIdentifier, verificationCode).orElse(null);
        User user = userRepository.getByTenantIdAndUsername(tenant, normalizedIdentifier);
        if (state == null || !PublicAccountProcessPurpose.PASSWORD_RESET.code().equals(state.purpose) || user == null) {
            auditPublisher.publish("PUBLIC_PASSWORD_RESET_DENIED", tenant, normalizedIdentifier, false,
                    "verification_or_account");
            return invalidReset();
        }
        if (Boolean.TRUE.equals(policy.getRevokeSessionsAfterReset())) {
            passwordResetSecurityService.revokeTenantCredentials(tenant, user);
        }
        userRepository.updateById(new User().setId(user.getId()).setTenantId(tenant)
                .setPassword(PasswordUtils.encodePassword(password)));
        auditPublisher.publish("PUBLIC_PASSWORD_RESET_COMPLETED", tenant, normalizedIdentifier, true, null);
        return PublicAccountProcessResult.success(Collections.singletonMap("nextAction", "LOGIN"));
    }

    /**
     * 签发验证码并发布对应审计事件
     *
     * @param tenant     租户 ID
     * @param id         流程 ID
     * @param identifier 账号标识
     * @param auditType  审计事件类型
     */
    private void issueCode(String tenant, String id, String identifier, String auditType) {
        stateStore.issueCode(id, tenant, identifier).ifPresent(code -> {
            boolean delivered = verificationDelivery.deliver(tenant, TenantLoginMethod.EMAIL.wireValue(), identifier, code);
            auditPublisher.publish(auditType, tenant, identifier, delivered,
                    delivered ? null : "delivery_unavailable");
            if (!delivered) {
                stateStore.invalidate(id);
            }
        });
    }

    /**
     * 读取启用租户的有效登录策略
     *
     * @param tenant 租户 ID
     * @return 启用租户的有效策略；无策略时返回 {@code null}
     * @throws IllegalArgumentException 租户不存在或禁用时抛出
     */
    private TenantLoginPolicy activePolicy(String tenant) {
        TenantAuthPolicyProjection projection = projectionProvider.projection(tenant);
        if (!projection.tenantEnabled()) {
            throw new IllegalArgumentException("租户不存在");
        }
        return projection.loginPolicy();
    }

    /**
     * 创建注册拒绝响应
     *
     * @return 处理结果
     */
    private static PublicAccountProcessResult invalidRegistration() {
        return PublicAccountProcessResult.invalid(Collections.singletonMap("message", INVALID_MESSAGE));
    }

    /**
     * 判断标识与来源双层限流均允许请求
     *
     * @param tenant          租户 ID
     * @param action          动作标识
     * @param identifier      账号标识
     * @param remoteAddress   来源地址
     * @param identifierLimit 标识维度限制
     * @return 均未超限时返回 {@code true}
     */
    private boolean allow(String tenant, String action, String identifier, String remoteAddress,
                          int identifierLimit) {
        return rateLimiter.allow(tenant, action, identifier, remoteAddress, identifierLimit, RATE_WINDOW)
                && rateLimiter.allow(tenant, action + ":source", null, remoteAddress,
                identifierLimit * 5, RATE_WINDOW);
    }

    /**
     * 创建密码重置拒绝响应
     *
     * @return 处理结果
     */
    private static PublicAccountProcessResult invalidReset() {
        return PublicAccountProcessResult.invalid(Collections.singletonMap("message", RESET_INVALID_MESSAGE));
    }

    /**
     * 创建统一模糊投递响应
     *
     * @return 响应数据
     */
    private static Map<String, Object> genericDelivery() {
        return Collections.singletonMap("message", GENERIC_DELIVERY_MESSAGE);
    }

    /**
     * 判断策略是否允许独立注册
     *
     * @param policy 租户登录策略
     * @return 允许自注册或注册后审批时返回 {@code true}
     */
    private static boolean registrationEnabled(TenantLoginPolicy policy) {
        return registrationMode(policy).allowsIndependentRegistration();
    }

    /**
     * 读取注册模式
     *
     * @param policy 租户登录策略
     * @return 策略为空或值无效时返回 {@code DISABLED}
     */
    private static TenantRegistrationMode registrationMode(TenantLoginPolicy policy) {
        if (policy == null) {
            return TenantRegistrationMode.DISABLED;
        }
        return TenantRegistrationMode.fromCode(policy.getRegistrationMode())
                .orElse(TenantRegistrationMode.DISABLED);
    }

    /**
     * 判断注册方式是否被策略允许
     *
     * @param policy 租户登录策略
     * @param method 期望注册方式
     * @return 允许时返回 {@code true}
     */
    private static boolean registrationMethodAllowed(TenantLoginPolicy policy, TenantLoginMethod method) {
        return policy != null && TenantLoginMethod.contains(policy.getRegistrationMethods(), method);
    }

    /**
     * 校验邮箱标识格式
     *
     * @param value 输入标识
     * @return 格式有效时返回 {@code true}
     */
    private static boolean validEmail(String value) {
        return value != null && value.length() <= 254
                && EMAIL_PATTERN.matcher(value).matches();
    }

    /**
     * 校验账号密码注册的用户名格式
     *
     * <p>用户名不允许使用邮箱形态，避免把未经验证的邮箱写入账号标识。</p>
     *
     * @param value 输入用户名
     * @return 格式有效时返回 {@code true}
     */
    private static boolean validUsername(String value) {
        return value != null && USERNAME_PATTERN.matcher(value).matches() && !value.contains("..");
    }

    /**
     * 校验新密码长度
     *
     * @param value 新密码
     * @return 长度符合要求时返回 {@code true}
     */
    private static boolean validPassword(String value) {
        if (value == null || value.length() < 12 || value.length() > 128) {
            return false;
        }
        return !value.equals(value.toLowerCase(Locale.ROOT)) && !value.equals(value.toUpperCase(Locale.ROOT));
    }

    /**
     * 规范化方式值
     *
     * @param value 输入值
     * @return 去除首尾空白后的小写值
     */
    private static String normalized(String value) {
        return StringUtils.trimToEmpty(value).toLowerCase(Locale.ROOT);
    }

    /**
     * 规范化账号标识
     *
     * @param value 输入标识
     * @return 去除首尾空白后的标识
     */
    private static String identifier(String value) {
        return StringUtils.trimToEmpty(value);
    }

    /**
     * 拆分逗号分隔的方式集合
     *
     * @param value 逗号分隔值
     * @return 小写方式集合
     */
    private static Set<String> split(String value) {
        Set<String> result = new LinkedHashSet<>();
        for (String item : StringUtils.defaultString(value).split(",")) {
            String normalized = normalized(item);
            if (!normalized.isEmpty()) {
                result.add(normalized);
            }
        }
        return result;
    }

}
