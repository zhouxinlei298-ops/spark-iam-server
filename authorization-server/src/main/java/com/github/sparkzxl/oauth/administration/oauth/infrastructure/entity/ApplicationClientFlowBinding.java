package com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity;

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
 * 客户端Flow绑定
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:32:48
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_application_client_flow_binding")
@ApiModel(value = "ApplicationClientFlowBinding对象", description = "客户端Flow绑定")
public class ApplicationClientFlowBinding implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("客户端ID")
    @TableField("client_id")
    private String clientId;

    @ApiModelProperty("Flow 类型")
    @TableField("flow_type")
    private String flowType;

    @ApiModelProperty("INHERIT_TENANT | INHERIT_DEFAULT | CUSTOM")
    @TableField("selection_mode")
    private String selectionMode;

    @ApiModelProperty("CUSTOM 时必填")
    @TableField("custom_flow_key")
    private String customFlowKey;

    @ApiModelProperty("乐观锁")
    @TableField("lock_version")
    private Integer lockVersion;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
