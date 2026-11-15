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
 * API资源目录
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_api_resource")
@ApiModel(value = "ApiResource对象", description = "API资源目录")
public class ApiResource implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("所属租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("全局唯一的规范化绝对资源URI")
    @TableField("resource_indicator")
    private String resourceIndicator;

    @ApiModelProperty("管理面默认受众建议，不作为运行期隐式回退")
    @TableField("default_audience")
    private String defaultAudience;

    @ApiModelProperty("资源展示名")
    @TableField("display_name")
    private String displayName;

    @ApiModelProperty("资源业务类型")
    @TableField("resource_type")
    private String resourceType;

    @ApiModelProperty("资源范围：TENANT租户私有，PLATFORM平台共享")
    @TableField("resource_scope")
    private String resourceScope;

    @ApiModelProperty("是否启用；停用时失败关闭")
    @TableField("enabled")
    private Boolean enabled;

    @ApiModelProperty("配置版本，管理修改时CAS递增")
    @TableField("version")
    private Long version;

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
