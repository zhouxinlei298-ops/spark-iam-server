package com.github.sparkzxl.oauth.administration.principal.application.port;

/**
 * <p>
 * 自服务联系方式变更邮件发送端口
 * </p>
 * <p>Application 层只依赖该端口，具体 SMTP 配置与实现保留在 Infrastructure。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
public interface ContactEmailSender {

    /**
     * 发送邮箱变更验证码。
     *
     * @param tenantId 租户 ID
     * @param address  已规范化的目标邮箱
     * @param code     服务端生成的验证码
     */
    void sendVerificationCode(String tenantId, String address, String code);
}
