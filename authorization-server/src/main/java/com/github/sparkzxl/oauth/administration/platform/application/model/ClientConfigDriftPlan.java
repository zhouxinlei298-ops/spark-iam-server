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
 * 客户端配置漂移修复计划（dry-run）
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "ClientConfigDriftPlan", description = "客户端配置漂移修复计划")
public class ClientConfigDriftPlan implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("计划指纹；apply 必须原样回传")
    private String fingerprint;

    @ApiModelProperty("逐行变更清单（旧值 → 新值）")
    private List<ClientConfigDriftChange> changes = new ArrayList<>();

    @ApiModelProperty("不会被自动改写的需人工处理项")
    private List<ClientConfigDriftItem> blocked = new ArrayList<>();
}
