package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.relay;

/**
 * 服务端接片 URL 构造器：输出与页面同源的相对路径，不依赖部署来源配置。
 *
 * <p>路径本体是后端契约 {@code /bff/admin/file_chunk/multipart/part}；浏览器访问时的
 * 路径前缀（如 {@code /api}）属于**部署侧反代契约**，由
 * {@code spark.iam.deployment.browser-api-prefix} 显式声明（默认空 = 直连后端形态），
 * 不在本类硬编码。带前缀时部署侧反代剥掉前缀后到达后端 {@code /bff/**}。
 * 签名见 {@link OssUploadRelayTicketSigner}。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
public final class OssUploadRelayUrlBuilder {

    /**
     * 接片接口后端相对路径（BFF 代理面，不含部署前缀）。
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
     * @param browserApiPrefix 部署侧浏览器 API 前缀，可为空
     * @param sessionId        服务端上传会话标识
     * @param partNumber       分片编号，从 1 开始
     * @return 相对路径接片 URL
     */
    public static String buildPartUrl(String browserApiPrefix, String sessionId, int partNumber) {
        long expires = OssUploadRelayTicketSigner.defaultExpiresAt();
        String signature = OssUploadRelayTicketSigner.sign(sessionId, partNumber, expires);
        return normalizePrefix(browserApiPrefix)
                + PART_PATH
                + "?session=" + sessionId
                + "&part=" + partNumber
                + "&expires=" + expires
                + "&sig=" + signature;
    }

    /**
     * 规范化部署侧浏览器 API 前缀。
     *
     * <p>空值原样返回（直连后端形态）；非空时必须形如 {@code /api}：以 {@code /} 开头、
     * 不以 {@code /} 结尾、不含空白或查询分隔符。非法值按启动期配置错误直接拒绝。</p>
     *
     * @param browserApiPrefix 原始前缀配置
     * @return 规范化后的前缀（空串或 {@code /xxx}）
     */
    public static String normalizePrefix(String browserApiPrefix) {
        if (browserApiPrefix == null) {
            return "";
        }
        String trimmed = browserApiPrefix.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        if (!trimmed.startsWith("/")
                || trimmed.length() < 2
                || trimmed.endsWith("/")
                || trimmed.contains("?")
                || trimmed.contains("#")
                || trimmed.contains("//")
                || trimmed.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException(
                    "browser-api-prefix 非法，应形如 /api：" + browserApiPrefix);
        }
        return trimmed;
    }
}
