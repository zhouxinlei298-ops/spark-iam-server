package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.github.sparkzxl.mybatis.dto.PageDTO;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 文件分页查询入参
 *
 * @author charles.zhou
 * @since 2021-01-03 14:32:09
 */
@EqualsAndHashCode(callSuper = true)
@ApiModel("文件分页查询入参")
@Data
public class FilePageDTO extends PageDTO implements Serializable {

    private static final long serialVersionUID = -8400665334302869888L;
    @ApiModelProperty(value = "文件名称")
    private String fileName;

    @ApiModelProperty(value = "媒体类型")
    private String contentType;

}
