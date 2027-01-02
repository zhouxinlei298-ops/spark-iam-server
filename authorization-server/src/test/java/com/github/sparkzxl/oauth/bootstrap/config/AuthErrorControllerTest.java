package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.exception.IamFailureClassifiers;
import com.github.sparkzxl.iam.core.response.contract.IamResponsePolicies;
import com.github.sparkzxl.iam.core.util.JsonUtils;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureBoundary;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureBoundaryContract;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureRenderer;
import com.github.sparkzxl.iam.spring.web.failure.ProtocolEndpointFailureContextResolver;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerEndpointSettings;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.util.WebUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthErrorControllerTest {

    @Test
    @SuppressWarnings("unchecked")
    void rendersOriginalProtocolFailureBeforeFallbackExceptionDispatch() throws Throwable {
        ObjectProvider<IamProtocolFailureBoundaryContract> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(boundary());
        AuthErrorController controller = new AuthErrorController(provider);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/error");
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.setAttribute(WebUtils.ERROR_REQUEST_URI_ATTRIBUTE, "/oauth/token");
        request.setAttribute(WebUtils.ERROR_EXCEPTION_ATTRIBUTE,
                new IllegalStateException("redis unavailable"));

        controller.handleError(request, response);

        Map<String, Object> body = JsonUtils.parseMap(response.getContentAsString());
        assertEquals(500, response.getStatus());
        assertEquals("server_error", body.get("error"));
        assertFalse(body.containsKey("success"));
        assertFalse(body.containsKey("errorCode"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void keepsNonProtocolErrorOnTheExistingFallbackPath() {
        ObjectProvider<IamProtocolFailureBoundaryContract> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(boundary());
        AuthErrorController controller = new AuthErrorController(provider);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/error");
        request.setAttribute(WebUtils.ERROR_REQUEST_URI_ATTRIBUTE, "/admin/user");
        IllegalStateException failure = new IllegalStateException("database unavailable");
        request.setAttribute(WebUtils.ERROR_EXCEPTION_ATTRIBUTE, failure);

        assertThrows(IllegalStateException.class,
                () -> controller.handleError(request, new MockHttpServletResponse()));
    }

    @Test
    void propagatesAllJavaErrorsWithoutProtocolRendering() throws Exception {
        ObjectProvider<IamProtocolFailureBoundaryContract> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(boundary());
        AuthErrorController controller = new AuthErrorController(provider);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/error");
        request.setAttribute(WebUtils.ERROR_REQUEST_URI_ATTRIBUTE, "/oauth/token");
        request.setAttribute(WebUtils.ERROR_EXCEPTION_ATTRIBUTE, new LinkageError("class missing"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThrows(LinkageError.class, () -> controller.handleError(request, response));
        assertEquals("", response.getContentAsString());
    }

    private static IamProtocolFailureBoundaryContract boundary() {
        return new IamProtocolFailureBoundary(
                new IamProtocolFailureRenderer(
                        IamFailureClassifiers.standard(), IamResponsePolicies.standard(), null),
                new ProtocolEndpointFailureContextResolver(AuthorizationServerEndpointSettings.defaults()));
    }
}
