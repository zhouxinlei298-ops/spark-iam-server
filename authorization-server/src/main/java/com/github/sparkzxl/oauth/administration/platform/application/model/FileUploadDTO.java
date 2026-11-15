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
@ApiModel(value = "FileUploadDTO", description = "文件上传DTO")
public class FileUploadDTO implements Serializable {

    private static final long serialVersionUID = -6692335379876986724L;
    @ApiModelProperty("文件上传唯一id")
    private String unionId;

    @ApiModelProperty(value = "文件", required = true)
    @NotNull(message = "文件不为空")
    private MultipartFile file;

    @ApiModelProperty(value = "文件列表", required = true)
    private MultipartFile[] files;

}
