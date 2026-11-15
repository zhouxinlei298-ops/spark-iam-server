package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureBoundaryContract;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureRenderer;
import com.github.sparkzxl.iam.spring.web.failure.IamWebLocales;
import com.github.sparkzxl.iam.spring.web.response.IamResponseWriter;
import com.github.sparkzxl.iam.spring.web.server.context.AuthorizationServerCorrelationFilter;
import java.io.IOException;
import java.util.Locale;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.util.WebUtils;

/**
 * 认证错误控制器。
 *
 * <p>这里是全部 Advice/Filter 之后的最后一道网：协议路径交由失败边界渲染（渲染器自带
 * ERROR 日志），其余异常必须在本类记录堆栈后再交还容器，避免逃逸异常在应用日志中完全不可见。</p>
 *
 * @author zhouxinlei
 * @since 2023-04-05 10:57:40
 */
@Slf4j
@Controller
public class AuthErrorController implements ErrorController {

    private final ObjectProvider<IamProtocolFailureBoundaryContract> failureBoundaryProvider;
    private final IamResponseWriter responseWriter;

    /**
     * 创建认证错误控制器。
     *
     * @param failureBoundaryProvider 协议失败边界；SparkIAM 未启用时可为空
     */
    public AuthErrorController(ObjectProvider<IamProtocolFailureBoundaryContract> failureBoundaryProvider) {
        this.failureBoundaryProvider = failureBoundaryProvider;
        this.responseWriter = new IamResponseWriter();
    }

    /**
     * 处理错误。
     *
     * @param request 请求参数
     * @param response 响应参数
     * @throws Throwable 非协议路径或协议边界不可用时继续传播原异常
     * @throws IOException 协议响应写出失败时抛出
     */
    @RequestMapping("/error")
    public void handleError(HttpServletRequest request, HttpServletResponse response) throws Throwable {
        Object error = request.getAttribute(WebUtils.ERROR_EXCEPTION_ATTRIBUTE);
        if (!(error instanceof Throwable)) {
            // 无错误派发属性的直访（如探活请求 GET /error）：按 200 空响应处理，不记日志。
            return;
        }
        if (!(error instanceof Exception)) {
            log.error("IAM error dispatch non-exception throwable | path={} correlationId={} type={}",
                    errorPath(request), correlationId(request), error.getClass().getName(), error);
            throw (Throwable) error;
        }
        IamProtocolFailureBoundaryContract failureBoundary = failureBoundaryProvider.getIfAvailable();
        if (failureBoundary != null && !response.isCommitted()
                && !Boolean.TRUE.equals(request.getAttribute(
                IamProtocolFailureRenderer.REPORTED_REQUEST_ATTRIBUTE))) {
            Object requestUri = request.getAttribute(WebUtils.ERROR_REQUEST_URI_ATTRIBUTE);
            String path = requestUri instanceof String ? (String) requestUri : request.getRequestURI();
            IamResponse protocolResponse = failureBoundary.handle(
                    (Exception) error, withoutContextPath(path, request.getContextPath()),
                    request.getMethod(), correlationId(request), locale(request));
            if (protocolResponse != null) {
                request.setAttribute(IamProtocolFailureRenderer.REPORTED_REQUEST_ATTRIBUTE, Boolean.TRUE);
                responseWriter.write(response, protocolResponse);
                return;
            }
        }
        // 协议边界未接管（非协议路径、响应已提交或边界不可用）：本条日志是该异常
        // 唯一携带应用上下文与堆栈的落点，交还容器后只剩无结构的容器日志。
        log.error("IAM error dispatch escaped protocol boundary | path={} method={} correlationId={} type={}",
                errorPath(request), request.getMethod(), correlationId(request),
                error.getClass().getName(), error);
        throw (Exception) error;
    }

    private static String errorPath(HttpServletRequest request) {
        Object requestUri = request.getAttribute(WebUtils.ERROR_REQUEST_URI_ATTRIBUTE);
        return requestUri instanceof String ? (String) requestUri : request.getRequestURI();
    }

    private static String withoutContextPath(String requestUri, String contextPath) {
        if (requestUri == null) {
            return "";
        }
        if (contextPath != null && !contextPath.isEmpty() && requestUri.startsWith(contextPath)) {
            return requestUri.substring(contextPath.length());
        }
        return requestUri;
    }

    private static String correlationId(HttpServletRequest request) {
        Object correlation = request.getAttribute(AuthorizationServerCorrelationFilter.REQUEST_ATTRIBUTE);
        return correlation instanceof String ? (String) correlation : null;
    }

    private static Locale locale(HttpServletRequest request) {
        return IamWebLocales.preferred(request.getHeader(IamWebLocales.contentLanguageName()),
                request.getHeader(IamWebLocales.headerName()));
    }
}
