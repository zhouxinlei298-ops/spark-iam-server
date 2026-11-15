package com.github.sparkzxl.oauth.administration.shared.domain.model.vo;

import com.alibaba.fastjson.JSONObject;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 自定义VO模型
 *
 * @author zhouxinlei
 * @since 2023-05-03 11:45:18
 */
@Data
@ApiModel(value = "CustomVO", description = "自定义VO模型")
public class CustomVO {

    @ApiModelProperty(value = "customData", name = "扩展数据")
    private JSONObject customData;

}
