package com.github.sparkzxl.oauth.iam.authorization.application.model.typed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 浏览器提交的附加验证证明契约。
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
        @JsonSubTypes.Type(value = OtpVerificationProofDTO.class, name = "otp"),
        @JsonSubTypes.Type(value = RecoveryCodeVerificationProofDTO.class, name = "recovery_code")
})
@JsonIgnoreProperties
public abstract class VerificationProofDTO {

    private String kind;

}
