package org.apollo.oauth.administration.api.sociallogin;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 第三方登录用户结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThirdLoginUserResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String tenantId;
    private List<ThirdLoginUserBinding> bindings;
    private String userData;
    private String userIds;
    private String platform;
    private String uuid;
    private String userName;
    private String nickName;
    private String mobile;
    private String gender;
    private String avatar;
    private String location;
    private String email;
    private String additional;
    private Boolean activeStatus;
    private Boolean status;
    private LocalDateTime createdAt;
    private Long createdBy;
    private LocalDateTime updatedAt;
    private Long updatedBy;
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
}
