package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import io.micrometer.core.instrument.MeterRegistry;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.net.URI;
import com.github.sparkzxl.oauth.iam.authorization.application.model.InteractionRecoveryRedirectVO;
import com.github.sparkzxl.oauth.iam.authorization.application.service.AuthorizationInteractionRecoveryApplicationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 授权交互失效只读恢复提示端点。
 * </p>
 *
 * <p>形态固定为<b>顶层导航</b>（浏览器直接跳转，不是异步 XHR），出口恒为 {@code 303}：</p>
 *
 * <table border="1">
 *   <caption>出口</caption>
 *   <tr><th>出口</th><th>目标</th></tr>
 *   <tr><td>A（可恢复）</td><td>原 Client 已登记回调 + 原 state + {@code error=temporarily_unavailable}
 *       + 一次性 {@code recovery_token}</td></tr>
 *   <tr><td>B（不可恢复）</td><td>宿主受控异常页 {@code /auth/error?error=invalid_interaction}
 *       （路径由登记项 {@code error-path} 决定）</td></tr>
 * </table>
 *
 * <p>本端点<b>无副作用</b>：不消费恢复记录、不改变分类与预算；真正的消费发生在客户端校验 state 后、
 * 携带 {@code recovery_token} 的标准授权请求上。端点不返回协议 JSON，也不接受前端传入的
 * {@code client_id} / 租户 / 回调参数（见 ADR-0004 D2 / D2.a）。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-11
 */
@Api(tags = "统一授权交互")
@RestController
@RequestMapping("/oauth/interactions")
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class AuthorizationInteractionRecoveryController {

    private final AuthorizationInteractionRecoveryApplicationService recoveryApplicationService;
    private final MeterRegistry meterRegistry;

    /**
     * AuthorizationInteractionRecoveryController构造器。
     *
     * @param recoveryApplicationService 交互失效恢复应用服务
     * @param meterRegistry               指标注册器参数
     */
    public AuthorizationInteractionRecoveryController(
            AuthorizationInteractionRecoveryApplicationService recoveryApplicationService,
            MeterRegistry meterRegistry) {
        this.recoveryApplicationService = recoveryApplicationService;
        this.meterRegistry = meterRegistry;
    }

    /**
     * 交互失效只读恢复提示。
     *
     * @param interactionId 交互标识
     * @param csrfToken     页面持有的交互 CSRF 令牌（校验失配时走出口 B，且不泄露交互是否存在）
     * @return 303 顶层导航
     */
    @ApiOperation("交互失效只读恢复提示")
    @HttpRequestLog("交互失效只读恢复提示")
    @GetMapping("/{interactionId}/recovery")
    public ResponseEntity<Void> recovery(
            @PathVariable String interactionId,
            @RequestParam(name = AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN, required = false)
            String csrfToken) {
        InteractionRecoveryRedirectVO redirect = recoveryApplicationService.recovery(interactionId, csrfToken);
        meterRegistry.counter("interaction.recovery", "exit", redirect.isRecovered() ? "client-callback" : "error-page")
                .increment();
        return ResponseEntity.status(HttpStatus.SEE_OTHER)
                .location(URI.create(redirect.getLocation()))
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
