package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * 工单排序字段值数据传输对象。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "WorkOrderFieldValueDTO", description = "工单字段值项")
public class WorkOrderFieldValueDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("字段编码")
    private String fieldCode;

    @ApiModelProperty("字段名称")
    private String fieldName;

    @ApiModelProperty("用户填入的值")
    private String fieldValue;
}
