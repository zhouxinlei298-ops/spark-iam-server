package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 用户企业绑定保存对象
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
@ApiModel(value = "UserEnterpriseRelationDTO", description = "用户企业绑定对象")
public class UserEnterpriseRelationDTO implements Serializable {

    private static final long serialVersionUID = 2810711902259609190L;
    @ApiModelProperty(value = "用户ID", example = "1")
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    @ApiModelProperty(value = "统一社会信用代码")
    @NotNull(message = "统一社会信用代码不能为空")
    private String socialCreditCode;

    @ApiModelProperty(value = "企业名称")
    private String enterpriseName;


}
