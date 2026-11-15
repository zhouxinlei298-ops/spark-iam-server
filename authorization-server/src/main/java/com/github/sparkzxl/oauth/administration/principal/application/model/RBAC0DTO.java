package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * RBAC0基本模型(用户-角色-权限模型)数据
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:26:03
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "RBAC0DTO对象", description = "RBAC0基本模型(用户-角色-权限模型)")
public class RBAC0DTO implements Serializable {

    private static final long serialVersionUID = 847726715077948723L;
    @ApiModelProperty("组织信息ID")
    private Long organizationId;

    @ApiModelProperty("统一社会信用代码")
    private String socialCreditCode;

    @ApiModelProperty("角色ID集合")
    private List<Long> roleIdList;

    @ApiModelProperty("岗位ID集合")
    private List<Long> stationIdList;


}
