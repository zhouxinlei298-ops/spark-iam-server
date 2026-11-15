package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 限制登录VO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "RestrictLoginVO", description = "限制登录VO对象")
public class RestrictLoginVO implements Serializable {

    private static final long serialVersionUID = 7625421568017511076L;
    @ApiModelProperty(value = "是否允许登录")
    private boolean allowLogin;


}
