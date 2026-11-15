package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 资源目录展示对象（只读）。
 * </p>
 *
 * <p>{@code defaultAudience} 只是管理面建议值，运行期受众仍由应用绑定与受众策略决定，
 * 前端不得把它当作可以省略绑定的依据。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
@Setter
@ApiModel(value = "ApiResourceVO对象", description = "API资源目录展示对象")
public class ApiResourceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("全局唯一的规范化绝对资源URI")
    private String resourceIndicator;

    @ApiModelProperty("资源展示名")
    private String displayName;

    @ApiModelProperty("资源业务类型")
    private String resourceType;

    @ApiModelProperty("资源范围：TENANT租户私有，PLATFORM平台共享")
    private String resourceScope;

    @ApiModelProperty("所属租户ID")
    private String tenantId;

    @ApiModelProperty("管理面默认受众建议，不作为运行期隐式回退")
    private String defaultAudience;

    @ApiModelProperty("是否启用；停用时失败关闭")
    private Boolean enabled;

    @ApiModelProperty("配置版本")
    private Long version;
}
