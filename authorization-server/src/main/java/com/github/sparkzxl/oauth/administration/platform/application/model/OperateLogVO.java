package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * Operate日志展示对象。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OperateLogVO", description = "业务操作审计记录")
public class OperateLogVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    private Long id;

    @ApiModelProperty("租户ID")
    private String tenantId;

    @ApiModelProperty("请求IP")
    private String ip;

    @ApiModelProperty("请求地址")
    private String requestUrl;

    @ApiModelProperty("业务对象标识")
    private String bizNo;

    @ApiModelProperty("操作分类")
    private String category;

    @ApiModelProperty("操作详情")
    private String detail;

    @ApiModelProperty("操作人ID")
    private String operatorId;

    @ApiModelProperty("操作人")
    private String operator;

    @ApiModelProperty("开始时间")
    private LocalDateTime startTime;

    @ApiModelProperty("完成时间")
    private LocalDateTime finishTime;

    @ApiModelProperty("耗时（毫秒）")
    private Long consumeTime;

    @ApiModelProperty("异常信息")
    private String errorMsg;

    @ApiModelProperty("追踪ID")
    private String traceId;

    @ApiModelProperty("创建时间")
    private LocalDateTime createdAt;
}
