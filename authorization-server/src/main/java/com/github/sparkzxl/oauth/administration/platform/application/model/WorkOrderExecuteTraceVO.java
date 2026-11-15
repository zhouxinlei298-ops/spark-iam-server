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
import lombok.*;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 工单SQL执行轨迹 VO对象
 *
 * @author zhouxinlei
 * @since 2025-05-07
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "WorkOrderExecuteTraceVO", description = "工单SQL执行轨迹VO对象")
public class WorkOrderExecuteTraceVO implements Serializable {

    private static final long serialVersionUID = 952041196074697850L;

    @ApiModelProperty("主键ID")
    private Long id;

    @ApiModelProperty("租户ID")
    private String tenantId;

    @ApiModelProperty("工单ID")
    private Long workOrderId;

    @ApiModelProperty("工单编号")
    private String workOrderNo;

    @ApiModelProperty("执行的目标数据库编码")
    private String orderDataBase;

    @ApiModelProperty("执行的SQL内容")
    private String orderSql;

    @ApiModelProperty("执行人姓名")
    private String executorName;

    @ApiModelProperty("执行人手机号")
    private String executorPhone;

    @ApiModelProperty("执行状态:0执行中,1成功,2失败")
    private Integer executeStatus;

    @ApiModelProperty("执行状态名称")
    private String executeStatusName;

    @ApiModelProperty("执行耗时(毫秒)")
    private Long executeDuration;

    @ApiModelProperty("失败原因")
    private String errorMessage;

    @ApiModelProperty("执行时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

    /**
     * 获取执行状态名称。
     *
     * @return 字符串结果
     */
    public String getExecuteStatusName() {
        if (executeStatus == null) {
            return "";
        }
        switch (executeStatus) {
            case 0:
                return "执行中";
            case 1:
                return "成功";
            case 2:
                return "失败";
            default:
                return "";
        }
    }

}
