package org.apollo.oauth.administration.api.sociallogin;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 第三方登录应用结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThirdLoginApplicationResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private String status;
    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private Integer expiresIn;
    private String scope;
    private String idToken;
    private String userId;
    private String username;
    private String userCode;
    private String userType;
    private String userTypeName;
    private String name;
    private String nickname;
    private String email;
    private String phoneNumber;
    private Boolean enabled;
}
