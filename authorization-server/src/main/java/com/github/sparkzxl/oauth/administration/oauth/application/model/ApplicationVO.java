package com.github.sparkzxl.oauth.administration.oauth.application.model;

import com.fasterxml.jackson.annotation.JsonInclude;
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

    /**
     * 当前有效客户端密钥的明文镜像（ADR-0018）。只有详情出口经读时门控后回显；
     * 分页与列表不下发本字段（置空即不序列化），列表场景的密钥只能通过附件下载获取。
     */
    @ApiModelProperty("当前有效客户端密钥明文（仅详情回显；分页 / 列表不下发）")
    @JsonInclude(JsonInclude.Include.NON_NULL)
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
