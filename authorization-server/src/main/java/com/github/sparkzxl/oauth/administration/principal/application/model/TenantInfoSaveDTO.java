package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.github.sparkzxl.oauth.administration.platform.application.model.TenantOssBootstrapDTO;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.github.sparkzxl.log.annotation.OptLogParam;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import javax.validation.Valid;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户信息保存对象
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
@ApiModel(value = "TenantInfoSaveDTO", description = "租户信息保存对象")
public class TenantInfoSaveDTO implements Serializable {

    private static final long serialVersionUID = 2997163477526519284L;
    @ApiModelProperty("租户id")
    @OptLogParam("tenantId")
    private String tenantId;

    /**
     * 请求键只由 HTTP 边界注入，用于派生自动租户标识和聚合内应用分支；不映射到持久化模型。
     */
    @JsonIgnore
    @ApiModelProperty(hidden = true)
    private String requestKey;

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

    @ApiModelProperty("管理员初始化配置")
    @Valid
    private TenantAdminBootstrapDTO admin;

    @ApiModelProperty("应用初始化配置")
    @Valid
    private List<TenantBootstrapApplicationDTO> applications;

    @ApiModelProperty("OSS初始化配置")
    @Valid
    private TenantOssBootstrapDTO oss;

}
