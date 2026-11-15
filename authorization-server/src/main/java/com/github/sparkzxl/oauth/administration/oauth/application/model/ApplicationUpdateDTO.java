package com.github.sparkzxl.oauth.administration.oauth.application.model;

import com.github.sparkzxl.log.annotation.OptLogParam;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用更新对象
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
@ApiModel(value = "ApplicationUpdateDTO", description = "应用信息更新对象")
public class ApplicationUpdateDTO implements Serializable {

    private static final long serialVersionUID = 6634085185276104302L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty("应用名称")
    @OptLogParam("appName")
    private String appName;

    @ApiModelProperty("应用地址")
    private String appUrl;

    @ApiModelProperty("应用图标地址")
    private String icon;

    @ApiModelProperty("应用简介")
    private String describe;

    @ApiModelProperty("状态 0禁用,1启用")
    private Boolean status;

}
