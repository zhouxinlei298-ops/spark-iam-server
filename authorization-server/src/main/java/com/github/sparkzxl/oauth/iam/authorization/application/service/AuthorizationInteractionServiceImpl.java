package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.authentication.*;
import com.github.sparkzxl.iam.core.exception.IamExtensionException;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.response.IamResponses;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.flow.FlowContext;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import com.github.sparkzxl.iam.spring.web.server.interaction.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.LoginPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshotQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginPolicyQuery;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SocialLoginProviderVO;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthorizationSocialProviderSnapshot;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.AuthorizationSocialProviderFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.AuthorizationInteractionException;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionDenyDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionResumeDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationTotpEnrollmentVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.LoginFlowGroupStateVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.LoginInteractionVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.ScopeVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.AuthenticationBeginCommandDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.AuthenticationCompleteCommandDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.AuthenticationProofDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.AuthorizationInteractionCommandDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.OtpVerificationProofDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.PasskeyAuthenticationProofDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.PasswordAuthenticationProofDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.RecoveryCodeVerificationProofDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.SocialAuthenticationProofDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.VerificationBeginCommandDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.VerificationCompleteCommandDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.VerificationProofDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.VerificationResendCommandDTO;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthorizationInteractionResumeResult;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionTotpEnrollment;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 授权交互应用服务实现。
 *
 * <p>协调 Apollo 租户登录策略、typed command 分派和 SparkIAM 授权交互状态，驱动主体认证、附加验证和授权恢复。</p>
 *
 * <p>依赖边界：本子域沿用"应用层直接消费 {@code interfaces} 的请求/响应模型"的既定形态
 * （请求侧 {@code interfaces.request}、响应侧 {@code interfaces.response}），
 * 交互展示模型由应用层直接组装返回，不再额外套一层协议无关读模型；见
 * {@code docs/knowledge-base/oauth-server-ddd/01-target-module-boundaries.md} 第 4.7 节。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@Slf4j
public class AuthorizationInteractionServiceImpl implements AuthorizationInteractionService {

    private static final ApplicationLoginInteractionPolicyResolver LOGIN_POLICY_RESOLVER =
            new ApplicationLoginInteractionPolicyResolver();
    private static final com.fasterxml.jackson.databind.ObjectMapper JSON_MAPPER =
            new com.fasterxml.jackson.databind.ObjectMapper();
    /**
     * 交互挑战数据中的绑定材料引用键（由 SparkIAM 统一定义）。
     */
    private static final String KEY_ENROLLMENT_REFERENCE =
            TrustedInteractionAttributes.KEY_ENROLLMENT_REFERENCE;

    private final AuthorizationInteractionStore interactionStore;
    /**
     * 交互内一次性 TOTP 绑定材料（二维码）的加密存储。
     */
    private final InteractionTotpEnrollmentStore totpEnrollmentStore;
    private final TenantLoginPolicyQuery applicationLoginPolicyQuery;
    private final RegisteredClientRepository registeredClientRepository;
    private final ApolloUserDetailsService userDetailsService;
    private final AuthorizationInteractionOrchestrator authorizationInteractionOrchestrator;
    private final AuthorizationSocialProviderFacade socialProviderFacade;
    private final RegisteredClientSnapshotQuery registeredClientSnapshotQuery;
    private final AuthenticationMethodRegistry authenticationMethodRegistry;
    /**
     * 附加验证方法解析：内建与宿主自定义编码统一走注册表。
     */
    private final VerificationMethodResolver verificationMethodResolver;
    /**
     * 全局 Scope 目录；null 时 scope 仅返回编码，不携带展示元数据（向后兼容）。
     */
    private final ScopePolicyQuery scopePolicyQuery;
    /**
     * 应用附加验证策略：仅用于把业务侧配置的"未绑定引导"下发给交互页面。
     */
    private final ApplicationVerificationPolicyQuery verificationPolicyQuery;

    /**
     * 创建授权交互应用服务。
     *
     * @param interactionStore                     授权交互状态存储
     * @param totpEnrollmentStore                  交互内一次性 TOTP 绑定材料存储
     * @param applicationLoginPolicyQuery          租户应用登录策略查询服务
     * @param registeredClientRepository           注册客户端仓储
     * @param userDetailsService                   用户身份查询服务
     * @param authorizationInteractionOrchestrator 授权端点门面
     * @param socialProviderFacade                 社交登录提供方门面
     * @param registeredClientSnapshotQuery        注册客户端快照查询服务
     * @param scopePolicyQuery                 OAuth Scope 目录仓储
     * @param authenticationMethodRegistry         认证方法注册表
     * @param verificationMethodResolver           附加验证方法解析器
     * @param verificationPolicyQuery              应用附加验证策略查询（业务侧引导配置）
     */
    public AuthorizationInteractionServiceImpl(
            AuthorizationInteractionStore interactionStore,
            InteractionTotpEnrollmentStore totpEnrollmentStore,
            TenantLoginPolicyQuery applicationLoginPolicyQuery,
            RegisteredClientRepository registeredClientRepository,
            ApolloUserDetailsService userDetailsService,
            AuthorizationInteractionOrchestrator authorizationInteractionOrchestrator,
            AuthorizationSocialProviderFacade socialProviderFacade,
            RegisteredClientSnapshotQuery registeredClientSnapshotQuery,
            ScopePolicyQuery scopePolicyQuery,
            AuthenticationMethodRegistry authenticationMethodRegistry,
            VerificationMethodResolver verificationMethodResolver,
            com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicyQuery
                    verificationPolicyQuery) {
        this.interactionStore = interactionStore;
        this.totpEnrollmentStore = Objects.requireNonNull(totpEnrollmentStore,
                "totpEnrollmentStore must not be null");
        this.applicationLoginPolicyQuery = applicationLoginPolicyQuery;
        this.registeredClientRepository = registeredClientRepository;
        this.userDetailsService = userDetailsService;
        this.authorizationInteractionOrchestrator = authorizationInteractionOrchestrator;
        this.socialProviderFacade = socialProviderFacade;
        this.registeredClientSnapshotQuery = registeredClientSnapshotQuery;
        this.scopePolicyQuery = scopePolicyQuery;
        this.authenticationMethodRegistry = Objects.requireNonNull(authenticationMethodRegistry,
                "authenticationMethodRegistry must not be null");
        this.verificationMethodResolver = Objects.requireNonNull(verificationMethodResolver,
                "verificationMethodResolver must not be null");
        this.verificationPolicyQuery = verificationPolicyQuery;
    }

    /**
     * 获取授权交互页面所需的登录策略、Scope 与附加验证信息。
     *
     * <p>调用方只有交互标识、没有已解析的交互快照时走这条路径：先从交互存储读取并校验有效期
     * （{@link #findActive(String)}），再复用按快照组装展示模型的逻辑。</p>
     *
     * @param interactionId 授权交互标识
     * @return 登录交互展示模型
     */
    @Override
    public LoginInteractionVO getInteraction(String interactionId) {
        return getInteraction(findActive(interactionId));
    }

    /**
     * 组装授权交互页面展示模型（入口层已解析交互快照的路径）。
     *
     * <p>处理内容与顺序：</p>
     * <ol>
     *     <li>校验入口层传入的交互快照仍在有效期内，过期即移除并按 {@code not_found} 处理，
     *     不再重复读取交互存储；</li>
     *     <li>按客户端标识解析可信应用登录策略快照，未登记的应用直接 {@code not_found}，不做兜底；</li>
     *     <li>用策略快照铺底基础展示信息：应用/租户元数据、登录方式与自助开关、交互 CSRF、
     *     剩余有效期、授权 scope 与 Flow 执行组状态；</li>
     *     <li>按交互当前步骤补充动作语义：等待附加验证时投影公开挑战数据
     *     （{@code expectedAction=VERIFY}），等待授权确认时置为 {@code CONSENT}，
     *     其余步骤保持 {@code AUTHENTICATE}；</li>
     *     <li>叠加业务侧配置的"未绑定附加验证"引导，属于展示增强，查询失败只告警、不影响交互；</li>
     *     <li>策略启用社交登录时补上可用社交登录源，供登录页渲染第三方入口。</li>
     * </ol>
     *
     * <p>该方法是交互页面的读取路径：幂等、不消费交互状态，且只下发服务端已公开或已脱敏的数据，
     * 不返回 secret、验证码、proof 或原始 assertion。</p>
     *
     * @param interactionContext 入口层（{@code ApolloInteractionContextRunner}）已解析的交互快照
     * @return 登录交互展示模型，前端据其中的 {@code expectedAction} 选择渲染页面
     */
    @Override
    public LoginInteractionVO getInteraction(AuthorizationInteractionContext interactionContext) {
        // 1. 入口层已读过一次交互存储，这里只校验快照是否仍然有效（过期语义与 findActive 保持一致）。
        AuthorizationInteractionContext context = requireActive(interactionContext);
        // 2. 展示信息全部以可信应用登录策略为准；未登记客户端直接 not_found，不猜测默认策略。
        LoginPolicySnapshot policy = trustedApplication(context);
        // 3. 策略快照铺底：应用/租户元数据、登录方式与自助开关，再补交互自身状态（CSRF、剩余有效期、
        //    scope、Flow 执行组状态）。剩余有效期回退到 0，避免前端拿到负数倒计时。
        LoginInteractionVO view = LOGIN_POLICY_RESOLVER.resolve(policy)
                .setCsrfToken(context.csrfToken())
                .setExpiresIn(Math.max(0L, context.expiresAt().getEpochSecond() - Instant.now().getEpochSecond()))
                .setScopes(interactionScopes(context, policy))
                .setFlowGroups(flowGroups(context));
        // 4. 按步骤决定前端该做什么：等待附加验证则投影公开挑战数据（expectedAction=VERIFY）；
        //    等待授权确认则要求确认（expectedAction=CONSENT）；其余保持策略快照给出的 AUTHENTICATE。
        if (context.step() == AuthorizationInteractionStep.VERIFICATION) {
            applyVerificationPresentation(context, view);
        } else if (context.step() == AuthorizationInteractionStep.CONSENT) {
            view.setExpectedAction(LoginInteractionVO.ACTION_CONSENT);
        }
        // 5. 业务侧"未绑定附加验证"引导：纯展示增强，查询失败只告警，前端回退默认文案。
        applyEnrollmentGuidance(context, view);
        // 6. 仅当策略启用社交登录时才查询可用登录源，避免为未启用社交的应用做无谓查询。
        if (socialProviderFacade != null && TenantLoginMethod.contains(view.getEnabledLoginMethods(),
                TenantLoginMethod.SOCIAL)) {
            view.setSocialProviders(socialProviderFacade.findEnabledByTenantId(policy.getTenantId()).stream()
                    .map(AuthorizationSocialProviderSnapshot::getProvider)
                    .map(provider -> new SocialLoginProviderVO().setProviderId(provider.providerId())
                            .setDisplayName(provider.displayName()))
                    .collect(Collectors.toList()));
        }
        return view;
    }

    /**
     * 下发业务侧配置的"未绑定附加验证"引导。
     *
     * <p>框架只给出 {@code verification_enrollment_required} 协议错误码；面向用户的提示文案与
     * 跳转目标属于业务职责，取自应用附加验证策略（决策 D5）。未配置或查询失败时不下发，
     * 前端回退到内置默认文案与「安全设置」入口。</p>
     *
     * @param context 授权交互上下文
     * @param view    登录交互展示模型
     */
    private void applyEnrollmentGuidance(AuthorizationInteractionContext context, LoginInteractionVO view) {
        if (verificationPolicyQuery == null || view.getAppId() == null) {
            return;
        }
        try {
            verificationPolicyQuery.findActive(view.getTenantSlug(), view.getAppId())
                    .filter(policy -> notBlank(policy.enrollmentGuidanceMessage())
                            || notBlank(policy.enrollmentGuidanceUrl()))
                    .ifPresent(policy -> view.setVerificationEnrollmentGuidance(
                            new LoginInteractionVO.VerificationEnrollmentGuidanceVO()
                                    .setMessage(policy.enrollmentGuidanceMessage())
                                    .setUrl(policy.enrollmentGuidanceUrl())));
        } catch (RuntimeException exception) {
            // 引导是展示增强：查询失败不影响登录交互本身，前端按默认文案渲染。
            log.warn("Failed to resolve verification enrollment guidance; falling back to defaults: {}",
                    exception.getMessage());
        }
    }

    private static boolean notBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    /**
     * 读取本次交互内的一次性 TOTP 绑定材料（二维码）。
     *
     * <p>绑定材料含一次性 secret，因此既不进入交互展示模型，也不进入挑战公开数据；只有同时持有
     * 交互标识与 CSRF 令牌、且绑定的租户/客户端/主体与当前交互一致时才返回，并且不消费材料，
     * 允许用户刷新页面重新查看同一张二维码。</p>
     *
     * @param interactionId 授权交互标识
     * @param csrfToken     本次交互的 CSRF 令牌
     * @return 二维码材料视图
     * @throws AuthorizationInteractionException CSRF 不匹配时为 invalid_interaction；无待确认绑定或归属不符时为 not_found
     */
    @Override
    public AuthorizationTotpEnrollmentVO totpEnrollment(String interactionId, String csrfToken) {
        return totpEnrollment(findActive(interactionId), csrfToken);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthorizationTotpEnrollmentVO totpEnrollment(AuthorizationInteractionContext interactionContext,
                                                        String csrfToken) {
        AuthorizationInteractionContext context = requireActive(interactionContext);
        if (!Objects.equals(context.csrfToken(), csrfToken)) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        String reference = stringValue(challengeData(context).get(KEY_ENROLLMENT_REFERENCE));
        if (StringUtils.isBlank(reference)) {
            // 本次交互没有待确认绑定：与"材料已过期/不存在"同样按 not_found 处理，不泄露交互内部状态。
            throw AuthorizationInteractionException.recordNotFound();
        }
        InteractionTotpEnrollment enrollment = totpEnrollmentStore.find(reference).orElse(null);
        if (enrollment == null || !ownsEnrollment(context, enrollment)) {
            throw AuthorizationInteractionException.recordNotFound();
        }
        long expiresIn = Math.max(0L, Duration.between(Instant.now(), enrollment.expiresAt()).getSeconds());
        return new AuthorizationTotpEnrollmentVO()
                .setOtpAuthUri(enrollment.otpAuthUri())
                .setExpiresIn(expiresIn);
    }

    /**
     * 校验待确认绑定与当前交互的客户端、租户与主体一致
     *
     * @param context    授权交互上下文
     * @param enrollment 交互级待确认绑定
     * @return 归属一致时返回 true
     */
    private static boolean ownsEnrollment(AuthorizationInteractionContext context,
                                          InteractionTotpEnrollment enrollment) {
        if (context == null || enrollment == null) {
            return false;
        }
        String clientId = context.originalRequest() == null ? null : context.originalRequest().clientId();
        if (!Objects.equals(enrollment.clientId(), clientId)) {
            return false;
        }
        String tenantId = stringValue(context.attributes().get(ApolloOauthContextBinder.TENANT_ID_KEY));
        if (!Objects.equals(enrollment.tenantId(), tenantId)) {
            return false;
        }
        String subject = context.authenticatedIdentity() != null
                && context.authenticatedIdentity().principal() != null
                ? context.authenticatedIdentity().principal().subject() : context.subject();
        return Objects.equals(enrollment.subject(), subject);
    }

    /**
     * 投影 Flow 暂停时的执行组运行期状态。
     *
     * <p>组状态与展示编码（含 SKIPPED_CONDITION / SKIPPED_ALTERNATIVE /
     * ALTERNATIVE_EXHAUSTED）由服务端判定，前端只消费；此处仅做字段映射。</p>
     *
     * @param context 授权交互上下文
     * @return 组状态展示模型列表；无组时为空列表
     */
    private static List<LoginFlowGroupStateVO> flowGroups(AuthorizationInteractionContext context) {
        return context.flowGroupStates().stream()
                .map(LoginFlowGroupStateVO::from)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /**
     * 从 Flow 暂停时保存的公开挑战数据投影附加验证展示信息。
     *
     * <p>只读取服务端落库的公开字段（方法、允许集合、脱敏目标、公开属性），
     * 不含 proof、验证码或原始 assertion。</p>
     *
     * @param context 授权交互上下文
     * @param view    登录交互展示模型
     */
    private void applyVerificationPresentation(AuthorizationInteractionContext context, LoginInteractionVO view) {
        Map<String, Object> challenge = challengeData(context);
        String method = stringValue(challenge.get("method"));
        List<String> allowedMethods = stringList(challenge.get("allowedMethods"));
        if (allowedMethods.isEmpty() && StringUtils.isNotBlank(method)) {
            allowedMethods = Collections.singletonList(method);
        }
        view.setExpectedAction(LoginInteractionVO.ACTION_VERIFY)
                .setVerificationRequired(Boolean.TRUE)
                .setVerificationMethod(method)
                .setVerificationMethods(allowedMethods)
                .setVerificationEnrollmentRequired(Boolean.TRUE.equals(challenge.get("enrollmentRequired")))
                .setVerificationMaskedTarget(stringValue(challenge.get("maskedTarget")))
                .setVerificationResendAvailable(supportsResend(method))
                .setVerificationResendAfterSeconds(verificationResendAfterSeconds(context, challenge))
                .setVerificationPublicAttributes(publicAttributes(challenge));
    }

    /**
     * 读取附加验证方法下发的公开挑战数据。
     *
     * <p>只透传服务端声明的公开参数（例如 WebAuthn options），challenge 记录本身与任何
     * secret 都不进入展示模型。</p>
     *
     * @param challenge 挑战公开数据
     * @return 公开挑战参数；不存在时返回空映射
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> publicAttributes(Map<String, Object> challenge) {
        Object value = challenge.get("publicAttributes");
        return value instanceof Map ? (Map<String, Object>) value : Collections.emptyMap();
    }

    /**
     * 读取 Flow 暂停时保存的公开挑战数据。
     *
     * @param context 授权交互上下文
     * @return 公开挑战数据；不存在时返回空映射
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> challengeData(AuthorizationInteractionContext context) {
        Object value = context.attributes().get(
                AuthorizationInteractionContext.ATTRIBUTE_INTERACTION_CHALLENGE_DATA);
        return value instanceof Map ? (Map<String, Object>) value : Collections.emptyMap();
    }

    /**
     * 判断当前附加验证方法是否支持重发。
     *
     * @param method 附加验证方法编码
     * @return 支持重发时返回 {@code true}
     */
    private boolean supportsResend(String method) {
        if (StringUtils.isBlank(method)) {
            return false;
        }
        try {
            VerificationMethodHandler handler = verificationMethodResolver.handlerOrNull(method);
            return handler != null && handler.descriptor().supportsResend();
        } catch (RuntimeException exception) {
            return false;
        }
    }

    /**
     * 计算距离附加验证可以再次发送的剩余秒数。
     *
     * @param context   授权交互上下文
     * @param challenge 公开挑战数据
     * @return 剩余秒数；未设置限制或已到期时返回 {@code 0}
     */
    private Integer verificationResendAfterSeconds(AuthorizationInteractionContext context,
                                                   Map<String, Object> challenge) {
        Object publicAttributes = challenge.get("publicAttributes");
        if (publicAttributes instanceof Map) {
            Object configured = ((Map<?, ?>) publicAttributes).get("resendAfterSeconds");
            if (configured instanceof Number) {
                return Math.max(0, ((Number) configured).intValue());
            }
        }
        Object availableAt = context.attributes().get(
                AuthorizationInteractionContext.ATTRIBUTE_VERIFICATION_RESEND_AVAILABLE_AT);
        if (!(availableAt instanceof Number)) {
            return 0;
        }
        long remainingMillis = ((Number) availableAt).longValue() * 1000L - Instant.now().toEpochMilli();
        if (remainingMillis <= 0) {
            return 0;
        }
        long remainingSeconds = (remainingMillis + 999L) / 1000L;
        return remainingSeconds > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) remainingSeconds;
    }

    /**
     * 读取字符串形式的公开字段。
     *
     * @param value 公开字段值
     * @return 字符串；为空时返回 {@code null}
     */
    private static String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 读取字符串列表形式的公开字段。
     *
     * @param value 公开字段值
     * @return 字符串列表；非法输入返回空列表
     */
    private static List<String> stringList(Object value) {
        if (!(value instanceof Collection)) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        for (Object item : (Collection<?>) value) {
            if (item != null) {
                result.add(String.valueOf(item));
            }
        }
        return result;
    }

    /**
     * 解析授权交互中的 Scope，并补充 Scope 展示名称和描述。
     *
     * @param context 授权交互上下文
     * @param policy  当前应用登录策略
     * @return 按请求顺序排列的 Scope 展示列表
     */
    private List<ScopeVO> interactionScopes(AuthorizationInteractionContext context, LoginPolicySnapshot policy) {
        Collection<String> codes = context.originalRequest().scopes();
        if (codes == null || codes.isEmpty()) {
            if (registeredClientSnapshotQuery == null) {
                return Collections.emptyList();
            }
            RegisteredClientSnapshot registeredClient = registeredClientSnapshotQuery.findByApplicationId(policy.getApplicationId()).orElse(null);
            if (registeredClient == null || registeredClient.getScopes().isEmpty()) {
                return Collections.emptyList();
            }
            codes = registeredClient.getScopes();
        }
        // 按请求顺序解析展示元数据，未知 scope 降级为 {code, code, null}
        Map<String, ScopePolicySnapshot> catalog = resolveScopeCatalog(codes);
        List<ScopeVO> views = new ArrayList<>();
        for (String code : codes) {
            if (StringUtils.isBlank(code)) {
                continue;
            }
            ScopePolicySnapshot scope = catalog.get(code);
            views.add(new ScopeVO(code,
                    scope != null && StringUtils.isNotBlank(scope.getScopeName()) ? scope.getScopeName() : code,
                    scope != null ? scope.getDescription() : null));
        }
        return views;
    }

    /**
     * 从全局 Scope 目录批量查询 Scope 展示元数据。
     *
     * @param codes Scope 编码集合
     * @return 以 Scope 编码为键的元数据映射；查询不可用或失败时返回空映射
     */
    private Map<String, ScopePolicySnapshot> resolveScopeCatalog(java.util.Collection<String> codes) {
        if (scopePolicyQuery == null || codes == null || codes.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            Map<String, ScopePolicySnapshot> catalog = new LinkedHashMap<>();
            for (ScopePolicySnapshot scope : scopePolicyQuery.listByScopeCodes(codes)) {
                if (scope != null && scope.getScopeCode() != null) {
                    catalog.put(scope.getScopeCode(), scope);
                }
            }
            return catalog;
        } catch (RuntimeException ex) {
            log.warn("Failed to resolve scope display metadata; consent page will show raw scope codes", ex);
            return Collections.emptyMap();
        }
    }

    /**
     * 根据交互请求和租户应用策略获取并校验可信注册客户端。
     *
     * @param context 授权交互上下文
     * @param policy  当前应用登录策略
     * @return 已校验的注册客户端
     */
    private RegisteredClient trustedClient(AuthorizationInteractionContext context, LoginPolicySnapshot policy) {
        if (registeredClientRepository == null || context == null || context.originalRequest() == null) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        String clientId = context.originalRequest().clientId();
        RegisteredClient client;
        try {
            client = registeredClientRepository.findByClientId(clientId);
        } catch (RegisteredClientNotFoundException exception) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        Object tenantId = client.attributes().get("tenant_id");
        if (!policy.getApplicationId().getValue().equals(client.clientId()) || !(tenantId instanceof String)
                || !policy.getTenantId().getValue().equals(tenantId)) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        return client;
    }

    /**
     * 分派 typed command，或恢复已认证交互与同意决策。
     *
     * @param request 恢复请求
     * @return 授权交互恢复结果
     */
    @Override
    public AuthorizationInteractionResumeResult resume(AuthorizationInteractionResumeDTO request) {
        return resume(findActive(request.getInteractionId()), request);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthorizationInteractionResumeResult resume(AuthorizationInteractionContext interactionContext,
                                                       AuthorizationInteractionResumeDTO request) {
        AuthorizationInteractionContext identityContext = requireActive(interactionContext);
        if (!Objects.equals(identityContext.csrfToken(), request.getCsrfToken())) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        if (request.getCommand() != null) {
            return resumeCommand(identityContext, request);
        }
        AuthenticatedIdentity identity;
        if (identityContext.step() == AuthorizationInteractionStep.LOGIN) {
            if (StringUtils.isBlank(identityContext.subject())) {
                throw AuthorizationInteractionException.invalidRequest();
            }
            try {
                identity = userDetailsService.loadBySubject(identityContext.subject());
            } catch (UserIdentityNotFoundException exception) {
                throw AuthorizationInteractionException.identityUnresolved(exception.getMessage());
            }
        } else if (identityContext.step() == AuthorizationInteractionStep.CONSENT
                && identityContext.authenticatedIdentity() != null
                && identityContext.authenticatedIdentity().principal() != null
                && StringUtils.isNotBlank(identityContext.authenticatedIdentity().principal().subject())) {
            identity = identityContext.authenticatedIdentity();
        } else {
            throw AuthorizationInteractionException.invalidRequest();
        }
        boolean consent = Boolean.TRUE.equals(request.getConsent());
        boolean flowBacked = StringUtils.isNotBlank(identityContext.flowSessionReference());
        // 两条恢复路径（执行链承载 / 宿主在交互外完成认证后直接恢复）都必须带回执行链累积的可信因子证据：
        // 控制器据此建立携带证据的 SSO 会话，后续 SSO 复用不必重复认证。
        FlowCompletionResult completion = authorizationInteractionOrchestrator.completeInteraction(
                request.getInteractionId(), request.getCsrfToken(),
                identity.principal().subject(), identity, Collections.emptyMap(), consent);
        if (flowBacked && completion.authorizationIdentity() == null) {
            // 执行链已收尾但后置保障判定仍不满足（协议拒绝）：只渲染协议结果，不建立 SSO 会话。
            return AuthorizationInteractionResumeResult.refused(completion.renderResult());
        }
        // 会话身份统一取路由加工后的 authorizationIdentity（携带服务端生成的 sid，供 ID Token 与
        // 免确认退出绑定当前 SSO 会话）；仅在路由未返回身份（协议拒绝等）时回退宿主提交身份。
        AuthenticatedIdentity sessionIdentity = completion.authorizationIdentity() != null
                ? completion.authorizationIdentity() : identity;
        return new AuthorizationInteractionResumeResult(completion.renderResult(),
                sessionIdentity,
                rememberMeLifetime(identityContext), completion.factorEvidence());
    }

    private AuthorizationInteractionResumeResult resumeCommand(AuthorizationInteractionContext context,
                                                               AuthorizationInteractionResumeDTO request) {
        AuthorizationInteractionCommandDTO commandRequest = request.getCommand();
        if (commandRequest instanceof AuthenticationBeginCommandDTO) {
            return authenticationBegin(context, (AuthenticationBeginCommandDTO) commandRequest);
        }
        if (commandRequest instanceof AuthenticationCompleteCommandDTO) {
            AuthenticationCommand command = authenticationCommand(
                    authenticationMethod(((AuthenticationCompleteCommandDTO) commandRequest).getMethod()),
                    ((AuthenticationCompleteCommandDTO) commandRequest).getProof());
            try {
                // 边界：交互是否由执行链（Flow）承载由 flowSessionReference 决定。
                // 没有 Flow 会话的交互必须在宿主侧自行完成认证 —— 认证不依赖 Flow。
                if (StringUtils.isBlank(context.flowSessionReference())) {
                    return resumeAuthenticatedWithoutFlow(context, command,
                            Boolean.TRUE.equals(request.getConsent()));
                }
                // 认证步骤必须把 Flow 产出的身份带回：Web 适配层要用它建立 SSO 会话，
                // 而只返回渲染结果的 resume(...) 会丢弃该身份。
                AuthenticationCompletionResult completion = authorizationInteractionOrchestrator.completeAuthenticationFlow(
                        request.getInteractionId(), request.getCsrfToken(), context.subject(),
                        Collections.singletonMap(FlowContext.KEY_AUTHENTICATION_COMMAND, command),
                        Boolean.TRUE.equals(request.getConsent()));
                if (completion.authenticatedIdentity() == null) {
                    // 后置保障判定不满足（例如请求要求未登记 ACR）：协议拒绝结果不接受挑战，
                    // 也不建立 SSO 会话，只把协议结果回给浏览器，避免 500。
                    return AuthorizationInteractionResumeResult.refused(completion.renderResult());
                }
                return new AuthorizationInteractionResumeResult(completion.renderResult(),
                        completion.authenticatedIdentity(), rememberMeLifetime(context),
                        completion.factorEvidence());
            } finally {
                commandRequest.clear();
            }
        }
        if (commandRequest instanceof VerificationCompleteCommandDTO) {
            VerificationCommand command = verificationCommand((VerificationCompleteCommandDTO) commandRequest);
            // Apollo 是 Flow 宿主：附加验证的挑战生命周期与证据累积必须由执行链承载。
            // 无 Flow 会话时显式 fail-closed；共享内核只服务未来非 Flow SparkIAM 宿主。
            if (StringUtils.isBlank(context.flowSessionReference())) {
                throw AuthorizationInteractionException.invalidRequest();
            }
            com.github.sparkzxl.iam.spring.web.server.interaction.VerificationCompletionResult completion =
                    authorizationInteractionOrchestrator.completeVerificationFlow(
                            request.getInteractionId(), request.getCsrfToken(), subjectForVerification(context),
                            Collections.singletonMap(FlowContext.KEY_VERIFICATION_COMMAND, command),
                            Boolean.TRUE.equals(request.getConsent()));
            if (completion.verifiedIdentity() == null) {
                // 附加验证已完成，但后置保障判定仍不满足要求：按协议拒绝返回
                // （login_required / interaction_required），不抛异常、不产生 500。
                return AuthorizationInteractionResumeResult.refused(completion.renderResult());
            }
            return new AuthorizationInteractionResumeResult(completion.renderResult(), completion.verifiedIdentity(),
                    rememberMeLifetime(context), completion.factorEvidence());
        }
        if (commandRequest instanceof VerificationBeginCommandDTO) {
            VerificationBeginCommandDTO beginRequest = (VerificationBeginCommandDTO) commandRequest;
            VerificationCommand command = VerificationCommand.begin(verificationMethod(beginRequest.getMethod()));
            IamResponse response = authorizationInteractionOrchestrator.resume(
                    request.getInteractionId(), request.getCsrfToken(), subjectForVerification(context), null,
                    Collections.singletonMap(FlowContext.KEY_VERIFICATION_COMMAND, command),
                    Boolean.TRUE.equals(request.getConsent()));
            return AuthorizationInteractionResumeResult.forAuthenticationChallenge(response);
        }
        if (commandRequest instanceof VerificationResendCommandDTO) {
            VerificationResendCommandDTO resendRequest = (VerificationResendCommandDTO) commandRequest;
            VerificationCommand command = VerificationCommand.resend(verificationMethod(resendRequest.getMethod()));
            IamResponse response = authorizationInteractionOrchestrator.resendVerificationFlow(
                    context, request.getCsrfToken(), subjectForVerification(context),
                    Collections.singletonMap(FlowContext.KEY_VERIFICATION_COMMAND, command));
            return AuthorizationInteractionResumeResult.forAuthenticationChallenge(response);
        }
        throw AuthorizationInteractionException.invalidRequest();
    }

    private AuthorizationInteractionResumeResult authenticationBegin(
            AuthorizationInteractionContext context,
            AuthenticationBeginCommandDTO commandRequest) {
        // LOGIN 阶段的交互由编排器在 Flow 真正暂停前建立，此时尚未挂 flow_session_reference；
        // 主体认证与 completion 路径同一条红线：不依赖 Flow，由宿主在交互之外完成凭据校验。
        if (context.step() != AuthorizationInteractionStep.LOGIN
                || StringUtils.isNotBlank(context.subject())) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        AuthenticationMethod method = authenticationMethod(commandRequest.getMethod());
        // begin 只服务挑战-响应式方法（当前是 Passkey）：密码直接交证明、社交走回调，
        // 都没有“先取服务端挑战”阶段；方法是否需要该阶段由描述器声明，不按方法名特判。
        boolean challengeResponse = authenticationMethodRegistry.find(method)
                .map(handler -> handler.descriptor().interactionMode() == AuthenticationInteractionMode.CHALLENGE_RESPONSE)
                .orElse(false);
        if (!challengeResponse) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        LoginPolicySnapshot policy = trustedApplication(context);
        if (!ApplicationLoginInteractionPolicyResolver.authenticationMethodEnabled(
                policy.getEnabledLoginMethods(), method)) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        Object tenantId = trustedClient(context, policy)
                .attributes().get("tenant_id");
        if (!(tenantId instanceof String) || StringUtils.isBlank((String) tenantId)) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        AuthenticationBeginRequest beginRequest = new AuthenticationBeginRequest(
                (String) tenantId, context.originalRequest().clientId(), context.interactionId(),
                AuthenticationCommand.begin(method),
                Duration.ofSeconds(120), Instant.now());
        try {
            AuthenticationChallenge challenge = authenticationMethodRegistry.begin(beginRequest);
            return AuthorizationInteractionResumeResult.forAuthenticationChallenge(challengeResponse(challenge));
        } catch (AuthorizationInteractionException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw AuthorizationInteractionException.invalidRequest();
        }
    }

    private IamResponse challengeResponse(AuthenticationChallenge challenge) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("challengeId", challenge.challengeId());
            body.put("publicKey", JSON_MAPPER.readValue(challenge.optionsJson(), Map.class));
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Cache-Control", "no-store");
            return IamResponses.json(200, headers, body);
        } catch (java.io.IOException exception) {
            throw AuthorizationInteractionException.invalidRequest();
        }
    }

    /**
     * 非 Flow 交互的认证完成路径。
     *
     * <p>边界：交互由 Flow 承载时，认证命令交给执行链的 {@code authentication} 任务；没有 Flow
     * 会话时，宿主必须自己完成认证，不得要求或假设 Flow 存在。这里直接调用认证 SPI
     * （与 Flow 内任务同一个 {@link AuthenticationMethodRegistry}），并按方法描述器的因子类别
     * 推导已登记 ACR/AMR 写入身份声明，再把身份交给授权端点继续。</p>
     *
     * @param context 授权交互上下文（无 Flow 会话）
     * @param command 已解析的认证完成命令
     * @param consent 是否已确认授权
     * @return 授权交互恢复结果，携带认证身份供 Web 适配层建立 SSO 会话
     */
    private AuthorizationInteractionResumeResult resumeAuthenticatedWithoutFlow(
            AuthorizationInteractionContext context, AuthenticationCommand command, boolean consent) {
        if (!(command instanceof AuthenticationCommand.Complete)) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        LoginPolicySnapshot policy = trustedApplication(context);
        RegisteredClient client = trustedClient(context, policy);
        Object tenantId = client.attributes().get("tenant_id");
        if (!(tenantId instanceof String) || StringUtils.isBlank((String) tenantId)) {
            log.error("resumeAuthenticatedWithoutFlow校验失败：缺少租户id字段");
            throw AuthorizationInteractionException.invalidRequest();
        }
        AuthenticationMethod method = ((AuthenticationCommand.Complete) command).method();
        AuthenticationMethodDescriptor descriptor = authenticationMethodRegistry.require(method).descriptor();
        AuthenticationResult authentication;
        try {
            AuthenticationRequest authenticationRequest = new AuthenticationRequest((String) tenantId, client.clientId(),
                    context.interactionId(), command, Instant.now());
            authentication = authenticationMethodRegistry.require(method).authenticate(authenticationRequest);
        } catch (IamExtensionException exception) {
            // 扩展边界已把未知基础设施失败收敛为 server_error；交互层必须保留该语义，
            // 不能把它当成预期凭据拒绝上抛。
            log.error("Password authentication handler failed: interactionId={}, tenantId={}, clientId={}, "
                            + "exceptionType={}",
                    context.interactionId(), tenantId, client.clientId(), exception.getClass().getName(), exception);
            throw AuthorizationInteractionException.serverError(exception);
        } catch (IamException exception) {
            // 预期的凭据拒绝由认证适配器映射为协议错误，不能再包装成 server_error。
            throw exception;
        } catch (RuntimeException exception) {
            // 基础设施/程序异常不能伪装成密码错误；保留原始堆栈并按服务端错误处理。
            log.error("Password authentication handler failed: interactionId={}, tenantId={}, clientId={}, "
                            + "exceptionType={}",
                    context.interactionId(), tenantId, client.clientId(), exception.getClass().getName(), exception);
            throw AuthorizationInteractionException.serverError(exception);
        }
        AuthenticatedIdentity identity = withAssuranceClaims(authentication, descriptor,
                (String) tenantId, client.clientId());
        com.github.sparkzxl.iam.core.assurance.FactorEvidence recorded = authenticationEvidence(authentication,
                descriptor, (String) tenantId, client.clientId());
        // 认证已在交互之外完成；把本次认证方法写入服务端交互属性，执行链据此继承可信因子证据
        // （宿主声明页不产生证据：执行链只对已注册方法按描述器重建类别/强度）。
        Map<String, Object> authenticationAttributes = new LinkedHashMap<>();
        authenticationAttributes.put(
                TrustedInteractionAttributes.KEY_HOST_AUTHENTICATION_METHOD,
                method.value());
        if (recorded != null) {
            authenticationAttributes.put(TrustedInteractionAttributes.KEY_FACTOR_EVIDENCE,
                    Collections.singletonList(recorded));
        }
        interactionStore.save(context.withAttributes(authenticationAttributes));
        try {
            // 宿主在交互之外完成认证（首次登录最常见的路径）：必须取回执行链累积的可信因子证据，
            // 控制器据此建立携带证据的 SSO 会话，后续 SSO 复用不必重复认证。
            com.github.sparkzxl.iam.spring.web.server.interaction.FlowCompletionResult completion =
                    authorizationInteractionOrchestrator.completeInteraction(context.interactionId(),
                            context.csrfToken(), context.subject(), identity, Collections.emptyMap(), consent);
            // 会话身份统一取路由加工后的 authorizationIdentity（携带服务端生成的 sid，供 ID Token 与
            // 免确认退出绑定当前 SSO 会话）；仅在路由未返回身份时回退宿主认证身份。
            AuthenticatedIdentity sessionIdentity = completion.authorizationIdentity() != null
                    ? completion.authorizationIdentity() : identity;
            return new AuthorizationInteractionResumeResult(completion.renderResult(), sessionIdentity,
                    rememberMeLifetime(context), completion.factorEvidence());
        } catch (RuntimeException exception) {
            log.error("Authorization resume failed after password authentication: interactionId={}, tenantId={}, "
                            + "clientId={}, exceptionType={}",
                    context.interactionId(), tenantId, client.clientId(), exception.getClass().getName(), exception);
            throw exception;
        }
    }

    /**
     * 把本次认证的因子证据投影为已登记 ACR/AMR 写入身份声明。
     *
     * <p>方法无法证明任何因子（例如联合身份）时不声明 ACR，避免发出未登记等级。</p>
     */
    private static AuthenticatedIdentity withAssuranceClaims(
            com.github.sparkzxl.iam.authentication.AuthenticationResult authentication,
            com.github.sparkzxl.iam.authentication.AuthenticationMethodDescriptor descriptor,
            String tenantId, String clientId) {
        com.github.sparkzxl.iam.authentication.AuthenticationEvidence evidence = authentication.evidence();
        AuthenticatedIdentity identity = authentication.identity();
        if (evidence == null || descriptor.factorCategories().isEmpty()) {
            return identity;
        }
        // 按实际完成情况收敛因子：未做用户验证的 Passkey 只计持有因子，不计强因子。
        com.github.sparkzxl.iam.core.assurance.FactorEvidence recorded = authenticationEvidence(
                authentication, descriptor, tenantId, clientId);
        return com.github.sparkzxl.iam.server.assurance.AssuranceIdentityClaims.stamp(identity,
                com.github.sparkzxl.iam.server.assurance.AssuranceIdentityClaims
                        .achievedAcr(java.util.Collections.singletonList(recorded)),
                evidence.amr());
    }

    /**
     * 投影非 Flow 主体认证产生的可信因子证据。
     *
     * @param authentication 认证结果
     * @param descriptor     认证方法描述器
     * @param tenantId       租户标识
     * @param clientId       客户端标识
     * @return 因子证据；方法无法证明因子时返回 {@code null}
     */
    private static com.github.sparkzxl.iam.core.assurance.FactorEvidence authenticationEvidence(
            com.github.sparkzxl.iam.authentication.AuthenticationResult authentication,
            com.github.sparkzxl.iam.authentication.AuthenticationMethodDescriptor descriptor,
            String tenantId, String clientId) {
        com.github.sparkzxl.iam.authentication.AuthenticationEvidence evidence = authentication.evidence();
        if (evidence == null || descriptor.factorCategories().isEmpty()) {
            return null;
        }
        return FactorEvidenceProjector.from(descriptor, evidence.amr(), evidence.subject(),
                tenantId, clientId, evidence.verifiedAt());
    }

    private AuthenticationCommand.Complete authenticationCommand(AuthenticationMethod method,
                                                                 AuthenticationProofDTO proofRequest) {
        if (proofRequest instanceof PasswordAuthenticationProofDTO) {
            PasswordAuthenticationProofDTO password = (PasswordAuthenticationProofDTO) proofRequest;
            if (password.password() == null || password.password().length == 0) {
                throw AuthorizationInteractionException.invalidRequest();
            }
            return AuthenticationCommand.complete(method,
                    new PasswordAuthenticationProof(password.getUsername(), password.password()));
        }
        if (proofRequest instanceof PasskeyAuthenticationProofDTO) {
            PasskeyAuthenticationProofDTO passkey = (PasskeyAuthenticationProofDTO) proofRequest;
            return AuthenticationCommand.complete(method, new PasskeyAuthenticationProof(
                    passkey.getChallengeId(), passkey.getId(), passkey.getRawId(), passkey.getClientDataJson(),
                    passkey.getAuthenticatorData(), passkey.getSignature(), passkey.getUserHandle()));
        }
        if (proofRequest instanceof SocialAuthenticationProofDTO) {
            SocialAuthenticationProofDTO social = (SocialAuthenticationProofDTO) proofRequest;
            return AuthenticationCommand.complete(method, new SocialAuthenticationProof(
                    social.getProviderId(), social.getExternalSubject(), social.getCallbackReference()));
        }
        throw AuthorizationInteractionException.invalidRequest();
    }

    private VerificationCommand verificationCommand(VerificationCompleteCommandDTO commandRequest) {
        VerificationMethod method = verificationMethod(commandRequest.getMethod());
        VerificationProofDTO proof = commandRequest.getProof();
        String value;
        if (proof instanceof OtpVerificationProofDTO) {
            value = ((OtpVerificationProofDTO) proof).getValue();
        } else if (proof instanceof RecoveryCodeVerificationProofDTO) {
            value = ((RecoveryCodeVerificationProofDTO) proof).getValue();
        } else {
            throw AuthorizationInteractionException.invalidRequest();
        }
        try {
            return VerificationCommand.complete(method,
                    method.equals(VerificationMethod.RECOVERY_CODE)
                            ? new RecoveryCodeVerificationProof(value) : new OtpVerificationProof(value));
        } catch (RuntimeException exception) {
            throw AuthorizationInteractionException.invalidRequest();
        }
    }

    /**
     * 校验当前交互并拒绝授权请求。
     *
     * @param request 拒绝请求
     * @return 授权端点渲染结果
     */
    @Override
    public IamResponse deny(AuthorizationInteractionDenyDTO request) {
        return deny(findActive(request.getInteractionId()), request);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IamResponse deny(AuthorizationInteractionContext interactionContext,
                            AuthorizationInteractionDenyDTO request) {
        AuthorizationInteractionContext context = requireActive(interactionContext);
        if (StringUtils.isBlank(context.subject()) || !Objects.equals(context.csrfToken(), request.getCsrfToken())) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        return authorizationInteractionOrchestrator.deny(request.getInteractionId(), request.getCsrfToken(),
                context.subject());
    }

    /**
     * 按交互中的“记住登录”意图与完成会话创建时的最新租户策略计算持久会话时长。
     *
     * @param context 授权交互上下文
     * @return 租户策略和交互意图均允许时的持久会话时长；否则返回 {@code null}
     */
    private Duration rememberMeLifetime(AuthorizationInteractionContext context) {
        if (RememberMeInteractionAttributes.preferredLifetime(context.attributes()) == null) {
            return null;
        }
        return RememberMeInteractionAttributes.preferredLifetime(context.attributes(), trustedApplication(context));
    }

    /**
     * 从等待附加验证的交互上下文中提取可信主体。
     *
     * @param context 授权交互上下文
     * @return 用户主体标识
     */
    private static String subjectForVerification(AuthorizationInteractionContext context) {
        String subject = context.authenticatedIdentity() == null
                || context.authenticatedIdentity().principal() == null
                ? context.subject() : context.authenticatedIdentity().principal().subject();
        if (StringUtils.isBlank(subject) || StringUtils.isBlank(context.flowSessionReference())) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        return subject;
    }

    /**
     * 从属性映射中读取字符串值。
     *
     * @param attributes 属性映射
     * @param key        属性键
     * @return 字符串形式的属性值；不存在时返回 {@code null}
     */
    private static String stringAttribute(Map<String, Object> attributes, String key) {
        Object value = attributes.get(key);
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 重发当前附加验证挑战。
     *
     * @param request 统一恢复请求
     * @return 授权端点渲染结果
     */
    @Override
    public IamResponse resend(AuthorizationInteractionResumeDTO request) {
        return resend(findActive(request.getInteractionId()), request);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IamResponse resend(AuthorizationInteractionContext interactionContext,
                              AuthorizationInteractionResumeDTO request) {
        AuthorizationInteractionContext context = requireActive(interactionContext);
        if (!Objects.equals(context.csrfToken(), request.getCsrfToken())) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        VerificationCommand command = VerificationCommand.resend(
                verificationMethod(resendMethod(request.getCommand())));
        return authorizationInteractionOrchestrator.resendVerificationFlow(context, request.getCsrfToken(),
                subjectForVerification(context),
                Collections.singletonMap(FlowContext.KEY_VERIFICATION_COMMAND, command));
    }

    private String resendMethod(AuthorizationInteractionCommandDTO command) {
        if (command instanceof VerificationResendCommandDTO) {
            return ((VerificationResendCommandDTO) command).getMethod();
        }
        throw AuthorizationInteractionException.invalidRequest();
    }

    /**
     * 根据授权交互中的客户端标识获取可信租户应用登录策略。
     *
     * @param context 授权交互上下文
     * @return 应用登录策略
     */
    private LoginPolicySnapshot trustedApplication(AuthorizationInteractionContext context) {
        return applicationLoginPolicyQuery.findByApplicationId(ApplicationId.of(context.originalRequest().clientId()))
                .orElseThrow(AuthorizationInteractionException::recordNotFound);
    }

    /**
     * 读取授权交互上下文中的字符串属性。
     *
     * @param context 授权交互上下文
     * @param name    属性名称
     * @return 字符串形式的属性值；不存在时返回 {@code null}
     */
    private String stringAttribute(AuthorizationInteractionContext context, String name) {
        Object value = context.attributes().get(name);
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 获取仍处于有效期内的授权交互上下文。
     *
     * @param interactionId 授权交互标识
     * @return 有效的授权交互上下文
     */
    private AuthorizationInteractionContext findActive(String interactionId) {
        return getAuthorizationInteractionContext(interactionId, interactionStore);
    }

    /**
     * 校验入口层已解析的交互快照仍在有效期内。
     *
     * <p>入口层（{@code ApolloInteractionContextRunner}）已经读取一次交互快照，应用服务不再重复
     * {@code interactionStore.findById}；过期判定与移除语义与 {@link #findActive(String)} 保持一致。</p>
     *
     * @param context 入口层已解析的交互快照；{@code null} 表示交互不存在
     * @return 未过期的交互快照
     */
    private AuthorizationInteractionContext requireActive(AuthorizationInteractionContext context) {
        if (context == null) {
            throw AuthorizationInteractionException.interactionNotFound();
        }
        if (context.isExpired(Instant.now())) {
            interactionStore.remove(context.interactionId());
            throw AuthorizationInteractionException.interactionExpiredOrConsumed();
        }
        return context;
    }

    /**
     * 从交互存储中读取上下文并校验其有效期。
     *
     * @param interactionId    授权交互标识
     * @param interactionStore 授权交互状态存储
     * @return 未过期的授权交互上下文
     */
    @NonNull
    public static AuthorizationInteractionContext getAuthorizationInteractionContext(String interactionId,
                                                                                     AuthorizationInteractionStore interactionStore) {
        if (StringUtils.isBlank(interactionId)) {
            throw AuthorizationInteractionException.invalidRequestParameter();
        }
        AuthorizationInteractionContext context = interactionStore.findById(interactionId)
                .orElseThrow(AuthorizationInteractionException::interactionNotFound);
        if (context.isExpired(Instant.now())) {
            interactionStore.remove(interactionId);
            throw AuthorizationInteractionException.interactionExpiredOrConsumed();
        }
        return context;
    }

    /**
     * 原子消费一个有效的授权交互上下文，防止同一交互被重复提交。
     *
     * @param interactionId 授权交互标识
     * @return 被消费的授权交互上下文
     */
    private AuthorizationInteractionContext consumeActive(String interactionId) {
        findActive(interactionId);
        return interactionStore.consume(interactionId)
                .orElseThrow(AuthorizationInteractionException::interactionExpiredOrConsumed);
    }


    /**
     * 解析主体认证方法。
     *
     * @param value 方法编码
     * @return 主体认证方法
     */
    private AuthenticationMethod authenticationMethod(String value) {
        try {
            return AuthenticationMethod.of(value);
        } catch (RuntimeException exception) {
            throw AuthorizationInteractionException.invalidRequest();
        }
    }

    /**
     * 解析附加验证方法。
     *
     * <p>内建与宿主自定义编码走同一条解析路径；未支持的编码按无效交互入参处理。</p>
     *
     * @param value 方法编码
     * @return 附加验证方法
     */
    private VerificationMethod verificationMethod(String value) {
        VerificationMethod method = verificationMethodResolver.resolveOrNull(value);
        if (method == null) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        return method;
    }

}
