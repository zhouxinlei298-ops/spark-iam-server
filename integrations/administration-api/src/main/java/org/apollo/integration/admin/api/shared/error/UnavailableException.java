package org.apollo.integration.admin.api.shared.error;

/**
 * Unavailable异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class UnavailableException extends AdministrationServerException {

    private static final long serialVersionUID = 1L;

    /**
     * UnavailableException构造器。
     *
     * @param message 消息参数
     */
    public UnavailableException(String message) {
        super(AdministrationErrorCode.UNAVAILABLE, message);
    }

    /**
     * UnavailableException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public UnavailableException(String message, Throwable cause) {
        super(AdministrationErrorCode.UNAVAILABLE, message, cause);
    }
}
