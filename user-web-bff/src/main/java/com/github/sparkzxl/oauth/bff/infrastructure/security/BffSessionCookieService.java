package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.bff.BffCookiePolicy;
import com.github.sparkzxl.iam.spring.web.bff.BffCookieWriter;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;

/**
 * BFF会话Cookie服务。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
public final class BffSessionCookieService {

    public static final String DEFAULT_COOKIE_NAME = "__Host-apollo-bff";

    private final BffCookiePolicy cookiePolicy;
    private final BffCookieWriter cookieWriter;

    /**
     * BffSessionCookieService构造器。
     *
     * @param properties   properties参数
     * @param cookiePolicy cookie策略参数
     * @param cookieWriter cookieWriter参数
     */
    public BffSessionCookieService(BffProperties properties, BffCookiePolicy cookiePolicy,
                                   BffCookieWriter cookieWriter) {
        Objects.requireNonNull(properties, "properties must not be null");
        String cookieName = StringUtils.defaultIfBlank(properties.getCookieName(), DEFAULT_COOKIE_NAME);
        boolean secure = properties.isCookieSecure();
        if (cookieName.startsWith("__Host-") && !secure) {
            throw new IllegalArgumentException("__Host- BFF cookies must be Secure");
        }
        this.cookiePolicy = cookiePolicy == null
                ? new BffCookiePolicy(cookieName, "/", null, properties.getSessionTtl(),
                secure, true, "Lax")
                : cookiePolicy;
        this.cookieWriter = cookieWriter == null ? new BffCookieWriter() : cookieWriter;
        if (!cookieName.equals(this.cookiePolicy.name())) {
            throw new IllegalArgumentException("Apollo and SparkIAM BFF cookie names must match");
        }
        if (secure != this.cookiePolicy.secure()) {
            throw new IllegalArgumentException("Apollo and SparkIAM BFF cookie Secure flags must match");
        }
    }

    /**
     * 读取会话ID。
     *
     * @param request 请求参数
     * @return 查询结果，可能为空
     */
    public Optional<String> readSessionId(HttpServletRequest request) {
        if (request == null) {
            return Optional.empty();
        }
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (Cookie cookie : cookies) {
            if (cookiePolicy.name().equals(cookie.getName())) {
                String value = cookie.getValue();
                if (StringUtils.isNotBlank(value)) {
                    return Optional.of(value);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * 写入。
     *
     * @param response  响应参数
     * @param sessionId 会话ID
     * @param expiresAt 过期时间参数
     */
    public void write(HttpServletResponse response, String sessionId, Instant expiresAt) {
        if (response == null || StringUtils.isBlank(sessionId)) {
            return;
        }
        cookieWriter.write(response, policyFor(expiresAt).toCookie(sessionId));
    }

    /**
     * 清理。
     *
     * @param response 响应参数
     */
    public void clear(HttpServletResponse response) {
        if (response == null) {
            return;
        }
        cookieWriter.write(response, policyFor(Instant.now()).toCookie(""));
    }

    String cookieName() {
        return cookiePolicy.name();
    }

    private BffCookiePolicy policyFor(Instant expiresAt) {
        Instant boundary = expiresAt == null ? Instant.now() : expiresAt;
        Duration maxAge = Duration.between(Instant.now(), boundary);
        if (maxAge.isNegative()) {
            maxAge = Duration.ZERO;
        }
        return new BffCookiePolicy(cookiePolicy.name(), cookiePolicy.path(), cookiePolicy.domain(),
                maxAge, cookiePolicy.secure(), cookiePolicy.httpOnly(), cookiePolicy.sameSite());
    }
}
