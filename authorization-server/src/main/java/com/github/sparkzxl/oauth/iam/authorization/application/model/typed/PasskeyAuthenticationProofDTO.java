package com.github.sparkzxl.oauth.iam.authorization.application.model.typed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * WebAuthn assertion 证明请求。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 15:00:00
 */
@Setter
@Getter
@JsonIgnoreProperties
public final class PasskeyAuthenticationProofDTO extends AuthenticationProofDTO {

    private String challengeId;
    private String id;
    private String rawId;
    private String clientDataJson;
    private String authenticatorData;
    private String signature;
    private String userHandle;

}
