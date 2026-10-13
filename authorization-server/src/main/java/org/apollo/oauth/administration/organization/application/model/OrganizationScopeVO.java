package org.apollo.oauth.administration.organization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 组织范围VO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-09-16
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "OrganizationScopeVO", description = "组织范围VO对象")
public class OrganizationScopeVO implements Serializable {

    private static final long serialVersionUID = -5703232651233240815L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "组织ID", example = "1")
    private Long organizationId;

    @ApiModelProperty(value = "组织类型")
    private String scopeType;

    @ApiModelProperty(value = "范围ID")
    private Long scopeId;

    @ApiModelProperty(value = "范围组织数据")
    private OrganizationVO organization;

}
