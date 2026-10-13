package org.apollo.oauth.administration.organization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 组织范围保存对象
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
@ApiModel(value = "OrganizationScopeSaveDTO", description = "组织范围保存对象")
public class OrganizationScopeSaveDTO implements Serializable {

    private static final long serialVersionUID = -6994877672895649655L;
    @ApiModelProperty(value = "组织ID", example = "1")
    @NotNull(message = "组织机构ID范围查询，组织ID不能为空")
    private Long organizationId;

    @ApiModelProperty(value = "组织类型")
    @NotEmpty(message = "范围类型不能为空")
    private String scopeType;

    @ApiModelProperty(value = "范围ID集合")
    @NotEmpty(message = "范围ID集合不能为空")
    private List<Long> scopeIds;

}
