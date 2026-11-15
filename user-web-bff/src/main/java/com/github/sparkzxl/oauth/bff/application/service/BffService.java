package com.github.sparkzxl.oauth.bff.application.service;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.bff.infrastructure.security.ApolloWebBffAuthenticationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

/**
 * BFF服务。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam.bff", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class BffService {

    private final BffAuthenticationApplicationService authenticationService;
    private final BffSessionApplicationService sessionService;
    private final TenantSwitchApplicationService tenantSwitchService;
    private final AdminApiProxyApplicationService adminApiProxyService;

    /**
     * 登录。
     *
     * @param returnPath returnPath参数
     * @param prompt     prompt参数
     * @return 处理结果
     */
    public ResponseEntity<Void> login(String returnPath, String prompt) {
        return authenticationService.login(returnPath, prompt);
    }

    /**
     * 回调。
     *
     * @param code             编码参数
     * @param state            state参数
     * @param error            错误参数
     * @param errorDescription 错误描述参数
     * @param request          请求参数
     * @param response         响应参数
     * @return 处理结果
     */
    public ResponseEntity<Void> callback(String code, String state, String error, String errorDescription,
                                         HttpServletRequest request, HttpServletResponse response) {
        return authenticationService.callback(code, state, error, errorDescription, request, response);
    }

    /**
     * 会话。
     *
     * @param request  请求参数
     * @param response 响应参数
     * @return 处理结果
     */
    public ResponseEntity<?> session(HttpServletRequest request, HttpServletResponse response) {
        return sessionService.session(request, response);
    }

    /**
     * 获取上下文租户。
     *
     * @param request 请求参数
     * @return 处理结果
     */
    public ResponseEntity<?> getContextTenant(HttpServletRequest request) {
        Object sessionAttribute = request.getAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE);
        if (!(sessionAttribute instanceof BffSession)) {
            return BffResponseAssembler.unauthorized();
        }
        BffSession session = (BffSession) sessionAttribute;
        String tenantId = BffResponseAssembler.normalizeTenantId(session.selectedTenantId());
        if (tenantId == null) {
            return BffResponseAssembler.badRequest();
        }
        return adminApiProxyService.contextTenant(session, tenantId);
    }

    /**
     * 租户上下文。
     *
     * @param tenantId 租户ID
     * @param request  请求参数
     * @return 处理结果
     */
    public ResponseEntity<Void> tenantContext(String tenantId, HttpServletRequest request) {
        Object sessionAttribute = request.getAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE);
        if (!(sessionAttribute instanceof BffSession)) {
            return BffResponseAssembler.unauthorized();
        }
        return tenantSwitchService.changeTenant((BffSession) sessionAttribute, tenantId);
    }

}
