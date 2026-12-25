package com.github.sparkzxl.oauth.administration.oauth.application.model;

import java.time.LocalDateTime;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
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
    @NotNull(message = "到期时间不能为空")
    private LocalDateTime expiresAt;
}
