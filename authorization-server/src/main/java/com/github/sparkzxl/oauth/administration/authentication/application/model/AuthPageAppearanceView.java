package com.github.sparkzxl.oauth.administration.authentication.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 公开认证页品牌投影
 * </p>
 * <p>
 * 只包含服务端解析后的品牌结果，不暴露草稿、发布元数据或任意样式。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "AuthPageAppearanceView", description = "公开认证页品牌投影")
public class AuthPageAppearanceView implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("发布版本；0 表示平台默认")
    private Integer version;

    @ApiModelProperty("配置 Schema 版本")
    private String schemaVersion;

    @ApiModelProperty("解析后的页面类型")
    private String resolvedPage;

    @ApiModelProperty("设计 Token")
    private Map<String, String> tokens;

    @ApiModelProperty("多语言文案")
    private Map<String, Object> content;

    @ApiModelProperty("布局")
    private LayoutView layout;

    @ApiModelProperty("平台注册组件槽位")
    private Map<String, Object> slots;

    /**
     * <p>
     * 公开布局投影
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-08-30 01:00:00
     */
    @Getter
    @Setter
    @Accessors(chain = true)
    @ApiModel(value = "AuthPageLayoutView", description = "公开认证页布局投影")
    public static class LayoutView implements Serializable {

        private static final long serialVersionUID = 1L;

        @ApiModelProperty("布局枚举")
        private String variant;

        @ApiModelProperty("背景投影")
        private BackgroundView background;
    }

    /**
     * <p>
     * 公开背景投影
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-08-30 01:00:00
     */
    @Getter
    @Setter
    @Accessors(chain = true)
    @ApiModel(value = "AuthPageBackgroundView", description = "公开认证页背景投影")
    public static class BackgroundView implements Serializable {

        private static final long serialVersionUID = 1L;

        @ApiModelProperty("背景类型；PRESET 平台预设 / ASSET 租户受控资产")
        private String kind;

        @ApiModelProperty("平台背景预设；kind=PRESET 时有效")
        private String preset;

        @ApiModelProperty("资产地址；kind=ASSET 时为 /public/auth-assets/{id} 同源受控资产")
        private String assetUrl;

        @ApiModelProperty("暗色主题资产地址；未配置时前端回落 assetUrl")
        private String darkAssetUrl;
    }
}
