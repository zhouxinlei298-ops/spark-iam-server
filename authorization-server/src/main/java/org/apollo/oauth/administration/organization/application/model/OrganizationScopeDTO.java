package org.apollo.oauth.administration.organization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 组织范围DTO对象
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
@ApiModel(value = "OrganizationScopeDTO", description = "组织范围DTO对象")
public class OrganizationScopeDTO implements Serializable {

    private static final long serialVersionUID = -2739042436991542102L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "组织ID", example = "1")
    private Long organizationId;

    @ApiModelProperty(value = "组织ID集合", example = "1")
    private List<Long> organizationIdList;

    @ApiModelProperty(value = "组织类型")
    private String scopeType;

    @ApiModelProperty(value = "范围ID")
    private Long scopeId;

    @ApiModelProperty(value = "是否查询关联数据")
    private Boolean associatedData;

}
