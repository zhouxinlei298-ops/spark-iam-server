package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 行政区划级别下拉选项。
 *
 * <p>选项由 {@code AreaLevelEnum} 生成，避免前端重复维护级别编码和名称。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-25
 */
@Data
@AllArgsConstructor
@ApiModel(value = "AreaLevelOptionVO", description = "行政区划级别可选项")
public class AreaLevelOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "选项键")
    private String key;

    @ApiModelProperty(value = "展示名称")
    private String label;

    @ApiModelProperty(value = "行政区划级别编码")
    private Integer value;
}
