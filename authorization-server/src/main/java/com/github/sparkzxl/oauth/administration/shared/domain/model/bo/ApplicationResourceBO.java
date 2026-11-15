package com.github.sparkzxl.oauth.administration.shared.domain.model.bo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 应用资源聚合对象
 *
 * @author charles.zhou
 * @since 2020-12-01 14:06:31
 */
@Data
@ApiModel(value = "ApplicationResourceBO", description = "应用资源聚合对象")
public class ApplicationResourceBO implements Serializable {

    private static final long serialVersionUID = 748523986424287797L;
    @ApiModelProperty("应用ID")
    private String appId;

    @ApiModelProperty("菜单列表")
    private List<Long> menuIdList;

    @ApiModelProperty("API列表")
    private List<Long> apiIdList;

    @ApiModelProperty("菜单列表")
    private List<Long> buttonIdList;
}
