package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用VO对象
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
@ApiModel(value = "ApplicationVO", description = "应用信息VO对象")
public class ApplicationVO implements Serializable {

    private static final long serialVersionUID = 5187505074370431146L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty("应用ID")
    private String appId;

    @ApiModelProperty("应用秘钥")
    private String appSecret;

    @ApiModelProperty("应用名称")
    private String appName;

    @ApiModelProperty("应用地址")
    private String appUrl;

    @ApiModelProperty("应用图标地址")
    private String icon;

    @ApiModelProperty("应用类型 SERVER:服务应用;APP:手机应用;PC:PC网页应用;WAP:手机网页应用")
    private String appType;

    @ApiModelProperty("应用类型名称")
    private String appTypeName;

    @ApiModelProperty("应用简介")
    private String describe;

    @ApiModelProperty("状态 0禁用,1启用")
    private Boolean status;

    /**
     * 获取状态名称。
     *
     * @return 字符串结果
     */
    public String getStatusName() {
        return this.status ? "启用" : "禁用";
    }

}
