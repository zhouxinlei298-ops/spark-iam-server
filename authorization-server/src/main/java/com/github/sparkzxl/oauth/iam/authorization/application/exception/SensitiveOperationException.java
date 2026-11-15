package com.github.sparkzxl.oauth.iam.authorization.application.exception;

import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationErrorCode;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 敏感操作步进验证业务异常。
 *
 * <p>由 {@code GlobalExceptionHandler} 统一渲染为稳定错误码信封；消息面向运维日志，
 * 用户文案由前端按 errorCode 呈现。携带的附加数据（如剩余尝试次数）进入信封 result。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public class SensitiveOperationException extends RuntimeException {

    private final SensitiveOperationErrorCode errorCode;
    private final Map<String, Object> details;

    /**
     * 创建敏感操作异常。
     *
     * @param errorCode 稳定错误码
     * @param message   面向日志的描述
     */
    public SensitiveOperationException(SensitiveOperationErrorCode errorCode, String message) {
        this(errorCode, message, null, null);
    }

    /**
     * 创建带原因与附加数据的敏感操作异常。
     *
     * @param errorCode 稳定错误码
     * @param message   面向日志的描述
     * @param cause     根因
     * @param details   附加数据（如 remainingAttempts），可为 null
     */
    public SensitiveOperationException(SensitiveOperationErrorCode errorCode, String message,
                                       Throwable cause, Map<String, Object> details) {
        super(message, cause);
        this.errorCode = errorCode == null
                ? SensitiveOperationErrorCode.SENSITIVE_OPERATION_REQUIRED : errorCode;
        this.details = details == null ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(details));
    }

    /**
     * 读取稳定错误码。
     *
     * @return 错误码
     */
    public SensitiveOperationErrorCode getErrorCode() {
        return errorCode;
    }

    /**
     * 读取附加数据。
     *
     * @return 不可变附加数据
     */
    public Map<String, Object> getDetails() {
        return details;
    }
}
