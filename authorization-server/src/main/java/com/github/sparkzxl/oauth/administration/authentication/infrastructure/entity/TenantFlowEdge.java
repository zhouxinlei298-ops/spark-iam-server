package com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 租户 Flow 的系统管理结果边。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_flow_edge")
@ApiModel(value = "TenantFlowEdge对象", description = "租户Flow系统管理结果边")
public class TenantFlowEdge implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    @TableField("flow_definition_id")
    private Long flowDefinitionId;
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;
    @TableField("source_flow_node_key")
    private String sourceFlowNodeKey;
    @TableField("target_flow_node_key")
    private String targetFlowNodeKey;
    @TableField("route_directive")
    private String routeDirective;
    @TableField("system_managed")
    private Boolean systemManaged;
    private String outcome;
    private String label;
    @TableField("sort_no")
    private Integer sortNo;
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
