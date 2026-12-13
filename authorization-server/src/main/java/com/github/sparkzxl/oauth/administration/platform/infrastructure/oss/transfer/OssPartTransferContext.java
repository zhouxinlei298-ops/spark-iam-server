package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer;

import java.io.InputStream;
import lombok.Getter;

/**
 * 一次接片的输入上下文：上传上下文 + 分片编号 + 字节流与声明长度。
 *
 * @author zhouxinlei
 * @since 2026-12-13
 */
@Getter
public final class OssPartTransferContext {

    /**
     * 所属上传上下文。
     */
    private final OssTransferContext transfer;

    /**
     * 分片编号，从 1 开始。
     */
    private final int partNumber;

    /**
     * 分片字节流（由调用方关闭）。
     */
    private final InputStream body;

    /**
     * 分片字节数（已按会话声明规范化，供供应商客户端设置长度）。
     */
    private final long contentLength;

    /**
     * 创建接片上下文。
     *
     * @param transfer    所属上传上下文
     * @param partNumber  分片编号，从 1 开始
     * @param body        分片字节流
     * @param contentLength 分片字节数
     */
    public OssPartTransferContext(
            OssTransferContext transfer, int partNumber, InputStream body, long contentLength) {
        this.transfer = transfer;
        this.partNumber = partNumber;
        this.body = body;
        this.contentLength = contentLength;
    }
}
