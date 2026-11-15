package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 模板配置更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "TemplateUpdateDTO", description = "模板配置更新对象")
public class TemplateUpdateDTO implements Serializable {

    private static final long serialVersionUID = -7849892606634082335L;
    @ApiModelProperty(value = "主键", example = "1")
    private Long id;

    @ApiModelProperty(value = "模板id")
    private String templateId;

    @ApiModelProperty(value = "模板code")
    private String templateCode;

    @ApiModelProperty(value = "模板名称")
    private String templateName;

    @ApiModelProperty(value = "排序", example = "1")
    private Integer sort;

    @ApiModelProperty("状态 0禁用,1启用")
    private Boolean status;

}
