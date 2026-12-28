package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.oauth.iam.authorization.application.event.LoginEvent;
import com.github.sparkzxl.oauth.sharedkernel.identity.LoginStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * 登录审计应用服务测试：各认证入口提交的登录结果按统一的登录事件发布。
 *
 * @author zhouxinlei
 * @since 2026-12-28
 */
class LoginAuditApplicationServiceTest {

    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);

    private final LoginAuditApplicationService service = new LoginAuditApplicationService(eventPublisher);

    @Test
    void passwordAuthenticationSuccessIsPublishedAsSuccessfulLoginEvent() {
        service.recordPasswordAuthenticationSuccess(42L, "tenant-a");

        ArgumentCaptor<LoginEvent> captor = ArgumentCaptor.forClass(LoginEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        LoginStatus status = (LoginStatus) captor.getValue().getSource();
        assertEquals(LoginStatus.Type.SUCCESS, status.getType());
        assertEquals(42L, status.getId());
        assertEquals("tenant-a", status.getTenantId());
        assertEquals("账号密码验证成功", status.getDescription());
        verifyNoMoreInteractions(eventPublisher);
    }

    @Test
    void passwordFailureIsPublishedAsFailedLoginEvent() {
        service.recordPasswordFailure(42L, "tenant-a");

        ArgumentCaptor<LoginEvent> captor = ArgumentCaptor.forClass(LoginEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        LoginStatus status = (LoginStatus) captor.getValue().getSource();
        assertEquals(LoginStatus.Type.FAIL, status.getType());
        assertEquals(42L, status.getId());
        assertEquals("tenant-a", status.getTenantId());
        assertEquals("账号或密码错误", status.getDescription());
        verifyNoMoreInteractions(eventPublisher);
    }
}
