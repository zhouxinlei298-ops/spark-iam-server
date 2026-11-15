package com.github.sparkzxl.oauth.administration.principal.application.model;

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
 * 工作台首屏概览 VO。
 *
 * @author zhouxinlei
 * @since 2026-08-22
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "WorkspaceOverviewVO", description = "工作台首屏概览VO对象")
public class WorkspaceOverviewVO implements Serializable {

    private static final long serialVersionUID = 4758927944396624510L;

    @ApiModelProperty(value = "用户数量")
    private Long userCount;

    @ApiModelProperty(value = "组织数量")
    private Long organizationCount;

    @ApiModelProperty(value = "应用数量")
    private Long applicationCount;

    @ApiModelProperty(value = "角色数量")
    private Long roleCount;
}
