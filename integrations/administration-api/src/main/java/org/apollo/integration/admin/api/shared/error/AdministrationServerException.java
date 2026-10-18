package org.apollo.integration.admin.api.shared.error;

/**
 * 管理Server异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public abstract class AdministrationServerException extends AdministrationException {

    private static final long serialVersionUID = 1L;

    protected AdministrationServerException(AdministrationErrorCode code, String message) {
        super(code, message);
    }

    protected AdministrationServerException(AdministrationErrorCode code, String message, Throwable cause) {
        super(code, message, cause);
    }
}
