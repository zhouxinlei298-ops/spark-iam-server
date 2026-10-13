package org.apollo.oauth.administration.shared.domain.model.dto;

import com.alibaba.fastjson.JSONObject;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.util.List;
import lombok.Data;
import org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition;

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
    private JSONObject customData;

    @ApiModelProperty(value = "conditionList", name = "属性查询条件")
    private List<AttributeCondition> conditionList;
}
