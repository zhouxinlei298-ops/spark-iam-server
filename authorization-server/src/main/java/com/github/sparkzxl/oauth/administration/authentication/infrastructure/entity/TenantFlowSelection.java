package com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户Flow选择状态
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_flow_selection")
@ApiModel(value = "TenantFlowSelection对象", description = "租户Flow选择状态")
public class TenantFlowSelection implements Serializable {

    private static final long serialVersionUID = -804978014592244020L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("Flow 类型")
    @TableField("flow_type")
    private String flowType;

    @ApiModelProperty("INHERIT_DEFAULT | CUSTOM")
    @TableField("selection_mode")
    private String selectionMode;

    @ApiModelProperty("CUSTOM 时必填")
    @TableField("custom_flow_key")
    private String customFlowKey;

    @ApiModelProperty("乐观锁")
    @TableField("lock_version")
    private Integer lockVersion;

    @TableField("changed_by")
    private Long changedBy;

    @TableField("changed_at")
    private LocalDateTime changedAt;
}
