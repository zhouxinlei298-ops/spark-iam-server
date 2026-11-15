package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * @author leo
 * @version v1.0.0
 * @Description : 住所解析注册地区响应
 * @Create on : 2024/8/19 17:53
 * @since 2026-07-20
 **/
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "RegionResultVO", description = "住所解析注册地区VO对象")
public class RegionResultVO implements Serializable {

    private static final long serialVersionUID = 674355977577003668L;
    @ApiModelProperty(name = "regionCode", value = "注册地区编码")
    private String regionCode;

    @ApiModelProperty(name = "regionCodeName", value = "注册地区名称")
    private String regionCodeName;

    @ApiModelProperty(name = "provinceCode", value = "省编码")
    private String provinceCode;

    @ApiModelProperty(name = "provinceName", value = "省名称")
    private String provinceName;

    @ApiModelProperty(name = "cityCode", value = "市编码")
    private String cityCode;

    @ApiModelProperty(name = "cityName", value = "市名称")
    private String cityName;

    @ApiModelProperty(name = "countyCode", value = "区编码")
    private String countyCode;

    @ApiModelProperty(name = "countyName", value = "区名称")
    private String countyName;

}
