package com.github.sparkzxl.oauth.bootstrap.support.advice;

import com.github.sparkzxl.core.base.result.R;
import com.github.sparkzxl.iam.webauthn.WebAuthnErrorCodes;
import com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssErrorCodeEnum;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.exception.FlowGraphContractUpgradeRequiredException;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.exception.OssConcurrentModificationException;
import com.github.sparkzxl.oauth.administration.shared.domain.exception.CreationRequestConflictException;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file.OssUploadContentVerifier;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssCredentialException;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyConfigurationException;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.SensitiveOperationException;
import com.github.sparkzxl.oauth.administration.platform.application.exception.SmsCodeException;
import com.github.sparkzxl.protection.sdk.exception.DataProtectionClientException;
import com.github.sparkzxl.protection.sdk.exception.ProtectedWriteException;
import com.github.sparkzxl.protection.sdk.exception.ProtectionPreparationException;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 管理面全局异常处理器，把可识别业务异常转换为稳定错误码与安全提示。
 *
 * <p>职责边界：仅处理管理面业务异常（如 SmsCodeException），不得接管
 * {@code /oauth/**} 协议端点或 {@code /oauth/interactions/**} 交互端点的错误。
 * {@code AuthorizationInteractionExceptionAdvice} 以 {@code @Order(HIGHEST_PRECEDENCE)}
 * + {@code assignableTypes} 精确限定交互 Controller，确保本处理器不会以 Apollo {@code R}
 * 包装交互错误；协议端点的异常由 {@code IamMvcFailureAdvice} / Filter 边界按 RFC 契约处理。</p>
 *
 * @author zhouxinlei
 * @since 2022-03-01 15:02:30
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler implements Ordered {


    /**
     * 处理短信编码异常。
     *
     * @param e 短信编码异常
     * @return 携带原始错误码和安全提示的统一失败响应
     */
    @ExceptionHandler(SmsCodeException.class)
    public R<?> handleSmsCodeException(SmsCodeException e) {
        log.error("短信验证码异常:", e);
        return R.failDetail(e.getErrorCode(), e.getErrorMsg());
    }

    /**
     * 上传内容、声明或扩展名不满足冻结策略时，返回稳定错误码，不透出文件内容。
     *
     * @param e OSS 上传内容校验拒绝异常
     * @return 携带校验错误码和安全说明的统一失败响应
     */
    @ExceptionHandler(OssUploadContentVerifier.RejectedException.class)
    public R<?> handleOssUploadRejected(OssUploadContentVerifier.RejectedException e) {
        log.warn("OSS upload rejected: {}", e.getCode());
        return R.failDetail(e.getCode(), describeOssError(e.getCode()));
    }

    /**
     * 已验证对象写入 OSS 失败属于服务端故障；保留重试语义但不暴露供应商异常细节。
     *
     * @param e OSS 对象晋级失败异常
     * @return 服务端上传失败错误码对应的统一失败响应
     */
    @ExceptionHandler(OssUploadContentVerifier.PromotionFailedException.class)
    public R<?> handleOssPromotionFailed(OssUploadContentVerifier.PromotionFailedException e) {
        log.error("Verified OSS object promotion failed", e);
        return R.failDetail(
                OssErrorCodeEnum.SERVER_UPLOAD_FAILED.getCode(),
                OssErrorCodeEnum.SERVER_UPLOAD_FAILED.getDescription());
    }

    /**
     * 已验证对象写入 OSS 失败属于服务端故障；保留重试语义但不暴露供应商异常细节。
     *
     * @param e OSS 凭证异常
     * @return OSS 稳定错误码对应的统一失败响应
     */
    @ExceptionHandler(OssCredentialException.class)
    public R<?> handleOssCredentialException(OssCredentialException e) {
        log.error("handle OssCredentialException", e);
        OssErrorCodeEnum ossErrorCodeEnum = e.getErrorCode();
        return R.failDetail(ossErrorCodeEnum.getCode(), ossErrorCodeEnum.getDescription());
    }

    private String describeOssError(String code) {
        for (OssErrorCodeEnum value : OssErrorCodeEnum.values()) {
            if (value.getCode().equals(code)) {
                return value.getDescription();
            }
        }
        return OssErrorCodeEnum.CONTENT_VERIFICATION_FAILED.getDescription();
    }

    /**
     * 处理数据保护客户端异常。
     *
     * @param e 数据保护客户端异常
     * @return 数据保护服务不可用的统一失败响应
     */
    @ExceptionHandler(DataProtectionClientException.class)
    public R<?> handleDataProtectionClientException(DataProtectionClientException e) {
        log.error("数据保护 SDK 调用失败，transport={}, operation={}, errorCode={}",
                e.getTransport(), e.getOperation(), e.getErrorCode(), e);
        return R.failDetail("DATA_PROTECTION_UNAVAILABLE", "数据保护服务暂不可用，请稍后重试");
    }

    /**
     * 处理数据保护 SDK 的 fail-closed 异常。
     *
     * <p>远程调用异常可能被写入或预处理异常包装；此时仍按服务不可用处理。
     * 其他本地保护失败不能放行明文写入，统一向调用方返回安全的拒绝结果。</p>
     *
     * @param e 写入或预处理阶段抛出的保护异常
     * @return 按失败来源区分错误码的数据保护统一失败响应
     */
    @ExceptionHandler({ProtectedWriteException.class, ProtectionPreparationException.class})
    public R<?> handleDataProtectionException(RuntimeException e) {
        DataProtectionClientException clientException = findDataProtectionClientException(e);
        if (clientException != null) {
            log.error("数据保护 SDK 调用失败，transport={}, operation={}, errorCode={}",
                    clientException.getTransport(), clientException.getOperation(), clientException.getErrorCode(), e);
            return R.failDetail("DATA_PROTECTION_UNAVAILABLE", "数据保护服务暂不可用，请稍后重试");
        }
        log.error("数据保护 SDK fail-closed，exceptionType={}", e.getClass().getSimpleName(), e);
        return R.failDetail("DATA_PROTECTION_REJECTED", "数据保护请求被拒绝，请稍后重试");
    }

    private DataProtectionClientException findDataProtectionClientException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof DataProtectionClientException) {
                return (DataProtectionClientException) current;
            }
            current = current.getCause();
        }
        return null;
    }

    /**
     * 将流程图契约升级错误映射为稳定的 409 响应。
     *
     * @param exception 流程图契约升级异常
     * @return 409 响应与稳定错误码
     */
    @ExceptionHandler(FlowGraphContractUpgradeRequiredException.class)
    public ResponseEntity<R<?>> handleFlowGraphContractUpgradeRequiredException(
            FlowGraphContractUpgradeRequiredException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(R.fail(HttpStatus.CONFLICT.value(), exception.getMessage())
                        .setErrorCode(FlowGraphContractUpgradeRequiredException.CODE));
    }

    /**
     * 将 OSS 配置乐观锁抢占冲突映射为稳定的 409 响应。
     *
     * @param exception 配置并发变更异常
     * @return 409 响应、稳定错误码与刷新提示
     */
    @ExceptionHandler(OssConcurrentModificationException.class)
    public ResponseEntity<R<?>> handleOssConcurrentModificationException(
            OssConcurrentModificationException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(R.fail(HttpStatus.CONFLICT.value(), exception.getMessage())
                        .setErrorCode(OssConcurrentModificationException.CODE));
    }

    /**
     * 将同一创建请求派生标识冲突映射为稳定 409 契约。
     *
     * @param exception 创建请求冲突异常
     * @return 409 响应、稳定错误码与已存在资源标识
     */
    @ExceptionHandler(CreationRequestConflictException.class)
    public ResponseEntity<R<Object>> handleCreationRequestConflictException(
            CreationRequestConflictException exception) {
        java.util.LinkedHashMap<String, Object> details = new java.util.LinkedHashMap<>();
        details.put("resourceType", exception.resourceType());
        details.put("resourceId", exception.resourceId());
        String resourceIdHeader = "application".equals(exception.resourceType())
                ? "X-Created-App-Id" : "X-Created-Tenant-Id";
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .header(resourceIdHeader, exception.resourceId())
                .body(R.fail(HttpStatus.CONFLICT.value(), exception.getMessage(), details)
                        .setErrorCode(CreationRequestConflictException.ERROR_CODE));
    }

    /**
     * 将 Passkey 配置错误映射为可修复的客户端错误。
     *
     * @param exception 配置异常
     * @return 400 响应与安全的用户提示
     */
    @ExceptionHandler(PasskeyConfigurationException.class)
    public ResponseEntity<R<Void>> handlePasskeyConfigurationException(
            PasskeyConfigurationException exception) {
        return ResponseEntity.badRequest()
                .body(R.fail(HttpStatus.BAD_REQUEST.value(), exception.getUserMessage()));
    }

    /**
     * 将 Passkey 框架协议错误映射为安全的客户端或服务端响应。
     *
     * @param exception 框架协议异常
     * @return 400/503 响应与安全的用户提示
     */
    @ExceptionHandler(WebAuthnProtocolException.class)
    public ResponseEntity<R<Void>> handleWebAuthnProtocolException(
            WebAuthnProtocolException exception) {
        String message =
                WebAuthnErrorCodes.CREDENTIAL_LIMIT_REACHED.equals(exception.getErrorCode())
                        ? "Passkey 数量已达上限，请先撤销一条后再添加"
                        : "Passkey 校验未通过，请重新发起请求";
        HttpStatus status =
                WebAuthnErrorCodes.POLICY_UNAVAILABLE.equals(exception.getErrorCode())
                        ? HttpStatus.SERVICE_UNAVAILABLE
                        : HttpStatus.BAD_REQUEST;
        if (status == HttpStatus.SERVICE_UNAVAILABLE) {
            message = "Passkey 服务暂时不可用，请稍后重试";
        }
        return ResponseEntity.status(status).body(R.fail(status.value(), message));
    }

    /**
     * 将敏感操作步进验证异常映射为稳定错误码与对应 HTTP 状态。
     *
     * <p>状态映射由 {@code SensitiveOperationErrorCode} 声明：403（缺证据/无因子/ACR 不可达/
     * 总开关关闭）、400（码错/请求非法）、410（挑战失效）、429（限流）、503（短信通道不可用）。
     * 附加数据（如剩余尝试次数）进入信封 result 供前端分支。</p>
     *
     * @param exception 敏感操作异常
     * @return 对应状态码与稳定错误码的统一失败响应
     */
    @ExceptionHandler(SensitiveOperationException.class)
    public ResponseEntity<R<Object>> handleSensitiveOperationException(
            SensitiveOperationException exception) {
        log.warn("Sensitive operation rejected: code={}, message={}",
                exception.getErrorCode(), exception.getMessage());
        R<Object> body = exception.getDetails().isEmpty()
                ? R.fail(exception.getErrorCode().httpStatus(), exception.getMessage())
                : R.fail(exception.getErrorCode().httpStatus(), exception.getMessage(),
                        new java.util.LinkedHashMap<>(exception.getDetails()));
        return ResponseEntity.status(exception.getErrorCode().httpStatus())
                .body(body.setErrorCode(exception.getErrorCode().name()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getOrder() {
        return Integer.MIN_VALUE + 10;
    }
}
