package com.github.sparkzxl.oauth.sharedkernel.deployment;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;
import org.apache.commons.lang3.StringUtils;

/**
 * <p>部署级地址契约。</p>
 *
 * <p>该对象是 Spring-free 不可变值对象：browser origin 是浏览器页面权威地址，issuer 必须落在同一
 * browser origin 下并由其 path 表达授权服务上下文（例如 {@code /api} 或
 * {@code /api/authorization-server}），internal base URI 是服务端进程内拨号地址。消费方不得从请求 Host 或旧部署变量重建地址。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
public final class DeploymentContract {

    /** 浏览器访问前端页面的规范 origin，也是默认管理端的地址源。 */
    private final URI browserOrigin;
    /** 授权服务进程内回环拨号地址，不作为浏览器页面或 issuer 地址使用。 */
    private final URI internalBaseUri;
    /** 对外公布且用于 OAuth/OIDC 校验的 canonical issuer。 */
    private final URI issuer;
    /** browser-origin 的小写主机名。 */
    private final String primaryHost;
    /**
     * 创建部署契约。
     *
     * @param browserOrigin          浏览器可达的页面 origin
     * @param internalBaseUri        服务端进程内拨号基址
     * @param issuer                 授权服务器 canonical issuer
     * @throws IllegalArgumentException 地址形状或 issuer 同源上下文非法时抛出
     */
    public DeploymentContract(String browserOrigin,
                              String internalBaseUri,
                              String issuer) {
        this.browserOrigin = requireOrigin(browserOrigin, "browser-origin");
        this.internalBaseUri = requireHttpUri(internalBaseUri, "internal-base-uri");
        this.issuer = requireHttpUri(issuer, "issuer");
        this.primaryHost = this.browserOrigin.getHost().toLowerCase(Locale.ROOT);
        requireIssuerContext(this.issuer, this.browserOrigin);
        if (!isLoopback(this.internalBaseUri)) {
            throw new IllegalArgumentException(
                    "internal-base-uri must use a loopback host: " + this.internalBaseUri);
        }
        if (this.internalBaseUri.equals(this.browserOrigin) || this.internalBaseUri.equals(this.issuer)) {
            throw new IllegalArgumentException("internal-base-uri must differ from browser-origin and issuer");
        }
    }

    /**
     * 浏览器页面 origin。
     *
     * @return 归一化 origin
     */
    public URI browserOrigin() {
        return browserOrigin;
    }

    /**
     * 服务端进程内拨号基址。
     *
     * @return 绝对 HTTP(S) URI
     */
    public URI internalBaseUri() {
        return internalBaseUri;
    }

    /**
     * 授权服务器 canonical issuer。
     *
     * @return 归一化 issuer
     */
    public URI issuer() {
        return issuer;
    }

    /**
     * 授权服务上下文路径。
     *
     * <p>该路径从 canonical issuer 派生，支持同一域名下按 path 代理多个服务；它不是独立配置项。</p>
     *
     * @return 非空上下文路径
     */
    public String issuerContextPath() {
        return issuer.getRawPath();
    }

    /**
     * browser origin 的主机名。
     *
     * @return 小写主机名
     */
    public String primaryHost() {
        return primaryHost;
    }

    private static URI requireOrigin(String value, String name) {
        URI uri = requireHttpUri(value, name);
        if (StringUtils.isNotEmpty(uri.getPath()) || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException(name + " must be an origin without a path, query or fragment");
        }
        return uri;
    }

    private static URI requireHttpUri(String value, String name) {
        try {
            URI uri = URI.create(StringUtils.removeEnd(StringUtils.trimToEmpty(value), "/"));
            boolean http = "http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme());
            if (!http || StringUtils.isBlank(uri.getHost()) || uri.getUserInfo() != null || uri.getPort() > 65535) {
                throw new IllegalArgumentException(name + " must be an absolute HTTP(S) URI");
            }
            return uri;
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(name + " must be an absolute HTTP(S) URI", exception);
        }
    }

    private static void requireIssuerContext(URI issuer, URI browserOrigin) {
        if (issuer.getQuery() != null || issuer.getFragment() != null
                || !issuer.getScheme().equalsIgnoreCase(browserOrigin.getScheme())
                || !issuer.getHost().equalsIgnoreCase(browserOrigin.getHost())
                || issuer.getPort() != browserOrigin.getPort()
                || !isCleanIssuerContextPath(issuer.getRawPath())) {
            throw new IllegalArgumentException(
                    "issuer must use browser-origin with a non-empty context path: issuer=" + issuer);
        }
    }

    private static boolean isCleanIssuerContextPath(String rawPath) {
        if (StringUtils.isBlank(rawPath) || "/".equals(rawPath) || rawPath.contains("//") || rawPath.contains("%")) {
            return false;
        }
        String[] segments = rawPath.substring(1).split("/", -1);
        return Arrays.stream(segments).noneMatch(segment ->
                segment.isEmpty() || ".".equals(segment) || "..".equals(segment));
    }

    private static boolean isLoopback(URI uri) {
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        return "localhost".equals(host) || "127.0.0.1".equals(host)
                || "::1".equals(host) || "[::1]".equals(host);
    }

}
