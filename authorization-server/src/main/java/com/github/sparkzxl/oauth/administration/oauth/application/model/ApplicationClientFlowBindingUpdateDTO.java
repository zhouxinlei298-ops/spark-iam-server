package com.github.sparkzxl.oauth.administration.oauth.application.model;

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
 * 客户端Flow绑定更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:32:48
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ApplicationClientFlowBindingUpdateDTO", description = "客户端Flow绑定更新对象")
public class ApplicationClientFlowBindingUpdateDTO implements Serializable {


    private static final long serialVersionUID = 1L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "客户端ID")
    private String clientId;

    @ApiModelProperty(value = "Flow 类型")
    private String flowType;

    @ApiModelProperty(value = "INHERIT_TENANT | INHERIT_DEFAULT | CUSTOM")
    private String selectionMode;

    @ApiModelProperty(value = "CUSTOM 时必填")
    private String customFlowKey;

    @ApiModelProperty(value = "乐观锁", example = "1")
    private Integer lockVersion;


}
