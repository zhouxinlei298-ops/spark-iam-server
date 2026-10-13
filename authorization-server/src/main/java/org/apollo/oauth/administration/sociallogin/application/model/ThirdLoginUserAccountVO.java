package org.apollo.oauth.administration.sociallogin.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 第三方登录用户账号展示对象。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Data
@NoArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "ThirdLoginUserAccountVO", description = "三方登录绑定账号")
public class ThirdLoginUserAccountVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("三方登录用户ID")
    private Long id;

    @ApiModelProperty("绑定ID")
    private Long bindingId;

    @ApiModelProperty("租户ID")
    private String tenantId;

    @ApiModelProperty("三方登录入口ID")
    private String callbackId;

    @ApiModelProperty("业务用户ID")
    private Long userId;

    @ApiModelProperty("第三方平台标识")
    private String platform;

    @ApiModelProperty("第三方平台用户uid")
    private String uuid;

    @ApiModelProperty("用户姓名")
    private String userName;

    @ApiModelProperty("用户昵称")
    private String nickName;

    @ApiModelProperty("手机号")
    private String mobile;

    @ApiModelProperty("激活状态")
    private Boolean activeStatus;

    @ApiModelProperty("状态")
    private Boolean status;

    @ApiModelProperty("登录账号")
    private String account;

    @ApiModelProperty("属性分类")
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

    @ApiModelProperty("创建时间")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

    @ApiModelProperty("更新时间")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;
}
