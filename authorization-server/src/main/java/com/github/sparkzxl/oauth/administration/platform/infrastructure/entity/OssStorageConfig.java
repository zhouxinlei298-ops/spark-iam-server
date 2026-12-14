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
 * OSS存储配置
 *
 * @author zhouxinlei
 * @see Serializable
 * @since 2026-10-06 15:28:24
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_oss_storage_config")
@ApiModel(value = "OssStorageConfig对象", description = "OSS存储配置")
public class OssStorageConfig implements Serializable {

    private static final long serialVersionUID = 2516569221160297091L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("OSS客户端标识（全局唯一、不可变）")
    @TableField("client_id")
    private String clientId;

    @ApiModelProperty("配置名称")
    @TableField("name")
    private String name;

    @ApiModelProperty("OSS用途编码（oss_purpose）")
    @TableField("purpose")
    private String purpose;

    @ApiModelProperty("存储类型（minio/aliyun/rustfs）")
    @TableField("client_type")
    private String clientType;

    @ApiModelProperty("存储服务地址")
    @TableField("endpoint")
    private String endpoint;

    @ApiModelProperty("存储区域")
    @TableField("region")
    private String region;

    @ApiModelProperty("访问域名")
    @TableField("domain")
    private String domain;

    @ApiModelProperty("存储桶名称")
    @TableField("bucket_name")
    private String bucketName;

    @ApiModelProperty("对象键前缀（空串为桶根）")
    @TableField("object_prefix")
    private String objectPrefix;

    @ApiModelProperty("数据平面凭据引用（不存明文密钥）")
    @TableField("secret_ref")
    private String secretRef;

    @ApiModelProperty("配置版本号（递增）")
    @TableField("revision")
    private Long revision;

    @ApiModelProperty("存储位置版本号")
    @TableField("location_revision")
    private Long locationRevision;

    @ApiModelProperty("允许新写入（0否、1是）")
    @TableField("write_enabled")
    private Integer writeEnabled;

    @ApiModelProperty("允许历史读取（0否、1是）")
    @TableField("read_enabled")
    private Integer readEnabled;

    @ApiModelProperty("退役标记（0正常、1退役）")
    @TableField("retired")
    private Integer retired;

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

    @ApiModelProperty("允许附件格式（规范化JSON数组）")
    @TableField("file_format")
    private String fileFormat;

    @ApiModelProperty("上传传输方式（auto自动判定/relay服务端中转/direct浏览器直传）")
    @TableField("upload_transfer")
    private String uploadTransfer;
}
