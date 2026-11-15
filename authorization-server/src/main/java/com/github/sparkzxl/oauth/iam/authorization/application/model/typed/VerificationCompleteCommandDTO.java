package com.github.sparkzxl.oauth.iam.authorization.application.model.typed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 完成附加验证命令请求。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 15:00:00
 */
@Setter
@Getter
@JsonIgnoreProperties
public final class VerificationCompleteCommandDTO extends AuthorizationInteractionCommandDTO {

    private String method;
    private VerificationProofDTO proof;

}
