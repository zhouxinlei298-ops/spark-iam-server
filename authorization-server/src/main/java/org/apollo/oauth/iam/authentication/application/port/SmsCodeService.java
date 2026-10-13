package org.apollo.oauth.iam.authentication.application.port;

import org.apollo.oauth.sharedkernel.messaging.SmsTemplateTypeEnum;

/**
 * 验证码 服务类
 *
 * @author zhouxinlei
 * @since 2023-06-06 16:47:37
 */
public interface SmsCodeService {

    /**
     * 校验验证码
     *
     * @param username    用户名
     * @param code        验证码
     * @param smsTypeEnum 验证码类型
     * @return boolean
     */
    boolean checkVerificationCode(String username, String code, SmsTemplateTypeEnum smsTypeEnum);

}
