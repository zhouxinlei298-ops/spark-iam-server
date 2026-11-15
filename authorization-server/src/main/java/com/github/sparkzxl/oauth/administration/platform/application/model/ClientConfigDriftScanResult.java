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
 * 客户端配置漂移体检结果
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "ClientConfigDriftScanResult", description = "客户端配置漂移体检结果")
public class ClientConfigDriftScanResult implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("逐行判定明细")
    private List<ClientConfigDriftItem> items = new ArrayList<>();

    @ApiModelProperty("一致项数量")
    private int okCount;

    @ApiModelProperty("可修复漂移项数量")
    private int driftCount;

    @ApiModelProperty("需人工处理的项数量")
    private int blockedCount;
}
