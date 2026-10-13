package org.apollo.oauth.administration.shared.domain.model.bo;

import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 上传文件存储模型
 *
 * @author zhouxinlei
 * @since 2022-02-28 09:44:02
 */
@Data
@Accessors(chain = true)
public class UploadFileModel implements Serializable {

    private static final long serialVersionUID = 6109559404871263044L;
    @ApiModelProperty(value = "文件id", example = "1")
    private Long fileId;

    @ApiModelProperty(value = "稳定附件引用", example = "attachment:1")
    private String attachmentReference;

    @ApiModelProperty(value = "文件名称")
    private String originalFileName;

    @ApiModelProperty(value = "短期访问地址；业务持久化使用 attachmentReference")
    private String fileUrl;

    @ApiModelProperty(value = "文件相对路径")
    private String objectName;

    @ApiModelProperty(value = "文件大小")
    private Long size;

    @ApiModelProperty(value = "文件MD5")
    private String md5;

}
