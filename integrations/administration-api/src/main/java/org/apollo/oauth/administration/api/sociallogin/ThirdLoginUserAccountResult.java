package org.apollo.oauth.administration.api.sociallogin;

import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 第三方登录用户账号结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThirdLoginUserAccountResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long bindingId;
    private String tenantId;
    private String callbackId;
    private Long userId;
    private String platform;
    private String uuid;
    private String userName;
    private String nickName;
    private String mobile;
    private Boolean activeStatus;
    private Boolean status;
    private String account;
    private String userType;
    private String employeeCode;
    private String idType;
    private String idNum;
    private String companyName;
    private String creditCode;
    private String attnName;
    private String attnPhone;
    private String legalPerson;
    private String companyType;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
