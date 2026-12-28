package com.github.sparkzxl.oauth.iam.authorization.application.service;

import java.util.Objects;
import com.github.sparkzxl.oauth.iam.authorization.application.event.LoginEvent;
import com.github.sparkzxl.oauth.sharedkernel.identity.LoginStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * 登录审计应用服务。认证入口只提交已经确认的登录结果，事件构造和发布统一由此处完成。
 *
 * @author zhouxinlei
 * @since 2026-08-25
 */
@Service
public class LoginAuditApplicationService {

    private final ApplicationEventPublisher eventPublisher;

    /**
     * LoginAuditApplicationService构造器。
     *
     * @param eventPublisher 事件Publisher参数
     */
    public LoginAuditApplicationService(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
    }

    /**
     * 记录密码授权许可Success。
     *
     * @param userId   用户ID
     * @param tenantId 租户ID
     */
    public void recordPasswordGrantSuccess(Long userId, String tenantId) {
        recordSuccess(userId, tenantId, "密码扩展授权登录成功");
    }

    /**
     * 记录CA授权许可Success。
     *
     * @param userId   用户ID
     * @param tenantId 租户ID
     */
    public void recordCaGrantSuccess(Long userId, String tenantId) {
        recordSuccess(userId, tenantId, "CA扩展授权登录成功");
    }

    /**
     * 记录社交登录TicketSuccess。
     *
     * @param userId   用户ID
     * @param tenantId 租户ID
     */
    public void recordSocialLoginTicketSuccess(Long userId, String tenantId) {
        recordSuccess(userId, tenantId, "社交登录票据扩展授权成功");
    }

    /**
     * 记录第三方登录Success。
     *
     * @param userId   用户ID
     * @param tenantId 租户ID
     */
    public void recordThirdLoginSuccess(Long userId, String tenantId) {
        recordSuccess(userId, tenantId, "三方登录成功");
    }

    private void recordSuccess(Long userId, String tenantId, String description) {
        LoginStatus status = LoginStatus.success(userId, description);
        status.setTenantId(tenantId);
        eventPublisher.publishEvent(new LoginEvent(status));
    }

    /**
     * 记录登录页密码认证Success。
     *
     * @param userId   用户ID
     * @param tenantId 租户ID
     */
    public void recordPasswordAuthenticationSuccess(Long userId, String tenantId) {
        recordSuccess(userId, tenantId, "账号密码验证成功");
    }

    /**
     * 记录密码失败。
     *
     * @param userId   用户ID
     * @param tenantId 租户ID
     */
    public void recordPasswordFailure(Long userId, String tenantId) {
        LoginStatus status = LoginStatus.fail(userId, "账号或密码错误");
        status.setTenantId(tenantId);
        eventPublisher.publishEvent(new LoginEvent(status));
    }
}
