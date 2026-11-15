package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 客户端配置漂移执行请求
 * </p>
 * <p>
 * 必须携带 {@code plan} 返回的计划指纹；指纹不匹配即拒绝执行，避免"看到的清单"与"实际执行"不一致。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "ClientConfigDriftApplyRequest", description = "客户端配置漂移执行请求")
public class ClientConfigDriftApplyRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("plan 返回的计划指纹")
    private String fingerprint;

    @ApiModelProperty("要修复的漂移类别；必须与生成计划时一致")
    private List<String> categories;
}
