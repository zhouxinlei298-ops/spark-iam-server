package com.github.sparkzxl.oauth.administration.principal.application.service;

import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.email.TenantEmailSender;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 公共注册验证码发送服务
 * </p>
 * <p>
 * 按租户配置发送注册与密码重置验证码，并避免向调用方或日志暴露验证码内容。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:20:00
 */
@Service
public class PublicRegistrationVerificationDelivery {
    private final TenantEmailSender tenantEmailSender;

    /**
     * 创建公共注册验证码发送服务
     *
     * @param tenantEmailSender 租户邮件发送器
     */
    public PublicRegistrationVerificationDelivery(TenantEmailSender tenantEmailSender) {
        this.tenantEmailSender = tenantEmailSender;
    }

    /**
     * 发送公共流程验证码
     *
     * @param tenantId   租户 ID
     * @param method     验证方式
     * @param identifier 接收标识
     * @param code       验证码
     * @return 发送成功时返回 {@code true}
     */
    public boolean deliver(String tenantId, String method, String identifier, String code) {
        if (!TenantLoginMethod.EMAIL.wireValue().equals(method) || !isEmail(identifier)) {
            return false;
        }
        try {
            tenantEmailSender.sendVerificationCode(tenantId, identifier, code);
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    /**
     * 判断标识是否为邮箱格式
     *
     * @param value 接收标识
     * @return 是邮箱格式时返回 {@code true}
     */
    private static boolean isEmail(String value) {
        return StringUtils.isNotBlank(value) && value.length() <= 254 && value.indexOf('@') > 0;
    }
}
