package com.github.sparkzxl.oauth.iam.authorization.application.model;

import javax.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 敏感操作上下文作废请求。
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Data
public class SensitiveOperationContextInvalidationDTO {

    /**
     * 待作废主体标识。
     */
    @NotBlank(message = "主体不能为空")
    private String subject;
}
