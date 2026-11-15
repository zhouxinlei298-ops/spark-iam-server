package com.github.sparkzxl.oauth.administration.shared.domain.exception;

/**
 * 创建请求派生标识已存在时的稳定冲突异常。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-11-07
 */
public final class CreationRequestConflictException extends RuntimeException {

    /** 全局异常处理器使用的稳定错误码。 */
    public static final String ERROR_CODE = "CREATION_REQUEST_ALREADY_SUBMITTED";

    private final String resourceType;
    private final String resourceId;

    /**
     * 构造创建请求冲突。
     *
     * @param resourceType 资源类型，例如 application / tenant
     * @param resourceId   已占用或已派生的资源标识
     * @param message      面向管理端的安全提示
     */
    public CreationRequestConflictException(String resourceType, String resourceId, String message) {
        super(message);
        this.resourceType = resourceType;
        this.resourceId = resourceId;
    }

    /**
     * 构造携带数据库冲突原因的创建请求冲突。
     *
     * @param resourceType 资源类型
     * @param resourceId   资源标识
     * @param message      面向管理端的安全提示
     * @param cause        数据库唯一键冲突
     */
    public CreationRequestConflictException(String resourceType, String resourceId, String message,
                                            Throwable cause) {
        super(message, cause);
        this.resourceType = resourceType;
        this.resourceId = resourceId;
    }

    public String resourceType() {
        return resourceType;
    }

    public String resourceId() {
        return resourceId;
    }
}
