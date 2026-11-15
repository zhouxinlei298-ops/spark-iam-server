package com.github.sparkzxl.oauth.iam.authorization.application.model.typed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 授权交互 typed command 的浏览器契约。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 15:00:00
 */
@Setter
@Getter
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type", visible = true)
@JsonSubTypes({
        @JsonSubTypes.Type(value = AuthenticationBeginCommandDTO.class, name = "authentication.begin"),
        @JsonSubTypes.Type(value = AuthenticationCompleteCommandDTO.class, name = "authentication.complete"),
        @JsonSubTypes.Type(value = VerificationBeginCommandDTO.class, name = "verification.begin"),
        @JsonSubTypes.Type(value = VerificationCompleteCommandDTO.class, name = "verification.complete"),
        @JsonSubTypes.Type(value = VerificationResendCommandDTO.class, name = "verification.resend")
})
@JsonIgnoreProperties
public abstract class AuthorizationInteractionCommandDTO {

    private String type;

    /**
     * 擦除当前请求中的一次性证明材料；默认无材料。
     */
    public void clear() {
    }
}
