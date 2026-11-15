package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 企业用户信息保存对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-06-02
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "EnterpriseUserRegisterDTO", description = "企业用户注册保存对象")
public class EnterpriseUserRegisterDTO implements Serializable {

    private static final long serialVersionUID = 7574425977381204458L;
    @ApiModelProperty(value = "企业信息")
    private EnterpriseSaveDTO enterprise;

    @ApiModelProperty("用户Id")
    private Long userId;

    @ApiModelProperty("用户姓名")
    private String userName;

}
