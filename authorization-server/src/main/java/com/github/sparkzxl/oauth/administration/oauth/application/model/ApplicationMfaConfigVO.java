package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 多因素认证配置信息VO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ApplicationMfaConfigVO", description = "多因素认证配置信息VO对象")
public class ApplicationMfaConfigVO implements Serializable {

    private static final long serialVersionUID = -8711090818171531749L;
    @ApiModelProperty(value = "多因素认证类型")
    private String mfaType;

    @ApiModelProperty(value = "多因素认证开关")
    private boolean mfaStatus;

    @ApiModelProperty(value = "多因素认证用户短信号码")
    private String mfaSmsNumber;

}
