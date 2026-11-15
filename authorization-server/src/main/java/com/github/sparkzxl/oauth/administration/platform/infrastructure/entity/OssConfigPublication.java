package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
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
 * OSS配置发布任务
 *
 * @author zhouxinlei
 * @see Serializable
 * @since 2026-10-06 15:28:24
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_oss_config_publication")
@ApiModel(value = "OssConfigPublication对象", description = "OSS配置发布任务")
public class OssConfigPublication implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("发布目标ID")
    @TableField("target_id")
    private Long targetId;

    @ApiModelProperty("幂等请求标识")
    @TableField("request_id")
    private String requestId;

    @ApiModelProperty("快照模式版本号")
    @TableField("schema_version")
    private Integer schemaVersion;

    @ApiModelProperty("发布版本号（目标内递增）")
    @TableField("publication_version")
    private Long publicationVersion;

    @ApiModelProperty("发布快照（JSON，不含明文凭据）")
    @TableField("payload_json")
    private String payloadJson;

    @ApiModelProperty("发布快照摘要（SHA-256）")
    @TableField("payload_sha256")
    private String payloadSha256;

    @ApiModelProperty("发布状态（编码见字段说明）")
    @TableField("status")
    private String status;

    @ApiModelProperty("失败重试次数")
    @TableField("retry_count")
    private Integer retryCount;

    @ApiModelProperty("下次重试时间（UTC，毫秒）")
    @TableField(value = "next_retry_at", updateStrategy = FieldStrategy.IGNORED)
    private LocalDateTime nextRetryAt;

    @ApiModelProperty("发布确认时间（UTC，毫秒）")
    @TableField("published_at")
    private LocalDateTime publishedAt;

    @ApiModelProperty("脱敏错误码")
    @TableField(value = "error_code", updateStrategy = FieldStrategy.IGNORED)
    private String errorCode;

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
