package org.apollo.integration.admin.api.shared.error;

/**
 * Unauthenticated异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class UnauthenticatedException extends AdministrationClientException {

    private static final long serialVersionUID = 1L;

    /**
     * UnauthenticatedException构造器。
     *
     * @param message 消息参数
     */
    public UnauthenticatedException(String message) {
        super(AdministrationErrorCode.UNAUTHENTICATED, message);
    }

    /**
     * UnauthenticatedException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public UnauthenticatedException(String message, Throwable cause) {
        super(AdministrationErrorCode.UNAUTHENTICATED, message, cause);
    }
}
