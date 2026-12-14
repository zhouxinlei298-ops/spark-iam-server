package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer;

import com.github.sparkzxl.oss.operation.OssOperationContextScope;
import lombok.Getter;

/**
 * 一次上传初始化/续传的输入上下文（不含任何短期地址，地址由策略签发）。
 *
 * <p>字段全部来自已校验的上传会话冻结声明；{@code providerUploadId} 在初始化时为空、
 * 续传时为既有供应商标识。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-13
 */
@Getter
public final class OssTransferContext {

    /**
     * 已打开的写访问操作域。
     */
    private final OssOperationContextScope scope;

    /**
     * 服务端上传会话标识（32 位十六进制）。
     */
    private final String sessionId;

    /**
     * 对象所在桶。
     */
    private final String bucketName;

    /**
     * 对象键。
     */
    private final String objectName;

    /**
     * 原始文件名。
     */
    private final String originalFileName;

    /**
     * 对象媒体类型。
     */
    private final String mediaType;

    /**
     * 声明的完整文件字节数。
     */
    private final long expectedSizeBytes;

    /**
     * 声明的单个分片字节数。
     */
    private final long partSizeBytes;

    /**
     * 声明的分片总数。
     */
    private final int partCount;

    /**
     * 既有供应商分片上传标识；初始化时为空，续传时为已持久化值。
     */
    private final String providerUploadId;

    /**
     * 创建上传上下文。
     *
     * @param scope             已打开的写访问操作域
     * @param sessionId         服务端上传会话标识
     * @param bucketName        对象所在桶
     * @param objectName        对象键
     * @param originalFileName  原始文件名
     * @param mediaType         对象媒体类型
     * @param expectedSizeBytes 声明的完整文件字节数
     * @param partSizeBytes     声明的单个分片字节数
     * @param partCount         声明的分片总数
     * @param providerUploadId  既有供应商分片上传标识（初始化时为空）
     */
    public OssTransferContext(
            OssOperationContextScope scope,
            String sessionId,
            String bucketName,
            String objectName,
            String originalFileName,
            String mediaType,
            long expectedSizeBytes,
            long partSizeBytes,
            int partCount,
            String providerUploadId) {
        this.scope = scope;
        this.sessionId = sessionId;
        this.bucketName = bucketName;
        this.objectName = objectName;
        this.originalFileName = originalFileName;
        this.mediaType = mediaType;
        this.expectedSizeBytes = expectedSizeBytes;
        this.partSizeBytes = partSizeBytes;
        this.partCount = partCount;
        this.providerUploadId = providerUploadId;
    }
}
