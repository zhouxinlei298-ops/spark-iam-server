package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * Operate日志。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_operate_log")
@ApiModel(value = "OperateLog对象", description = "业务操作审计记录")
public class OperateLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField("tenant_id")
    private String tenantId;

    @ApiModelProperty("请求IP")
    @TableField("ip")
    private String ip;

    @ApiModelProperty("请求地址")
    @TableField("request_url")
    private String requestUrl;

    @ApiModelProperty("业务对象标识")
    @TableField("biz_no")
    private String bizNo;

    @ApiModelProperty("操作分类")
    @TableField("category")
    private String category;

    @ApiModelProperty("操作详情")
    @TableField("detail")
    private String detail;

    @ApiModelProperty("操作人ID")
    @TableField("operator_id")
    private String operatorId;

    @ApiModelProperty("操作人")
    @TableField("operator")
    private String operator;

    @ApiModelProperty("开始时间")
    @TableField("start_time")
    private LocalDateTime startTime;

    @ApiModelProperty("完成时间")
    @TableField("finish_time")
    private LocalDateTime finishTime;

    @ApiModelProperty("耗时（毫秒）")
    @TableField("consume_time")
    private Long consumeTime;

    @ApiModelProperty("异常信息")
    @TableField("error_msg")
    private String errorMsg;

    @ApiModelProperty("追踪ID")
    @TableField("trace_id")
    private String traceId;

    @ApiModelProperty("创建时间")
    @TableField("created_at")
    private LocalDateTime createdAt;
}
