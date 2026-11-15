package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 平台OSS桶检查保存对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OssBucketCheckSaveDTO", description = "平台OSS桶检查保存对象")
public class OssBucketCheckSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("全局存储配置ID")
    private Long configId;

    @ApiModelProperty("预期配置版本")
    private Long expectedRevision;

    @ApiModelProperty("检查类型")
    private String operationType;
}
