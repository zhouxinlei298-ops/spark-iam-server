package org.apollo.oauth.administration.api.authentication;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录MFA挑战结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginMfaChallengeResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean required;
    private String challengeId;
    private String mfaType;
    private String maskTarget;
    private int expiresIn;
}
