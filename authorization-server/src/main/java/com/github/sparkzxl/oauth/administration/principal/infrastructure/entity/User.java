package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.github.sparkzxl.mybatis.enrich.EnrichField;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EnrichConstant;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import com.github.sparkzxl.protection.sdk.mapping.PreserveMaskedRoundTrip;

/**
 * <p>
 * 用户信息
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_users")
@ApiModel(value = "User对象", description = "用户信息")
public class User implements Serializable {

    private static final long serialVersionUID = -3780777321168732060L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("用户编号")
    @TableField("user_code")
    private String userCode;

    @ApiModelProperty("用户类型")
    @TableField("user_type")
    @EnrichField(ref = "userTypeName", loader = EnrichConstant.DICT_BEAN_NAME, dictType = "userType")
    private String userType;

    @ApiModelProperty("用户类型名称")
    @TableField(exist = false)
    private String userTypeName;

    @ApiModelProperty("权限模型")
    @TableField("rbac_model")
    private String rbacModel;

    @ApiModelProperty("权限模型名称")
    @TableField(exist = false)
    private String rbacModelName;

    @ApiModelProperty("账号")
    @TableField(value = "username", whereStrategy = FieldStrategy.NOT_EMPTY)
    private String username;

    @ApiModelProperty("用户姓名")
    @TableField(value = "name", condition = SqlCondition.LIKE, whereStrategy = FieldStrategy.NOT_EMPTY)
    private String name;

    @ApiModelProperty("昵称")
    @TableField(value = "nickname", condition = SqlCondition.LIKE, whereStrategy = FieldStrategy.NOT_EMPTY)
    private String nickname;

    @ApiModelProperty("密码")
    @TableField("password")
    private String password;

    @ApiModelProperty("组织id")
    @TableField(value = "org_id")
    private Long organizationId;

    @ApiModelProperty("邮箱")
    @PreserveMaskedRoundTrip
    @TableField(value = "email", updateStrategy = FieldStrategy.NOT_NULL)
    private String email;

    @ApiModelProperty("邮箱验证")
    @TableField("email_verified")
    private Boolean emailVerified;

    @ApiModelProperty("生日")
    @TableField("birthdate")
    private String birthdate;

    @ApiModelProperty("性别")
    @TableField("gender")
    private String gender;

    @ApiModelProperty("手机号")
    @PreserveMaskedRoundTrip
    @TableField(value = "phone_number", updateStrategy = FieldStrategy.NOT_NULL)
    private String phoneNumber;

    @ApiModelProperty("手机号验证")
    @TableField("phone_number_verified")
    private Boolean phoneNumberVerified;

    @ApiModelProperty("用户邮政编码,地址一个JSON")
    @TableField("address")
    private String address;

    @ApiModelProperty("头像")
    @TableField("avatar")
    private String avatar;

    @ApiModelProperty("职位状态:1.在职,2.请假,3.离职")
    @TableField("position_status")
    @EnrichField(ref = "positionStatusName", loader = EnrichConstant.DICT_BEAN_NAME, dictType = "positionStatus")
    private Integer positionStatus;

    @ApiModelProperty("职位状态名称")
    @TableField(exist = false)
    private String positionStatusName;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新人id")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    /** 独立凭据世代；资料修改的乐观锁版本不得替代此字段。 */
    @ApiModelProperty("凭据世代号")
    @TableField(value = "credential_generation", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Long credentialGeneration;

    @Version
    @TableField("version")
    private Integer version;

    @ApiModelProperty(value = "customData", name = "扩展数据")
    @TableField(exist = false)
    @EnrichField(bindKey = "id", loader = EnrichConstant.USER_ATTRIBUTE_BEAN_NAME)
    private Map<String, Object> customData;

    /**
     * 获取RBAC模型名称。
     *
     * @return 字符串结果
     */
    public String getRbacModelName() {
        RBACModelEnum rbacModelEnum = RBACModelEnum.getByCode(rbacModel);
        if (rbacModelEnum != null) {
            return rbacModelEnum.getName();
        }
        return null;
    }
}
