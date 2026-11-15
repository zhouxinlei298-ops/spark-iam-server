package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.SensitiveOperationException;
import com.github.sparkzxl.oauth.iam.authorization.application.model.SensitiveOperationContextInvalidationDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationContextInvalidationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 敏感操作上下文作废部署内部端点。
 *
 * <p>仅由部署内 BFF 以服务凭据调用（工作租户切换 / 登出时作废该主体全部活跃挑战与
 * 未消费证据，B7），不接收浏览器 Cookie、BFF 会话或 OAuth Bearer Token。
 * 错误契约：凭据缺失或不匹配 401、请求体非法 400。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Slf4j
@RestController
@RequestMapping("/internal/sensitive-operation/context-invalidations")
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@ConditionalOnBean(SensitiveOperationContextInvalidationService.class)
public class SensitiveOperationContextInvalidationController {

    private final SensitiveOperationContextInvalidationService invalidationService;

    /**
     * 创建上下文作废端点。
     *
     * @param invalidationService 作废服务
     */
    public SensitiveOperationContextInvalidationController(
            SensitiveOperationContextInvalidationService invalidationService) {
        this.invalidationService = invalidationService;
    }

    /**
     * 作废该主体全部活跃挑战与未消费证据。
     *
     * @param authorization BFF 服务凭据请求头
     * @param command       主体命令
     * @return 受理即 202
     */
    @PostMapping
    public ResponseEntity<Void> invalidate(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @org.springframework.validation.annotation.Validated @RequestBody SensitiveOperationContextInvalidationDTO command) {
        if (!invalidationService.authorize(authorization)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .cacheControl(CacheControl.noStore()).build();
        }
        invalidationService.invalidateForSubject(command.getSubject());
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .cacheControl(CacheControl.noStore()).build();
    }
}
