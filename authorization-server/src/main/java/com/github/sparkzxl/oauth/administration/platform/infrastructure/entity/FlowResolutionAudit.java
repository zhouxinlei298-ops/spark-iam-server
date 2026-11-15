package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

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
 * Flow解析审计
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_platform_flow_resolution_audit")
@ApiModel(value = "FlowResolutionAudit对象", description = "Flow解析审计")
public class FlowResolutionAudit implements Serializable {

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

    @ApiModelProperty("Flow来源")
    @TableField("source")
    private String source;

    @ApiModelProperty("Flow定义key")
    @TableField("flow_key")
    private String flowKey;

    @ApiModelProperty("Flow版本")
    @TableField("version")
    private Integer version;

    @ApiModelProperty("审计结果")
    @TableField("result")
    private String result;

    @ApiModelProperty("降级原因或错误描述")
    @TableField("reason")
    private String reason;

    @ApiModelProperty("请求追踪ID")
    @TableField("request_id")
    private String requestId;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
