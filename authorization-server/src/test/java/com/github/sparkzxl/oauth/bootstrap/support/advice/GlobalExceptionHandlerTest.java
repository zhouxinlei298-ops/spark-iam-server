package com.github.sparkzxl.oauth.bootstrap.support.advice;

import com.github.sparkzxl.core.base.result.R;
import com.github.sparkzxl.oauth.administration.shared.domain.exception.CreationRequestConflictException;
import com.github.sparkzxl.protection.sdk.exception.DataProtectionClientException;
import com.github.sparkzxl.protection.sdk.exception.ProtectionPreparationException;
import com.github.sparkzxl.protection.sdk.exception.ProtectedWriteException;
import com.github.sparkzxl.protection.sdk.exception.ProtectionPreparationException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * {@link GlobalExceptionHandler} 稳定错误契约测试。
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

    @Test
    void creationConflictReturnsStableErrorCodeAndResourceId() {
        CreationRequestConflictException exception = new CreationRequestConflictException(
                "application", "AP123", "该创建请求可能已提交，请勿重复创建");

        ResponseEntity<R<Object>> response = handler.handleCreationRequestConflictException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getHeaders().getFirst("X-Created-App-Id")).isEqualTo("AP123");
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("CREATION_REQUEST_ALREADY_SUBMITTED");
        assertThat(response.getBody().getResult()).isInstanceOf(Map.class);
        assertThat((Map<String, Object>) response.getBody().getResult())
                .containsEntry("resourceType", "application")
                .containsEntry("resourceId", "AP123");
    }
}
