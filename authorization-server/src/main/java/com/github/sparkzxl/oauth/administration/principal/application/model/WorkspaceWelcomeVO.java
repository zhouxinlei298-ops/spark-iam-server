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
 * 欢迎页统计VO对象
 *
 * @author zhouxinlei
 * @since 2026-06-18
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "WorkspaceWelcomeVO", description = "欢迎页统计VO对象")
public class WorkspaceWelcomeVO implements Serializable {

    private static final long serialVersionUID = 1851694337247253667L;

    @ApiModelProperty(value = "用户数量")
    private Long userCount;

    @ApiModelProperty(value = "组织数量")
    private Long organizationCount;

    @ApiModelProperty(value = "应用数量")
    private Long applicationCount;

    @ApiModelProperty(value = "角色数量")
    private Long roleCount;
}
