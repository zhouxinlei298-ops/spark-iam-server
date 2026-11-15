package com.github.sparkzxl.oauth.bff.infrastructure.security;

import java.time.Instant;
import java.util.Optional;
import javax.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BFF会话Cookie服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
class BffSessionCookieServiceTest {

    private BffProperties properties() {
        BffProperties properties = new BffProperties();
        properties.setEnabled(true);
        return properties;
    }

    @Test
    void writesHostPrefixedCookieWithSecureHttpOnlyAndNoDomain() {
        BffProperties properties = properties();
        BffSessionCookieService service = new BffSessionCookieService(properties, null, null);
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.write(response, "bff-session-id", Instant.now().plusSeconds(60));

        String header = response.getHeader("Set-Cookie");
        assertNotNull(header);
        assertEquals("__Host-apollo-bff", service.cookieName());
        assertTrue(header.startsWith("__Host-apollo-bff=bff-session-id;"), header);
        assertTrue(header.contains("; Path=/"), header);
        assertTrue(header.contains("; Secure"), header);
        assertTrue(header.contains("; HttpOnly"), header);
        assertTrue(header.contains("; SameSite=Lax"), header);
        assertFalse(header.contains("Domain"), "host-prefixed cookie must not carry a Domain attribute");
    }

    @Test
    void readsBackTheSessionIdFromTheBffCookie() {
        BffSessionCookieService service = new BffSessionCookieService(properties(), null, null);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("__Host-apollo-bff", "bff-session-id"));

        Optional<String> sessionId = service.readSessionId(request);

        assertTrue(sessionId.isPresent());
        assertEquals("bff-session-id", sessionId.get());
    }

    @Test
    void ignoresTheSsoCookieWhenReadingTheBffSessionId() {
        BffSessionCookieService service = new BffSessionCookieService(properties(), null, null);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("SPARK_IAM_SSO", "sso-session-id"));

        Optional<String> sessionId = service.readSessionId(request);

        assertFalse(sessionId.isPresent());
    }

    @Test
    void clearEmitsAnExpiredCookie() {
        BffSessionCookieService service = new BffSessionCookieService(properties(), null, null);
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.clear(response);

        String header = response.getHeader("Set-Cookie");
        assertNotNull(header);
        assertTrue(header.startsWith("__Host-apollo-bff=;"), header);
        assertTrue(header.contains("; Max-Age=0"), header);
    }

    @Test
    void localCookieNameDropsTheHostPrefixAndKeepsConfiguredSecureFlag() {
        BffProperties properties = properties();
        properties.setCookieName("APOLLO_USER_WEB_BFF_LOCAL");
        properties.setCookieSecure(false);
        BffSessionCookieService service = new BffSessionCookieService(properties, null, null);
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.write(response, "local-id", Instant.now().plusSeconds(60));

        String header = response.getHeader("Set-Cookie");
        assertTrue(header.startsWith("APOLLO_USER_WEB_BFF_LOCAL=local-id;"), header);
        assertFalse(header.contains("; Secure"), header);
    }
}
