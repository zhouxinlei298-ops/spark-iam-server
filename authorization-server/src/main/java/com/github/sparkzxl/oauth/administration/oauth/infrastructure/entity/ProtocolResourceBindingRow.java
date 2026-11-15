package com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.experimental.Accessors;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 绑定与资源目录的左连接投影，保留孤儿行用于拒绝非法配置
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "ProtocolResourceBindingRow对象", description = "应用绑定与资源目录连接查询投影，不映射独立表")
public class ProtocolResourceBindingRow implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("所属租户ID")
    private String tenantId;

    @ApiModelProperty("全局唯一的规范化绝对资源URI")
    private String resourceIndicator;

    @ApiModelProperty("显式受众覆盖；为空时使用resourceIndicator")
    private String audience;

    @ApiModelProperty("是否启用；停用时失败关闭")
    private Boolean enabled;

    @ApiModelProperty("配置版本，管理修改时CAS递增")
    private Long version;

    @ApiModelProperty("资源目录所属租户ID；孤儿绑定时为空")
    private String resourceTenantId;

    @ApiModelProperty("资源范围：TENANT租户私有，PLATFORM平台共享")
    private String resourceScope;

    @ApiModelProperty("资源目录是否启用；孤儿绑定时为空")
    private Boolean resourceEnabled;

    @ApiModelProperty("资源目录版本；孤儿绑定时为空")
    private Long resourceVersion;

    @ApiModelProperty("资源目录展示名；孤儿绑定时为空，仅供契约展示，不参与准入判定")
    private String resourceDisplayName;

}
