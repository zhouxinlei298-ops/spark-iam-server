package org.apollo.integration.admin.api.shared.error;

/**
 * 管理客户端异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public abstract class AdministrationClientException extends AdministrationException {

    private static final long serialVersionUID = 1L;

    protected AdministrationClientException(AdministrationErrorCode code, String message) {
        super(code, message);
    }

    protected AdministrationClientException(AdministrationErrorCode code, String message, Throwable cause) {
        super(code, message, cause);
    }
}
