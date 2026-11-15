package com.github.sparkzxl.oauth.bff.infrastructure.context;

import com.github.sparkzxl.iam.core.observability.CorrelationContext;
import java.util.concurrent.atomic.AtomicReference;
import javax.servlet.FilterChain;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * BFFCorrelation过滤器测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
class BffCorrelationFilterTest {

    @Test
    void acceptsASafeCorrelationHeaderAndExposesItDownstream() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/session");
        request.addHeader(BffCorrelationFilter.HEADER_NAME, "browser-correlation-001");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<ServletRequest> downstream = new AtomicReference<>();

        new BffCorrelationFilter().doFilter(request, response, capturingChain(downstream));

        assertEquals("browser-correlation-001", response.getHeader(BffCorrelationFilter.HEADER_NAME));
        assertEquals("browser-correlation-001",
                downstream.get().getAttribute(BffCorrelationFilter.REQUEST_ATTRIBUTE));
        assertEquals("browser-correlation-001",
                ((javax.servlet.http.HttpServletRequest) downstream.get()).getHeader(BffCorrelationFilter.HEADER_NAME));
        assertNull(CorrelationContext.current());
    }

    @Test
    void replacesAnUnsafeCorrelationHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/session");
        request.addHeader(BffCorrelationFilter.HEADER_NAME, "bad\r\nvalue");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<ServletRequest> downstream = new AtomicReference<>();

        new BffCorrelationFilter().doFilter(request, response, capturingChain(downstream));

        String correlationId = response.getHeader(BffCorrelationFilter.HEADER_NAME);
        assertNotNull(correlationId);
        assertNotEquals("bad\r\nvalue", correlationId);
        assertEquals(correlationId,
                downstream.get().getAttribute(BffCorrelationFilter.REQUEST_ATTRIBUTE));
        assertNull(CorrelationContext.current());
    }

    @Test
    void generatesACorrelationHeaderWhenTheBrowserDoesNotSupplyOne() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/change-tenant");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<ServletRequest> downstream = new AtomicReference<>();

        new BffCorrelationFilter().doFilter(request, response, capturingChain(downstream));

        String correlationId = response.getHeader(BffCorrelationFilter.HEADER_NAME);
        assertNotNull(correlationId);
        assertEquals(correlationId,
                ((javax.servlet.http.HttpServletRequest) downstream.get()).getHeader(BffCorrelationFilter.HEADER_NAME));
        assertNull(CorrelationContext.current());
    }

    @Test
    void exposesCorrelationToObservabilityAndClearsItAfterTheRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/session");
        request.addHeader(BffCorrelationFilter.HEADER_NAME, "event-correlation-001");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> eventCorrelation = new AtomicReference<>();

        new BffCorrelationFilter().doFilter(request, response, new FilterChain() {
            @Override
            public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse) {
                eventCorrelation.set(CorrelationContext.current());
            }
        });

        assertEquals("event-correlation-001", eventCorrelation.get());
        assertNull(CorrelationContext.current());
    }

    private FilterChain capturingChain(final AtomicReference<ServletRequest> downstream) {
        return new FilterChain() {
            @Override
            public void doFilter(ServletRequest request, ServletResponse response) {
                downstream.set(request);
            }
        };
    }
}
