package com.github.sparkzxl.oauth.bootstrap.support.advice;

import com.github.sparkzxl.core.base.result.R;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPartRelayRejectException;
import com.github.sparkzxl.oauth.administration.platform.interfaces.FileChunkController;
import com.github.sparkzxl.oauth.administration.platform.interfaces.FileOperateController;
import com.github.sparkzxl.oauth.administration.platform.interfaces.OssAttachmentAccessController;
import com.github.sparkzxl.oauth.administration.platform.interfaces.SelfAvatarController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

/**
 * 附件上传与访问接口的路由专属错误契约。
 *
 * <p>仅保留附件入口特有的 multipart 与访问权限映射；OSS 内容校验、登录过期和通用参数异常
 * 分别由 {@code GlobalExceptionHandler} 与框架 {@code DefaultExceptionHandler} 统一处理。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@RestControllerAdvice(
        assignableTypes = {
                FileOperateController.class,
                FileChunkController.class,
                SelfAvatarController.class,
                OssAttachmentAccessController.class
        })
@Slf4j
public class OssUploadExceptionAdvice {

    /**
     * 附件归属、租户或主体校验失败。
     *
     * @param error 错误参数
     * @return 处理结果
     */
    @ExceptionHandler(SecurityException.class)
    public R<?> forbidden(SecurityException error) {
        log.warn("Attachment access denied: {}", error.getMessage());
        return R.failDetail("ATTACHMENT_FORBIDDEN", "无权访问该附件或上传会话");
    }

    /**
     * 接片拒绝按固定 HTTP 语义映射（400/403/404/409）。
     *
     * <p>浏览器 PUT 分片 URL 只依据状态码重试，不解析响应体契约。</p>
     *
     * @param error 拒绝异常
     * @return 固定状态码响应
     */
    @ExceptionHandler(OssPartRelayRejectException.class)
    public ResponseEntity<R<?>> partRelayRejected(OssPartRelayRejectException error) {
        log.warn("Part relay rejected: {} | {}", error.reason().code(), error.getMessage());
        return ResponseEntity.status(error.reason().status())
                .body(R.failDetail(error.reason().code(), error.getMessage()));
    }

    /**
     * Spring multipart 边界错误，不透出容器异常细节。
     *
     * @param error 错误参数
     * @return 处理结果
     */
    @ExceptionHandler({MaxUploadSizeExceededException.class, MultipartException.class})
    public R<?> invalidMultipart(Exception error) {
        log.warn("Invalid attachment multipart request: {}", error.getClass().getSimpleName());
        return R.failDetail("INVALID_UPLOAD_REQUEST", "上传请求无效或文件过大");
    }

}
