package org.apollo.oauth.administration.sociallogin.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * 第三方登录用户数据传输对象。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ThirdLoginUserDTO", description = "三方登录用户查询条件")
public class ThirdLoginUserDTO implements Serializable {

    private static final long serialVersionUID = -2414341016750369521L;

    @ApiModelProperty(value = "三方用户uid")
    private String uuid;

    @ApiModelProperty(value = "三方用户标识")
    private String platform;

    @ApiModelProperty("三方用户手机号")
    private String mobile;

    @ApiModelProperty("三方用户姓名")
    private String userName;

    @ApiModelProperty("用户昵称")
    private String nickName;

    @ApiModelProperty(value = "激活状态：0未激活，1激活")
    private Boolean activeStatus;

    @ApiModelProperty("关联的业务用户ID列表")
    private List<Long> userIdList;
}
