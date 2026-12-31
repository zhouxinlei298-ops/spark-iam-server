package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.bff.BffCsrfTokenService;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ParameterNames;
import com.github.sparkzxl.iam.core.observability.IamEventCategory;
import com.github.sparkzxl.iam.core.observability.IamEventResult;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEvents;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationRequest;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationUrlBuilder;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2CallbackRequest;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2CallbackStateException;
import com.github.sparkzxl.iam.oauth2.client.error.OAuth2ClientException;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidence;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidenceStore;
import com.github.sparkzxl.iam.oidc.client.OidcAuthorizationRequestService;
import com.github.sparkzxl.iam.oidc.client.flow.*;
import com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParClient;
import com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParRequest;
import com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParResponse;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.bff.domain.model.BffLoginContext;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import com.github.sparkzxl.oauth.bff.domain.policy.BffObservabilityOperation;
import com.github.sparkzxl.oauth.bff.domain.policy.BffPromptPolicy;
import com.github.sparkzxl.oauth.bff.infrastructure.security.*;
import org.springframework.http.ResponseEntity;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.net.URI;
import java.time.Instant;
import java.util.*;

/**
 * BFF认证应用服务。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
@Slf4j
public class BffAuthenticationApplicationService {

    /**
     * 一次性恢复令牌查询参数名。
     *
     * <p>与框架 {@code AuthorizationInteractionRecoveryService#PARAMETER_RECOVERY_TOKEN} 保持一致
     * （ADR-0004 D2.b）；本模块不依赖 web-core，因此在此以常量声明并由测试固定。</p>
     */
    static final String PARAMETER_RECOVERY_TOKEN = "recovery_token";

    private final BffProperties properties;
    private final BffSessionStore bffSessionStore;
    private final BffSessionCookieService bffSessionCookieService;
    private final OidcClientRegistrationRepository registrationRepository;
    private final OidcAuthorizationRequestService oidcAuthorizationRequestService;
    private final OAuth2AuthorizationUrlBuilder authorizationUrlBuilder;
    private final OAuth2ParClient parClient;
    private final BffOidcCallbackService oidcCallbackService;
    private final ExternalLoginEvidenceStore evidenceStore;
    private final BffTokenRevocation tokenRevocation;
    private final BffCsrfTokenService tokenService;
    private final IamObservabilityEventListener observabilityListener;
    private final BffResponseAssembler responseAssembler;

    /**
     * BffAuthenticationApplicationService构造器。
     *
     * @param properties                      BFF 配置属性
     * @param bffSessionStore                 BFF 会话存储
     * @param bffSessionCookieService         BFF 会话 Cookie 读写服务
     * @param registrationRepository          OIDC 客户端注册信息仓库
     * @param oidcAuthorizationRequestService OIDC 授权请求构建服务
     * @param authorizationUrlBuilder         授权端点地址构建器
     * @param parClient                       PAR 客户端；{@code null} 表示未装配 PAR 能力
     * @param oidcCallbackService             OIDC 回调处理服务
     * @param evidenceStore                   认证证据存储
     * @param tokenRevocation                 令牌撤销支持
     * @param tokenService                    CSRF 令牌服务
     * @param observabilityListener           可观测性事件监听器
     * @param responseAssembler               响应组装器
     */
    public BffAuthenticationApplicationService(BffProperties properties,
                                               BffSessionStore bffSessionStore,
                                               BffSessionCookieService bffSessionCookieService,
                                               OidcClientRegistrationRepository registrationRepository,
                                               OidcAuthorizationRequestService oidcAuthorizationRequestService,
                                               OAuth2AuthorizationUrlBuilder authorizationUrlBuilder,
                                               OAuth2ParClient parClient,
                                               BffOidcCallbackService oidcCallbackService,
                                               ExternalLoginEvidenceStore evidenceStore,
                                               BffTokenRevocation tokenRevocation,
                                               BffCsrfTokenService tokenService,
                                               IamObservabilityEventListener observabilityListener,
                                               BffResponseAssembler responseAssembler) {
        this.properties = properties;
        this.bffSessionStore = bffSessionStore;
        this.bffSessionCookieService = bffSessionCookieService;
        this.registrationRepository = registrationRepository;
        this.oidcAuthorizationRequestService = oidcAuthorizationRequestService;
        this.authorizationUrlBuilder = authorizationUrlBuilder;
        this.parClient = parClient;
        this.oidcCallbackService = oidcCallbackService;
        this.evidenceStore = evidenceStore;
        this.tokenRevocation = tokenRevocation;
        this.tokenService = tokenService;
        this.observabilityListener = observabilityListener == null
                ? IamObservabilityEventListener.NO_OP : observabilityListener;
        this.responseAssembler = responseAssembler;
    }

    /**
     * 登录。
     *
     * <p>prompt 只接受白名单取值（{@code login} / {@code consent}），归一化后随受控登录事务透传；
     * 其余取值在此再次 fail-closed，避免绕过控制器入口。</p>
     *
     * @param returnPath 登录完成后跳转的前端路径，可为空
     * @param prompt     授权提示，仅接受 login 或 consent
     * @return 302 重定向到授权端点
     */
    public ResponseEntity<Void> login(String returnPath, String prompt) {
        if (!BffPromptPolicy.supports(prompt)) {
            throw new IllegalArgumentException("Only prompt=login or prompt=consent is supported");
        }
        OidcClientRegistration registration = registration();
        URI redirectUri = requireUri(registration.oauth2().redirectUri(), "BFF redirect URI is not configured");
        Map<String, String> additionalParameters = new HashMap<>();
        String normalizedPrompt = BffPromptPolicy.normalize(prompt);
        if (normalizedPrompt != null) {
            additionalParameters.put(OAuth2ParameterNames.PROMPT, normalizedPrompt);
        }
        // A-01（2026-11-05）：登录授权请求携带 console resource indicator 与 console scopes，
        // 会话令牌 authorized_resource 命中 console 面后才能通过 admin 边界（令牌即凭据）。
        // resource 为空（未配置）时不携带——由 AS 侧 console 判定拒绝，BFF 不伪造。
        if (StringUtils.isNotBlank(properties.getConsoleResource())) {
            additionalParameters.put(OAuth2ParameterNames.RESOURCE, properties.getConsoleResource());
        }
        // state 与 nonce 只能由框架生成：宿主不再提供 state，也不再把 nonce 塞进授权参数或会话属性
        OAuth2AuthorizationRequest authorizationRequest = oidcAuthorizationRequestService.authorizationRequest(
                consoleLoginRequest(registration, redirectUri, additionalParameters));
        bffSessionStore.saveLoginContext(authorizationRequest.state(),
                new BffLoginContext(responseAssembler.normalizeReturnTo(returnPath), normalizedPrompt),
                properties.getStateTtl());
        return redirectToAuthorizationEndpoint(authorizationRequest);
    }

    /**
     * 回调。
     *
     * @param code             授权码
     * @param state            登录事务 state，用于找回登录上下文
     * @param error            授权服务器返回的错误码，成功时为空
     * @param errorDescription 错误描述，成功时为空
     * @param request          当前请求，用于读取一次性恢复令牌
     * @param response         当前响应，用于写入回调 Cookie
     * @return 302 重定向回前端；失败时重定向到失败页
     */
    public ResponseEntity<Void> callback(String code, String state, String error, String errorDescription,
                                         HttpServletRequest request, HttpServletResponse response) {
        String recoveryToken = recoveryToken(request);
        try {
            OidcClientRegistration registration = registration();
            OidcProtocolCompletion completion = oidcCallbackService.complete(
                    new OidcLoginAuthenticationRequest(registration,
                            OAuth2CallbackRequest.builder().code(code).state(state)
                                    .error(error)
                                    .errorDescription(errorDescription).build()));
            ExternalLoginEvidence evidence = consumeEvidence(completion);
            BffSession bffSession = createSession(registration, evidence, request);
            bffSessionStore.saveSession(bffSession);
            publishSessionCreated(bffSession);
            bffSessionCookieService.write(response, bffSession.sessionId(), bffSession.expiresAt());
            return responseAssembler.redirect(frontendReturnTo(state));
        } catch (OAuth2CallbackStateException exception) {
            BffCallbackFailure failure = BffCallbackFailure.CALLBACK_INVALID;
            log.warn("BFF OIDC callback rejected | callbackFailure={} errorType={} errorCode={}",
                    failure.publicError(), exception.getClass().getSimpleName(), exception.code());
            publishCallbackFailure(failure, exception);
            return responseAssembler.redirectFailure(failure);
        } catch (OAuth2ClientException exception) {
            BffCallbackFailure failure = BffCallbackFailure.fromOAuthError(exception.code());
            log.warn("BFF OIDC callback rejected by authorization server | callbackFailure={} errorType={} errorCode={}",
                    failure.publicError(), exception.getClass().getSimpleName(), exception.code());
            publishCallbackFailure(failure, exception);
            if (isRecoverableTimeout(exception.code()) && recoveryToken != null
                    && !bffSessionStore.isRecoveryAttempt(state)) {
                // 可恢复超时（原请求与客户端事务仍可验证）且预算未用：重建一次性授权事务并携带
                // recovery_token 重启。预算随新 state 延续，新事务再次失效时不再重启（不进入循环）。
                log.info("BFF OIDC callback restarted for recoverable timeout | registrationId={}, "
                        + "errorCode={}, budgetUsed=false", properties.getRegistrationId(), exception.code());
                return restartAfterRecoverableTimeout(recoveryToken, state);
            }
            discardFailedCallback(state, request, response);
            return responseAssembler.redirectFailure(failure);
        } catch (RuntimeException exception) {
            BffCallbackFailure failure = BffCallbackFailure.AUTHENTICATION_FAILED;
            log.error("BFF OIDC callback failed | callbackFailure={} errorType={}",
                    failure.publicError(), exception.getClass().getSimpleName(), exception);
            publishCallbackFailure(failure, exception);
            discardFailedCallback(state, request, response);
            return responseAssembler.redirectFailure(failure);
        }
    }

    /**
     * 可恢复超时后的有限重启。
     *
     * <p>原 Client 校验自身 state 与浏览器事务通过后才走到这里：保留安全 return path，生成全新的
     * {@code state} / {@code nonce} / PKCE，并把一次性 {@code recovery_token} 交给标准授权端点消费。
     * 旧事务的材料不复用（不复活 {@code state}、{@code nonce} 或 verifier）。</p>
     *
     * @param recoveryToken 一次性恢复令牌
     * @param state         原事务 state（已由回调校验）
     * @return 重启后的顶层重定向
     */
    private ResponseEntity<Void> restartAfterRecoverableTimeout(String recoveryToken, String state) {
        OidcClientRegistration registration = registration();
        URI redirectUri = requireUri(registration.oauth2().redirectUri(),
                "BFF redirect URI is not configured");
        Optional<BffLoginContext> savedContext = bffSessionStore.consumeLoginContext(state);
        if (!savedContext.isPresent()) {
            return responseAssembler.redirectFailure(BffCallbackFailure.CALLBACK_INVALID);
        }
        BffLoginContext loginContext = savedContext.get();
        String returnTo = loginContext.returnTo();
        Map<String, String> additionalParameters = new HashMap<>();
        additionalParameters.put(PARAMETER_RECOVERY_TOKEN, recoveryToken);
        if (loginContext.prompt() != null) {
            additionalParameters.put(OAuth2ParameterNames.PROMPT, loginContext.prompt());
        }
        OAuth2AuthorizationRequest authorizationRequest = oidcAuthorizationRequestService.authorizationRequest(
                consoleLoginRequest(registration, redirectUri, additionalParameters));
        bffSessionStore.saveLoginContext(authorizationRequest.state(),
                new BffLoginContext(responseAssembler.normalizeReturnTo(returnTo), loginContext.prompt()),
                properties.getStateTtl());
        bffSessionStore.saveRecoveryAttempt(authorizationRequest.state(), properties.getStateTtl());
        publishRecoveryAttempt(returnTo);
        return redirectToAuthorizationEndpoint(authorizationRequest);
    }

    /**
     * 把已建立的授权事务投递给授权端点。
     *
     * <p>注册配置了 PAR 端点且装配了 PAR 客户端时走 RFC 9126：授权参数（含可选的
     * {@code recovery_token}）在推送阶段提交，浏览器只携带 {@code client_id} 与 {@code request_uri}；
     * 否则保持既有的直接参数跳转。两条路径共用框架的授权 URL 构建器，宿主不自行拼 URL。</p>
     *
     * <p>日志只记录投递方式与 registrationId：{@code request_uri} 与 {@code recovery_token} 属于一次性
     * 凭据，不得写入日志、指标或审计。</p>
     *
     * @param authorizationRequest 已建立并保存的授权事务
     * @return 顶层重定向
     */
    private ResponseEntity<Void> redirectToAuthorizationEndpoint(
            OAuth2AuthorizationRequest authorizationRequest) {
        if (authorizationUrlBuilder == null) {
            throw new IllegalStateException("OAuth2AuthorizationUrlBuilder is not available");
        }
        OAuth2ClientRegistration registration = authorizationRequest.registration();
        if (parClient != null && registration != null && registration.parEndpoint() != null) {
            OAuth2ParResponse parResponse = parClient.push(
                    OAuth2ParRequest.fromAuthorizationRequest(authorizationRequest));
            log.info("BFF authorization request pushed via PAR | registrationId={}",
                    registration.registrationId());
            return responseAssembler.redirect(
                    authorizationUrlBuilder.buildWithRequestUri(registration, parResponse.requestUri()));
        }
        return responseAssembler.redirect(authorizationUrlBuilder.build(authorizationRequest));
    }

    private void publishRecoveryAttempt(String returnTo) {
        Map<String, String> attrs = IamObservabilityEvents.attributes();
        attrs.put("registrationId", properties.getRegistrationId());
        attrs.put("returnTo", returnTo);
        IamObservabilityEvents.publish(observabilityListener, IamEventCategory.INTERACTION_LIFECYCLE,
                BffObservabilityOperation.BFF_INTERACTION_RECOVERY_ATTEMPT.value(), null, IamEventResult.SUCCESS,
                null, "BFF restarted authorization after recoverable interaction timeout", attrs);
    }

    private static String recoveryToken(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String token = request.getParameter(PARAMETER_RECOVERY_TOKEN);
        return token == null || token.trim().isEmpty() ? null : token.trim();
    }

    /**
     * 判定授权服务器回调错误是否属于"可恢复超时"。
     *
     * <p>只认标准码 {@code temporarily_unavailable}，且必须同时携带一次性 {@code recovery_token}：
     * 落点解析失败等配置类 {@code temporarily_unavailable} 不携带令牌，因此不会进入自动重启
     * （计划 §11.2）。不解析 {@code error_description} 文本决定是否重试。</p>
     *
     * @param errorCode 授权服务器返回的标准错误码
     * @return 可恢复时返回 true
     */
    private static boolean isRecoverableTimeout(String errorCode) {
        return com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes.TEMPORARILY_UNAVAILABLE.equals(errorCode);
    }

    private BffSession createSession(OidcClientRegistration registration, ExternalLoginEvidence evidence,
                                     HttpServletRequest request) {
        AuthenticatedIdentity identity = buildIdentity(evidence);
        // A-01 纵深校验（2026-11-05）：console 会话只允许 master 用户建立（AS admin 边界之外的第二道）；
        // 抛出 RuntimeException 由 callback 统一按 AUTHENTICATION_FAILED 渲染并丢弃半建会话
        Object userType = identity.claims() == null ? null : identity.claims().get("userType");
        if (!OauthConstant.APP_ID_MASTER.equals(userType)) {
            log.warn("BFF console session rejected: actor is not a master user | subject={} userType={}",
                    identity.principal().subject(), userType);
            throw new IllegalStateException("console session requires master user type");
        }
        Instant issuedAt = Instant.now();
        // 会话安全元数据只在服务端登录时采集一次：publicHandle 供会话管理使用（不暴露 sessionId），
        // IP / User-Agent 原始值仅入库，展示前必须经 BffClientDeviceInfo 脱敏。
        return BffSession.from(tokenService.generate(), identity,
                registration.oauth2().registrationId(), tokenService.generate(),
                evidence.tokenResponse(), issuedAt.plus(properties.getSessionTtl()),
                BffResponseAssembler.normalizeTenantId(properties.getDefaultTenantId()),
                tokenService.generate(), issuedAt, issuedAt,
                BffClientRequestEvidence.clientIp(request), BffClientRequestEvidence.userAgent(request),
                idTokenOf(evidence));
    }

    /**
     * 读取本次登录拿到的 ID Token，仅存入服务端会话用于标准 OIDC 退出。
     *
     * <p>ID Token 不返回前端、不写日志、不进入浏览器存储；缺失时返回 null，退出流程按
     * "无法证明当前会话"处理，不会退回任何自定义信任链。</p>
     *
     * @param evidence 已完成协议校验的登录证据
     * @return ID Token；未请求 openid 或响应未携带时返回 null
     */
    private static String idTokenOf(ExternalLoginEvidence evidence) {
        Object value = evidence.tokenResponse().additionalClaims()
                .get(com.github.sparkzxl.iam.oidc.client.OidcParameterNames.ID_TOKEN);
        return value instanceof String && !((String) value).trim().isEmpty() ? (String) value : null;
    }

    /**
     * 构造 console 登录请求（A-01，2026-11-05）。
     *
     * <p>console 会话令牌必须同时携带两件事实，否则 admin 边界无从判定：
     * ① {@code authorized_resource} 命中 console resource（RFC 8707）；
     * ② {@code iam.admin.read/write/platform} 出现在 authorizedScopes。
     * 两者都在此处显式请求——不依赖注册侧默认 scopes，避免"配置漂移导致会话静默缺权"。</p>
     *
     * @param registration         客户端注册信息
     * @param redirectUri          回调地址
     * @param additionalParameters 其他授权参数（prompt/recovery_token 等）
     * @return 授权请求
     */
    private OidcLoginRequest consoleLoginRequest(OidcClientRegistration registration, URI redirectUri,
                                                 Map<String, String> additionalParameters) {
        OidcLoginRequest.Builder builder = OidcLoginRequest.builder(registration, redirectUri)
                .stateTtl(properties.getStateTtl())
                .additionalParameters(additionalParameters);
        java.util.List<String> consoleScopes = properties.getConsoleScopes();
        if (consoleScopes != null && !consoleScopes.isEmpty()) {
            builder.scopes(new LinkedHashSet<>(consoleScopes));
        }
        return builder.build();
    }

    private void publishSessionCreated(BffSession bffSession) {
        log.info("BFF session created; registrationId={}, sessionTtl={}, issuedAt={}, sessionExpiresAt={}, accessTokenExpiresAt={}",
                bffSession.registrationId(), properties.getSessionTtl(), bffSession.expiresAt().minus(properties.getSessionTtl()),
                bffSession.expiresAt(), bffSession.accessTokenExpiresAt());
        Map<String, String> attrs = IamObservabilityEvents.attributes();
        attrs.put("registrationId", bffSession.registrationId());
        attrs.put("subject", bffSession.identity().principal().subject());
        IamObservabilityEvents.publish(observabilityListener, IamEventCategory.SESSION_LIFECYCLE,
                BffObservabilityOperation.BFF_SESSION_CREATED.value(), null, IamEventResult.SUCCESS, null,
                "BFF session created via OIDC callback", attrs);
    }

    private void publishCallbackFailure(BffCallbackFailure failure, RuntimeException exception) {
        Map<String, String> attrs = IamObservabilityEvents.attributes();
        attrs.put("registrationId", properties.getRegistrationId());
        attrs.put("errorType", exception.getClass().getSimpleName());
        attrs.put("publicError", failure.publicError());
        IamObservabilityEvents.publish(observabilityListener, IamEventCategory.AUTHORIZATION_PROTOCOL,
                BffObservabilityOperation.BFF_CALLBACK_ERROR.value(), null, IamEventResult.FAILURE, failure.observabilityError(),
                failure.description(), attrs);
    }

    private String frontendReturnTo(String state) {
        return responseAssembler.frontendLocation(
                bffSessionStore.consumeReturnTo(state).orElse("/"));
    }

    private ExternalLoginEvidence consumeEvidence(OidcProtocolCompletion completion) {
        if (completion == null) {
            throw new IllegalStateException("OIDC callback did not produce protocol completion");
        }
        ExternalLoginEvidence evidence = evidenceStore.consume(completion.evidenceReference())
                .orElseThrow(() -> new IllegalStateException(
                        "OIDC callback evidence is unavailable or already consumed"));
        if (!StringUtils.equals(completion.registrationId(), evidence.registrationId())
                || !StringUtils.equals(completion.externalSubject(), evidence.externalSubject())) {
            throw new IllegalStateException("OIDC callback evidence does not match protocol completion");
        }
        return evidence;
    }

    private AuthenticatedIdentity buildIdentity(ExternalLoginEvidence evidence) {
        Map<String, Object> claims = new LinkedHashMap<>(evidence.verifiedClaims());
        claims.put("sub", evidence.externalSubject());
        IdentityPrincipal principal = new IdentityPrincipal(evidence.externalSubject(),
                stringClaim(claims, "preferred_username"), stringClaim(claims, "name"),
                stringClaim(claims, "email"),
                stringClaim(claims, "tenant_id") == null
                        ? stringClaim(claims, "tenantId") : stringClaim(claims, "tenant_id"),
                Collections.emptyMap());
        return new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(),
                Collections.unmodifiableMap(claims));
    }

    private String stringClaim(Map<String, Object> claims, String key) {
        Object value = claims.get(key);
        return value instanceof String ? (String) value : null;
    }

    private OidcClientRegistration registration() {
        return registrationRepository.findByRegistrationId(properties.getRegistrationId())
                .orElseThrow(() -> new IllegalStateException("BFF OIDC registration is not configured"));
    }

    private void discardFailedCallback(String state, HttpServletRequest request,
                                       HttpServletResponse response) {
        if (StringUtils.isNotBlank(state)) {
            bffSessionStore.consume(state);
            bffSessionStore.consumeReturnTo(state);
        }
        clearExistingSession(request, response);
    }

    private void clearExistingSession(HttpServletRequest request, HttpServletResponse response) {
        Optional<String> sessionId = bffSessionCookieService.readSessionId(request);
        if (sessionId.isPresent()) {
            Optional<BffSession> session = bffSessionStore.findSession(sessionId.get());
            session.ifPresent(this::revokeTokens);
            bffSessionStore.removeSession(sessionId.get());
        }
        bffSessionCookieService.clear(response);
    }

    private void revokeTokens(BffSession session) {
        OidcClientRegistration registration = registrationRepository
                .findByRegistrationId(session.registrationId()).orElse(null);
        String clientId = registration == null ? null : registration.oauth2().clientId();
        try {
            if (StringUtils.isNotBlank(session.refreshToken())) {
                tokenRevocation.revoke(session.refreshToken(), BffTokenRevocation.HINT_REFRESH_TOKEN, clientId);
            } else if (StringUtils.isNotBlank(session.accessToken())) {
                tokenRevocation.revoke(session.accessToken(), BffTokenRevocation.HINT_ACCESS_TOKEN, clientId);
            }
        } catch (RuntimeException exception) {
            log.warn("BFF token revocation failed during callback failure | registrationId={} subject={} errorType={}",
                    session.registrationId(), session.identity().principal().subject(),
                    exception.getClass().getSimpleName());
        }
    }

    private URI requireUri(URI uri, String message) {
        if (uri == null) {
            throw new IllegalStateException(message);
        }
        return uri;
    }
}
