package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import lombok.*;
import lombok.experimental.Accessors;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * <p>
 * 数据源配置保存对象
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
@ApiModel(value = "DatasourceConfigSaveDTO", description = "数据源配置保存对象")
public class DatasourceConfigSaveDTO implements Serializable {

    private static final long serialVersionUID = 44015624924152154L;
    @ApiModelProperty(value = "主键", example = "1")
    private Long id;

    @ApiModelProperty(value = "数据源编码")
    @NotEmpty(message = "数据源编码不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_-]{1,64}$", message = "数据源编码只能包含字母、数字、下划线、连字符，长度不超过64")
    private String code;

    @ApiModelProperty(value = "数据源名称")
    @NotEmpty(message = "数据源名称不能为空")
    @Size(max = 128, message = "数据源名称长度不能超过128")
    private String name;

    @ApiModelProperty(value = "数据库类型（DatabaseType 枚举名）")
    @NotEmpty(message = "数据库类型不能为空")
    private String dbType;

    @ApiModelProperty(value = "主机（嵌入式数据库可空）")
    @Size(max = 255, message = "主机长度不能超过255")
    private String host;

    @ApiModelProperty(value = "端口（嵌入式数据库可空）")
    @Min(value = 1, message = "端口必须在 1-65535 之间")
    @Max(value = 65535, message = "端口必须在 1-65535 之间")
    private Integer port;

    @ApiModelProperty(value = "库名")
    @NotEmpty(message = "库名不能为空")
    @Size(max = 128, message = "库名长度不能超过128")
    private String databaseName;

    @ApiModelProperty(value = "数据源用户名")
    @NotEmpty(message = "数据源用户名不能为空")
    @Size(max = 128, message = "数据源用户名长度不能超过128")
    private String username;

    @ApiModelProperty(value = "数据源密码")
    @NotEmpty(message = "数据源密码不能为空")
    @Size(max = 255, message = "数据源密码长度不能超过255")
    // A-14（2026-11-05）：WRITE_ONLY——请求体可绑定，@HttpRequestLog 的 Jackson 序列化不输出明文
    @JsonProperty(value = "password", access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    @ApiModelProperty(value = "是否启用（1是0否）")
    private Boolean status;

}
