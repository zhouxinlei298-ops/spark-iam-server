package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户邮件配置更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(exclude = "password")
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "TenantEmailConfigUpdateDTO", description = "租户邮件配置更新对象")
public class TenantEmailConfigUpdateDTO implements Serializable {

    private static final long serialVersionUID = 2056994063460339756L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "SMTP地址")
    private String smtpHost;

    @ApiModelProperty(value = "SMTP端口", example = "1")
    private Integer smtpPort;

    @ApiModelProperty(value = "SMTP账号")
    private String username;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @ApiModelProperty(value = "SMTP密码；留空时保留已保存密码", access = "writeOnly")
    private String password;

    @ApiModelProperty(value = "加密方式")
    private String encryption;

    @ApiModelProperty(value = "发件人地址")
    private String fromAddress;

    @ApiModelProperty(value = "是否启用", example = "1")
    private Boolean enabled;

}
