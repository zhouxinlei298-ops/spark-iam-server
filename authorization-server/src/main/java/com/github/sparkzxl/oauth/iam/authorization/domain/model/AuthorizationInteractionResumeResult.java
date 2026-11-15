package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.assurance.FactorEvidence;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 授权交互恢复结果。
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
public final class AuthorizationInteractionResumeResult {

    private final IamResponse response;
    private final AuthenticatedIdentity authenticatedIdentity;
    private final Duration rememberMeLifetime;
    private final boolean authenticationChallenge;
    private final boolean protocolRefusal;
    /**
     * 执行链完成时累积的服务端可信因子证据。
     *
     * <p>控制器据此建立携带证据的 SSO 会话，使后续 SSO 复用无需重复认证即可还原已达成等级。</p>
     */
    private final List<FactorEvidence> factorEvidence;

    /**
     * AuthorizationInteractionResumeResult构造器。
     *
     * @param response              响应参数
     * @param authenticatedIdentity authenticated身份参数
     */
    public AuthorizationInteractionResumeResult(IamResponse response,
                                                AuthenticatedIdentity authenticatedIdentity) {
        this(response, authenticatedIdentity, null, false, false, null);
    }

    /**
     * AuthorizationInteractionResumeResult构造器。
     *
     * @param response              响应参数
     * @param authenticatedIdentity authenticated身份参数
     * @param rememberMeLifetime    rememberMeLifetime参数
     */
    public AuthorizationInteractionResumeResult(IamResponse response,
                                                AuthenticatedIdentity authenticatedIdentity,
                                                Duration rememberMeLifetime) {
        this(response, authenticatedIdentity, rememberMeLifetime, false, false, null);
    }

    /**
     * AuthorizationInteractionResumeResult构造器。
     *
     * @param response              响应参数
     * @param authenticatedIdentity authenticated身份参数
     * @param rememberMeLifetime    rememberMeLifetime参数
     * @param factorEvidence        执行链累积的可信因子证据；可为 null
     */
    public AuthorizationInteractionResumeResult(IamResponse response,
                                                AuthenticatedIdentity authenticatedIdentity,
                                                Duration rememberMeLifetime,
                                                List<FactorEvidence> factorEvidence) {
        this(response, authenticatedIdentity, rememberMeLifetime, false, false, factorEvidence);
    }

    private AuthorizationInteractionResumeResult(IamResponse response,
                                                 AuthenticatedIdentity authenticatedIdentity,
                                                 Duration rememberMeLifetime,
                                                 boolean authenticationChallenge,
                                                 boolean protocolRefusal,
                                                 List<FactorEvidence> factorEvidence) {
        if (authenticationChallenge && response == null) {
            throw new IllegalArgumentException("challenge result must carry a response");
        }
        if (protocolRefusal && (response == null || authenticatedIdentity != null)) {
            throw new IllegalArgumentException("protocol refusal must carry a response only");
        }
        if (!authenticationChallenge && !protocolRefusal
                && (response == null || authenticatedIdentity == null)) {
            throw new IllegalArgumentException("resume result and authenticated identity must not be null");
        }
        this.response = response;
        this.authenticatedIdentity = authenticatedIdentity;
        if (rememberMeLifetime != null && (rememberMeLifetime.isNegative() || rememberMeLifetime.isZero())) {
            throw new IllegalArgumentException("remember-me lifetime must be positive");
        }
        this.rememberMeLifetime = rememberMeLifetime;
        this.authenticationChallenge = authenticationChallenge;
        this.protocolRefusal = protocolRefusal;
        this.factorEvidence = factorEvidence == null
                ? Collections.<FactorEvidence>emptyList()
                : Collections.unmodifiableList(new ArrayList<FactorEvidence>(factorEvidence));
    }

    /**
     * 创建主体认证挑战响应。
     *
     * @param response 挑战协议响应
     * @return 授权交互恢复结果
     */
    public static AuthorizationInteractionResumeResult forAuthenticationChallenge(IamResponse response) {
        return new AuthorizationInteractionResumeResult(response, null, null, true, false, null);
    }

    /**
     * 创建附加验证挑战响应；执行链允许已认证身份随挑战继续保存在服务端。
     *
     * <p>这是 {@code IamResponseOutcome.INTERACTION_REQUIRED} 移除后的宿主侧显式状态：
     * 有身份不代表授权交互结束，控制器仍不得据此创建 SSO 会话。</p>
     *
     * @param response              挑战协议响应
     * @param authenticatedIdentity 服务端保存的已认证身份
     * @return 授权交互恢复结果
     */
    public static AuthorizationInteractionResumeResult forVerificationChallenge(
            IamResponse response, AuthenticatedIdentity authenticatedIdentity) {
        return new AuthorizationInteractionResumeResult(response, authenticatedIdentity, null, true, false, null);
    }

    /**
     * 创建协议拒绝结果：交互已完成（如附加验证），但授权端点的后置保障判定仍不满足要求
     * （例如请求了未登记 ACR，或已达到等级仍低于客户端下限）。
     *
     * <p>这不是服务端故障，而是一个协议结果（{@code login_required} /
     * {@code interaction_required}）：调用方只渲染该响应，不建立 SSO 会话、不当作授权成功。
     * 缺少身份是预期状态，不再抛异常导致 500。</p>
     *
     * @param response 协议渲染结果
     * @return 协议拒绝结果
     */
    public static AuthorizationInteractionResumeResult refused(IamResponse response) {
        return new AuthorizationInteractionResumeResult(response, null, null, false, true, null);
    }

    /**
     * 响应。
     *
     * @return 处理结果
     */
    public IamResponse response() {
        return response;
    }

    /**
     * 认证d身份。
     *
     * @return 处理结果
     */
    public AuthenticatedIdentity authenticatedIdentity() {
        return authenticatedIdentity;
    }

    /**
     * 记住我有效期。
     *
     * @return 处理结果
     */
    public Duration rememberMeLifetime() {
        return rememberMeLifetime;
    }

    /**
     * 执行链累积的可信因子证据。
     *
     * @return 不可变证据列表；无证据时为空列表
     */
    public List<FactorEvidence> factorEvidence() {
        return factorEvidence;
    }

    /**
     * 认证挑战。
     *
     * @return 是否成功
     */
    public boolean authenticationChallenge() {
        return authenticationChallenge;
    }

    /**
     * 是否为协议拒绝（无已验证身份，只渲染协议结果）。
     *
     * @return 协议拒绝时返回 true
     */
    public boolean protocolRefusal() {
        return protocolRefusal;
    }

    /**
     * 本次恢复是否仍需用户继续交互（认证挑战 / 附加验证 / 同意）。
     *
     * <p>附加验证尚未完成时执行链会把已认证身份随暂停结果返回，但授权交互并没有结束：
     * 调用方只能渲染挑战，不得据此建立 SSO 会话，否则验证失败或用户放弃会留下已认证会话。
     * 判定以服务端渲染结果为准，而不是信任请求侧声明的步骤。</p>
     *
     * @return 仍需用户继续交互时返回 true
     */
    public boolean requiresUserInteraction() {
        return authenticationChallenge || protocolRefusal;
    }
}
