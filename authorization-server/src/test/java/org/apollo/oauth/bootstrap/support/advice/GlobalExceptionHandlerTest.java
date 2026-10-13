package org.apollo.oauth.bootstrap.support.advice;

import com.github.sparkzxl.core.base.result.R;
import org.apollo.protection.sdk.exception.DataProtectionClientException;
import org.apollo.protection.sdk.exception.ProtectedWriteException;
import org.apollo.protection.sdk.exception.ProtectionPreparationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * {@link GlobalExceptionHandler} 数据保护异常映射测试。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void protectedWriteWithRemoteCauseMapsToUnavailable() {
        DataProtectionClientException cause = new DataProtectionClientException(
                "HTTP", "protect", "protection_503", "remote call failed", new IllegalStateException("down"));

        R<?> result = handler.handleDataProtectionException(
                new ProtectedWriteException("data protection rejected the write", cause));

        assertFalse(result.isSuccess());
        assertEquals("DATA_PROTECTION_UNAVAILABLE", result.getErrorCode());
        assertEquals("数据保护服务暂不可用，请稍后重试", result.getErrorMessage());
    }

    @Test
    void localPreparationFailureMapsToRejectedWithoutLeakingCause() {
        R<?> result = handler.handleDataProtectionException(
                new ProtectionPreparationException("protected field projection is missing"));

        assertFalse(result.isSuccess());
        assertEquals("DATA_PROTECTION_REJECTED", result.getErrorCode());
        assertEquals("数据保护请求被拒绝，请稍后重试", result.getErrorMessage());
    }
}
