package com.github.sparkzxl.oauth.bff.domain.policy;

/**
 * 服务端接片路径白名单：与 {@link BffConsolePathPolicy} 同形态的静态路径策略。
 *
 * <p>{@code /bff/admin/file_chunk/multipart/part} 是 OSS 服务端中转的接片入口：
 * PUT 请求携带「签名即凭据」的接片票据，与 S3 预签名 URL 同语义，因此豁免
 * CSRF 头校验，但仍要求有效 BFF 会话（同源 Cookie 自动携带）。
 * 豁免仅限该精确路径；会话缺失仍按 BFF 统一契约拒绝。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
public final class BffPartUploadPathPolicy {

    /**
     * 接片接口 BFF 相对路径（不含 contextPath 与查询串）。
     */
    private static final String PART_PATH = "/bff/admin/file_chunk/multipart/part";

    private BffPartUploadPathPolicy() {
    }

    /**
     * 判断请求是否命中接片路径（精确匹配，查询串不参与）。
     *
     * @param requestUri 请求URI（含 contextPath）
     * @param contextPath 应用上下文路径，可为空
     * @return 命中接片路径返回 true
     */
    public static boolean isPartUpload(String requestUri, String contextPath) {
        String prefix = (contextPath == null ? "" : contextPath) + PART_PATH;
        return requestUri != null && requestUri.equals(prefix);
    }

    /**
     * 获取接片路径（供契约测试断言）。
     *
     * @return 接片路径
     */
    public static String partPath() {
        return PART_PATH;
    }
}
