package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 平台OSS目标发布回执VO对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OssPublicationTargetReceiptVO", description = "平台OSS目标发布回执VO对象")
public class OssPublicationTargetReceiptVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("目标ID")
    private String targetId;

    @ApiModelProperty("DataId")
    private String dataId;

    @ApiModelProperty("分组")
    private String groupName;

    @ApiModelProperty("发布任务ID")
    private String taskId;

    @ApiModelProperty("发布版本")
    private Long publicationVersion;

    @ApiModelProperty("发布状态")
    private String publicationStatus;

    /**
     * 从发布端口回执构建管理视图。
     *
     * @param receipt 发布端口目标回执
     * @return 目标发布回执VO
     */
    public static OssPublicationTargetReceiptVO from(OssPublicationTargetReceipt receipt) {
        return new OssPublicationTargetReceiptVO()
                .setTargetId(String.valueOf(receipt.getTargetId()))
                .setDataId(receipt.getDataId())
                .setGroupName(receipt.getGroupName())
                .setTaskId(String.valueOf(receipt.getTaskId()))
                .setPublicationVersion(receipt.getPublicationVersion())
                .setPublicationStatus(receipt.getPublicationStatus());
    }
}
