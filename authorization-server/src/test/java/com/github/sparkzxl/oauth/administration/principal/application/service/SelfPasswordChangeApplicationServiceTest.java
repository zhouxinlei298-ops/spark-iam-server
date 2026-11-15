package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserProtectionService;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 自助密码变更应用服务测试。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
class SelfPasswordChangeApplicationServiceTest {
    private final AuthenticatedUserContext context = mock(AuthenticatedUserContext.class);
    private final UserProtectionService protection = mock(UserProtectionService.class);
    private final UserRepository repository = mock(UserRepository.class);
    private final SmsApiService sms = mock(SmsApiService.class);
    private final SmsCodeService codes = mock(SmsCodeService.class);
    private final SelfPasswordChangeApplicationService service =
            new SelfPasswordChangeApplicationService(context, protection, repository, sms, codes);

    @BeforeEach
    void identity() {
        when(context.requiredUserId()).thenReturn(42L);
        when(context.requiredTenantId()).thenReturn("tenant-a");
    }

    private User owner(Long id, String tenant) {
        User user = new User();
        user.setId(id);
        user.setVersion(7);
        user.setTenantId(tenant);
        return user;
    }

    @Test
    void changesOnlyAuthenticatedOwnerAfterConsumingCode() {
        when(protection.findActiveUsers("13800001111")).thenReturn(Collections.singletonList(owner(42L, "tenant-a")));
        when(codes.checkVerificationCode("13800001111", "123456", SmsTemplateEnum.FORGOT_PASSWORD)).thenReturn(true);
        when(repository.updateById(any(User.class))).thenReturn(true);
        assertThat(service.changePassword("13800001111", "123456", "newPassword123")).isTrue();
        ArgumentCaptor<User> update = ArgumentCaptor.forClass(User.class);
        verify(repository).updateById(update.capture());
        assertThat(update.getValue().getId()).isEqualTo(42L);
        assertThat(update.getValue().getVersion()).isEqualTo(7);
        assertThat(PasswordUtils.verifyPassword("newPassword123", update.getValue().getPassword())).isTrue();
        verify(protection, times(1)).findActiveUsers("13800001111");
    }

    @Test
    void rejectsAnotherSubjectBeforeSendingSmsOrWritingPassword() {
        when(protection.findActiveUsers("13800001111")).thenReturn(Collections.singletonList(owner(99L, "tenant-a")));
        assertThatThrownBy(() -> service.sendCode("13800001111")).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> service.changePassword("13800001111", "123456", "newPassword123"))
                .isInstanceOf(RuntimeException.class);
        verifyNoInteractions(sms, codes, repository);
    }

    @Test
    void rejectsAnotherTenantEvenWithSameSubject() {
        when(protection.findActiveUsers("13800001111")).thenReturn(Collections.singletonList(owner(42L, "tenant-b")));
        assertThatThrownBy(() -> service.sendCode("13800001111")).isInstanceOf(RuntimeException.class);
        verifyNoInteractions(sms, codes, repository);
    }

    @Test
    void rejectsInvalidCodeWithoutWriting() {
        when(protection.findActiveUsers("13800001111")).thenReturn(Collections.singletonList(owner(42L, "tenant-a")));
        when(codes.checkVerificationCode("13800001111", "123456", SmsTemplateEnum.FORGOT_PASSWORD)).thenReturn(false);
        assertThatThrownBy(() -> service.changePassword("13800001111", "123456", "newPassword123"))
                .isInstanceOf(RuntimeException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void sendsOnlyToTheOwnersBoundPhone() {
        when(protection.findActiveUsers("13800001111")).thenReturn(Collections.singletonList(owner(42L, "tenant-a")));
        when(sms.sendVerificationCode("13800001111", SmsTemplateEnum.FORGOT_PASSWORD)).thenReturn(true);
        assertThat(service.sendCode("13800001111")).isTrue();
        verify(protection, times(1)).findActiveUsers("13800001111");
    }
}
