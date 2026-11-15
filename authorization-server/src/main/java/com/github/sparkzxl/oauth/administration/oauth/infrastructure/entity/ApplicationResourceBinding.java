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
 * 应用资源受众绑定
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_application_resource_binding")
@ApiModel(value = "ApplicationResourceBinding对象", description = "应用资源受众绑定")
public class ApplicationResourceBinding implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("所属租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("应用标识")
    @TableField("app_id")
    private String appId;

    @ApiModelProperty("全局唯一的规范化绝对资源URI")
    @TableField("resource_indicator")
    private String resourceIndicator;

    @ApiModelProperty("显式受众覆盖；为空时使用resourceIndicator")
    @TableField("audience")
    private String audience;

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
