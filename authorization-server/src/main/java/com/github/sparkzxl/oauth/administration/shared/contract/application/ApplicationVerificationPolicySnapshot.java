package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * <p>
 * 应用附加验证策略快照，不携带原始凭据。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
public final class ApplicationVerificationPolicySnapshot implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String triggerMode;
    private final Set<String> triggerScopes;
    private final Set<String> allowedMethods;
    private final String defaultMethod;
    /**
     * {@code ON_HIGH_ACR} 触发模式的目标等级 URN；为 {@code null} 表示未配置。
     */
    private final String targetAcr;
    /**
     * 是否允许用户在附加验证时选择其它可用方法；{@code false} 表示只能用默认方法。
     */
    private final boolean userChoiceAllowed;
    /**
     * 未绑定附加验证时的引导文案；{@code null} 表示使用前端内置默认文案。
     */
    private final String enrollmentGuidanceMessage;
    /**
     * 未绑定附加验证时的引导跳转目标；{@code null} 表示回退到「安全设置」默认入口。
     */
    private final String enrollmentGuidanceUrl;

    /**
     * 创建策略快照。
     *
     * @param triggerMode    触发模式
     * @param triggerScopes  触发 Scope 集合
     * @param allowedMethods 允许的附加验证方法集合
     * @param defaultMethod  默认附加验证方法
     * @throws IllegalArgumentException 基础字段为空时抛出
     */
    public ApplicationVerificationPolicySnapshot(String triggerMode,
                                                 Set<String> triggerScopes,
                                                 Set<String> allowedMethods,
                                                 String defaultMethod) {
        this(triggerMode, triggerScopes, allowedMethods, defaultMethod, null);
    }

    /**
     * 创建带目标等级的策略快照。
     *
     * @param triggerMode    触发模式
     * @param triggerScopes  触发 Scope 集合
     * @param allowedMethods 允许的附加验证方法集合
     * @param defaultMethod  默认附加验证方法
     * @param targetAcr      目标等级 URN；{@code ON_HIGH_ACR} 时按它做 LoA 比较
     * @throws IllegalArgumentException 基础字段为空时抛出
     */
    public ApplicationVerificationPolicySnapshot(String triggerMode,
                                                 Set<String> triggerScopes,
                                                 Set<String> allowedMethods,
                                                 String defaultMethod,
                                                 String targetAcr) {
        this(triggerMode, triggerScopes, allowedMethods, defaultMethod, targetAcr, true);
    }

    /**
     * 创建带目标等级与用户选择开关的策略快照。
     *
     * @param triggerMode       触发模式
     * @param triggerScopes     触发 Scope 集合
     * @param allowedMethods    允许的附加验证方法集合
     * @param defaultMethod     默认附加验证方法
     * @param targetAcr         目标等级 URN；{@code ON_HIGH_ACR} 时按它做 LoA 比较
     * @param userChoiceAllowed 是否允许用户切换附加验证方法
     * @throws IllegalArgumentException 基础字段为空时抛出
     */
    public ApplicationVerificationPolicySnapshot(String triggerMode,
                                                 Set<String> triggerScopes,
                                                 Set<String> allowedMethods,
                                                 String defaultMethod,
                                                 String targetAcr,
                                                 boolean userChoiceAllowed) {
        this(triggerMode, triggerScopes, allowedMethods, defaultMethod, targetAcr, userChoiceAllowed,
                null, null);
    }

    /**
     * 创建带引导配置的完整策略快照。
     *
     * @param triggerMode               触发模式
     * @param triggerScopes             触发 Scope 集合
     * @param allowedMethods            允许的附加验证方法集合
     * @param defaultMethod             默认附加验证方法
     * @param targetAcr                 目标等级 URN
     * @param userChoiceAllowed         是否允许用户切换附加验证方法
     * @param enrollmentGuidanceMessage 未绑定引导文案；可为 {@code null}
     * @param enrollmentGuidanceUrl     未绑定引导跳转目标；可为 {@code null}
     * @throws IllegalArgumentException 基础字段为空时抛出
     */
    public ApplicationVerificationPolicySnapshot(String triggerMode,
                                                 Set<String> triggerScopes,
                                                 Set<String> allowedMethods,
                                                 String defaultMethod,
                                                 String targetAcr,
                                                 boolean userChoiceAllowed,
                                                 String enrollmentGuidanceMessage,
                                                 String enrollmentGuidanceUrl) {
        this.triggerMode = required(triggerMode, "triggerMode");
        this.triggerScopes = immutable(triggerScopes);
        this.allowedMethods = immutable(allowedMethods);
        this.defaultMethod = required(defaultMethod, "defaultMethod");
        if (!allowedMethods.contains(defaultMethod)) {
            throw new IllegalArgumentException("default method must be allowed");
        }
        this.targetAcr = targetAcr == null || targetAcr.trim().isEmpty() ? null : targetAcr.trim();
        this.userChoiceAllowed = userChoiceAllowed;
        this.enrollmentGuidanceMessage = blankToNull(enrollmentGuidanceMessage);
        this.enrollmentGuidanceUrl = blankToNull(enrollmentGuidanceUrl);
    }

    /**
     * @return 触发模式
     */
    public String triggerMode() {
        return triggerMode;
    }

    /**
     * @return 触发 Scope 集合
     */
    public Set<String> triggerScopes() {
        return triggerScopes;
    }

    /**
     * @return 允许的附加验证方法集合
     */
    public Set<String> allowedMethods() {
        return allowedMethods;
    }

    /**
     * @return 默认附加验证方法
     */
    public String defaultMethod() {
        return defaultMethod;
    }

    /**
     * @return {@code ON_HIGH_ACR} 的目标等级 URN；未配置时为 {@code null}
     */
    public String targetAcr() {
        return targetAcr;
    }

    /**
     * @return 是否允许用户在附加验证时切换方法
     */
    public boolean userChoiceAllowed() {
        return userChoiceAllowed;
    }

    /**
     * @return 未绑定附加验证时的引导文案；未配置时为 {@code null}
     */
    public String enrollmentGuidanceMessage() {
        return enrollmentGuidanceMessage;
    }

    /**
     * @return 未绑定附加验证时的引导跳转目标；未配置时为 {@code null}
     */
    public String enrollmentGuidanceUrl() {
        return enrollmentGuidanceUrl;
    }

    private static String required(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    private static String blankToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static Set<String> immutable(Set<String> values) {
        return values == null ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(values));
    }
}
