package com.github.sparkzxl.integration.admin.api.principal.user.query;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserQuery implements Serializable {

    private static final long serialVersionUID = 5354840338901594379L;
    private String userType;
    private String userCode;
    private List<Long> userIdList;
    private String username;
    private String name;
    private String nickname;
    private Long stationId;
    private String email;
    private String birthdate;
    private String gender;
    private String phoneNumber;
    private String address;
    private String avatar;
    private Boolean status;
    private Integer positionStatus;
}
