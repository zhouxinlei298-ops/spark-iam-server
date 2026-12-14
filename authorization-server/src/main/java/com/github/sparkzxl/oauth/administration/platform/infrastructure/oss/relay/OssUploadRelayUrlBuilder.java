package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.relay;

/**
 * 服务端接片 URL 构造器：只输出**后端契约相对路径**，与页面同源解析。
 *
 * <p>路径固定为 {@code /bff/admin/file_chunk/multipart/part}。浏览器能否直接使用该
 * 相对路径，属于前端自己的部署契约：前端反代需提供 {@code /bff} 同源转发
 * （前端 nginx {@code location /bff} 或开发态 Vite 代理），后端不感知、也不配置
 * 任何浏览器前缀。签名见 {@link OssUploadRelayTicketSigner}。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
public final class OssUploadRelayUrlBuilder {

    /**
     * 接片接口后端相对路径（BFF 代理面）。
     */
    public static final String PART_PATH = "/bff/admin/file_chunk/multipart/part";

    private OssUploadRelayUrlBuilder() {
    }

    /**
     * 构造指定分片的接片 URL。
     *
     * <p>session 为 32 位十六进制、partNumber 与 expires 为数字、签名为 Base64URL，
     * 均无需再编码。</p>
     *
     * @param sessionId  服务端上传会话标识
     * @param partNumber 分片编号，从 1 开始
     * @return 相对路径接片 URL
     */
    public static String buildPartUrl(String sessionId, int partNumber) {
        long expires = OssUploadRelayTicketSigner.defaultExpiresAt();
        String signature = OssUploadRelayTicketSigner.sign(sessionId, partNumber, expires);
        return PART_PATH
                + "?session=" + sessionId
                + "&part=" + partNumber
                + "&expires=" + expires
                + "&sig=" + signature;
    }
}
