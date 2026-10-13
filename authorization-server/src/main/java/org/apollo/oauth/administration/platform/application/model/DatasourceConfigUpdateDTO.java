package org.apollo.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 数据源配置更新对象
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
@ApiModel(value = "DatasourceConfigUpdateDTO", description = "数据源配置更新对象")
public class DatasourceConfigUpdateDTO implements Serializable {

    private static final long serialVersionUID = -4973087729027769086L;
    @ApiModelProperty(value = "主键", example = "1")
    private Long id;

    @ApiModelProperty(value = "数据源编码")
    @NotEmpty(message = "数据源编码不能为空")
    private String code;

    @ApiModelProperty(value = "数据源名称")
    @NotEmpty(message = "数据源名称不能为空")
    private String name;

    @ApiModelProperty(value = "数据源链接")
    @NotEmpty(message = "数据源链接不能为空")
    private String url;

    @ApiModelProperty(value = "数据源用户名")
    @NotEmpty(message = "数据源用户名不能为空")
    private String username;

    @ApiModelProperty(value = "数据源密码")
    @NotEmpty(message = "数据源密码不能为空")
    private String password;

    @ApiModelProperty(value = "数据源驱动")
    @NotEmpty(message = "数据源驱动不能为空")
    private String driverClassName;

    @ApiModelProperty(value = "是否启用（1是0否）")
    private Boolean status;

}
