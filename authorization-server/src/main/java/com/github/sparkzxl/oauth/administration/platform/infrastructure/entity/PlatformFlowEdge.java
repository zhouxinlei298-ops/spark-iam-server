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
 * 平台 Flow 的系统管理结果边。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_platform_flow_edge")
@ApiModel(value = "PlatformFlowEdge对象", description = "平台Flow系统管理结果边")
public class PlatformFlowEdge implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("flow_definition_id")
    private Long flowDefinitionId;

    @TableField("source_flow_node_key")
    private String sourceFlowNodeKey;

    @TableField("target_flow_node_key")
    private String targetFlowNodeKey;

    @TableField("route_directive")
    private String routeDirective;

    @TableField("system_managed")
    private Boolean systemManaged;

    @ApiModelProperty("SUCCESS | REJECTED | ERROR | SKIPPED")
    private String outcome;

    private String label;

    @TableField("sort_no")
    private Integer sortNo;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
