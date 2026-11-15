package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/**
 * 交互TOTP登记。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
public final class InteractionTotpEnrollment {

    private final String interactionId;
    private final String subject;
    private final String tenantId;
    private final String clientId;
    private final String secret;
    private final String otpAuthUri;
    private final Instant expiresAt;

    /**
     * InteractionTotpEnrollment构造器。
     *
     * @param interactionId 交互ID
     * @param subject       主体参数
     * @param tenantId      租户ID
     * @param clientId      客户端ID
     * @param secret        密钥参数
     * @param otpAuthUri    otp认证URI参数
     * @param expiresAt     过期时间参数
     */
    @JsonCreator
    public InteractionTotpEnrollment(@JsonProperty("interactionId") String interactionId,
                                     @JsonProperty("subject") String subject,
                                     @JsonProperty("tenantId") String tenantId,
                                     @JsonProperty("clientId") String clientId,
                                     @JsonProperty("secret") String secret,
                                     @JsonProperty("otpAuthUri") String otpAuthUri,
                                     @JsonProperty("expiresAt") Instant expiresAt) {
        this.interactionId = interactionId;
        this.subject = subject;
        this.tenantId = tenantId;
        this.clientId = clientId;
        this.secret = secret;
        this.otpAuthUri = otpAuthUri;
        this.expiresAt = expiresAt;
    }

    /**
     * 交互ID。
     *
     * @return 字符串结果
     */
    public String interactionId() {
        return interactionId;
    }

    /**
     * 主体。
     *
     * @return 字符串结果
     */
    public String subject() {
        return subject;
    }

    /**
     * 租户ID。
     *
     * @return 字符串结果
     */
    public String tenantId() {
        return tenantId;
    }

    /**
     * 客户端ID。
     *
     * @return 字符串结果
     */
    public String clientId() {
        return clientId;
    }

    /**
     * 密钥。
     *
     * @return 字符串结果
     */
    public String secret() {
        return secret;
    }

    /**
     * otp认证URI。
     *
     * @return 字符串结果
     */
    public String otpAuthUri() {
        return otpAuthUri;
    }

    /**
     * 过期时间。
     *
     * @return 处理结果
     */
    public Instant expiresAt() {
        return expiresAt;
    }
}
