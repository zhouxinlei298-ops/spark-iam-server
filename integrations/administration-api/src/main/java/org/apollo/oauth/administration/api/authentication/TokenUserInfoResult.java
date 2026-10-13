package org.apollo.oauth.administration.api.authentication;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 令牌用户信息结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenUserInfoResult implements Serializable {

    private static final long serialVersionUID = 1095043809337022130L;
    private String id;
    private String userCode;
    private String userType;
    private String userTypeName;
    private String rbacModel;
    private String rbacModelName;
    private String username;
    private String name;
    private String nickname;
    private String email;
    private Boolean emailVerified;
    private String birthdate;
    private String gender;
    private String phoneNumber;
    private Boolean phoneNumberVerified;
    private String address;
    private String avatar;
    private Boolean status;
    private Long createdBy;
    private LocalDateTime createdAt;
    private Long updatedBy;
    private LocalDateTime updatedAt;
    private Map<String, Object> customData;
}
