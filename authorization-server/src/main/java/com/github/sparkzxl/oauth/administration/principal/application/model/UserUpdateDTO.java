package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.github.sparkzxl.log.annotation.OptLogParam;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import com.github.sparkzxl.core.entity.UploadFileModel;
import java.util.List;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBACDTO;
import com.github.sparkzxl.oauth.administration.shared.domain.model.dto.CustomDTO;

/**
 * <p>
 * 用户信息更新对象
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
@ApiModel(value = "UserUpdateDTO", description = "用户信息更新对象")
public class UserUpdateDTO extends CustomDTO<Long> implements Serializable {

    private static final long serialVersionUID = 2266063974442582470L;
    @ApiModelProperty("用户类型")
    private String userType;

    @ApiModelProperty("权限模型")
    @NotNull(message = "关联组织类型不能为空")
    private String rbacModel;

    @ApiModelProperty("账号")
    @OptLogParam("username")
    private String username;

    @ApiModelProperty("用户姓名")
    @OptLogParam("name")
    private String name;

    @ApiModelProperty("昵称")
    private String nickname;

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
    private RBACDTO rbacData;

    @ApiModelProperty("明确清空的受保护字段编码")
    private List<String> protectedClearFieldCodes;

}
