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
 * OSS发布目标配置挂载
 *
 * @author zhouxinlei
 * @see Serializable
 * @since 2026-10-06 22:02:58
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_oss_publication_config")
@ApiModel(value = "OssPublicationConfig对象", description = "OSS发布目标配置挂载")
public class OssPublicationConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("发布目标ID")
    @TableField("target_id")
    private Long targetId;

    @ApiModelProperty("挂载存储配置ID")
    @TableField("config_id")
    private Long configId;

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
