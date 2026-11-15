package com.github.sparkzxl.oauth.administration.authentication.application.model;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 认证页品牌配置能力视图
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "AuthPageCapabilityView", description = "认证页品牌配置能力视图")
public class AuthPageCapabilityView implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("配置 Schema 版本")
    private String schemaVersion;

    @ApiModelProperty("严格 JSON Schema；所有对象均拒绝未知字段")
    private JsonNode schema;

    @ApiModelProperty("平台默认配置")
    private JsonNode defaults;

    @ApiModelProperty("布局白名单")
    private List<String> layouts;

    @ApiModelProperty("平台背景预设白名单")
    private List<String> backgrounds;

    @ApiModelProperty("内容长度上限")
    private Map<String, Integer> limits;

    @ApiModelProperty("平台注册组件")
    private List<ComponentView> components;

    /**
     * <p>
     * 平台组件能力
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-08-30 01:00:00
     */
    @Getter
    @Setter
    @Accessors(chain = true)
    @ApiModel(value = "AuthPageComponentView", description = "认证页平台组件能力")
    public static class ComponentView implements Serializable {

        private static final long serialVersionUID = 1L;

        @ApiModelProperty("槽位")
        private String slot;

        @ApiModelProperty("组件标识")
        private String component;

        @ApiModelProperty("组件变体")
        private List<String> variants;

        @ApiModelProperty("租户是否可配置")
        private Boolean tenantConfigurable;

        @ApiModelProperty("是否平台锁定")
        private Boolean locked;

        @ApiModelProperty("允许的 Props 白名单")
        private java.util.Set<String> allowedProps;
    }
}
