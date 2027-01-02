package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.exception.IamFailureClassifiers;
import com.github.sparkzxl.iam.core.response.contract.IamResponsePolicies;
import com.github.sparkzxl.iam.core.util.JsonUtils;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureBoundary;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureBoundaryFilter;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureRenderer;
import com.github.sparkzxl.iam.spring.web.failure.ProtocolEndpointFailureContextResolver;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerEndpointSettings;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OAuthMiddlewareFailureContractTest {

    @Test
    void redisFailureOnTokenEndpointReturnsProtocolServerError() throws Exception {
        assertServerError("POST", "/oauth/token",
                new RedisConnectionFailureException("redis unavailable"));
    }

    @Test
    void databaseFailureOnTokenEndpointReturnsProtocolServerError() throws Exception {
        assertServerError("POST", "/oauth/token",
                new DataAccessResourceFailureException("database unavailable"));
    }

    @Test
    void redisFailureBeforeMvcReturnsProtocolServerError() throws Exception {
        assertServerError("GET", "/oauth/authorize",
                new RedisConnectionFailureException("session store unavailable"));
    }

    @Test
    void nonOAuthDatabaseFailureKeepsPlatformBoundaryHandling() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/user");
        MockHttpServletResponse response = new MockHttpServletResponse();
        DataAccessResourceFailureException failure =
                new DataAccessResourceFailureException("database unavailable");

        DataAccessResourceFailureException actual = assertThrows(
                DataAccessResourceFailureException.class,
                () -> filter().doFilter(request, response,
                        (servletRequest, servletResponse) -> {
                            throw failure;
                        }));

        assertEquals(failure, actual);
        assertEquals("", response.getContentAsString());
    }

    @Test
    void committedResponseIsNeverRewritten() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/oauth/token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        RedisConnectionFailureException failure =
                new RedisConnectionFailureException("redis unavailable");

        RedisConnectionFailureException actual = assertThrows(
                RedisConnectionFailureException.class,
                () -> filter().doFilter(request, response,
                        (servletRequest, servletResponse) -> {
                            servletResponse.getWriter().write("partial");
                            servletResponse.flushBuffer();
                            throw failure;
                        }));

        assertEquals(failure, actual);
        assertTrue(response.isCommitted());
    }

    private static void assertServerError(String method, String path, RuntimeException failure)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter().doFilter(request, response,
                (servletRequest, servletResponse) -> {
                    throw failure;
                });

        Map<String, Object> body = JsonUtils.parseMap(response.getContentAsString());
        assertEquals(500, response.getStatus());
        assertEquals("server_error", body.get("error"));
        assertFalse(body.containsKey("success"));
        assertFalse(body.containsKey("errorCode"));
        assertFalse(String.valueOf(body.get("error_description")).contains("unavailable"));
    }

    private static IamProtocolFailureBoundaryFilter filter() {
        IamProtocolFailureRenderer renderer = new IamProtocolFailureRenderer(
                IamFailureClassifiers.standard(), IamResponsePolicies.standard(), null);
        ProtocolEndpointFailureContextResolver resolver =
                new ProtocolEndpointFailureContextResolver(
                        AuthorizationServerEndpointSettings.defaults());
        return new IamProtocolFailureBoundaryFilter(
                new IamProtocolFailureBoundary(renderer, resolver));
    }
}
