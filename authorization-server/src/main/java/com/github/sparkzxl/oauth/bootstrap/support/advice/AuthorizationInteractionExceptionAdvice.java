package com.github.sparkzxl.oauth.bootstrap.support.advice;

import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureRendererContract;
import com.github.sparkzxl.iam.spring.web.failure.IamWebFailureContext;
import com.github.sparkzxl.iam.spring.web.failure.IamWebResponseContract;
import com.github.sparkzxl.iam.spring.web.response.IamResponseWriter;
import com.github.sparkzxl.iam.spring.web.server.context.AuthorizationServerCorrelationFilter;
import java.io.IOException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.iam.authorization.interfaces.AuthorizationInteractionController;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;


/**
 * <p>
 * 授权交互端点的第一批窄范围 Advice。
 * </p>
 *
 * <p>使用 {@code assignableTypes = AuthorizationInteractionController.class} 精确限定，
 * 以最高优先级拦截该 Controller 的所有异常，委托 {@link IamProtocolFailureRendererContract} 按
 * {@link IamWebResponseContract#INTERACTION} 契约统一处理。这确保 {@code GlobalExceptionHandler}
 * 不会抢先以 Apollo {@code R} 包装交互错误。</p>
 *
 * <p>第一批不依赖 {@code @IamMvcEndpointContract} 注解；验证稳定后再迁移到框架
 * {@code IamMvcFailureAdvice}。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-07 18:00:00
 */
@RestControllerAdvice(assignableTypes = AuthorizationInteractionController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuthorizationInteractionExceptionAdvice {

    private final IamProtocolFailureRendererContract failureRenderer;
    private final IamResponseWriter responseWriter;

    /**
     * AuthorizationInteractionExceptionAdvice构造器。
     *
     * @param failureRenderer 失败Renderer参数
     * @param responseWriter  响应Writer参数
     */
    public AuthorizationInteractionExceptionAdvice(IamProtocolFailureRendererContract failureRenderer,
                                                   IamResponseWriter responseWriter) {
        if (failureRenderer == null || responseWriter == null) {
            throw new IllegalArgumentException("failure renderer and response writer must not be null");
        }
        this.failureRenderer = failureRenderer;
        this.responseWriter = responseWriter;
    }

    /**
     * 处理。
     *
     * @param failure  失败参数
     * @param request  请求参数
     * @param response 响应参数
     */
    @ExceptionHandler(Exception.class)
    public void handle(Exception failure, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        IamWebFailureContext context = buildContext(request);
        IamResponse protocolResponse = failureRenderer.render(failure, context);
        responseWriter.write(response, protocolResponse);
    }

    private IamWebFailureContext buildContext(HttpServletRequest request) {
        String operation = "interaction";
        Object pattern = null;
        if (request != null) {
            Object handler = request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE);
            if (handler instanceof HandlerMethod) {
                HandlerMethod method = (HandlerMethod) handler;
                operation = method.getBeanType().getSimpleName() + "#" + method.getMethod().getName();
            }
            pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        }
        String correlationId = null;
        if (request != null) {
            Object correlation = request.getAttribute(AuthorizationServerCorrelationFilter.REQUEST_ATTRIBUTE);
            correlationId = correlation instanceof String ? (String) correlation : null;
        }
        String method = request != null ? request.getMethod() : null;
        String route = pattern == null
                ? (request != null ? request.getRequestURI() : null)
                : String.valueOf(pattern);
        return new IamWebFailureContext(correlationId, operation, method, route,
                IamWebResponseContract.INTERACTION);
    }
}
