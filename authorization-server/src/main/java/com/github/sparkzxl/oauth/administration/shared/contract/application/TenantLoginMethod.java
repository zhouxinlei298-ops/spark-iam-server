package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * <p>
 * 租户登录方式稳定契约
 * </p>
 * <p>
 * 统一登录、注册验证和密码重置方式的持久化值；授权运行时通过该契约消费策略，不散落字符串字面量。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
public enum TenantLoginMethod {

    /**
     * 用户名密码登录。
     */
    PASSWORD("password", "密码"),
    /**
     * 邮箱验证。
     */
    EMAIL("email", "邮箱验证码"),
    /**
     * 手机号验证。
     */
    PHONE("phone", "手机号验证码"),
    /**
     * 社交身份登录。
     */
    SOCIAL("social", "社交账号"),
    /**
     * Passkey 登录。
     */
    PASSKEY("passkey", "Passkey");

    private final String wireValue;
    private final String displayName;

    /**
     * 创建租户登录方式
     *
     * @param wireValue   对外与持久化值
     * @param displayName 管理端展示名
     */
    TenantLoginMethod(String wireValue, String displayName) {
        this.wireValue = wireValue;
        this.displayName = displayName;
    }

    /**
     * 获取对外与持久化值
     *
     * @return 登录方式值
     */
    public String wireValue() {
        return wireValue;
    }

    /**
     * 获取管理端展示名
     *
     * @return 展示名
     */
    public String displayName() {
        return displayName;
    }

    /**
     * 获取默认登录方式
     *
     * <p>新建租户的初始化值与存量库缺失策略行时的兜底值共用同一来源，避免两处默认值漂移。
     * 两者都必须满足 {@link #isLoginRuntimeEnabled()}，否则管理端保存校验会拒绝。</p>
     *
     * @return 逗号分隔的默认登录方式
     */
    public static String defaultLoginMethodsCsv() {
        return PASSWORD.wireValue() + "," + PASSKEY.wireValue();
    }

    /**
     * 判断方式是否可作为独立注册方式
     *
     * <p>注册方式包含“账号密码直接注册”和“邮箱验证码注册”两类语义；
     * 前者不是验证码方式，不能复用于密码重置。</p>
     *
     * @return 密码或邮箱验证时返回 {@code true}
     */
    public boolean isRegistrationMethod() {
        return this == PASSWORD || this == EMAIL;
    }

    /**
     * 判断方式是否为本期独立注册运行时已接入
     *
     * @return 账号密码或邮箱验证时返回 {@code true}
     */
    public boolean isRegistrationRuntimeEnabled() {
        return this == PASSWORD || this == EMAIL;
    }

    /**
     * 判断方式是否可作为密码重置验证方式
     *
     * @return 邮箱或手机号验证时返回 {@code true}
     */
    public boolean isPasswordResetMethod() {
        return this == EMAIL || this == PHONE;
    }

    /**
     * 判断方式是否为本期密码重置运行时已接入
     *
     * @return 邮箱验证时返回 {@code true}
     */
    public boolean isPasswordResetRuntimeEnabled() {
        return this == EMAIL;
    }

    /**
     * 判断方式是否为本期登录运行时已接入
     *
     * @return 密码或社交登录时返回 {@code true}
     */
    public boolean isLoginRuntimeEnabled() {
        return this == PASSWORD || this == SOCIAL || this == PASSKEY;
    }

    /**
     * 解析登录方式值
     *
     * @param value 输入值
     * @return 匹配的登录方式
     */
    public static Optional<TenantLoginMethod> fromWireValue(String value) {
        String normalized = value == null ? "" : value.trim();
        for (TenantLoginMethod method : values()) {
            if (method.wireValue.equalsIgnoreCase(normalized)) {
                return Optional.of(method);
            }
        }
        return Optional.empty();
    }

    /**
     * 解析逗号分隔的方式集合
     *
     * @param values 逗号分隔值
     * @return 按输入顺序去重后的方式集合
     */
    public static Set<TenantLoginMethod> parseCsv(String values) {
        return parseCsv(values, false);
    }

    /**
     * 严格解析逗号分隔的方式集合
     *
     * @param values        逗号分隔值
     * @param failOnUnknown 存在未知或空项时是否视为非法
     * @return 方式集合
     * @throws IllegalArgumentException 严格模式下存在未知或空项时抛出
     */
    public static Set<TenantLoginMethod> parseCsv(String values, boolean failOnUnknown) {
        Set<TenantLoginMethod> result = new LinkedHashSet<>();
        if (values == null) {
            return result;
        }
        for (String value : values.split(",")) {
            if (failOnUnknown && value.trim().isEmpty()) {
                throw new IllegalArgumentException("登录策略方式无效");
            }
            Optional<TenantLoginMethod> method = fromWireValue(value);
            if (!method.isPresent()) {
                if (failOnUnknown) {
                    throw new IllegalArgumentException("登录策略方式无效");
                }
                continue;
            }
            result.add(method.get());
        }
        return result;
    }

    /**
     * 获取逗号分隔值中的对外方式值
     *
     * @param values 逗号分隔配置
     * @return 对外方式值列表
     */
    public static List<String> wireValues(String values) {
        List<String> result = new ArrayList<>();
        for (TenantLoginMethod method : parseCsv(values)) {
            result.add(method.wireValue());
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * 判断配置中是否包含指定方式
     *
     * @param values   逗号分隔配置
     * @param expected 期望方式
     * @return 包含时返回 {@code true}
     */
    public static boolean contains(String values, TenantLoginMethod expected) {
        return expected != null && parseCsv(values).contains(expected);
    }
}
