package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import java.io.InputStream;

/**
 * 服务端接片端口：按已签名票据把单片字节流式转发到内网 OSS。
 *
 * <p>仅服务端中转（relay）传输方式使用；票据与状态校验、归属校验和
 * 分片字节校验由实现保证，供应商签名全部在内网闭环发生。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
public interface OssPartRelayPort {

    /**
     * 上传指定会话的一个分片。
     *
     * @param sessionId            服务端上传会话标识（32 位十六进制）
     * @param partNumber           分片编号，从 1 开始
     * @param expires              票据过期时间戳（epoch 毫秒）
     * @param signature            接片票据签名
     * @param body                 分片字节流；由调用方关闭
     * @param declaredContentLength 声明的分片字节数（HTTP Content-Length）；chunked 上游传 -1
     * @return 供应商返回的 ETag
     */
    String uploadPart(
            String sessionId,
            int partNumber,
            long expires,
            String signature,
            InputStream body,
            long declaredContentLength);
}
