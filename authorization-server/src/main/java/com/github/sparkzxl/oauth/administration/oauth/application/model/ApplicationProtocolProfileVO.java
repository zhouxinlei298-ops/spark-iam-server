package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 应用协议 profile 与资源绑定展示对象（只读）。
 * </p>
 *
 * <p>资源列表是该应用**当前有效**的绑定集合，也就是运行期允许出现在授权请求里的 {@code resource}；
 * 前端必须按此渲染可选资源，不得使用任何本地常量。列表缺失或不可信时返回空列表，表示"该应用不得指定
 * resource"，不代表可以放宽。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
@Setter
@ApiModel("ApplicationProtocolProfileVO对象")
public class ApplicationProtocolProfileVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("应用标识")
    private String appId;

    @ApiModelProperty("应用所属租户")
    private String tenantId;

    @ApiModelProperty("协议 profile：apollo-projected / standard-jwt-oidc / introspection-only")
    private String protocolProfile;

    @ApiModelProperty("部署级受众策略：pass-through / default-client / required-resource（未配置部署策略时为 pass-through）")
    private String audiencePolicy;

    @ApiModelProperty("profile 配置版本")
    private long profileVersion;

    @ApiModelProperty("是否为受信内省调用方")
    private boolean introspectionCallerTrusted;

    @ApiModelProperty("是否允许受信方内省本应用令牌")
    private boolean introspectionExposable;

    @ApiModelProperty("该应用当前有效的资源受众绑定")
    private List<ResourceBindingVO> resources = new ArrayList<>();

    /**
     * @param resources 有效绑定；为空表示该应用不得指定 resource
     */
    public void setResources(List<ResourceBindingVO> resources) {
        this.resources = resources == null
                ? new ArrayList<ResourceBindingVO>()
                : Collections.unmodifiableList(new ArrayList<>(resources));
    }

    /**
     * <p>
     * 单资源受众绑定展示对象。
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-10-16
     */
    @Getter
    @Setter
    @ApiModel("ResourceBindingVO对象")
    public static class ResourceBindingVO implements Serializable {

        private static final long serialVersionUID = 1L;

        @ApiModelProperty("已登记的资源 URI")
        private String resourceIndicator;

        @ApiModelProperty("显式受众；未单独配置时等于资源 URI")
        private String audience;

        @ApiModelProperty("绑定版本")
        private long version;
    }
}
