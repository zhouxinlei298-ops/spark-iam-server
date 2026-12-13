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

    /**
     * 接片接口方法：分片上传固定为 PUT。
     */
    private static final String PART_METHOD = "PUT";

    private BffPartUploadPathPolicy() {
    }

    /**
     * 判断请求是否命中接片入口（精确路径 + PUT 方法，查询串不参与）。
     *
     * <p>方法参与判定：CSRF 豁免只覆盖「以签名为凭据的分片上传」这一语义，
     * 同路径的其他方法不得继承豁免。</p>
     *
     * @param method      请求方法（HTTP）
     * @param requestUri  请求URI（含 contextPath）
     * @param contextPath 应用上下文路径，可为空
     * @return 命中接片入口返回 true
     */
    public static boolean isPartUpload(String method, String requestUri, String contextPath) {
        if (method == null || !PART_METHOD.equalsIgnoreCase(method)) {
            return false;
        }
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
