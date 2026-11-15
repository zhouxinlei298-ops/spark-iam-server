package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Objects;
import com.github.sparkzxl.oauth.administration.principal.application.port.ContactEmailSender;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.email.TenantEmailSender;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 租户邮箱配置发送适配器
 * </p>
 * <p>把 Identity 应用端口适配到平台邮件基础设施，不在应用层暴露 SMTP 细节。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@Component
public class TenantContactEmailSenderAdapter implements ContactEmailSender {

    private final TenantEmailSender tenantEmailSender;

    /**
     * 创建适配器。
     *
     * @param tenantEmailSender 平台租户邮件发送器
     */
    public TenantContactEmailSenderAdapter(TenantEmailSender tenantEmailSender) {
        this.tenantEmailSender = Objects.requireNonNull(tenantEmailSender,
                "tenantEmailSender must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void sendVerificationCode(String tenantId, String address, String code) {
        tenantEmailSender.sendVerificationCode(tenantId, address, code);
    }
}
