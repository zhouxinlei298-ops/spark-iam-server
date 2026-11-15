package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 应用资源绑定登记参数。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
@Setter
@ApiModel(value = "ApplicationResourceBindingSaveDTO对象", description = "应用资源绑定登记参数")
public class ApplicationResourceBindingSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "应用标识", required = true)
    private String appId;

    @ApiModelProperty(value = "已登记资源 URI", required = true)
    private String resourceIndicator;

    @ApiModelProperty("显式受众；为空时运行期等于资源 URI")
    private String audience;

    @ApiModelProperty("是否启用；默认 true")
    private Boolean enabled;

    @ApiModelProperty("更新时必填：要求匹配的当前版本（新建时留空）")
    private Long expectedVersion;
}
