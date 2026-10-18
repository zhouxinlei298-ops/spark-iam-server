package org.apollo.integration.admin.api.shared.error;

/**
 * Server异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class ServerException extends AdministrationServerException {

    private static final long serialVersionUID = 1L;

    /**
     * ServerException构造器。
     *
     * @param message 消息参数
     */
    public ServerException(String message) {
        super(AdministrationErrorCode.SERVER_ERROR, message);
    }

    /**
     * ServerException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public ServerException(String message, Throwable cause) {
        super(AdministrationErrorCode.SERVER_ERROR, message, cause);
    }
}
