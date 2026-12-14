package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.relay;

/**
 * 服务端接片 URL 构造器：相对路径与页面同源解析，不依赖部署来源配置。
 *
 * <p>路径固定 {@code /api/bff/admin/file_chunk/multipart/part}：与前端既有请求形态
 * 一致（{@code VITE_APP_BASE_API=/api} + {@code /bff/admin/**}），由部署侧 /api 反代
 * 剥掉前缀后到达后端 {@code /bff/**}，浏览器不再另行解析 BFF 前缀。
 * 携带会话 Cookie 到达接片接口；签名见 {@link OssUploadRelayTicketSigner}。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
public final class OssUploadRelayUrlBuilder {

    /**
     * 接片接口相对路径（BFF 代理面）。
     */
    public static final String PART_PATH = "/api/bff/admin/file_chunk/multipart/part";

    private OssUploadRelayUrlBuilder() {
    }

    /**
     * 构造指定分片的接片 URL。
     *
     * <p>session 为 32 位十六进制、partNumber 与 expires 为数字、签名为 Base64URL，
     * 均无需再编码。</p>
     *
     * @param sessionId 服务端上传会话标识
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
