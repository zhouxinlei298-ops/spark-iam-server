package com.github.sparkzxl.oauth.administration.oauth.application.model;

import java.time.LocalDateTime;
import javax.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 应用客户端密钥签发请求参数。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
public class ApplicationClientSecretIssueDTO {

    @NotBlank(message = "应用ID不能为空")
    private String appId;
    private LocalDateTime expiresAt;
}
