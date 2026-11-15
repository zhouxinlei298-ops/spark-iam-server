package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.support.LoginExpireException;
import com.github.sparkzxl.iam.sso.SsoSessionService;
import com.github.sparkzxl.iam.sso.SubjectIndexKey;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.TenantSubjectIndexKeyFactory;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextAuthenticatedUserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 自助SSO会话Revocation应用服务测试。
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@ExtendWith(MockitoExtension.class)
class SelfSsoSessionRevocationApplicationServiceTest {

    @Mock
    private SsoSessionService ssoSessionService;
    @Mock
    private TenantSubjectIndexKeyFactory subjectIndexKeyFactory;

    private SelfSsoSessionRevocationApplicationService service;

    @BeforeEach
    void setUp() {
        service = new SelfSsoSessionRevocationApplicationService(ssoSessionService, subjectIndexKeyFactory,
                new RequestContextAuthenticatedUserContext());
        RequestLocalContextHolder.setUserId("42");
        RequestLocalContextHolder.setTenantId("tenant-a");
    }

    @AfterEach
    void clearContext() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void revokesSessionsUnderSubjectIndexKeyBuiltFromLoginContext() {
        SubjectIndexKey indexKey = SubjectIndexKey.of("opaque-key");
        when(subjectIndexKeyFactory.create("tenant-a", "42")).thenReturn(indexKey);
        when(ssoSessionService.revokeByPrincipal(indexKey)).thenReturn(3);

        int revokedCount = service.revokeAllCurrentTenantSessions();

        assertEquals(3, revokedCount);
        verify(ssoSessionService).revokeByPrincipal(indexKey);
    }

    @Test
    void keyIsScopedToCurrentTenantSoOtherTenantSessionsStayUntouched() {
        SubjectIndexKey tenantAKey = SubjectIndexKey.of("tenant-a-key");
        SubjectIndexKey tenantBKey = SubjectIndexKey.of("tenant-b-key");
        when(subjectIndexKeyFactory.create("tenant-a", "42")).thenReturn(tenantAKey);
        // tenant-b 的桩"不被调用"正是本用例的断言，必须显式声明为 lenient。
        lenient().when(subjectIndexKeyFactory.create("tenant-b", "42")).thenReturn(tenantBKey);
        when(ssoSessionService.revokeByPrincipal(tenantAKey)).thenReturn(1);

        service.revokeAllCurrentTenantSessions();

        verify(ssoSessionService).revokeByPrincipal(tenantAKey);
        verify(ssoSessionService, never()).revokeByPrincipal(tenantBKey);
    }

    @Test
    void missingLoginContextIsRejectedAsLoginExpireInsteadOfPartialRevocation() {
        RequestLocalContextHolder.remove();

        // 登录上下文缺失必须统一按登录过期失败，绝不能带空主体去调 SSO 撤销。
        assertThrows(LoginExpireException.class, () -> service.revokeAllCurrentTenantSessions());
        verify(ssoSessionService, never()).revokeByPrincipal(any());
        verify(subjectIndexKeyFactory, never()).create(anyString(), anyString());
    }
}
