package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 自增序列DTO对象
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
@ApiModel(value = "AutoSegmentSequenceDTO", description = "自增序列DTO对象")
public class AutoSegmentSequenceDTO implements Serializable {

    private static final long serialVersionUID = 2219831309543854247L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "类型")
    private String type;

    @ApiModelProperty(value = "当前id值", example = "1")
    private Long maxId;

    @ApiModelProperty(value = "步长", example = "1")
    private Integer step;

    @ApiModelProperty(value = "描述")
    private String description;

}
