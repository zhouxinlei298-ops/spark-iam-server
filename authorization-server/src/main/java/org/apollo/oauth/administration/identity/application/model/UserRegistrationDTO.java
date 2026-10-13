package org.apollo.oauth.administration.identity.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;
import org.apollo.oauth.administration.access.application.model.RoleSaveDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationSaveDTO;

/**
 * 用户注册对象
 *
 * @author zhouxinlei
 * @since 2024-12-13 16:58:17
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "UserRegistrationDTO", description = "用户注册对象")
public class UserRegistrationDTO implements Serializable {

    private static final long serialVersionUID = -7683662635681189818L;
    @ApiModelProperty(value = "用户信息")
    private UserSaveDTO user;

    @ApiModelProperty(value = "角色信息列表")
    private List<RoleSaveDTO> roles;

    @ApiModelProperty(value = "组织信息")
    private OrganizationSaveDTO organization;

}
