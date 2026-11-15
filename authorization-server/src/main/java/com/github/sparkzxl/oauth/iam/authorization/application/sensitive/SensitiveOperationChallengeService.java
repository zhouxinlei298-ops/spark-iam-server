package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import com.github.sparkzxl.iam.core.assurance.FactorEvidence;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationRequest;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidence;
import com.github.sparkzxl.iam.server.operation.SensitiveOperation;
import com.github.sparkzxl.iam.server.operation.SensitiveOperationRequirement;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.SensitiveOperationException;
import com.github.sparkzxl.iam.core.assurance.FactorCategory;
import com.github.sparkzxl.oauth.iam.authorization.application.port.AdminAuthenticatedIdentityProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.port.StepUpKnowledgeVerifier;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SensitiveOperationSwitchPort;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * 敏感操作步进挑战服务：挑战创建与因子验证（051 方案 §4.3-§4.5、§4.9）。
 *
 * <p>创建顺序 = 场景解析 → 可达性前置校验（因子、ACR、会话新鲜度）→ 限流 →
 * 哈希计算 → SMS 发码 → Lua 原子保存（作旧+建新）；验证顺序 = 挑战加载 →
 * 因子校验（失败计次 ≤5）→ 挑战即焚 → adapter.confirm 产一次性证据。
 * 全部失败路径 fail-closed 并出审计。</p>
 *
 * <p>租户绑定：挑战键绑定工作租户（切换即失效，B7）；确认与证据绑定主体归属租户
 * （框架 assertIdentity 要求）。操作哈希由服务端按注册表声明计算，前端不接触。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class SensitiveOperationChallengeService {

    /**
     * 挑战窗口（D2 常量）。
     */
    public static final Duration CHALLENGE_WINDOW = Duration.ofMinutes(5);
    /**
     * 证据窗口：验证成功后一次性证据的有效期。
     */
    public static final Duration EVIDENCE_WINDOW = Duration.ofMinutes(5);
    /**
     * 单挑战最大验证失败次数（D2 常量）。
     */
    public static final int MAX_ATTEMPTS = 5;
    /**
     * 挑战创建限流：次数 / 分钟 / 主体（D2 常量）。
     */
    public static final int CREATE_RATE_LIMIT = 5;
    /**
     * 主体级全局验证失败阈值：窗口内达到即进入冷却（D9 常量）。
     */
    public static final int GLOBAL_FAILURE_THRESHOLD = 10;
    /**
     * 全局失败计数窗口：5 分钟。
     */
    public static final Duration GLOBAL_FAILURE_WINDOW = Duration.ofMinutes(5);
    /**
     * 全局验证冷却时长：15 分钟（D9 常量）。
     */
    public static final Duration GLOBAL_COOLDOWN = Duration.ofMinutes(15);

    private static final String METHOD_TOTP = "TOTP";
    private static final String METHOD_SMS_OTP = "SMS_OTP";
    private static final String METHOD_WEBAUTHN = "WEBAUTHN";

    private final SensitiveOperationChallengeStore challengeStore;
    private final SensitiveOperationEvidenceTracker evidenceTracker;
    private final ApolloSensitiveOperationPolicy policy;
    private final ApolloSensitiveOperationConfirmationAdapter confirmationAdapter;
    private final SensitiveOperationFactorService factorService;
    private final SensitiveOperationAuditPublisher auditPublisher;
    private final AdminAuthenticatedIdentityProvider identityProvider;
    private final CurrentTenantProvider currentTenantProvider;
    private final SensitiveOperationTargetLabelProvider targetLabelProvider;
    private final SensitiveOperationSwitchPort operationSwitch;
    private final StepUpKnowledgeVerifier knowledgeVerifier;
    private final Clock clock;

    /**
     * 创建步进挑战服务。
     *
     * @param challengeStore       挑战存储
     * @param evidenceTracker      证据追踪
     * @param policy               确认策略
     * @param confirmationAdapter  确认适配器
     * @param factorService        因子服务
     * @param auditPublisher       审计发布器
     * @param identityProvider     管理面身份端口
     * @param currentTenantProvider 工作租户端口
     * @param targetLabelProvider  操作目标展示标签端口（摘要信任锚）
     * @param operationSwitch      总开关端口（调用期读取，Nacos 热重绑免重启）
     * @param knowledgeVerifier    步进知识因子校验端口（principal 域适配器）
     * @param clock                时钟
     */
    public SensitiveOperationChallengeService(SensitiveOperationChallengeStore challengeStore,
                                              SensitiveOperationEvidenceTracker evidenceTracker,
                                              ApolloSensitiveOperationPolicy policy,
                                              ApolloSensitiveOperationConfirmationAdapter confirmationAdapter,
                                              SensitiveOperationFactorService factorService,
                                              SensitiveOperationAuditPublisher auditPublisher,
                                              AdminAuthenticatedIdentityProvider identityProvider,
                                              CurrentTenantProvider currentTenantProvider,
                                              SensitiveOperationTargetLabelProvider targetLabelProvider,
                                              SensitiveOperationSwitchPort operationSwitch,
                                              StepUpKnowledgeVerifier knowledgeVerifier,
                                              Clock clock) {
        this.challengeStore = challengeStore;
        this.evidenceTracker = evidenceTracker;
        this.policy = policy;
        this.confirmationAdapter = confirmationAdapter;
        this.factorService = factorService;
        this.auditPublisher = auditPublisher;
        this.identityProvider = identityProvider;
        this.currentTenantProvider = currentTenantProvider;
        this.targetLabelProvider = targetLabelProvider;
        this.operationSwitch = operationSwitch;
        this.knowledgeVerifier = knowledgeVerifier;
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    /**
     * 创建挑战。
     *
     * @param operationTypeName 场景名称（注册表枚举名）
     * @param operationReference 操作引用
     * @param params            请求参数（原始值；服务端归一并计算哈希）
     * @param preferredMethod   首选验证方法；可空，默认按策略
     * @return 挑战视图
     * @throws SensitiveOperationException 全部拒绝路径（含审计）见 §7 矩阵
     */
    public SensitiveOperationChallengeView createChallenge(String operationTypeName,
                                                           String operationReference,
                                                           Map<String, String> params,
                                                           String preferredMethod) {
        if (!operationSwitch.enabled()) {
            // 总开关关闭（0013 §4）：最前置短路，不出 REJECTED 审计、不计创建限流（D1），
            // 也不触达任何 Redis 脚本（生产集群 Proxy 下 CROSSSLOT 随之不可能触发）。
            log.info("Sensitive operation chain is disabled, short-circuiting challenge creation: {}",
                    operationTypeName);
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_DISABLED,
                    "sensitive operation is disabled");
        }
        SensitiveOperationType type = SensitiveOperationType.parse(operationTypeName);
        if (type == null) {
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                    "sensitive operation type is not registered");
        }
        if (operationReference == null || operationReference.trim().isEmpty()) {
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                    "operation reference is required");
        }
        String reference = operationReference.trim();
        AuthenticatedIdentity identity = identityProvider.requiredIdentity();
        String homeTenant = identity.principal().tenantId();
        String subject = identity.principal().subject();
        String workTenant = currentTenantProvider.currentTenantId();
        long userId = userId(subject);
        String clientId = identityProvider.requiredClientId();

        SensitiveOperationRequirement requirement;
        try {
            requirement = policy.evaluate(type, reference);
        } catch (IllegalStateException exception) {
            // 部署未注册该 Tier 可用的任何方法（如 Tier-1 无 WEBAUTHN）：输码也必然失败，fail-closed。
            // 审计 reason 细分（0013 §1.1）：部署缺口，与会话态问题区分。
            auditPublisher.rejected(workTenant, subject, clientId, type.name(), reference,
                    ApolloSensitiveOperationPolicy.POLICY_VERSION, "DEPLOYMENT");
            throw new SensitiveOperationException(
                    SensitiveOperationErrorCode.SENSITIVE_OPERATION_ACR_UNAVAILABLE,
                    "required assurance is unreachable in this deployment");
        }

        // 051 评审修复：创建限流前置于可达性校验——无因子主体的无限拒绝请求不再绕过
        // 配额向审计出箱灌 REJECTED 事件；首个 5 次请求内 FACTOR_REQUIRED/ACR_UNAVAILABLE
        // 语义不变，超限后统一 429。
        if (!challengeStore.tryAcquireCreateQuota(subject, CREATE_RATE_LIMIT,
                Duration.ofMinutes(1).toMillis())) {
            auditPublisher.rejected(workTenant, subject, clientId, type.name(), reference,
                    requirement.policyVersion(), "RATE_LIMITED");
            throw new SensitiveOperationException(
                    SensitiveOperationErrorCode.SENSITIVE_OPERATION_RATE_LIMITED,
                    "challenge creation is rate limited");
        }

        // 策略 allowedMethods 已按 Tier 收敛（Tier-1 仅强因子方法）：交集为空即本操作无可用因子，
        // 携带 bindableMethods 引导前端内嵌绑定能满足本操作的因子（R4：Tier-1 引导 Passkey 而非 TOTP）。
        Set<String> available = factorService.availablePossessionMethods(homeTenant, userId);
        Set<String> possession = orderedIntersection(available, requirement.allowedMethods());
        if (possession.isEmpty()) {
            auditPublisher.rejected(workTenant, subject, clientId, type.name(), reference,
                    requirement.policyVersion(), "FACTOR_REQUIRED");
            throw factorRequired(requirement.allowedMethods());
        }
        // 0013 §3.3：分支 A 死路整体移除——知识步需求改为验证期按所选方法判定（§3.6），
        // 创建期仅按默认方法口径下发 hint 供前端预置交互阶段，不再抛 ACR_UNAVAILABLE。
        String defaultMethod = possession.contains(preferredMethod) ? preferredMethod
                : (possession.contains(requirement.defaultMethod()) ? requirement.defaultMethod()
                        : possession.iterator().next());
        boolean knowledgeRequiredHint =
                knowledgeRequired(defaultMethod, requirement, identity, clientId);
        Map<String, String> canonicalParams = canonicalizeParams(type, params);
        String operationHash = SensitiveOperationHashCalculator.compute(type.name(), reference,
                type.hashParams(), params);
        Instant now = Instant.now(clock);

        if (METHOD_SMS_OTP.equals(defaultMethod)) {
            factorService.sendSmsCode(homeTenant, userId, subject);
        }

        // WEBAUTHN 在可用方法内时即时签发断言选项（软降级：仪式配置缺失则剔除该方法）。
        java.util.Map<String, Object> webauthnOptions = null;
        String challengeId = UUID.randomUUID().toString();
        if (possession.contains(METHOD_WEBAUTHN)) {
            try {
                webauthnOptions = factorService.beginWebAuthn(homeTenant, subject, clientId,
                        identity, challengeId);
            } catch (SensitiveOperationException exception) {
                if (SensitiveOperationErrorCode.SENSITIVE_OPERATION_ACR_UNAVAILABLE == exception.getErrorCode()) {
                    // 部署未装配 WebAuthn 仪式栈：Tier-1 永远无法满足。不要降级成「去绑定 Passkey」的
                    // FACTOR_REQUIRED（用户绑了也没用），按 ACR 不可达 fail-closed。
                    log.info("WebAuthn ceremony stack is unavailable for step-up");
                    auditPublisher.rejected(workTenant, subject, clientId, type.name(), reference,
                            requirement.policyVersion(), "DEPLOYMENT");
                    throw new SensitiveOperationException(
                            SensitiveOperationErrorCode.SENSITIVE_OPERATION_ACR_UNAVAILABLE,
                            "required assurance is unreachable in this deployment", exception, null);
                }
                log.info("WebAuthn ceremony unavailable for step-up, degrading methods: {}",
                        exception.getMessage());
                possession.remove(METHOD_WEBAUTHN);
                if (possession.isEmpty()) {
                    auditPublisher.rejected(workTenant, subject, clientId, type.name(), reference,
                            requirement.policyVersion(), "FACTOR_REQUIRED");
                    throw factorRequired(requirement.allowedMethods());
                }
                if (METHOD_WEBAUTHN.equals(defaultMethod)) {
                    defaultMethod = possession.iterator().next();
                }
            } catch (RuntimeException exception) {
                log.info("WebAuthn ceremony unavailable for step-up, degrading methods: {}",
                        exception.getMessage());
                possession.remove(METHOD_WEBAUTHN);
                if (possession.isEmpty()) {
                    auditPublisher.rejected(workTenant, subject, clientId, type.name(), reference,
                            requirement.policyVersion(), "FACTOR_REQUIRED");
                    throw factorRequired(requirement.allowedMethods());
                }
                if (METHOD_WEBAUTHN.equals(defaultMethod)) {
                    defaultMethod = possession.iterator().next();
                }
            }
        }

        // 摘要信任锚：服务端按已绑定的引用解析可辨识标签（如「姓名（账号）」），解析不到回落原始引用。
        String summaryTarget = targetLabelProvider == null ? reference : targetLabelProvider.label(type, reference).orElse(reference);
        SensitiveOperationChallenge challenge = new SensitiveOperationChallenge(
                challengeId, workTenant, subject, type.name(), reference,
                canonicalParams, operationHash, possession, defaultMethod,
                type.renderSummary(summaryTarget), now, now.plus(CHALLENGE_WINDOW));
        challengeStore.save(challenge);
        auditPublisher.challengeCreated(workTenant, subject, clientId, type.name(), reference,
                requirement.policyVersion());
        return new SensitiveOperationChallengeView(challenge.getChallengeId(),
                new LinkedHashSet<>(possession), defaultMethod, challenge.getExpiresAt(),
                challenge.getSummary(), webauthnOptions, knowledgeRequiredHint);
    }

    /**
     * 验证挑战并产出一次性执行证据。
     *
     * @param challengeId 挑战标识
     * @param method      验证方法；可空时用挑战默认方法
     * @param code        验证码
     * @return 验证结果
     * @throws SensitiveOperationException 码错（含剩余次数）、挑战失效等拒绝路径
     */
    public SensitiveOperationVerifyView verifyChallenge(String challengeId, String method,
                                                        String code, String assertionJson) {
        if (!operationSwitch.enabled()) {
            // 总开关关闭：存量在途挑战一并短路，杜绝「关开关瞬间旧挑战 mint 证据」（0013 §4.2）。
            log.info("Sensitive operation chain is disabled, short-circuiting challenge verification");
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_DISABLED,
                    "sensitive operation is disabled");
        }
        if (challengeId == null || challengeId.trim().isEmpty()) {
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                    "challenge id is required");
        }
        AuthenticatedIdentity identity = identityProvider.requiredIdentity();
        String homeTenant = identity.principal().tenantId();
        String subject = identity.principal().subject();
        String workTenant = currentTenantProvider.currentTenantId();
        String clientId = identityProvider.requiredClientId();

        if (challengeStore.isCoolingDown(subject)) {
            // D9 全局冷却：跨挑战失败频控，防反复建挑战摊薄暴力成本。
            auditPublisher.rejected(workTenant, subject, clientId, "UNKNOWN", null,
                    ApolloSensitiveOperationPolicy.POLICY_VERSION, "RATE_LIMITED_COOLDOWN");
            throw new SensitiveOperationException(
                    SensitiveOperationErrorCode.SENSITIVE_OPERATION_RATE_LIMITED,
                    "verification is cooling down");
        }
        SensitiveOperationChallenge challenge = challengeStore
                .find(workTenant, subject, challengeId.trim())
                .orElseThrow(this::challengeExpired);
        String selectedMethod = method == null || method.trim().isEmpty()
                ? challenge.getDefaultMethod() : method.trim();
        if (!challenge.getMethods().contains(selectedMethod)) {
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                    "verification method is not available for this challenge");
        }
        // 0013 §3.6：按所选方法重算知识步需求（方法切换可能改变判定，每入口重算不缓存）。
        // 为真且未验过 → KNOWLEDGE_REQUIRED：不焚挑战、不计失败次数、不出 REJECTED 审计
        // （流程前置而非验证失败），前端切 knowledge 阶段补密码后重入。
        SensitiveOperationRequirement gateRequirement = requirementFor(challenge);
        if (knowledgeRequired(selectedMethod, gateRequirement, identity, clientId)
                && challenge.getKnowledgeVerifiedAt() == null) {
            throw new SensitiveOperationException(
                    SensitiveOperationErrorCode.SENSITIVE_OPERATION_KNOWLEDGE_REQUIRED,
                    "knowledge verification is required before factor verification", null,
                    knowledgeGateDetails(challenge, gateRequirement, identity, clientId));
        }
        // 051 评审修复：code 按方法校验——WEBAUTHN 以断言替代验证码（DTO 不再无条件强校验
        // 6 位码），其余方法仍必须为 6 位数字。
        if (METHOD_WEBAUTHN.equals(selectedMethod)) {
            if (assertionJson == null || assertionJson.trim().isEmpty()) {
                throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                        "webauthn assertion is required");
            }
        } else if (code == null || !code.trim().matches("[0-9]{6}")) {
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                    "challenge id and six-digit code are required");
        }

        Instant now = Instant.now(clock);
        FactorEvidence possession;
        try {
            if (METHOD_WEBAUTHN.equals(selectedMethod)) {
                if (assertionJson == null || assertionJson.trim().isEmpty()) {
                    throw new SensitiveOperationException(
                            SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                            "webauthn assertion is required");
                }
                possession = factorService.verifyWebAuthn(homeTenant, subject, clientId, identity,
                        challenge.getChallengeId(), assertionJson);
            } else if (METHOD_SMS_OTP.equals(selectedMethod)) {
                possession = factorService.verifySms(homeTenant, userId(subject), subject, clientId,
                        code.trim());
            } else {
                possession = factorService.verifyTotp(homeTenant, userId(subject), subject, clientId,
                        code.trim());
            }
        } catch (SensitiveOperationException exception) {
            if (SensitiveOperationErrorCode.SENSITIVE_OPERATION_CODE_INVALID
                    != exception.getErrorCode()) {
                throw exception;
            }
            int attempts = challengeStore.recordFailedAttempt(workTenant, subject,
                    challenge.getChallengeId(), MAX_ATTEMPTS);
            // 051 评审修复：D9 全局失败计数先于超限短路——此前第 5 次失败不计入全局
            // 计数，跨挑战摊薄暴力成本的计算存在一轮缺口。
            if (challengeStore.recordGlobalFailure(subject, GLOBAL_FAILURE_THRESHOLD,
                    GLOBAL_FAILURE_WINDOW.toMillis(), GLOBAL_COOLDOWN.toMillis())) {
                auditPublisher.rejected(workTenant, subject, clientId, challenge.getOperationType(),
                        challenge.getOperationReference(), ApolloSensitiveOperationPolicy.POLICY_VERSION,
                        "RATE_LIMITED_COOLDOWN");
            }
            if (attempts >= MAX_ATTEMPTS) {
                auditPublisher.rejected(workTenant, subject, clientId, challenge.getOperationType(),
                        challenge.getOperationReference(), ApolloSensitiveOperationPolicy.POLICY_VERSION,
                        "CODE_INVALID_MAX_ATTEMPTS");
                throw challengeExpired();
            }
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_CODE_INVALID,
                    "verification code is invalid", exception,
                    remainingAttempts(MAX_ATTEMPTS - attempts));
        }

        SensitiveOperationChallenge consumed = challengeStore
                .consume(workTenant, subject, challenge.getChallengeId())
                .orElseThrow(this::challengeExpired);

        SensitiveOperationType consumedType = SensitiveOperationType
                .parse(consumed.getOperationType());
        if (consumedType == null) {
            throw challengeExpired();
        }
        SensitiveOperationRequirement requirement = policy.evaluate(consumedType,
                consumed.getOperationReference());
        List<FactorEvidence> evidence = new ArrayList<>();
        if (consumed.getKnowledgeVerifiedAt() != null) {
            // 0013 §3.6：知识步密码证据替代会话知识证据；verifiedAt=knowledgeVerifiedAt 必然
            // 晚于会话认证时间，框架新鲜度锚点（§5）随之重置。allowedMethods 不含 PASSWORD，
            // trustedMethods 仍只把持有方法计入 amr——无契约变化。
            evidence.add(new FactorEvidence(subject, homeTenant, clientId, "PASSWORD",
                    Collections.singleton(FactorCategory.KNOWLEDGE), false,
                    consumed.getKnowledgeVerifiedAt()));
        } else {
            factorService.knowledgeEvidence(identity, clientId).ifPresent(evidence::add);
        }
        evidence.add(possession);

        SensitiveOperation operation = new SensitiveOperation(TenantId.of(homeTenant), subject,
                consumed.getOperationType(), consumed.getOperationReference(),
                consumed.getOperationHash(), now, now.plus(EVIDENCE_WINDOW));
        AdaptiveAuthenticationRequest adaptiveRequest = new AdaptiveAuthenticationRequest(
                TenantId.of(homeTenant), clientId, subject, consumed.getChallengeId(),
                requirement.requiredAcr(), requirement.requiredAcr(),
                "sensitive-operation-step-up", "host-policy", requirement.policyVersion());
        OperationConfirmationEvidence confirmation;
        try {
            confirmation = confirmationAdapter.confirm(operation, identity, evidence,
                    adaptiveRequest);
        } catch (RuntimeException exception) {
            // 挑战已焚、证据未落：fail-closed，须重新发起。已验证的因子不满足本操作要求（强度/身份/风控），
            // 按 ACR_UNAVAILABLE 如实告知，不再误报「已过期或尝试次数超限」。
            log.warn("Sensitive operation confirmation failed after verification: {}",
                    exception.getMessage());
            auditPublisher.rejected(workTenant, subject, clientId, consumed.getOperationType(),
                    consumed.getOperationReference(), requirement.policyVersion(),
                    "CONFIRMATION_FAILED");
            throw new SensitiveOperationException(
                    SensitiveOperationErrorCode.SENSITIVE_OPERATION_ACR_UNAVAILABLE,
                    "verified factors do not satisfy the operation requirement", exception, null);
        }
        evidenceTracker.record(subject, consumed.getOperationReference(),
                Duration.between(now, confirmation.expiresAt()));
        evidenceTracker.markMinted(homeTenant, subject, consumed.getOperationType(),
                consumed.getOperationReference(), consumed.getOperationHash());
        auditPublisher.verified(workTenant, subject, clientId, consumed.getOperationType(),
                consumed.getOperationReference(), requirement.policyVersion(),
                confirmation.achievedAcr());
        return new SensitiveOperationVerifyView(true, confirmation.achievedAcr(),
                confirmation.expiresAt());
    }

    /**
     * 挑战内密码再验证（知识步，0013 方案 §3.4）。
     *
     * <p>前置顺序：总开关 → 挑战存在 → 本挑战按默认方法需要知识步且未验过（一次性语义）→
     * D9 冷却 → 密码校验。错密与验证码错误共享同一 recordFailedAttempt 计数器（5 次总预算
     * 跨两阶段），并同桶计入 D9 全局失败；账号状态不可用 fail-closed 不计次。
     * 密码经 {@code @HttpRequestLog(request = false)} 不落日志。</p>
     *
     * @param challengeId 挑战标识
     * @param password    明文密码
     * @return 知识步结果视图
     */
    public SensitiveOperationKnowledgeView verifyKnowledge(String challengeId, String password) {
        if (!operationSwitch.enabled()) {
            // 总开关关闭：与创建/验证入口同语义短路（§4.2 表格 knowledge 端点行）。
            log.info("Sensitive operation chain is disabled, short-circuiting knowledge verification");
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_DISABLED,
                    "sensitive operation is disabled");
        }
        if (challengeId == null || challengeId.trim().isEmpty()
                || password == null || password.isEmpty()) {
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                    "challenge id and password are required");
        }
        AuthenticatedIdentity identity = identityProvider.requiredIdentity();
        String homeTenant = identity.principal().tenantId();
        String subject = identity.principal().subject();
        String workTenant = currentTenantProvider.currentTenantId();
        String clientId = identityProvider.requiredClientId();

        SensitiveOperationChallenge challenge = challengeStore
                .find(workTenant, subject, challengeId.trim())
                .orElseThrow(this::challengeExpired);
        SensitiveOperationRequirement requirement = requirementFor(challenge);
        if (challenge.getKnowledgeVerifiedAt() != null
                || !knowledgeRequired(challenge.getDefaultMethod(), requirement, identity, clientId)) {
            // 已验过重复验、或本挑战不需要知识步：一次性语义，按非法请求 fail-closed。
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                    "knowledge verification is not pending for this challenge");
        }
        if (challengeStore.isCoolingDown(subject)) {
            // D9 全局冷却短路：与 verifyChallenge 同构，显式接线（R6）。
            auditPublisher.rejected(workTenant, subject, clientId, challenge.getOperationType(),
                    challenge.getOperationReference(), ApolloSensitiveOperationPolicy.POLICY_VERSION,
                    "RATE_LIMITED_COOLDOWN");
            throw new SensitiveOperationException(
                    SensitiveOperationErrorCode.SENSITIVE_OPERATION_RATE_LIMITED,
                    "verification is cooling down");
        }

        StepUpKnowledgeVerifier.KnowledgeVerificationResult result =
                knowledgeVerifier.verify(homeTenant, userId(subject), password);
        if (result == StepUpKnowledgeVerifier.KnowledgeVerificationResult.ACCOUNT_UNAVAILABLE) {
            // 账号状态不可用（禁用/无密码哈希）：重试无意义，fail-closed 且不计尝试次数。
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_KNOWLEDGE_INVALID,
                    "knowledge verification is unavailable for this account");
        }
        if (result == StepUpKnowledgeVerifier.KnowledgeVerificationResult.INVALID_CREDENTIAL) {
            int attempts = challengeStore.recordFailedAttempt(workTenant, subject,
                    challenge.getChallengeId(), MAX_ATTEMPTS);
            if (challengeStore.recordGlobalFailure(subject, GLOBAL_FAILURE_THRESHOLD,
                    GLOBAL_FAILURE_WINDOW.toMillis(), GLOBAL_COOLDOWN.toMillis())) {
                auditPublisher.rejected(workTenant, subject, clientId, challenge.getOperationType(),
                        challenge.getOperationReference(), ApolloSensitiveOperationPolicy.POLICY_VERSION,
                        "RATE_LIMITED_COOLDOWN");
            }
            if (attempts >= MAX_ATTEMPTS) {
                auditPublisher.rejected(workTenant, subject, clientId, challenge.getOperationType(),
                        challenge.getOperationReference(), ApolloSensitiveOperationPolicy.POLICY_VERSION,
                        "KNOWLEDGE_MAX_ATTEMPTS");
                throw challengeExpired();
            }
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_KNOWLEDGE_INVALID,
                    "password is invalid", null,
                    remainingAttempts(MAX_ATTEMPTS - attempts));
        }
        // 通过：单键 CAS 写回 knowledgeVerifiedAt；不重置、不清零剩余次数（§3.4 共享预算）。
        boolean marked = challengeStore.markKnowledgeVerified(workTenant, subject,
                challenge.getChallengeId(), challenge, Instant.now(clock));
        if (!marked) {
            // CAS 未命中：挑战已被并发作废/消费，按失效处理。
            throw challengeExpired();
        }
        return new SensitiveOperationKnowledgeView(true);
    }

    /**
     * 知识步需求判定谓词（0013 方案 §3.1，创建 hint 与验证入口共用）。
     */
    private boolean knowledgeRequired(String method, SensitiveOperationRequirement requirement,
                                      AuthenticatedIdentity identity, String clientId) {
        boolean sessionKnowledgeAvailable =
                factorService.knowledgeEvidence(identity, clientId).isPresent();
        boolean sessionFresh = identity.authenticatedAt() != null && Instant.now(clock)
                .isBefore(identity.authenticatedAt().plus(requirement.maxAuthenticationAge()));
        return !(sessionFresh
                && (sessionKnowledgeAvailable || factorService.satisfiesAcrAlone(method,
                        requirement.requiredAcr())));
    }

    /**
     * 挑战重建需求描述（策略为静态注册表，重评估失败按挑战失效 fail-closed）。
     */
    private SensitiveOperationRequirement requirementFor(SensitiveOperationChallenge challenge) {
        SensitiveOperationType type = SensitiveOperationType.parse(challenge.getOperationType());
        if (type == null) {
            throw challengeExpired();
        }
        try {
            return policy.evaluate(type, challenge.getOperationReference());
        } catch (IllegalStateException exception) {
            throw challengeExpired();
        }
    }

    /**
     * KNOWLEDGE_REQUIRED 附加数据：会话态原因细分（0013 §1.1，SESSION_STALE 优先于
     * SESSION_KNOWLEDGE），供前端与排障区分两个子条件；不出审计。
     */
    private Map<String, Object> knowledgeGateDetails(SensitiveOperationChallenge challenge,
                                                     SensitiveOperationRequirement requirement,
                                                     AuthenticatedIdentity identity, String clientId) {
        boolean sessionFresh = identity.authenticatedAt() != null && Instant.now(clock)
                .isBefore(identity.authenticatedAt().plus(requirement.maxAuthenticationAge()));
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("reason", sessionFresh ? "SESSION_KNOWLEDGE" : "SESSION_STALE");
        details.put("method", challenge.getDefaultMethod());
        return details;
    }

    private Map<String, Object> remainingAttempts(int remaining) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("remainingAttempts", Math.max(remaining, 0));
        return details;
    }

    /**
     * 无可用因子：附带能满足本操作的可绑定方法（按策略顺序），供前端选择内嵌绑定方式。
     */
    private static SensitiveOperationException factorRequired(Set<String> bindableMethods) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("bindableMethods", new ArrayList<>(bindableMethods));
        return new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_FACTOR_REQUIRED,
                "no usable verification factor is bound", null, details);
    }

    private SensitiveOperationException challengeExpired() {
        return new SensitiveOperationException(
                SensitiveOperationErrorCode.SENSITIVE_OPERATION_CHALLENGE_EXPIRED,
                "sensitive operation challenge is expired or consumed");
    }

    private static Map<String, String> canonicalizeParams(SensitiveOperationType type,
                                                          Map<String, String> params) {
        Map<String, String> canonical = new LinkedHashMap<>();
        if (params == null) {
            return canonical;
        }
        for (String name : type.hashParams()) {
            canonical.put(name, SensitiveOperationParamCanonicalizer.canonicalize(params.get(name)));
        }
        return canonical;
    }

    private static Set<String> orderedIntersection(Set<String> available, Set<String> allowed) {
        Set<String> result = new LinkedHashSet<>();
        for (String method : new String[]{METHOD_TOTP, METHOD_SMS_OTP, METHOD_WEBAUTHN}) {
            if (available.contains(method) && allowed.contains(method)) {
                result.add(method);
            }
        }
        return result;
    }

    private static long userId(String subject) {
        try {
            return Long.parseLong(subject);
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("admin subject is not a numeric user id");
        }
    }

    /**
     * 挑战视图。
     */
    @Getter
    public static final class SensitiveOperationChallengeView {
        private final String challengeId;
        private final Set<String> methods;
        private final String defaultMethod;
        private final Instant expiresAt;
        private final String summary;
        private final java.util.Map<String, Object> webauthnOptions;
        /**
         * 知识步 hint（0013 §3.3/§6，按默认方法口径；用户切换方法后以 verify 入口判定为准，
         * 旧前端忽略该字段兼容）。
         */
        private final boolean knowledgeRequired;

        public SensitiveOperationChallengeView(String challengeId, Set<String> methods,
                                                String defaultMethod, Instant expiresAt,
                                                String summary,
                                                java.util.Map<String, Object> webauthnOptions,
                                                boolean knowledgeRequired) {
            this.challengeId = challengeId;
            this.methods = methods;
            this.defaultMethod = defaultMethod;
            this.expiresAt = expiresAt;
            this.summary = summary;
            this.webauthnOptions = webauthnOptions;
            this.knowledgeRequired = knowledgeRequired;
        }

    }

    /**
     * 知识步结果视图（0013 §3.4：响应仅 { knowledgeVerified: true }）。
     */
    @Getter
    public static final class SensitiveOperationKnowledgeView {
        private final boolean knowledgeVerified;

        public SensitiveOperationKnowledgeView(boolean knowledgeVerified) {
            this.knowledgeVerified = knowledgeVerified;
        }
    }

    /**
     * 验证结果视图。
     */
    @Getter
    public static final class SensitiveOperationVerifyView {
        private final boolean verified;
        private final String achievedAcr;
        private final Instant evidenceExpiresAt;

        public SensitiveOperationVerifyView(boolean verified, String achievedAcr,
                                             Instant evidenceExpiresAt) {
            this.verified = verified;
            this.achievedAcr = achievedAcr;
            this.evidenceExpiresAt = evidenceExpiresAt;
        }

    }
}
