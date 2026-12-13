package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer;

import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadTransferEnum;
import java.util.List;
import lombok.Getter;

/**
 * 上传/访问传输方式策略：共性编排（会话、租约、状态机、校验、持久化）留在
 * {@code ManagedOssFileStorage} 门面，差异（供应商会话创建、短期上传地址形态、
 * 接片转发、访问地址签发）由直连/中继实现分别承担。
 *
 * <p>实现通过 {@link OssTransferGateways#resolve} 按存储配置的传输方式选择；
 * 同一实现内的「分片方式」差异（单分片流式 putObject / 多分片 uploadPart）仍由
 * 实现自行处理，与传输方式正交。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-13
 */
public interface OssUploadTransferGateway {

    /**
     * 当前实现承担的传输方式编码。
     *
     * @return 传输方式编码
     */
    OssUploadTransferEnum transfer();

    /**
     * 初始化上传：创建供应商会话（如需要）并返回对外短期上传地址。
     *
     * @param context 上传上下文（操作域、会话标识、目标与声明）
     * @return 供应商上传标识与对外短期上传地址
     */
    UploadTicket initialize(OssTransferContext context);

    /**
     * 续传重签：返回新的对外短期上传地址，供应商会话标识保持不变。
     *
     * @param context 上传上下文（含既有供应商上传标识）
     * @return 供应商上传标识与本次短期上传地址
     */
    UploadTicket renew(OssTransferContext context);

    /**
     * 接片：仅中继实现支持；直连实现按不支持拒绝。
     *
     * @param context 接片上下文（含分片字节流与声明长度）
     * @return 供应商返回的 ETag
     */
    String uploadPart(OssPartTransferContext context);

    /**
     * 按传输方式签发访问地址（写入附件模型的 fileUrl 与 fileUrlExpiresAt）。
     *
     * @param context 访问上下文（附件模型、可选操作域、对象位置）
     */
    void accessUrl(OssAccessTransferContext context);

    /**
     * 签发访问地址是否需要只读操作域（直连签名直链需要，中继票据本地签发不需要）。
     *
     * @return 需要返回 true
     */
    default boolean requiresReadScope() {
        return true;
    }

    /**
     * 一次初始化的产物：供应商上传标识与对外短期上传地址。
     */
    @Getter
    final class UploadTicket {

        /**
         * 供应商分片上传标识（仅服务端持久化）。
         */
        private final String providerUploadId;

        /**
         * 对外短期上传地址（与 S3 预签名 URL 同语义，结构固定为字符串列表）。
         */
        private final List<String> urls;

        /**
         * 创建上传票据。
         *
         * @param providerUploadId 供应商分片上传标识
         * @param urls             对外短期上传地址
         */
        public UploadTicket(String providerUploadId, List<String> urls) {
            this.providerUploadId = providerUploadId;
            this.urls = urls;
        }
    }
}
