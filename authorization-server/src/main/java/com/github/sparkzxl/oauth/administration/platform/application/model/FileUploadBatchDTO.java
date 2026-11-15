package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传DTO
 *
 * @author zhouxinlei
 * @since 2022-02-22 16:25:53
 */
@Data
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "FileUploadBatchDTO", description = "文件上传批量DTO")
public class FileUploadBatchDTO implements Serializable {

    private static final long serialVersionUID = 5121019466602642007L;
    @ApiModelProperty("文件上传唯一id")
    private String unionId;

    @ApiModelProperty(value = "文件列表", required = true)
    @NotNull(message = "文件不为空")
    private MultipartFile[] files;

}
