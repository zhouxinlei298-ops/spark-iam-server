package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用DTO对象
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
@ApiModel(value = "ApplicationDTO", description = "应用信息DTO对象")
public class ApplicationDTO implements Serializable {

    private static final long serialVersionUID = -2496425297603617441L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty("应用ID")
    private String appId;

    @ApiModelProperty("应用名称")
    private String appName;

    @ApiModelProperty("应用地址")
    private String appUrl;

    @ApiModelProperty("应用图标地址")
    private String icon;

    @ApiModelProperty("应用类型 SERVER:服务应用;APP:手机应用;PC:PC网页应用;WAP:手机网页应用")
    private String appType;

    @ApiModelProperty("应用简介")
    private String describe;

}
