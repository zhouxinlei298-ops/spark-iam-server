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
 * 平台Flow定义
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_platform_flow_definition")
@ApiModel(value = "PlatformFlowDefinition对象", description = "平台Flow定义")
public class PlatformFlowDefinition implements Serializable {

    private static final long serialVersionUID = -6511565856156400351L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("平台逻辑 Flow 稳定键")
    @TableField("flow_key")
    private String flowKey;

    @ApiModelProperty("Flow 类型")
    @TableField("flow_type")
    private String flowType;

    @ApiModelProperty("从 1 递增")
    @TableField("version")
    private Integer version;

    @ApiModelProperty("DRAFT | PUBLISHED | RETIRED")
    @TableField("status")
    private String status;

    @ApiModelProperty("发布时必须为 1")
    @TableField("enabled")
    private Boolean enabled;

    @ApiModelProperty("当前生效版本标记：发布版本为 1，其余为 NULL")
    @TableField("current_published")
    private Boolean currentPublished;

    @ApiModelProperty("展示名称")
    @TableField("display_name")
    private String displayName;

    @ApiModelProperty("描述")
    @TableField("description")
    private String description;

    @ApiModelProperty("定义和 Execution 规范化摘要")
    @TableField("content_hash")
    private String contentHash;

    @ApiModelProperty("草稿乐观锁")
    @TableField("lock_version")
    private Integer lockVersion;

    @ApiModelProperty("草稿创建人")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("草稿创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("发布人")
    @TableField("published_by")
    private Long publishedBy;

    @ApiModelProperty("发布时间")
    @TableField("published_at")
    private LocalDateTime publishedAt;
}
