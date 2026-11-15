package com.github.sparkzxl.oauth.administration.principal.domain.model;

/**
 * <p>
 * 公共账号流程用途
 * </p>
 * <p>
 * 收敛独立注册与密码重置状态存储中的用途值，避免应用服务重复比较字符串。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
public enum PublicAccountProcessPurpose {

    /**
     * 独立注册流程。
     */
    REGISTRATION("registration"),
    /**
     * 密码重置流程。
     */
    PASSWORD_RESET("password-reset");

    private final String code;

    /**
     * 创建公共账号流程用途
     *
     * @param code 状态存储编码
     */
    PublicAccountProcessPurpose(String code) {
        this.code = code;
    }

    /**
     * 获取状态存储编码
     *
     * @return 流程用途编码
     */
    public String code() {
        return code;
    }
}
