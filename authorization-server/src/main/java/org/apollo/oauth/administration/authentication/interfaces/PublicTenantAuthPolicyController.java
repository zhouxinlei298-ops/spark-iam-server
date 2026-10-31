package org.apollo.oauth.administration.authentication.interfaces;

import java.util.Optional;
import io.micrometer.core.instrument.MeterRegistry;
import org.apollo.oauth.administration.authentication.application.model.PublicTenantAuthPolicyView;
import org.apollo.oauth.administration.authentication.application.service.TenantAuthPolicyApplicationService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 租户登录页公开策略 HTTP 接口
 * </p>
 * <p>
 * 接口层只负责调用公开策略应用服务并映射 HTTP 缓存与不存在响应。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:26:00
 */
@RestController
@RequestMapping("/{tenant}/auth/login")
public class PublicTenantAuthPolicyController {

    private final TenantAuthPolicyApplicationService applicationService;
    private final MeterRegistry meterRegistry;

    /**
     * 创建租户登录页公开策略 HTTP 接口
     *
     * @param applicationService 租户登录页公开策略应用服务
     * @param meterRegistry      指标注册器参数
     */
    public PublicTenantAuthPolicyController(TenantAuthPolicyApplicationService applicationService,
                                            MeterRegistry meterRegistry) {
        this.applicationService = applicationService;
        this.meterRegistry = meterRegistry;
    }

    /**
     * 查询租户登录页公开策略
     *
     * @param tenant 租户 ID
     * @return 登录页策略响应；租户不存在或禁用时返回 404
     */
    @GetMapping("/policy")
    public ResponseEntity<PublicTenantAuthPolicyView> get(@PathVariable String tenant) {
        Optional<PublicTenantAuthPolicyView> policy = applicationService.publicPolicy(tenant);
        meterRegistry.counter("authpage.policy.tenant", "result", policy.isPresent() ? "found" : "not-found").increment();
        return policy.map(publicTenantAuthPolicyView -> ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(publicTenantAuthPolicyView)).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
