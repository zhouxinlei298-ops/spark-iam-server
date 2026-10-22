package org.apollo.oauth.bootstrap.config;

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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.util.WebUtils;

/**
 * 认证错误控制器。
 *
 * @author zhouxinlei
 * @since 2023-04-05 10:57:40
 */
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
            return;
        }
        if (error instanceof Error) {
            throw (Error) error;
        }
        if (!(error instanceof Exception)) {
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
        throw (Throwable) error;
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
