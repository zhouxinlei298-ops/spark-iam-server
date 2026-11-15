package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.support.LoginExpireException;
import java.util.Collections;
import java.util.regex.Pattern;
import com.github.sparkzxl.oauth.administration.principal.application.model.EmailAddressChangeCodeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.EmailAddressChangeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.PersonalInfo;
import com.github.sparkzxl.oauth.administration.principal.application.model.PhoneNumberChangeCodeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.PhoneNumberChangeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.principal.application.port.ContactEmailSender;
import com.github.sparkzxl.oauth.administration.principal.application.port.SelfContactEmailCodeStore;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextAuthenticatedUserContext;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 登录用户联系方式变更应用服务测试
 * </p>
 * <p>覆盖验证码成功消费、无效验证码、租户内重复目标、登录态缺失和发送失败。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@ExtendWith(MockitoExtension.class)
class SelfContactChangeApplicationServiceTest {

    private static final Long USER_ID = 42L;
    private static final String TENANT_ID = "tenant-a";
    private static final String PHONE = "13800001111";
    private static final String EMAIL = "new.person@example.test";

    @Mock
    private UserService userService;
    @Mock
    private SmsApiService smsApiService;
    @Mock
    private SmsCodeService smsCodeService;
    @Mock
    private ContactEmailSender contactEmailSender;
    @Mock
    private SelfContactEmailCodeStore emailCodeStore;

    private SelfContactChangeApplicationService service;

    @BeforeEach
    void setUp() {
        service = new SelfContactChangeApplicationService(userService, new RequestContextAuthenticatedUserContext(),
                smsApiService, smsCodeService, contactEmailSender, emailCodeStore);
        RequestLocalContextHolder.setUserId(String.valueOf(USER_ID));
        RequestLocalContextHolder.setTenantId(TENANT_ID);
    }

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void phoneNumberChangeSendsCodeToTheTenantCheckedTarget() {
        bindCurrentUser();
        when(userService.list(any(UserDTO.class))).thenReturn(Collections.emptyList());
        when(smsApiService.sendVerificationCode(PHONE, SmsTemplateEnum.CHANGE_PHONE)).thenReturn(true);

        PhoneNumberChangeCodeRequest request = new PhoneNumberChangeCodeRequest();
        request.setPhoneNumber(" " + PHONE + " ");

        assertThat(service.sendPhoneNumberChangeCode(request)).isTrue();

        ArgumentCaptor<UserDTO> query = ArgumentCaptor.forClass(UserDTO.class);
        verify(userService).list(query.capture());
        assertThat(query.getValue().getPhoneNumber()).isEqualTo(PHONE);
        verify(smsApiService).sendVerificationCode(PHONE, SmsTemplateEnum.CHANGE_PHONE);
        verifyNoInteractions(contactEmailSender, emailCodeStore);
    }

    @Test
    void phoneNumberChangeVerifiesCodeBeforeTheProtectedWrite() {
        bindCurrentUser();
        when(userService.list(any(UserDTO.class))).thenReturn(Collections.emptyList());
        when(smsCodeService.checkVerificationCode(PHONE, "123456", SmsTemplateEnum.CHANGE_PHONE))
                .thenReturn(true);

        PhoneNumberChangeRequest request = new PhoneNumberChangeRequest();
        request.setPhoneNumber(PHONE);
        request.setCode("123456");

        assertThat(service.changePhoneNumber(request)).isTrue();

        verify(smsCodeService).checkVerificationCode(PHONE, "123456", SmsTemplateEnum.CHANGE_PHONE);
        verify(userService).updateMyPhoneNumber(USER_ID, TENANT_ID, PHONE);
    }

    @Test
    void emailChangeSendsThenStoresOnlyTheServerGeneratedCode() {
        bindCurrentUser();
        when(userService.list(any(UserDTO.class))).thenReturn(Collections.emptyList());
        when(emailCodeStore.tryAcquireSendQuota(TENANT_ID, USER_ID, EMAIL)).thenReturn(true);
        when(emailCodeStore.issue(eq(TENANT_ID), eq(USER_ID), eq(EMAIL), anyString())).thenReturn(true);

        EmailAddressChangeCodeRequest request = new EmailAddressChangeCodeRequest();
        request.setEmail(" New.Person@Example.TEST ");

        assertThat(service.sendEmailAddressChangeCode(request)).isTrue();

        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(emailCodeStore).tryAcquireSendQuota(TENANT_ID, USER_ID, EMAIL);
        verify(contactEmailSender).sendVerificationCode(eq(TENANT_ID), eq(EMAIL), code.capture());
        verify(emailCodeStore).issue(eq(TENANT_ID), eq(USER_ID), eq(EMAIL), code.capture());
        assertThat(code.getAllValues()).hasSize(2);
        assertThat(code.getAllValues().get(0)).isEqualTo(code.getAllValues().get(1))
                .matches(Pattern.compile("^\\d{6}$"));
    }

    @Test
    void emailChangeVerifiesCodeBeforeTheProtectedWrite() {
        bindCurrentUser();
        when(userService.list(any(UserDTO.class))).thenReturn(Collections.emptyList());
        when(emailCodeStore.verify(TENANT_ID, USER_ID, EMAIL, "123456")).thenReturn(true);

        EmailAddressChangeRequest request = new EmailAddressChangeRequest();
        request.setEmail(EMAIL);
        request.setCode("123456");

        assertThat(service.changeEmailAddress(request)).isTrue();

        verify(emailCodeStore).verify(TENANT_ID, USER_ID, EMAIL, "123456");
        verify(userService).updateMyEmail(USER_ID, TENANT_ID, EMAIL);
    }

    @Test
    void invalidPhoneAndEmailCodesDoNotReachTheProtectedWrite() {
        bindCurrentUser();
        when(userService.list(any(UserDTO.class))).thenReturn(Collections.emptyList());
        when(smsCodeService.checkVerificationCode(PHONE, "654321", SmsTemplateEnum.CHANGE_PHONE))
                .thenReturn(false);
        when(emailCodeStore.verify(TENANT_ID, USER_ID, EMAIL, "654321")).thenReturn(false);

        PhoneNumberChangeRequest phoneRequest = new PhoneNumberChangeRequest();
        phoneRequest.setPhoneNumber(PHONE);
        phoneRequest.setCode("654321");
        EmailAddressChangeRequest emailRequest = new EmailAddressChangeRequest();
        emailRequest.setEmail(EMAIL);
        emailRequest.setCode("654321");

        assertThatThrownBy(() -> service.changePhoneNumber(phoneRequest))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("短信验证码错误或已过期");
        assertThatThrownBy(() -> service.changeEmailAddress(emailRequest))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("邮箱验证码错误或已过期");

        verify(userService, never()).updateMyPhoneNumber(any(Long.class), anyString(), anyString());
        verify(userService, never()).updateMyEmail(any(Long.class), anyString(), anyString());
    }

    @Test
    void duplicateTargetsAreRejectedBeforeAnyCodeIsSent() {
        bindCurrentUser();
        when(userService.list(any(UserDTO.class))).thenReturn(Collections.singletonList(
                new UserVO().setId(43L)));

        PhoneNumberChangeCodeRequest phoneRequest = new PhoneNumberChangeCodeRequest();
        phoneRequest.setPhoneNumber(PHONE);
        EmailAddressChangeCodeRequest emailRequest = new EmailAddressChangeCodeRequest();
        emailRequest.setEmail(EMAIL);

        assertThatThrownBy(() -> service.sendPhoneNumberChangeCode(phoneRequest))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("手机号已被当前租户使用");
        assertThatThrownBy(() -> service.sendEmailAddressChangeCode(emailRequest))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("邮箱已被当前租户使用");

        verifyNoInteractions(smsApiService, smsCodeService, contactEmailSender, emailCodeStore);
    }

    @Test
    void missingLoginFailsClosedBeforeAnyUserQueryOrDelivery() {
        RequestLocalContextHolder.remove();

        PhoneNumberChangeCodeRequest request = new PhoneNumberChangeCodeRequest();
        request.setPhoneNumber(PHONE);

        assertThatThrownBy(() -> service.sendPhoneNumberChangeCode(request))
                .isInstanceOf(LoginExpireException.class);

        verifyNoInteractions(userService, smsApiService, smsCodeService, contactEmailSender, emailCodeStore);
    }

    @Test
    void malformedTargetsAreRejectedBeforeUserLookupOrDelivery() {
        PhoneNumberChangeCodeRequest phoneRequest = new PhoneNumberChangeCodeRequest();
        phoneRequest.setPhoneNumber("1380000");
        EmailAddressChangeCodeRequest emailRequest = new EmailAddressChangeCodeRequest();
        emailRequest.setEmail("not-an-email");

        assertThatThrownBy(() -> service.sendPhoneNumberChangeCode(phoneRequest))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("手机号格式不正确");
        assertThatThrownBy(() -> service.sendEmailAddressChangeCode(emailRequest))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("邮箱格式不正确");

        verifyNoInteractions(userService, smsApiService, contactEmailSender, emailCodeStore);
    }

    @Test
    void smsSendFailureFailsClosedWithoutAWrite() {
        bindCurrentUser();
        when(userService.list(any(UserDTO.class))).thenReturn(Collections.emptyList());
        when(smsApiService.sendVerificationCode(PHONE, SmsTemplateEnum.CHANGE_PHONE))
                .thenReturn(false);

        PhoneNumberChangeCodeRequest request = new PhoneNumberChangeCodeRequest();
        request.setPhoneNumber(PHONE);

        assertThatThrownBy(() -> service.sendPhoneNumberChangeCode(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("短信验证码发送失败，请稍后重试");

        verify(userService, never()).updateMyPhoneNumber(any(Long.class), anyString(), anyString());
    }

    @Test
    void emailSendFailureDoesNotIssueAUsableServerCode() {
        bindCurrentUser();
        when(userService.list(any(UserDTO.class))).thenReturn(Collections.emptyList());
        when(emailCodeStore.tryAcquireSendQuota(TENANT_ID, USER_ID, EMAIL)).thenReturn(true);
        doThrow(new IllegalStateException("smtp unavailable"))
                .when(contactEmailSender).sendVerificationCode(eq(TENANT_ID), eq(EMAIL), anyString());

        EmailAddressChangeCodeRequest request = new EmailAddressChangeCodeRequest();
        request.setEmail(EMAIL);

        assertThatThrownBy(() -> service.sendEmailAddressChangeCode(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("邮箱验证码发送失败，请稍后重试");

        verify(emailCodeStore).tryAcquireSendQuota(TENANT_ID, USER_ID, EMAIL);
        verify(emailCodeStore, never()).issue(anyString(), any(Long.class), anyString(), anyString());
        verify(userService, never()).updateMyEmail(any(Long.class), anyString(), anyString());
    }

    @Test
    void emailSendIsRejectedWhenTheServerSideQuotaIsExhausted() {
        bindCurrentUser();
        when(userService.list(any(UserDTO.class))).thenReturn(Collections.emptyList());
        when(emailCodeStore.tryAcquireSendQuota(TENANT_ID, USER_ID, EMAIL)).thenReturn(false);

        EmailAddressChangeCodeRequest request = new EmailAddressChangeCodeRequest();
        request.setEmail(EMAIL);

        assertThatThrownBy(() -> service.sendEmailAddressChangeCode(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("邮箱验证码发送过于频繁，请稍后重试");

        verify(emailCodeStore, never()).issue(anyString(), any(Long.class), anyString(), anyString());
        verifyNoInteractions(contactEmailSender);
    }

    private void bindCurrentUser() {
        PersonalInfo current = new PersonalInfo()
                .setId(USER_ID)
                .setTenantId(TENANT_ID)
                .setUsername("alice");
        when(userService.getPersonalInfo(USER_ID)).thenReturn(current);
    }
}
