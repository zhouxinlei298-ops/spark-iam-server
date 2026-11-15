package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;
import com.github.sparkzxl.core.util.ArgumentAssert;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserProtectionService;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService;
import com.github.sparkzxl.oauth.sharedkernel.common.PhoneNumberUtil;
import com.github.sparkzxl.oauth.administration.platform.application.port.SmsApiService;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 登录用户密码变更：按受保护手机号索引核对主体，只修改登录用户。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-06 14:13:45
 */
@Service
@RequiredArgsConstructor
public class SelfPasswordChangeApplicationService {

    private final AuthenticatedUserContext userContext;
    private final UserProtectionService userProtectionService;
    private final UserRepository userRepository;
    private final SmsApiService smsApiService;
    private final SmsCodeService smsCodeService;

    /**
     * 发送编码。
     *
     * @param phoneNumber 手机号编号参数
     * @return 是否成功
     */
    public boolean sendCode(String phoneNumber) {
        requireOwner(phoneNumber);
        ArgumentAssert.isTrue(Boolean.TRUE.equals(smsApiService.sendVerificationCode(
                phoneNumber, SmsTemplateEnum.FORGOT_PASSWORD)), "短信验证码发送失败");
        return true;
    }

    /**
     * 变更密码。
     *
     * @param phoneNumber 手机号编号参数
     * @param code        编码参数
     * @param password    密码参数
     * @return 是否成功
     */
    public boolean changePassword(String phoneNumber, String code, String password) {
        User owner = requireOwner(phoneNumber);
        ArgumentAssert.isTrue(password != null && password.length() >= 6 && password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72
                && password.matches(".*[a-zA-Z].*") && password.matches(".*[0-9].*"), "密码格式不正确");
        ArgumentAssert.isTrue(code != null && code.matches("[0-9]{6}"), "验证码格式不正确");
        ArgumentAssert.isTrue(smsCodeService.checkVerificationCode(phoneNumber, code,
                SmsTemplateEnum.FORGOT_PASSWORD), "短信验证码错误或已过期");
        User update = new User();
        update.setId(owner.getId());
        update.setVersion(owner.getVersion());
        update.setPassword(PasswordUtils.encodePassword(password));
        return userRepository.updateById(update);
    }

    private User requireOwner(String phoneNumber) {
        Long userId = userContext.requiredUserId();
        String tenantId = userContext.requiredTenantId();
        ArgumentAssert.isTrue(StringUtils.isNotBlank(phoneNumber) && PhoneNumberUtil.isValidMobile(phoneNumber),
                "手机号格式不正确");
        // 不解密手机号；复用一次租户内索引查询返回的身份快照，避免按 ID 重复查询。
        User owner = userProtectionService.findActiveUsers(phoneNumber).stream()
                .filter(user -> userId.equals(user.getId()) && tenantId.equals(user.getTenantId()))
                .findFirst().orElse(null);
        ArgumentAssert.notNull(owner, "手机号与登录用户不匹配");
        return owner;
    }
}
