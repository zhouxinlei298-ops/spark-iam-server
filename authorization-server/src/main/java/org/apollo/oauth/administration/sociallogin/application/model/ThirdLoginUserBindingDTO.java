package org.apollo.oauth.administration.sociallogin.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

/**
 * 第三方登录用户绑定数据传输对象。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "ThirdLoginUserBindingDTO", description = "三方登录入口绑定")
public class ThirdLoginUserBindingDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("绑定ID")
    private Long id;

    @ApiModelProperty("三方登录入口ID")
    private String callbackId;

    @ApiModelProperty("业务用户ID")
    private Long userId;
}
