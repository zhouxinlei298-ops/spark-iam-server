package org.apollo.oauth.bootstrap.config;

import javax.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * 认证错误控制器。
 *
 * @author zhouxinlei
 * @since 2023-04-05 10:57:40
 */
@Controller
public class AuthErrorController implements ErrorController {

    /**
     * 处理错误。
     *
     * @param request 请求参数
     */
    @RequestMapping("/error")
    public void handleError(HttpServletRequest request) throws Throwable {
        if (request.getAttribute("javax.servlet.error.exception") != null) {
            throw (Throwable) request.getAttribute("javax.servlet.error.exception");
        }
    }
}
