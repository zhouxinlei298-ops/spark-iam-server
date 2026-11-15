package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationReceipt;

/**
 * 平台OSS发布回执VO对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OssPublicationReceiptVO", description = "平台OSS发布回执VO对象")
public class OssPublicationReceiptVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("发布任务ID")
    private String taskId;

    @ApiModelProperty("发布版本")
    private Long publicationVersion;

    @ApiModelProperty("发布状态")
    private String publicationStatus;

    @ApiModelProperty("各目标回执")
    private List<OssPublicationTargetReceiptVO> targets = new ArrayList<>();

    /**
     * 从领域发布回执构建管理视图。
     *
     * @param receipt 领域发布回执
     * @return 发布回执VO
     */
    public static OssPublicationReceiptVO from(OssPublicationReceipt receipt) {
        List<OssPublicationTargetReceiptVO> targets = new ArrayList<>();
        for (OssPublicationTargetReceipt target : receipt.getTargets()) {
            targets.add(OssPublicationTargetReceiptVO.from(target));
        }
        return new OssPublicationReceiptVO()
                .setTaskId(String.valueOf(receipt.getTaskId()))
                .setPublicationVersion(receipt.getPublicationVersion())
                .setPublicationStatus(receipt.getPublicationStatus())
                .setTargets(targets);
    }
}
