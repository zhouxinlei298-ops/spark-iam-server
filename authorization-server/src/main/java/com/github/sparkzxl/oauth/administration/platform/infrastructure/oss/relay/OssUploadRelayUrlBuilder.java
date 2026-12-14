package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.relay;

/**
 * 服务端接片 URL 构造器：输出浏览器可直接使用的相对路径。
 *
 * <p>路径固定为 {@code /api/bff/admin/file_chunk/multipart/part}：前端部署形态固定为
 * `/api` 前缀（VITE_APP_BASE_API=/api），本路径由部署侧反代剥掉 {@code /api} 后到达后端
 * {@code /bff/**}。此处按既定部署形态写死，不再引入额外配置；部署形态变化时随之调整。
 * 签名见 {@link OssUploadRelayTicketSigner}。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
public final class OssUploadRelayUrlBuilder {

    /**
     * 接片接口后端相对路径（BFF 代理面）。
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
