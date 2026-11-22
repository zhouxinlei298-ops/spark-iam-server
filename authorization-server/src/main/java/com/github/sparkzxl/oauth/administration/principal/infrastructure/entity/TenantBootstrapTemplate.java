package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户初始化模板：新租户聚合初始化契约的平台级数据化存储
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-11-22 13:29:14
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_bootstrap_template")
@ApiModel(value = "TenantBootstrapTemplate对象", description = "租户初始化模板：新租户聚合初始化契约的平台级数据化存储")
public class TenantBootstrapTemplate implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID（雪花）")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户id：平台级配置，固定 master")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("模板编码：standard 为内置标准初始化模板")
    @TableField("template_code")
    private String templateCode;

    @ApiModelProperty("模板名称")
    @TableField("template_name")
    private String templateName;

    @ApiModelProperty("初始化计划内容 JSON，结构对齐 TenantBootstrapPlan：organizationGroups/roleGroups/stationGroups/masterRole/roles/admin/applications/templates/templateFields")
    @TableField("content")
    private String content;

    @ApiModelProperty("是否启用：1=启用（同一编码仅允许一行启用） 0=停用")
    @TableField("status")
    private Integer status;

    @ApiModelProperty("内容版本号：每次保存递增")
    @TableField("version")
    private Integer version;

    @ApiModelProperty("逻辑删除：0=正常 1=删除")
    @TableField("is_delete")
    @TableLogic
    private Integer isDelete;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
