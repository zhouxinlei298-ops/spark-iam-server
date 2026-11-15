package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.sparkzxl.core.entity.UploadFileModel;
import java.util.List;

import com.github.sparkzxl.log.annotation.OptLogParam;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBACDTO;
import com.github.sparkzxl.oauth.administration.shared.domain.model.dto.CustomDTO;

/**
 * <p>
 * 用户信息保存对象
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
@ApiModel(value = "UserSaveDTO", description = "用户信息保存对象")
public class UserSaveDTO extends CustomDTO<Long> implements Serializable {

    private static final long serialVersionUID = 7672691024859310574L;
    @ApiModelProperty("用户类型")
    @NotEmpty(message = "用户类型不能为空")
    private String userType;

    @ApiModelProperty("权限模型")
    @NotNull(message = "关联组织类型不能为空")
    private String rbacModel;

    @ApiModelProperty("账号")
    @NotEmpty(message = "账号不能为空")
    @OptLogParam("username")
    private String username;

    @ApiModelProperty("用户姓名")
    @NotEmpty(message = "用户姓名不能为空")
    @OptLogParam("name")
    private String name;

    @ApiModelProperty("昵称")
    private String nickname;

    @ApiModelProperty("密码")
    @NotEmpty(message = "密码不能为空")
    // A-14（2026-11-05）：WRITE_ONLY——请求体可绑定，@HttpRequestLog 的 Jackson 序列化不输出明文
    @JsonProperty(value = "password", access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    @ApiModelProperty("组织id")
    private Long organizationId;

    @ApiModelProperty("邮箱")
    private String email;

    @ApiModelProperty("生日")
    private String birthdate;

    @ApiModelProperty("性别")
    private String gender;

    @ApiModelProperty("手机号")
    private String phoneNumber;

    @ApiModelProperty("用户邮政编码,地址一个JSON")
    private String address;

    @ApiModelProperty("头像")
    private List<UploadFileModel> avatar;

    @ApiModelProperty("职位状态:1.在职,2.请假,3.离职")
    private Integer positionStatus;

    @ApiModelProperty("状态 0禁用,1启用")
    private Boolean status;

    @ApiModelProperty("权限模型数据信息")
    @NotNull(message = "权限模型数据不能为空")
    private RBACDTO rbacData;

}
