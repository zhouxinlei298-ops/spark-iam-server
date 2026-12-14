package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer;

import cn.hutool.core.util.IdUtil;
import com.github.sparkzxl.oss.executor.OssExecutor;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.OssAttachmentAccessTicketSigner;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.relay.OssUploadRelayUrlBuilder;
import java.util.ArrayList;
import java.util.List;

/**
 * 中继传输策略：浏览器 PUT 服务端接片接口，服务端流式转发到内网 OSS。
 *
 * <p>初始化只创建供应商 multipart 会话（单分片会话以占位标识避免供应商交互），
 * 对外地址为宿主 HMAC 签名的相对路径接片 URL；接片按分片方式（单分片流式
 * putObject / 多分片 uploadPart）转发；访问地址为服务端中继短期票据地址。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-13
 */
public final class RelayOssTransferGateway implements OssUploadTransferGateway {

    /**
     * 服务端附件访问路径（访问语义端点，与下载端点分离；含部署侧 /api 前缀）。
     */
    private static final String ATTACHMENT_ACCESS_PATH =
            "/api/bff/admin/platform/attachments/access";

    /**
     * 浏览器可达的前端 origin（部署契约 browser-origin，如 {@code http://localhost:3000}）。
     *
     * <p>中继模式的访问地址是服务端签发的票据地址，必须给调用方可直接访问的绝对 URL；
     * 直连模式的地址由供应商签名直链决定，本字段不参与。为空时输出相对地址（无部署上下文场景）。</p>
     */
    private final String browserOrigin;

    /**
     * 创建中继传输策略。
     *
     * @param browserOrigin 浏览器可达的前端 origin，可为空
     */
    public RelayOssTransferGateway(String browserOrigin) {
        this.browserOrigin = browserOrigin == null ? "" : browserOrigin.trim();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UploadTicket initialize(OssTransferContext context) {
        String providerUploadId =
                context.getPartCount() == 1
                        ? IdUtil.fastSimpleUUID()
                        : context.getScope()
                                .getHandle()
                                .executor()
                                .createMultipartUpload(
                                        context.getBucketName(),
                                        context.getObjectName(),
                                        context.getMediaType());
        return new UploadTicket(
                providerUploadId, partUrls(context.getSessionId(), context.getPartCount()));
    }

    /**
     * {@inheritDoc}
     *
     * <p>供应商会话已存在，仅重签接片 URL；不重复创建 multipart 会话。</p>
     */
    @Override
    public UploadTicket renew(OssTransferContext context) {
        return new UploadTicket(
                context.getProviderUploadId(),
                partUrls(context.getSessionId(), context.getPartCount()));
    }

    /**
     * {@inheritDoc}
     *
     * <p>单分片会话没有供应商 multipart 会话，按 SDK 流式 putObject 完成；
     * 多分片按 uploadId + partNumber 流式 uploadPart。</p>
     */
    @Override
    public String uploadPart(OssPartTransferContext context) {
        OssTransferContext transfer = context.getTransfer();
        OssExecutor executor = transfer.getScope().getHandle().executor();
        if (transfer.getPartCount() == 1) {
            return executor.putObject(
                    transfer.getBucketName(),
                    transfer.getObjectName(),
                    context.getBody(),
                    context.getContentLength(),
                    transfer.getMediaType());
        }
        return executor.uploadPart(
                transfer.getBucketName(),
                transfer.getObjectName(),
                transfer.getProviderUploadId(),
                context.getPartNumber(),
                context.getBody(),
                context.getContentLength());
    }

    /**
     * {@inheritDoc}
     *
     * <p>只读操作域不参与票据签发，返回 false 避免无谓的 OSS 句柄打开与权限校验。</p>
     */
    @Override
    public boolean requiresReadScope() {
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void accessUrl(OssAccessTransferContext context) {
        long expiresAt = OssAttachmentAccessTicketSigner.defaultExpiresAt();
        String signature = OssAttachmentAccessTicketSigner.sign(context.getModel().getFileId(), expiresAt);
        context.getModel()
                .setFileUrl(
                        browserOrigin
                                + ATTACHMENT_ACCESS_PATH
                                + "?id=" + context.getModel().getFileId()
                                + "&expires=" + expiresAt
                                + "&sig=" + signature);
        context.getModel().setFileUrlExpiresAt(expiresAt);
    }

    /**
     * 构造指定会话全部分片的服务端接片 URL。
     *
     * @param sessionId 服务端上传会话标识
     * @param partCount 分片总数
     * @return 每片一个相对路径接片 URL
     */
    private static List<String> partUrls(String sessionId, int partCount) {
        List<String> urls = new ArrayList<>(partCount);
        for (int part = 1; part <= partCount; part++) {
            urls.add(OssUploadRelayUrlBuilder.buildPartUrl(sessionId, part));
        }
        return urls;
    }
}
