package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssAccessUrl;
import java.net.URI;
import javax.servlet.http.HttpServletRequest;

/**
 * 相对访问地址绝对化：优先使用部署契约的浏览器 origin（{@code spark.iam.deployment.browser-origin}），
 * 缺失时退回当前请求的 Host / X-Forwarded-*。
 *
 * <p>部署 origin 是部署级声明（浏览器可达的前端页面 origin），比反代头更稳定：开发代理或
 * 多层反代可能改写 Host，但部署契约始终是浏览器实际访问的地址。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-14
 */
final class OssAccessUrlSupport {

    private OssAccessUrlSupport() {
    }

    /**
     * 把相对地址拼成浏览器可直接访问的绝对地址。
     *
     * @param request      当前请求（部署 origin 缺失时的兜底来源）
     * @param browserOrigin 部署级浏览器 origin，可为空
     * @param url          相对或绝对地址
     * @return 绝对地址；无法判定时返回原值
     */
    static String absolute(HttpServletRequest request, URI browserOrigin, String url) {
        if (url == null || url.isEmpty() || OssAccessUrl.isAbsolute(url)) {
            return url;
        }
        if (browserOrigin != null && browserOrigin.getAuthority() != null
                && !browserOrigin.getAuthority().isEmpty()) {
            String absolute =
                    OssAccessUrl.absolute(
                            browserOrigin.getScheme(), browserOrigin.getAuthority(), url);
            if (OssAccessUrl.isAbsolute(absolute)) {
                return absolute;
            }
        }
        return absoluteFromRequest(request, url);
    }

    /**
     * 请求头兜底：优先 X-Forwarded-*，其次 Host，最后连接地址。
     *
     * @param request 当前请求
     * @param url     相对地址
     * @return 绝对地址
     */
    private static String absoluteFromRequest(HttpServletRequest request, String url) {
        String scheme = header(request, "X-Forwarded-Proto");
        if (scheme == null) {
            scheme = request.getScheme();
        }
        String host = header(request, "X-Forwarded-Host");
        if (host == null) {
            host = header(request, "Host");
        }
        if (host == null) {
            int port = request.getServerPort();
            host = request.getServerName()
                    + (port > 0 && port != 80 && port != 443 ? ":" + port : "");
        }
        return OssAccessUrl.absolute(scheme, host, url);
    }

    private static String header(HttpServletRequest request, String name) {
        String value = request.getHeader(name);
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
