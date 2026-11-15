package com.github.sparkzxl.oauth.iam.authorization.application.model.typed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 一次性验证码证明请求。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 15:00:00
 */
@Setter
@Getter
@JsonIgnoreProperties
public final class OtpVerificationProofDTO extends VerificationProofDTO {

    private String value;

}
