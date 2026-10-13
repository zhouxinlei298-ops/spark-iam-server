package org.apollo.oauth.administration.sociallogin.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 第三方登录用户Save数据传输对象。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "ThirdLoginUserSaveDTO", description = "三方登录用户保存对象")
public class ThirdLoginUserSaveDTO implements Serializable {

    private static final long serialVersionUID = 4216252745350670388L;

    @ApiModelProperty(value = "主键ID")
    private Long id;
    @ApiModelProperty("三方登录入口绑定列表")
    private List<ThirdLoginUserBindingDTO> bindings;
    @ApiModelProperty("业务用户数据")
    private String userData;
    @ApiModelProperty("业务用户ID列表：逗号分割")
    private String userIds;
    @ApiModelProperty("第三方平台标识")
    private String platform;
    @ApiModelProperty("第三方平台用户uid")
    private String uuid;
    @ApiModelProperty("用户姓名")
    private String userName;
    @ApiModelProperty("用户昵称")
    private String nickName;
    @ApiModelProperty("用户手机号")
    private String mobile;
    @ApiModelProperty("用户性别")
    private String gender;
    @ApiModelProperty("用户头像")
    private String avatar;
    @ApiModelProperty("位置")
    private String location;
    @ApiModelProperty("用户邮箱")
    private String email;
    @ApiModelProperty("用户原始数据")
    private String additional;
    @ApiModelProperty(value = "激活状态：0未激活，1激活")
    private Boolean activeStatus;
    @ApiModelProperty(value = "状态 0禁用，1启用")
    private Boolean status;
    @ApiModelProperty("登录账号")
    private String account;
    @ApiModelProperty("属性分类：法人/自然人")
    private String userType;
    @ApiModelProperty("人员编码")
    private String employeeCode;
    @ApiModelProperty("注册证件类型")
    private String idType;
    @ApiModelProperty("注册证件号码")
    private String idNum;
    @ApiModelProperty("企业名称")
    private String companyName;
    @ApiModelProperty("统一社会信用代码")
    private String creditCode;
    @ApiModelProperty("经办人")
    private String attnName;
    @ApiModelProperty("经办人手机号")
    private String attnPhone;
    @ApiModelProperty("企业法人")
    private String legalPerson;
    @ApiModelProperty("企业类型")
    private String companyType;
}
