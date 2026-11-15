package com.github.sparkzxl.oauth.iam.authorization.application.model.typed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 完成主体认证命令请求。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 15:00:00
 */
@Setter
@Getter
@JsonIgnoreProperties
public final class AuthenticationCompleteCommandDTO extends AuthorizationInteractionCommandDTO {

    private String method;
    private AuthenticationProofDTO proof;

    /**
     * {@inheritDoc}
     */
    @Override
    public void clear() {
        if (proof instanceof PasswordAuthenticationProofDTO) {
            ((PasswordAuthenticationProofDTO) proof).clear();
        }
    }
}
