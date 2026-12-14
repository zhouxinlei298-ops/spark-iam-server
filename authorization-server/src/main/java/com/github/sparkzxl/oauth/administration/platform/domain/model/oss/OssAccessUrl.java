package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

/**
 * 访问地址绝对化纯函数：把页面同源相对地址拼成浏览器可直接使用的绝对 URL。
 *
 * <p>中继传输返回的访问地址是相对路径（如 {@code /api/bff/admin/...}），依赖页面同源解析；
 * 但响应给调用方（跨端粘贴、第三方、非页面场景）时必须是绝对地址。拼装所需的 scheme/host
 * 来自当前请求（反代需透传 Host 与 X-Forwarded-Proto），此处只做纯函数计算。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-14
 */
public final class OssAccessUrl {

    private OssAccessUrl() {
    }

    /**
     * 判断地址是否已经是绝对 HTTP(S) 地址。
     *
     * @param url 待判断地址
     * @return 绝对地址返回 true
     */
    public static boolean isAbsolute(String url) {
        return url != null && (url.startsWith("http://") || url.startsWith("https://"));
    }

    /**
     * 把相对地址拼成绝对地址；空值、已绝对或 host 缺失时原样返回。
     *
     * @param scheme 协议（http/https），空值按 http
     * @param host   主机（含端口，如 console.example.com），空值时不拼装
     * @param url    相对或绝对地址
     * @return 可被浏览器直接访问的地址
     */
    public static String absolute(String scheme, String host, String url) {
        if (url == null || url.isEmpty() || isAbsolute(url)) {
            return url;
        }
        String normalizedHost = host == null ? "" : host.trim();
        if (normalizedHost.isEmpty() || normalizedHost.contains(" ") || normalizedHost.contains("/")) {
            return url;
        }
        String normalizedScheme = scheme == null || scheme.trim().isEmpty() ? "http" : scheme.trim();
        String path = url.startsWith("/") ? url : "/" + url;
        return normalizedScheme + "://" + normalizedHost + path;
    }
}
