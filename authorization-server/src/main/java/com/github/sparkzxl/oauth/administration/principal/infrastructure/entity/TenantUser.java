package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;

/**
 * 租户用户
 *
 * @author charles.zhou
 * @since 2020-08-02 22:02:47
 */
@Data
public class TenantUser implements Serializable {

    private static final long serialVersionUID = 2242292591943553542L;
    @ApiModelProperty("租户id")
    private String tenantId;

    @ApiModelProperty("用户数量")
    private Integer userCount;

}
