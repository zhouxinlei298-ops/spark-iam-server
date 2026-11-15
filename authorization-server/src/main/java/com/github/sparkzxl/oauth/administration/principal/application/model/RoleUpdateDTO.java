package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.github.sparkzxl.log.annotation.OptLogParam;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.model.dto.CustomDTO;

/**
 * <p>
 * 角色信息更新对象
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
@ApiModel(value = "RoleUpdateDTO", description = "角色信息更新对象")
public class RoleUpdateDTO extends CustomDTO<Long> implements Serializable {

    private static final long serialVersionUID = -517611482753132691L;
    @ApiModelProperty(value = "编码")
    private String code;

    @ApiModelProperty("类型")
    private String type;

    @ApiModelProperty(value = "名称")
    @OptLogParam("name")
    private String name;

    @ApiModelProperty(value = "描述")
    private String describe;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

    @ApiModelProperty("编辑状态 0否,1是")
    private Boolean editStatus;

}
