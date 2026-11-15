package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 附件记录展示模型，不包含存储凭据。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@ApiModel(value = "OssUploadRecordVO", description = "附件记录")
public class OssUploadRecordVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    private Long id;

    @ApiModelProperty("文件MD5")
    private String md5;

    @ApiModelProperty("文件名称")
    private String fileName;

    @ApiModelProperty("原始文件名")
    private String originalFileName;

    @ApiModelProperty("文件对象名称")
    private String objectName;

    @ApiModelProperty("文件摘要")
    private String digest;

    @ApiModelProperty("文件类型")
    private String fileType;

    @ApiModelProperty("数据存储桶")
    private String fileBucket;

    @ApiModelProperty("文件后缀名")
    private String suffix;

    @ApiModelProperty("完整路径")
    private String fullPath;

    @ApiModelProperty("文件大小")
    private Long size;

    @ApiModelProperty("创建时间")
    private LocalDateTime createdAt;

    @ApiModelProperty("租户ID")
    private String tenantId;
}
