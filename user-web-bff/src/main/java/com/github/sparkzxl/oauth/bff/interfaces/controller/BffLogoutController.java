package com.github.sparkzxl.oauth.bff.interfaces.controller;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ParameterNames;

import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.bff.application.service.BffLogoutApplicationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 管理端 OIDC 退出发起与公开回调入口
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @see BffController
 * @see BffLogoutApplicationService
 * @since 2026-10-09
 */
@RestController
@RequestMapping("/bff")
@ConditionalOnProperty(prefix = "spark-iam.bff", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class BffLogoutController {

    private final BffLogoutApplicationService bffLogoutApplicationService;

    /**
     * 发起本地及认证中心退出，要求 BFF 会话和 CSRF 校验。
     *
     * @param request  已通过 BFF Filter 的退出请求
     * @param response 承载登录 Cookie 清理和回调 Cookie 的响应
     * @return 供浏览器顶层导航的受管退出地址
     */
    @PostMapping("/logout-oidc")
    public ResponseEntity<Map<String, String>> initiate(HttpServletRequest request, HttpServletResponse response) {
        return bffLogoutApplicationService.initiate(request, response);
    }

    /**
     * 处理独立于已删除登录会话的公开退出回调。
     *
     * @param state    原退出事务状态
     * @param request  携带回调浏览器绑定 Cookie 的请求
     * @param response 承载回调 Cookie 清理的响应
     * @return 固定公开退出页的重定向
     */
    @GetMapping("/logout-callback")
    public ResponseEntity<Void> callback(@RequestParam(name = OAuth2ParameterNames.STATE, required = false) String state,
                                         HttpServletRequest request, HttpServletResponse response) {
        return bffLogoutApplicationService.callback(state, request, response);
    }
}
