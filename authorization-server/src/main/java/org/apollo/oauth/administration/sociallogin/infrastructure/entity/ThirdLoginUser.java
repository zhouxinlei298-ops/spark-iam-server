package org.apollo.oauth.administration.sociallogin.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 三方登录用户
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-28
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_third_login_user")
@ApiModel(value = "ThirdLoginUser对象", description = "三方登录用户")
public class ThirdLoginUser implements Serializable {

    private static final long serialVersionUID = -8421758093808717315L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("业务用户数据")
    @TableField("user_data")
    private String userData;

    @ApiModelProperty("业务用户ID列表：逗号分割")
    @TableField("user_ids")
    private String userIds;

    @ApiModelProperty("第三方平台标识")
    @TableField("platform")
    private String platform;

    @ApiModelProperty("第三方平台用户uid")
    @TableField("uuid")
    private String uuid;

    @ApiModelProperty("用户姓名")
    @TableField("user_name")
    private String userName;

    @ApiModelProperty("用户昵称")
    @TableField("nick_name")
    private String nickName;

    @ApiModelProperty("用户手机号")
    @TableField("mobile")
    private String mobile;

    @ApiModelProperty("用户性别")
    @TableField("gender")
    private String gender;

    @ApiModelProperty("用户头像")
    @TableField("avatar")
    private String avatar;

    @ApiModelProperty("位置")
    @TableField("location")
    private String location;

    @ApiModelProperty("用户邮箱")
    @TableField("email")
    private String email;

    @ApiModelProperty("用户原始数据")
    @TableField("additional")
    private String additional;

    @ApiModelProperty("激活状态：0未激活，1激活")
    @TableField("active_status")
    private Boolean activeStatus;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人id")
    @TableField("updated_by")
    private Long updatedBy;

    /*************************额外数据*****************************/

    @ApiModelProperty("登录账号")
    @TableField("account")
    private String account;

    @ApiModelProperty("属性分类：法人/自然人")
    @TableField("user_type")
    private String userType;

    @ApiModelProperty("人员编码")
    @TableField("employee_code")
    private String employeeCode;

    @ApiModelProperty("注册证件类型：1:身份证2:普通护照,3:军官证,4:港澳居民往来内地通行证,5:台湾居民往来内地通行证,6:大陆公民来往港澳通行证,7:大陆公民来往台湾通行证,8:外国人永久居留证")
    @TableField("id_type")
    private String idType;

    @ApiModelProperty("注册证件号码")
    @TableField("id_num")
    private String idNum;

    @ApiModelProperty("企业名称")
    @TableField("company_name")
    private String companyName;

    @ApiModelProperty("统一社会信用代码")
    @TableField("credit_code")
    private String creditCode;

    @ApiModelProperty("经办人")
    @TableField("attn_name")
    private String attnName;

    @ApiModelProperty("经办人手机号")
    @TableField("attn_phone")
    private String attnPhone;

    @ApiModelProperty("企业法人")
    @TableField("legal_person")
    private String legalPerson;

    @ApiModelProperty("企业类型")
    @TableField("company_type")
    private String companyType;

}
