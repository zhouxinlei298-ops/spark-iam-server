package com.github.sparkzxl.oauth.bff.interfaces.controller;

import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.bff.application.service.BffSessionSecurityApplicationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * BFF 会话管理接口
 *
 * <p>认证、CSRF 与会话属性由 {@code SparkWebBffAuthenticationFilter} 统一强制；
 * 查询与撤销经主体二级索引限定在调用者本人名下，非幂等请求要求 X-CSRF-Token。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@RestController
@RequestMapping("/bff/security")
@ConditionalOnProperty(prefix = "spark-iam.bff", name = "enabled", havingValue = "true")
public class BffSecurityController {

    private final BffSessionSecurityApplicationService sessionSecurityService;

    /**
     * BffSecurityController构造器。
     *
     * @param sessionSecurityService 会话安全服务，提供会话查询与撤销
     */
    public BffSecurityController(BffSessionSecurityApplicationService sessionSecurityService) {
        this.sessionSecurityService = sessionSecurityService;
    }

    /**
     * 查询当前用户的活跃 BFF 会话列表
     *
     * @param request 当前请求（携带认证过滤器写入的会话属性）
     * @return 当前会话句柄与会话视图列表
     */
    @GetMapping("/sessions")
    public ResponseEntity<Map<String, Object>> sessions(HttpServletRequest request) {
        return sessionSecurityService.listSessions(request);
    }

    /**
     * 撤销当前用户的全部其他 BFF 会话
     *
     * @param request 当前请求（发起命令的会话不会被撤销）
     * @return 实际撤销的会话数量
     */
    @DeleteMapping("/sessions/others")
    public ResponseEntity<Map<String, Object>> revokeOtherSessions(HttpServletRequest request) {
        return sessionSecurityService.revokeOtherSessions(request);
    }

    /**
     * 按 publicHandle 撤销当前用户的一个 BFF 会话
     *
     * @param publicHandle 会话管理视图下发的不透明句柄
     * @param request      当前请求
     * @param response     用于撤销当前会话时清除 Cookie
     * @return 成功返回 204，句柄不存在或不属于当前主体返回 404
     */
    @DeleteMapping("/sessions/{publicHandle}")
    public ResponseEntity<Void> revokeSession(@PathVariable String publicHandle,
                                              HttpServletRequest request,
                                              HttpServletResponse response) {
        return sessionSecurityService.revokeSession(request, response, publicHandle);
    }
}
