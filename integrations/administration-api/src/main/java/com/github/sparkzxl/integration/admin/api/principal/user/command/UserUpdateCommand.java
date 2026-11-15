package com.github.sparkzxl.integration.admin.api.principal.user.command;

import com.github.sparkzxl.integration.admin.api.principal.access.ref.RBACAssignmentRef;

import java.io.Serializable;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户更新命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserUpdateCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String userType;
    private String rbacModel;
    private String username;
    private String name;
    private String nickname;
    private String email;
    private String birthdate;
    private String gender;
    private String phoneNumber;
    private String address;
    private String avatar;
    private Integer positionStatus;
    private Boolean status;
    private String hmac;
    private RBACAssignmentRef rbacData;

    /**
     * 扩展属性；按键合并语义：只覆盖传入的键，未传键保持原值。
     */
    private Map<String, Object> customData;
}
