package org.apollo.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import javax.validation.constraints.NotEmpty;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 用户组DTO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-16
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "UserRoleSaveDTO", description = "用户角色DTO对象")
public class UserRoleSaveDTO implements Serializable {

    private static final long serialVersionUID = -7343129129176744807L;
    @ApiModelProperty("用户id")
    private Long userId;

    @ApiModelProperty("社会信用代码")
    @NotEmpty(message = "社会信用代码不能为空")
    private String socialCreditCode;


    @ApiModelProperty("角色code列表")
    private List<String> roleCodes;


}
