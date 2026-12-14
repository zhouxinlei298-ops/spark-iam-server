package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.iam.core.exception.DefaultIamFailureClassifier;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.response.IamResponseHeaders;
import com.github.sparkzxl.iam.core.response.contract.IamErrorStatusPolicy;
import com.github.sparkzxl.iam.core.response.contract.IamResponsePolicies;
import com.github.sparkzxl.iam.core.response.render.IamResponseSnapshots;
import com.github.sparkzxl.iam.core.response.render.ProtocolResponseBodyBuilder;
import com.github.sparkzxl.iam.core.util.JsonUtils;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import com.github.sparkzxl.iam.spring.web.failure.IamFailureEventPublisher;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureRenderer;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureRendererContract;
import com.github.sparkzxl.iam.spring.web.response.IamResponseWriter;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import com.github.sparkzxl.oauth.bootstrap.config.ApolloProtocolFailureRenderingConfiguration;
import com.github.sparkzxl.oauth.bootstrap.support.advice.AuthorizationInteractionExceptionAdvice;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.AuthorizationInteractionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 授权交互异常Advice测试。
 *
 * @author zhouxinlei
 * @since 2026-08-07
 */
class AuthorizationInteractionExceptionAdviceTest {

    private AuthorizationInteractionExceptionAdvice advice;
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        IamResponsePolicies policies = new IamResponsePolicies(
                new ApolloProtocolFailureRenderingConfiguration().apolloProtocolErrorCatalog(),
                IamErrorStatusPolicy.standard(),
                null);
        IamProtocolFailureRenderer renderer = new IamProtocolFailureRenderer(
                new DefaultIamFailureClassifier(),
                policies,
                IamFailureEventPublisher.noOp());
        advice = new AuthorizationInteractionExceptionAdvice(renderer, new IamResponseWriter());
        request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/oauth/interactions/login");
        when(request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE)).thenReturn(null);
        when(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE)).thenReturn(null);
    }

    @Test
    void interactionExceptionIsWrittenByUnifiedRenderer() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        advice.handle(AuthorizationInteractionException.invalidCredentials(), request, response);

        assertEquals(400, response.getStatus());
        String body = response.getContentAsString();
        assertTrue(body.contains("\"error\":\"invalid_grant\""));
        assertTrue(body.contains("\"iam_error_code\":\"invalid_credentials\""));
        assertEquals("no-store", response.getHeaderValue("Cache-Control"));
    }

    @Test
    void splitInteractionFactoriesPreserveDiagnosticErrorCodeAfterStandardCollapse() throws Exception {
        AuthorizationInteractionException[] failures = {
                AuthorizationInteractionException.interactionExpiredOrConsumed(),
                AuthorizationInteractionException.identityUnresolved(
                        new UserIdentityNotFoundException(
                                UserIdentityNotFoundException.Reason.USER_NOT_FOUND).getMessage()),
                AuthorizationInteractionException.socialProviderNotFound(),
        };
        String[] diagnosticCodes = {
                "invalid_interaction", "identity_unresolved", "social_provider_not_found",
        };

        for (int i = 0; i < failures.length; i++) {
            MockHttpServletResponse response = new MockHttpServletResponse();

            advice.handle(failures[i], request, response);

            assertEquals(400, response.getStatus(),
                    failures[i].code() + ":" + response.getContentAsString());
            String body = response.getContentAsString();
            assertTrue(body.contains("\"error\":\"invalid_request\"")
                    || body.contains("\"error\":\"invalid_grant\""));
            assertTrue(body.contains("\"iam_error_code\":\"" + diagnosticCodes[i] + "\""),
                    body);
        }
    }

    @Test
    void unknownExceptionResolvesToServerError() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        advice.handle(new RuntimeException("unexpected boom"), request, response);

        assertEquals(500, response.getStatus());
        Map<String, Object> body = JsonUtils.parseMap(response.getContentAsString());
        assertEquals("server_error", body.get("error"));
        assertFalse(body.containsKey("iam_error_code"));
    }

    @Test
    void authorizationServerExceptionResolvesCode() throws Exception {
        com.github.sparkzxl.iam.server.error.AuthorizationServerException exception =
                new com.github.sparkzxl.iam.server.error.AuthorizationServerException(
                        OAuth2ErrorCodes.ACCESS_DENIED, "denied");
        MockHttpServletResponse response = new MockHttpServletResponse();

        advice.handle(exception, request, response);

        assertEquals(400, response.getStatus());
        String body = response.getContentAsString();
        assertTrue(body.contains("\"error\":\"unauthorized_client\""));
        assertTrue(body.contains("\"iam_error_code\":\"access_denied\""));
    }

    @Test
    void illegalArgumentUsesTheServerErrorFallbackWithoutInventingAProtocolCode() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        advice.handle(new IllegalArgumentException("bad input"), request, response);

        assertEquals(500, response.getStatus());
        Map<String, Object> body = JsonUtils.parseMap(response.getContentAsString());
        assertEquals("server_error", body.get("error"));
        assertFalse(body.containsKey("iam_error_code"));
    }

    @Test
    void firstFailureRendersOnceAndMarksTheReportedAttribute() throws Exception {
        // 048 §113：首次失败正常渲染，且渲染前登记已上报标记（供 Boundary Filter 幂等判定）
        IamProtocolFailureRendererContract renderer = mock(IamProtocolFailureRendererContract.class);
        when(renderer.render(any(), any())).thenReturn(reportedFailureResponse());
        AuthorizationInteractionExceptionAdvice guarded =
                new AuthorizationInteractionExceptionAdvice(renderer, new IamResponseWriter());
        MockHttpServletResponse response = new MockHttpServletResponse();

        guarded.handle(AuthorizationInteractionException.invalidCredentials(), request, response);

        verify(renderer, times(1)).render(any(), any());
        verify(request).setAttribute(eq(IamProtocolFailureRenderer.REPORTED_REQUEST_ATTRIBUTE),
                eq(Boolean.TRUE));
        assertEquals(400, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"error\":\"invalid_grant\""));
    }

    @Test
    void alreadyReportedReentryDoesNotRenderAgain() throws Exception {
        // 048 §113：请求属性已上报（上游已渲染）时再入 Advice 不重复渲染（重复日志/事件消除）
        when(request.getAttribute(IamProtocolFailureRenderer.REPORTED_REQUEST_ATTRIBUTE))
                .thenReturn(Boolean.TRUE);
        IamProtocolFailureRendererContract renderer = mock(IamProtocolFailureRendererContract.class);
        AuthorizationInteractionExceptionAdvice guarded =
                new AuthorizationInteractionExceptionAdvice(renderer, new IamResponseWriter());
        MockHttpServletResponse response = new MockHttpServletResponse();

        guarded.handle(AuthorizationInteractionException.invalidCredentials(), request, response);

        verify(renderer, never()).render(any(), any());
        assertEquals("", response.getContentAsString());
    }

    @Test
    void committedResponseIsNotWrittenAgain() throws Exception {
        // 048 §113：响应已提交后无法重写，Advice 直接返回，不再渲染写出
        IamProtocolFailureRendererContract renderer = mock(IamProtocolFailureRendererContract.class);
        AuthorizationInteractionExceptionAdvice guarded =
                new AuthorizationInteractionExceptionAdvice(renderer, new IamResponseWriter());
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setCommitted(true);

        guarded.handle(AuthorizationInteractionException.invalidCredentials(), request, response);

        verify(renderer, never()).render(any(), any());
        assertEquals("", response.getContentAsString());
    }

    private IamResponse reportedFailureResponse() {
        IamResponsePolicies policies = new IamResponsePolicies(
                new ApolloProtocolFailureRenderingConfiguration().apolloProtocolErrorCatalog(),
                IamErrorStatusPolicy.standard(),
                null);
        return IamResponseSnapshots.error(400, IamResponseHeaders.builder().build(),
                ProtocolResponseBodyBuilder.protocolError(
                        policies.errorCatalog().descriptor(OAuth2ErrorCodes.INVALID_GRANT)).build());
    }
}
