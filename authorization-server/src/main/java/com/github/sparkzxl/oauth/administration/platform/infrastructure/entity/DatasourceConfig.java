package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 数据源配置
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_datasource_config")
@ApiModel(value = "DatasourceConfig对象", description = "数据源配置")
public class DatasourceConfig implements Serializable {

    private static final long serialVersionUID = -3561601480608413117L;
    @ApiModelProperty(value = "主键", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("数据源编码")
    @TableField("code")
    private String code;

    @ApiModelProperty("数据源名称")
    @TableField("name")
    private String name;

    @ApiModelProperty("数据库类型（DatabaseType 枚举名）")
    @TableField("db_type")
    private String dbType;

    @ApiModelProperty("主机")
    @TableField("host")
    private String host;

    @ApiModelProperty("端口")
    @TableField("port")
    private Integer port;

    @ApiModelProperty("库名")
    @TableField("database_name")
    private String databaseName;

    @ApiModelProperty("数据源用户名")
    @TableField("username")
    private String username;

    @ApiModelProperty("数据源密码")
    @TableField("password")
    private String password;

    @ApiModelProperty("是否启用（1是0否）")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人id")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
