package com.github.sparkzxl.integration.admin.api.principal.user.result;

import com.github.sparkzxl.integration.admin.api.principal.access.ref.RBACRef;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResult implements Serializable {

    private static final long serialVersionUID = 1420376921897447245L;
    private Long id;
    private String userCode;
    private String userType;
    private String userTypeName;
    private String rbacModel;
    private String rbacModelName;
    private String username;
    private String name;
    private String nickname;
    /**
     * 邮箱掩码值；普通安全读取恒为掩码（无投影主体为 null），明文仅经
     * {@code ProtectedFieldRevealAdministrationOperations} 揭示门获取并留审计。
     */
    private String emailMasked;
    private Boolean emailVerified;
    private String birthdate;
    private String gender;
    /**
     * 手机号掩码值；普通安全读取恒为掩码（无投影主体为 null），明文仅经
     * {@code ProtectedFieldRevealAdministrationOperations} 揭示门获取并留审计。
     */
    private String phoneNumberMasked;
    private Boolean phoneNumberVerified;
    private String address;
    private String avatar;
    private Integer positionStatus;
    private String positionStatusName;
    private Boolean status;
    private String statusName;
    private RBACRef rbacData;
    private Long organizationCount;
    private LocalDateTime createdAt;
    private Map<String, Object> customData;
}
