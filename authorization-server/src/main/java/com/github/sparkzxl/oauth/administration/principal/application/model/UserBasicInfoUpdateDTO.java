package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.github.sparkzxl.core.entity.UploadFileModel;
import java.util.List;

import com.github.sparkzxl.log.annotation.OptLogParam;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import lombok.*;
import lombok.experimental.Accessors;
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
@ApiModel(value = "UserBasicInfoUpdateDTO", description = "用户基本信息更新对象")
public class UserBasicInfoUpdateDTO extends CustomDTO<Long> implements Serializable {

    private static final long serialVersionUID = -1159374113939341330L;
    @ApiModelProperty("用户姓名")
    @NotEmpty(message = "用户姓名不能为空")
    @OptLogParam("name")
    private String name;

    @ApiModelProperty("昵称")
    @NotEmpty(message = "昵称不能为空")
    private String nickname;

    @ApiModelProperty("邮箱")
    @NotEmpty(message = "邮箱不能为空")
    private String email;

    @ApiModelProperty("性别")
    @NotEmpty(message = "性别不能为空")
    private String gender;

    @ApiModelProperty("用户邮政编码,地址一个JSON")
    private String address;

    @ApiModelProperty("头像")
    private List<UploadFileModel> avatar;

}
