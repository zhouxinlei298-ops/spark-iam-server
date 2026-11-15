package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import javax.validation.constraints.NotNull;
import lombok.Data;

/**
 * 组用户保存DTO
 *
 * @author zhouxinlei
 * @since 2021-08-08 17:14:35
 */
@Data
@ApiModel(value = "GroupUserSaveDTO", description = "组用户保存DTO")
public class GroupUserSaveDTO implements Serializable {

    private static final long serialVersionUID = 623008391887339964L;
    @ApiModelProperty("用户组id")
    @NotNull(message = "用户组ID不能为空")
    private Long groupId;

    @ApiModelProperty("用户ID列表")
    private List<Long> userIds;
}
