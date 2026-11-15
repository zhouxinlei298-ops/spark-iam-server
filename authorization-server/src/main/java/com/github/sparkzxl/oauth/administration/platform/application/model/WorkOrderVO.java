package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.platform.application.model.WorkOrderFieldValueDTO;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 模板配置VO对象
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
@ApiModel(value = "WorkOrderVO", description = "模板配置VO对象")
public class WorkOrderVO implements Serializable {

    private static final long serialVersionUID = 581452308878112327L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "租户id")
    private String tenantId;

    @ApiModelProperty(value = "工单编号")
    private String orderNo;

    @ApiModelProperty("工单数据库")
    private String orderDataBase;

    @ApiModelProperty("工单数据库名称")
    private String orderDataBaseName;

    @ApiModelProperty("工单模板ID")
    private Long templateId;

    @ApiModelProperty("工单模板名称")
    private String templateName;

    @ApiModelProperty(value = "工单模板字段(已弃用,使用order_params)")
    private Long templateFieldId;

    @ApiModelProperty("工单模板字段名称")
    private String templateFieldName;

    @ApiModelProperty("工单字段(已弃用,使用order_params)")
    private String orderField;

    @ApiModelProperty("工单字段值(已弃用,使用order_params)")
    private String orderFieldValue;

    @ApiModelProperty(value = "工单说明")
    private String orderRemark;

    @ApiModelProperty(value = "工单参数(JSON)")
    private String orderParams;

    @ApiModelProperty(value = "工单参数(解析后的字段值集合)")
    private List<WorkOrderFieldValueDTO> fieldValues;

    @ApiModelProperty(value = "操作类型: DELETE, UPDATE, INSERT")
    private String operationType;

    @ApiModelProperty(value = "操作类型名称")
    private String operationTypeName;

    @ApiModelProperty(value = "SQL模式: STRUCTURED, CUSTOM")
    private String sqlMode;

    @ApiModelProperty(value = "工单状态:0.待执行,1.执行成功,2.执行失败")
    private Integer orderStatus;

    @ApiModelProperty(value = "工单状态")
    private String orderStatusName;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

    @ApiModelProperty(value = "状态名称")
    private String statusName;

    @ApiModelProperty(value = "创建时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "创建人id", example = "1")
    private Long createdBy;

    @ApiModelProperty(value = "更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;

    @ApiModelProperty(value = "更新人id", example = "1")
    private Long updatedBy;

    /**
     * 获取排序状态名称。
     *
     * @return 字符串结果
     */
    public String getOrderStatusName() {
        if (orderStatus == null) {
            return "待执行";
        }
        if (orderStatus == 0) {
            return "待执行";
        }
        if (orderStatus == 1) {
            return "执行成功";
        }
        if (orderStatus == 2) {
            return "执行失败";
        }
        return "";
    }

    /**
     * 获取状态名称。
     *
     * @return 字符串结果
     */
    public String getStatusName() {
        return this.status ? "启用" : "禁用";
    }
}
