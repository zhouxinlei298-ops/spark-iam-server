package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import com.github.sparkzxl.core.support.LoginExpireException;
import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.application.model.EmailAddressChangeCodeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.EmailAddressChangeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.PersonalInfo;
import com.github.sparkzxl.oauth.administration.principal.application.model.PhoneNumberChangeCodeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.PhoneNumberChangeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.principal.application.port.ContactEmailSender;
import com.github.sparkzxl.oauth.administration.principal.application.port.SelfContactEmailCodeStore;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.sharedkernel.common.PhoneNumberUtil;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 登录用户手机号与邮箱自服务变更应用服务
 * </p>
 * <p>主体与租户全部来自 {@link AuthenticatedUserContext}，请求参数不携带用户 ID。
 * 目标必须通过租户内精确查重，确认时再次查重并原子消费验证码后才进入受保护用户写路径。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@Service
public class SelfContactChangeApplicationService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern CODE_PATTERN = Pattern.compile("^\\d{6}$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserService userService;
    private final AuthenticatedUserContext authenticatedUserContext;
    private final SmsApiService smsApiService;
    private final SmsCodeService smsCodeService;
    private final ContactEmailSender contactEmailSender;
    private final SelfContactEmailCodeStore emailCodeStore;

    /**
     * 创建自服务联系方式变更服务。
     *
     * @param userService              用户应用服务
     * @param authenticatedUserContext 当前认证用户上下文
     * @param smsApiService            短信验证码发送端口
     * @param smsCodeService           短信验证码校验端口
     * @param contactEmailSender       邮件发送端口
     * @param emailCodeStore           邮箱验证码状态端口
     */
    public SelfContactChangeApplicationService(UserService userService,
                                               AuthenticatedUserContext authenticatedUserContext,
                                               SmsApiService smsApiService,
                                               SmsCodeService smsCodeService,
                                               ContactEmailSender contactEmailSender,
                                               SelfContactEmailCodeStore emailCodeStore) {
        this.userService = Objects.requireNonNull(userService, "userService must not be null");
        this.authenticatedUserContext = Objects.requireNonNull(authenticatedUserContext,
                "authenticatedUserContext must not be null");
        this.smsApiService = Objects.requireNonNull(smsApiService, "smsApiService must not be null");
        this.smsCodeService = Objects.requireNonNull(smsCodeService, "smsCodeService must not be null");
        this.contactEmailSender = Objects.requireNonNull(contactEmailSender,
                "contactEmailSender must not be null");
        this.emailCodeStore = Objects.requireNonNull(emailCodeStore, "emailCodeStore must not be null");
    }

    /**
     * 向待绑定手机号发送变更验证码。
     *
     * @param request 请求
     * @return 发送成功时返回 {@code true}
     */
    public boolean sendPhoneNumberChangeCode(PhoneNumberChangeCodeRequest request) {
        requireRequest(request);
        Long userId = authenticatedUserContext.requiredUserId();
        String tenantId = authenticatedUserContext.requiredTenantId();
        String target = normalizePhoneNumber(request.getPhoneNumber());
        requireTrustedUser(tenantId, userId);
        assertPhoneNumberAvailable(target);
        Boolean sent;
        try {
            sent = smsApiService.sendVerificationCode(target, SmsTemplateEnum.CHANGE_PHONE);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("短信验证码发送失败，请稍后重试", exception);
        }
        if (!Boolean.TRUE.equals(sent)) {
            throw new IllegalStateException("短信验证码发送失败，请稍后重试");
        }
        return true;
    }

    /**
     * 校验短信验证码并变更当前用户手机号。
     *
     * @param request 请求
     * @return 变更成功时返回 {@code true}
     */
    public boolean changePhoneNumber(PhoneNumberChangeRequest request) {
        requireRequest(request);
        Long userId = authenticatedUserContext.requiredUserId();
        String tenantId = authenticatedUserContext.requiredTenantId();
        String target = normalizePhoneNumber(request.getPhoneNumber());
        String code = normalizeCode(request.getCode());
        requireTrustedUser(tenantId, userId);
        assertPhoneNumberAvailable(target);
        boolean verified;
        try {
            verified = smsCodeService.checkVerificationCode(target, code, SmsTemplateEnum.CHANGE_PHONE);
        } catch (RuntimeException exception) {
            verified = false;
        }
        if (!verified) {
            throw new IllegalArgumentException("短信验证码错误或已过期");
        }
        userService.updateMyPhoneNumber(userId, tenantId, target);
        return true;
    }

    /**
     * 向待绑定邮箱发送变更验证码。
     *
     * @param request 请求
     * @return 发送成功时返回 {@code true}
     */
    public boolean sendEmailAddressChangeCode(EmailAddressChangeCodeRequest request) {
        requireRequest(request);
        Long userId = authenticatedUserContext.requiredUserId();
        String tenantId = authenticatedUserContext.requiredTenantId();
        String target = normalizeEmailAddress(request.getEmail());
        requireTrustedUser(tenantId, userId);
        assertEmailAddressAvailable(target);
        if (!emailCodeStore.tryAcquireSendQuota(tenantId, userId, target)) {
            throw new IllegalStateException("邮箱验证码发送过于频繁，请稍后重试");
        }
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        try {
            contactEmailSender.sendVerificationCode(tenantId, target, code);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("邮箱验证码发送失败，请稍后重试", exception);
        }
        if (!emailCodeStore.issue(tenantId, userId, target, code)) {
            throw new IllegalStateException("邮箱验证码签发失败，请稍后重试");
        }
        return true;
    }

    /**
     * 校验邮箱验证码并变更当前用户邮箱。
     *
     * @param request 请求
     * @return 变更成功时返回 {@code true}
     */
    public boolean changeEmailAddress(EmailAddressChangeRequest request) {
        requireRequest(request);
        Long userId = authenticatedUserContext.requiredUserId();
        String tenantId = authenticatedUserContext.requiredTenantId();
        String target = normalizeEmailAddress(request.getEmail());
        String code = normalizeCode(request.getCode());
        requireTrustedUser(tenantId, userId);
        assertEmailAddressAvailable(target);
        if (!emailCodeStore.verify(tenantId, userId, target, code)) {
            throw new IllegalArgumentException("邮箱验证码错误或已过期");
        }
        userService.updateMyEmail(userId, tenantId, target);
        return true;
    }

    private static void requireRequest(Object request) {
        if (request == null) {
            throw new IllegalArgumentException("请求内容不能为空");
        }
    }

    private void requireTrustedUser(String tenantId, Long userId) {
        PersonalInfo current = userService.getPersonalInfo(userId);
        if (current == null || !tenantId.equals(current.getTenantId())) {
            throw new LoginExpireException("登录用户与租户上下文不匹配，请重新登录");
        }
    }

    private void assertPhoneNumberAvailable(String target) {
        UserDTO query = new UserDTO().setPhoneNumber(target);
        if (hasTargetUser(userService.list(query))) {
            throw new IllegalArgumentException("手机号已被当前租户使用");
        }
    }

    private void assertEmailAddressAvailable(String target) {
        UserDTO query = new UserDTO().setEmail(target);
        if (hasTargetUser(userService.list(query))) {
            throw new IllegalArgumentException("邮箱已被当前租户使用");
        }
    }

    private static boolean hasTargetUser(List<UserVO> users) {
        if (users == null || users.isEmpty()) {
            return false;
        }
        for (UserVO user : users) {
            if (user != null && user.getId() != null) {
                return true;
            }
        }
        return false;
    }

    private static String normalizePhoneNumber(String value) {
        String target = StringUtils.trimToEmpty(value);
        if (!PhoneNumberUtil.isValidMobile(target)) {
            throw new IllegalArgumentException("手机号格式不正确");
        }
        return target;
    }

    private static String normalizeEmailAddress(String value) {
        String target = StringUtils.trimToEmpty(value).toLowerCase(Locale.ROOT);
        if (target.length() > 254 || !EMAIL_PATTERN.matcher(target).matches()) {
            throw new IllegalArgumentException("邮箱格式不正确");
        }
        return target;
    }

    private static String normalizeCode(String value) {
        String code = StringUtils.trimToEmpty(value);
        if (!CODE_PATTERN.matcher(code).matches()) {
            throw new IllegalArgumentException("验证码格式不正确");
        }
        return code;
    }
}
