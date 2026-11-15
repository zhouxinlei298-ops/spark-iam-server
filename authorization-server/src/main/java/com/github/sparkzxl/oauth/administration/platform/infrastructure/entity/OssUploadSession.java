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
 * 文件分片上传会话
 *
 * @author zhouxinlei
 * @see Serializable
 * @since 2026-10-06 15:28:24
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_oss_upload_session")
@ApiModel(value = "OssUploadSession对象", description = "文件分片上传会话")
public class OssUploadSession implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("服务端上传会话标识")
    @TableField("session_id")
    private String sessionId;

    @ApiModelProperty("所属租户标识")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("所属主体标识")
    @TableField("owner_subject_id")
    private String ownerSubjectId;

    @ApiModelProperty("OSS用途编码（oss_purpose）")
    @TableField("purpose")
    private String purpose;

    @ApiModelProperty("存储配置ID")
    @TableField("config_id")
    private Long configId;

    @ApiModelProperty("OSS客户端标识（全局唯一、不可变）")
    @TableField("client_id")
    private String clientId;

    @ApiModelProperty("存储位置版本号")
    @TableField("location_revision")
    private Long locationRevision;

    @ApiModelProperty("存储桶名称")
    @TableField("bucket_name")
    private String bucketName;

    @ApiModelProperty("服务端对象键")
    @TableField("object_name")
    private String objectName;

    @ApiModelProperty("供应商上传ID（内部使用）")
    @TableField("provider_upload_id")
    private String providerUploadId;

    @ApiModelProperty("上传模式（SERVER普通、SINGLE单PUT、MULTIPART分片）")
    @TableField("upload_mode")
    private String uploadMode;

    @ApiModelProperty("原始文件名")
    @TableField("original_file_name")
    private String originalFileName;

    @ApiModelProperty("文件媒体类型")
    @TableField("media_type")
    private String mediaType;

    @ApiModelProperty("客户端MD5提示（非验证摘要）")
    @TableField("md5_hint")
    private String md5Hint;

    @ApiModelProperty("预期文件大小（字节）")
    @TableField("expected_size_bytes")
    private Long expectedSizeBytes;

    @ApiModelProperty("分片大小（字节）")
    @TableField("part_size_bytes")
    private Long partSizeBytes;

    @ApiModelProperty("预期分片数量")
    @TableField("expected_part_count")
    private Integer expectedPartCount;

    @ApiModelProperty("已验证分片信息（JSON）")
    @TableField("parts_json")
    private String partsJson;

    @ApiModelProperty("已验证文件大小（字节）")
    @TableField("verified_size_bytes")
    private Long verifiedSizeBytes;

    @ApiModelProperty("已验证文件摘要（SHA-256）")
    @TableField("verified_sha256")
    private String verifiedSha256;

    @ApiModelProperty("供应商ETag（非MD5摘要）")
    @TableField("etag")
    private String etag;

    @ApiModelProperty("供应商对象版本标识")
    @TableField("object_version_id")
    private String objectVersionId;

    @ApiModelProperty("上传状态（编码见字段说明）")
    @TableField("status")
    private String status;

    @ApiModelProperty("乐观锁版本号")
    @TableField("version")
    private Long version;

    @ApiModelProperty("会话到期时间（UTC，毫秒）")
    @TableField("expires_at")
    private LocalDateTime expiresAt;

    @ApiModelProperty("最终附件ID（租户内）")
    @TableField("attachment_id")
    private Long attachmentId;

    @ApiModelProperty("登记完成时间（UTC，毫秒）")
    @TableField("completed_at")
    private LocalDateTime completedAt;

    @ApiModelProperty("清理状态（编码见字段说明）")
    @TableField("cleanup_status")
    private String cleanupStatus;

    @ApiModelProperty("失败重试次数")
    @TableField("retry_count")
    private Integer retryCount;

    @ApiModelProperty("下次重试时间（UTC，毫秒）")
    @TableField("next_retry_at")
    private LocalDateTime nextRetryAt;

    @ApiModelProperty("脱敏错误码")
    @TableField("error_code")
    private String errorCode;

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

    @ApiModelProperty("初始化上传规则版本（旧会话未记录）")
    @TableField("upload_policy_revision")
    private Long uploadPolicyRevision;

    @ApiModelProperty("初始化上传规则快照（JSON）")
    @TableField("upload_policy_json")
    private String uploadPolicyJson;

    @ApiModelProperty("实际检测媒体类型（空为未验证）")
    @TableField("detected_media_type")
    private String detectedMediaType;
}
