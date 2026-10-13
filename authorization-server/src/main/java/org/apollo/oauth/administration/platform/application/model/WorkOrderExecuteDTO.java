package org.apollo.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import lombok.*;

/**
 * 工单SQL执行请求DTO
 *
 * @author zhouxinlei
 * @since 2025-05-07
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "WorkOrderExecuteDTO", description = "工单SQL执行请求对象")
public class WorkOrderExecuteDTO implements Serializable {

    private static final long serialVersionUID = 7520411960746978499L;

    @ApiModelProperty(value = "工单ID", required = true)
    @NotNull(message = "工单ID不能为空")
    private Long id;

    @ApiModelProperty(value = "执行人姓名", required = true)
    @NotBlank(message = "执行人姓名不能为空")
    private String executorName;

    @ApiModelProperty(value = "执行人手机号")
    private String executorPhone;

    @ApiModelProperty(value = "短信验证码")
    private String verificationCode;

    @ApiModelProperty(value = "MFA令牌")
    private String mfaToken;

}
