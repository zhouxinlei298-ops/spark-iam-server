package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import javax.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 文件上传记录DTO
 *
 * @author zhouxinlei
 * @since 2022-02-22 16:25:53
 */
@Data
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "FileUploadRecordDTO", description = "文件上传记录DTO")
public class FileUploadRecordDTO implements Serializable {

    private static final long serialVersionUID = 5151464200932145007L;
    @ApiModelProperty(value = "文件", required = true)
    @NotNull(message = "文件名不为空")
    private String fileName;

    @ApiModelProperty(value = "文件大小", required = true)
    @NotNull(message = "文件大小不为空")
    private Long size;

    @ApiModelProperty(value = "文件列表", required = true)
    private List<String> fileNames;

}
