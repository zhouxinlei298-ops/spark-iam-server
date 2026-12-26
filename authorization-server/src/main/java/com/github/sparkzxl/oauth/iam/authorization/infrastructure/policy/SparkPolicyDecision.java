package com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy;

import com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision;

/**
 * <p>
 * Apollo 协议策略执行结果。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
public final class SparkPolicyDecision {

    private final boolean denied;
    private final boolean shadowDifference;
    private final String policyId;
    private final String errorCode;
    private final String reason;

    private SparkPolicyDecision(boolean denied, boolean shadowDifference,
                                 String policyId, String errorCode, String reason) {
        this.denied = denied;
        this.shadowDifference = shadowDifference;
        this.policyId = policyId;
        this.errorCode = errorCode;
        this.reason = reason;
    }

    /**
     * 允许。
     *
     * @return 处理结果
     */
    public static SparkPolicyDecision allow() {
        return new SparkPolicyDecision(false, false, null, null, null);
    }

    /**
     * 强制执行。
     *
     * @param decision decision参数
     * @return 处理结果
     */
    public static SparkPolicyDecision enforce(ProtocolPolicyDecision decision) {
        return new SparkPolicyDecision(!decision.isAllowed(), false, decision.policyId(),
                decision.errorCode(), decision.reason());
    }

    /**
     * 影子差异。
     *
     * @param decision decision参数
     * @return 处理结果
     */
    public static SparkPolicyDecision shadowDifference(ProtocolPolicyDecision decision) {
        return new SparkPolicyDecision(false, true, decision.policyId(),
                decision.errorCode(), decision.reason());
    }

    /**
     * 判断Denied。
     *
     * @return 是否成功
     */
    public boolean isDenied() {
        return denied;
    }

    /**
     * 判断ShadowDifference。
     *
     * @return 是否成功
     */
    public boolean isShadowDifference() {
        return shadowDifference;
    }

    /**
     * 策略ID。
     *
     * @return 字符串结果
     */
    public String policyId() {
        return policyId;
    }

    /**
     * 错误编码。
     *
     * @return 字符串结果
     */
    public String errorCode() {
        return errorCode;
    }

    /**
     * 原因。
     *
     * @return 字符串结果
     */
    public String reason() {
        return reason;
    }
}
