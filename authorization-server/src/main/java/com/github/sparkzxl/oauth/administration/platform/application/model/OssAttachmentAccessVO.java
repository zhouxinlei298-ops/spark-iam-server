package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 附件鉴权后的短期访问地址，业务仅持久化附件ID。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel("附件短期访问地址")
public class OssAttachmentAccessVO {

    @ApiModelProperty("附件ID")
    private Long attachmentId;

    @ApiModelProperty("短期访问地址，不应持久化")
    private String url;

    @ApiModelProperty("地址到期时间，Unix毫秒时间戳")
    private Long expiresAt;
}
