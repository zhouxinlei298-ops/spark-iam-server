package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * <p>
 * Flow解析审计更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "FlowResolutionAuditUpdateDTO", description = "Flow解析审计更新对象")
public class FlowResolutionAuditUpdateDTO implements Serializable {


    private static final long serialVersionUID = 1L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "客户端ID")
    private String clientId;

    @ApiModelProperty(value = "Flow 类型")
    private String flowType;

    @ApiModelProperty(value = "Flow来源")
    private String source;

    @ApiModelProperty(value = "Flow定义key")
    private String flowKey;

    @ApiModelProperty(value = "Flow版本", example = "1")
    private Integer version;

    @ApiModelProperty(value = "审计结果")
    private String result;

    @ApiModelProperty(value = "降级原因或错误描述")
    private String reason;

    @ApiModelProperty(value = "请求追踪ID")
    private String requestId;


}
