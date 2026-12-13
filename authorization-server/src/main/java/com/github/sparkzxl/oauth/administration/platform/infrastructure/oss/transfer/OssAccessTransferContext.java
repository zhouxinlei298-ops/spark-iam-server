package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer;

import com.github.sparkzxl.core.entity.UploadFileModel;
import com.github.sparkzxl.oss.operation.OssOperationContextScope;
import lombok.Getter;

/**
 * 一次访问地址签发的输入上下文：附件模型 + 操作域（可为空）+ 对象位置。
 *
 * @author zhouxinlei
 * @since 2026-12-13
 */
@Getter
public final class OssAccessTransferContext {

    /**
     * 待写入访问地址的附件模型。
     */
    private final UploadFileModel model;

    /**
     * 操作域；中继实现不使用，直连实现用于本地签名直链。
     */
    private final OssOperationContextScope scope;

    /**
     * 对象所在桶。
     */
    private final String bucketName;

    /**
     * 对象键。
     */
    private final String objectName;

    /**
     * 对象媒体类型。
     */
    private final String mediaType;

    /**
     * 创建访问上下文。
     *
     * @param model      附件模型
     * @param scope      操作域；可为空（中继签发不需要）
     * @param bucketName 对象所在桶
     * @param objectName 对象键
     * @param mediaType  对象媒体类型
     */
    public OssAccessTransferContext(
            UploadFileModel model,
            OssOperationContextScope scope,
            String bucketName,
            String objectName,
            String mediaType) {
        this.model = model;
        this.scope = scope;
        this.bucketName = bucketName;
        this.objectName = objectName;
        this.mediaType = mediaType;
    }
}
