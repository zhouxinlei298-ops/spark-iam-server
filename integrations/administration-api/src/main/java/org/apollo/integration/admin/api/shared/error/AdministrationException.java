package org.apollo.integration.admin.api.shared.error;

import java.io.Serializable;

/**
 * 管理异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public abstract class AdministrationException extends RuntimeException implements Serializable {

    private static final long serialVersionUID = 1L;

    private final AdministrationErrorCode code;
    private final String errorCode;

    protected AdministrationException(AdministrationErrorCode code, String message) {
        super(message);
        this.code = code;
        this.errorCode = code.code();
    }

    protected AdministrationException(AdministrationErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.errorCode = code.code();
    }

    /**
     * 编码。
     *
     * @return 处理结果
     */
    public AdministrationErrorCode code() {
        return code;
    }

    /**
     * 错误编码。
     *
     * @return 字符串结果
     */
    public String errorCode() {
        return errorCode;
    }
}
