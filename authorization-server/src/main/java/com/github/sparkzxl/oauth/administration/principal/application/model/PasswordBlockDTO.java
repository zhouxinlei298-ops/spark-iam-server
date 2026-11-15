package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 密码拦截DTO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-08-29
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "PasswordBlockDTO", description = "密码拦截DTO对象")
public class PasswordBlockDTO implements Serializable {

    private static final long serialVersionUID = 96194986470910757L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "拦截名单")
    private String blockList;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;
}
