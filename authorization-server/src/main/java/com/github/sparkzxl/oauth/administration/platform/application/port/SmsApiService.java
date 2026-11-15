package com.github.sparkzxl.oauth.administration.platform.application.port;

import com.github.sparkzxl.oauth.administration.platform.domain.model.SmsTemplateEnum;


/**
 * 短信发送 服务类
 *
 * <p>跨模块稳定契约：授权服务器 MFA 与 Administration 平台短信共用同一语义。
 * 实现由 Administration 提供，授权服务器只消费该端口。</p>
 *
 * @author zhouxinlei
 * @since 2024-10-09 10:00:14
 */
public interface SmsApiService {

    /**
     * 短信验证码发送
     *
     * @param mobile              手机号
     * @param smsTemplateEnum 短信模板类型枚举类
     * @return String
     */
    Boolean sendVerificationCode(String mobile, SmsTemplateEnum smsTemplateEnum);
}
