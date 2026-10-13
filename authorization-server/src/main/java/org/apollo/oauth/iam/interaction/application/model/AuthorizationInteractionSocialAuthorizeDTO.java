package org.apollo.oauth.iam.interaction.application.model;

import lombok.Getter;
import lombok.Setter;

/**
 * 授权交互社交Authorize请求参数。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Getter
@Setter
public class AuthorizationInteractionSocialAuthorizeDTO extends StrictAuthorizationInteractionDTO {

    private String interactionId;
    private String csrfToken;
    private String providerId;
}
