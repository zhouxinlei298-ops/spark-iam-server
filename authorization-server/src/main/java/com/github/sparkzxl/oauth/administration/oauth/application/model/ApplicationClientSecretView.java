package com.github.sparkzxl.oauth.administration.oauth.application.model;

import java.time.LocalDateTime;
import lombok.Getter;

/**
 * 应用客户端密钥View。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Getter
public class ApplicationClientSecretView {

    private final Long id;
    private final String appId;
    private final String secretHint;
    private final String status;
    private final LocalDateTime issuedAt;
    private final LocalDateTime expiresAt;

    /**
     * ApplicationClientSecretView构造器。
     *
     * @param id         主键ID
     * @param appId      应用ID
     * @param secretHint 密钥提示参数
     * @param status     状态
     * @param issuedAt   issued时间参数
     * @param expiresAt  过期时间参数
     */
    public ApplicationClientSecretView(Long id, String appId, String secretHint, String status,
                                       LocalDateTime issuedAt, LocalDateTime expiresAt) {
        this.id = id;
        this.appId = appId;
        this.secretHint = secretHint;
        this.status = status;
        this.issuedAt = issuedAt;
        this.expiresAt = expiresAt;
    }
}
