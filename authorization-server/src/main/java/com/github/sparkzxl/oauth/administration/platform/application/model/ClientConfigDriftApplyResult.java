package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 客户端配置漂移执行结果
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "ClientConfigDriftApplyResult", description = "客户端配置漂移执行结果")
public class ClientConfigDriftApplyResult implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("执行前核对使用的计划指纹")
    private String fingerprint;

    @ApiModelProperty("成功行数")
    private int appliedCount;

    @ApiModelProperty("失败行数")
    private int failedCount;

    @ApiModelProperty("逐行执行结果（含失败明细，失败不阻断其余行）")
    private List<ClientConfigDriftRowResult> rows = new ArrayList<>();
}
