package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * 工单排序更新数据传输对象。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "WorkOrderUpdateDTO", description = "工单更新对象")
public class WorkOrderUpdateDTO implements Serializable {

    private static final long serialVersionUID = -2976772743674993152L;

    @ApiModelProperty(value = "主键ID")
    @NotNull(message = "ID不能为空")
    private Long id;

    @ApiModelProperty(value = "工单数据库")
    @NotEmpty(message = "工单数据库不能为空")
    private String orderDataBase;

    @ApiModelProperty("工单模板ID")
    @NotNull(message = "工单模板不能为空")
    private Long templateId;

    @ApiModelProperty(value = "工单字段值集合")
    @NotEmpty(message = "工单参数不能为空")
    private List<WorkOrderFieldValueDTO> fieldValues;

    @ApiModelProperty(value = "工单说明")
    private String orderRemark;

}
