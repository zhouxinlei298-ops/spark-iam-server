package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import lombok.Value;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssErrorCodeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadCleanupStatusEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadModeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadSessionStatusEnum;

/**
 * 上传会话语句契约值；XML不得通过OGNL自行解析枚举。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Value
public class OssUploadStatementState {

    /**
     * 已完成状态。
     */
    String uploadStatusCompleted;

    /**
     * 初始化中状态。
     */
    String uploadStatusInitiating;

    /**
     * 上传中状态。
     */
    String uploadStatusUploading;

    /**
     * 验证中状态。
     */
    String uploadStatusVerifying;

    /**
     * 已取消状态。
     */
    String uploadStatusAborted;

    /**
     * 失败状态。
     */
    String uploadStatusFailed;

    /**
     * 已过期状态。
     */
    String uploadStatusExpired;

    /**
     * 无需清理状态。
     */
    String cleanupStatusNone;

    /**
     * 待清理状态。
     */
    String cleanupStatusPending;

    /**
     * 清理中状态。
     */
    String cleanupStatusRunning;

    /**
     * 清理完成状态。
     */
    String cleanupStatusDone;

    /**
     * 清理失败状态。
     */
    String cleanupStatusFailed;

    /**
     * 服务端上传模式。
     */
    String uploadModeServer;

    /**
     * 服务端上传失败错误码。
     */
    String errorCodeServerUploadFailed;

    /**
     * 验证重试错误码。
     */
    String errorCodeVerifyRetry;

    /**
     * 清理重试错误码。
     */
    String errorCodeCleanupRetry;

    /**
     * 初始化失败错误码。
     */
    String errorCodeInitializationFailed;

    /**
     * 构建受控契约值。
     *
     * @return 默认契约值
     */
    public static OssUploadStatementState defaults() {
        return new OssUploadStatementState(
                OssUploadSessionStatusEnum.COMPLETED.getCode(),
                OssUploadSessionStatusEnum.INITIATING.getCode(),
                OssUploadSessionStatusEnum.UPLOADING.getCode(),
                OssUploadSessionStatusEnum.VERIFYING.getCode(),
                OssUploadSessionStatusEnum.ABORTED.getCode(),
                OssUploadSessionStatusEnum.FAILED.getCode(),
                OssUploadSessionStatusEnum.EXPIRED.getCode(),
                OssUploadCleanupStatusEnum.NONE.getCode(),
                OssUploadCleanupStatusEnum.PENDING.getCode(),
                OssUploadCleanupStatusEnum.RUNNING.getCode(),
                OssUploadCleanupStatusEnum.DONE.getCode(),
                OssUploadCleanupStatusEnum.FAILED.getCode(),
                OssUploadModeEnum.SERVER.getCode(),
                OssErrorCodeEnum.SERVER_UPLOAD_FAILED.getCode(),
                OssErrorCodeEnum.VERIFY_RETRY.getCode(),
                OssErrorCodeEnum.CLEANUP_RETRY.getCode(),
                OssErrorCodeEnum.INITIALIZATION_FAILED.getCode());
    }
}
