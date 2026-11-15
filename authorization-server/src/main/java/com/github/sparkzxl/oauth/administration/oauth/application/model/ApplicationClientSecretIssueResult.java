package com.github.sparkzxl.oauth.administration.oauth.application.model;

import java.time.LocalDateTime;
import lombok.Getter;

/**
 * 应用客户端密钥签发结果。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Getter
public class ApplicationClientSecretIssueResult {

    private final Long id;
    private final String appId;
    private final String secret;
    private final String secretHint;
    private final LocalDateTime expiresAt;

    /**
     * ApplicationClientSecretIssueResult构造器。
     *
     * @param id         主键ID
     * @param appId      应用ID
     * @param secret     密钥参数
     * @param secretHint 密钥提示参数
     * @param expiresAt  过期时间参数
     */
    public ApplicationClientSecretIssueResult(Long id, String appId, String secret, String secretHint,
                                              LocalDateTime expiresAt) {
        this.id = id;
        this.appId = appId;
        this.secret = secret;
        this.secretHint = secretHint;
        this.expiresAt = expiresAt;
    }
}
