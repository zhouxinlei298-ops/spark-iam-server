package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 资源目录登记参数。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
@Setter
@ApiModel(value = "ApiResourceSaveDTO对象", description = "资源目录登记参数")
public class ApiResourceSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "资源 URI（绝对地址，服务端会规范化）", required = true)
    private String resourceIndicator;

    @ApiModelProperty("资源展示名")
    private String displayName;

    @ApiModelProperty("资源业务类型")
    private String resourceType;

    @ApiModelProperty("资源范围：TENANT租户私有（默认），PLATFORM平台共享")
    private String resourceScope;

    @ApiModelProperty("管理面默认受众建议，不作为运行期隐式回退")
    private String defaultAudience;

    @ApiModelProperty("是否启用；默认 true")
    private Boolean enabled;

    @ApiModelProperty("更新时必填：要求匹配的当前版本（新建时留空）")
    private Long expectedVersion;
}
