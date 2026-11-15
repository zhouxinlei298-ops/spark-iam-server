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
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 附件记录实体类
 *
 * @author charles.zhou
 * @see Serializable
 * @since 2020-05-24 12:38:24
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("sys_oss_upload_record")
@ApiModel(value = "附件记录对象", description = "附件记录")
public class OssUploadRecord implements Serializable {

    private static final long serialVersionUID = 7308158039431351993L;

    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "文件MD5")
    @TableField("md5")
    private String md5;

    @ApiModelProperty(value = "文件名称")
    @TableField("file_name")
    private String fileName;

    @ApiModelProperty(value = "原始文件名")
    @TableField("original_file_name")
    private String originalFileName;

    @ApiModelProperty(value = "文件对象名称")
    @TableField("object_name")
    private String objectName;

    @ApiModelProperty(value = "文件摘要")
    @TableField("digest")
    private String digest;

    @ApiModelProperty(value = "文件类型")
    @TableField("file_type")
    private String fileType;

    @ApiModelProperty(value = "数据存储桶")
    @TableField("file_bucket")
    private String fileBucket;

    @ApiModelProperty(value = "文件后缀名")
    @TableField("suffix")
    private String suffix;

    @ApiModelProperty(value = "完整路径")
    @TableField("full_path")
    private String fullPath;

    @TableField("size")
    @ApiModelProperty(value = "文件大小")
    private Long size;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createdAt;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("原存储配置ID（NULL待确认）")
    @TableField("oss_config_id")
    private Long ossConfigId;

    @ApiModelProperty("原OSS客户端标识（NULL待确认）")
    @TableField("oss_client_id")
    private String ossClientId;

    @ApiModelProperty("原OSS用途编码（oss_purpose）")
    @TableField("oss_purpose")
    private String ossPurpose;

    @ApiModelProperty("原存储位置版本号")
    @TableField("oss_location_revision")
    private Long ossLocationRevision;

    @ApiModelProperty("原供应商对象版本标识")
    @TableField("oss_object_version_id")
    private String ossObjectVersionId;

    @ApiModelProperty("所属主体标识")
    @TableField("owner_subject_id")
    private String ownerSubjectId;

    @ApiModelProperty("已验证文件摘要（SHA-256）")
    @TableField("verified_sha256")
    private String verifiedSha256;

    @ApiModelProperty("定位状态（UNRESOLVED待确认、CONFIRMED已确认）")
    @TableField("oss_location_status")
    private String ossLocationStatus;

    @ApiModelProperty("校验上传规则版本（旧记录未记录）")
    @TableField("upload_policy_revision")
    private Long uploadPolicyRevision;

    @ApiModelProperty("实际检测媒体类型（空为未验证）")
    @TableField("detected_media_type")
    private String detectedMediaType;
}
