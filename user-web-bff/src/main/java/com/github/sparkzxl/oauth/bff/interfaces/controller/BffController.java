package com.github.sparkzxl.oauth.bff.interfaces.controller;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ParameterNames;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.bff.application.service.BffService;
import com.github.sparkzxl.oauth.bff.application.model.TenantContextDTO;
import com.github.sparkzxl.oauth.bff.domain.policy.BffPromptPolicy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * BFF控制器。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@RestController
@RequestMapping("/bff")
@ConditionalOnProperty(prefix = "spark-iam.bff", name = "enabled", havingValue = "true")
public class BffController {

    private final BffService bffService;

    /**
     * BffController构造器。
     *
     * @param bffService BFF 会话与登录服务
     */
    public BffController(BffService bffService) {
        this.bffService = bffService;
    }

    /**
     * 登录。
     *
     * <p>只接受 {@code prompt=login} 与 {@code prompt=consent}（白名单），其余取值按 400 fail-closed，
     * 两者复用同一条受控登录事务；判据见 {@link BffPromptPolicy}。</p>
     *
     * @param returnPath 登录完成后跳转的前端路径，可为空
     * @param prompt     授权提示，仅接受 login 或 consent
     * @return 302 重定向到授权端点；prompt 不合法时返回 400
     */
    @GetMapping("/login")
    public ResponseEntity<Void> login(@RequestParam(name = "return_path", required = false) String returnPath,
                                      @RequestParam(name = OAuth2ParameterNames.PROMPT, required = false) String prompt) {
        if (!BffPromptPolicy.supports(prompt)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).cacheControl(CacheControl.noStore()).build();
        }
        return bffService.login(returnPath, prompt);
    }

    /**
     * 回调。
     *
     * @param code             授权码
     * @param state            登录事务 state，用于找回登录上下文
     * @param error            授权服务器返回的错误码，成功时为空
     * @param errorDescription 错误描述，成功时为空
     * @param request          当前请求
     * @param response         当前响应，用于写入回调 Cookie
     * @return 302 重定向回前端；失败时重定向到失败页
     */
    @GetMapping("/callback")
    public ResponseEntity<Void> callback(@RequestParam(name = OAuth2ParameterNames.CODE, required = false) String code,
                                         @RequestParam(name = OAuth2ParameterNames.STATE, required = false) String state,
                                         @RequestParam(name = OAuth2ParameterNames.ERROR, required = false) String error,
                                         @RequestParam(name = OAuth2ParameterNames.ERROR_DESCRIPTION, required = false)
                                         String errorDescription,
                                         HttpServletRequest request,
                                         HttpServletResponse response) {
        return bffService.callback(code, state, error, errorDescription, request, response);
    }

    /**
     * 会话。
     *
     * @param request  当前请求，从中读取会话属性
     * @param response 当前响应，会话失效时用于清理 Cookie
     * @return 会话信息；未登录时返回 401
     */
    @GetMapping("/session")
    public ResponseEntity<?> session(HttpServletRequest request, HttpServletResponse response) {
        return bffService.session(request, response);
    }

    /**
     * 获取上下文租户。
     *
     * @param request 当前请求，从中读取会话属性
     * @return 当前会话所属的租户信息
     */
    @GetMapping("/context-tenant")
    public ResponseEntity<?> getContextTenant(HttpServletRequest request) {
        return bffService.getContextTenant(request);
    }

    /**
     * 租户上下文。
     *
     * @param request        目标租户
     * @param servletRequest 当前请求
     * @return 204 无内容；不允许切换时返回 400
     */
    @PostMapping("/change-tenant")
    public ResponseEntity<Void> tenantContext(@RequestBody TenantContextDTO request,
                                              HttpServletRequest servletRequest) {
        return bffService.tenantContext(request == null ? null : request.getTenantId(), servletRequest);
    }
}
