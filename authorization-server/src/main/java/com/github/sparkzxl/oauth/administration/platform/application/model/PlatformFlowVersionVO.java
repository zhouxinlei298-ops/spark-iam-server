package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

/**
 * 平台 Flow 列表中的版本摘要。
 *
 * @author zhouxinlei
 * @since 2026-08-08
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "PlatformFlowVersionVO", description = "平台 Flow 版本摘要")
public class PlatformFlowVersionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键 ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "平台逻辑 Flow 稳定键")
    private String flowKey;

    @ApiModelProperty(value = "Flow 类型编码")
    private String flowType;

    @ApiModelProperty(value = "版本号", example = "1")
    private Integer version;

    @ApiModelProperty(value = "状态编码", example = "PUBLISHED")
    private String status;

    @ApiModelProperty(value = "状态文案", example = "已发布")
    private String statusName;

    @ApiModelProperty(value = "是否启用")
    private Boolean enabled;

    @ApiModelProperty(value = "展示名称")
    private String displayName;

    @ApiModelProperty(value = "描述")
    private String description;

    @ApiModelProperty(value = "定义和 Execution 规范化摘要")
    private String contentHash;

    @ApiModelProperty(value = "草稿乐观锁", example = "1")
    private Integer lockVersion;

    @ApiModelProperty(value = "发布时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime publishedAt;
}
