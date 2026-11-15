package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.Optional;

/**
 * <p>
 * 租户注册模式稳定契约
 * </p>
 * <p>
 * 收敛租户登录策略中的注册模式值，避免接口层、应用层和授权运行时重复解释字符串。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
public enum TenantRegistrationMode {

    /**
     * 独立注册关闭。
     */
    DISABLED("DISABLED", "关闭注册"),
    /**
     * 用户完成验证后直接创建启用账号。
     */
    SELF_SERVICE("SELF_SERVICE", "开放注册"),
    /**
     * 仅允许邀请创建账号。
     */
    INVITE_ONLY("INVITE_ONLY", "仅限邀请"),
    /**
     * 用户完成验证后创建待审批账号。
     */
    APPROVAL_REQUIRED("APPROVAL_REQUIRED", "注册后审核");

    private final String code;
    private final String displayName;

    /**
     * 创建租户注册模式
     *
     * @param code        持久化编码
     * @param displayName 管理端展示名
     */
    TenantRegistrationMode(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    /**
     * 获取持久化编码
     *
     * @return 注册模式编码
     */
    public String code() {
        return code;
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
     * 判断模式是否为本期已接入的运行时能力
     *
     * <p>保存校验与可选项目录共用该判断：邀请码注册本期未启用，因此既不可保存，
     * 也不出现在管理端可选项里。</p>
     *
     * @return 本期已接入时返回 {@code true}
     */
    public boolean isRuntimeEnabled() {
        return this != INVITE_ONLY;
    }

    /**
     * 判断是否允许用户独立发起注册
     *
     * @return 自服务或审批制时返回 {@code true}
     */
    public boolean allowsIndependentRegistration() {
        return this == SELF_SERVICE || this == APPROVAL_REQUIRED;
    }

    /**
     * 解析注册模式编码
     *
     * @param code 输入编码
     * @return 匹配的注册模式
     */
    public static Optional<TenantRegistrationMode> fromCode(String code) {
        String normalized = code == null ? "" : code.trim();
        for (TenantRegistrationMode mode : values()) {
            if (mode.code.equalsIgnoreCase(normalized)) {
                return Optional.of(mode);
            }
        }
        return Optional.empty();
    }
}
