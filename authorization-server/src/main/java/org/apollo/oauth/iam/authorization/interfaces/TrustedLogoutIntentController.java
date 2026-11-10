package org.apollo.oauth.iam.authorization.interfaces;

import org.apollo.oauth.iam.authorization.application.service.TrustedLogoutIntentIssuer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 可信退出意图签发内部端点。
 *
 * <p>默认关闭；仅部署内可信网关以服务凭据调用。错误契约：凭据缺失/不匹配 401，
 * SSO 缺失、客户端未知或回调未登记 400，存储不可用 503。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
@RestController
@RequestMapping("/internal/logout-intents")
@ConditionalOnProperty(prefix = "spark-iam.logout-intent", name = "enabled", havingValue = "true")
public class TrustedLogoutIntentController {

    private static final Logger log = LoggerFactory.getLogger(TrustedLogoutIntentController.class);

    private final TrustedLogoutIntentIssuer issuer;

    /**
     * 创建签发端点。
     *
     * @param issuer 签发服务
     */
    public TrustedLogoutIntentController(TrustedLogoutIntentIssuer issuer) {
        this.issuer = issuer;
    }

    /**
     * 签发一次性退出意图。
     *
     * @param authorization Bearer 服务凭据
     * @param request 当前请求
     * @param body 客户端、state 与回调
     * @return 意图引用
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> issue(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            HttpServletRequest request,
            @RequestBody TrustedLogoutIntentIssueRequest body) {
        Map<String, Object> response = new LinkedHashMap<>();
        try {
            String intentId = issuer.issue(request, authorization, body.getClientId(),
                    body.getRequestState(), body.getPostLogoutRedirectUri(),
                    body.getOriginalRequestUri());
            response.put("intentId", intentId);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .contentType(MediaType.APPLICATION_JSON).body(response);
        } catch (IllegalStateException configurationFailure) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .cacheControl(CacheControl.noStore()).build();
        } catch (IllegalArgumentException rejected) {
            log.warn("trusted logout intent rejected | reason={}", rejected.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .cacheControl(CacheControl.noStore()).build();
        }
    }
}
