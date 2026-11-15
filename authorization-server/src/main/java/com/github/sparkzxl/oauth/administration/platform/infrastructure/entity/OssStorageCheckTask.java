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
 * OSS存储检查任务
 *
 * @author zhouxinlei
 * @see Serializable
 * @since 2026-10-06 15:28:24
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_oss_storage_check_task")
@ApiModel(value = "OssStorageCheckTask对象", description = "OSS存储检查任务")
public class OssStorageCheckTask implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("幂等操作标识")
    @TableField("operation_id")
    private String operationId;

    @ApiModelProperty("存储配置ID")
    @TableField("config_id")
    private Long configId;

    @ApiModelProperty("检查配置版本号")
    @TableField("config_revision")
    private Long configRevision;

    @ApiModelProperty("检查操作类型（编码见字段说明）")
    @TableField("operation_type")
    private String operationType;

    @ApiModelProperty("任务状态（编码见字段说明）")
    @TableField("status")
    private String status;

    @ApiModelProperty("供应商能力（UNKNOWN/SUPPORTED/UNSUPPORTED）")
    @TableField("capability")
    private String capability;

    @ApiModelProperty("脱敏检查结果（JSON）")
    @TableField("result_json")
    private String resultJson;

    @ApiModelProperty("待清理测试对象键")
    @TableField("cleanup_object_key")
    private String cleanupObjectKey;

    @ApiModelProperty("脱敏错误码")
    @TableField("error_code")
    private String errorCode;

    @ApiModelProperty("开始时间（UTC，毫秒）")
    @TableField("started_at")
    private LocalDateTime startedAt;

    @ApiModelProperty("完成时间（UTC，毫秒）")
    @TableField("finished_at")
    private LocalDateTime finishedAt;

    @ApiModelProperty("租约持有实例")
    @TableField("lock_owner")
    private String lockOwner;

    @ApiModelProperty("租约到期时间（UTC，毫秒）")
    @TableField("locked_until")
    private LocalDateTime lockedUntil;

    @ApiModelProperty("递增防护令牌")
    @TableField("fencing_token")
    private Long fencingToken;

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
