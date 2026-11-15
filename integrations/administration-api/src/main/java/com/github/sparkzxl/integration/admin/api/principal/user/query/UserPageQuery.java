package com.github.sparkzxl.integration.admin.api.principal.user.query;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.github.sparkzxl.integration.admin.api.shared.query.AttributeCondition;

/**
 * 用户分页查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 * @see RBACDataQuery
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserPageQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private long current;
    private long size;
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
    /** 扩展属性查询条件。 */
    private List<AttributeCondition> conditionList;
    /** RBAC权限模型查询条件。 */
    private RBACDataQuery rbacDataQuery;
    /** 是否返回RBAC权限模型数据；与rbacDataQuery相互独立。 */
    private Boolean rbacDataEnabled;
}
