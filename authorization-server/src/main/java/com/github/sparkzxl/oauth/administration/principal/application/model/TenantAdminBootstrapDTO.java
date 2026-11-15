package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * 新租户管理员初始化参数。
 *
 * <p>初始密码只允许从请求读取，禁止序列化回显或写入请求日志。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Accessors(chain = true)
@ToString
@ApiModel(value = "TenantAdminBootstrapDTO", description = "新租户管理员初始化参数")
public class TenantAdminBootstrapDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("管理员登录名")
    @NotBlank
    @Pattern(regexp = "^[a-zA-Z][a-zA-Z0-9_-]{2,63}$", message = "管理员登录名格式不正确")
    private String username;

    @ApiModelProperty("管理员初始密码")
    @NotBlank
    @ToString.Exclude
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;
}
