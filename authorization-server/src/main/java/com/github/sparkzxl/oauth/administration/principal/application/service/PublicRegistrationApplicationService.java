package com.github.sparkzxl.oauth.administration.principal.application.service;

import java.time.Duration;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountChallengeVO;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountChallengeVerifier;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountOperationJournal;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationCommand;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountRecoveryContact;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountProcessResult;
import com.github.sparkzxl.oauth.administration.principal.domain.model.PublicAccountProcessPurpose;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPolicyProjection;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantAuthPolicyProjectionProvider;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantRegistrationMode;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import org.springframework.stereotype.Service;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCommit;

/**
 * <p>
 * 公共注册与密码重置应用服务
 * </p>
 * <p>
 * 聚合租户策略、匿名限流、验证码状态、用户仓储、审计和撤销待办提交，承载匿名注册与密码重置编排。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Service
public class PublicRegistrationApplicationService {

    private static final Logger log = LoggerFactory.getLogger(PublicRegistrationApplicationService.class);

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
    private final PublicPasswordResetCommit passwordResetCommit;
    private final PublicAccountRequestRateLimiter rateLimiter;
    private final PublicSelfRegistrationUserService selfRegistrationUserService;
    private final PublicAccountChallengeVerifier challengeVerifier;
    private final PublicAccountRecoveryContact recoveryContacts;
    private final PublicAccountOperationJournal operations;

    /**
     * 创建公共注册与密码重置应用服务
     *
     * @param projectionProvider          租户登录页策略投影提供者（租户 + 登录策略）
     * @param userRepository              用户仓储
     * @param stateStore                  公共注册状态存储
     * @param verificationDelivery        验证码发送服务
     * @param auditPublisher              公共注册审计发布器
     * @param passwordResetCommit         密码与撤销待办同库提交端口
     * @param rateLimiter                 公共账号请求限流器
     * @param selfRegistrationUserService 自助注册用户创建服务
     * @param challengeVerifier           可信挑战验证端口，未配置时拒绝真实投递
     * @param recoveryContacts            恢复用途的受控渠道读取端口
     * @param operations                  同库操作记录与同步业务事务边界
     */
    public PublicRegistrationApplicationService(TenantAuthPolicyProjectionProvider projectionProvider,
                                                UserRepository userRepository,
                                                PublicRegistrationStateStore stateStore,
                                                PublicRegistrationVerificationDelivery verificationDelivery,
                                                PublicRegistrationAuditPublisher auditPublisher,
                                                PublicPasswordResetCommit passwordResetCommit,
                                                PublicAccountRequestRateLimiter rateLimiter,
                                                PublicSelfRegistrationUserService selfRegistrationUserService,
                                                PublicAccountChallengeVerifier challengeVerifier,
                                                PublicAccountRecoveryContact recoveryContacts,
                                                PublicAccountOperationJournal operations) {
        this.projectionProvider = projectionProvider;
        this.userRepository = userRepository;
        this.stateStore = stateStore;
        this.verificationDelivery = verificationDelivery;
        this.auditPublisher = auditPublisher;
        this.passwordResetCommit = passwordResetCommit;
        this.rateLimiter = rateLimiter;
        this.selfRegistrationUserService = selfRegistrationUserService;
        this.challengeVerifier = challengeVerifier;
        this.recoveryContacts = recoveryContacts;
        this.operations = operations;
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
        Set<String> methods = split(policy == null ? null : policy.getRegistrationMethods());
        body.put("methods", methods);
        body.put("deliveryAvailable", challengeVerifier.available());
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
        try {
            return doStart(tenant, method, remoteAddress);
        } catch (RuntimeException exception) {
            // 策略/限流/状态任一依赖不可用时 fail-closed：统一限流形态，不区分内部原因，也不泄漏异常细节。
            log.warn("public registration start unavailable, fail closed");
            return PublicAccountProcessResult.throttled(genericDelivery());
        }
    }

    private PublicAccountProcessResult doStart(String tenant, String method, String remoteAddress) {
        TenantLoginPolicy policy = activePolicy(tenant);
        String normalizedMethod = normalized(method);
        Optional<TenantLoginMethod> selectedMethod = TenantLoginMethod.fromWireValue(normalizedMethod);
        if (!allow(tenant, "registration-start", null, remoteAddress, 10)
                || !registrationEnabled(policy)
                || !selectedMethod.isPresent()
                || !selectedMethod.get().isRegistrationRuntimeEnabled()
                || !registrationMethodAllowed(policy, selectedMethod.get())) {
            return invalidRegistration();
        }
        String id = stateStore.create(tenant, normalizedMethod, PublicAccountProcessPurpose.REGISTRATION.code());
        auditPublisher.publish("PUBLIC_REGISTRATION_STARTED", tenant, null, true, null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("registrationId", id);
        result.put("expiresIn", 600);
        attachChallenge(tenant, PublicAccountProcessPurpose.REGISTRATION.code(), id, result);
        return PublicAccountProcessResult.success(result);
    }

    /**
     * 签发独立注册验证码
     *
     * @param tenant            租户 ID
     * @param registrationId    注册流程 ID
     * @param identifier        账号标识
     * @param challengeResponse 不可信挑战响应，缺失或未验证不能投递
     * @param remoteAddress     来源地址
     * @return 验证码签发结果
     */
    public PublicAccountProcessResult issueRegistrationCode(String tenant, String registrationId,
                                                            String identifier, String challengeResponse, String remoteAddress) {
        TenantLoginPolicy policy = activePolicy(tenant);
        String normalizedIdentifier = identifier(identifier);
        if (!allow(tenant, "registration-code", normalizedIdentifier, remoteAddress, 3)
                || !registrationEnabled(policy)
                || !registrationMethodAllowed(policy, TenantLoginMethod.EMAIL)
                || !validEmail(normalizedIdentifier)) {
            return PublicAccountProcessResult.throttled(genericDelivery());
        }
        if (!challengeAccepted(tenant, PublicAccountProcessPurpose.REGISTRATION.code(), registrationId,
                "SEND_CODE", challengeResponse, remoteAddress)) {
            return PublicAccountProcessResult.accepted(genericDelivery());
        }
        issueCode(tenant, registrationId, normalizedIdentifier, PublicAccountProcessPurpose.REGISTRATION,
                "PUBLIC_REGISTRATION_CODE_REQUESTED");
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
        TenantLoginMethod selectedMethod = registrationMethod(normalizedIdentifier, verificationCode);
        // 密码注册同样先初始化受保护流程；未接入挑战供应商时完全不引入外部挑战依赖。
        if (StringUtils.isBlank(registrationId)) {
            return invalidRegistration();
        }
        boolean validIdentifier = selectedMethod == TenantLoginMethod.PASSWORD
                ? validUsername(normalizedIdentifier) : validEmail(normalizedIdentifier);
        if (!allow(tenant, "registration-complete", normalizedIdentifier, remoteAddress, 10)
                || !validIdentifier || !validPassword(password)
                || selfRegistrationUserService.passwordBlocked(password)
                || !TERMS_VERSION.equals(termsVersion) || !Boolean.parseBoolean(termsAccepted)
                || !registrationEnabled(policy) || selectedMethod == null
                || !registrationMethodAllowed(policy, selectedMethod)) {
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
        List<String> registrationFields = Arrays.asList(password, TERMS_VERSION, "true",
                registrationUserType, String.valueOf(approvalRequired));
        PublicRegistrationStateStore.State state = selectedMethod == TenantLoginMethod.PASSWORD
                ? stateStore.claimPasswordProcessing(registrationId, tenant, normalizedIdentifier,
                        PublicAccountProcessPurpose.REGISTRATION.code(), selectedMethod.wireValue(),
                        registrationFields).orElse(null)
                : stateStore.claimProcessing(registrationId, tenant, normalizedIdentifier, verificationCode,
                        PublicAccountProcessPurpose.REGISTRATION.code(), selectedMethod.wireValue(),
                        registrationFields).orElse(null);
        if (state == null) {
            return invalidRegistration();
        }
        try {
            Optional<PublicAccountOperationResult> committed = operations.completed(tenant,
                    PublicAccountProcessPurpose.REGISTRATION.code(), registrationId);
            if (committed.isPresent()) {
                return committedRegistration(committed.get());
            }
        } catch (RuntimeException unavailable) {
            return invalidRegistration();
        }
        if (userRepository.getByTenantIdAndUsername(tenant, normalizedIdentifier) != null) {
            auditPublisher.publish("PUBLIC_REGISTRATION_DUPLICATE", tenant, normalizedIdentifier, true, null);
            return duplicateRegistration();
        }
        PublicAccountOperationResult committed;
        try {
            PublicAccountOperationCommand command = new PublicAccountOperationCommand(tenant,
                    PublicAccountProcessPurpose.REGISTRATION.code(), registrationId, state.verifierVersion,
                    Base64.getDecoder().decode(state.verifierSalt), Base64.getDecoder().decode(state.requestVerifier),
                    state.expiresAt);
            committed = operations.execute(command, version -> {
                // 已提交记录先于本回调返回；不能在事务外按账号存在性否定已完成操作的重试。
                if (userRepository.getByTenantIdAndUsername(tenant, normalizedIdentifier) != null) {
                    throw new IllegalStateException("public registration unavailable");
                }
                User user = selfRegistrationUserService.create(tenant, normalizedIdentifier, password,
                        !approvalRequired, TERMS_VERSION, selectedMethod, registrationUserType)
                        .orElseThrow(() -> new IllegalStateException("public registration unavailable"));
                return new PublicAccountOperationResult(approvalRequired ? "PENDING_APPROVAL" : "ACTIVE", user.getId());
            });
        } catch (RuntimeException unavailable) {
            // 事务已回滚或结果未知；保留 PROCESSING，同绑定重试或只读恢复，不回显数据库异常。
            return invalidRegistration();
        }
        auditPublisher.publish("PUBLIC_REGISTRATION_COMPLETED", tenant, normalizedIdentifier, true, null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", committed.getResultCode());
        result.put("nextAction", "PENDING_APPROVAL".equals(committed.getResultCode()) ? "WAIT_FOR_APPROVAL" : "LOGIN");
        return PublicAccountProcessResult.created(result);
    }

    /**
     * 返回已提交操作记录的最小注册结果；同一流程恢复不得因账号已存在改写历史。
     *
     * @param committed 同绑定操作记录
     * @return 创建语义响应
     */
    private static PublicAccountProcessResult committedRegistration(PublicAccountOperationResult committed) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", committed.getResultCode());
        result.put("nextAction", "PENDING_APPROVAL".equals(committed.getResultCode())
                ? "WAIT_FOR_APPROVAL" : "LOGIN");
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
        try {
            return doResetStart(tenant, identifier, remoteAddress);
        } catch (RuntimeException exception) {
            // 策略/限流/状态任一依赖不可用时 fail-closed：统一限流形态，不区分内部原因，也不泄漏异常细节。
            log.warn("public password reset start unavailable, fail closed");
            return PublicAccountProcessResult.throttled(genericDelivery());
        }
    }

    private PublicAccountProcessResult doResetStart(String tenant, String identifier, String remoteAddress) {
        TenantLoginPolicy policy = activePolicy(tenant);
        String normalizedIdentifier = identifier(identifier);
        if (policy == null || !Boolean.TRUE.equals(policy.getPasswordResetEnabled())
                || !Boolean.TRUE.equals(policy.getRevokeSessionsAfterReset())
                || !TenantLoginMethod.contains(policy.getPasswordResetMethods(), TenantLoginMethod.EMAIL)) {
            return invalidReset();
        }
        if (!validEmail(normalizedIdentifier)
                || !allow(tenant, "reset-start", normalizedIdentifier, remoteAddress, 5)) {
            return invalidReset();
        }
        User subject = userRepository.getByTenantIdAndUsername(tenant, normalizedIdentifier);
        String channel = recoveryEmail(subject, tenant);
        String id = stateStore.createReset(tenant, normalizedIdentifier,
                channel == null ? null : subject.getId(), channel == null ? null : subject.getVersion(), channel);
        auditPublisher.publish("PUBLIC_PASSWORD_RESET_STARTED", tenant, normalizedIdentifier, true, null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("resetId", id);
        result.put("expiresIn", 600);
        attachChallenge(tenant, PublicAccountProcessPurpose.PASSWORD_RESET.code(), id, result);
        return PublicAccountProcessResult.success(result);
    }

    /**
     * 签发密码重置验证码
     *
     * @param tenant            租户 ID
     * @param resetId           密码重置流程 ID
     * @param identifier        账号标识
     * @param challengeResponse 不可信挑战响应，缺失或未验证不能投递
     * @param remoteAddress     来源地址
     * @return 验证码签发结果
     */
    public PublicAccountProcessResult resetCode(String tenant, String resetId, String identifier,
                                                String challengeResponse, String remoteAddress) {
        TenantLoginPolicy policy = activePolicy(tenant);
        String normalizedIdentifier = identifier(identifier);
        if (allow(tenant, "reset-code", normalizedIdentifier, remoteAddress, 3)
                && policy != null && Boolean.TRUE.equals(policy.getPasswordResetEnabled())
                && Boolean.TRUE.equals(policy.getRevokeSessionsAfterReset())
                && TenantLoginMethod.contains(policy.getPasswordResetMethods(), TenantLoginMethod.EMAIL)
                && validEmail(normalizedIdentifier)
                && challengeAccepted(tenant, PublicAccountProcessPurpose.PASSWORD_RESET.code(), resetId,
                        "SEND_CODE", challengeResponse, remoteAddress)) {
            PublicRegistrationStateStore.State state = stateStore.resetState(resetId, tenant, normalizedIdentifier)
                    .orElse(null);
            User subject = state == null || state.subjectId == null ? null
                    : userRepository.getActiveRecoverySubject(tenant, state.subjectId);
            String channel = state != null && recoveryVersionMatches(state, subject) ? recoveryEmail(subject, tenant) : null;
            // 虚拟流程同样预留验证码预算，不通过状态消失暴露账号存在性。
            stateStore.issueCode(resetId, tenant, normalizedIdentifier,
                    PublicAccountProcessPurpose.PASSWORD_RESET.code(), TenantLoginMethod.EMAIL.wireValue())
                    .ifPresent(code -> {
                        if (channel != null && stateStore.matchesRecoveryChannel(state, channel)) {
                            boolean delivered = verificationDelivery.deliver(tenant, TenantLoginMethod.EMAIL.wireValue(),
                                    channel, code);
                            auditPublisher.publish("PUBLIC_PASSWORD_RESET_CODE_REQUESTED", tenant, normalizedIdentifier,
                                    delivered, delivered ? null : "delivery_unavailable");
                        }
                    });
        }
        return PublicAccountProcessResult.accepted(genericDelivery());
    }

    /**
     * 固定请求证明并提交密码与撤销待办
     *
     * @param tenant           租户 ID
     * @param resetId          密码重置流程 ID
     * @param identifier       账号标识
     * @param verificationCode 验证码
     * @param password         新密码
     * @param remoteAddress    来源地址
     * @return 提交后的等待撤销结果，或统一拒绝；不表示旧凭据已失效
     */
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
        // 公开重置必须完成旧凭据撤销；尚不支持跳过撤销的租户策略，不降级为旧同步删除。
        if (!Boolean.TRUE.equals(policy.getRevokeSessionsAfterReset())) {
            return invalidReset();
        }
        PublicRegistrationStateStore.State state = stateStore.claimProcessing(resetId, tenant,
                normalizedIdentifier, verificationCode, PublicAccountProcessPurpose.PASSWORD_RESET.code(),
                TenantLoginMethod.EMAIL.wireValue(), Arrays.asList(password, "REVOKE_REQUIRED_V1")).orElse(null);
        if (state == null || state.subjectId == null || state.subjectVersion == null) {
            return invalidReset();
        }
        try {
            PublicAccountOperationCommand command = new PublicAccountOperationCommand(tenant,
                    PublicAccountProcessPurpose.PASSWORD_RESET.code(), resetId, state.verifierVersion,
                    Base64.getDecoder().decode(state.verifierSalt), Base64.getDecoder().decode(state.requestVerifier),
                    state.expiresAt);
            // 已提交重试先于读取已变更用户版本；这里只读最小结果，不再改密或撤销。
            Optional<PublicAccountOperationResult> completed = operations.completed(tenant,
                    PublicAccountProcessPurpose.PASSWORD_RESET.code(), resetId);
            if (completed.isPresent()) {
                return "PASSWORD_RESET".equals(completed.get().getResultCode()) ? resetPending() : invalidReset();
            }
            User user = userRepository.getActiveRecoverySubject(tenant, state.subjectId);
            String channel = recoveryVersionMatches(state, user) ? recoveryEmail(user, tenant) : null;
            if (channel == null || !stateStore.matchesRecoveryChannel(state, channel)) {
                return invalidReset();
            }
            PublicAccountOperationResult committed = passwordResetCommit.commit(command, state.subjectId,
                    state.subjectVersion, user.getEmail(), PasswordUtils.encodePassword(password));
            if (!"PASSWORD_RESET".equals(committed.getResultCode())) {
                return invalidReset();
            }
        } catch (RuntimeException unavailable) {
            // 保留 PROCESSING；事务失败或确认丢失均不能删除证明、退还预算或宣称可登录。
            return invalidReset();
        }
        auditPublisher.publish("PUBLIC_PASSWORD_RESET_COMMITTED", tenant, normalizedIdentifier, true, null);
        return resetPending();
    }

    /** 只表示同库提交完成；真实撤销未验收前不得返回 LOGIN。 */
    private static PublicAccountProcessResult resetPending() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "PASSWORD_RESET_PENDING");
        result.put("nextAction", "WAIT_FOR_REVOCATION");
        return PublicAccountProcessResult.success(result);
    }

    /** 其他流程改密或资料变更后，旧流程不得使用新读取的版本重新获得写权限。 */
    private static boolean recoveryVersionMatches(PublicRegistrationStateStore.State state, User subject) {
        return subject != null && state.subjectId != null && state.subjectId.equals(subject.getId())
                && state.subjectVersion != null && state.subjectVersion.equals(subject.getVersion());
    }

    /** 恢复渠道只来自同租户启用用户的已验证邮箱；旧无绑定流程不能重置。 */
    private String recoveryEmail(User user, String tenant) {
        if (user == null || user.getId() == null || !tenant.equals(user.getTenantId())
                || !Boolean.TRUE.equals(user.getStatus()) || !Boolean.TRUE.equals(user.getEmailVerified())
                || user.getVersion() == null) {
            return null;
        }
        try {
            String channel = recoveryContacts.verifiedEmail(tenant, user.getId()).orElse(null);
            return validEmail(channel) ? channel : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /** 供应商异常不能放行或转为真实邮件投递，不把上游响应写入公开错误。 */
    private boolean challengeAccepted(String tenant, String purpose, String flowId, String action,
                                      String response, String address) {
        try {
            return challengeVerifier.verify(tenant, purpose, flowId, action, response, address);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    /**
     * 在流程启动结果内联下发挑战；未启用或签发失败时仅标注必需位，
     * 后续发码动作在挑战门槛处保持关闭。
     *
     * @param tenant 租户 ID
     * @param purpose 流程用途
     * @param flowId 权威流程 ID
     * @param result 待回填的启动结果
     */
    private void attachChallenge(String tenant, String purpose, String flowId, Map<String, Object> result) {
        boolean required = challengeVerifier.available();
        result.put("challengeRequired", required);
        if (!required) {
            return;
        }
        try {
            PublicAccountChallengeVO challenge = challengeVerifier.issue(tenant, purpose, flowId, "SEND_CODE");
            if (challenge != null) {
                result.put("challenge", challenge);
            }
        } catch (RuntimeException exception) {
            // 签发异常按未下发处理：前端无法取得挑战，发码门槛保持关闭。
        }
    }

    /**
     * 签发验证码并发布对应审计事件
     *
     * @param tenant     租户 ID
     * @param id         流程 ID
     * @param identifier 账号标识
     * @param purpose    入口固定用途，发码前在权威状态核验
     * @param auditType  审计事件类型
     */
    private void issueCode(String tenant, String id, String identifier, PublicAccountProcessPurpose purpose,
                           String auditType) {
        stateStore.issueCode(id, tenant, identifier, purpose.code(), TenantLoginMethod.EMAIL.wireValue()).ifPresent(code -> {
            boolean delivered = verificationDelivery.deliver(tenant, TenantLoginMethod.EMAIL.wireValue(), identifier, code);
            auditPublisher.publish(auditType, tenant, identifier, delivered,
                    delivered ? null : "delivery_unavailable");
            // 投递失败或结果未知均保留已消耗预算与硬截止，禁止通过重建流程退还预算。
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
     * 创建用户名已存在的明确注册响应
     *
     * @return 最小明确提示
     */
    private static PublicAccountProcessResult duplicateRegistration() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "USERNAME_EXISTS");
        result.put("message", "用户名已存在");
        return PublicAccountProcessResult.success(result);
    }

    /**
     * 按账号形态选择当前运行时支持的注册方式
     *
     * @param identifier       用户名或邮箱
     * @param verificationCode 邮箱验证码
     * @return 密码或邮箱注册方式；无效组合返回空
     */
    private static TenantLoginMethod registrationMethod(String identifier, String verificationCode) {
        if (validUsername(identifier)) {
            return StringUtils.isBlank(verificationCode) ? TenantLoginMethod.PASSWORD : null;
        }
        if (validEmail(identifier)) {
            return StringUtils.isNotBlank(verificationCode) ? TenantLoginMethod.EMAIL : null;
        }
        return null;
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
