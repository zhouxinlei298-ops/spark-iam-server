package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.model.dto.CustomDTO;

/**
 * <p>
 * 岗位信息DTO对象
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
@ApiModel(value = "StationDTO", description = "岗位信息DTO对象")
public class StationDTO extends CustomDTO<Long> implements Serializable {

    private static final long serialVersionUID = -351307121072897980L;
    @ApiModelProperty("ID列表")
    private List<Long> idList;

    @ApiModelProperty("类型")
    private String type;

    @ApiModelProperty("编码")
    private String code;

    @ApiModelProperty(value = "名称")
    private String name;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

    @ApiModelProperty(value = "描述")
    private String describe;

}
