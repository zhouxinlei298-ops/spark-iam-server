package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 企业信息表更新对象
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
@ApiModel(value = "EnterpriseModifyDTO", description = "企业认证,企业信息,用户企业修改对象")
@Builder
public class EnterpriseModifyDTO implements Serializable {

    @ApiModelProperty(value = "企业主键", example = "1")
    private Long id;

    @ApiModelProperty(value = "修改前统一社会信用代码")
    private String beforeSocialCreditCode;

    @ApiModelProperty(value = "修改后统一社会信用代码")
    private String afterSocialCreditCode;

    @ApiModelProperty(value = "修改前企业名称")
    private String beforeEnterpriseName;

    @ApiModelProperty(value = "修改后企业名称")
    private String afterEnterpriseName;

}
