package com.github.sparkzxl.oauth.administration.principal.application.model;

import lombok.Getter;
import lombok.Setter;

/**
 * 匿名动作恢复只接收流程与所需动作，Cookie/CSRF 通过专属 HTTP 证明传入。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Getter
@Setter
public class PublicAccountRecoverDTO extends StrictPublicRegistrationDTO {
    private String flowId;
    private String action;
}
