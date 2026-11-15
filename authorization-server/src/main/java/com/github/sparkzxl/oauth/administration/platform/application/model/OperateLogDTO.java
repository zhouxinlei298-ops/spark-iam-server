package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * Operate日志数据传输对象。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Data
@ApiModel(value = "OperateLogDTO", description = "业务操作审计查询条件")
public class OperateLogDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("业务对象标识")
    private String bizNo;

    @ApiModelProperty("操作分类")
    private String category;

    @ApiModelProperty("操作人ID")
    private String operatorId;

    @ApiModelProperty("操作人")
    private String operator;

    @ApiModelProperty("请求地址")
    private String requestUrl;

    @ApiModelProperty("开始时间")
    private LocalDateTime startTime;

    @ApiModelProperty("结束时间")
    private LocalDateTime finishTime;
}
