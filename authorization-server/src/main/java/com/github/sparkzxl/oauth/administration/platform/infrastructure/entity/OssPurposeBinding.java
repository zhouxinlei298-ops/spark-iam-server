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
 * OSS用途绑定
 *
 * @author zhouxinlei
 * @see Serializable
 * @since 2026-10-06 15:28:24
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_oss_purpose_binding")
@ApiModel(value = "OssPurposeBinding对象", description = "OSS用途绑定")
public class OssPurposeBinding implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("授权消费服务编码")
    @TableField("service_code")
    private String serviceCode;

    @ApiModelProperty("作用域类型（PLATFORM平台、TENANT租户）")
    @TableField("scope_type")
    private String scopeType;

    @ApiModelProperty("作用域标识（平台为PLATFORM，租户为tenant_id）")
    @TableField("scope_id")
    private String scopeId;

    @ApiModelProperty("OSS用途编码（oss_purpose）")
    @TableField("purpose")
    private String purpose;

    @ApiModelProperty("存储配置ID")
    @TableField("config_id")
    private Long configId;

    @ApiModelProperty("绑定启用状态（0禁用、1启用）")
    @TableField("enabled")
    private Integer enabled;

    @ApiModelProperty("绑定版本号（递增）")
    @TableField("revision")
    private Long revision;

    @ApiModelProperty("乐观锁版本号")
    @TableField("version")
    private Long version;

    @ApiModelProperty("创建时间（UTC，毫秒）")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建主体标识")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private String createdBy;

    @ApiModelProperty("更新时间（UTC，毫秒）")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新主体标识")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private String updatedBy;
}
