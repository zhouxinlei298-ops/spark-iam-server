package org.apollo.oauth.iam.authorization.interfaces;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.apollo.oauth.iam.authorization.application.service.InteractionCompletionQueryService;
import org.apollo.oauth.iam.authorization.domain.model.InteractionCompletion;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 交互完成回执部署内部查询端点。
 *
 * <p>通用协议侧能力，默认关闭。仅由部署内可信网关以服务凭据调用，不接收浏览器 Cookie、
 * BFF 会话或 OAuth Bearer Token。回执只含主体、租户与客户端稳定标识，不含认证材料；
 * TTL 内可重复读取，到期自动清理。错误契约：凭据缺失或不匹配 401、回执缺失 404。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-30
 */
@RestController
@RequestMapping("/internal/interaction-completions")
@ConditionalOnProperty(prefix = "spark-iam.interaction-completion", name = "enabled", havingValue = "true")
public class InteractionCompletionController {

    private final InteractionCompletionQueryService queryService;

    /**
     * 创建交互完成回执查询端点。
     *
     * @param queryService 回执查询服务
     */
    public InteractionCompletionController(InteractionCompletionQueryService queryService) {
        this.queryService = queryService;
    }

    /**
     * 查询交互完成回执。
     *
     * @param authorization Bearer 服务凭据请求头
     * @param interactionId 交互标识
     * @return 回执；缺失或已过期时 404
     */
    @GetMapping("/{interactionId}")
    public ResponseEntity<Map<String, Object>> find(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String interactionId) {
        if (!queryService.authorize(authorization)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .cacheControl(CacheControl.noStore()).build();
        }
        Optional<InteractionCompletion> completion = queryService.find(interactionId);
        if (!completion.isPresent()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .cacheControl(CacheControl.noStore()).build();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("interactionId", completion.get().interactionId());
        body.put("subject", completion.get().subject());
        body.put("tenantId", completion.get().tenantId());
        body.put("clientId", completion.get().clientId());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }
}
