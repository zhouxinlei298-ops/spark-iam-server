package org.apollo.oauth.administration.organization.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 组织范围
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-09-16
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_organization_scope")
@ApiModel(value = "OrganizationScope对象", description = "组织范围")
public class OrganizationScope implements Serializable {

    private static final long serialVersionUID = 6751904044660561132L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("组织ID")
    @TableField("organization_id")
    private Long organizationId;

    @ApiModelProperty("组织类型")
    @TableField("scope_type")
    private String scopeType;

    @ApiModelProperty("范围ID")
    @TableField("scope_id")
    private Long scopeId;

}
