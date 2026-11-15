package com.github.sparkzxl.oauth.administration.platform.infrastructure.email;

import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.Properties;
import com.github.sparkzxl.oauth.administration.platform.application.service.TenantEmailPasswordEncryptionService;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TenantEmailConfigRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantEmailConfig;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;

/**
 * 租户邮箱Sender。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
public class TenantEmailSender {
    private final TenantEmailConfigRepository repository;
    private final TenantEmailPasswordEncryptionService encryptionService;

    /**
     * TenantEmailSender构造器。
     *
     * @param repository        repository参数
     * @param encryptionService encryption服务参数
     */
    public TenantEmailSender(TenantEmailConfigRepository repository, TenantEmailPasswordEncryptionService encryptionService) {
        this.repository = repository;
        this.encryptionService = encryptionService;
    }

    /**
     * 发送Verification编码。
     *
     * @param tenantId 租户ID
     * @param address  地址参数
     * @param code     编码参数
     */
    public void sendVerificationCode(String tenantId, String address, String code) {
        TenantEmailConfig config = repository.findEnabledByTenantId(tenantId);
        ArgumentAssert.notNull(config, "当前租户未启用邮件MFA配置");
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(config.getSmtpHost());
        sender.setPort(config.getSmtpPort());
        sender.setUsername(config.getUsername());
        sender.setPassword(encryptionService.decrypt(config.getPasswordEncrypted(), config.getPasswordKeyVersion()));
        Properties properties = sender.getJavaMailProperties();
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.connectiontimeout", "5000");
        properties.put("mail.smtp.timeout", "5000");
        if ("SSL".equals(config.getEncryption())) {
            properties.put("mail.smtp.ssl.enable", "true");
        } else if ("TLS".equals(config.getEncryption())) {
            properties.put("mail.smtp.starttls.enable", "true");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(config.getFromAddress());
        message.setTo(address);
        message.setSubject("验证码");
        message.setText("您的验证码为 " + code + "，5分钟内有效。");
        sender.send(message);
    }
}
