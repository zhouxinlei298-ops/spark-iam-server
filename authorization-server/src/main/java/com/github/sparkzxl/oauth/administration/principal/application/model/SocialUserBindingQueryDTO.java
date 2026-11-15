package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 标准社交绑定分页查询条件。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@ApiModel(value = "SocialUserBindingQueryDTO", description = "标准社交绑定分页查询条件")
public class SocialUserBindingQueryDTO implements Serializable {

    private static final long serialVersionUID = 8127276364382692757L;

    @ApiModelProperty("供应商配置 ID")
    private Long providerConfigId;

    @ApiModelProperty("绑定的本地用户 ID")
    private Long boundUserId;

    @ApiModelProperty("供应商目录编码")
    private String providerCode;

    @ApiModelProperty("绑定状态")
    private Boolean status;

    @ApiModelProperty("绑定时间起点")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime boundFrom;

    @ApiModelProperty("绑定时间终点")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime boundTo;
}
