package com.github.sparkzxl.oauth.iam.authorization.application.model;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import lombok.Data;

/**
 * 敏感操作步进知识步（密码再验证）请求（0013 方案 §3.4）。
 *
 * @author zhouxinlei
 * @since 2026-11-13
 */
@Data
public class SensitiveOperationKnowledgeDTO {

    /**
     * 明文密码；经 BFF HTTPS 传输，端点 {@code @HttpRequestLog(request = false)} 不落日志。
     */
    @NotBlank(message = "密码不能为空")
    @Size(max = 128, message = "密码超出允许长度")
    private String password;
}
