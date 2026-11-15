package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectionOwnerType;
import com.github.sparkzxl.oauth.administration.shared.domain.model.dto.CustomDTO;
import com.github.sparkzxl.protection.sdk.spring.ProtectedExactCondition;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria;

/**
 * <p>
 * 用户信息DTO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 * @see RbacDataCriteria
 * @see UserPageVO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "UserDTO", description = "用户信息DTO对象")
public class UserDTO extends CustomDTO<Long> implements Serializable {

    private static final long serialVersionUID = -3000717886257164339L;
    @ApiModelProperty("用户类型")
    private String userType;

    @ApiModelProperty("用户编号")
    private String userCode;

    @ApiModelProperty("用户ID列表")
    private List<Long> userIdList;

    @ApiModelProperty("账号")
    private String username;

    @ApiModelProperty("用户姓名")
    private String name;

    @ApiModelProperty("昵称")
    private String nickname;

    @ApiModelProperty("邮箱")
    @ToString.Exclude
    @ProtectedExactCondition(ownerType = ProtectionOwnerType.Code.USER, fieldCode = ProtectedFieldCode.USER_EMAIL)
    private String email;

    @ApiModelProperty("生日")
    private String birthdate;

    @ApiModelProperty("性别")
    private String gender;

    @ApiModelProperty("手机号")
    @ToString.Exclude
    @ProtectedExactCondition(ownerType = ProtectionOwnerType.Code.USER, fieldCode = ProtectedFieldCode.USER_PHONE)
    private String phoneNumber;

    @ApiModelProperty("用户邮政编码,地址一个JSON")
    private String address;

    @ApiModelProperty("头像")
    private String avatar;

    @ApiModelProperty("职位状态:1.在职,2.请假,3.离职")
    private Integer positionStatus;

    @ApiModelProperty("状态 0禁用,1启用")
    private Boolean status;

    /**
     * RBAC 结构化查询条件；只控制过滤，不控制结果是否返回 RBAC 快照。
     */
    @ApiModelProperty("RBAC权限模型查询条件")
    private RbacDataCriteria rbacDataQuery;

    /**
     * 是否返回 RBAC 权限快照；与 {@link #rbacDataQuery} 相互独立。
     */
    @ApiModelProperty("是否返回RBAC权限模型数据")
    private Boolean rbacDataEnabled;
}
