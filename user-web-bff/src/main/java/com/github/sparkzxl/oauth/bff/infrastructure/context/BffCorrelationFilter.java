package com.github.sparkzxl.oauth.bff.infrastructure.context;

import com.github.sparkzxl.iam.core.observability.CorrelationContext;
import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.http.HttpServletResponse;

/**
 * BFFCorrelation过滤器。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
public final class BffCorrelationFilter implements Filter {

    /**
     * 名称
     */
    public static final String HEADER_NAME = "X-Correlation-ID";

    /**
     * 属性
     */
    public static final String REQUEST_ATTRIBUTE = BffCorrelationFilter.class.getName() + ".correlationId";

    private static final int MAX_LENGTH = 128;
    private static final Pattern SAFE_VALUE = Pattern.compile("[A-Za-z0-9._-]{1," + MAX_LENGTH + "}");

    /**
     * {@inheritDoc}
     */
    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse,
                         FilterChain chain) throws IOException, ServletException {
        if (!(servletRequest instanceof HttpServletRequest)
                || !(servletResponse instanceof HttpServletResponse)) {
            chain.doFilter(servletRequest, servletResponse);
            return;
        }
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;
        String correlationId = correlationId(request.getHeader(HEADER_NAME));
        CorrelationRequest wrappedRequest = new CorrelationRequest(request, correlationId);
        wrappedRequest.setAttribute(REQUEST_ATTRIBUTE, correlationId);
        response.setHeader(HEADER_NAME, correlationId);
        CorrelationContext.set(correlationId);
        try {
            chain.doFilter(wrappedRequest, response);
        } finally {
            CorrelationContext.clear();
        }
    }

    private String correlationId(String supplied) {
        return supplied != null && SAFE_VALUE.matcher(supplied).matches()
                ? supplied : UUID.randomUUID().toString();
    }

    /**
     * Correlation请求参数。
     *
     * @author zhouxinlei
     * @since 2026-08-17
     */
    private static final class CorrelationRequest extends HttpServletRequestWrapper {
        private final String correlationId;

        private CorrelationRequest(HttpServletRequest request, String correlationId) {
            super(request);
            this.correlationId = correlationId;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String getHeader(String name) {
            if (HEADER_NAME.equalsIgnoreCase(name)) {
                return correlationId;
            }
            return super.getHeader(name);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Enumeration<String> getHeaders(String name) {
            if (HEADER_NAME.equalsIgnoreCase(name)) {
                return Collections.enumeration(Collections.singletonList(correlationId));
            }
            return super.getHeaders(name);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Enumeration<String> getHeaderNames() {
            Set<String> names = new LinkedHashSet<>(Collections.list(super.getHeaderNames()));
            names.add(HEADER_NAME);
            return Collections.enumeration(names);
        }
    }
}
