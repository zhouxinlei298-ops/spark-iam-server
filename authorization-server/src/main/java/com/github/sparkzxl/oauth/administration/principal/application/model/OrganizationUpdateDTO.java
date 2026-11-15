package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import lombok.*;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.model.dto.CustomDTO;

/**
 * <p>
 * 组织更新对象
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
@ApiModel(value = "OrganizationUpdateDTO", description = "组织更新对象")
public class OrganizationUpdateDTO extends CustomDTO<Long> implements Serializable {

    private static final long serialVersionUID = -7658463283849564407L;
    @ApiModelProperty(value = "名称")
    @NotEmpty(message = "名称不能为空")
    private String label;

    @ApiModelProperty(value = "简称")
    private String abbreviation;

    @ApiModelProperty(value = "组织类型")
    @NotEmpty(message = "组织类型不能为空")
    private String organizationType;

    @ApiModelProperty(value = "组织类型名称")
    private String organizationTypeName;

    @ApiModelProperty(value = "parentId", example = "1")
    private Long parentId;

    @ApiModelProperty(value = "排序", example = "1")
    private Integer sort;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

    @ApiModelProperty(value = "描述")
    private String describe;

    @ApiModelProperty(value = "是否校验名称")
    private Boolean checkLabel;

}
