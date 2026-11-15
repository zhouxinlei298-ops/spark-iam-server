package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 地区表DTO对象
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
@ApiModel(value = "AreaDTO", description = "地区表DTO对象")
public class AreaDTO implements Serializable {

    private static final long serialVersionUID = 6067612328647081693L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty("行政区划编码")
    private String value;

    @ApiModelProperty("行政区划编码集合")
    private List<String> valueList;

    @ApiModelProperty("行政区划名称")
    private String label;

    @ApiModelProperty("上级行政区划编码")
    private String pid;

    @ApiModelProperty("行政区划级别 0:国家 1:省份/直辖市 2:地市 3:区/县 4:街道/乡镇 5:村")
    private Integer level;

    @ApiModelProperty("标准行政区划编码(12位)")
    private String universalStandardCode;

    @ApiModelProperty("排序")
    private Integer sort;

    @ApiModelProperty("是否过期（0：未过期，1：已过期）")
    private Integer isExpire;

    @ApiModelProperty("是否自定义（0：国标，1：自定义）")
    private Integer isCustom;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

}
