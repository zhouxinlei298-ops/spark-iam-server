package com.github.sparkzxl.oauth.administration.oauth.application.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.github.sparkzxl.log.annotation.OptLogParam;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.*;
import lombok.experimental.Accessors;

import javax.validation.constraints.NotEmpty;
import java.io.Serializable;

/**
 * <p>
 * 应用保存对象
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
@ApiModel(value = "ApplicationSaveDTO", description = "应用信息保存对象")
public class ApplicationSaveDTO implements Serializable {

    private static final long serialVersionUID = 1693094969742795504L;

    @ApiModelProperty("应用标识（OAuth Client ID），留空自动生成，全局唯一且创建后不可修改")
    private String appId;

    /**
     * 请求键只由 HTTP 边界注入，不作为业务请求体契约，也不映射到持久化模型。
     */
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String requestKey;

    @ApiModelProperty("所属租户ID")
    @OptLogParam("tenantId")
    private String tenantId;

    @ApiModelProperty("应用名称")
    @NotEmpty(message = "应用名称不能为空")
    @OptLogParam("appName")
    private String appName;

    @ApiModelProperty("应用地址")
    @NotEmpty(message = "应用地址不能为空")
    private String appUrl;

    @ApiModelProperty("应用图标地址")
    private String icon;

    @ApiModelProperty("应用类型 SERVER:服务应用;APP:手机应用;PC:PC网页应用;WAP:手机网页应用")
    @NotEmpty(message = "应用类型不能为空")
    private String appType;

    @ApiModelProperty("应用简介")
    private String describe;

    @ApiModelProperty("状态 0禁用,1启用")
    private Boolean status;

    /**
     * 显式登录回调集合，空白分隔。
     */
    private String redirectUri;
    /**
     * 显式注销回调集合，空白分隔。
     */
    private String logoutRedirectUri;
    /**
     * 初始化分组，仅用于计划与预览，不持久化。
     */
    private String bootstrapGroup;
}
