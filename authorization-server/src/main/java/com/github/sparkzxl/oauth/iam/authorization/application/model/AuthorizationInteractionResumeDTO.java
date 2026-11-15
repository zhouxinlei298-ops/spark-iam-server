package com.github.sparkzxl.oauth.iam.authorization.application.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import com.github.sparkzxl.oauth.iam.authorization.application.model.typed.AuthorizationInteractionCommandDTO;

import java.io.Serializable;

/**
 * <p>
 * 统一授权交互恢复请求，支持 typed command 与既有同意决策。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-07-18
 */
@Getter
@Setter
@JsonIgnoreProperties
public class AuthorizationInteractionResumeDTO extends StrictAuthorizationInteractionDTO implements Serializable {

    private static final long serialVersionUID = -1065828531909088481L;
    private String interactionId;
    private String csrfToken;
    private AuthorizationInteractionCommandDTO command;
    private Boolean consent;
}
