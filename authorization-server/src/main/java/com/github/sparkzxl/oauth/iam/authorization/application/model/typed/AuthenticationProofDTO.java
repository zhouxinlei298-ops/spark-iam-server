package com.github.sparkzxl.oauth.iam.authorization.application.model.typed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 浏览器提交的主体认证证明契约。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 15:00:00
 */
@Setter
@Getter
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind", visible = true)
@JsonSubTypes({
        @JsonSubTypes.Type(value = PasswordAuthenticationProofDTO.class, name = "password"),
        @JsonSubTypes.Type(value = PasskeyAuthenticationProofDTO.class, name = "webauthn_assertion"),
        @JsonSubTypes.Type(value = SocialAuthenticationProofDTO.class, name = "social_callback")
})
@JsonIgnoreProperties
public abstract class AuthenticationProofDTO {

    private String kind;

}
