package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用缓存DTO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ApplicationCacheDTO", description = "应用缓存DTO对象")
public class ApplicationCacheDTO implements Serializable {

    private static final long serialVersionUID = 5155829581652675564L;
    @ApiModelProperty("key")
    private String key;

    @ApiModelProperty("缓存类型")
    private String type;

}
