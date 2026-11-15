package com.github.sparkzxl.oauth.administration.principal.infrastructure.security;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import javax.servlet.FilterChain;
import javax.servlet.ReadListener;
import javax.servlet.ServletException;
import javax.servlet.ServletInputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicAccountHttpProperties;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UriUtils;

/**
 * 公开账号专属 HTTP 入口检查，先于 MVC 反序列化、挑战、投递和密码计算执行。
 *
 * <p>只处理现有 tenant/registration 边界；不修改 OAuth、BFF 或全局 ObjectMapper。
 * 不记录请求内容，重复字段、异常编码及依赖配置缺失均拒绝。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 30)
public class PublicAccountHttpFilter extends OncePerRequestFilter {
    private final PublicAccountHttpProperties properties;
    private final ObjectMapper strictMapper;

    /**
     * 创建专用入口检查，复制解析器配置，避免影响其他协议。
     *
     * @param properties   精确来源和正文上限配置
     * @param objectMapper 宿主 JSON 配置
     */
    public PublicAccountHttpFilter(PublicAccountHttpProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.strictMapper = objectMapper.copy().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
    }

    /**
     * 验证公开账号入口后转交请求；不符合入口约束时直接拒绝。
     *
     * @param request  当前 HTTP 请求，提供浏览器 Cookie 与独立证明头
     * @param response 待处理的 HTTP 响应
     * @param chain    仅在入口验证通过后继续的过滤器链
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String raw = request.getRequestURI().substring(request.getContextPath().length());
        String decoded;
        try {
            decoded = UriUtils.decode(raw, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            if (raw.contains("/registration")) {
                reject(response, 400);
            } else {
                chain.doFilter(request, response);
            }
            return;
        }
        if (!decoded.matches("/[^/]+/registration(?:/.*)?")) {
            chain.doFilter(request, response);
            return;
        }
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        if (!raw.equals(decoded) || raw.contains(";") || raw.contains("\\") || raw.contains("//")
                || !raw.matches("/[A-Za-z0-9_-]{1,64}/registration(?:/[a-z-]+)*")) {
            reject(response, 400);
            return;
        }
        if ("GET".equals(request.getMethod()) && raw.endsWith("/registration/policy")) {
            chain.doFilter(request, response);
            return;
        }
        if (!"POST".equals(request.getMethod())) {
            reject(response, 405);
            return;
        }
        String origin = singleHeader(request, "Origin");
        String site = singleHeader(request, "Sec-Fetch-Site");
        if (!validOrigin(origin) || properties.getAllowedOrigins() == null
                || !properties.getAllowedOrigins().contains(origin)
                || (site != null && !"same-origin".equals(site) && !"same-site".equals(site) && !"none".equals(site))
                || headerCount(request, "Sec-Fetch-Site") > 1) {
            reject(response, 403);
            return;
        }
        String contentType = singleHeader(request, "Content-Type");
        if (contentType == null || !contentType.matches("(?i)application/json(?:\\s*;\\s*charset=utf-8)?")
                || request.getHeader("Content-Encoding") != null || request.getQueryString() != null) {
            reject(response, 400);
            return;
        }
        int limit = properties.getMaxBodyBytes();
        if (limit < 1024 || limit > 65536 || request.getContentLengthLong() > limit) {
            reject(response, limit < 1024 || limit > 65536 ? 503 : 413);
            return;
        }
        byte[] body;
        try {
            body = boundedBody(request, limit);
        } catch (BodyLimitException exception) {
            reject(response, 413);
            return;
        }
        try (JsonParser parser = strictMapper.getFactory().createParser(body)) {
            if (parser.nextToken() != com.fasterxml.jackson.core.JsonToken.START_OBJECT) {
                reject(response, 400);
                return;
            }
            int fields = 0;
            while (parser.nextToken() != com.fasterxml.jackson.core.JsonToken.END_OBJECT) {
                if (parser.currentToken() != com.fasterxml.jackson.core.JsonToken.FIELD_NAME || ++fields > 16) {
                    reject(response, 400);
                    return;
                }
                String name = parser.currentName();
                com.fasterxml.jackson.core.JsonToken value = parser.nextToken();
                // 在流式解析阶段拒绝嵌套容器，避免 readTree 在深层恶意 JSON 上先消耗栈。
                if (value != com.fasterxml.jackson.core.JsonToken.VALUE_STRING
                        && value != com.fasterxml.jackson.core.JsonToken.VALUE_NULL
                        && !("termsAccepted".equals(name) && (value == com.fasterxml.jackson.core.JsonToken.VALUE_TRUE
                        || value == com.fasterxml.jackson.core.JsonToken.VALUE_FALSE))) {
                    reject(response, 400);
                    return;
                }
            }
            if (parser.nextToken() != null) {
                reject(response, 400);
                return;
            }
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            reject(response, 400);
            return;
        }
        chain.doFilter(new ReplayableRequest(request, body), response);
    }

    /** 精确来源必须是规范 HTTPS origin；本地仅允许显式登记的 HTTP loopback。 */
    private static boolean validOrigin(String origin) {
        if (origin == null || origin.length() > 512) {
            return false;
        }
        try {
            URI uri = URI.create(origin);
            boolean scheme = "https".equals(uri.getScheme()) || ("http".equals(uri.getScheme())
                    && ("localhost".equals(uri.getHost()) || "127.0.0.1".equals(uri.getHost())
                    || "[::1]".equals(uri.getHost())));
            return scheme && uri.getHost() != null && uri.getRawUserInfo() == null
                    && uri.getRawQuery() == null && uri.getRawFragment() == null
                    && (uri.getRawPath() == null || uri.getRawPath().isEmpty()) && uri.getPort() <= 65535;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    /** 重复安全头不合并，缺失与重复均不能提供可信单值。 */
    private static String singleHeader(HttpServletRequest request, String name) {
        Enumeration<String> values = request.getHeaders(name);
        if (values == null || !values.hasMoreElements()) {
            return null;
        }
        String value = values.nextElement();
        return values.hasMoreElements() ? null : value;
    }

    private static int headerCount(HttpServletRequest request, String name) {
        Enumeration<String> values = request.getHeaders(name);
        return values == null ? 0 : Collections.list(values).size();
    }

    /** 对 chunked 或缺失 Content-Length 的请求同样施加读取上限。 */
    private static byte[] boundedBody(HttpServletRequest request, int limit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int count;
        ServletInputStream input = request.getInputStream();
        while ((count = input.read(buffer, 0, Math.min(buffer.length, limit + 1 - output.size()))) != -1) {
            output.write(buffer, 0, count);
            if (output.size() > limit) {
                throw new BodyLimitException();
            }
        }
        return output.toByteArray();
    }

    /** 返回固定公开分类，不使用包含输入片段的解析器异常消息。 */
    private static void reject(HttpServletResponse response, int status) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"公开账号请求被拒绝\"}");
    }

    /**
     * 公开账号请求正文超过固定上限时的内部信号。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-23
     */
    private static final class BodyLimitException extends IOException {
        private static final long serialVersionUID = 1L;
    }

    /**
     * 只在本请求生命周期内提供已验证正文，不设置请求属性或日志缓存。
     *
      * @author zhouxinlei
      * @since 2026-10-23
     */
    private static final class ReplayableRequest extends HttpServletRequestWrapper {
        private final byte[] body;

        private ReplayableRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        /**
         * 为当前请求重放已验证正文，不创建跨请求缓存。
         *
         * @return 当前请求内已校验正文的同步重放流
         */
        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream input = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                /**
                 * 读取已验证正文中的下一个字节。
                 *
                 * @return 下一个无符号字节；已到正文末尾时返回 -1
                 */
                @Override
                public int read() {
                    return input.read();
                }

                /**
                 * 判断已验证正文是否读取完毕。
                 *
                 * @return 正文已全部读取时返回 true
                 */
                @Override
                public boolean isFinished() {
                    return input.available() == 0;
                }

                /**
                 * 报告同步内存正文的读取就绪状态。
                 *
                 * @return 同步内存正文始终可读，返回 true
                 */
                @Override
                public boolean isReady() {
                    return true;
                }

                /**
                 * 拒绝为同步正文注册异步读取监听器。
                 *
                 * @param listener 异步读取监听器，本同步正文适配不支持注册
                 */
                @Override
                public void setReadListener(ReadListener listener) {
                    throw new IllegalStateException("public account body is synchronous");
                }
            };
        }

        /**
         * 以 UTF-8 读取已验证的正文。
         *
         * @return 以 UTF-8 解码当前已校验正文的读取器
         */
        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}
