package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * <p>
 * 服务端资源 URI 规范化；绝对 URI 不包含 fragment 或 user-info
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
public final class ProtocolResourceUri {
    private ProtocolResourceUri() { }

    /**
     * 规范化 URI 的 scheme、authority、默认端口和路径点段。
     * @param value 资源 URI
     * @return 规范化后的 ASCII URI
     * @throws IllegalArgumentException URI 不合法或超过 512 字符时抛出
     */
    public static String normalize(String value) {
        try {
            if (value == null || value.isEmpty() || !value.equals(value.trim())) {
                throw new IllegalArgumentException("Resource URI must be absolute");
            }
            URI uri = new URI(value).normalize();
            if (!uri.isAbsolute() || uri.getRawFragment() != null || uri.getRawUserInfo() != null
                    || uri.getRawSchemeSpecificPart().isEmpty()) {
                throw new IllegalArgumentException("Invalid resource URI");
            }
            String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
            String normalized;
            if (uri.isOpaque()) {
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    throw new IllegalArgumentException("HTTP resource requires an authority");
                }
                normalized = scheme + ":" + uri.getRawSchemeSpecificPart();
            } else {
                String authority = uri.getRawAuthority();
                if (authority != null) {
                    if (uri.getHost() == null || authority.contains("@")) {
                        throw new IllegalArgumentException("Invalid resource authority");
                    }
                    authority = authority.toLowerCase(Locale.ROOT);
                    if (("https".equals(scheme) && uri.getPort() == 443)
                            || ("http".equals(scheme) && uri.getPort() == 80)) {
                        authority = authority.substring(0, authority.lastIndexOf(':'));
                    }
                } else if ("http".equals(scheme) || "https".equals(scheme)) {
                    throw new IllegalArgumentException("HTTP resource requires a host");
                }
                normalized = scheme + ":" + (authority == null ? "" : "//" + authority)
                        + (uri.getRawPath() == null ? "" : uri.getRawPath())
                        + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
            }
            normalized = new URI(normalized).toASCIIString();
            if (normalized.length() > 512) {
                throw new IllegalArgumentException("Resource URI is too long");
            }
            return normalized;
        } catch (URISyntaxException exception) {
            throw new IllegalArgumentException("Invalid resource URI");
        }
    }
}
