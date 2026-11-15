package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用缓存 VO
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ApplicationCacheVO", description = "应用缓存 VO")
public class ApplicationCacheVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("缓存key")
    private String key;

    @ApiModelProperty("缓存类型")
    private String type;

    @ApiModelProperty("过期时间（秒，-1 表示不过期）")
    private Long expire;

    @ApiModelProperty("大小（STRLEN/HLEN/LLEN/SCARD/ZCARD）")
    private Long size;
}
