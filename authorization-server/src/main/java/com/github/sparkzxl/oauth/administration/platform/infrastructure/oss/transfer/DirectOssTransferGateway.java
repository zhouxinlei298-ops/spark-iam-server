package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer;

import com.github.sparkzxl.oss.entity.FileUploadInfo;
import com.github.sparkzxl.oss.entity.UploadUrlsInfo;
import com.github.sparkzxl.oss.executor.OssExecutor;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPartRelayRejectException;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadTransferEnum;

/**
 * 直连传输策略：浏览器直连供应商预签名 URL。
 *
 * <p>初始化/续传只生成供应商短期预签名上传地址（供应商会话由预签名 URL 自身承载，
 * 不单独创建 multipart 会话）；访问地址为供应商短期签名直链；服务端接片不受支持。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-13
 */
public final class DirectOssTransferGateway implements OssUploadTransferGateway {

    /**
     * 短期签名直链有效期，单位为秒。
     */
    private static final int READ_URL_VALIDITY_SECONDS = 300;

    /**
     * {@inheritDoc}
     */
    @Override
    public OssUploadTransferEnum transfer() {
        return OssUploadTransferEnum.DIRECT;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UploadTicket initialize(OssTransferContext context) {
        OssExecutor executor = context.getScope().getHandle().executor();
        if (context.getPartCount() == 1) {
            UploadUrlsInfo urls =
                    executor.getPresignedObjectUploadUrl(
                            context.getBucketName(), context.getObjectName(), context.getMediaType());
            return new UploadTicket(urls.getUploadId(), urls.getUrls());
        }
        UploadUrlsInfo urls =
                executor.initMultiPartUpload(
                        trusted(context, null), context.getBucketName(), context.getObjectName());
        return new UploadTicket(urls.getUploadId(), urls.getUrls());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UploadTicket renew(OssTransferContext context) {
        OssExecutor executor = context.getScope().getHandle().executor();
        if (context.getPartCount() == 1) {
            UploadUrlsInfo urls =
                    executor.getPresignedObjectUploadUrl(
                            context.getBucketName(), context.getObjectName(), context.getMediaType());
            return new UploadTicket(urls.getUploadId(), urls.getUrls());
        }
        UploadUrlsInfo urls =
                executor.initMultiPartUpload(
                        trusted(context, context.getProviderUploadId()),
                        context.getBucketName(),
                        context.getObjectName());
        return new UploadTicket(context.getProviderUploadId(), urls.getUrls());
    }

    /**
     * {@inheritDoc}
     *
     * <p>直连传输方式不产生接片 URL，收到接片请求按不支持拒绝。</p>
     */
    @Override
    public String uploadPart(OssPartTransferContext context) {
        throw new OssPartRelayRejectException(
                OssPartRelayRejectException.RejectReason.PART_INVALID, "直连传输方式不支持服务端接片");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void accessUrl(OssAccessTransferContext context) {
        context.getModel()
                .setFileUrl(
                        context.getScope()
                                .getHandle()
                                .executor()
                                .getObjectUrl(
                                        context.getBucketName(),
                                        context.getObjectName(),
                                        READ_URL_VALIDITY_SECONDS));
        context.getModel()
                .setFileUrlExpiresAt(
                        System.currentTimeMillis() + READ_URL_VALIDITY_SECONDS * 1000L);
    }

    /**
     * 构造供应商信任的上传声明（不采信浏览器原始字段）。
     *
     * @param context    上传上下文
     * @param providerUploadId 续传时的既有供应商上传标识，可为空
     * @return 上传声明
     */
    private static FileUploadInfo trusted(OssTransferContext context, String providerUploadId) {
        return new FileUploadInfo()
                .setUploadId(providerUploadId)
                .setOriginFileName(context.getOriginalFileName())
                .setSize(context.getExpectedSizeBytes())
                .setChunkSize(context.getPartSizeBytes())
                .setChunkCount(context.getPartCount())
                .setContentType(context.getMediaType());
    }
}
