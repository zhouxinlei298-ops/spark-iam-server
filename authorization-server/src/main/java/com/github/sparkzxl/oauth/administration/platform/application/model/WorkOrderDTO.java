package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 工单DTO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "WorkOrderDTO", description = "工单DTO对象")
public class WorkOrderDTO implements Serializable {

    private static final long serialVersionUID = -3344878445221033604L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "工单编号")
    private String orderNo;

    @ApiModelProperty(value = "工单数据库")
    private String orderDataBase;

    @ApiModelProperty("工单模板ID")
    @NotNull(message = "工单模板不能为空")
    private Long templateId;

    @ApiModelProperty(value = "工单状态:0.待执行,1.执行成功,2.执行失败")
    private Integer orderStatus;

    @ApiModelProperty(value = "操作类型: DELETE, UPDATE, INSERT")
    private String operationType;

    @ApiModelProperty(value = "参数值模糊查询")
    private String fieldValue;

}
