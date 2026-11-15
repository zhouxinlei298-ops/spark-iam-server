package com.github.sparkzxl.oauth.administration.shared.domain.model.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.util.List;
import java.util.Map;
import lombok.Data;
import com.github.sparkzxl.oauth.sharedkernel.common.AttributeCondition;

/**
 * 自定义DTO模型
 *
 * @author zhouxinlei
 * @since 2023-05-03 11:45:18
 */
@Data
@ApiModel(value = "CustomDTO", description = "自定义DTO模型")
public class CustomDTO<T> {

    @ApiModelProperty(value = "主键ID", example = "1")
    private T id;

    @ApiModelProperty(value = "customData", name = "扩展数据")
    private Map<String, Object> customData;

    @ApiModelProperty(value = "conditionList", name = "属性查询条件")
    private List<AttributeCondition> conditionList;
}
