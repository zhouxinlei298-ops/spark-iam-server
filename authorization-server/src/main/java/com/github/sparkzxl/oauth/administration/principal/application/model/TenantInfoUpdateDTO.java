package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.github.sparkzxl.log.annotation.OptLogParam;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户信息更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "TenantInfoUpdateDTO", description = "租户信息更新对象")
public class TenantInfoUpdateDTO implements Serializable {

    private static final long serialVersionUID = 5214280857293246954L;
    @ApiModelProperty(value = "主键", example = "1")
    private Long id;

    @ApiModelProperty("租户id")
    @OptLogParam("tenantId")
    private String tenantId;

    @ApiModelProperty("名称")
    @OptLogParam("name")
    private String name;

    @ApiModelProperty(value = "地址")
    private String address;

    @ApiModelProperty(value = "访问地址")
    private String accessUrl;

    @ApiModelProperty(value = "联系人")
    private String contact;

    @ApiModelProperty(value = "邮箱")
    private String email;

    @ApiModelProperty(value = "手机号")
    private String phoneNumber;

    @ApiModelProperty("状态 0禁用,1启用")
    private Boolean status;

    @ApiModelProperty("过期时间")
    private LocalDateTime expirationDateTime;

}
