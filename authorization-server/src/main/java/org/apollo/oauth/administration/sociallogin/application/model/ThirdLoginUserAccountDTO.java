package org.apollo.oauth.administration.sociallogin.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

/**
 * 第三方登录用户账号数据传输对象。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "ThirdLoginUserAccountDTO", description = "三方登录绑定账号分页查询")
public class ThirdLoginUserAccountDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("租户ID")
    private String tenantId;

    @ApiModelProperty("三方用户uid")
    private String uuid;

    @ApiModelProperty("三方用户标识")
    private String platform;

    @ApiModelProperty("三方用户手机号")
    private String mobile;

    @ApiModelProperty("三方用户姓名")
    private String userName;

    @ApiModelProperty("用户昵称")
    private String nickName;

    @ApiModelProperty("激活状态")
    private Boolean activeStatus;

    @ApiModelProperty("三方登录入口ID")
    private String callbackId;

    @ApiModelProperty("业务用户ID列表")
    private List<Long> userIdList;
}
