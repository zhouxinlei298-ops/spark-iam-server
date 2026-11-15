package com.github.sparkzxl.integration.admin.dubbo;

import com.github.sparkzxl.core.support.BaseException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationErrorCode;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.ForbiddenException;
import com.github.sparkzxl.integration.admin.api.shared.error.NotFoundException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.UnauthenticatedException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;

/**
 * Dubbo 消费侧失败翻译器：把运行时携带的稳定错误码还原成契约异常族。
 *
 * <p>provider 侧注册 {@code ExceptionCodeResolver} 后，{@code ExceptionEnhancedFilter} 会把
 * {@code ADMN_*} 写进错误码附件；消费侧该附件被还原为带错误码的运行时异常（框架的
 * {@code RpcCaptureException}，实现 {@link BaseException}）。本翻译器按错误码把它还原成语义等价的
 * 契约异常，使 HTTP 线与 Dubbo 线对消费方呈现同一组异常契约——业务代码只写一次重试与冲突处理。</p>
 *
 * <p>非契约错误码（框架自身错误、其他服务的错误码）原样返回，不改变既有失败语义。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
public final class AdministrationFailureTranslator {

    private AdministrationFailureTranslator() {
    }

    /**
     * 按错误码把运行时失败还原为契约异常；无法识别时原样返回。
     *
     * @param failure Dubbo 调用抛出的运行时失败
     * @return 契约异常，或原失败
     */
    public static RuntimeException translate(RuntimeException failure) {
        AdministrationErrorCode errorCode = resolveErrorCode(failure);
        if (errorCode == null) {
            return failure;
        }
        String message = resolveMessage(failure);
        switch (errorCode) {
            case UNAUTHENTICATED:
                return new UnauthenticatedException(message, failure);
            case FORBIDDEN:
                return new ForbiddenException(message, failure);
            case NOT_FOUND:
                return new NotFoundException(message, failure);
            case CONFLICT:
                return new AdministrationException(AdministrationErrorCode.CONFLICT, message, failure);
            case RATE_LIMITED:
                return new AdministrationException(AdministrationErrorCode.RATE_LIMITED, message, failure);
            case TIMEOUT:
                return new AdministrationException(AdministrationErrorCode.TIMEOUT, message, failure);
            case UNAVAILABLE:
                return new AdministrationException(AdministrationErrorCode.UNAVAILABLE, message, failure);
            case PROTOCOL:
                return new AdministrationException(AdministrationErrorCode.PROTOCOL, message, failure);
            case TRANSPORT:
                return new AdministrationException(AdministrationErrorCode.TRANSPORT, message, failure);
            case SERVER_ERROR:
            case CLIENT:
            default:
                return new AdministrationException(AdministrationErrorCode.SERVER_ERROR, message, failure);
        }
    }

    /**
     * 从失败的稳定错误码解析契约错误分类。
     *
     * @param failure 运行时失败
     * @return 契约错误分类；不是契约错误码时返回 {@code null}
     */
    public static AdministrationErrorCode resolveErrorCode(Throwable failure) {
        if (!(failure instanceof BaseException)) {
            return null;
        }
        String errorCode = ((BaseException) failure).getErrorCode();
        if (errorCode == null || errorCode.isEmpty()) {
            return null;
        }
        for (AdministrationErrorCode candidate : AdministrationErrorCode.values()) {
            if (candidate.code().equals(errorCode)) {
                return candidate;
            }
        }
        return null;
    }

    private static String resolveMessage(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.isEmpty() ? "administration call failed" : message;
    }
}
