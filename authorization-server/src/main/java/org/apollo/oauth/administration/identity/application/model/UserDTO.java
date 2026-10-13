package org.apollo.oauth.administration.identity.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.administration.shared.domain.model.dto.CustomDTO;
import org.apollo.protection.sdk.spring.ProtectedExactCondition;

/**
 * <p>
 * 用户信息DTO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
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
}
